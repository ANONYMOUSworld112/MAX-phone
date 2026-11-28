package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.CapabilityStatus
import com.example.data.local.ActionReceiptEntity
import com.example.data.local.UserPreferences
import com.example.ui.AuthUiState
import com.example.ui.theme.ThemePreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPrivacyScreen(
    preferences: UserPreferences,
    authState: AuthUiState,
    isSigningIn: Boolean = false,
    pendingSyncCount: Int,
    capabilities: List<CapabilityStatus>,
    receipts: List<ActionReceiptEntity>,
    onBack: () -> Unit,
    onSignInGoogle: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onSetAiConsent: (Boolean) -> Unit,
    onSetPrivateMode: (Boolean) -> Unit,
    onSetTtsFeedback: (Boolean) -> Unit,
    onSetQuietHours: (Boolean) -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onOpenAppSettings: () -> Unit,
    onExportJson: () -> Unit,
    onWipeAllData: () -> Unit,
    onUndoOperation: (String) -> Unit
) {
    var showWipeDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy & Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Account & Cloud Backup
                item(key = "account_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (authState.isSignedIn) {
                                            authState.displayName ?: "Signed in with Google"
                                        } else {
                                            "Guest Mode (Local-Only)"
                                        },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (authState.isSignedIn) {
                                            authState.email ?: "Cloud sync active"
                                        } else {
                                            "All records stay on-device. Sign in with Google to enable private cloud backup."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (authState.isSignedIn && authState.sessionPersisted) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Session persisted • Active in AI conversation context",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            if (authState.lastSyncMessage != null) {
                                Text(
                                    text = authState.lastSyncMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!authState.isSignedIn) {
                                    Button(
                                        onClick = onSignInGoogle,
                                        enabled = !isSigningIn,
                                        modifier = Modifier.testTag("settings_google_signin_button")
                                    ) {
                                        if (isSigningIn) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Signing in...")
                                        } else {
                                            GoogleGMark(modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Sign in with Google")
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = onSyncNow,
                                        enabled = !authState.isSyncing,
                                        modifier = Modifier.testTag("settings_sync_now_button")
                                    ) {
                                        if (authState.isSyncing) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text("Sync Now${if (pendingSyncCount > 0) " ($pendingSyncCount)" else ""}")
                                    }
                                    OutlinedButton(
                                        onClick = onSignOut,
                                        modifier = Modifier.testTag("settings_signout_button")
                                    ) {
                                        Text("Sign Out")
                                    }
                                }
                            }
                        }
                    }
                }

                // Privacy & Assistant Controls
                item(key = "privacy_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Privacy & Voice Controls", style = MaterialTheme.typography.titleMedium)
                            }
                            SettingsToggleRow(
                                title = "Cloud AI Processing (Gemini)",
                                subtitle = "Send active command to Gemini via Firebase AI Logic to propose actions.",
                                checked = preferences.aiConsentGranted,
                                onCheckedChange = onSetAiConsent,
                                tag = "toggle_ai_consent"
                            )
                            SettingsToggleRow(
                                title = "Private Mode",
                                subtitle = "Suppresses spoken TTS replies and hides lock-screen reminder text.",
                                checked = preferences.privateMode,
                                onCheckedChange = onSetPrivateMode,
                                tag = "toggle_private_mode"
                            )
                            SettingsToggleRow(
                                title = "Spoken Voice Replies (TTS)",
                                subtitle = "Speak brief confirmation summaries when Private Mode is off.",
                                checked = preferences.ttsSpokenFeedback,
                                onCheckedChange = onSetTtsFeedback,
                                tag = "toggle_tts_feedback"
                            )
                            SettingsToggleRow(
                                title = "Quiet Hours (10 PM – 7 AM)",
                                subtitle = "Reduce non-urgent alert noise overnight.",
                                checked = preferences.quietHoursEnabled,
                                onCheckedChange = onSetQuietHours,
                                tag = "toggle_quiet_hours"
                            )
                        }
                    }
                }

                // Theme Selector
                item(key = "theme_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Appearance", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Choose between pure OLED Obsidian Black, crisp Porcelain White, or follow your device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    ThemePreference.DARK to "Obsidian",
                                    ThemePreference.LIGHT to "Porcelain",
                                    ThemePreference.SYSTEM to "System"
                                ).forEach { (pref, label) ->
                                    FilterChip(
                                        selected = preferences.themePreference == pref,
                                        onClick = { onSetTheme(pref) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("theme_chip_${pref.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Platform Capability Registry & PHONEX Seam
                item(key = "capabilities_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Permissions & PHONEX Capabilities", style = MaterialTheme.typography.titleMedium)
                                }
                                TextButton(onClick = onOpenAppSettings) {
                                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("OS Settings")
                                }
                            }
                            capabilities.forEach { cap ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = if (cap.available) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = if (cap.available) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(cap.capability.title, style = MaterialTheme.typography.titleSmall)
                                            Text(cap.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            Text(cap.capability.honestNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Data Ownership: Export & Wipe
                item(key = "data_ownership_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Your Data Ownership", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Export a full JSON snapshot of your local records anytime, or wipe local data from this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = onExportJson,
                                    modifier = Modifier.testTag("settings_export_json_button")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Export JSON")
                                }
                                Button(
                                    onClick = { showWipeDialog = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    modifier = Modifier.testTag("settings_wipe_data_button")
                                ) {
                                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Wipe Local Data")
                                }
                            }
                        }
                    }
                }

                // Action History Log
                item(key = "settings_receipts_header") {
                    Text("Action History & Undo Log (${receipts.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(receipts.take(15), key = { it.operationId }) { receipt ->
                    ActionReceiptRow(receipt = receipt, onUndo = { onUndoOperation(receipt.operationId) })
                }

                item { Spacer(modifier = Modifier.height(20.dp)) }
            }
        }
    }

    if (showWipeDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            title = { Text("Wipe All Local Data?") },
            text = {
                Text("This permanently clears all local tasks, reminders, notes, ideas, shopping lists, expenses, and cancels scheduled alarms on this device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onWipeAllData()
                        showWipeDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Wipe Everything") }
            },
            dismissButton = {
                TextButton(onClick = { showWipeDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
