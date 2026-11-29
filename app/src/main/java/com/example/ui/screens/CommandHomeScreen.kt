package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ActionOutcomeStatus
import com.example.core.ProposedAction
import com.example.core.RiskClass
import com.example.core.ToolRegistry
import com.example.data.local.ActionReceiptEntity
import com.example.data.remote.GeminiLiveConnectionState
import com.example.data.remote.GeminiLiveUiState
import com.example.data.remote.LiveSpeaker
import com.example.data.remote.LiveTranscriptItem
import com.example.data.remote.VoiceInteractionPhase
import com.example.data.repository.formatShortTime
import com.example.platform.SpeechState
import com.example.ui.ActivityMonitorState
import com.example.ui.AuthUiState
import com.example.ui.CommandStage
import com.example.ui.CompletedActivityNotice
import com.example.ui.MonitoredActivityItem
import com.example.ui.MonitoredActivityKind
import com.example.ui.components.TalkButtonState
import com.example.ui.components.rememberTalkButtonAnimationController
import com.example.ui.components.resolveTalkButtonState
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val liveVoices = listOf("AOEDE", "KORE", "FENRIR", "PUCK")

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
    onCancelVoiceCommand: () -> Unit = {}
) {
    var showTextComposer by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    val listState = rememberLazyListState()
    val capabilitiesRowState = rememberLazyListState()
    val startersRowState = rememberLazyListState()
    val isKeyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    val isLiveActive = liveState.connectionState == GeminiLiveConnectionState.LIVE ||
        liveState.connectionState == GeminiLiveConnectionState.PAUSED ||
        liveState.connectionState == GeminiLiveConnectionState.CONNECTING

    val displayedReceipts = remember(recentReceipts) { recentReceipts.take(4) }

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

    LaunchedEffect(liveState.transcripts.size) {
        if (liveState.transcripts.isNotEmpty() && !listState.isScrollInProgress) {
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
            // Top Google Account & Live Status Strip
            GoogleLiveStatusBar(
                authState = authState,
                isSigningIn = isSigningIn,
                liveState = liveState,
                elapsedSeconds = elapsedSeconds,
                isOnline = isOnline,
                activeAiEngineLabel = activeAiEngineLabel,
                onSignInGoogle = onSignInGoogle,
                onOpenSettings = onOpenSettings
            )

            // Main scrollable Interactive Voice Stage + Activity Monitor + Conversation Stream
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // State-Driven Interactive Talk Stage (Idle / Listening / Processing)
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

                // Beginner-Friendly 2x2 Quick Action Cards (Web Search, Image Studio, Tasks & Reminders, AI Memory)
                item(key = "beginner_quick_actions", contentType = "quick_actions_grid") {
                    BeginnerQuickActionsGrid(
                        activeTaskAndReminderCount = activityMonitor.activeItems.size,
                        learnedMemoryCount = learnedMemoryCount,
                        isLearningNow = isLearningNow,
                        onOpenWebSearch = onOpenWebSearch,
                        onOpenImageStudio = onOpenImageStudio,
                        onOpenTasks = onOpenManualTasks,
                        onOpenAiMemory = onOpenAiMemory
                    )
                }

                // Real-Time App-Wide Activity Monitor, Countdowns & Completed Flags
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

                // Adaptive Memory & AI Capabilities Quick Strip
                item(key = "ai_capabilities_strip", contentType = "capabilities_strip") {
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

                // Live Error Card
                if (liveState.errorMessage != null) {
                    item(key = "live_error_card", contentType = "error_card") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Gemini Live paused",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Text(
                                    text = liveState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = onStartGeminiLive) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Reconnect Live")
                                    }
                                    OutlinedButton(onClick = { showTextComposer = true }) {
                                        Text("Use Text")
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Conversation Transcript & Executed Tool Receipts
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
                    // Quick Voice / Tap Starter Prompts
                    item(key = "live_starters", contentType = "starter_prompts") {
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
                                        onClick = {
                                            showTextComposer = true
                                            onInputChange(prompt)
                                            onSubmitCommand(prompt)
                                        },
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
                }

                // Structured Text/Voice Command Stage (Listening / Preview / Processing / Result / Error)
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

                // Recent Action Receipts Strip (when idle & user has history)
                if (!isLiveActive && displayedReceipts.isNotEmpty()) {
                    item(key = "recent_actions_header", contentType = "section_header") {
                        Text(
                            text = "Recent Actions (${recentReceipts.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(
                        items = displayedReceipts,
                        key = { it.operationId },
                        contentType = { "action_receipt_row" }
                    ) { receipt ->
                        ActionReceiptRow(receipt = receipt, onUndo = { onUndoOperation(receipt.operationId) })
                    }
                }

                item(key = "home_bottom_spacer", contentType = "spacer") {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // Expandable Text Input Bar — positioned cleanly above the keyboard with proper top label spacing
            val isComposerVisible = showTextComposer || stage is CommandStage.NeedsClarification
            AnimatedVisibility(visible = isComposerVisible) {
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
                            label = {
                                Text(
                                    if (liveState.connectionState == GeminiLiveConnectionState.LIVE) {
                                        "Message Gemini Live"
                                    } else {
                                        "Ask or command MAX"
                                    }
                                )
                            },
                            placeholder = {
                                Text("Add task, set reminder, log expense, search...")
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
                                .size(50.dp)
                                .testTag("command_send_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send command")
                        }
                    }
                }
            }

            // Hide bottom voice dock while typing with keyboard active so input field + floating label sit flush above IME
            AnimatedVisibility(visible = !(isKeyboardOpen && isComposerVisible)) {
                GeminiLiveControlDock(
                    connectionState = liveState.connectionState,
                    talkButtonState = resolveTalkButtonState(liveState, speechState, stage),
                    isTextOpen = showTextComposer,
                    isVoiceParsing = stage is CommandStage.Listening,
                    onToggleText = { showTextComposer = !showTextComposer },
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
private fun GoogleLiveStatusBar(
    authState: AuthUiState,
    isSigningIn: Boolean,
    liveState: GeminiLiveUiState,
    elapsedSeconds: Long,
    isOnline: Boolean,
    activeAiEngineLabel: String,
    onSignInGoogle: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Live status badge + clickable AI Engine indicator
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

        // Google Account Sign-In / Synced Account Pill right on Main Screen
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
private fun InteractiveVoiceAssistantStage(
    liveState: GeminiLiveUiState,
    speechState: SpeechState,
    commandStage: CommandStage,
    latestMonitorAnnouncement: String?,
    privateMode: Boolean,
    isOnline: Boolean,
    onStartGeminiLive: () -> Unit,
    onTogglePauseLive: () -> Unit,
    onStopGeminiLive: () -> Unit,
    onSwitchToListening: () -> Unit,
    onSpeakBriefing: () -> Unit,
    onSelectVoice: (String) -> Unit
) {
    var previewState by remember { mutableStateOf<TalkButtonState?>(null) }
    val orbInteraction = remember { MutableInteractionSource() }
    val isPressed by orbInteraction.collectIsPressedAsState()

    val isLive = liveState.connectionState == GeminiLiveConnectionState.LIVE
    val isConnecting = liveState.connectionState == GeminiLiveConnectionState.CONNECTING
    val isPaused = liveState.connectionState == GeminiLiveConnectionState.PAUSED
    val isLiveProcessing = isLive && (liveState.voicePhase == VoiceInteractionPhase.PROCESSING || liveState.isProcessing)
    val isActivelySpeaking = (isLive && liveState.voicePhase == VoiceInteractionPhase.SPEAKING) || speechState.isSpeaking
    val isActivelyListening = (isLive && liveState.voicePhase == VoiceInteractionPhase.LISTENING) || speechState.isListening

    // Real runtime state takes precedence whenever active; when idle, user can also preview states
    val runtimeState = resolveTalkButtonState(liveState, speechState, commandStage)
    LaunchedEffect(runtimeState) {
        if (runtimeState != TalkButtonState.IDLE) {
            previewState = null
        }
    }
    val effectiveState = if (runtimeState != TalkButtonState.IDLE) runtimeState else (previewState ?: TalkButtonState.IDLE)

    val anim = rememberTalkButtonAnimationController(
        state = effectiveState,
        isPressed = isPressed,
        isPaused = isPaused,
        pausedBaseColor = MaterialTheme.colorScheme.outline
    )

    val isListeningVisual = effectiveState == TalkButtonState.LISTENING
    val isProcessingVisual = effectiveState == TalkButtonState.PROCESSING

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(
            width = if (effectiveState != TalkButtonState.IDLE) 1.5.dp else 1.dp,
            color = anim.borderColor
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 3-State Interactive Switcher & Live Indicator: Idle | Listening | Processing
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("voice_mode_switcher")
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        Triple(TalkButtonState.IDLE, Icons.Rounded.GraphicEq, "mode_pill_idle"),
                        Triple(TalkButtonState.LISTENING, Icons.Rounded.Mic, "mode_pill_listening"),
                        Triple(TalkButtonState.PROCESSING, Icons.Rounded.AutoAwesome, "mode_pill_processing")
                    ).forEach { (pillState, pillIcon, tag) ->
                        val selected = effectiveState == pillState
                        val pillAccent by animateColorAsState(
                            targetValue = when (pillState) {
                                TalkButtonState.IDLE -> MaterialTheme.colorScheme.secondary
                                TalkButtonState.LISTENING -> MaterialTheme.colorScheme.primary
                                TalkButtonState.PROCESSING -> MaterialTheme.colorScheme.tertiary
                            },
                            animationSpec = tween(300),
                            label = "pillAccent_${pillState.name}"
                        )
                        Surface(
                            onClick = {
                                when (pillState) {
                                    TalkButtonState.IDLE -> {
                                        previewState = TalkButtonState.IDLE
                                        if (isLive || isConnecting) onStopGeminiLive()
                                    }
                                    TalkButtonState.LISTENING -> {
                                        previewState = TalkButtonState.LISTENING
                                        if (isActivelySpeaking) {
                                            onSwitchToListening()
                                        }
                                    }
                                    TalkButtonState.PROCESSING -> {
                                        previewState = TalkButtonState.PROCESSING
                                        if (!isLive && !speechState.isSpeaking && commandStage !is CommandStage.Processing) {
                                            onSpeakBriefing()
                                        }
                                    }
                                }
                            },
                            color = if (selected) pillAccent.copy(alpha = 0.22f) else Color.Transparent,
                            shape = RoundedCornerShape(999.dp),
                            border = if (selected) BorderStroke(1.dp, pillAccent.copy(alpha = 0.75f)) else null,
                            modifier = Modifier.testTag(tag)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = pillIcon,
                                    contentDescription = "${pillState.displayLabel} state",
                                    tint = if (selected) pillAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = pillState.displayLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // State-Driven Animated Talk Button Canvas + Interactive Spring Target
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseR = size.minDimension * 0.31f * anim.effectiveScale

                    // 1. Ambient radial halo that morphs smoothly with state color & scale
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                anim.coreColor.copy(alpha = anim.glowAlpha),
                                anim.accentColor.copy(alpha = anim.glowAlpha * 0.42f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.minDimension * 0.54f * anim.stateScale
                        ),
                        radius = size.minDimension * 0.54f * anim.stateScale,
                        center = center
                    )

                    // 2. Listening expanding sonar radar rings (runs only when active, zero idle overhead)
                    if (anim.listeningSonarAlpha > 0.01f) {
                        for (ring in 0 until 2) {
                            val t = (anim.radarProgress + ring / 2f) % 1f
                            val radius = baseR * 0.94f + t * (size.minDimension * 0.32f)
                            val alpha = (1f - t) * 0.62f * anim.listeningSonarAlpha
                            drawCircle(
                                color = (if (ring % 2 == 0) anim.coreColor else anim.accentColor).copy(alpha = alpha),
                                radius = radius,
                                center = center,
                                style = Stroke(width = anim.ringStrokeDp.dp.toPx())
                            )
                        }
                        val dotCount = 6
                        val orbitR = baseR * 1.16f
                        for (d in 0 until dotCount) {
                            val angle = anim.wavePhase + d * (2f * PI.toFloat() / dotCount)
                            val dx = center.x + cos(angle) * orbitR
                            val dy = center.y + sin(angle) * orbitR
                            drawCircle(
                                color = anim.accentColor.copy(alpha = 0.82f * anim.listeningSonarAlpha),
                                radius = (if (isListeningVisual) 3.5.dp else 2.dp).toPx(),
                                center = Offset(dx, dy)
                            )
                        }
                    }

                    // 3. Processing orbital sweep arcs (clean & lightweight)
                    if (anim.processingOrbitAlpha > 0.01f) {
                        val orbitRadius = baseR * 1.22f
                        val arcTopLeft = Offset(center.x - orbitRadius, center.y - orbitRadius)
                        val arcSize = Size(orbitRadius * 2f, orbitRadius * 2f)

                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    anim.coreColor.copy(alpha = 0.90f * anim.processingOrbitAlpha),
                                    anim.accentColor.copy(alpha = 0.95f * anim.processingOrbitAlpha)
                                ),
                                center = center
                            ),
                            startAngle = anim.orbitAngleDegrees,
                            sweepAngle = 210f,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                        )

                        val innerOrbitR = baseR * 1.07f
                        drawArc(
                            color = anim.highlightColor.copy(alpha = 0.75f * anim.processingOrbitAlpha),
                            startAngle = -anim.orbitAngleDegrees * 1.35f,
                            sweepAngle = 115f,
                            useCenter = false,
                            topLeft = Offset(center.x - innerOrbitR, center.y - innerOrbitR),
                            size = Size(innerOrbitR * 2f, innerOrbitR * 2f),
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // 4. Core iridescent talk orb driven smoothly by controller colors & scale
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(anim.highlightColor, anim.coreColor, anim.deepColor),
                            center = Offset(center.x - baseR * 0.24f, center.y - baseR * 0.24f),
                            radius = baseR * 1.28f
                        ),
                        radius = baseR * 0.88f,
                        center = center
                    )

                    // 5. Crisp inner rim highlight
                    drawCircle(
                        color = Color.White.copy(alpha = if (effectiveState == TalkButtonState.IDLE) 0.28f else 0.45f),
                        radius = baseR * 0.88f,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )

                    // 6. Live harmonic equalizer bars inside core during Processing/Speaking
                    if (isProcessingVisual && !isConnecting && commandStage !is CommandStage.Processing) {
                        val barCount = 7
                        val spacing = 7.5.dp.toPx()
                        val startX = center.x - ((barCount - 1) * spacing) / 2f
                        for (b in 0 until barCount) {
                            val distFromCenter = kotlin.math.abs(b - (barCount - 1) / 2f) / ((barCount - 1) / 2f)
                            val bell = 1f - distFromCenter * 0.50f
                            val wave = (sin(anim.wavePhase * 3.0f + b * 0.9f) + 1f) / 2f
                            val h = (10.dp.toPx() + 26.dp.toPx() * wave * bell) * anim.processingOrbitAlpha
                            drawLine(
                                color = Color.White.copy(alpha = 0.95f * anim.processingOrbitAlpha),
                                start = Offset(startX + b * spacing, center.y - h / 2f),
                                end = Offset(startX + b * spacing, center.y + h / 2f),
                                strokeWidth = 3.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                    val orbIconTint = if (effectiveState == TalkButtonState.LISTENING && !isPaused) {
                        Color.Black
                    } else {
                        Color.White
                    }
                    FilledIconButton(
                    onClick = {
                        when {
                            isConnecting -> onStopGeminiLive()
                            (isActivelySpeaking || isLiveProcessing) && isLive -> onSwitchToListening()
                            speechState.isSpeaking -> onSwitchToListening()
                            isLive || isPaused -> onTogglePauseLive()
                            previewState == TalkButtonState.PROCESSING -> onSpeakBriefing()
                            else -> onStartGeminiLive()
                        }
                    },
                    interactionSource = orbInteraction,
                    modifier = Modifier
                        .size(116.dp)
                        .scale(anim.stateScale * anim.pressScale)
                        .testTag("voice_orb_button"),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = orbIconTint
                    )
                ) {
                    AnimatedContent(
                        targetState = Triple(effectiveState, isPaused, isConnecting || commandStage is CommandStage.Processing),
                        transitionSpec = {
                            (fadeIn(tween(220)) + scaleIn(initialScale = 0.82f, animationSpec = spring(dampingRatio = 0.7f)))
                                .togetherWith(fadeOut(tween(180)) + scaleOut(targetScale = 0.82f))
                        },
                        label = "talkOrbIconTransition"
                    ) { (btnState, paused, spinning) ->
                        when {
                            spinning -> CircularProgressIndicator(
                                modifier = Modifier.size(36.dp),
                                strokeWidth = 3.2.dp,
                                color = Color.White
                            )
                            paused -> Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = "Resume Gemini Live",
                                modifier = Modifier.size(44.dp)
                            )
                            btnState == TalkButtonState.PROCESSING -> Unit // Equalizer renders cleanly inside the orb
                            btnState == TalkButtonState.LISTENING -> Icon(
                                Icons.Rounded.Mic,
                                contentDescription = "Listening — tap to pause or stop",
                                modifier = Modifier.size(44.dp)
                            )
                            else -> Icon(
                                Icons.Rounded.Mic,
                                contentDescription = "Idle — tap to start talking with MAX",
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                }
            }

            // Live State Badge Pill
            Surface(
                color = anim.coreColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, anim.coreColor.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("talk_state_indicator_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(anim.coreColor)
                    )
                    Text(
                        text = if (isPaused) "PAUSED" else effectiveState.badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        fontWeight = FontWeight.Bold,
                        color = anim.coreColor
                    )
                }
            }

            // Dynamic Status Headline & Subline
            val headline = when {
                isConnecting -> "Connecting to Gemini Live..."
                isLiveProcessing -> "MAX is thinking & running tools..."
                commandStage is CommandStage.Processing -> "Processing your command..."
                isPaused -> "Voice assistant paused"
                isActivelySpeaking -> "MAX is speaking..."
                isActivelyListening -> "Listening to you..."
                isProcessingVisual -> "Processing & Voice Briefing"
                isListeningVisual -> "Ready to listen live"
                else -> "Tap to talk live with MAX"
            }
            val subline = when {
                !isOnline && !isProcessingVisual -> "Offline — tap Processing for a local briefing, or use Tasks & Tools."
                privateMode -> "Private Mode active • Spoken TTS is muted."
                isLiveProcessing -> "Tap the orb or Interrupt anytime to redirect MAX."
                commandStage is CommandStage.Processing -> "Validating intent and preparing safe actions."
                isActivelySpeaking && isLive -> "Mic is echo-shielded while MAX speaks — tap orb or Interrupt to speak over MAX."
                speechState.isSpeaking -> "Speaking your live activity status — tap orb to stop."
                isActivelyListening -> "Speak naturally: add tasks, mark reminders done, search, or open any tool."
                isProcessingVisual -> "Tap the orb for a spoken briefing of tasks, countdowns, and completions."
                else -> "Tap the orb for Go Live, or use the mic button below for multi-intent voice parsing."
            }

            Text(
                text = headline,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = subline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            // Live Real-Time Caption Bubble (Listening draft or Speaking subtitle)
            val activeCaption = when {
                speechState.isSpeaking && speechState.spokenText.isNotBlank() -> speechState.spokenText
                isActivelySpeaking && liveState.liveOutputDraft.isNotBlank() -> liveState.liveOutputDraft
                isActivelyListening && liveState.liveInputDraft.isNotBlank() -> liveState.liveInputDraft
                !isLive && !latestMonitorAnnouncement.isNullOrBlank() && isProcessingVisual -> latestMonitorAnnouncement
                else -> null
            }
            AnimatedVisibility(visible = activeCaption != null) {
                Surface(
                    color = anim.coreColor.copy(alpha = 0.13f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, anim.coreColor.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_voice_caption_strip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isProcessingVisual) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = anim.coreColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = activeCaption.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isActivelySpeaking || isLiveProcessing) {
                            TextButton(
                                onClick = onSwitchToListening,
                                modifier = Modifier.testTag("interrupt_to_listen_button")
                            ) {
                                Text("Interrupt", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Voice persona selector chips (while idle)
            if (liveState.connectionState == GeminiLiveConnectionState.IDLE ||
                liveState.connectionState == GeminiLiveConnectionState.ERROR
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    liveVoices.forEach { voice ->
                        FilterChip(
                            selected = liveState.selectedVoice == voice,
                            onClick = { onSelectVoice(voice) },
                            label = {
                                Text(
                                    voice.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("voice_chip_${voice.lowercase()}")
                        )
                    }
                }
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
    onOpenAiMemory: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Quick Actions",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionCard(
                icon = Icons.Rounded.TravelExplore,
                title = "AI Web Search",
                subtitle = "Live Google answers",
                onClick = onOpenWebSearch,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_card_web_search")
            )
            QuickActionCard(
                icon = Icons.Rounded.AutoFixHigh,
                title = "Image Studio",
                subtitle = "Create & edit photos",
                onClick = onOpenImageStudio,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_card_image_studio")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionCard(
                icon = Icons.Rounded.TaskAlt,
                title = "Tasks & Reminders",
                subtitle = "$activeTaskAndReminderCount active items",
                onClick = onOpenTasks,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_card_tasks")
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

@Composable
private fun LiveActivityMonitorCard(
    monitorState: ActivityMonitorState,
    onToggleMonitoring: (Boolean) -> Unit,
    onSpeakBriefing: () -> Unit,
    onFinishNow: (MonitoredActivityItem) -> Unit,
    onUndo: (String) -> Unit,
    onDismissCompleted: (String) -> Unit,
    onOpenTasks: () -> Unit
) {
    val dotAlpha = if (monitorState.isEnabled) 1f else 0.4f
    val completedGreen = Color(0xFF10B981)
    var showAllActive by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (monitorState.isEnabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activity_monitor_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                if (monitorState.isEnabled) {
                                    completedGreen.copy(alpha = dotAlpha)
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            )
                    )
                    Column {
                        Text(
                            text = "Activity Monitor",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (monitorState.isEnabled) {
                                "Watching ${monitorState.activeItems.size} active • reminds continuously until you confirm completion"
                            } else {
                                "Monitoring paused"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onSpeakBriefing,
                    modifier = Modifier.testTag("monitor_speak_briefing_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Speak live activity briefing",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Switch(
                    checked = monitorState.isEnabled,
                    onCheckedChange = onToggleMonitoring,
                    modifier = Modifier.testTag("monitor_enable_switch")
                )
            }

            // Active Monitored Activities list
            if (monitorState.activeItems.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Rounded.DoneAll,
                                contentDescription = null,
                                tint = completedGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "All clear! No pending tasks, reminders, or timers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onOpenTasks) {
                            Text("Add")
                        }
                    }
                }
            } else {
                val displayed = remember(monitorState.activeItems, showAllActive) {
                    if (showAllActive) monitorState.activeItems else monitorState.activeItems.take(4)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    displayed.forEach { item ->
                        androidx.compose.runtime.key(item.id) {
                            MonitoredActivityRow(
                                item = item,
                                onFinishNow = { onFinishNow(item) }
                            )
                        }
                    }
                    if (monitorState.activeItems.size > 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { showAllActive = !showAllActive },
                                modifier = Modifier.testTag("monitor_toggle_expand_button")
                            ) {
                                Text(
                                    if (showAllActive) "Show less" else "Expand all ${monitorState.activeItems.size} active items"
                                )
                            }
                            TextButton(onClick = onOpenTasks) {
                                Text("Open Tasks")
                            }
                        }
                    }
                }
            }

            // Recently Finished & Flagged COMPLETED Banner Stack
            if (monitorState.recentlyCompleted.isNotEmpty()) {
                val displayedCompleted = remember(monitorState.recentlyCompleted) {
                    monitorState.recentlyCompleted.take(3)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Finished & Flagged Completed",
                        style = MaterialTheme.typography.labelMedium,
                        color = completedGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                    displayedCompleted.forEach { notice ->
                        androidx.compose.runtime.key(notice.id) {
                            CompletedActivityRow(
                                notice = notice,
                                accentGreen = completedGreen,
                                onUndo = notice.undoOperationId?.let { opId -> { onUndo(opId) } },
                                onDismiss = { onDismissCompleted(notice.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonitoredActivityRow(
    item: MonitoredActivityItem,
    onFinishNow: () -> Unit
) {
    val icon = when (item.kind) {
        MonitoredActivityKind.TASK -> Icons.Rounded.TaskAlt
        MonitoredActivityKind.REMINDER -> Icons.Rounded.Alarm
        MonitoredActivityKind.FOCUS -> Icons.Rounded.Timer
        MonitoredActivityKind.SHOPPING -> Icons.Rounded.ShoppingCart
    }
    val containerColor = if (item.isUrgent) {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monitored_item_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = item.kind.name,
                tint = if (item.isUrgent) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = if (item.isUrgent) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                },
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = item.countdownLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = if (item.isUrgent) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            IconButton(
                onClick = onFinishNow,
                modifier = Modifier.testTag("monitor_finish_${item.id}")
            ) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Mark ${item.title} completed now",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CompletedActivityRow(
    notice: CompletedActivityNotice,
    accentGreen: Color,
    onUndo: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    Surface(
        color = accentGreen.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentGreen.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("completed_notice_${notice.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = "Completed",
                tint = accentGreen,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = notice.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = accentGreen,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "COMPLETED",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "Finished • removed from active • ${formatShortTime(notice.completedAtUtc)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onUndo != null) {
                TextButton(onClick = onUndo) {
                    Text("Undo", style = MaterialTheme.typography.labelMedium)
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Dismiss completed notice",
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun GeminiLiveControlDock(
    connectionState: GeminiLiveConnectionState,
    talkButtonState: TalkButtonState,
    isTextOpen: Boolean,
    isVoiceParsing: Boolean,
    onToggleText: () -> Unit,
    onStartVoiceCommand: () -> Unit,
    onStartLive: () -> Unit,
    onTogglePause: () -> Unit,
    onEndLive: () -> Unit
) {
    val isActive = connectionState == GeminiLiveConnectionState.LIVE ||
        connectionState == GeminiLiveConnectionState.PAUSED ||
        connectionState == GeminiLiveConnectionState.CONNECTING
    val dockInteraction = remember { MutableInteractionSource() }
    val dockPressed by dockInteraction.collectIsPressedAsState()
    val dockAnim = rememberTalkButtonAnimationController(
        state = talkButtonState,
        isPressed = dockPressed,
        isPaused = connectionState == GeminiLiveConnectionState.PAUSED,
        pausedBaseColor = MaterialTheme.colorScheme.outline,
        animateContinuous = false
    )

    Surface(
        tonalElevation = 4.dp,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Text composer toggle
            FilledTonalIconButton(
                onClick = onToggleText,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("live_toggle_text_button"),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = if (isTextOpen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Icon(
                    Icons.Rounded.Keyboard,
                    contentDescription = if (isTextOpen) "Hide keyboard input" else "Type command"
                )
            }

            if (!isActive) {
                // Big Primary Talk pill button driven by TalkButtonAnimationController
                Button(
                    onClick = onStartLive,
                    interactionSource = dockInteraction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = dockAnim.coreColor,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .height(54.dp)
                        .scale(dockAnim.stateScale * dockAnim.pressScale)
                        .testTag("go_live_button"),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    when (talkButtonState) {
                        TalkButtonState.PROCESSING -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.4.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Processing...", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        TalkButtonState.LISTENING -> {
                            Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Listening...", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        TalkButtonState.IDLE -> {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Go Live", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Single-shot Voice Multi-Intent Command Mic button
                FilledTonalIconButton(
                    onClick = onStartVoiceCommand,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("voice_command_mic_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (isVoiceParsing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (isVoiceParsing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = if (isVoiceParsing) Icons.Rounded.Close else Icons.Rounded.Mic,
                        contentDescription = if (isVoiceParsing) "Cancel voice command" else "Speak multi-intent voice command"
                    )
                }
            } else {
                // Pause / Mute Live Audio button
                FilledTonalIconButton(
                    onClick = onTogglePause,
                    enabled = connectionState != GeminiLiveConnectionState.CONNECTING,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("live_pause_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (connectionState == GeminiLiveConnectionState.PAUSED) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (connectionState == GeminiLiveConnectionState.PAUSED) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                ) {
                    Icon(
                        imageVector = if (connectionState == GeminiLiveConnectionState.PAUSED) Icons.Rounded.MicOff else Icons.Rounded.Pause,
                        contentDescription = if (connectionState == GeminiLiveConnectionState.PAUSED) "Resume Live mic" else "Pause Live mic"
                    )
                }

                // End Gemini Live Session button
                FilledIconButton(
                    onClick = onEndLive,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("live_end_button"),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = "End Gemini Live session")
                }
            }
        }
    }
}

@Composable
private fun LiveTranscriptBubble(
    item: LiveTranscriptItem,
    onUndo: (String) -> Unit
) {
    when (item.speaker) {
        LiveSpeaker.USER -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                    modifier = Modifier.widthIn(max = 300.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = "You",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        )
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
        LiveSpeaker.ASSISTANT -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.widthIn(max = 320.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = "MAX Live",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        LiveSpeaker.SYSTEM -> {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = item.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.operationId != null) {
                        TextButton(onClick = { onUndo(item.operationId) }) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Undo")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StructuredCommandStagePanel(
    stage: CommandStage,
    partialVoiceText: String,
    onCancelListening: () -> Unit,
    onStopClick: () -> Unit,
    onSubmitCommand: (String) -> Unit,
    onToggleProposal: (String) -> Unit,
    onEditProposalTitle: (String, String) -> Unit,
    onEditProposalAmount: (String, String) -> Unit,
    onShiftProposalReminderMinutes: (String, Int) -> Unit,
    onConfirmBatch: () -> Unit,
    onResetStage: () -> Unit,
    onUndoOperation: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenManualTasks: () -> Unit
) {
    when (stage) {
        CommandStage.Idle -> Unit
        CommandStage.Listening -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("voice_command_listening_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Listening for multi-intent voice command...", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = partialVoiceText.ifBlank { "Speak naturally — e.g. \"Add task finish report and remind me in 20 minutes\"" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = onCancelListening) { Text("Cancel") }
                }
            }
        }
        is CommandStage.Processing -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Interpreting command...", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "\"${stage.utterance}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = onStopClick) { Text("Stop") }
                }
            }
        }
        is CommandStage.NeedsClarification -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Quick Clarification", style = MaterialTheme.typography.labelLarge)
                    Text(stage.question, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onResetStage) { Text("Dismiss") }
                }
            }
        }
        is CommandStage.Preview -> {
            PreviewBatchCard(
                stage = stage,
                onToggleProposal = onToggleProposal,
                onEditProposalTitle = onEditProposalTitle,
                onEditProposalAmount = onEditProposalAmount,
                onShiftProposalReminderMinutes = onShiftProposalReminderMinutes,
                onConfirmBatch = onConfirmBatch,
                onCancel = onResetStage
            )
        }
        is CommandStage.Executing -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 3.dp)
                    Text(stage.summary, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        is CommandStage.Result -> {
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
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stage.batch.headline, style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = onResetStage) { Text("Done") }
                    }
                    stage.batch.outcomes.forEach { outcome ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (outcome.status) {
                                    ActionOutcomeStatus.SUCCEEDED -> Icons.Rounded.Check
                                    ActionOutcomeStatus.FAILED -> Icons.Rounded.ErrorOutline
                                    ActionOutcomeStatus.SKIPPED -> Icons.Rounded.Close
                                },
                                contentDescription = outcome.status.name,
                                tint = when (outcome.status) {
                                    ActionOutcomeStatus.SUCCEEDED -> MaterialTheme.colorScheme.primary
                                    ActionOutcomeStatus.FAILED -> MaterialTheme.colorScheme.error
                                    ActionOutcomeStatus.SKIPPED -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(outcome.summary, style = MaterialTheme.typography.bodyMedium)
                                outcome.errorDetail?.let { err ->
                                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                            if (outcome.reversible && outcome.operationId != null) {
                                TextButton(onClick = { onUndoOperation(outcome.operationId) }) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Undo")
                                }
                            }
                        }
                    }
                }
            }
        }
        is CommandStage.Error -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Could not complete (${stage.error.code})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = stage.error.userMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!stage.lastUtterance.isNullOrBlank()) {
                            Button(onClick = { onSubmitCommand(stage.lastUtterance) }) { Text("Retry") }
                        }
                        OutlinedButton(onClick = onOpenManualTasks) { Text("Add Manually") }
                        if (stage.error.code == "MAX-E-POLICY-002") {
                            TextButton(onClick = onOpenSettings) { Text("Privacy Settings") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewBatchCard(
    stage: CommandStage.Preview,
    onToggleProposal: (String) -> Unit,
    onEditProposalTitle: (String, String) -> Unit,
    onEditProposalAmount: (String, String) -> Unit,
    onShiftProposalReminderMinutes: (String, Int) -> Unit,
    onConfirmBatch: () -> Unit,
    onCancel: () -> Unit
) {
    val selectedCount = stage.proposals.count { it.selected }
    val hasBlockingErrors = stage.proposals.any { it.selected && it.validationError != null }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Review & Confirm", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text("${stage.proposals.size} proposed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(stage.assistantReply, style = MaterialTheme.typography.bodyMedium)
            stage.proposals.forEach { proposal ->
                ProposalEditableCard(
                    proposal = proposal,
                    onToggle = { onToggleProposal(proposal.proposalId) },
                    onEditTitle = { onEditProposalTitle(proposal.proposalId, it) },
                    onEditAmount = { onEditProposalAmount(proposal.proposalId, it) },
                    onShiftMinutes = { onShiftProposalReminderMinutes(proposal.proposalId, it) }
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("preview_cancel_button")
                ) { Text("Cancel") }
                Button(
                    onClick = onConfirmBatch,
                    enabled = selectedCount > 0 && !hasBlockingErrors,
                    modifier = Modifier.weight(1.4f).height(48.dp).testTag("preview_confirm_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply ($selectedCount)")
                }
            }
        }
    }
}

@Composable
private fun ProposalEditableCard(
    proposal: ProposedAction,
    onToggle: () -> Unit,
    onEditTitle: (String) -> Unit,
    onEditAmount: (String) -> Unit,
    onShiftMinutes: (Int) -> Unit
) {
    val spec = ToolRegistry.specs[proposal.toolName]
    val confidencePct = (proposal.confidence * 100.0).roundToInt()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (proposal.validationError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = proposal.selected, onCheckedChange = { onToggle() })
                Column(modifier = Modifier.weight(1f)) {
                    Text(spec?.displayTitle ?: proposal.toolName, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text("${spec?.riskClass?.label ?: "Action"} • $confidencePct% confidence", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (spec?.riskClass == RiskClass.SENSITIVE_DEVICE_ACTION) {
                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(8.dp)) {
                        Text("Confirm", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
            }
            if (proposal.toolName != ToolRegistry.UNDO_OPERATION && proposal.toolName != ToolRegistry.DAILY_OVERVIEW) {
                OutlinedTextField(
                    value = proposal.title,
                    onValueChange = onEditTitle,
                    label = { Text("Title / Target") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (proposal.toolName == ToolRegistry.RECORD_EXPENSE || proposal.toolName == ToolRegistry.UPDATE_EXPENSE) {
                OutlinedTextField(
                    value = proposal.amountInr?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "",
                    onValueChange = onEditAmount,
                    label = { Text("Amount (INR ₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (proposal.toolName == ToolRegistry.CAPTURE_REMINDER || proposal.toolName == ToolRegistry.UPDATE_REMINDER) {
                val timeDisplay = proposal.triggerAtUtc?.let { formatShortTime(it) } ?: proposal.triggerHumanLabel.ifBlank { "In 1 hour" }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("When: $timeDisplay", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onShiftMinutes(15) }) { Text("+15m") }
                        TextButton(onClick = { onShiftMinutes(60) }) { Text("+1h") }
                    }
                }
            }
            if (proposal.validationError != null) {
                Text(proposal.validationError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun ActionReceiptRow(
    receipt: ActionReceiptEntity,
    onUndo: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = receipt.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (receipt.status == "UNDONE") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${receipt.targetEntityType} • ${receipt.status} • ${formatShortTime(receipt.createdAtUtc)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (receipt.reversible && receipt.status == "SUCCEEDED") {
                TextButton(
                    onClick = onUndo,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("receipt_undo_${receipt.operationId}")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo action", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Undo")
                }
            }
        }
    }
}
