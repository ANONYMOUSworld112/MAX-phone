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
    val isCommandProcessing = commandStage is CommandStage.Processing
    val isSpeakingOutput = (isLive && liveState.voicePhase == VoiceInteractionPhase.SPEAKING) ||
        speechState.isSpeaking
    val isListeningInput = (isLive && liveState.voicePhase == VoiceInteractionPhase.LISTENING) ||
        speechState.isListening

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

    // Distinct palettes per state:
    // Idle       -> Calm Cyan-Teal
    // Listening  -> Energetic Electric Cyan + Emerald
    // Processing -> Luminous Indigo-Violet + Cyan-Amber
    val idleCore = Color(0xFF00ACC1)
    val idleAccent = Color(0xFF26C6DA)
    val idleDeep = Color(0xFF006064)
    val idleHighlight = Color(0xFFC8FAFF)

    val listeningCore = Color(0xFF00D4FF)
    val listeningAccent = Color(0xFF00E6A8)
    val listeningDeep = Color(0xFF00798C)
    val listeningHighlight = Color(0xFFD8FFF7)

    val processingCore = Color(0xFF7C4DFF)
    val processingAccent = Color(0xFF00E5FF)
    val processingDeep = Color(0xFF4527A0)
    val processingHighlight = Color(0xFFFFB74D)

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
        if (isPaused) Color(0xFF455A64)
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
        if (isPaused) Color(0xFFCFD8DC)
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

    val borderColor = coreColor.copy(
        alpha = when (state) {
            TalkButtonState.IDLE -> 0.36f
            TalkButtonState.LISTENING -> 0.78f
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
