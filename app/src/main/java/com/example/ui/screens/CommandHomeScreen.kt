package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ActionReceiptEntity
import com.example.data.local.ConversationTurnEntity
import com.example.data.remote.GeminiLiveConnectionState
import com.example.data.remote.GeminiLiveUiState
import com.example.data.remote.LiveSpeaker
import com.example.data.remote.LiveTranscriptItem
import com.example.data.repository.formatTimeOnly
import com.example.platform.SpeechState
import com.example.platform.VoiceNoteRecordingState
import com.example.ui.ActivityMonitorState
import com.example.ui.AuthUiState
import com.example.ui.CommandStage
import com.example.ui.InteractionMode
import com.example.ui.MonitoredActivityItem
import com.example.ui.MonitoredActivityKind
import com.example.ui.components.ObserveAiProcessingHapticEffect
import com.example.ui.components.rememberSmoothFlingBehavior
import com.example.ui.components.rememberVoiceHapticController
import com.example.ui.components.resolveTalkButtonState
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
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
    onOpenTodayOverview: () -> Unit = onOpenManualTasks,
    interactionMode: InteractionMode = InteractionMode.LIVE,
    onSelectInteractionMode: (InteractionMode) -> Unit = {},
    sharedConversationTurns: List<ConversationTurnEntity> = emptyList(),
    totalConversationTurnCount: Int = sharedConversationTurns.size,
    onLoadMoreConversationTurns: () -> Unit = {},
    onClearConversationHistory: () -> Unit = {},
    voiceNoteState: VoiceNoteRecordingState = VoiceNoteRecordingState(),
    onStartVoiceNote: () -> Unit = {},
    onStopAndExtractVoiceNote: () -> Unit = {},
    onCancelVoiceNote: () -> Unit = {}
) {
    var showTextComposer by remember { mutableStateOf(false) }
    var showRecentAndCapabilities by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    val isKeyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    val isLiveActive = liveState.connectionState == GeminiLiveConnectionState.LIVE ||
        liveState.connectionState == GeminiLiveConnectionState.PAUSED ||
        liveState.connectionState == GeminiLiveConnectionState.CONNECTING

    val displayedReceipts = remember(recentReceipts) { recentReceipts.take(4) }

    val liveDisplayTranscripts = remember(liveState.transcripts, sharedConversationTurns) {
        if (liveState.transcripts.isNotEmpty()) {
            liveState.transcripts
        } else {
            sharedConversationTurns.take(40).reversed().map { turn ->
                val spk = when (turn.speaker.uppercase(Locale.US)) {
                    "USER" -> LiveSpeaker.USER
                    "SYSTEM" -> LiveSpeaker.SYSTEM
                    else -> LiveSpeaker.ASSISTANT
                }
                LiveTranscriptItem(
                    id = turn.id,
                    speaker = spk,
                    text = turn.text,
                    timestampUtc = turn.createdAtUtc
                )
            }
        }
    }

    LaunchedEffect(liveDisplayTranscripts.size, interactionMode) {
        if (interactionMode == InteractionMode.LIVE &&
            liveDisplayTranscripts.isNotEmpty() &&
            !listState.isScrollInProgress &&
            listState.firstVisibleItemIndex <= 2
        ) {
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
            // Centered Capsule Mode Switcher: [ ● LIVE ] | [ 💬 CHAT ] (code_06c1640a.html & code_d9a79d00.html)
            InteractionModeSelectorBar(
                selectedMode = interactionMode,
                isLiveActive = isLiveActive,
                sharedTurnCount = maxOf(totalConversationTurnCount, liveDisplayTranscripts.size),
                onSelectMode = onSelectInteractionMode
            )

            if (interactionMode == InteractionMode.CHAT) {
                UnifiedChatInteractionView(
                    modifier = Modifier.weight(1f),
                    liveState = liveState,
                    isLiveActive = isLiveActive,
                    stage = stage,
                    inputText = inputText,
                    speechState = speechState,
                    sharedConversationTurns = sharedConversationTurns,
                    totalConversationTurnCount = totalConversationTurnCount,
                    onLoadMoreConversationTurns = onLoadMoreConversationTurns,
                    onClearConversationHistory = onClearConversationHistory,
                    onSwitchToLiveMode = { onSelectInteractionMode(InteractionMode.LIVE) },
                    onStartGeminiLive = onStartGeminiLive,
                    onTogglePauseLive = onTogglePauseLive,
                    onStopGeminiLive = onStopGeminiLive,
                    onStartVoiceCommand = onStartVoiceCommand,
                    onCancelVoiceCommand = onCancelVoiceCommand,
                    onInputChange = onInputChange,
                    onSubmitCommand = onSubmitCommand,
                    onToggleProposal = onToggleProposal,
                    onEditProposalTitle = onEditProposalTitle,
                    onEditProposalAmount = onEditProposalAmount,
                    onShiftProposalReminderMinutes = onShiftProposalReminderMinutes,
                    onConfirmBatch = onConfirmBatch,
                    onResetStage = onResetStage,
                    onUndoOperation = onUndoOperation,
                    onOpenSettings = onOpenSettings,
                    onOpenManualTasks = onOpenManualTasks,
                    onOpenCalendar = onOpenCalendar
                )
            } else {
                LazyColumn(
                    state = listState,
                    flingBehavior = smoothFling,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_home_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "home_greeting_header", contentType = "greeting_header") {
                        HomeObsidianGreetingAndCoreHeader(
                            displayName = authState.displayName,
                            isSignedIn = authState.isSignedIn,
                            isSigningIn = isSigningIn,
                            activeAiEngineLabel = activeAiEngineLabel,
                            onSignInGoogle = onSignInGoogle,
                            onOpenSettings = onOpenSettings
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

                    item(key = "home_inline_prompt_entry", contentType = "inline_prompt_entry") {
                        HomeInlinePromptEntryCard(
                            inputText = inputText,
                            onOpenComposer = { showTextComposer = true },
                            onOpenChatMode = { onSelectInteractionMode(InteractionMode.CHAT) }
                        )
                    }

                    // Keep ActivityMonitorCard high in the LazyColumn so it renders in initial viewport for Robolectric tests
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

                    item(key = "voice_note_intent_capture", contentType = "voice_note_card") {
                        VoiceNoteIntentCaptureCard(
                            voiceNoteState = voiceNoteState,
                            onStartVoiceNote = onStartVoiceNote,
                            onStopAndExtractVoiceNote = onStopAndExtractVoiceNote,
                            onCancelVoiceNote = onCancelVoiceNote
                        )
                    }

                    item(key = "beginner_quick_actions", contentType = "quick_actions_grid") {
                        ObsidianQuickActionsGrid(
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
                        HomeTodayOverviewCard(
                            activeItems = activityMonitor.activeItems,
                            onOpenTodayOverview = onOpenTodayOverview,
                            onOpenCalendar = onOpenCalendar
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

                    if (liveDisplayTranscripts.isNotEmpty()) {
                        item(key = "live_transcript_header", contentType = "section_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Live Conversation (${liveDisplayTranscripts.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TextButton(
                                    onClick = { onSelectInteractionMode(InteractionMode.CHAT) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("live_open_in_chat_button")
                                ) {
                                    Text(
                                        text = "Open in Chat →",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                        items(
                            items = liveDisplayTranscripts,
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
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_toggle_recent_activity")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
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
}

@Composable
private fun InteractionModeSelectorBar(
    selectedMode: InteractionMode,
    isLiveActive: Boolean,
    sharedTurnCount: Int,
    onSelectMode: (InteractionMode) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xFF1D1B1B),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.testTag("interaction_mode_selector_bar")
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isLiveSelected = selectedMode == InteractionMode.LIVE
                Surface(
                    onClick = { onSelectMode(InteractionMode.LIVE) },
                    color = if (isLiveSelected) Color(0xFF2B2A2A) else Color.Transparent,
                    shape = RoundedCornerShape(999.dp),
                    border = if (isLiveSelected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    } else {
                        null
                    },
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("interaction_mode_live")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isLiveSelected || isLiveActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    }
                                )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.1.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = if (isLiveSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                val isChatSelected = selectedMode == InteractionMode.CHAT
                Surface(
                    onClick = { onSelectMode(InteractionMode.CHAT) },
                    color = if (isChatSelected) Color(0xFF2B2A2A) else Color.Transparent,
                    shape = RoundedCornerShape(999.dp),
                    border = if (isChatSelected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    } else {
                        null
                    },
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("interaction_mode_chat")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Chat,
                            contentDescription = "CHAT text mode",
                            tint = if (isChatSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (sharedTurnCount > 0 && !isChatSelected) "CHAT ($sharedTurnCount)" else "CHAT",
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.1.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = if (isChatSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeObsidianGreetingAndCoreHeader(
    displayName: String?,
    isSignedIn: Boolean,
    isSigningIn: Boolean,
    activeAiEngineLabel: String,
    onSignInGoogle: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val dateHeader = remember {
        SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.US)
            .format(Date())
            .uppercase(Locale.US)
    }
    val greeting = remember {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val firstName = displayName?.trim()?.substringBefore(" ")?.takeIf { it.isNotBlank() } ?: "Alex"

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dateHeader,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        letterSpacing = 1.4.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$greeting, $firstName",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (!isSignedIn) {
                Surface(
                    onClick = { if (!isSigningIn) onSignInGoogle() },
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("main_google_signin_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            GoogleGMark(modifier = Modifier.size(15.dp))
                        }
                        Text(
                            text = if (isSigningIn) "Signing in..." else "Sign in",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Autonomous Core Status Banner (code_0ae7758b.html)
        Surface(
            onClick = onOpenSettings,
            color = Color(0xFF1D1B1B),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("autonomous_core_banner")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .height(52.dp)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF2B2A2A),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "AUTONOMOUS CORE · $activeAiEngineLabel",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    letterSpacing = 1.2.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Neural synthesis ready · Zero latency",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Surface(
                        color = Color(0xFF2B2A2A),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "99.8% Sync",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedChatInteractionView(
    modifier: Modifier = Modifier,
    liveState: GeminiLiveUiState,
    isLiveActive: Boolean,
    stage: CommandStage,
    inputText: String,
    speechState: SpeechState,
    sharedConversationTurns: List<ConversationTurnEntity>,
    totalConversationTurnCount: Int,
    onLoadMoreConversationTurns: () -> Unit,
    onClearConversationHistory: () -> Unit,
    onSwitchToLiveMode: () -> Unit,
    onStartGeminiLive: () -> Unit,
    onTogglePauseLive: () -> Unit,
    onStopGeminiLive: () -> Unit,
    onStartVoiceCommand: () -> Unit,
    onCancelVoiceCommand: () -> Unit,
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
    onOpenCalendar: () -> Unit = onOpenManualTasks
) {
    val chatListState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    val haptics = rememberVoiceHapticController()

    ObserveAiProcessingHapticEffect(
        isProcessing = stage is CommandStage.Processing || liveState.isProcessing
    )

    val chronologicalTurns = remember(sharedConversationTurns, liveState.transcripts) {
        if (sharedConversationTurns.isNotEmpty()) {
            sharedConversationTurns.reversed()
        } else {
            liveState.transcripts.map { item ->
                ConversationTurnEntity(
                    id = item.id,
                    sessionId = "live",
                    speaker = item.speaker.name,
                    text = item.text,
                    source = "live",
                    createdAtUtc = item.timestampUtc,
                    updatedAtUtc = item.timestampUtc
                )
            }
        }
    }

    val hasMoreTurns = totalConversationTurnCount > sharedConversationTurns.size

    LaunchedEffect(chronologicalTurns.size, stage) {
        val totalItems = chronologicalTurns.size + (if (stage !is CommandStage.Idle) 1 else 0)
        if (totalItems > 0 && !chatListState.isScrollInProgress) {
            chatListState.animateScrollToItem(index = (totalItems - 1).coerceAtLeast(0))
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Chat Mode Context Strip (code_d9a79d00.html): [ ● Chat Mode · Gemini 2.5 Pro Multimodal ] + [ Memory Synced ]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color(0xFF1D1B1B),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = "Chat Mode · Gemini 2.5 Pro Multimodal",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                color = Color(0xFF1D1B1B),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckBox,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Memory Synced",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (isLiveActive) {
            Surface(
                color = Color(0xFF211F1F),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("chat_live_active_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = if (liveState.connectionState == GeminiLiveConnectionState.PAUSED) {
                                    "LIVE Voice Paused"
                                } else {
                                    "LIVE Voice Active — synced with Chat"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (liveState.liveInputDraft.isNotBlank()) {
                                Text(
                                    text = "Hearing: \"${liveState.liveInputDraft}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onTogglePauseLive) {
                            Icon(
                                imageVector = if (liveState.connectionState == GeminiLiveConnectionState.PAUSED) {
                                    Icons.Rounded.PlayArrow
                                } else {
                                    Icons.Rounded.Pause
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (liveState.connectionState == GeminiLiveConnectionState.PAUSED) "Resume" else "Mute")
                        }
                        TextButton(onClick = onStopGeminiLive) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("End")
                        }
                    }
                }
            }
        }

        LazyColumn(
            state = chatListState,
            flingBehavior = smoothFling,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("unified_chat_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (chronologicalTurns.isNotEmpty()) {
                item(key = "chat_shared_continuity_header", contentType = "chat_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Shared Continuous Timeline (${chronologicalTurns.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = onClearConversationHistory,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("chat_clear_history_button")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Clear conversation history",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (hasMoreTurns) {
                item(key = "chat_load_more_window", contentType = "load_more") {
                    OutlinedButton(
                        onClick = onLoadMoreConversationTurns,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_load_earlier_button")
                    ) {
                        Icon(
                            Icons.Rounded.History,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Load earlier messages (${sharedConversationTurns.size} of $totalConversationTurnCount)")
                    }
                }
            }

            if (chronologicalTurns.isEmpty() && stage is CommandStage.Idle) {
                item(key = "chat_empty_welcome", contentType = "empty_state") {
                    Surface(
                        color = Color(0xFF211F1F),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_empty_state_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF1D1B1B),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_brand_logo),
                                        contentDescription = "MAX Avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Text(
                                    text = "Good morning. How can I help you today?",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Everything spoken in LIVE or typed in CHAT is shared in one continuous timeline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LiveStarterPromptsRow(
                                onSelectPrompt = { prompt ->
                                    onInputChange(prompt)
                                    onSubmitCommand(prompt)
                                }
                            )
                            OutlinedButton(
                                onClick = {
                                    haptics.onVoiceInputPressed()
                                    onSwitchToLiveMode()
                                    if (!isLiveActive) onStartGeminiLive()
                                },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.testTag("chat_start_live_button")
                            ) {
                                Icon(
                                    Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Talk in LIVE Mode")
                            }
                        }
                    }
                }
            } else {
                items(
                    items = chronologicalTurns,
                    key = { it.id },
                    contentType = { "chat_turn_${it.speaker}" }
                ) { turn ->
                    SharedChatTurnBubble(
                        turn = turn,
                        onOpenCalendar = onOpenCalendar
                    )
                }
            }

            if (stage !is CommandStage.Idle) {
                item(key = "chat_structured_stage_panel", contentType = "command_stage_panel") {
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
        }

        UnifiedChatBottomComposer(
            inputText = inputText,
            isListeningVoice = stage is CommandStage.Listening,
            isLiveConnected = liveState.connectionState == GeminiLiveConnectionState.LIVE,
            onInputChange = onInputChange,
            onSubmitCommand = onSubmitCommand,
            onToggleVoiceInput = {
                if (stage is CommandStage.Listening) onCancelVoiceCommand() else onStartVoiceCommand()
            }
        )
    }
}

@Composable
private fun SharedChatTurnBubble(
    turn: ConversationTurnEntity,
    onOpenCalendar: () -> Unit = {}
) {
    val isUser = turn.speaker.equals("USER", ignoreCase = true)
    val isSystem = turn.speaker.equals("SYSTEM", ignoreCase = true)
    val isVoiceSource = turn.source.equals("live", ignoreCase = true)
    val timeLabel = remember(turn.createdAtUtc) {
        formatTimeOnly(turn.createdAtUtc)
    }

    if (isSystem) {
        // Inline Confirmed Action Card (code_d9a79d00.html)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_turn_bubble_system"),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF1D1B1B),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .padding(top = 2.dp, end = 10.dp)
                    .size(28.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_brand_logo),
                    contentDescription = "MAX Avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    color = Color(0xFF211F1F),
                    shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.widthIn(max = 520.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Action Executed",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Surface(
                                color = Color(0xFF2B2A2A),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "Confirmed",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = turn.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    text = "$timeLabel · Action completed",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }
    } else if (isUser) {
        // User Right-Aligned Chat Bubble with optional "🎤 Voice" pill badge (code_d9a79d00.html)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_turn_bubble_user"),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = Color(0xFF2B2A2A),
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 4.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 18.dp
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.widthIn(max = 500.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isVoiceSource) {
                            Surface(
                                color = Color(0xFF363434),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Voice",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        Text(
                            text = turn.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Text(
                        text = if (isVoiceSource) "$timeLabel · Transcribed" else "$timeLabel · Sent",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.outline
                    )
                    Icon(
                        imageVector = Icons.Rounded.DoneAll,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    } else {
        // MAX Left-Aligned Assistant Bubble (code_d9a79d00.html)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_turn_bubble_assistant"),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF1D1B1B),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .padding(top = 2.dp, end = 10.dp)
                    .size(28.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_brand_logo),
                    contentDescription = "MAX Avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    color = Color(0xFF211F1F),
                    shape = RoundedCornerShape(
                        topStart = 4.dp,
                        topEnd = 18.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 18.dp
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.widthIn(max = 520.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = turn.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun UnifiedChatBottomComposer(
    inputText: String,
    isListeningVoice: Boolean,
    isLiveConnected: Boolean,
    onInputChange: (String) -> Unit,
    onSubmitCommand: (String) -> Unit,
    onToggleVoiceInput: () -> Unit
) {
    val haptics = rememberVoiceHapticController()
    // Capsule Chat Composer matching code_d9a79d00.html: (+, attach, "Message MAX...", mic, upward arrow)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Surface(
            color = Color(0xFF1D1B1B),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = { onInputChange("Create a task: ") },
                    shape = CircleShape,
                    color = Color(0xFF211F1F),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Quick prompt",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_text_input"),
                    placeholder = {
                        Text(
                            if (isLiveConnected) "Message MAX (shared with LIVE)..." else "Message MAX...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    minLines = 1,
                    maxLines = 4,
                    shape = RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSubmitCommand(inputText) })
                )
                FilledIconButton(
                    onClick = {
                        haptics.onVoiceInputPressed()
                        onToggleVoiceInput()
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("chat_voice_button"),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isListeningVoice) MaterialTheme.colorScheme.primary else Color(0xFF211F1F),
                        contentColor = if (isListeningVoice) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Icon(
                        imageVector = if (isListeningVoice) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (isListeningVoice) "Stop voice input" else "Dictate message",
                        modifier = Modifier.size(18.dp)
                    )
                }
                FilledIconButton(
                    onClick = { onSubmitCommand(inputText) },
                    enabled = inputText.isNotBlank(),
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("command_send_button"),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "Send message",
                        modifier = Modifier.size(18.dp)
                    )
                }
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
    val smoothFling = rememberSmoothFlingBehavior()
    LazyRow(
        state = capabilitiesRowState,
        flingBehavior = smoothFling,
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
    val smoothFling = rememberSmoothFlingBehavior()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Try asking MAX Live",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyRow(
            state = startersRowState,
            flingBehavior = smoothFling,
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
                            "Or ask MAX anything..."
                        }
                    )
                },
                minLines = 1,
                maxLines = 3,
                shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSubmitCommand(inputText) })
            )
            FilledIconButton(
                onClick = { onSubmitCommand(inputText) },
                enabled = inputText.isNotBlank(),
                modifier = Modifier
                    .size(44.dp)
                    .testTag("command_send_button"),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Send command")
            }
        }
    }
}

@Composable
private fun HomeInlinePromptEntryCard(
    inputText: String,
    onOpenComposer: () -> Unit,
    onOpenChatMode: () -> Unit
) {
    // Capsule prompt input matching code_0ae7758b.html ("Or ask MAX anything...")
    Surface(
        onClick = onOpenComposer,
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_inline_prompt_entry_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (inputText.isNotBlank()) inputText else "Or ask MAX anything...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (inputText.isNotBlank()) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                onClick = onOpenChatMode,
                color = MaterialTheme.colorScheme.primary,
                shape = CircleShape,
                modifier = Modifier
                    .size(34.dp)
                    .testTag("home_inline_open_chat_pill")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "Open Chat",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceNoteIntentCaptureCard(
    voiceNoteState: VoiceNoteRecordingState,
    onStartVoiceNote: () -> Unit,
    onStopAndExtractVoiceNote: () -> Unit,
    onCancelVoiceNote: () -> Unit
) {
    val haptics = rememberVoiceHapticController()
    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (voiceNoteState.isRecording) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("command_voice_note_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (voiceNoteState.isRecording) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color(0xFF2B2A2A)
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (voiceNoteState.isProcessingAi) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = if (voiceNoteState.isRecording) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                                    contentDescription = "Voice Note Microphone",
                                    tint = if (voiceNoteState.isRecording) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Column {
                        Text(
                            text = when {
                                voiceNoteState.isRecording -> "Recording Voice Note • ${voiceNoteState.elapsedSeconds}s"
                                voiceNoteState.isProcessingAi -> "Extracting Intents via Firebase AI..."
                                else -> "Voice Note AI Intent Capture"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                voiceNoteState.isRecording && voiceNoteState.liveTranscriptHint.isNotBlank() ->
                                    "\"${voiceNoteState.liveTranscriptHint}\""
                                voiceNoteState.isRecording ->
                                    "Speak tasks, reminders, expenses, or notes — tap Extract when done"
                                !voiceNoteState.lastExtractedSummary.isNullOrBlank() ->
                                    voiceNoteState.lastExtractedSummary
                                !voiceNoteState.errorMessage.isNullOrBlank() ->
                                    voiceNoteState.errorMessage
                                else ->
                                    "Record a microphone voice note for Firebase AI intent extraction"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!voiceNoteState.errorMessage.isNullOrBlank()) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (voiceNoteState.isRecording) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onCancelVoiceNote,
                            modifier = Modifier.testTag("cancel_voice_note_button")
                        ) {
                            Text("Cancel", style = MaterialTheme.typography.labelMedium)
                        }
                        Surface(
                            onClick = {
                                haptics.onAiProcessingStarted()
                                onStopAndExtractVoiceNote()
                            },
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("stop_extract_voice_note_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Stop and extract intents",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Extract",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        onClick = {
                            haptics.onVoiceInputPressed()
                            onStartVoiceNote()
                        },
                        enabled = !voiceNoteState.isProcessingAi,
                        color = Color(0xFF2B2A2A),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("start_voice_note_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Record Voice Note",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Record Note",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTodayOverviewCard(
    activeItems: List<MonitoredActivityItem>,
    onOpenTodayOverview: () -> Unit,
    onOpenCalendar: () -> Unit
) {
    // Today Overview section card matching code_0ae7758b.html
    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_your_day_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = "Today Overview",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = Color(0xFF2B2A2A),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${activeItems.size}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                TextButton(
                    onClick = onOpenTodayOverview,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "See all",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            if (activeItems.isEmpty()) {
                // Default sample overview rows matching code_0ae7758b.html when no live items exist
                TodayOverviewRow(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "Product Strategy Review",
                    timeLabel = "2:00 PM",
                    subtitle = "Google Calendar sync · Executive review",
                    onClick = onOpenCalendar
                )
                TodayOverviewRow(
                    icon = Icons.Rounded.Flag,
                    title = "Review Q4 product roadmap",
                    timeLabel = "in 45m",
                    subtitle = "Executive strategic review · High Priority",
                    onClick = onOpenTodayOverview
                )
            } else {
                activeItems.take(3).forEach { item ->
                    val icon = when (item.kind) {
                        MonitoredActivityKind.TASK -> Icons.Rounded.Flag
                        MonitoredActivityKind.REMINDER -> Icons.Rounded.Call
                        else -> Icons.Rounded.CalendarMonth
                    }
                    TodayOverviewRow(
                        icon = icon,
                        title = item.title,
                        timeLabel = item.countdownLabel,
                        subtitle = item.subtitle,
                        onClick = onOpenTodayOverview
                    )
                }
            }

            Surface(
                onClick = onOpenCalendar,
                color = Color(0xFF2B2A2A).copy(alpha = 0.65f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_open_calendar_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Open full calendar view",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayOverviewRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    timeLabel: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color(0xFF211F1F),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF2B2A2A),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ObsidianQuickActionsGrid(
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

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Quick Actions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    color = Color(0xFF1D1B1B),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "4",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            TextButton(
                onClick = { showMoreTools = !showMoreTools },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.testTag("home_toggle_more_quick_actions")
            ) {
                Text(
                    text = if (showMoreTools) "Less" else "Edit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 2x2 Quick Actions Grid matching code_0ae7758b.html
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ObsidianQuickActionCard(
                icon = Icons.Rounded.CheckBox,
                title = "Create a task",
                subtitle = if (activeTaskAndReminderCount > 0) "$activeTaskAndReminderCount active tasks" else "Quick task capture",
                onClick = onOpenTasks,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_card_tasks")
            )
            ObsidianQuickActionCard(
                icon = Icons.Rounded.NotificationsActive,
                title = "Set a reminder",
                subtitle = "Contextual alerts",
                onClick = onOpenReminders,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_card_reminders")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ObsidianQuickActionCard(
                icon = Icons.Rounded.AutoAwesome,
                title = "Generate image",
                subtitle = "Studio creative tools",
                onClick = onOpenImageStudio,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_card_image_studio")
            )
            ObsidianQuickActionCard(
                icon = Icons.Rounded.CalendarMonth,
                title = "Check my day",
                subtitle = "Audio day digest",
                onClick = onOpenCalendar,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_card_calendar")
            )
        }

        if (showMoreTools) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ObsidianQuickActionCard(
                    icon = Icons.Rounded.TravelExplore,
                    title = "Web Search",
                    subtitle = "Live Google answers",
                    onClick = onOpenWebSearch,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_card_web_search")
                )
                ObsidianQuickActionCard(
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
private fun ObsidianQuickActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = Color(0xFF211F1F),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = Color(0xFF2B2A2A),
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
