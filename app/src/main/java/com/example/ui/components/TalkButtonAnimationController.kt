package com.example.ui.components

import androidx.compose.animation.animateColor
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
import androidx.compose.animation.core.updateTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.example.data.remote.GeminiLiveConnectionState
import com.example.data.remote.GeminiLiveUiState
import com.example.data.remote.VoiceInteractionPhase
import com.example.platform.SpeechState
import com.example.ui.CommandStage
import kotlin.math.PI

/**
 * Canonical visual states for MAX's interactive Talk button.
 */
enum class TalkButtonState(
    val displayLabel: String,
    val badgeText: String
) {
    IDLE("Idle", "IDLE"),
    LISTENING("Listening", "LISTENING"),
    PROCESSING("Processing", "PROCESSING")
}

/**
 * Resolves the real runtime state of the Talk button from Gemini Live,
 * local Speech/TTS, and structured command processing pipelines.
 */
fun resolveTalkButtonState(
    liveState: GeminiLiveUiState,
    speechState: SpeechState,
    commandStage: CommandStage
): TalkButtonState {
    val isConnecting = liveState.connectionState == GeminiLiveConnectionState.CONNECTING
    val isLive = liveState.connectionState == GeminiLiveConnectionState.LIVE
    val isCommandProcessing = commandStage is CommandStage.Processing ||
        commandStage is CommandStage.Executing ||
        (isLive && (liveState.voicePhase == VoiceInteractionPhase.PROCESSING || liveState.isProcessing))
    val isSpeakingOutput = (isLive && liveState.voicePhase == VoiceInteractionPhase.SPEAKING) ||
        speechState.isSpeaking
    val isListeningInput = (isLive && liveState.voicePhase == VoiceInteractionPhase.LISTENING) ||
        speechState.isListening ||
        commandStage is CommandStage.Listening

    return when {
        isConnecting || isCommandProcessing || isSpeakingOutput -> TalkButtonState.PROCESSING
        isListeningInput -> TalkButtonState.LISTENING
        else -> TalkButtonState.IDLE
    }
}

/**
 * Snapshot of animated visual values produced by [rememberTalkButtonAnimationController].
 * Drives smooth scaling, color morphing, halo glow, sonar rings, and orbital processing arcs.
 */
@Immutable
data class TalkButtonVisualFrame(
    val state: TalkButtonState,
    val effectiveScale: Float,
    val stateScale: Float,
    val pressScale: Float,
    val pulseFactor: Float,
    val coreColor: Color,
    val accentColor: Color,
    val deepColor: Color,
    val highlightColor: Color,
    val borderColor: Color,
    val glowAlpha: Float,
    val ringStrokeDp: Float,
    val listeningSonarAlpha: Float,
    val processingOrbitAlpha: Float,
    val wavePhase: Float,
    val radarProgress: Float,
    val orbitAngleDegrees: Float
)

/**
 * State-driven animation controller for the Talk button.
 *
 * Uses Compose's [updateTransition] to coordinate smooth spring scaling and color
 * transitions across [TalkButtonState.IDLE], [TalkButtonState.LISTENING], and
 * [TalkButtonState.PROCESSING], paired with continuous phase animations for live
 * sonar waves and orbital processing arcs.
 */
@Composable
fun rememberTalkButtonAnimationController(
    state: TalkButtonState,
    isPressed: Boolean,
    isPaused: Boolean = false,
    pausedBaseColor: Color = Color(0xFF78909C)
): TalkButtonVisualFrame {
    val transition = updateTransition(
        targetState = state,
        label = "TalkButtonStateTransition"
    )

    // Distinct luxury palettes per state:
    // Idle       -> Brushed Obsidian & Platinum Silver
    // Listening  -> Luminous Porcelain White & Sterling Silver
    // Processing -> Luxury Champagne Gold & Burnished Bronze
    val idleCore = Color(0xFF2A2A32)
    val idleAccent = Color(0xFFD4D4DC)
    val idleDeep = Color(0xFF08080A)
    val idleHighlight = Color(0xFF6E6E7C)

    val listeningCore = Color(0xFFE8E8F0)
    val listeningAccent = Color(0xFFFFFFFF)
    val listeningDeep = Color(0xFF3E3E48)
    val listeningHighlight = Color(0xFFFFFFFF)

    val processingCore = Color(0xFFB8922A)
    val processingAccent = Color(0xFFE8CE7A)
    val processingDeep = Color(0xFF2E2206)
    val processingHighlight = Color(0xFFFFF2C6)

    val colorSpec = tween<Color>(durationMillis = 420, easing = FastOutSlowInEasing)
    val scaleSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
    val floatTween = tween<Float>(durationMillis = 360, easing = FastOutSlowInEasing)

    val coreColor by transition.animateColor(
        transitionSpec = { colorSpec },
        label = "talkCoreColor"
    ) { target ->
        if (isPaused) pausedBaseColor
        else when (target) {
            TalkButtonState.IDLE -> idleCore
            TalkButtonState.LISTENING -> listeningCore
            TalkButtonState.PROCESSING -> processingCore
        }
    }

    val accentColor by transition.animateColor(
        transitionSpec = { colorSpec },
        label = "talkAccentColor"
    ) { target ->
        if (isPaused) pausedBaseColor.copy(alpha = 0.7f)
        else when (target) {
            TalkButtonState.IDLE -> idleAccent
            TalkButtonState.LISTENING -> listeningAccent
            TalkButtonState.PROCESSING -> processingAccent
        }
    }

    val deepColor by transition.animateColor(
        transitionSpec = { colorSpec },
        label = "talkDeepColor"
    ) { target ->
        if (isPaused) Color(0xFF1F1F24)
        else when (target) {
            TalkButtonState.IDLE -> idleDeep
            TalkButtonState.LISTENING -> listeningDeep
            TalkButtonState.PROCESSING -> processingDeep
        }
    }

    val highlightColor by transition.animateColor(
        transitionSpec = { colorSpec },
        label = "talkHighlightColor"
    ) { target ->
        if (isPaused) Color(0xFF8E8E98)
        else when (target) {
            TalkButtonState.IDLE -> idleHighlight
            TalkButtonState.LISTENING -> listeningHighlight
            TalkButtonState.PROCESSING -> processingHighlight
        }
    }

    val stateScale by transition.animateFloat(
        transitionSpec = { scaleSpring },
        label = "talkStateScale"
    ) { target ->
        when (target) {
            TalkButtonState.IDLE -> 1.00f
            TalkButtonState.LISTENING -> 1.11f
            TalkButtonState.PROCESSING -> 0.96f
        }
    }

    val glowAlpha by transition.animateFloat(
        transitionSpec = { floatTween },
        label = "talkGlowAlpha"
    ) { target ->
        if (isPaused) 0.16f
        else when (target) {
            TalkButtonState.IDLE -> 0.24f
            TalkButtonState.LISTENING -> 0.48f
            TalkButtonState.PROCESSING -> 0.42f
        }
    }

    val ringStrokeDp by transition.animateFloat(
        transitionSpec = { floatTween },
        label = "talkRingStroke"
    ) { target ->
        when (target) {
            TalkButtonState.IDLE -> 1.8f
            TalkButtonState.LISTENING -> 3.0f
            TalkButtonState.PROCESSING -> 3.4f
        }
    }

    val listeningSonarAlpha by transition.animateFloat(
        transitionSpec = { floatTween },
        label = "talkListeningSonarAlpha"
    ) { target ->
        when (target) {
            TalkButtonState.IDLE -> 0.30f
            TalkButtonState.LISTENING -> 1.00f
            TalkButtonState.PROCESSING -> 0.0f
        }
    }

    val processingOrbitAlpha by transition.animateFloat(
        transitionSpec = { floatTween },
        label = "talkProcessingOrbitAlpha"
    ) { target ->
        when (target) {
            TalkButtonState.IDLE -> 0.0f
            TalkButtonState.LISTENING -> 0.0f
            TalkButtonState.PROCESSING -> 1.0f
        }
    }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "talkPressScale"
    )

    val pulseAmplitude by transition.animateFloat(
        transitionSpec = { floatTween },
        label = "talkPulseAmplitude"
    ) { target ->
        if (isPaused) 0.01f
        else when (target) {
            TalkButtonState.IDLE -> 0.025f
            TalkButtonState.LISTENING -> 0.070f
            TalkButtonState.PROCESSING -> 0.045f
        }
    }

    val infinite = rememberInfiniteTransition(label = "talkButtonInfinite")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "talkWavePhase"
    )
    val radarProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "talkRadarProgress"
    )
    val orbitAngleDegrees by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "talkOrbitAngle"
    )
    val rawPulse: State<Float> = infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "talkRawPulse"
    )

    val pulseFactor = 1f + rawPulse.value * pulseAmplitude
    val effectiveScale = stateScale * pressScale * pulseFactor

    val borderColor = accentColor.copy(
        alpha = when (state) {
            TalkButtonState.IDLE -> 0.28f
            TalkButtonState.LISTENING -> 0.72f
            TalkButtonState.PROCESSING -> 0.74f
        }
    )

    return TalkButtonVisualFrame(
        state = state,
        effectiveScale = effectiveScale,
        stateScale = stateScale,
        pressScale = pressScale,
        pulseFactor = pulseFactor,
        coreColor = coreColor,
        accentColor = accentColor,
        deepColor = deepColor,
        highlightColor = highlightColor,
        borderColor = borderColor,
        glowAlpha = glowAlpha,
        ringStrokeDp = ringStrokeDp,
        listeningSonarAlpha = listeningSonarAlpha,
        processingOrbitAlpha = processingOrbitAlpha,
        wavePhase = wavePhase,
        radarProgress = radarProgress,
        orbitAngleDegrees = orbitAngleDegrees
    )
}
