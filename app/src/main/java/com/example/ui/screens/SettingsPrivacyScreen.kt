package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CapabilityStatus
import com.example.data.local.ASSISTANT_STYLE_OPTIONS
import com.example.data.local.ActionReceiptEntity
import com.example.data.local.RESPONSE_STYLE_OPTIONS
import com.example.data.local.USER_ROLE_OPTIONS
import com.example.data.local.UserPreferences
import com.example.data.local.formatDigestTimeLabel
import com.example.data.remote.SUPPORTED_CUSTOM_GEMINI_MODELS
import com.example.ui.ApiKeyTestState
import com.example.ui.AuthUiState
import com.example.ui.components.rememberSmoothFlingBehavior
import com.example.ui.theme.MonoFontFamily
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
    onSetDailyDigestEnabled: (Boolean) -> Unit = {},
    onSetDailyDigestTime: (Int, Int) -> Unit = { _, _ -> },
    onSendDailyDigestNow: () -> Unit = {},
    onSetTheme: (ThemePreference) -> Unit,
    onOpenAppSettings: () -> Unit,
    onExportJson: () -> Unit,
    onWipeAllData: () -> Unit,
    onUndoOperation: (String) -> Unit,
    apiKeyTestState: ApiKeyTestState = ApiKeyTestState.Idle,
    onSaveAndTestApiKey: (apiKey: String, modelName: String) -> Unit = { _, _ -> },
    onSetUseCustomApiKey: (Boolean) -> Unit = {},
    onSetCustomGeminiModel: (String) -> Unit = {},
    onClearCustomApiKey: () -> Unit = {},
    onSetLiveHandsFreeBargeIn: (Boolean) -> Unit = {},
    onSaveUserProfile: (name: String, role: String, assistantStyle: String, responseStyle: String, primaryGoal: String) -> Unit = { _, _, _, _, _ -> }
) {
    var showWipeDialog by remember { mutableStateOf(false) }
    var showDigestTimePicker by remember { mutableStateOf(false) }
    var apiKeyDraft by remember { mutableStateOf("") }
    var showApiKeyPlaintext by remember { mutableStateOf(false) }

    var profileName by remember(preferences.profileName) { mutableStateOf(preferences.profileName) }
    var profileRole by remember(preferences.profileRole) { mutableStateOf(preferences.profileRole) }
    var profileStyle by remember(preferences.profileAssistantStyle) { mutableStateOf(preferences.profileAssistantStyle) }
    var profileResponseStyle by remember(preferences.profileResponseStyle) { mutableStateOf(preferences.profileResponseStyle) }
    var profileGoal by remember(preferences.profilePrimaryGoal) { mutableStateOf(preferences.profilePrimaryGoal) }

    val listState = rememberLazyListState()
    val modelRowState = rememberLazyListState()
    val roleRowState = rememberLazyListState()
    val styleRowState = rememberLazyListState()
    val responseRowState = rememberLazyListState()
    val digestPresetRowState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()

    var visibleReceiptsLimit by remember { mutableIntStateOf(15) }
    val shouldLoadMoreReceipts by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisibleIndex >= totalItems - 3
        }
    }
    LaunchedEffect(shouldLoadMoreReceipts, receipts.size) {
        if (shouldLoadMoreReceipts && visibleReceiptsLimit < receipts.size) {
            visibleReceiptsLimit = (visibleReceiptsLimit + 15).coerceAtMost(receipts.size)
        }
    }
    val displayedReceipts = remember(receipts, visibleReceiptsLimit) {
        receipts.take(visibleReceiptsLimit)
    }

    Scaffold(
        containerColor = Color(0xFF141313),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF141313),
                    titleContentColor = Color(0xFFE6E1E1)
                ),
                title = {
                    Column {
                        Text(
                            text = "EXECUTIVE HUB",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 1.6.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color(0xFFC9C6BE).copy(alpha = 0.78f)
                        )
                        Text(
                            text = "Privacy & Settings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE6E1E1)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFFE6E1E1)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF141313))
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                flingBehavior = smoothFling,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Account & Cloud Sync (Executive Hub Header Card from code_95d020e1.html)
                item(key = "account_card", contentType = "settings_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = Color(0xFF2B2A2A),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, Color(0xFF484740)),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.AccountCircle,
                                            contentDescription = null,
                                            tint = Color(0xFFC9C6C2),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (authState.isSignedIn) {
                                            authState.displayName ?: "Signed in with Google"
                                        } else {
                                            "Guest Mode (Local-Only)"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFFE6E1E1),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (authState.isSignedIn) {
                                            authState.email ?: "Cloud sync active"
                                        } else {
                                            "All records stay on-device. Sign in with Google to enable private cloud backup."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFC9C6BE)
                                    )
                                }
                            }
                            if (authState.isSignedIn && authState.sessionPersisted) {
                                Surface(
                                    color = Color(0xFF2B2A2A),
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
                                            tint = Color(0xFFC9C6C2),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Session persisted • Active in AI conversation context",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFE6E1E1)
                                        )
                                    }
                                }
                            }
                            if (authState.lastSyncMessage != null) {
                                Text(
                                    text = authState.lastSyncMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFC9C6C2)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!authState.isSignedIn) {
                                    Button(
                                        onClick = onSignInGoogle,
                                        enabled = !isSigningIn,
                                        shape = RoundedCornerShape(999.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFC9C6C2),
                                            contentColor = Color(0xFF31302E)
                                        ),
                                        modifier = Modifier.testTag("settings_google_signin_button")
                                    ) {
                                        if (isSigningIn) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = Color(0xFF31302E)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Signing in...", fontWeight = FontWeight.SemiBold)
                                        } else {
                                            GoogleGMark(modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Sign in with Google", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = onSyncNow,
                                        enabled = !authState.isSyncing,
                                        shape = RoundedCornerShape(999.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFC9C6C2),
                                            contentColor = Color(0xFF31302E)
                                        ),
                                        modifier = Modifier.testTag("settings_sync_now_button")
                                    ) {
                                        if (authState.isSyncing) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text("Sync Now${if (pendingSyncCount > 0) " ($pendingSyncCount)" else ""}", fontWeight = FontWeight.SemiBold)
                                    }
                                    OutlinedButton(
                                        onClick = onSignOut,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier.testTag("settings_signout_button")
                                    ) {
                                        Text("Sign Out")
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. AI Engine & Personal Gemini API Key (kept near top for initial viewport visibility)
                item(key = "api_key_card", contentType = "settings_card") {
                    val usingPersonalKey = preferences.useCustomApiKey && preferences.customApiKeyConfigured
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("settings_api_key_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Key, contentDescription = null, tint = Color(0xFFC9C6C2))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "AI Engine & Gemini API Key",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color(0xFFE6E1E1),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Powers Live Voice, Multi-Intent Parser, Web Search & Image Studio without Google Login.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFC9C6BE)
                                        )
                                    }
                                }
                                Surface(
                                    color = Color(0xFF2B2A2A),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = if (usingPersonalKey) "API KEY" else "FIREBASE AI",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFC9C6C2),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            SettingsToggleRow(
                                title = "Use Personal Gemini API Key",
                                subtitle = if (preferences.customApiKeyConfigured) {
                                    "Saved on-device only (${preferences.customApiKeyMasked}). Never uploaded or exported."
                                } else {
                                    "Paste your Gemini API key below to route all AI features directly with your own key."
                                },
                                checked = preferences.useCustomApiKey,
                                onCheckedChange = onSetUseCustomApiKey,
                                tag = "toggle_use_custom_api_key"
                            )

                            OutlinedTextField(
                                value = apiKeyDraft,
                                onValueChange = { apiKeyDraft = it.trim() },
                                label = { Text("Personal Gemini API Key") },
                                placeholder = {
                                    Text(
                                        if (preferences.customApiKeyConfigured) {
                                            "Saved: ${preferences.customApiKeyMasked} (paste new key to replace)"
                                        } else {
                                            "Paste your AIza... Gemini API key"
                                        }
                                    )
                                },
                                visualTransformation = if (showApiKeyPlaintext) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showApiKeyPlaintext = !showApiKeyPlaintext }) {
                                        Icon(
                                            imageVector = if (showApiKeyPlaintext) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showApiKeyPlaintext) "Hide API key" else "Show API key"
                                        )
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_api_key_input")
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Gemini Model for Personal API Key",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFC9C6BE)
                                )
                                LazyRow(
                                    state = modelRowState,
                                    flingBehavior = smoothFling,
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(
                                        items = SUPPORTED_CUSTOM_GEMINI_MODELS,
                                        key = { it },
                                        contentType = { "model_chip" }
                                    ) { model ->
                                        FilterChip(
                                            selected = preferences.customGeminiModel == model,
                                            onClick = { onSetCustomGeminiModel(model) },
                                            label = { Text(model) },
                                            modifier = Modifier.testTag("api_model_${model.replace(".", "_")}")
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onSaveAndTestApiKey(apiKeyDraft, preferences.customGeminiModel)
                                        apiKeyDraft = ""
                                    },
                                    enabled = apiKeyDraft.isNotBlank() && apiKeyTestState !is ApiKeyTestState.Testing,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFC9C6C2),
                                        contentColor = Color(0xFF31302E)
                                    ),
                                    modifier = Modifier.testTag("settings_save_api_key_button")
                                ) {
                                    if (apiKeyTestState is ApiKeyTestState.Testing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(0xFF31302E)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Verifying...", fontWeight = FontWeight.SemiBold)
                                    } else {
                                        Text("Save & Verify Key", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                if (preferences.customApiKeyConfigured) {
                                    OutlinedButton(
                                        onClick = {
                                            apiKeyDraft = ""
                                            onClearCustomApiKey()
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier.testTag("settings_clear_api_key_button")
                                    ) {
                                        Text("Remove Key")
                                    }
                                }
                            }

                            when (apiKeyTestState) {
                                ApiKeyTestState.Idle -> Unit
                                ApiKeyTestState.Testing -> {
                                    Text(
                                        text = "Testing API key with ${preferences.customGeminiModel}...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFC9C6C2)
                                    )
                                }
                                is ApiKeyTestState.Success -> {
                                    Surface(
                                        color = Color(0xFF2B2A2A),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = apiKeyTestState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFE6E1E1),
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                is ApiKeyTestState.Error -> {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = apiKeyTestState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Personalization & AI Persona Card
                item(key = "profile_persona_card", contentType = "settings_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("settings_profile_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = Color(0xFFC9C6C2))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Your Profile & AI Persona",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFFE6E1E1),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "MAX uses these details across Live, Voice Commands, and Search to tailor answers to you.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFC9C6BE)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = profileName,
                                onValueChange = { profileName = it.take(40) },
                                label = { Text("Preferred Name") },
                                placeholder = { Text("What should MAX call you?") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_profile_name_input")
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Your Role / Focus", style = MaterialTheme.typography.labelMedium, color = Color(0xFFC9C6BE))
                                LazyRow(
                                    state = roleRowState,
                                    flingBehavior = smoothFling,
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(
                                        items = USER_ROLE_OPTIONS,
                                        key = { it },
                                        contentType = { "role_chip" }
                                    ) { role ->
                                        FilterChip(
                                            selected = profileRole == role,
                                            onClick = { profileRole = role },
                                            label = { Text(role) }
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("How MAX Acts & Interacts", style = MaterialTheme.typography.labelMedium, color = Color(0xFFC9C6BE))
                                LazyRow(
                                    state = styleRowState,
                                    flingBehavior = smoothFling,
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(
                                        items = ASSISTANT_STYLE_OPTIONS,
                                        key = { it },
                                        contentType = { "style_chip" }
                                    ) { style ->
                                        FilterChip(
                                            selected = profileStyle == style,
                                            onClick = { profileStyle = style },
                                            label = { Text(style) }
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Response Depth", style = MaterialTheme.typography.labelMedium, color = Color(0xFFC9C6BE))
                                LazyRow(
                                    state = responseRowState,
                                    flingBehavior = smoothFling,
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(
                                        items = RESPONSE_STYLE_OPTIONS,
                                        key = { it },
                                        contentType = { "response_chip" }
                                    ) { resp ->
                                        FilterChip(
                                            selected = profileResponseStyle == resp,
                                            onClick = { profileResponseStyle = resp },
                                            label = { Text(resp) }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = profileGoal,
                                onValueChange = { profileGoal = it.take(120) },
                                label = { Text("Current Primary Goal") },
                                placeholder = { Text("e.g., Prepare for exams, stay fit, ship project") },
                                maxLines = 2,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_profile_goal_input")
                            )

                            Button(
                                onClick = {
                                    onSaveUserProfile(profileName, profileRole, profileStyle, profileResponseStyle, profileGoal)
                                },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFC9C6C2),
                                    contentColor = Color(0xFF31302E)
                                ),
                                modifier = Modifier.testTag("settings_save_profile_button")
                            ) {
                                Text("Save Personalization", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // 4. Audio Voice Feedback Visualizer Card (from code_95d020e1.html)
                item(key = "audio_voice_visualizer", contentType = "settings_card") {
                    Surface(
                        color = Color(0xFF1D1B1B),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = Color(0xFFC9C6C2),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "AUDIO VOICE FEEDBACK",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            letterSpacing = 1.4.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Color(0xFFC9C6BE)
                                    )
                                }
                                Text(
                                    text = "24kHz PCM • Studio Voice",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = Color(0xFFC9C6C2)
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val bars = listOf(0.35f, 0.55f, 0.85f, 0.45f, 1.0f, 0.70f, 0.40f, 0.90f, 0.60f, 0.30f, 0.75f, 0.50f)
                                bars.forEach { frac ->
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .height((26 * frac).dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Color(0xFFC9C6C2).copy(alpha = 0.45f + 0.5f * frac))
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Daily Digest Schedule & Delivery
                item(key = "daily_digest_card", contentType = "settings_card") {
                    val formattedTime = formatDigestTimeLabel(preferences.dailyDigestHour, preferences.dailyDigestMinute)
                    val presets = remember {
                        listOf(
                            8 to "8:00 AM",
                            13 to "1:00 PM",
                            18 to "6:00 PM",
                            20 to "8:00 PM",
                            21 to "9:00 PM",
                            22 to "10:00 PM"
                        )
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("settings_daily_digest_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = Color(0xFFC9C6C2)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Daily Digest Notification",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFE6E1E1),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            SettingsToggleRow(
                                title = "Daily Tasks & Expenses Summary",
                                subtitle = if (preferences.dailyDigestEnabled) {
                                    "Delivers completed tasks and logged INR expenses every day at $formattedTime."
                                } else {
                                    "Daily digest notifications are currently paused."
                                },
                                checked = preferences.dailyDigestEnabled,
                                onCheckedChange = onSetDailyDigestEnabled,
                                tag = "toggle_daily_digest"
                            )

                            LazyRow(
                                state = digestPresetRowState,
                                flingBehavior = smoothFling,
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(
                                    items = presets,
                                    key = { it.first },
                                    contentType = { "digest_preset_chip" }
                                ) { (presetHour, label) ->
                                    FilterChip(
                                        selected = preferences.dailyDigestEnabled &&
                                            preferences.dailyDigestHour == presetHour &&
                                            preferences.dailyDigestMinute == 0,
                                        onClick = { onSetDailyDigestTime(presetHour, 0) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("digest_preset_${presetHour}")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { showDigestTimePicker = true },
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.testTag("settings_digest_time_picker_button")
                                ) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Time: $formattedTime")
                                }
                                Button(
                                    onClick = onSendDailyDigestNow,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFC9C6C2),
                                        contentColor = Color(0xFF31302E)
                                    ),
                                    modifier = Modifier.testTag("settings_send_digest_now_button")
                                ) {
                                    Text("Send Digest Now", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                // 6. Privacy & Assistant Controls
                item(key = "privacy_card", contentType = "settings_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Security, contentDescription = null, tint = Color(0xFFC9C6C2))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Privacy & Voice Controls",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFE6E1E1),
                                    fontWeight = FontWeight.SemiBold
                                )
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
                                title = "Headset Hands-Free Barge-In",
                                subtitle = "Interrupt MAX automatically by speaking when wearing headphones/Bluetooth. Disabled on loudspeaker so MAX never hears its own voice.",
                                checked = preferences.liveHandsFreeBargeIn,
                                onCheckedChange = onSetLiveHandsFreeBargeIn,
                                tag = "toggle_live_barge_in"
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

                // 7. Theme Selector
                item(key = "theme_card", contentType = "settings_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Appearance & Display",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFE6E1E1),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Choose between warm Obsidian Content Dark, crisp Porcelain White, or follow your device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFC9C6BE)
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

                // 8. Platform Capability Registry & PHONEX Seam
                item(key = "capabilities_card", contentType = "settings_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f))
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
                                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = Color(0xFFC9C6C2))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Permissions & PHONEX Capabilities",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFFE6E1E1),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                TextButton(onClick = onOpenAppSettings) {
                                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("OS Settings")
                                }
                            }
                            capabilities.forEach { cap ->
                                Surface(
                                    color = Color(0xFF0F0E0E),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = if (cap.available) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = if (cap.available) Color(0xFFC9C6C2) else Color(0xFFC9C6BE),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(cap.capability.title, style = MaterialTheme.typography.titleSmall, color = Color(0xFFE6E1E1))
                                            Text(cap.detail, style = MaterialTheme.typography.labelSmall, color = Color(0xFFC9C6C2))
                                            Text(cap.capability.honestNote, style = MaterialTheme.typography.bodySmall, color = Color(0xFFC9C6BE))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 9. Data Ownership: Export & Wipe
                item(key = "data_ownership_card", contentType = "settings_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Your Data Ownership",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFE6E1E1),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Export a full JSON snapshot of your local records anytime, or wipe local data from this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFC9C6BE)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = onExportJson,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.testTag("settings_export_json_button")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Export JSON")
                                }
                                Button(
                                    onClick = { showWipeDialog = true },
                                    shape = RoundedCornerShape(999.dp),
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

                // 10. Action History Log
                item(key = "settings_receipts_header", contentType = "section_header") {
                    Text(
                        text = "Action History & Undo Log (${receipts.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFE6E1E1),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(
                    items = displayedReceipts,
                    key = { it.operationId },
                    contentType = { "action_receipt" }
                ) { receipt ->
                    ActionReceiptRow(receipt = receipt, onUndo = { onUndoOperation(receipt.operationId) })
                }

                item(key = "settings_bottom_spacer", contentType = "spacer") { Spacer(modifier = Modifier.height(20.dp)) }
            }
        }
    }

    if (showDigestTimePicker) {
        DailyDigestTimePickerDialog(
            initialHour = preferences.dailyDigestHour,
            initialMinute = preferences.dailyDigestMinute,
            onConfirm = { hour, minute ->
                onSetDailyDigestTime(hour, minute)
                showDigestTimePicker = false
            },
            onDismiss = { showDigestTimePicker = false }
        )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyDigestTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onConfirm: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour.coerceIn(0, 23),
        initialMinute = initialMinute.coerceIn(0, 59),
        is24Hour = false
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daily Digest Delivery Time") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TimePicker(state = timePickerState)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(timePickerState.hour, timePickerState.minute) },
                modifier = Modifier.testTag("digest_time_picker_confirm_button")
            ) {
                Text("Save Time")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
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
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color(0xFFE6E1E1))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFFC9C6BE))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
