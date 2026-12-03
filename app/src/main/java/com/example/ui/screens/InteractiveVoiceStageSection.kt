package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.GeminiLiveConnectionState
import com.example.data.remote.GeminiLiveUiState
import com.example.data.remote.LiveSpeaker
import com.example.data.remote.LiveTranscriptItem
import com.example.data.remote.VoiceInteractionPhase
import com.example.platform.SpeechState
import com.example.ui.CommandStage
import com.example.ui.components.ObserveAiProcessingHapticEffect
import com.example.ui.components.TalkButtonState
import com.example.ui.components.rememberTalkButtonAnimationController
import com.example.ui.components.rememberVoiceHapticController
import com.example.ui.components.resolveTalkButtonState
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val liveVoices = listOf("AOEDE", "KORE", "FENRIR", "PUCK")
private val OrbRingRatios = floatArrayOf(0.96f, 0.81f, 0.66f)
private val OrbRingAlphas = floatArrayOf(0.18f, 0.28f, 0.42f)
private val EqualizerBaseHeightsDp = floatArrayOf(14f, 26f, 36f, 22f, 12f)
private val MetallicRingColors = listOf(Color(0xFF2B2A2A), Color(0xFF141313))
private val IdleCoreGradientColors = listOf(Color(0xFF2B2A2A), Color(0xFF1D1B1B), Color(0xFF0F0E0E))
private val ActiveCoreGradientColors = listOf(Color(0xFF363434), Color(0xFF1D1B1B), Color(0xFF0F0E0E))
private val IdleBacklightColors = listOf(
    Color(0xFFC9C6C2).copy(alpha = 0.14f),
    Color(0xFF93908D).copy(alpha = 0.08f),
    Color.Transparent
)
private val ActiveBacklightColors = listOf(
    Color(0xFFC9C6C2).copy(alpha = 0.24f),
    Color(0xFF93908D).copy(alpha = 0.08f),
    Color.Transparent
)

@Composable
internal fun InteractiveVoiceAssistantStage(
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
    val haptics = rememberVoiceHapticController()
    var triggeredOnOrbPress by remember { mutableStateOf(false) }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            triggeredOnOrbPress = true
            haptics.onVoiceInputPressed()
        }
    }

    val isLive = liveState.connectionState == GeminiLiveConnectionState.LIVE
    val isConnecting = liveState.connectionState == GeminiLiveConnectionState.CONNECTING
    val isPaused = liveState.connectionState == GeminiLiveConnectionState.PAUSED
    val isLiveProcessing = isLive && (liveState.voicePhase == VoiceInteractionPhase.PROCESSING || liveState.isProcessing)
    val isActivelySpeaking = (isLive && liveState.voicePhase == VoiceInteractionPhase.SPEAKING) || speechState.isSpeaking
    val isActivelyListening = (isLive && liveState.voicePhase == VoiceInteractionPhase.LISTENING) || speechState.isListening

    val runtimeState = resolveTalkButtonState(liveState, speechState, commandStage)
    LaunchedEffect(runtimeState) {
        if (runtimeState != TalkButtonState.IDLE) {
            previewState = null
        }
    }
    val effectiveState = if (runtimeState != TalkButtonState.IDLE) runtimeState else (previewState ?: TalkButtonState.IDLE)

    ObserveAiProcessingHapticEffect(
        isProcessing = effectiveState == TalkButtonState.PROCESSING ||
            isLiveProcessing ||
            commandStage is CommandStage.Processing
    )

    val anim = rememberTalkButtonAnimationController(
        state = effectiveState,
        isPressed = isPressed,
        isPaused = isPaused,
        pausedBaseColor = MaterialTheme.colorScheme.outline
    )

    val isListeningVisual = effectiveState == TalkButtonState.LISTENING
    val isProcessingVisual = effectiveState == TalkButtonState.PROCESSING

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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Concentric Ambient Sound Rings + Central Metallic Voice Orb (code_0ae7758b.html & code_06c1640a.html)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension * 0.48f
                val baseR = size.minDimension * 0.30f * anim.effectiveScale

                // 1. Soft radial obsidian-stone backlight glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (effectiveState == TalkButtonState.IDLE) IdleBacklightColors else ActiveBacklightColors,
                        center = center,
                        radius = maxR * 1.15f
                    ),
                    radius = maxR * 1.15f,
                    center = center
                )

                // 2. Three concentric sound rings matching code_06c1640a.html (280/236/192 proportions)
                val sonarStepPx = 10.dp.toPx() * anim.listeningSonarAlpha
                for (i in OrbRingRatios.indices) {
                    val dynamicOffset = if (anim.listeningSonarAlpha > 0.01f) {
                        val t = (anim.radarProgress + i * 0.33f) % 1f
                        t * sonarStepPx
                    } else {
                        0f
                    }
                    drawCircle(
                        color = Color(0xFF484740).copy(alpha = OrbRingAlphas[i]),
                        radius = maxR * OrbRingRatios[i] + dynamicOffset,
                        center = center,
                        style = Stroke(width = (1.1f + i * 0.25f).dp.toPx())
                    )
                }

                // 3. Processing orbital sweep arcs
                if (anim.processingOrbitAlpha > 0.01f) {
                    val orbitRadius = baseR * 1.24f
                    val arcTopLeft = Offset(center.x - orbitRadius, center.y - orbitRadius)
                    val arcSize = Size(orbitRadius * 2f, orbitRadius * 2f)

                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                anim.coreColor.copy(alpha = 0.85f * anim.processingOrbitAlpha),
                                anim.accentColor.copy(alpha = 0.95f * anim.processingOrbitAlpha)
                            ),
                            center = center
                        ),
                        startAngle = anim.orbitAngleDegrees,
                        sweepAngle = 210f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // 4. Outer metallic ring container (#211F1F -> #141313)
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = MetallicRingColors,
                        start = Offset(center.x - baseR, center.y - baseR),
                        end = Offset(center.x + baseR, center.y + baseR)
                    ),
                    radius = baseR * 1.05f,
                    center = center
                )
                drawCircle(
                    color = Color(0xFFC9C6C2).copy(alpha = if (effectiveState == TalkButtonState.IDLE) 0.22f else 0.45f),
                    radius = baseR * 1.05f,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )

                // 5. Inner recessed orb core (#2B2A2A -> #1D1B1B)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (isListeningVisual) ActiveCoreGradientColors else IdleCoreGradientColors,
                        center = Offset(center.x - baseR * 0.2f, center.y - baseR * 0.2f),
                        radius = baseR * 0.95f
                    ),
                    radius = baseR * 0.78f,
                    center = center
                )
                drawCircle(
                    color = Color(0xFF484740).copy(alpha = 0.55f),
                    radius = baseR * 0.78f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // 6. Live harmonic equalizer bars inside core when listening or processing (code_06c1640a.html)
                if ((isListeningVisual || isProcessingVisual) && !isConnecting) {
                    val barCount = 5
                    val spacing = 10.dp.toPx()
                    val startX = center.x - ((barCount - 1) * spacing) / 2f
                    val verticalOffsetPx = 6.dp.toPx()
                    val barStrokePx = 4.5.dp.toPx()
                    for (b in 0 until barCount) {
                        val wave = if (anim.wavePhase != 0f) {
                            0.75f + 0.45f * ((sin(anim.wavePhase * 2.6f + b * 0.95f) + 1f) / 2f)
                        } else {
                            1f
                        }
                        val h = (EqualizerBaseHeightsDp[b].dp.toPx() * wave)
                        drawLine(
                            color = if (b == 2) Color(0xFFE6E1E1) else Color(0xFFC9C6C2).copy(alpha = 0.85f),
                            start = Offset(startX + b * spacing, center.y - h / 2f - verticalOffsetPx),
                            end = Offset(startX + b * spacing, center.y + h / 2f - verticalOffsetPx),
                            strokeWidth = barStrokePx,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            val spinning = isConnecting || commandStage is CommandStage.Processing
            FilledIconButton(
                onClick = {
                    if (!triggeredOnOrbPress) {
                        haptics.onVoiceInputPressed()
                    }
                    triggeredOnOrbPress = false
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
                    .size(124.dp)
                    .graphicsLayer {
                        val s = anim.stateScale * anim.pressScale
                        scaleX = s
                        scaleY = s
                    }
                    .testTag("voice_orb_button"),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = Color(0xFFE6E1E1)
                )
            ) {
                when {
                    spinning -> CircularProgressIndicator(
                        modifier = Modifier.size(34.dp),
                        strokeWidth = 3.dp,
                        color = Color(0xFFE6E1E1)
                    )
                    isPaused -> Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "Resume Gemini Live",
                        modifier = Modifier.size(40.dp)
                    )
                    isListeningVisual || isProcessingVisual -> Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 22.dp)
                    ) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = "Active voice waveform",
                            tint = Color(0xFFC9C6C2).copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    else -> Icon(
                        Icons.Rounded.Mic,
                        contentDescription = "Idle — tap to start talking with MAX",
                        tint = Color(0xFFE6E1E1),
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
        }

        // Waveform Preset & State Switcher Pill Bar: [ Pulse (Idle) | Fluid (Listening) | Ripple (Processing) ]
        // Preserves mode_pill_idle, mode_pill_listening, mode_pill_processing test tags!
        Surface(
            color = Color(0xFF1D1B1B).copy(alpha = 0.92f),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier.testTag("voice_mode_switcher")
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    Triple(TalkButtonState.IDLE, Icons.Rounded.Tune, "Pulse" to "mode_pill_idle"),
                    Triple(TalkButtonState.LISTENING, Icons.Rounded.Waves, "Fluid" to "mode_pill_listening"),
                    Triple(TalkButtonState.PROCESSING, Icons.Rounded.RadioButtonChecked, "Ripple" to "mode_pill_processing")
                ).forEach { (pillState, pillIcon, labelAndTag) ->
                    val (presetLabel, tag) = labelAndTag
                    val selected = effectiveState == pillState
                    Surface(
                        onClick = {
                            when (pillState) {
                                TalkButtonState.IDLE -> {
                                    haptics.onVoiceInputPressed()
                                    previewState = TalkButtonState.IDLE
                                    if (isLive || isConnecting) onStopGeminiLive()
                                }
                                TalkButtonState.LISTENING -> {
                                    haptics.onVoiceInputPressed()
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
                        color = if (selected) Color(0xFF2B2A2A) else Color.Transparent,
                        shape = RoundedCornerShape(999.dp),
                        border = if (selected) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                        } else {
                            null
                        },
                        modifier = Modifier.testTag(tag)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = pillIcon,
                                contentDescription = "${pillState.displayLabel} ($presetLabel) state",
                                tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = presetLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Status Indicator Pill ("00:00 · Active" or "MAX is listening...")
        val timerFormatted = remember(elapsedSeconds) {
            val mm = elapsedSeconds / 60
            val ss = elapsedSeconds % 60
            String.format(Locale.US, "%02d:%02d", mm, ss)
        }
        val statusPillText = when {
            isConnecting -> "Connecting..."
            isPaused -> "Paused · $timerFormatted"
            isActivelySpeaking -> "MAX is speaking..."
            isActivelyListening || isListeningVisual -> "MAX is listening..."
            isProcessingVisual -> "Synthesizing response..."
            isLive -> "$timerFormatted · Active"
            else -> "00:00 · Active"
        }

        Surface(
            color = Color(0xFF211F1F),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier.testTag("talk_state_indicator_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = statusPillText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Headline & Latency Subline
        val headline = when {
            isConnecting -> "Connecting to MAX"
            isLiveProcessing || commandStage is CommandStage.Processing -> "Understanding your request"
            isPaused -> "Voice assistant paused"
            isActivelySpeaking -> "MAX is responding"
            isActivelyListening || isListeningVisual -> "MAX is listening..."
            isProcessingVisual -> "Understanding your request"
            else -> "Talk to MAX"
        }
        Text(
            text = headline,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (!isOnline) {
                    "Offline Local Engine • Instant response"
                } else if (privateMode) {
                    "Private Mode • Spoken output muted"
                } else {
                    "Gemini 2.5 Pro Live  •  120ms latency"
                },
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.4.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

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
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("live_voice_caption_strip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isProcessingVisual) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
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

@Composable
internal fun GeminiLiveControlDock(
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
    val haptics = rememberVoiceHapticController()
    var triggeredOnDockPress by remember { mutableStateOf(false) }

    LaunchedEffect(dockPressed) {
        if (dockPressed) {
            triggeredOnDockPress = true
            haptics.onVoiceInputPressed()
        }
    }

    val dockAnim = rememberTalkButtonAnimationController(
        state = talkButtonState,
        isPressed = dockPressed,
        isPaused = connectionState == GeminiLiveConnectionState.PAUSED,
        pausedBaseColor = MaterialTheme.colorScheme.outline,
        animateContinuous = false
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xFF211F1F).copy(alpha = 0.94f),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = onToggleText,
                    modifier = Modifier
                        .size(46.dp)
                        .testTag("live_toggle_text_button"),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (isTextOpen) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color(0xFF1D1B1B)
                        },
                        contentColor = if (isTextOpen) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                ) {
                    Icon(
                        Icons.Rounded.Keyboard,
                        contentDescription = if (isTextOpen) "Hide keyboard input" else "Type command",
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (!isActive) {
                    Button(
                        onClick = {
                            if (!triggeredOnDockPress) {
                                haptics.onVoiceInputPressed()
                            }
                            triggeredOnDockPress = false
                            onStartLive()
                        },
                        interactionSource = dockInteraction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .height(50.dp)
                            .graphicsLayer {
                                val s = dockAnim.stateScale * dockAnim.pressScale
                                scaleX = s
                                scaleY = s
                            }
                            .testTag("go_live_button"),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
                    ) {
                        when (talkButtonState) {
                            TalkButtonState.PROCESSING -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Processing...", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            TalkButtonState.LISTENING -> {
                                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Listening...", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            TalkButtonState.IDLE -> {
                                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Go Live", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    FilledTonalIconButton(
                        onClick = {
                            haptics.onVoiceInputPressed()
                            onStartVoiceCommand()
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .testTag("voice_command_mic_button"),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (isVoiceParsing) MaterialTheme.colorScheme.primary else Color(0xFF1D1B1B),
                            contentColor = if (isVoiceParsing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Icon(
                            imageVector = if (isVoiceParsing) Icons.Rounded.Close else Icons.Rounded.GraphicEq,
                            contentDescription = if (isVoiceParsing) "Cancel voice command" else "Speak multi-intent voice command",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    FilledIconButton(
                        onClick = {
                            haptics.onVoiceInputPressed()
                            onTogglePause()
                        },
                        enabled = connectionState != GeminiLiveConnectionState.CONNECTING,
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("live_pause_button"),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = if (connectionState == GeminiLiveConnectionState.PAUSED) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = if (connectionState == GeminiLiveConnectionState.PAUSED) "Resume Live mic" else "Pause Live mic",
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    FilledIconButton(
                        onClick = {
                            haptics.onVoiceInputPressed()
                            onEndLive()
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .testTag("live_end_button"),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            Icons.Rounded.CallEnd,
                            contentDescription = "End Gemini Live session",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LiveErrorCard(
    errorMessage: String,
    onReconnectLive: () -> Unit,
    onUseText: () -> Unit
) {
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
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onReconnectLive) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reconnect Live")
                }
                OutlinedButton(onClick = onUseText) {
                    Text("Use Text")
                }
            }
        }
    }
}

@Composable
internal fun LiveTranscriptBubble(
    item: LiveTranscriptItem,
    onUndo: (String) -> Unit
) {
    when (item.speaker) {
        LiveSpeaker.USER -> {
            Surface(
                color = Color(0xFF1D1B1B),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Y",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Text(
                        text = "You: ${item.text}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        LiveSpeaker.ASSISTANT -> {
            Surface(
                color = Color(0xFF211F1F),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Text(
                        text = "MAX: ${item.text}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        LiveSpeaker.SYSTEM -> {
            Surface(
                color = Color(0xFF1D1B1B),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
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
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = item.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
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
