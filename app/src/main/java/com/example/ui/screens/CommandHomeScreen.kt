package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ActionReceiptEntity
import com.example.data.remote.GeminiLiveConnectionState
import com.example.data.remote.GeminiLiveUiState
import com.example.platform.SpeechState
import com.example.ui.ActivityMonitorState
import com.example.ui.AuthUiState
import com.example.ui.CommandStage
import com.example.ui.MonitoredActivityItem
import com.example.ui.MonitoredActivityKind
import com.example.ui.components.resolveTalkButtonState
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale

private val liveStarterPrompts = listOf(
    "Remind me in 30 minutes to review DBMS notes",
    "Add milk and eggs to my shopping list",
    "Log 180 rupees spent on lunch",
    "Give me my daily summary"
)

@Composable
fun CommandHomeScreen(
    liveState: GeminiLiveUiState,
    authState: AuthUiState,
    isSigningIn: Boolean = false,
    stage: CommandStage,
    inputText: String,
    speechState: SpeechState,
    activityMonitor: ActivityMonitorState,
    recentReceipts: List<ActionReceiptEntity>,
    learnedMemoryCount: Int,
    isLearningNow: Boolean,
    privateMode: Boolean,
    isOnline: Boolean,
    onStartGeminiLive: () -> Unit,
    onTogglePauseLive: () -> Unit,
    onStopGeminiLive: () -> Unit,
    onSwitchToListening: () -> Unit,
    onSpeakBriefing: () -> Unit,
    onSelectLiveVoice: (String) -> Unit,
    onToggleMonitoring: (Boolean) -> Unit,
    onFinishActivityNow: (MonitoredActivityItem) -> Unit,
    onDismissCompletedNotice: (String) -> Unit,
    onSignInGoogle: () -> Unit,
    onOpenAiMemory: () -> Unit,
    onOpenWebSearch: () -> Unit,
    onOpenImageStudio: () -> Unit,
    onInputChange: (String) -> Unit,
    onSubmitCommand: (String) -> Unit,
    onToggleProposal: (String) -> Unit,
    onEditProposalTitle: (String, String) -> Unit,
    onEditProposalAmount: (String, String) -> Unit,
    onShiftProposalReminderMinutes: (String, Int) -> Unit,
    onConfirmBatch: () -> Unit,
    onResetStage: () -> Unit,
    onUndoOperation: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenManualTasks: () -> Unit,
    activeAiEngineLabel: String = "FIREBASE AI",
    onStartVoiceCommand: () -> Unit = {},
    onCancelVoiceCommand: () -> Unit = {},
    onOpenManualReminders: () -> Unit = onOpenManualTasks,
    onOpenCalendar: () -> Unit = onOpenManualTasks,
    onOpenTodayOverview: () -> Unit = onOpenManualTasks
) {
    // Keep text composer collapsed on initial cold frame to avoid TextInputService & OutlinedTextField
    // layout overhead during startup; opens on keyboard button tap, starter prompt tap, or clarification.
    var showTextComposer by remember { mutableStateOf(false) }
    var showRecentAndCapabilities by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val isKeyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    val isLiveActive = liveState.connectionState == GeminiLiveConnectionState.LIVE ||
        liveState.connectionState == GeminiLiveConnectionState.PAUSED ||
        liveState.connectionState == GeminiLiveConnectionState.CONNECTING

    val displayedReceipts = remember(recentReceipts) { recentReceipts.take(4) }

    LaunchedEffect(liveState.transcripts.size) {
        if (liveState.transcripts.isNotEmpty() && !listState.isScrollInProgress && listState.firstVisibleItemIndex <= 2) {
            listState.animateScrollToItem(index = 1)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            GoogleLiveStatusBar(
                authState = authState,
                isSigningIn = isSigningIn,
                liveState = liveState,
                isOnline = isOnline,
                activeAiEngineLabel = activeAiEngineLabel,
                onSignInGoogle = onSignInGoogle,
                onOpenSettings = onOpenSettings
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .testTag("command_home_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "home_greeting_header", contentType = "greeting_header") {
                    HomeTimeOfDayGreetingHeader(
                        displayName = authState.displayName
                    )
                }

                item(key = "gemini_live_stage", contentType = "live_stage") {
                    InteractiveVoiceAssistantStage(
                        liveState = liveState,
                        speechState = speechState,
                        commandStage = stage,
                        latestMonitorAnnouncement = activityMonitor.latestAnnouncement,
                        privateMode = privateMode,
                        isOnline = isOnline,
                        onStartGeminiLive = onStartGeminiLive,
                        onTogglePauseLive = onTogglePauseLive,
                        onStopGeminiLive = onStopGeminiLive,
                        onSwitchToListening = onSwitchToListening,
                        onSpeakBriefing = onSpeakBriefing,
                        onSelectVoice = onSelectLiveVoice
                    )
                }

                item(key = "beginner_quick_actions", contentType = "quick_actions_grid") {
                    BeginnerQuickActionsGrid(
                        activeTaskAndReminderCount = activityMonitor.activeItems.size,
                        learnedMemoryCount = learnedMemoryCount,
                        isLearningNow = isLearningNow,
                        onOpenWebSearch = onOpenWebSearch,
                        onOpenImageStudio = onOpenImageStudio,
                        onOpenTasks = onOpenManualTasks,
                        onOpenReminders = onOpenManualReminders,
                        onOpenCalendar = onOpenCalendar,
                        onOpenAiMemory = onOpenAiMemory
                    )
                }

                item(key = "home_your_day_summary", contentType = "your_day_card") {
                    HomeYourDaySummaryCard(
                        activeItems = activityMonitor.activeItems,
                        onOpenTodayOverview = onOpenTodayOverview,
                        onOpenCalendar = onOpenCalendar
                    )
                }

                item(key = "live_activity_monitor", contentType = "activity_monitor_card") {
                    LiveActivityMonitorCard(
                        monitorState = activityMonitor,
                        onToggleMonitoring = onToggleMonitoring,
                        onSpeakBriefing = onSpeakBriefing,
                        onFinishNow = onFinishActivityNow,
                        onUndo = onUndoOperation,
                        onDismissCompleted = onDismissCompletedNotice,
                        onOpenTasks = onOpenManualTasks
                    )
                }

                if (liveState.errorMessage != null) {
                    item(key = "live_error_card", contentType = "error_card") {
                        LiveErrorCard(
                            errorMessage = liveState.errorMessage,
                            onReconnectLive = onStartGeminiLive,
                            onUseText = { showTextComposer = true }
                        )
                    }
                }

                if (liveState.transcripts.isNotEmpty()) {
                    item(key = "live_transcript_header", contentType = "section_header") {
                        Text(
                            text = "Live Conversation",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(
                        items = liveState.transcripts,
                        key = { it.id },
                        contentType = { "transcript_bubble_${it.speaker.name}" }
                    ) { turn ->
                        LiveTranscriptBubble(
                            item = turn,
                            onUndo = { opId -> onUndoOperation(opId) }
                        )
                    }
                } else if (!isLiveActive && stage is CommandStage.Idle) {
                    item(key = "live_starters", contentType = "starter_prompts") {
                        LiveStarterPromptsRow(
                            onSelectPrompt = { prompt ->
                                showTextComposer = true
                                onInputChange(prompt)
                                onSubmitCommand(prompt)
                            }
                        )
                    }
                }

                if (stage !is CommandStage.Idle) {
                    item(key = "structured_stage_panel", contentType = "command_stage_panel") {
                        StructuredCommandStagePanel(
                            stage = stage,
                            partialVoiceText = speechState.partialTranscript,
                            onCancelListening = onCancelVoiceCommand,
                            onStopClick = onStopGeminiLive,
                            onSubmitCommand = onSubmitCommand,
                            onToggleProposal = onToggleProposal,
                            onEditProposalTitle = onEditProposalTitle,
                            onEditProposalAmount = onEditProposalAmount,
                            onShiftProposalReminderMinutes = onShiftProposalReminderMinutes,
                            onConfirmBatch = onConfirmBatch,
                            onResetStage = onResetStage,
                            onUndoOperation = onUndoOperation,
                            onOpenSettings = onOpenSettings,
                            onOpenManualTasks = onOpenManualTasks
                        )
                    }
                }

                if (!isLiveActive) {
                    item(key = "recent_and_capabilities_toggle", contentType = "section_toggle") {
                        Surface(
                            onClick = { showRecentAndCapabilities = !showRecentAndCapabilities },
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_toggle_recent_activity")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (displayedReceipts.isNotEmpty()) {
                                        "Recent Activity (${recentReceipts.size}) & AI Insights"
                                    } else {
                                        "AI Memory ($learnedMemoryCount insights) & Capabilities"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (showRecentAndCapabilities) "Hide" else "Show",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (showRecentAndCapabilities) {
                        item(key = "ai_capabilities_strip", contentType = "capabilities_strip") {
                            AiCapabilitiesQuickStrip(
                                isLearningNow = isLearningNow,
                                learnedMemoryCount = learnedMemoryCount,
                                onOpenAiMemory = onOpenAiMemory,
                                onOpenWebSearch = onOpenWebSearch,
                                onOpenImageStudio = onOpenImageStudio
                            )
                        }
                        if (displayedReceipts.isNotEmpty()) {
                            items(
                                items = displayedReceipts,
                                key = { it.operationId },
                                contentType = { "action_receipt_row" }
                            ) { receipt ->
                                ActionReceiptRow(receipt = receipt, onUndo = { onUndoOperation(receipt.operationId) })
                            }
                        }
                    }
                }

                item(key = "home_bottom_spacer", contentType = "spacer") {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            val isComposerVisible = showTextComposer || inputText.isNotEmpty() || stage is CommandStage.NeedsClarification
            AnimatedVisibility(visible = isComposerVisible) {
                ExpandableCommandTextComposer(
                    inputText = inputText,
                    isLiveConnected = liveState.connectionState == GeminiLiveConnectionState.LIVE,
                    onInputChange = onInputChange,
                    onSubmitCommand = onSubmitCommand
                )
            }

            AnimatedVisibility(visible = !(isKeyboardOpen && isComposerVisible)) {
                GeminiLiveControlDock(
                    connectionState = liveState.connectionState,
                    talkButtonState = resolveTalkButtonState(liveState, speechState, stage),
                    isTextOpen = isComposerVisible,
                    isVoiceParsing = stage is CommandStage.Listening,
                    onToggleText = { showTextComposer = !isComposerVisible },
                    onStartVoiceCommand = {
                        if (stage is CommandStage.Listening) onCancelVoiceCommand() else onStartVoiceCommand()
                    },
                    onStartLive = onStartGeminiLive,
                    onTogglePause = onTogglePauseLive,
                    onEndLive = onStopGeminiLive
                )
            }
        }
    }
}

@Composable
private fun AiCapabilitiesQuickStrip(
    isLearningNow: Boolean,
    learnedMemoryCount: Int,
    onOpenAiMemory: () -> Unit,
    onOpenWebSearch: () -> Unit,
    onOpenImageStudio: () -> Unit
) {
    val capabilitiesRowState = rememberLazyListState()
    LazyRow(
        state = capabilitiesRowState,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "cap_memory_pill", contentType = "capability_chip") {
            AssistChip(
                onClick = onOpenAiMemory,
                label = {
                    Text(
                        if (isLearningNow) {
                            "Learning from chat..."
                        } else {
                            "Self-Learning • $learnedMemoryCount insight${if (learnedMemoryCount == 1) "" else "s"}"
                        },
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    if (isLearningNow) {
                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                },
                modifier = Modifier.testTag("home_memory_pill")
            )
        }
        item(key = "cap_web_search_chip", contentType = "capability_chip") {
            AssistChip(
                onClick = onOpenWebSearch,
                label = { Text("Google Search", maxLines = 1) },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.TravelExplore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                },
                modifier = Modifier.testTag("home_web_search_chip")
            )
        }
        item(key = "cap_image_studio_chip", contentType = "capability_chip") {
            AssistChip(
                onClick = onOpenImageStudio,
                label = { Text("Image Studio", maxLines = 1) },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.AutoFixHigh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                },
                modifier = Modifier.testTag("home_image_studio_chip")
            )
        }
    }
}

@Composable
private fun LiveStarterPromptsRow(
    onSelectPrompt: (String) -> Unit
) {
    val startersRowState = rememberLazyListState()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Try asking MAX Live",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyRow(
            state = startersRowState,
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = liveStarterPrompts,
                key = { idx, _ -> "starter_$idx" },
                contentType = { _, _ -> "starter_prompt_chip" }
            ) { idx, prompt ->
                AssistChip(
                    onClick = { onSelectPrompt(prompt) },
                    label = { Text(prompt, maxLines = 1) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("sample_command_chip_$idx")
                )
            }
        }
    }
}

@Composable
private fun ExpandableCommandTextComposer(
    inputText: String,
    isLiveConnected: Boolean,
    onInputChange: (String) -> Unit,
    onSubmitCommand: (String) -> Unit
) {
    Surface(
        tonalElevation = 3.dp,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = onInputChange,
                modifier = Modifier
                    .weight(1f)
                    .testTag("command_text_input"),
                placeholder = {
                    Text(
                        if (isLiveConnected) {
                            "Message Gemini Live..."
                        } else {
                            "Type anything to MAX..."
                        }
                    )
                },
                minLines = 1,
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSubmitCommand(inputText) })
            )
            FilledIconButton(
                onClick = { onSubmitCommand(inputText) },
                enabled = inputText.isNotBlank(),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("command_send_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send command")
            }
        }
    }
}

@Composable
private fun GoogleLiveStatusBar(
    authState: AuthUiState,
    isSigningIn: Boolean,
    liveState: GeminiLiveUiState,
    isOnline: Boolean,
    activeAiEngineLabel: String,
    onSignInGoogle: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(liveState.connectionState, liveState.sessionStartedAtUtc) {
        if (liveState.connectionState == GeminiLiveConnectionState.LIVE && liveState.sessionStartedAtUtc > 0L) {
            while (true) {
                elapsedSeconds = ((System.currentTimeMillis() - liveState.sessionStartedAtUtc) / 1000L).coerceAtLeast(0L)
                delay(1_000L)
            }
        } else if (liveState.connectionState == GeminiLiveConnectionState.IDLE) {
            elapsedSeconds = 0L
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val (badgeBg, badgeFg, badgeText) = when (liveState.connectionState) {
            GeminiLiveConnectionState.LIVE -> {
                val mm = elapsedSeconds / 60
                val ss = elapsedSeconds % 60
                Triple(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.onPrimary,
                    String.format(Locale.US, "LIVE • %02d:%02d", mm, ss)
                )
            }
            GeminiLiveConnectionState.CONNECTING -> Triple(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
                "CONNECTING..."
            )
            GeminiLiveConnectionState.PAUSED -> Triple(
                MaterialTheme.colorScheme.tertiaryContainer,
                MaterialTheme.colorScheme.onTertiaryContainer,
                "LIVE PAUSED"
            )
            GeminiLiveConnectionState.ERROR -> Triple(
                MaterialTheme.colorScheme.errorContainer,
                MaterialTheme.colorScheme.onErrorContainer,
                "RECONNECT NEEDED"
            )
            GeminiLiveConnectionState.IDLE -> Triple(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                MaterialTheme.colorScheme.onSurfaceVariant,
                if (isOnline) "GEMINI LIVE" else "OFFLINE"
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("live_status_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = badgeFg,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            Surface(
                onClick = onOpenSettings,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("ai_engine_status_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Key,
                        contentDescription = "Configure Gemini API Key",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = activeAiEngineLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        if (authState.isSignedIn) {
            Surface(
                onClick = onOpenSettings,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("main_google_account_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val initial = authState.displayName?.firstOrNull()?.uppercaseChar()?.toString()
                        ?: authState.email?.firstOrNull()?.uppercaseChar()?.toString()
                        ?: "G"
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = authState.displayName?.substringBefore(" ") ?: "Google",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        Icons.Rounded.CloudDone,
                        contentDescription = "Signed in with Google — session persisted in AI context",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        } else {
            Surface(
                onClick = { if (!isSigningIn) onSignInGoogle() },
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("main_google_signin_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Signing in...",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        GoogleGMark(modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Sign in with Google",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTimeOfDayGreetingHeader(
    displayName: String?
) {
    val greeting = remember {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val firstName = displayName?.trim()?.substringBefore(" ")?.takeIf { it.isNotBlank() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = if (firstName != null) "$greeting, $firstName" else greeting,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "What can I help you with?",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HomeYourDaySummaryCard(
    activeItems: List<MonitoredActivityItem>,
    onOpenTodayOverview: () -> Unit,
    onOpenCalendar: () -> Unit
) {
    val tasksCount = remember(activeItems) {
        activeItems.count { it.kind == MonitoredActivityKind.TASK }
    }
    val remindersCount = remember(activeItems) {
        activeItems.count { it.kind == MonitoredActivityKind.REMINDER }
    }
    Surface(
        onClick = onOpenTodayOverview,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_your_day_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "YOUR DAY",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$tasksCount tasks · $remindersCount upcoming",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "View today's overview →",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onOpenCalendar,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("home_open_calendar_button")
            ) {
                Icon(
                    Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Calendar", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun BeginnerQuickActionsGrid(
    activeTaskAndReminderCount: Int,
    learnedMemoryCount: Int,
    isLearningNow: Boolean,
    onOpenWebSearch: () -> Unit,
    onOpenImageStudio: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenReminders: () -> Unit = onOpenTasks,
    onOpenCalendar: () -> Unit = onOpenTasks,
    onOpenAiMemory: () -> Unit
) {
    var showMoreTools by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "QUICK ACTIONS",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = { showMoreTools = !showMoreTools },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.testTag("home_toggle_more_quick_actions")
            ) {
                Text(
                    text = if (showMoreTools) "Less" else "Studio & Memory",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionCard(
                icon = Icons.Rounded.TaskAlt,
                title = "+ Task",
                subtitle = "$activeTaskAndReminderCount active",
                onClick = onOpenTasks,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_card_tasks")
            )
            QuickActionCard(
                icon = Icons.Rounded.Alarm,
                title = "Reminder",
                subtitle = "Set time alert",
                onClick = onOpenReminders,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_card_reminders")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionCard(
                icon = Icons.Rounded.CalendarMonth,
                title = "Calendar",
                subtitle = "Agenda & day",
                onClick = onOpenCalendar,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_card_calendar")
            )
            QuickActionCard(
                icon = Icons.Rounded.TravelExplore,
                title = "Search",
                subtitle = "Live Google answers",
                onClick = onOpenWebSearch,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_card_web_search")
            )
        }
        if (showMoreTools) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionCard(
                    icon = Icons.Rounded.AutoFixHigh,
                    title = "Image Studio",
                    subtitle = "Create & edit photos",
                    onClick = onOpenImageStudio,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_card_image_studio")
                )
                QuickActionCard(
                    icon = Icons.Rounded.Psychology,
                    title = "AI Memory",
                    subtitle = if (isLearningNow) "Learning..." else "$learnedMemoryCount saved insights",
                    onClick = onOpenAiMemory,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_card_memory")
                )
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
