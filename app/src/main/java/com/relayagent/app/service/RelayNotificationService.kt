package com.relayagent.app.service

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.relayagent.app.ai.GeminiClient
import com.relayagent.app.data.AppSettingsStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.concurrent.ConcurrentHashMap

object PreAiFilter {
    private val supportedPackages = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "com.instagram.android"
    )
    private val otpOrBankRegex = Regex("(?i)\\b(otp|one[- ]time password|verification code|debited|credited|a/c|upi|bank)\\b")
    private val reactionRegex = Regex("^(Reacted|Liked|Loved|Laughed at|Emphasized|Questioned)\\s+.*to\\s+\".*\"$")

    fun isSupportedPackage(pkg: String): Boolean = pkg in supportedPackages

    fun shouldSkipText(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return "Empty message"
        if (otpOrBankRegex.containsMatchIn(trimmed)) return "OTP or bank alert"
        if (reactionRegex.matches(trimmed)) return "Reaction notification"
        return null
    }
}

class RelayNotificationService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentIds = ConcurrentHashMap<String, Long>()
    private val lastReplyTime = ConcurrentHashMap<String, Long>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!PreAiFilter.isSupportedPackage(sbn.packageName)) return
        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras
        val sender = extras.getString(Notification.EXTRA_TITLE) ?: return
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: return
        if (PreAiFilter.shouldSkipText(text) != null) return

        val dedupKey = "${sbn.packageName}:$sender:$text"
        val now = System.currentTimeMillis()
        if ((recentIds[dedupKey] ?: 0L) > now - 60_000L) return
        recentIds[dedupKey] = now

        val replyAction = notification.actions?.firstOrNull { action ->
            action.remoteInputs?.isNotEmpty() == true
        } ?: return

        scope.launch {
            val settings = AppSettingsStore(applicationContext).settingsFlow.first()
            if (!settings.enabled || settings.apiKey.isBlank()) return@launch

            val cooldownMs = settings.cooldownMinutes * 60_000L
            if ((lastReplyTime[sender] ?: 0L) > now - cooldownMs) return@launch

            val result = GeminiClient.generateReply(
                apiKey = settings.apiKey,
                sender = sender,
                incomingMessage = text,
                mode = settings.activeMode,
                tone = settings.tone,
                ownerName = settings.ownerName,
                customInstructions = settings.customInstructions
            ).getOrNull() ?: return@launch

            if (!result.shouldReply || result.reply.isBlank()) return@launch

            // Default approval policy: never auto-send without approval unless explicitly disabled
            if (!settings.approvalRequired) {
                sendReply(replyAction, result.reply)
                lastReplyTime[sender] = System.currentTimeMillis()
            }
        }
    }

    private fun sendReply(action: Notification.Action, replyText: String) {
        try {
            val intent = Intent()
            val bundle = Bundle()
            action.remoteInputs?.forEach { remoteInput ->
                bundle.putCharSequence(remoteInput.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(action.remoteInputs, intent, bundle)
            action.actionIntent.send(this, 0, intent)
        } catch (_: Exception) {
            // Original reply action expired or failed
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
