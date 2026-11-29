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
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.GeminiLiveConnectionState
import com.example.data.remote.GeminiLiveUiState
import com.example.data.remote.LiveSpeaker
import com.example.data.remote.LiveTranscriptItem
import com.example.data.remote.VoiceInteractionPhase
import com.example.platform.SpeechState
import com.example.ui.CommandStage
import com.example.ui.components.TalkButtonState
import com.example.ui.components.rememberTalkButtonAnimationController
import com.example.ui.components.resolveTalkButtonState
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val liveVoices = listOf("AOEDE", "KORE", "FENRIR", "PUCK")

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
                        val pillAccent = when (pillState) {
                            TalkButtonState.IDLE -> MaterialTheme.colorScheme.secondary
                            TalkButtonState.LISTENING -> MaterialTheme.colorScheme.primary
                            TalkButtonState.PROCESSING -> MaterialTheme.colorScheme.tertiary
                        }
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

            // State-Driven Animated Talk Button Canvas + Interactive Target
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseR = size.minDimension * 0.31f * anim.effectiveScale

                    // 1. Ambient radial halo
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

                    // 2. Listening expanding sonar radar rings (runs only when active)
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

                    // 3. Processing orbital sweep arcs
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

                    // 4. Core iridescent talk orb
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
                val spinning = isConnecting || commandStage is CommandStage.Processing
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
                    when {
                        spinning -> CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            strokeWidth = 3.2.dp,
                            color = Color.White
                        )
                        isPaused -> Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = "Resume Gemini Live",
                            modifier = Modifier.size(44.dp)
                        )
                        effectiveState == TalkButtonState.PROCESSING -> Unit
                        effectiveState == TalkButtonState.LISTENING -> Icon(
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
