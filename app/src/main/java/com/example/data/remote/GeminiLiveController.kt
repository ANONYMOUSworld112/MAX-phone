package com.example.data.remote

import android.Manifest
import android.annotation.SuppressLint
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.annotation.RequiresPermission
import com.example.core.MaxResult
import com.example.core.UserSessionContext
import com.example.data.history.IntentHistoryManager
import com.example.data.history.IntentSummary
import com.example.data.local.ConversationTurnEntity
import com.example.data.local.UserMemoryEntity
import com.example.data.local.VocabularyEntity
import com.example.platform.SpeechAndTtsController
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

private const val LIVE_TAG = "GeminiLiveController"

enum class GeminiLiveConnectionState {
    IDLE,
    CONNECTING,
    LIVE,
    PAUSED,
    ERROR
}

enum class VoiceInteractionPhase {
    IDLE,
    CONNECTING,
    LISTENING,
    PROCESSING,
    SPEAKING,
    PAUSED,
    ERROR
}

enum class LiveSpeaker { USER, ASSISTANT, SYSTEM }

data class LiveTranscriptItem(
    val id: String = UUID.randomUUID().toString(),
    val speaker: LiveSpeaker,
    val text: String,
    val timestampUtc: Long = System.currentTimeMillis(),
    val operationId: String? = null
)

data class GeminiLiveUiState(
    val connectionState: GeminiLiveConnectionState = GeminiLiveConnectionState.IDLE,
    val voicePhase: VoiceInteractionPhase = VoiceInteractionPhase.IDLE,
    val selectedVoice: String = "AOEDE",
    val isModelSpeaking: Boolean = false,
    val isProcessing: Boolean = false,
    val isInterrupted: Boolean = false,
    val activeBackendLabel: String = "FIREBASE AI",
    val statusHint: String = "",
    val sessionStartedAtUtc: Long = 0L,
    val transcripts: List<LiveTranscriptItem> = emptyList(),
    val liveInputDraft: String = "",
    val liveOutputDraft: String = "",
    val errorMessage: String? = null
)

data class LiveToolInvocation(
    val name: String,
    val args: Map<String, String>
)

data class ParsedLiveReply(
    val spokenReply: String,
    val actions: List<LiveToolInvocation>
)

/**
 * Concurrent, interruptible full-duplex conversational voice controller for MAX Go Live.
 *
 * Key guarantees:
 * - Uses supported `gemini-3.8-flash` (or user's Personal Gemini API Key via [AiBackendConfig])
 *   so Go Live works reliably with or without Google Login.
 * - Executes tool calls concurrently on `Dispatchers.IO` (never `runBlocking`).
 * - Supports true barge-in interruption (hands-free via AudioRecord VAD + instant tap):
 *   speaking mid-response cancels TTS & in-flight work, records interrupted context into
 *   session history, listens immediately, and responds by combining past messages with the
 *   current input.
 * - Exposes ALL app functions via voice actions.
 * - Never gets stuck in CONNECTING, LISTENING, PROCESSING, or SPEAKING thanks to generation
 *   tokens, speech-error auto-recovery, and TTS completion watchdogs.
 */
class GeminiLiveController(
    private val scope: CoroutineScope,
    private val speechController: SpeechAndTtsController,
    private val getAiBackendConfig: () -> AiBackendConfig = { AiBackendConfig() },
    private val getActiveAppStateSnapshot: () -> String = { "" },
    private val getHandsFreeBargeInEnabled: () -> Boolean = { true },
    private val onToolCall: suspend (name: String, args: Map<String, String>) -> Pair<String, String?>,
    private val onTurnPersisted: (sessionId: String, speaker: LiveSpeaker, text: String) -> Unit = { _, _, _ -> },
    private val onSessionEnded: (sessionId: String, capturedTurnCount: Int) -> Unit = { _, _ -> }
) {
    private val _uiState = MutableStateFlow(GeminiLiveUiState())
    val uiState: StateFlow<GeminiLiveUiState> = _uiState.asStateFlow()

    private val turnGeneration = AtomicLong(0L)
    private var activeTurnJob: Job? = null
    private var relistenJob: Job? = null

    private var activeSessionId: String = UUID.randomUUID().toString()
    private var sessionTurnCount: Int = 0
    private var currentSystemInstruction: String = ""
    private var currentTimezoneId: String = TimeZone.getDefault().id
    private val sessionHistory = mutableListOf<Pair<String, String>>() // ("user"|"model", text)
    private var consecutiveErrorCount = 0
    private val recentSpokenReplies = ArrayDeque<String>(3)
    @Volatile
    private var lastSpokenReplyText: String = ""
    @Volatile
    private var lastSpokenFinishedAtUtc: Long = 0L

    fun selectVoice(voiceName: String) {
        if (_uiState.value.connectionState == GeminiLiveConnectionState.IDLE ||
            _uiState.value.connectionState == GeminiLiveConnectionState.ERROR
        ) {
            _uiState.value = _uiState.value.copy(selectedVoice = voiceName)
        }
    }

    @SuppressLint("MissingPermission")
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun startLiveSession(
        userSession: UserSessionContext,
        vocabulary: List<VocabularyEntity>,
        memories: List<UserMemoryEntity> = emptyList(),
        recentTurns: List<ConversationTurnEntity> = emptyList(),
        recentIntentSummaries: List<IntentSummary> = emptyList(),
        timezoneId: String = TimeZone.getDefault().id,
        userProfilePrompt: String = "",
        sharedSessionId: String? = null
    ) {
        if (_uiState.value.connectionState == GeminiLiveConnectionState.CONNECTING ||
            _uiState.value.connectionState == GeminiLiveConnectionState.LIVE
        ) {
            return
        }

        cancelInFlightWork()
        activeSessionId = sharedSessionId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        sessionTurnCount = 0
        consecutiveErrorCount = 0
        lastSpokenReplyText = ""
        lastSpokenFinishedAtUtc = 0L
        synchronized(recentSpokenReplies) { recentSpokenReplies.clear() }
        currentTimezoneId = timezoneId
        synchronized(sessionHistory) {
            sessionHistory.clear()
            // Seed multi-turn context from the most recent persisted conversation turns (both LIVE and CHAT)
            recentTurns.take(12).reversed().forEach { turn ->
                val role = if (turn.speaker.equals("USER", ignoreCase = true)) "user" else "model"
                val formattedText = if (turn.speaker.equals("SYSTEM", ignoreCase = true)) {
                    "[Executed action: ${turn.text.take(260)}]"
                } else {
                    turn.text.take(260)
                }
                if (formattedText.isNotBlank()) {
                    sessionHistory.add(role to formattedText)
                }
            }
        }

        val seededTranscripts = if (recentTurns.isNotEmpty()) {
            recentTurns.take(40).reversed().map { turn ->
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
        } else {
            _uiState.value.transcripts
        }

        val backend = getAiBackendConfig()
        currentSystemInstruction = buildLiveSystemInstruction(
            userSession = userSession,
            vocabulary = vocabulary,
            memories = memories,
            recentIntentSummaries = recentIntentSummaries,
            timezoneId = timezoneId,
            userProfilePrompt = userProfilePrompt
        )

        _uiState.value = _uiState.value.copy(
            connectionState = GeminiLiveConnectionState.LIVE,
            voicePhase = VoiceInteractionPhase.LISTENING,
            isModelSpeaking = false,
            isProcessing = false,
            isInterrupted = false,
            activeBackendLabel = backend.activeBackendLabel,
            statusHint = "Listening — speak naturally or interrupt anytime",
            sessionStartedAtUtc = System.currentTimeMillis(),
            transcripts = seededTranscripts,
            errorMessage = null,
            liveInputDraft = "",
            liveOutputDraft = ""
        )

        speechController.ensureLoudSpeakerRoute()
        beginListeningTurn()
    }

    @SuppressLint("MissingPermission")
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun togglePause() {
        val current = _uiState.value.connectionState
        if (current == GeminiLiveConnectionState.LIVE) {
            turnGeneration.incrementAndGet()
            cancelInFlightWork()
            speechController.stopBargeInMonitor()
            speechController.stopListening()
            speechController.stopSpeaking()
            _uiState.value = _uiState.value.copy(
                connectionState = GeminiLiveConnectionState.PAUSED,
                voicePhase = VoiceInteractionPhase.PAUSED,
                isModelSpeaking = false,
                isProcessing = false,
                isInterrupted = false,
                statusHint = "Session paused — tap Resume to continue"
            )
        } else if (current == GeminiLiveConnectionState.PAUSED) {
            _uiState.value = _uiState.value.copy(
                connectionState = GeminiLiveConnectionState.LIVE,
                voicePhase = VoiceInteractionPhase.LISTENING,
                isModelSpeaking = false,
                isProcessing = false,
                isInterrupted = false,
                activeBackendLabel = getAiBackendConfig().activeBackendLabel,
                statusHint = "Resumed — listening now",
                errorMessage = null
            )
            speechController.ensureLoudSpeakerRoute()
            beginListeningTurn()
        }
    }

    /**
     * Immediately interrupts any active MAX reply or in-flight AI processing, records the
     * interrupted state into the multi-turn history, and opens the mic so the user's new
     * utterance is answered by combining all prior messages with the new input.
     */
    fun interruptAndListenNow() {
        val state = _uiState.value
        if (state.connectionState != GeminiLiveConnectionState.LIVE) return

        val wasInterruptingReply = state.isModelSpeaking || state.isProcessing
        val interruptedDraft = state.liveOutputDraft.trim()

        val generation = turnGeneration.incrementAndGet()
        cancelInFlightWork()
        speechController.stopBargeInMonitor()
        speechController.stopSpeaking()
        speechController.stopListening()

        if (wasInterruptingReply) {
            lastSpokenFinishedAtUtc = System.currentTimeMillis()
            if (interruptedDraft.isNotBlank()) {
                lastSpokenReplyText = interruptedDraft
                appendHistory("model", "[Interrupted by user mid-reply while saying: ${interruptedDraft.take(200)}]")
            }
        }

        _uiState.value = _uiState.value.copy(
            voicePhase = VoiceInteractionPhase.LISTENING,
            isModelSpeaking = false,
            isProcessing = false,
            isInterrupted = wasInterruptingReply,
            statusHint = if (wasInterruptingReply) "Interrupted — listening to you now…" else "Listening…",
            errorMessage = null
        )

        // Wait for acoustic speaker tail to fully decay after halting TTS so it never loops back into mic
        scheduleAutoRelisten(generation, delayMs = if (wasInterruptingReply) 450L else 80L)
    }

    fun switchToListeningMode() {
        interruptAndListenNow()
    }

    fun announceSystemEvent(message: String, operationId: String? = null) {
        if (message.isBlank()) return
        appendFinalTurn(LiveSpeaker.SYSTEM, message, operationId)
    }

    fun sendTextIntoLiveSession(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        if (_uiState.value.connectionState != GeminiLiveConnectionState.LIVE &&
            _uiState.value.connectionState != GeminiLiveConnectionState.PAUSED
        ) {
            return
        }

        // Barge-in if MAX was speaking or listening
        val wasInterrupting = _uiState.value.isModelSpeaking || _uiState.value.isProcessing
        val interruptedDraft = _uiState.value.liveOutputDraft.trim()
        val generation = turnGeneration.incrementAndGet()
        cancelInFlightWork()
        speechController.stopBargeInMonitor()
        speechController.stopSpeaking()
        speechController.stopListening()

        if (wasInterrupting && interruptedDraft.isNotBlank()) {
            appendHistory("model", "[Interrupted by user while saying: ${interruptedDraft.take(200)}]")
        }

        if (_uiState.value.connectionState == GeminiLiveConnectionState.PAUSED) {
            _uiState.value = _uiState.value.copy(connectionState = GeminiLiveConnectionState.LIVE)
        }

        launchUserTurn(trimmed, generation)
    }

    fun stopLiveSession() {
        turnGeneration.incrementAndGet()
        cancelInFlightWork()
        speechController.stopBargeInMonitor()
        speechController.stopListening()
        speechController.stopSpeaking()

        val endedSessionId = activeSessionId
        val capturedTurns = sessionTurnCount
        sessionTurnCount = 0

        _uiState.value = _uiState.value.copy(
            connectionState = GeminiLiveConnectionState.IDLE,
            voicePhase = VoiceInteractionPhase.IDLE,
            isModelSpeaking = false,
            isProcessing = false,
            isInterrupted = false,
            statusHint = "",
            liveInputDraft = "",
            liveOutputDraft = ""
        )

        if (capturedTurns > 0) {
            onSessionEnded(endedSessionId, capturedTurns)
        }
    }

    fun clearTranscripts() {
        synchronized(sessionHistory) { sessionHistory.clear() }
        _uiState.value = _uiState.value.copy(transcripts = emptyList(), errorMessage = null)
    }

    /**
     * Synchronizes the shared conversation history (from Room `conversation_turns`) into
     * this Live controller so any message or action executed in CHAT mode is immediately
     * part of the LIVE mode context and transcript timeline.
     */
    fun syncSharedConversationTurns(turnsDesc: List<ConversationTurnEntity>) {
        val chronological = turnsDesc.take(40).reversed()
        synchronized(sessionHistory) {
            sessionHistory.clear()
            chronological.takeLast(20).forEach { turn ->
                val role = if (turn.speaker.equals("USER", ignoreCase = true)) "user" else "model"
                val formattedText = if (turn.speaker.equals("SYSTEM", ignoreCase = true)) {
                    "[Executed action: ${turn.text.take(350)}]"
                } else {
                    turn.text.take(450)
                }
                if (formattedText.isNotBlank()) {
                    sessionHistory.add(role to formattedText)
                }
            }
        }
        val mappedTranscripts = chronological.map { turn ->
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
        _uiState.value = _uiState.value.copy(transcripts = mappedTranscripts)
    }

    /**
     * Automatically compacts and restores recent shared conversation context when a long Live
     * session crosses turn thresholds or recovers from a transient connection drop.
     */
    fun reconnectWithRestoredContext(turnsDesc: List<ConversationTurnEntity>) {
        syncSharedConversationTurns(turnsDesc)
        consecutiveErrorCount = 0
        if (_uiState.value.connectionState == GeminiLiveConnectionState.LIVE) {
            _uiState.value = _uiState.value.copy(
                statusHint = "Session context refreshed — listening…",
                errorMessage = null
            )
            scheduleAutoRelisten(turnGeneration.get(), delayMs = 350L)
        }
    }

    private fun beginListeningTurn() {
        if (_uiState.value.connectionState != GeminiLiveConnectionState.LIVE) return

        // Hard guard: never open the microphone while TTS is still actively speaking or draining
        if (_uiState.value.isModelSpeaking || speechController.isTtsAudioStillActive()) {
            scheduleAutoRelisten(turnGeneration.get(), delayMs = 900L)
            return
        }

        val generation = turnGeneration.incrementAndGet()
        relistenJob?.cancel()
        speechController.stopBargeInMonitor()

        _uiState.value = _uiState.value.copy(
            voicePhase = VoiceInteractionPhase.LISTENING,
            isModelSpeaking = false,
            isProcessing = false,
            activeBackendLabel = getAiBackendConfig().activeBackendLabel
        )

        speechController.startListening(
            onPartialResult = { partial ->
                if (generation != turnGeneration.get()) return@startListening
                if (_uiState.value.isModelSpeaking || speechController.isTtsAudioStillActive()) return@startListening
                val elapsedMs = minOf(
                    System.currentTimeMillis() - lastSpokenFinishedAtUtc,
                    speechController.millisSinceLastTtsEnded()
                )
                if (isEchoAgainstRecentReplies(partial, elapsedMs)) {
                    return@startListening
                }
                if (_uiState.value.connectionState == GeminiLiveConnectionState.LIVE) {
                    _uiState.value = _uiState.value.copy(
                        liveInputDraft = partial,
                        statusHint = "Hearing: \"$partial\""
                    )
                }
            },
            onFinalResult = { spoken ->
                if (generation != turnGeneration.get()) return@startListening
                if (_uiState.value.isModelSpeaking || speechController.isTtsAudioStillActive()) {
                    return@startListening
                }
                val elapsedMs = minOf(
                    System.currentTimeMillis() - lastSpokenFinishedAtUtc,
                    speechController.millisSinceLastTtsEnded()
                )
                if (isEchoAgainstRecentReplies(spoken, elapsedMs)) {
                    Log.d(LIVE_TAG, "Suppressed acoustic self-echo transcript: ${spoken.take(80)}")
                    _uiState.value = _uiState.value.copy(
                        liveInputDraft = "",
                        statusHint = "Listening… speak whenever you're ready"
                    )
                    scheduleAutoRelisten(generation, delayMs = 520L)
                    return@startListening
                }
                consecutiveErrorCount = 0
                if (_uiState.value.connectionState == GeminiLiveConnectionState.LIVE && spoken.isNotBlank()) {
                    launchUserTurn(spoken, generation)
                } else {
                    scheduleAutoRelisten(generation, delayMs = 350L)
                }
            },
            onError = { errorCode, message ->
                if (generation != turnGeneration.get()) return@startListening
                if (_uiState.value.connectionState != GeminiLiveConnectionState.LIVE) return@startListening

                when (errorCode) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        _uiState.value = _uiState.value.copy(
                            connectionState = GeminiLiveConnectionState.ERROR,
                            voicePhase = VoiceInteractionPhase.ERROR,
                            errorMessage = message,
                            statusHint = "Microphone permission required"
                        )
                    }
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        _uiState.value = _uiState.value.copy(
                            voicePhase = VoiceInteractionPhase.LISTENING,
                            statusHint = "Listening… speak whenever you're ready",
                            errorMessage = null
                        )
                        scheduleAutoRelisten(generation, delayMs = 400L)
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        scheduleAutoRelisten(generation, delayMs = 750L)
                    }
                    else -> {
                        consecutiveErrorCount++
                        if (consecutiveErrorCount <= 3) {
                            _uiState.value = _uiState.value.copy(
                                statusHint = "Reconnecting mic…",
                                errorMessage = null
                            )
                            scheduleAutoRelisten(generation, delayMs = 950L)
                        } else {
                            _uiState.value = _uiState.value.copy(
                                voicePhase = VoiceInteractionPhase.LISTENING,
                                errorMessage = message,
                                statusHint = "Tap the orb to resume listening or type below"
                            )
                        }
                    }
                }
            }
        )
    }

    private fun scheduleAutoRelisten(expectedGeneration: Long, delayMs: Long) {
        relistenJob?.cancel()
        relistenJob = scope.launch {
            delay(delayMs)
            if (expectedGeneration == turnGeneration.get() &&
                _uiState.value.connectionState == GeminiLiveConnectionState.LIVE &&
                !_uiState.value.isProcessing &&
                !_uiState.value.isModelSpeaking
            ) {
                beginListeningTurn()
            }
        }
    }

    private fun launchUserTurn(userText: String, generation: Long) {
        activeTurnJob?.cancel()
        relistenJob?.cancel()

        val cleanInput = userText.trim()
        if (cleanInput.isBlank()) {
            scheduleAutoRelisten(generation, 300L)
            return
        }

        appendFinalTurn(LiveSpeaker.USER, cleanInput)
        onTurnPersisted(activeSessionId, LiveSpeaker.USER, cleanInput)
        sessionTurnCount++

        val backendConfig = getAiBackendConfig()
        _uiState.value = _uiState.value.copy(
            voicePhase = VoiceInteractionPhase.PROCESSING,
            isProcessing = true,
            isModelSpeaking = false,
            isInterrupted = false,
            activeBackendLabel = backendConfig.activeBackendLabel,
            liveInputDraft = cleanInput,
            statusHint = "Processing your request…",
            errorMessage = null
        )

        // Enable concurrent barge-in even while MAX is thinking/processing!
        if (getHandsFreeBargeInEnabled()) {
            speechController.startBargeInMonitor(graceDelayMs = 350L) {
                if (generation == turnGeneration.get() &&
                    _uiState.value.connectionState == GeminiLiveConnectionState.LIVE
                ) {
                    interruptAndListenNow()
                }
            }
        }

        activeTurnJob = scope.launch {
            try {
                val appStateNow = getActiveAppStateSnapshot()
                val nowStr = SimpleDateFormat("EEEE, dd MMM yyyy h:mm a", Locale.getDefault())
                    .apply { timeZone = TimeZone.getTimeZone(currentTimezoneId) }
                    .format(Date())

                val turnPrompt = """
                    Current local time: $nowStr ($currentTimezoneId).
                    Live App State (active & overdue tasks, reminders, shopping, focus timer):
                    ${appStateNow.ifBlank { "No active items." }}
                    
                    User just said:
                    <<<
                    $cleanInput
                    >>>
                    
                    Combine all prior conversation turns above (including any interrupted context) with what the user just said, execute every requested app function via the `actions` array, and reply naturally in `spokenReply`.
                """.trimIndent()

                val historySnapshot = synchronized(sessionHistory) { sessionHistory.toList() }

                val rawJsonResult = withTimeout(45_000L) {
                    requestLiveReply(
                        backendConfig = backendConfig,
                        systemInstruction = currentSystemInstruction,
                        history = historySnapshot,
                        turnPrompt = turnPrompt
                    )
                }

                // If user interrupted while AI was responding, drop this stale reply cleanly
                if (generation != turnGeneration.get() || _uiState.value.connectionState != GeminiLiveConnectionState.LIVE) {
                    return@launch
                }

                when (rawJsonResult) {
                    is MaxResult.Failure -> {
                        val errMsg = rawJsonResult.error.userMessage
                        _uiState.value = _uiState.value.copy(
                            isProcessing = false,
                            voicePhase = VoiceInteractionPhase.LISTENING,
                            errorMessage = errMsg,
                            statusHint = "Issue reached AI — tap orb or speak to retry"
                        )
                        appendFinalTurn(LiveSpeaker.SYSTEM, "AI issue: $errMsg")
                        scheduleAutoRelisten(generation, delayMs = 1_600L)
                    }
                    is MaxResult.Success -> {
                        val parsed = parseLiveJsonResponse(rawJsonResult.data)

                        // Execute all requested app actions concurrently on Dispatchers.IO
                        val actionReceipts: List<Pair<String, String?>> = if (parsed.actions.isNotEmpty()) {
                            _uiState.value = _uiState.value.copy(
                                statusHint = "Executing ${parsed.actions.size} action${if (parsed.actions.size > 1) "s" else ""}…"
                            )
                            withContext(Dispatchers.IO) {
                                coroutineScope {
                                    parsed.actions.map { action ->
                                        async {
                                            try {
                                                onToolCall(action.name, action.args)
                                            } catch (ce: CancellationException) {
                                                throw ce
                                            } catch (e: Exception) {
                                                Log.e(LIVE_TAG, "Live tool failed: ${action.name}", e)
                                                ("Failed ${action.name}: ${e.localizedMessage ?: "error"}") to null
                                            }
                                        }
                                    }.awaitAll()
                                }
                            }
                        } else {
                            emptyList()
                        }

                        if (generation != turnGeneration.get() || _uiState.value.connectionState != GeminiLiveConnectionState.LIVE) {
                            return@launch
                        }

                        actionReceipts.forEach { (summary, opId) ->
                            if (summary.isNotBlank()) {
                                appendFinalTurn(LiveSpeaker.SYSTEM, summary, opId)
                                onTurnPersisted(activeSessionId, LiveSpeaker.SYSTEM, summary)
                            }
                        }

                        val spokenReply = parsed.spokenReply.ifBlank {
                            if (actionReceipts.isNotEmpty()) {
                                actionReceipts.joinToString(". ") { it.first }
                            } else {
                                "Done! What would you like to do next?"
                            }
                        }

                        // Persist combined multi-turn memory for follow-up & interruption continuity
                        appendHistory("user", cleanInput)
                        val modelHistorySummary = if (actionReceipts.isNotEmpty()) {
                            "$spokenReply [Executed: ${actionReceipts.joinToString("; ") { it.first }}]"
                        } else {
                            spokenReply
                        }
                        appendHistory("model", modelHistorySummary)

                        appendFinalTurn(LiveSpeaker.ASSISTANT, spokenReply)
                        onTurnPersisted(activeSessionId, LiveSpeaker.ASSISTANT, spokenReply)
                        sessionTurnCount++

                        lastSpokenReplyText = spokenReply
                        synchronized(recentSpokenReplies) {
                            recentSpokenReplies.addLast(spokenReply)
                            while (recentSpokenReplies.size > 2) {
                                recentSpokenReplies.removeFirst()
                            }
                        }
                        speechController.stopListening()
                        speechController.stopBargeInMonitor()

                        _uiState.value = _uiState.value.copy(
                            voicePhase = VoiceInteractionPhase.SPEAKING,
                            isProcessing = false,
                            isModelSpeaking = true,
                            isInterrupted = false,
                            liveOutputDraft = spokenReply,
                            statusHint = "Speaking… tap orb to interrupt",
                            errorMessage = null
                        )

                        // Hands-free VAD barge-in during TTS ONLY runs when headphones/Bluetooth are connected
                        // so built-in loudspeaker TTS audio NEVER leaks into the mic and responds to itself.
                        if (getHandsFreeBargeInEnabled()) {
                            speechController.startBargeInMonitor(
                                graceDelayMs = 800L,
                                requireHeadsetForTtsEchoSafety = true
                            ) {
                                if (generation == turnGeneration.get() &&
                                    _uiState.value.connectionState == GeminiLiveConnectionState.LIVE
                                ) {
                                    interruptAndListenNow()
                                }
                            }
                        }

                        speechController.speak(spokenReply) {
                            speechController.stopBargeInMonitor()
                            lastSpokenFinishedAtUtc = System.currentTimeMillis()
                            if (generation == turnGeneration.get() &&
                                _uiState.value.connectionState == GeminiLiveConnectionState.LIVE
                            ) {
                                _uiState.value = _uiState.value.copy(
                                    isModelSpeaking = false,
                                    voicePhase = VoiceInteractionPhase.LISTENING,
                                    liveInputDraft = "",
                                    statusHint = "Listening…"
                                )
                                // Wait 1150ms after TTS finishes so speaker hardware buffer & room reverb fully decay
                                scheduleAutoRelisten(generation, delayMs = 1_150L)
                            }
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: TimeoutCancellationException) {
                if (generation == turnGeneration.get() && _uiState.value.connectionState == GeminiLiveConnectionState.LIVE) {
                    _uiState.value = _uiState.value.copy(
                        isProcessing = false,
                        voicePhase = VoiceInteractionPhase.LISTENING,
                        errorMessage = "Response timed out — ready to listen again.",
                        statusHint = "Listening…"
                    )
                    scheduleAutoRelisten(generation, delayMs = 900L)
                }
            } catch (e: Exception) {
                Log.e(LIVE_TAG, "Live turn failed", e)
                if (generation == turnGeneration.get() && _uiState.value.connectionState == GeminiLiveConnectionState.LIVE) {
                    _uiState.value = _uiState.value.copy(
                        isProcessing = false,
                        voicePhase = VoiceInteractionPhase.LISTENING,
                        errorMessage = e.localizedMessage ?: "Something went wrong — ready to listen again.",
                        statusHint = "Listening…"
                    )
                    scheduleAutoRelisten(generation, delayMs = 1_100L)
                }
            }
        }
    }

    private suspend fun requestLiveReply(
        backendConfig: AiBackendConfig,
        systemInstruction: String,
        history: List<Pair<String, String>>,
        turnPrompt: String
    ): MaxResult<String> {
        if (backendConfig.isCustomKeyActive) {
            return GeminiDirectApiClient.generateJson(
                config = backendConfig,
                systemInstruction = systemInstruction,
                historyTurns = history,
                userPrompt = turnPrompt,
                temperature = 0.3
            )
        }

        return try {
            val model = Firebase.ai.generativeModel(
                modelName = DEFAULT_GEMINI_MODEL,
                generationConfig = generationConfig {
                    temperature = 0.3f
                    responseMimeType = "application/json"
                },
                systemInstruction = content { text(systemInstruction) }
            )
            val contentList = mutableListOf<Content>()
            history.forEach { (role, text) ->
                if (text.isNotBlank()) {
                    contentList.add(content(role = role) { text(text) })
                }
            }
            contentList.add(content(role = "user") { text(turnPrompt) })

            val response = model.generateContent(contentList)
            val raw = response.text?.trim().orEmpty()
            if (raw.isBlank()) {
                MaxResult.Failure(com.example.core.MaxErrors.aiOfflineOrFailed("Empty response from MAX Live."))
            } else {
                MaxResult.Success(GeminiDirectApiClient.stripJsonCodeFences(raw))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(LIVE_TAG, "Firebase AI Live turn failed", e)
            MaxResult.Failure(
                com.example.core.MaxErrors.aiOfflineOrFailed(
                    e.localizedMessage ?: "Unable to reach Firebase AI. You can also configure a Personal Gemini API Key in Settings."
                )
            )
        }
    }

    private fun buildLiveSystemInstruction(
        userSession: UserSessionContext,
        vocabulary: List<VocabularyEntity>,
        memories: List<UserMemoryEntity>,
        recentIntentSummaries: List<IntentSummary>,
        timezoneId: String,
        userProfilePrompt: String = ""
    ): String {
        val vocabHint = if (vocabulary.isEmpty()) {
            "None"
        } else {
            vocabulary.take(15).joinToString("; ") { "${it.alias} = ${it.canonicalValue}" }
        }
        val memoryProfile = if (memories.isEmpty()) {
            "No learned insights yet — listen attentively and save durable preferences with remember_about_user."
        } else {
            memories.take(15).joinToString("\n") {
                "- [${it.category}] ${it.fact}" + if (it.pinned) " (pinned)" else ""
            }
        }
        val intentHistoryBlock = IntentHistoryManager.formatForGeminiContext(
            summaries = recentIntentSummaries,
            timezoneId = timezoneId,
            maxItems = 10
        )
        val profileSection = if (userProfilePrompt.isBlank()) "" else "\n$userProfilePrompt\n"

        return """
            You are MAX, a warm, crisp, real-time concurrent voice Personal AI Command Center running on Android.
            ${userSession.toAiConversationContext()}$profileSection
            Personal vocabulary shortcuts: $vocabHint.
            
            What you have learned about this user:
            $memoryProfile
            
            Recent intent summaries & executed actions:
            $intentHistoryBlock
            
            CONVERSATION & INTERRUPTION RULES:
            - Always adapt your tone, personality, and depth to match the User Personalization & Assistant Persona above.
            - Always combine ALL previous turns in this session (including any `[Interrupted by user ...]` markers) with the user's current utterance so follow-ups, corrections, and mid-sentence pivots feel completely natural.
            - Keep `spokenReply` concise (1 to 3 spoken sentences), warm, and clear in English or Hinglish matching the user. Never read out JSON, raw IDs, or markdown symbols.
            - Tasks (max 20 active) and reminders (max 10 active) are NEVER auto-completed. Only mark a task or reminder done when the user explicitly confirms they completed it.
            
            FULL APP VOICE CONTROL — Return 0 or more objects in `actions` to control ANY feature in MAX:
            - `create_task`: args { "title", "priority": "LOW|NORMAL|HIGH|URGENT", "category", "tags", "followUpTarget" }
            - `complete_task`: args { "title", "id" (optional from Live App State) }
            - `delete_task`: args { "title", "id" (optional) }
            - `create_reminder`: args { "title", "minutesFromNow": "integer", "triggerAtIsoLocal": "yyyy-MM-dd'T'HH:mm:ss (optional)", "recurrenceFreq": "NONE|DAILY|WEEKLY|MONTHLY" }
            - `complete_reminder`: args { "title", "id" (optional) }
            - `snooze_reminder`: args { "title", "id" (optional), "minutes": "integer (default 15)" }
            - `delete_reminder`: args { "title", "id" (optional) }
            - `add_shopping_item`: args { "name", "quantity" }
            - `complete_shopping_item`: args { "name" }
            - `log_expense`: args { "amountInr": "number", "category", "merchant" }
            - `log_idea`: args { "title", "description" }
            - `save_note`: args { "title", "body" }
            - `start_focus_session`: args { "label", "durationMinutes": "integer (default 25)" }
            - `stop_focus_session`: args {}
            - `get_daily_summary`: args {}
            - `send_daily_digest`: args {}
            - `search_saved_items`: args { "query" }
            - `search_contact_dial`: args { "contactQuery" }
            - `web_search`: args { "query" }
            - `generate_image`: args { "prompt" }
            - `navigate_screen`: args { "screen": "command|today|tasks|reminders|notes|ideas|finance|shopping|search|studio|settings|history" }
            - `remember_about_user`: args { "category": "PREFERENCE|HABIT|GOAL|STYLE|CONTEXT", "fact", "evidence" }
            - `undo_operation`: args {}
            
            OUTPUT FORMAT (STRICT JSON ONLY):
            {
              "spokenReply": "Natural spoken response confirming what you did or answering the user.",
              "actions": [
                { "name": "tool_name", "args": { "key": "value" } }
              ]
            }
        """.trimIndent()
    }

    private fun appendHistory(role: String, text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        synchronized(sessionHistory) {
            sessionHistory.add(role to clean.take(450))
            while (sessionHistory.size > 20) {
                sessionHistory.removeAt(0)
            }
        }
    }

    private fun appendFinalTurn(speaker: LiveSpeaker, text: String, operationId: String? = null) {
        val state = _uiState.value
        val updatedList = (state.transcripts + LiveTranscriptItem(
            speaker = speaker,
            text = text,
            operationId = operationId
        )).takeLast(40)
        _uiState.value = state.copy(transcripts = updatedList)
    }

    private fun cancelInFlightWork() {
        activeTurnJob?.cancel()
        activeTurnJob = null
        relistenJob?.cancel()
        relistenJob = null
    }

    companion object {
        private val liveJson = Json { ignoreUnknownKeys = true; isLenient = true }

        fun parseLiveJsonResponse(rawJson: String): ParsedLiveReply {
            val cleaned = GeminiDirectApiClient.stripJsonCodeFences(rawJson)
            return runCatching {
                val obj = liveJson.parseToJsonElement(cleaned).jsonObject
                val spoken = (obj["spokenReply"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    .ifBlank { (obj["assistantReply"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty() }
                val actionsArr = obj["actions"] as? JsonArray ?: JsonArray(emptyList())
                val actions = mutableListOf<LiveToolInvocation>()
                for (element in actionsArr) {
                    val item = element as? JsonObject ?: continue
                    val name = (item["name"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                        .ifBlank { (item["toolName"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty() }
                    if (name.isBlank()) continue
                    val argsMap = mutableMapOf<String, String>()
                    val argsObj = item["args"] as? JsonObject
                    if (argsObj != null) {
                        argsObj.forEach { (k, v) ->
                            if (v !is JsonNull) {
                                val str = (v as? JsonPrimitive)?.contentOrNull ?: v.toString()
                                argsMap[k] = str.trim()
                            }
                        }
                    } else {
                        // Tolerate flat tool object formats as fallback
                        item.forEach { (k, v) ->
                            if (k != "name" && k != "toolName" && v !is JsonNull) {
                                val str = (v as? JsonPrimitive)?.contentOrNull ?: v.toString()
                                argsMap[k] = str.trim()
                            }
                        }
                    }
                    actions.add(LiveToolInvocation(name = name, args = argsMap))
                }
                ParsedLiveReply(spokenReply = spoken, actions = actions)
            }.getOrElse {
                // Fallback if model ever returned plain text instead of JSON
                ParsedLiveReply(spokenReply = cleaned.take(400), actions = emptyList())
            }
        }

        fun combineContextWithInterruption(
            history: List<Pair<String, String>>,
            interruptedReply: String?,
            latestUserUtterance: String
        ): List<Pair<String, String>> {
            val combined = history.toMutableList()
            val interrupted = interruptedReply?.trim().orEmpty()
            if (interrupted.isNotBlank()) {
                combined.add("model" to "[Interrupted by user mid-reply while saying: ${interrupted.take(200)}]")
            }
            val latest = latestUserUtterance.trim()
            if (latest.isNotBlank()) {
                combined.add("user" to latest)
            }
            return combined
        }

        /**
         * Detects when SpeechRecognizer accidentally captured MAX's own TTS audio tail or room echo
         * right after MAX finished speaking, preventing feedback loops where MAX responds to itself.
         */
        fun isLikelySelfEcho(
            heardText: String,
            lastSpokenReply: String,
            elapsedSinceTtsFinishedMs: Long
        ): Boolean {
            if (elapsedSinceTtsFinishedMs !in 0L..8_500L) return false
            val heardClean = normalizeEchoText(heardText)
            val spokenClean = normalizeEchoText(lastSpokenReply)
            if (heardClean.length < 2 || spokenClean.length < 3) return false

            if (spokenClean.contains(heardClean) || heardClean.contains(spokenClean)) {
                return true
            }

            val heardTokens = heardClean.split(" ").filter { it.length >= 2 }
            val spokenTokens = spokenClean.split(" ").filter { it.length >= 2 }
            if (heardTokens.isEmpty() || spokenTokens.isEmpty()) return false
            val spokenSet = spokenTokens.toSet()

            // Count exact matches plus close prefix matches (handles ASR slight phonetic drift on speaker echo)
            val overlapCount = heardTokens.count { ht ->
                ht in spokenSet || (ht.length >= 4 && spokenTokens.any { st ->
                    st.length >= 4 && (st.startsWith(ht.take(4)) || ht.startsWith(st.take(4)))
                })
            }
            val ratio = overlapCount.toDouble() / heardTokens.size.toDouble()
            val threshold = if (elapsedSinceTtsFinishedMs <= 3_500L) 0.45 else 0.55
            return ratio >= threshold
        }

        private fun normalizeEchoText(raw: String): String =
            raw.lowercase(Locale.US)
                .replace("p.m.", "pm")
                .replace("a.m.", "am")
                .replace(":00", "")
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
    }

    private fun isEchoAgainstRecentReplies(heardText: String, elapsedMs: Long): Boolean {
        if (isLikelySelfEcho(heardText, lastSpokenReplyText, elapsedMs)) return true
        val snapshot = synchronized(recentSpokenReplies) { recentSpokenReplies.toList() }
        return snapshot.any { reply -> isLikelySelfEcho(heardText, reply, elapsedMs) }
    }
}
