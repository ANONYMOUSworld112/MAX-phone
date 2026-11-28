package com.example.data.remote

import android.Manifest
import android.annotation.SuppressLint
import android.util.Log
import androidx.annotation.RequiresPermission
import com.example.core.UserSessionContext
import com.example.data.history.IntentHistoryManager
import com.example.data.history.IntentSummary
import com.example.data.local.ConversationTurnEntity
import com.example.data.local.UserMemoryEntity
import com.example.data.local.VocabularyEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

import kotlinx.coroutines.delay

private const val LIVE_TAG = "GeminiLiveController"
private const val LIVE_MODEL_NAME = "gemini-3.8-live"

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
    val sessionStartedAtUtc: Long = 0L,
    val transcripts: List<LiveTranscriptItem> = emptyList(),
    val liveInputDraft: String = "",
    val liveOutputDraft: String = "",
    val errorMessage: String? = null
)

/**
 * Real-time bidirectional voice assistant powered by Firebase AI Logic Gemini Live API
 * (`gemini-3.8-live`).
 * Supports native audio streaming, natural interruptions (barge-in), live input/output
 * transcription, adaptive self-learning memory context, and real tool execution.
 */
@OptIn(PublicPreviewAPI::class)
class GeminiLiveController(
    private val scope: CoroutineScope,
    private val onToolCall: suspend (name: String, args: Map<String, String>) -> Pair<String, String?>,
    private val onTurnPersisted: (sessionId: String, speaker: LiveSpeaker, text: String) -> Unit = { _, _, _ -> },
    private val onSessionEnded: (sessionId: String, capturedTurnCount: Int) -> Unit = { _, _ -> }
) {
    private val _uiState = MutableStateFlow(GeminiLiveUiState())
    val uiState: StateFlow<GeminiLiveUiState> = _uiState.asStateFlow()

    private var activeSession: LiveSession? = null
    private var conversationJob: Job? = null
    private var speakingDecayJob: Job? = null
    private var activeSessionId: String = UUID.randomUUID().toString()
    private var pendingSpeaker: LiveSpeaker? = null
    private var pendingText: String = ""
    private var sessionTurnCount: Int = 0

    fun selectVoice(voiceName: String) {
        if (_uiState.value.connectionState == GeminiLiveConnectionState.IDLE ||
            _uiState.value.connectionState == GeminiLiveConnectionState.ERROR
        ) {
            _uiState.value = _uiState.value.copy(selectedVoice = voiceName)
        }
    }

    private fun buildLiveTools(): List<Tool> {
        val createTask = FunctionDeclaration(
            name = "create_task",
            description = "Create a personal task in MAX's local database with optional category and tags.",
            parameters = mapOf(
                "title" to Schema.string("Short clear title of the task"),
                "priority" to Schema.enumeration(listOf("LOW", "NORMAL", "HIGH", "URGENT"), "Priority level"),
                "category" to Schema.string("Category like Work, Personal, Study, Health, Finance, Errands, or General"),
                "tags" to Schema.string("Optional comma-separated tags like urgent, deep-work, call", nullable = true),
                "followUpTarget" to Schema.string("Person to follow up with if mentioned", nullable = true)
            ),
            optionalParameters = listOf("priority", "category", "tags", "followUpTarget")
        )
        val createReminder = FunctionDeclaration(
            name = "create_reminder",
            description = "Schedule a timed reminder alarm in MAX.",
            parameters = mapOf(
                "title" to Schema.string("Reminder title"),
                "minutesFromNow" to Schema.integer("Minutes from now until the reminder should fire (default 60)"),
                "recurrenceFreq" to Schema.enumeration(listOf("NONE", "DAILY", "WEEKLY", "MONTHLY"), "Optional recurrence")
            ),
            optionalParameters = listOf("recurrenceFreq")
        )
        val addShoppingItem = FunctionDeclaration(
            name = "add_shopping_item",
            description = "Add an item to the user's shopping list.",
            parameters = mapOf(
                "name" to Schema.string("Item name, e.g. Milk or Bread"),
                "quantity" to Schema.string("Quantity, e.g. 1L or 2 packs")
            ),
            optionalParameters = listOf("quantity")
        )
        val logExpense = FunctionDeclaration(
            name = "log_expense",
            description = "Log an expense in Indian Rupees (INR).",
            parameters = mapOf(
                "amountInr" to Schema.double("Numeric amount spent in INR rupees"),
                "category" to Schema.string("Category like Food, Travel, Bills, Study, Other"),
                "merchant" to Schema.string("Merchant or description")
            ),
            optionalParameters = listOf("category", "merchant")
        )
        val logIdea = FunctionDeclaration(
            name = "log_idea",
            description = "Log a product or personal idea into the Ideas Backlog.",
            parameters = mapOf(
                "title" to Schema.string("Idea title"),
                "description" to Schema.string("Short idea details")
            ),
            optionalParameters = listOf("description")
        )
        val saveNote = FunctionDeclaration(
            name = "save_note",
            description = "Save a searchable note into MAX's Memory Vault.",
            parameters = mapOf(
                "title" to Schema.string("Note title"),
                "body" to Schema.string("Note content")
            )
        )
        val getDailySummary = FunctionDeclaration(
            name = "get_daily_summary",
            description = "Read a quick summary of the user's open tasks, upcoming reminders, and total expenses.",
            parameters = emptyMap()
        )
        val rememberAboutUser = FunctionDeclaration(
            name = "remember_about_user",
            description = "Save a durable personal preference, habit, goal, communication style, or personal context fact about the user so MAX improves in future conversations.",
            parameters = mapOf(
                "category" to Schema.enumeration(listOf("PREFERENCE", "HABIT", "GOAL", "STYLE", "CONTEXT"), "Insight category"),
                "fact" to Schema.string("Clear, concise fact to remember about the user"),
                "evidence" to Schema.string("Brief context from what the user said")
            ),
            optionalParameters = listOf("evidence")
        )
        val webSearch = FunctionDeclaration(
            name = "web_search",
            description = "Search Google for up-to-date real-world facts, news, weather, scores, prices, or current events.",
            parameters = mapOf(
                "query" to Schema.string("Search query to look up with Google Search")
            )
        )
        val startFocusSession = FunctionDeclaration(
            name = "start_focus_session",
            description = "Start a Pomodoro focus timer session (default 25 minutes) and log it in history upon completion.",
            parameters = mapOf(
                "label" to Schema.string("Short label for the focus session, e.g. Deep Focus or DBMS Study"),
                "durationMinutes" to Schema.integer("Duration in minutes (default 25 for a standard Pomodoro)")
            ),
            optionalParameters = listOf("label", "durationMinutes")
        )
        return listOf(
            Tool.functionDeclarations(
                listOf(
                    createTask,
                    createReminder,
                    addShoppingItem,
                    logExpense,
                    logIdea,
                    saveNote,
                    getDailySummary,
                    rememberAboutUser,
                    webSearch,
                    startFocusSession
                )
            )
        )
    }

    @SuppressLint("MissingPermission")
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun startLiveSession(
        userSession: UserSessionContext,
        vocabulary: List<VocabularyEntity>,
        memories: List<UserMemoryEntity> = emptyList(),
        recentTurns: List<ConversationTurnEntity> = emptyList(),
        recentIntentSummaries: List<IntentSummary> = emptyList(),
        timezoneId: String = TimeZone.getDefault().id
    ) {
        if (_uiState.value.connectionState == GeminiLiveConnectionState.CONNECTING ||
            _uiState.value.connectionState == GeminiLiveConnectionState.LIVE
        ) {
            return
        }

        conversationJob?.cancel()
        speakingDecayJob?.cancel()
        activeSessionId = UUID.randomUUID().toString()
        pendingSpeaker = null
        pendingText = ""
        sessionTurnCount = 0

        _uiState.value = _uiState.value.copy(
            connectionState = GeminiLiveConnectionState.CONNECTING,
            voicePhase = VoiceInteractionPhase.CONNECTING,
            errorMessage = null,
            liveInputDraft = "",
            liveOutputDraft = ""
        )

        conversationJob = scope.launch {
            try {
                val nowStr = SimpleDateFormat("EEEE, dd MMM yyyy h:mm a", Locale.getDefault())
                    .apply { timeZone = TimeZone.getTimeZone(timezoneId) }
                    .format(Date())
                val vocabHint = if (vocabulary.isEmpty()) {
                    "None"
                } else {
                    vocabulary.take(15).joinToString("; ") { "${it.alias} = ${it.canonicalValue}" }
                }
                val memoryProfile = if (memories.isEmpty()) {
                    "No learned insights yet — listen attentively and learn the user's preferences, habits, goals, and style."
                } else {
                    memories.take(15).joinToString("\n") {
                        "- [${it.category}] ${it.fact}" + if (it.pinned) " (pinned)" else ""
                    }
                }
                val recentContinuity = if (recentTurns.isEmpty()) {
                    "No previous conversation turns."
                } else {
                    recentTurns.take(8).reversed().joinToString("\n") {
                        "${it.speaker}: ${it.text.take(180)}"
                    }
                }
                val intentHistoryBlock = IntentHistoryManager.formatForGeminiContext(
                    summaries = recentIntentSummaries,
                    timezoneId = timezoneId,
                    maxItems = 10
                )
                val sessionContextBlock = userSession.toAiConversationContext()

                val liveModel = Firebase.ai.liveModel(
                    modelName = LIVE_MODEL_NAME,
                    generationConfig = liveGenerationConfig {
                        responseModality = ResponseModality.AUDIO
                        speechConfig = SpeechConfig(voice = Voice(_uiState.value.selectedVoice))
                        inputAudioTranscription = AudioTranscriptionConfig()
                        outputAudioTranscription = AudioTranscriptionConfig()
                    },
                    tools = buildLiveTools(),
                    systemInstruction = content {
                        text(
                            """
                            You are MAX, a warm, crisp, real-time voice Personal AI Command Center running on Android.
                            $sessionContextBlock
                            Current local time: $nowStr ($timezoneId).
                            Personal vocabulary shortcuts: $vocabHint.
                            
                            What you have already learned about this user from past conversations (actively adapt your tone, suggestions, and shortcuts to match):
                            $memoryProfile
                            
                            Recent intent summaries & executed actions (use these to understand follow-up voice commands like "change that", "add one more", "remind me about that", or "save that search as a note"):
                            $intentHistoryBlock
                            
                            Recent conversation history for continuity:
                            $recentContinuity
                            
                            Style: Keep spoken answers natural, concise (1 to 3 sentences), and conversational in English or Hinglish unless the user's learned style says otherwise.
                            Self-improvement: When the user shares a lasting preference, routine, goal, or how they want you to behave, call remember_about_user right away so you remember it permanently.
                            Live information: When the user asks about up-to-date news, weather, prices, scores, or current web facts, call web_search and summarize the verified result naturally.
                            Actions: Whenever the user asks to add a task, schedule a reminder, add to shopping, log an INR expense, save a note, log an idea, or check their daily overview, call the matching tool right away and confirm clearly what you saved.
                            """.trimIndent()
                        )
                    }
                )

                val session = withTimeout(30_000L) {
                    liveModel.connect()
                }
                activeSession = session

                _uiState.value = _uiState.value.copy(
                    connectionState = GeminiLiveConnectionState.LIVE,
                    voicePhase = VoiceInteractionPhase.LISTENING,
                    sessionStartedAtUtc = System.currentTimeMillis(),
                    errorMessage = null
                )

                session.startAudioConversation(
                    functionCallHandler = { call: FunctionCallPart ->
                        handleLiveFunctionCall(call)
                    },
                    transcriptHandler = { inputTranscript, outputTranscript ->
                        val inText = inputTranscript?.text?.trim().orEmpty()
                        val outText = outputTranscript?.text?.trim().orEmpty()
                        if (inText.isNotBlank()) {
                            appendOrUpdateLiveTranscript(LiveSpeaker.USER, inText)
                        }
                        if (outText.isNotBlank()) {
                            appendOrUpdateLiveTranscript(LiveSpeaker.ASSISTANT, outText)
                        }
                    },
                    enableInterruptions = true
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.e(LIVE_TAG, "Gemini Live session failed", e)
                cleanupSessionInternal()
                _uiState.value = _uiState.value.copy(
                    connectionState = GeminiLiveConnectionState.ERROR,
                    voicePhase = VoiceInteractionPhase.ERROR,
                    isModelSpeaking = false,
                    errorMessage = e.localizedMessage ?: "Could not connect to Gemini Live. Please check your connection and try again."
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun togglePause() {
        val current = _uiState.value.connectionState
        val session = activeSession ?: return
        scope.launch {
            try {
                if (current == GeminiLiveConnectionState.LIVE) {
                    speakingDecayJob?.cancel()
                    session.stopAudioConversation()
                    _uiState.value = _uiState.value.copy(
                        connectionState = GeminiLiveConnectionState.PAUSED,
                        voicePhase = VoiceInteractionPhase.PAUSED,
                        isModelSpeaking = false
                    )
                } else if (current == GeminiLiveConnectionState.PAUSED) {
                    _uiState.value = _uiState.value.copy(
                        connectionState = GeminiLiveConnectionState.LIVE,
                        voicePhase = VoiceInteractionPhase.LISTENING
                    )
                    session.startAudioConversation(
                        functionCallHandler = { call -> handleLiveFunctionCall(call) },
                        transcriptHandler = { inputTranscript, outputTranscript ->
                            val inText = inputTranscript?.text?.trim().orEmpty()
                            val outText = outputTranscript?.text?.trim().orEmpty()
                            if (inText.isNotBlank()) appendOrUpdateLiveTranscript(LiveSpeaker.USER, inText)
                            if (outText.isNotBlank()) appendOrUpdateLiveTranscript(LiveSpeaker.ASSISTANT, outText)
                        },
                        enableInterruptions = true
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.e(LIVE_TAG, "Toggle pause failed", e)
                _uiState.value = _uiState.value.copy(
                    connectionState = GeminiLiveConnectionState.ERROR,
                    voicePhase = VoiceInteractionPhase.ERROR,
                    errorMessage = e.localizedMessage ?: "Live audio interrupted."
                )
            }
        }
    }

    fun switchToListeningMode() {
        if (_uiState.value.connectionState == GeminiLiveConnectionState.LIVE) {
            speakingDecayJob?.cancel()
            _uiState.value = _uiState.value.copy(
                voicePhase = VoiceInteractionPhase.LISTENING,
                isModelSpeaking = false
            )
        }
    }

    fun announceSystemEvent(message: String, operationId: String? = null) {
        if (message.isBlank()) return
        appendFinalTurn(LiveSpeaker.SYSTEM, message, operationId)
    }

    fun sendTextIntoLiveSession(text: String) {
        val trimmed = text.trim()
        val session = activeSession ?: return
        if (trimmed.isBlank()) return
        scope.launch {
            try {
                flushPendingTurn()
                appendFinalTurn(LiveSpeaker.USER, trimmed)
                onTurnPersisted(activeSessionId, LiveSpeaker.USER, trimmed)
                sessionTurnCount++
                session.send(trimmed)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.e(LIVE_TAG, "Failed to send text into Live session", e)
                _uiState.value = _uiState.value.copy(
                    errorMessage = e.localizedMessage ?: "Failed to send message to Live session."
                )
            }
        }
    }

    fun stopLiveSession() {
        flushPendingTurn()
        speakingDecayJob?.cancel()
        val endedSessionId = activeSessionId
        val capturedTurns = sessionTurnCount
        sessionTurnCount = 0

        conversationJob?.cancel()
        conversationJob = null
        scope.launch {
            cleanupSessionInternal()
            _uiState.value = _uiState.value.copy(
                connectionState = GeminiLiveConnectionState.IDLE,
                voicePhase = VoiceInteractionPhase.IDLE,
                isModelSpeaking = false,
                liveInputDraft = "",
                liveOutputDraft = ""
            )
            if (capturedTurns > 0) {
                onSessionEnded(endedSessionId, capturedTurns)
            }
        }
    }

    fun clearTranscripts() {
        _uiState.value = _uiState.value.copy(transcripts = emptyList(), errorMessage = null)
    }

    private fun handleLiveFunctionCall(call: FunctionCallPart): FunctionResponsePart {
        flushPendingTurn()
        val argsMap = call.args.mapValues { (_, jsonElement) ->
            jsonElement.toString().trim('"')
        }
        val (summary, operationId) = runBlocking(Dispatchers.IO) {
            try {
                onToolCall(call.name, argsMap)
            } catch (e: Exception) {
                Log.e(LIVE_TAG, "Tool execution failed for ${call.name}", e)
                ("Error: ${e.localizedMessage ?: "Action failed"}") to null
            }
        }
        appendFinalTurn(LiveSpeaker.SYSTEM, summary, operationId)
        val responseJson = buildJsonObject {
            put("status", JsonPrimitive("ok"))
            put("summary", JsonPrimitive(summary))
        }
        return FunctionResponsePart(call.name, responseJson, call.id)
    }

    private fun flushPendingTurn() {
        val spk = pendingSpeaker
        val txt = pendingText.trim()
        pendingSpeaker = null
        pendingText = ""
        if (spk != null && txt.length >= 2) {
            onTurnPersisted(activeSessionId, spk, txt)
            sessionTurnCount++
        }
    }

    private fun appendOrUpdateLiveTranscript(speaker: LiveSpeaker, chunk: String) {
        if (pendingSpeaker != null && pendingSpeaker != speaker) {
            flushPendingTurn()
        }
        val state = _uiState.value
        val updatedList = state.transcripts.toMutableList()
        val last = updatedList.lastOrNull()
        val mergedText: String
        if (last != null && last.speaker == speaker && (System.currentTimeMillis() - last.timestampUtc) < 6_000L) {
            mergedText = if (chunk.startsWith(last.text, ignoreCase = true)) {
                chunk
            } else {
                "${last.text} $chunk".trim()
            }
            updatedList[updatedList.lastIndex] = last.copy(
                text = mergedText,
                timestampUtc = System.currentTimeMillis()
            )
        } else {
            mergedText = chunk
            updatedList.add(LiveTranscriptItem(speaker = speaker, text = chunk))
        }
        pendingSpeaker = speaker
        pendingText = mergedText

        val nextPhase = if (speaker == LiveSpeaker.ASSISTANT) {
            scheduleSpeakingDecayToListening()
            VoiceInteractionPhase.SPEAKING
        } else {
            speakingDecayJob?.cancel()
            VoiceInteractionPhase.LISTENING
        }

        _uiState.value = state.copy(
            transcripts = updatedList.takeLast(30),
            voicePhase = nextPhase,
            isModelSpeaking = (speaker == LiveSpeaker.ASSISTANT),
            liveInputDraft = if (speaker == LiveSpeaker.USER) mergedText else state.liveInputDraft,
            liveOutputDraft = if (speaker == LiveSpeaker.ASSISTANT) mergedText else state.liveOutputDraft
        )
    }

    private fun scheduleSpeakingDecayToListening() {
        speakingDecayJob?.cancel()
        speakingDecayJob = scope.launch {
            delay(2_800L)
            val current = _uiState.value
            if (current.connectionState == GeminiLiveConnectionState.LIVE &&
                current.voicePhase == VoiceInteractionPhase.SPEAKING
            ) {
                _uiState.value = current.copy(
                    voicePhase = VoiceInteractionPhase.LISTENING,
                    isModelSpeaking = false
                )
            }
        }
    }

    private fun appendFinalTurn(speaker: LiveSpeaker, text: String, operationId: String? = null) {
        val state = _uiState.value
        val updatedList = (state.transcripts + LiveTranscriptItem(
            speaker = speaker,
            text = text,
            operationId = operationId
        )).takeLast(30)
        _uiState.value = state.copy(transcripts = updatedList)
    }

    private suspend fun cleanupSessionInternal() {
        val session = activeSession
        activeSession = null
        if (session != null) {
            runCatching { session.stopAudioConversation() }
            runCatching { session.close() }
        }
    }
}
