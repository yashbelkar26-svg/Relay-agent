package com.relayagent.app

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.relayagent.app.ai.GeminiClient
import com.relayagent.app.data.AppSettingsStore
import com.relayagent.app.data.RelaySettings
import com.relayagent.app.service.RelayNotificationService
import com.relayagent.app.ui.theme.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RelayAgentTheme {
                RelayAgentApp()
            }
        }
    }
}

@Composable
fun RelayAgentApp() {
    val context = LocalContext.current
    val store = remember { AppSettingsStore(context) }
    val settings by store.settingsFlow.collectAsState(initial = RelaySettings())
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = BgOled,
        bottomBar = {
            NavigationBar(containerColor = SurfaceCard) {
                val tabs = listOf(
                    "Home" to Icons.Default.Home,
                    "Modes" to Icons.Default.Schedule,
                    "Activity" to Icons.Default.History,
                    "Settings" to Icons.Default.Settings
                )
                tabs.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize().background(BgOled)) {
            when (selectedTab) {
                0 -> HomeScreen(settings, store, onGoSettings = { selectedTab = 3 })
                1 -> ModesScreen(settings, store)
                2 -> ActivityScreen()
                3 -> SettingsScreen(settings, store)
            }
        }
    }
}

@Composable
fun HomeScreen(settings: RelaySettings, store: AppSettingsStore, onGoSettings: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var testInput by remember { mutableStateOf("") }
    var testOutput by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }

    val notifGranted = remember(context) { isNotificationServiceEnabled(context) }
    val batteryIgnored = remember(context) { isBatteryOptimizationIgnored(context) }
    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("RelayAgent", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text("WhatsApp • Business • Instagram", color = TextSecondary)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SurfaceCard), shape = RoundedCornerShape(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Auto-Reply Engine", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        Text(if (settings.enabled) "Active (${settings.activeMode})" else "Paused", color = TextSecondary)
                    }
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = { scope.launch { store.updateEnabled(it) } }
                    )
                }
            }
        }
        item {
            StatusRow("Notification Access", notifGranted) {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
        item {
            StatusRow("Post Notifications", true) {
                if (Build.VERSION.SDK_INT >= 33) notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        item {
            StatusRow("Battery Optimization", batteryIgnored) {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                context.startActivity(intent)
            }
        }
        item {
            StatusRow("Gemini API Key", settings.apiKey.isNotBlank()) { onGoSettings() }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SurfaceCard), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Test AI (Preview Only)", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    OutlinedTextField(
                        value = testInput,
                        onValueChange = { testInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Simulate incoming message...") }
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                testing = true
                                val res = GeminiClient.generateReply(
                                    settings.apiKey, "Test Contact", testInput,
                                    settings.activeMode, settings.tone, settings.ownerName, settings.customInstructions
                                )
                                testOutput = res.fold(
                                    onSuccess = { "Reply: ${it.reply}\nReason: ${it.reason}" },
                                    onFailure = { "Error: ${it.message}" }
                                )
                                testing = false
                            }
                        },
                        enabled = !testing && testInput.isNotBlank(),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(if (testing) "Generating..." else "Generate Test Reply")
                    }
                    if (testOutput.isNotBlank()) {
                        Text(testOutput, color = AccentEmerald)
                    }
                }
            }
        }
    }
}

@Composable
fun StatusRow(title: String, ok: Boolean, onFix: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = SurfaceElevated), shape = RoundedCornerShape(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(title, color = TextPrimary, fontWeight = FontWeight.Medium)
                Text(if (ok) "Ready" else "Action needed", color = if (ok) AccentEmerald else AccentInstagram)
            }
            if (!ok) {
                Button(onClick = onFix, modifier = Modifier.defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)) {
                    Text("Fix")
                }
            }
        }
    }
}

@Composable
fun ModesScreen(settings: RelaySettings, store: AppSettingsStore) {
    val scope = rememberCoroutineScope()
    val modes = listOf("Away", "Driving", "Meeting", "Focus", "Night", "Client Desk")
    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Modes", style = MaterialTheme.typography.headlineMedium, color = TextPrimary) }
        items(modes) { mode ->
            Card(colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(mode, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Button(
                        onClick = { scope.launch { store.updateMode(mode) } },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(if (settings.activeMode == mode) "Active" else "Select")
                    }
                }
            }
        }
    }
}

@Composable
fun ActivityScreen() {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Activity Log", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        Spacer(Modifier.height(12.dp))
        Text("No logs recorded yet. Incoming notifications will appear here once active.", color = TextSecondary)
    }
}

@Composable
fun SettingsScreen(settings: RelaySettings, store: AppSettingsStore) {
    val scope = rememberCoroutineScope()
    var keyInput by remember(settings.apiKey) { mutableStateOf(settings.apiKey) }
    var ownerInput by remember(settings.ownerName) { mutableStateOf(settings.ownerName) }
    var toneInput by remember(settings.tone) { mutableStateOf(settings.tone) }
    var instrInput by remember(settings.customInstructions) { mutableStateOf(settings.customInstructions) }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Settings", style = MaterialTheme.typography.headlineMedium, color = TextPrimary) }
        item {
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                label = { Text("Gemini API Key (Encrypted via Keystore)") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = ownerInput,
                onValueChange = { ownerInput = it },
                label = { Text("Owner Name") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = toneInput,
                onValueChange = { toneInput = it },
                label = { Text("Reply Tone") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = instrInput,
                onValueChange = { instrInput = it },
                label = { Text("Custom Instructions") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Button(
                onClick = {
                    scope.launch {
                        store.updateApiKey(keyInput)
                        store.updateProfile(ownerInput, toneInput, instrInput)
                    }
                },
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Save Settings")
            }
        }
    }
}

private fun isNotificationServiceEnabled(context: Context): Boolean {
    val cn = ComponentName(context, RelayNotificationService::class.java)
    val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
    return flat?.contains(cn.flattenToString()) == true
}

private fun isBatteryOptimizationIgnored(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}
