package com.example.ui.components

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

private val IdleCore = Color(0xFF211F1F)
private val IdleAccent = Color(0xFFC9C6C2)
private val IdleDeep = Color(0xFF0F0E0E)
private val IdleHighlight = Color(0xFF93908D)

private val ListeningCore = Color(0xFFC9C6C2)
private val ListeningAccent = Color(0xFFE6E1E1)
private val ListeningDeep = Color(0xFF211F1F)
private val ListeningHighlight = Color(0xFFFFFFFF)

private val ProcessingCore = Color(0xFF93908D)
private val ProcessingAccent = Color(0xFFC9C6C2)
private val ProcessingDeep = Color(0xFF1D1B1B)
private val ProcessingHighlight = Color(0xFFE6E1E1)

/**
 * Fast, lightweight state-driven animation controller for the Talk button.
 *
 * Avoids heavy multi-node `updateTransition` overhead on initial startup frame while preserving
 * smooth state transitions and draw-phase-only continuous animations during Listening/Processing.
 */
@Composable
fun rememberTalkButtonAnimationController(
    state: TalkButtonState,
    isPressed: Boolean,
    isPaused: Boolean = false,
    pausedBaseColor: Color = Color(0xFF78909C),
    animateContinuous: Boolean = true
): TalkButtonVisualFrame {
    val targetCore = if (isPaused) pausedBaseColor else when (state) {
        TalkButtonState.IDLE -> IdleCore
        TalkButtonState.LISTENING -> ListeningCore
        TalkButtonState.PROCESSING -> ProcessingCore
    }
    val targetAccent = if (isPaused) pausedBaseColor.copy(alpha = 0.7f) else when (state) {
        TalkButtonState.IDLE -> IdleAccent
        TalkButtonState.LISTENING -> ListeningAccent
        TalkButtonState.PROCESSING -> ProcessingAccent
    }
    val deepColor = if (isPaused) Color(0xFF1F1F24) else when (state) {
        TalkButtonState.IDLE -> IdleDeep
        TalkButtonState.LISTENING -> ListeningDeep
        TalkButtonState.PROCESSING -> ProcessingDeep
    }
    val highlightColor = if (isPaused) Color(0xFF8E8E98) else when (state) {
        TalkButtonState.IDLE -> IdleHighlight
        TalkButtonState.LISTENING -> ListeningHighlight
        TalkButtonState.PROCESSING -> ProcessingHighlight
    }
    val targetStateScale = when (state) {
        TalkButtonState.IDLE -> 1.00f
        TalkButtonState.LISTENING -> 1.09f
        TalkButtonState.PROCESSING -> 0.97f
    }

    var hasLeftIdle by remember { mutableStateOf(state != TalkButtonState.IDLE || isPaused) }
    if (state != TalkButtonState.IDLE || isPaused) {
        hasLeftIdle = true
    }

    val coreColor: Color
    val accentColor: Color
    val stateScale: Float
    val listeningSonarAlpha: Float
    val processingOrbitAlpha: Float

    if (animateContinuous && hasLeftIdle) {
        val colorSpec = tween<Color>(durationMillis = 320, easing = FastOutSlowInEasing)
        val floatSpec = tween<Float>(durationMillis = 280, easing = FastOutSlowInEasing)
        coreColor = animateColorAsState(targetCore, colorSpec, label = "talkCoreColor").value
        accentColor = animateColorAsState(targetAccent, colorSpec, label = "talkAccentColor").value
        stateScale = animateFloatAsState(
            targetValue = targetStateScale,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "talkStateScale"
        ).value
        listeningSonarAlpha = animateFloatAsState(
            targetValue = if (state == TalkButtonState.LISTENING) 1f else 0f,
            animationSpec = floatSpec,
            label = "talkSonarAlpha"
        ).value
        processingOrbitAlpha = animateFloatAsState(
            targetValue = if (state == TalkButtonState.PROCESSING) 1f else 0f,
            animationSpec = floatSpec,
            label = "talkOrbitAlpha"
        ).value
    } else {
        coreColor = targetCore
        accentColor = targetAccent
        stateScale = targetStateScale
        listeningSonarAlpha = if (state == TalkButtonState.LISTENING) 1f else 0f
        processingOrbitAlpha = if (state == TalkButtonState.PROCESSING) 1f else 0f
    }

    val pressScale = if (isPressed) 0.92f else 1.0f

    val glowAlpha = if (isPaused) 0.14f else when (state) {
        TalkButtonState.IDLE -> 0.22f
        TalkButtonState.LISTENING -> 0.45f
        TalkButtonState.PROCESSING -> 0.40f
    }
    val ringStrokeDp = when (state) {
        TalkButtonState.IDLE -> 1.6f
        TalkButtonState.LISTENING -> 2.8f
        TalkButtonState.PROCESSING -> 3.2f
    }
    val pulseAmplitude = if (isPaused) 0f else when (state) {
        TalkButtonState.IDLE -> 0f
        TalkButtonState.LISTENING -> 0.055f
        TalkButtonState.PROCESSING -> 0.035f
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
