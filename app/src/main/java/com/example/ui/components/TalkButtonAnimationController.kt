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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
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
 * Zero-jank animated frame produced by [rememberTalkButtonAnimationController].
 *
 * Continuous motion states ([wavePhaseState], [radarProgressState], [orbitAngleState],
 * [pulseFactorState]) are held as [State] objects so Canvas/graphicsLayer draw blocks read them
 * strictly in the draw phase without triggering 60fps composition-phase recompositions.
 * In IDLE state, no infinite animations run at all for silky-smooth scrolling.
 */
@Stable
class TalkButtonVisualFrame(
    val state: TalkButtonState,
    val stateScale: Float,
    val pressScale: Float,
    val coreColor: Color,
    val accentColor: Color,
    val deepColor: Color,
    val highlightColor: Color,
    val borderColor: Color,
    val glowAlpha: Float,
    val ringStrokeDp: Float,
    val listeningSonarAlpha: Float,
    val processingOrbitAlpha: Float,
    val wavePhaseState: State<Float>,
    val radarProgressState: State<Float>,
    val orbitAngleState: State<Float>,
    val rawPulseState: State<Float>,
    val pulseAmplitude: Float
) {
    val pulseFactor: Float
        get() = 1f + rawPulseState.value * pulseAmplitude

    val effectiveScale: Float
        get() = stateScale * pressScale * pulseFactor

    val wavePhase: Float
        get() = wavePhaseState.value

    val radarProgress: Float
        get() = radarProgressState.value

    val orbitAngleDegrees: Float
        get() = orbitAngleState.value
}

/**
 * State-driven animation controller for the Talk button.
 *
 * Uses Compose's [updateTransition] for smooth spring scaling & color transitions across
 * [TalkButtonState.IDLE], [TalkButtonState.LISTENING], and [TalkButtonState.PROCESSING].
 * Only activates continuous phase animation when [animateContinuous] is true AND the button
 * is actively Listening or Processing (not Idle/Paused), keeping scrolling buttery smooth.
 */
@Composable
fun rememberTalkButtonAnimationController(
    state: TalkButtonState,
    isPressed: Boolean,
    isPaused: Boolean = false,
    pausedBaseColor: Color = Color(0xFF78909C),
    animateContinuous: Boolean = true
): TalkButtonVisualFrame {
    val transition = updateTransition(
        targetState = state,
        label = "TalkButtonStateTransition"
    )

    // Distinct palettes per state:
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

    val colorSpec = tween<Color>(durationMillis = 360, easing = FastOutSlowInEasing)
    val scaleSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
    val floatTween = tween<Float>(durationMillis = 300, easing = FastOutSlowInEasing)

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
            TalkButtonState.LISTENING -> 1.09f
            TalkButtonState.PROCESSING -> 0.97f
        }
    }

    val glowAlpha by transition.animateFloat(
        transitionSpec = { floatTween },
        label = "talkGlowAlpha"
    ) { target ->
        if (isPaused) 0.14f
        else when (target) {
            TalkButtonState.IDLE -> 0.22f
            TalkButtonState.LISTENING -> 0.45f
            TalkButtonState.PROCESSING -> 0.40f
        }
    }

    val ringStrokeDp by transition.animateFloat(
        transitionSpec = { floatTween },
        label = "talkRingStroke"
    ) { target ->
        when (target) {
            TalkButtonState.IDLE -> 1.6f
            TalkButtonState.LISTENING -> 2.8f
            TalkButtonState.PROCESSING -> 3.2f
        }
    }

    val listeningSonarAlpha by transition.animateFloat(
        transitionSpec = { floatTween },
        label = "talkListeningSonarAlpha"
    ) { target ->
        when (target) {
            TalkButtonState.IDLE -> 0.0f
            TalkButtonState.LISTENING -> 1.0f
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
        targetValue = if (isPressed) 0.92f else 1.0f,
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
        if (isPaused) 0f
        else when (target) {
            TalkButtonState.IDLE -> 0f
            TalkButtonState.LISTENING -> 0.055f
            TalkButtonState.PROCESSING -> 0.035f
        }
    }

    val staticZero = remember { mutableFloatStateOf(0f) }
    val runActiveLoop = animateContinuous && !isPaused && state != TalkButtonState.IDLE

    val wavePhaseState: State<Float>
    val radarProgressState: State<Float>
    val orbitAngleState: State<Float>
    val rawPulseState: State<Float>

    if (runActiveLoop) {
        val infinite = rememberInfiniteTransition(label = "talkButtonInfinite")
        wavePhaseState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "talkWavePhase"
        )
        radarProgressState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "talkRadarProgress"
        )
        orbitAngleState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "talkOrbitAngle"
        )
        rawPulseState = infinite.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "talkRawPulse"
        )
    } else {
        wavePhaseState = staticZero
        radarProgressState = staticZero
        orbitAngleState = staticZero
        rawPulseState = staticZero
    }

    val borderColor = accentColor.copy(
        alpha = when (state) {
            TalkButtonState.IDLE -> 0.24f
            TalkButtonState.LISTENING -> 0.68f
            TalkButtonState.PROCESSING -> 0.70f
        }
    )

    return TalkButtonVisualFrame(
        state = state,
        stateScale = stateScale,
        pressScale = pressScale,
        coreColor = coreColor,
        accentColor = accentColor,
        deepColor = deepColor,
        highlightColor = highlightColor,
        borderColor = borderColor,
        glowAlpha = glowAlpha,
        ringStrokeDp = ringStrokeDp,
        listeningSonarAlpha = listeningSonarAlpha,
        processingOrbitAlpha = processingOrbitAlpha,
        wavePhaseState = wavePhaseState,
        radarProgressState = radarProgressState,
        orbitAngleState = orbitAngleState,
        rawPulseState = rawPulseState,
        pulseAmplitude = pulseAmplitude
    )
}
