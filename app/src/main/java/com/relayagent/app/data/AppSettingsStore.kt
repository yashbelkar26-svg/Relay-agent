package com.relayagent.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.relayagent.app.security.KeystoreHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore by preferencesDataStore(name = "relay_settings")

data class RelaySettings(
    val enabled: Boolean = false,
    val apiKey: String = "",
    val ownerName: String = "",
    val tone: String = "Polite & Brief",
    val language: String = "Auto-detect",
    val customInstructions: String = "",
    val activeMode: String = "Away",
    val cooldownMinutes: Int = 5,
    val dailyLimitPerContact: Int = 10,
    val approvalRequired: Boolean = true,
    val ignoreGroups: Boolean = true
)

class AppSettingsStore(private val context: Context) {
    companion object {
        val KEY_ENABLED = booleanPreferencesKey("enabled")
        val KEY_API_ENC = stringPreferencesKey("api_key_enc")
        val KEY_OWNER = stringPreferencesKey("owner_name")
        val KEY_TONE = stringPreferencesKey("tone")
        val KEY_LANG = stringPreferencesKey("language")
        val KEY_INSTR = stringPreferencesKey("instructions")
        val KEY_MODE = stringPreferencesKey("active_mode")
        val KEY_COOLDOWN = intPreferencesKey("cooldown_mins")
        val KEY_DAILY_LIMIT = intPreferencesKey("daily_limit")
        val KEY_APPROVAL = booleanPreferencesKey("approval_required")
        val KEY_IGNORE_GROUPS = booleanPreferencesKey("ignore_groups")
    }

    val settingsFlow: Flow<RelaySettings> = context.dataStore.data.map { prefs ->
        RelaySettings(
            enabled = prefs[KEY_ENABLED] ?: false,
            apiKey = KeystoreHelper.decrypt(prefs[KEY_API_ENC] ?: ""),
            ownerName = prefs[KEY_OWNER] ?: "",
            tone = prefs[KEY_TONE] ?: "Polite & Brief",
            language = prefs[KEY_LANG] ?: "Auto-detect",
            customInstructions = prefs[KEY_INSTR] ?: "",
            activeMode = prefs[KEY_MODE] ?: "Away",
            cooldownMinutes = prefs[KEY_COOLDOWN] ?: 5,
            dailyLimitPerContact = prefs[KEY_DAILY_LIMIT] ?: 10,
            approvalRequired = prefs[KEY_APPROVAL] ?: true,
            ignoreGroups = prefs[KEY_IGNORE_GROUPS] ?: true
        )
    }

    suspend fun updateEnabled(value: Boolean) = context.dataStore.edit { it[KEY_ENABLED] = value }
    suspend fun updateApiKey(raw: String) = context.dataStore.edit { it[KEY_API_ENC] = KeystoreHelper.encrypt(raw.trim()) }
    suspend fun updateMode(mode: String) = context.dataStore.edit { it[KEY_MODE] = mode }
    suspend fun updateProfile(owner: String, tone: String, instr: String) = context.dataStore.edit {
        it[KEY_OWNER] = owner
        it[KEY_TONE] = tone
        it[KEY_INSTR] = instr
    }
}
