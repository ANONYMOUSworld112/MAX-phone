package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.BatchExecutionResult
import com.example.core.CapabilityStatus
import com.example.core.ExecutionGovernor
import com.example.core.ExecutionKind
import com.example.core.ExecutionUiStatus
import com.example.core.InterruptReason
import com.example.core.MaxError
import com.example.core.MaxErrors
import com.example.core.MaxResult
import com.example.core.PlatformCapabilityRegistry
import com.example.core.ProposedAction
import com.example.core.ToolRegistry
import com.example.core.UserSessionContext
import com.example.data.history.IntentHistoryManager
import com.example.data.history.IntentSummary
import com.example.data.local.ActionReceiptEntity
import com.example.data.local.ConversationTurnEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.IdeaEntity
import com.example.data.local.MaxDatabase
import com.example.data.local.NoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.TaskCategoryEntity
import com.example.data.local.TaskEntity
import com.example.data.local.TaskStepEntity
import com.example.data.local.TaskTagEntity
import com.example.data.local.UserMemoryEntity
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VocabularyEntity
import com.example.data.remote.ConversationContextHint
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.GeminiCommandInterpreter
import com.example.data.remote.GeminiLiveConnectionState
import com.example.data.remote.GeminiLiveController
import com.example.data.remote.GeminiLiveUiState
import com.example.data.remote.GeminiSearchAndImageService
import com.example.data.remote.GoogleAuthHelper
import com.example.data.remote.GroundedSearchResult
import com.example.data.repository.MaxRepository
import com.example.data.repository.formatInr
import com.example.platform.ContactCandidate
import com.example.platform.ContactsDialerAdapter
import com.example.platform.FocusAlertHelper
import com.example.platform.ReminderScheduler
import com.example.platform.SpeechAndTtsController
import com.example.platform.SpeechState
import com.example.ui.theme.ThemePreference
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.TimeZone

sealed interface CommandStage {
    data object Idle : CommandStage
    data object Listening : CommandStage
    data class Processing(val utterance: String) : CommandStage
    data class NeedsClarification(
        val utterance: String,
        val question: String,
        val proposals: List<ProposedAction>
    ) : CommandStage
    data class Preview(
        val batchId: String,
        val utterance: String,
        val assistantReply: String,
        val proposals: List<ProposedAction>,
        val rejectedToolNames: List<String>
    ) : CommandStage
    data class Executing(val summary: String) : CommandStage
    data class Result(val batch: BatchExecutionResult) : CommandStage
    data class Error(val error: MaxError, val lastUtterance: String? = null) : CommandStage
}

enum class PomodoroPhase(
    val displayName: String,
    val shortLabel: String,
    val defaultMinutes: Int
) {
    FOCUS("Pomodoro Focus", "Focus 25m", 25),
    SHORT_BREAK("Short Break", "Break 5m", 5),
    LONG_BREAK("Long Break", "Long 15m", 15)
}

data class FocusCompletionAlert(
    val label: String,
    val completedPhase: PomodoroPhase,
    val completedMinutes: Int,
    val plannedMinutes: Int,
    val completedPomodorosInCycle: Int,
    val nextRecommendedPhase: PomodoroPhase,
    val loggedAtUtc: Long = System.currentTimeMillis()
)

data class FocusTimerState(
    val label: String = "Deep Focus",
    val phase: PomodoroPhase = PomodoroPhase.FOCUS,
    val plannedMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val startedAtUtc: Long = 0L,
    val endAtUtc: Long = 0L,
    val completedPomodorosInCycle: Int = 0,
    val completionAlert: FocusCompletionAlert? = null
)

sealed interface BreakdownDialogState {
    data object Hidden : BreakdownDialogState
    data class Loading(val task: TaskEntity) : BreakdownDialogState
    data class Preview(val task: TaskEntity, val rationale: String, val editableSteps: List<String>) : BreakdownDialogState
    data class Error(val task: TaskEntity, val message: String) : BreakdownDialogState
}

data class DuplicateIdeaPrompt(
    val proposedTitle: String,
    val proposedDescription: String,
    val proposedModule: String,
    val proposedCategory: String,
    val proposedPriority: String,
    val existingIdea: IdeaEntity
)

data class ContactDisambiguationState(
    val query: String,
    val candidates: List<ContactCandidate>,
    val permissionNeeded: Boolean = false
)

data class AuthUiState(
    val uid: String? = null,
    val isSignedIn: Boolean = false,
    val displayName: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val sessionPersisted: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncMessage: String? = null
)

data class UiBannerEvent(
    val message: String,
    val undoOperationId: String? = null
)

data class LearningUiState(
    val isLearning: Boolean = false,
    val lastSummary: String? = null,
    val lastLearnedAtUtc: Long = 0L
)

sealed interface WebSearchUiState {
    data object Idle : WebSearchUiState
    data class Searching(val query: String) : WebSearchUiState
    data class Result(val result: GroundedSearchResult) : WebSearchUiState
    data class Error(val query: String, val message: String) : WebSearchUiState
}

data class ImageStudioUiState(
    val mode: String = "CREATE", // CREATE or EDIT
    val prompt: String = "",
    val sourceBitmap: Bitmap? = null,
    val generatedBitmap: Bitmap? = null,
    val isGenerating: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

enum class MonitoredActivityKind { TASK, REMINDER, FOCUS, SHOPPING }

data class MonitoredActivityItem(
    val id: String,
    val kind: MonitoredActivityKind,
    val title: String,
    val subtitle: String,
    val targetAtUtc: Long?,
    val countdownLabel: String,
    val isUrgent: Boolean
)

data class CompletedActivityNotice(
    val id: String,
    val kind: MonitoredActivityKind,
    val title: String,
    val message: String,
    val completedAtUtc: Long,
    val undoOperationId: String? = null
)

data class ActivityMonitorState(
    val isEnabled: Boolean = true,
    val activeItems: List<MonitoredActivityItem> = emptyList(),
    val recentlyCompleted: List<CompletedActivityNotice> = emptyList(),
    val latestAnnouncement: String? = null,
    val lastTickUtc: Long = 0L
)

class MaxViewModel(application: Application) : AndroidViewModel(application) {
    private val db = MaxDatabase.getInstance(application)
    private val governor = ExecutionGovernor(db.governanceDao())
    private val cloudSync = FirestoreSyncRepository(application)
    val capabilities = PlatformCapabilityRegistry(application)
    val repository = MaxRepository(application, db, governor, cloudSync, capabilities)
    val prefsRepo = UserPreferencesRepository(application)
    val intentHistoryManager = IntentHistoryManager(application)
    private val interpreter = GeminiCommandInterpreter()
    private val searchAndImageService = GeminiSearchAndImageService()
    val speechController = SpeechAndTtsController(application)
    val contactsAdapter = ContactsDialerAdapter(application)

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val tasks: StateFlow<List<TaskEntity>> = repository.tasksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val taskCategories: StateFlow<List<TaskCategoryEntity>> = repository.taskCategoriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val taskTags: StateFlow<List<TaskTagEntity>> = repository.taskTagsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val taskSteps: StateFlow<List<TaskStepEntity>> = repository.allTaskStepsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = repository.remindersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notes: StateFlow<List<NoteEntity>> = repository.notesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val ideas: StateFlow<List<IdeaEntity>> = repository.ideasFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val vocabulary: StateFlow<List<VocabularyEntity>> = repository.vocabularyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val shoppingItems: StateFlow<List<ShoppingItemEntity>> = repository.shoppingFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repository.expensesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val focusSessions: StateFlow<List<FocusSessionEntity>> = repository.focusSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val receipts: StateFlow<List<ActionReceiptEntity>> = repository.receiptsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pendingSyncCount: StateFlow<Int> = repository.pendingSyncCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val memories: StateFlow<List<UserMemoryEntity>> = repository.memoriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val conversationTurns: StateFlow<List<ConversationTurnEntity>> = repository.conversationTurnsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val executionStatus: StateFlow<ExecutionUiStatus> = governor.status
    val speechState: StateFlow<SpeechState> = speechController.speechState

    private val liveController = GeminiLiveController(
        scope = viewModelScope,
        onToolCall = { toolName, args -> executeLiveToolCall(toolName, args) },
        onTurnPersisted = { sessionId, speaker, text ->
            recordConversationTurn(sessionId, speaker.name, text, "live")
        },
        onSessionEnded = { _, turnCount ->
            if (turnCount >= 2) {
                reflectAndLearnFromConversations(silent = true)
            }
        }
    )
    val liveState: StateFlow<GeminiLiveUiState> = liveController.uiState

    private val _commandStage = MutableStateFlow<CommandStage>(CommandStage.Idle)
    val commandStage: StateFlow<CommandStage> = _commandStage.asStateFlow()

    private val _commandInputText = MutableStateFlow("")
    val commandInputText: StateFlow<String> = _commandInputText.asStateFlow()

    private val _focusState = MutableStateFlow(FocusTimerState())
    val focusState: StateFlow<FocusTimerState> = _focusState.asStateFlow()

    private val _breakdownDialog = MutableStateFlow<BreakdownDialogState>(BreakdownDialogState.Hidden)
    val breakdownDialog: StateFlow<BreakdownDialogState> = _breakdownDialog.asStateFlow()

    private val _duplicateIdeaPrompt = MutableStateFlow<DuplicateIdeaPrompt?>(null)
    val duplicateIdeaPrompt: StateFlow<DuplicateIdeaPrompt?> = _duplicateIdeaPrompt.asStateFlow()

    private val _contactDisambiguation = MutableStateFlow<ContactDisambiguationState?>(null)
    val contactDisambiguation: StateFlow<ContactDisambiguationState?> = _contactDisambiguation.asStateFlow()

    private val _vaultSearchPrefill = MutableStateFlow("")
    val vaultSearchPrefill: StateFlow<String> = _vaultSearchPrefill.asStateFlow()

    private val _userSession = MutableStateFlow(UserSessionContext.fromFirebaseUser(Firebase.auth.currentUser))
    val userSession: StateFlow<UserSessionContext> = _userSession.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val recentIntentSummaries: StateFlow<List<IntentSummary>> = _userSession
        .flatMapLatest { session -> intentHistoryManager.observeHistory(session.uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _authState = MutableStateFlow(currentAuthSnapshot())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _capabilitySnapshot = MutableStateFlow<List<CapabilityStatus>>(capabilities.snapshot())
    val capabilitySnapshot: StateFlow<List<CapabilityStatus>> = _capabilitySnapshot.asStateFlow()

    private val _bannerEvents = MutableSharedFlow<UiBannerEvent>(extraBufferCapacity = 8)
    val bannerEvents: SharedFlow<UiBannerEvent> = _bannerEvents.asSharedFlow()

    private val _navigationRequests = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val navigationRequests: SharedFlow<String> = _navigationRequests.asSharedFlow()

    private val _learningState = MutableStateFlow(LearningUiState())
    val learningState: StateFlow<LearningUiState> = _learningState.asStateFlow()

    private val _webSearchState = MutableStateFlow<WebSearchUiState>(WebSearchUiState.Idle)
    val webSearchState: StateFlow<WebSearchUiState> = _webSearchState.asStateFlow()

    private val _imageStudioState = MutableStateFlow(ImageStudioUiState())
    val imageStudioState: StateFlow<ImageStudioUiState> = _imageStudioState.asStateFlow()

    private val _selectedVaultTab = MutableStateFlow(0) // 0=AI Memory, 1=Ideas, 2=Notes, 3=Vocab
    val selectedVaultTab: StateFlow<Int> = _selectedVaultTab.asStateFlow()

    private val _selectedToolsTab = MutableStateFlow(0) // 0=Web, 1=Studio, 2=Shop, 3=Expenses, 4=Focus, 5=Dialer
    val selectedToolsTab: StateFlow<Int> = _selectedToolsTab.asStateFlow()

    private val _activityMonitorState = MutableStateFlow(ActivityMonitorState())
    val activityMonitorState: StateFlow<ActivityMonitorState> = _activityMonitorState.asStateFlow()

    private val _todayCategoryFilter = MutableStateFlow<String?>(null)
    val todayCategoryFilter: StateFlow<String?> = _todayCategoryFilter.asStateFlow()

    private val _tasksCategoryFilter = MutableStateFlow<String?>(null)
    val tasksCategoryFilter: StateFlow<String?> = _tasksCategoryFilter.asStateFlow()

    private val _tasksTagFilter = MutableStateFlow<String?>(null)
    val tasksTagFilter: StateFlow<String?> = _tasksTagFilter.asStateFlow()

    private val _tasksSubFilter = MutableStateFlow("OPEN") // OPEN, DONE, TIMELINE, ALL
    val tasksSubFilter: StateFlow<String> = _tasksSubFilter.asStateFlow()

    private var contextHint: ConversationContextHint? = null
    private var focusTickerJob: Job? = null
    private var activityMonitorJob: Job? = null
    private var lastSyncedUid: String? = null
    private val remindedActivityKeys = mutableSetOf<String>()
    private val autoCompletedActivityKeys = mutableSetOf<String>()
    private var turnsSinceLastReflection: Int = 0
    private val textSessionId: String = java.util.UUID.randomUUID().toString()

    init {
        viewModelScope.launch {
            repository.ensureDefaultCategories()
            repository.reconcileAllReminders()
        }
        observeFirebaseAuthSession()
        startActivityMonitorLoop()
    }

    private fun observeFirebaseAuthSession() {
        viewModelScope.launch {
            GoogleAuthHelper.observeAuthState().collect { firebaseUser ->
                val previousUid = _userSession.value.uid
                if (firebaseUser != null) {
                    val session = UserSessionContext.fromFirebaseUser(firebaseUser)
                    _userSession.value = session
                    _authState.value = currentAuthSnapshot(
                        isSyncing = _authState.value.isSyncing,
                        lastSyncMessage = _authState.value.lastSyncMessage
                            ?: "Google session persisted & active in AI context"
                    )
                    prefsRepo.savePersistedUserSession(
                        uid = firebaseUser.uid,
                        displayName = firebaseUser.displayName,
                        email = firebaseUser.email,
                        photoUrl = firebaseUser.photoUrl?.toString()
                    )
                    if (lastSyncedUid != firebaseUser.uid && capabilities.isOnline()) {
                        lastSyncedUid = firebaseUser.uid
                        syncWithCloud()
                    }
                } else {
                    if (previousUid != null) {
                        liveController.stopLiveSession()
                    }
                    lastSyncedUid = null
                    _userSession.value = UserSessionContext()
                    _authState.value = currentAuthSnapshot(
                        isSyncing = false,
                        lastSyncMessage = _authState.value.lastSyncMessage
                    )
                }
            }
        }
    }

    fun refreshCapabilities() {
        _capabilitySnapshot.value = capabilities.snapshot()
        _authState.value = currentAuthSnapshot(
            isSyncing = _authState.value.isSyncing,
            lastSyncMessage = _authState.value.lastSyncMessage
        )
    }

    private fun currentAuthSnapshot(isSyncing: Boolean = false, lastSyncMessage: String? = null): AuthUiState {
        val user = Firebase.auth.currentUser
        return AuthUiState(
            uid = user?.uid,
            isSignedIn = user != null,
            displayName = user?.displayName,
            email = user?.email,
            photoUrl = user?.photoUrl?.toString(),
            sessionPersisted = user != null,
            isSyncing = isSyncing,
            lastSyncMessage = lastSyncMessage
        )
    }

    // region Onboarding & Settings
    fun completeOnboarding(aiConsent: Boolean) {
        viewModelScope.launch {
            prefsRepo.completeOnboarding(aiConsent)
        }
    }

    fun setAiConsent(granted: Boolean) = viewModelScope.launch { prefsRepo.setAiConsent(granted) }
    fun setPrivateMode(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setPrivateMode(enabled)
        if (enabled) speechController.stopSpeaking()
    }
    fun setTtsFeedback(enabled: Boolean) = viewModelScope.launch { prefsRepo.setTtsFeedback(enabled) }
    fun setQuietHours(enabled: Boolean) = viewModelScope.launch { prefsRepo.setQuietHours(enabled) }
    fun setThemePreference(pref: ThemePreference) = viewModelScope.launch { prefsRepo.setThemePreference(pref) }

    fun onAuthStateChanged(triggerSync: Boolean = true) {
        val user = Firebase.auth.currentUser
        _userSession.value = UserSessionContext.fromFirebaseUser(user)
        _authState.value = currentAuthSnapshot(
            lastSyncMessage = if (user != null) "Signed in as ${user.displayName ?: user.email}" else null
        )
        if (user != null) {
            viewModelScope.launch {
                prefsRepo.savePersistedUserSession(
                    uid = user.uid,
                    displayName = user.displayName,
                    email = user.email,
                    photoUrl = user.photoUrl?.toString()
                )
            }
            if (triggerSync && lastSyncedUid != user.uid) {
                lastSyncedUid = user.uid
                syncWithCloud()
            }
        }
    }

    fun syncWithCloud() {
        if (Firebase.auth.currentUser == null) return
        viewModelScope.launch {
            _authState.value = currentAuthSnapshot(isSyncing = true, lastSyncMessage = "Syncing...")
            val intentSync = intentHistoryManager.syncWithCloud()
            when (val res = repository.syncWithCloudIfSignedIn()) {
                is MaxResult.Success -> {
                    val intentSuffix = intentSync.getOrNull()?.let { count ->
                        if (count > 0) " • $count intent contexts synced" else ""
                    }.orEmpty()
                    val msg = "${res.data}$intentSuffix"
                    _authState.value = currentAuthSnapshot(isSyncing = false, lastSyncMessage = msg)
                    _bannerEvents.tryEmit(UiBannerEvent(msg))
                }
                is MaxResult.Failure -> {
                    _authState.value = currentAuthSnapshot(isSyncing = false, lastSyncMessage = res.error.userMessage)
                    _bannerEvents.tryEmit(UiBannerEvent(res.error.userMessage))
                }
            }
        }
    }

    fun onSignedOut() {
        viewModelScope.launch {
            liveController.stopLiveSession()
            lastSyncedUid = null
            prefsRepo.clearPersistedUserSession()
            _userSession.value = UserSessionContext()
            _authState.value = currentAuthSnapshot(lastSyncMessage = "Switched to Guest Mode (local only)")
            _bannerEvents.tryEmit(UiBannerEvent("Signed out. Local records remain available on this device."))
        }
    }
    // endregion

    // region Gemini Live Voice Assistant
    @android.annotation.SuppressLint("MissingPermission")
    fun startGeminiLive() {
        val prefs = preferences.value
        if (!prefs.aiConsentGranted) {
            _bannerEvents.tryEmit(UiBannerEvent("Enable Cloud AI Processing in Settings to start Gemini Live."))
            return
        }
        if (!capabilities.isOnline()) {
            _bannerEvents.tryEmit(UiBannerEvent("You are offline. Connect to the internet to start Gemini Live."))
            return
        }
        if (!capabilities.hasMicPermission()) {
            _bannerEvents.tryEmit(UiBannerEvent("Microphone permission is needed for Gemini Live."))
            return
        }
        speechController.stopListening()
        speechController.stopSpeaking()
        viewModelScope.launch {
            val vocab = repository.getVocabularySnapshot()
            val learnedMemories = repository.getMemoriesSnapshot()
            val recentTurns = repository.getRecentConversationTurns(10)
            val recentIntents = intentHistoryManager.getRecentSummariesSnapshot(_userSession.value.uid, 10)
            liveController.startLiveSession(
                userSession = _userSession.value,
                vocabulary = vocab,
                memories = learnedMemories,
                recentTurns = recentTurns,
                recentIntentSummaries = recentIntents
            )
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun togglePauseGeminiLive() {
        if (!capabilities.hasMicPermission()) return
        liveController.togglePause()
    }

    fun stopGeminiLive() {
        liveController.stopLiveSession()
    }

    fun selectLiveVoice(voiceName: String) {
        liveController.selectVoice(voiceName)
    }

    fun clearLiveTranscripts() {
        liveController.clearTranscripts()
    }

    fun switchLiveToListening() {
        speechController.stopSpeaking()
        liveController.switchToListeningMode()
    }

    fun speakActivityBriefing() {
        val monitor = _activityMonitorState.value
        val active = monitor.activeItems
        val recentDone = monitor.recentlyCompleted
        val greeting = _userSession.value.firstName?.let { "Hi $it. " }.orEmpty()
        val briefing = buildString {
            append(greeting)
            if (active.isEmpty() && recentDone.isEmpty()) {
                append("All clear! You have no pending tasks, reminders, or active timers right now.")
            } else {
                if (active.isNotEmpty()) {
                    append("MAX Activity Monitor is tracking ${active.size} active ")
                    append(if (active.size == 1) "item. " else "items. ")
                    val top = active.take(3)
                    top.forEachIndexed { idx, item ->
                        if (idx > 0) append(" ")
                        append("${item.title}, ${item.countdownLabel}.")
                    }
                } else {
                    append("All active items are finished.")
                }
                if (recentDone.isNotEmpty()) {
                    append(" Recently completed: ${recentDone.first().title}.")
                }
            }
        }
        _activityMonitorState.value = monitor.copy(latestAnnouncement = briefing)
        if (!preferences.value.privateMode) {
            speechController.speak(briefing)
        } else {
            _bannerEvents.tryEmit(UiBannerEvent("Private Mode muted speech. $briefing"))
        }
    }

    fun sendMessageOrCommand(rawInput: String = _commandInputText.value) {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return
        if (liveState.value.connectionState == GeminiLiveConnectionState.LIVE) {
            liveController.sendTextIntoLiveSession(trimmed)
            _commandInputText.value = ""
        } else {
            submitCommand(trimmed)
        }
    }

    private suspend fun executeLiveToolCall(toolName: String, args: Map<String, String>): Pair<String, String?> {
        var recordedEntityId: String? = null
        val res: Pair<String, String?> = when (toolName) {
            "create_task" -> {
                val title = args["title"].orEmpty().ifBlank { "Untitled task" }
                val priority = args["priority"]?.uppercase()?.takeIf { it in listOf("LOW", "NORMAL", "HIGH", "URGENT") } ?: "NORMAL"
                val category = args["category"].orEmpty().ifBlank { "Personal" }
                val tags = args["tags"].orEmpty()
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                val followUp = args["followUpTarget"]?.takeIf { it.isNotBlank() && it != "null" }
                val (task, receipt) = repository.createTask(
                    title = title,
                    priority = priority,
                    category = category,
                    followUpTarget = followUp,
                    source = "voice",
                    tags = tags
                )
                recordedEntityId = task.id
                receipt.summary to receipt.operationId
            }
            "create_reminder" -> {
                val title = args["title"].orEmpty().ifBlank { "Reminder" }
                val mins = args["minutesFromNow"]?.toIntOrNull()?.coerceIn(1, 43_200) ?: 60
                val freq = args["recurrenceFreq"]?.uppercase()?.takeIf { it in listOf("NONE", "DAILY", "WEEKLY", "MONTHLY") } ?: "NONE"
                val (reminder, receipt) = repository.createReminder(
                    title = title,
                    triggerAtUtc = System.currentTimeMillis() + mins * 60_000L,
                    recurrenceFreq = freq,
                    recurrenceInterval = if (freq == "NONE") 0 else 1
                )
                recordedEntityId = reminder.id
                receipt.summary to receipt.operationId
            }
            "add_shopping_item" -> {
                val name = args["name"].orEmpty().ifBlank { "Item" }
                val qty = args["quantity"].orEmpty().ifBlank { "1" }
                val (item, receipt) = repository.addShoppingItem(name = name, quantity = qty)
                recordedEntityId = item.id
                receipt.summary to receipt.operationId
            }
            "log_expense" -> {
                val amount = args["amountInr"]?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0
                if (amount <= 0.0) {
                    "Could not log expense: invalid amount." to null
                } else {
                    val category = args["category"].orEmpty().ifBlank { "General" }
                    val merchant = args["merchant"].orEmpty()
                    val (expense, receipt) = repository.addExpense(amountInr = amount, category = category, merchant = merchant)
                    recordedEntityId = expense.id
                    receipt.summary to receipt.operationId
                }
            }
            "log_idea" -> {
                val title = args["title"].orEmpty().ifBlank { "New Idea" }
                val desc = args["description"].orEmpty()
                val (idea, receipt) = repository.createIdea(title = title, description = desc, source = "voice")
                recordedEntityId = idea.id
                receipt.summary to receipt.operationId
            }
            "save_note" -> {
                val title = args["title"].orEmpty().ifBlank { "Note" }
                val body = args["body"].orEmpty().ifBlank { title }
                val (note, receipt) = repository.createNote(title = title, body = body, source = "voice")
                recordedEntityId = note.id
                receipt.summary to receipt.operationId
            }
            "get_daily_summary" -> {
                val openTasks = tasks.value.count { it.status != "DONE" }
                val activeRem = reminders.value.count { it.state == "SCHEDULED" || it.state == "SNOOZED" }
                val totalSpend = formatInr(expenses.value.sumOf { it.amountMinorUnits })
                "You have $openTasks open tasks, $activeRem active reminders, and $totalSpend in logged expenses." to null
            }
            "remember_about_user" -> {
                val category = args["category"]?.uppercase()
                    ?.takeIf { it in listOf("PREFERENCE", "HABIT", "GOAL", "STYLE", "CONTEXT") } ?: "PREFERENCE"
                val fact = args["fact"].orEmpty().trim()
                val evidence = args["evidence"].orEmpty().ifBlank { "Shared during Gemini Live session" }
                if (fact.length < 3) {
                    "Skipped saving empty memory." to null
                } else {
                    val saved = repository.upsertOrReinforceMemory(
                        category = category,
                        fact = fact,
                        evidenceSummary = evidence,
                        confidence = 0.92
                    )
                    recordedEntityId = saved.id
                    "Learned & remembered [${saved.category}]: ${saved.fact}" to null
                }
            }
            "web_search" -> {
                val query = args["query"].orEmpty().trim()
                if (query.isBlank()) {
                    "Search query was empty." to null
                } else {
                    val learned = repository.getMemoriesSnapshot()
                    val recent = repository.getRecentConversationTurns(6)
                    val recentIntents = intentHistoryManager.getRecentSummariesSnapshot(_userSession.value.uid, 6)
                    when (val searchRes = searchAndImageService.groundedSearch(query, learned, recent, recentIntents, _userSession.value)) {
                        is MaxResult.Success -> {
                            val data = searchRes.data
                            _webSearchState.value = WebSearchUiState.Result(data)
                            recordConversationTurn(textSessionId, "USER", "Web search: $query", "search")
                            recordConversationTurn(textSessionId, "ASSISTANT", data.answerText.take(600), "search")
                            val sourceNote = if (data.sources.isNotEmpty()) {
                                " (Sources: ${data.sources.take(2).joinToString(", ") { it.title }})"
                            } else ""
                            "${data.answerText}$sourceNote" to null
                        }
                        is MaxResult.Failure -> {
                            "Web search failed: ${searchRes.error.userMessage}" to null
                        }
                    }
                }
            }
            "start_focus_session" -> {
                val label = args["label"].orEmpty().ifBlank { "Deep Focus" }
                val mins = args["durationMinutes"]?.toIntOrNull()?.coerceIn(1, 180) ?: 25
                startFocusTimer(label = label, minutes = mins, phase = PomodoroPhase.FOCUS)
                _selectedToolsTab.value = 4
                _navigationRequests.tryEmit("tools")
                "Started ${mins}-minute Pomodoro focus session \"$label\"." to null
            }
            else -> "Unsupported tool $toolName blocked by MAX." to null
        }

        // Persist structured intent summary for future Gemini follow-up context
        if (toolName != "unknown" && !res.first.startsWith("Unsupported tool")) {
            val summaryStatus = if (toolName == "web_search") IntentSummary.STATUS_SEARCH else IntentSummary.STATUS_LIVE_TOOL
            val utteranceHint = liveState.value.liveInputDraft.ifBlank {
                args.values.filter { it.isNotBlank() }.joinToString(" ")
            }.take(240)
            intentHistoryManager.recordIntentSummary(
                toolName = toolName,
                userUtterance = utteranceHint,
                summary = res.first.take(500),
                targetEntityId = recordedEntityId,
                status = summaryStatus,
                source = IntentSummary.SOURCE_LIVE,
                keyEntities = args
            )
            if (recordedEntityId != null) {
                contextHint = ConversationContextHint(
                    lastActionType = toolName,
                    lastEntityId = recordedEntityId,
                    lastSummary = res.first.take(220),
                    pendingProposalsSummary = null
                )
            }
        }

        if (Firebase.auth.currentUser != null && capabilities.isOnline()) {
            viewModelScope.launch { repository.syncWithCloudIfSignedIn() }
        }
        return res
    }
    // endregion

    // region Voice & Command Interpretation
    fun updateCommandInput(text: String) {
        _commandInputText.value = text
    }

    fun startVoiceCapture() {
        speechController.clearError()
        _commandStage.value = CommandStage.Listening
        speechController.startListening { transcript ->
            _commandInputText.value = transcript
            submitCommand(transcript)
        }
    }

    fun stopEverything() {
        liveController.stopLiveSession()
        speechController.stopListening()
        speechController.stopSpeaking()
        governor.interruptCurrent(InterruptReason.USER_STOP)
        if (_commandStage.value is CommandStage.Listening ||
            _commandStage.value is CommandStage.Processing ||
            _commandStage.value is CommandStage.Executing
        ) {
            _commandStage.value = CommandStage.Idle
        }
        _bannerEvents.tryEmit(UiBannerEvent("Stopped."))
    }

    fun submitCommand(rawInput: String = _commandInputText.value) {
        val utterance = rawInput.trim()
        if (utterance.isBlank()) return
        speechController.stopListening()

        val prefs = preferences.value
        if (!prefs.aiConsentGranted) {
            _commandStage.value = CommandStage.Error(MaxErrors.aiConsentRequired(), utterance)
            return
        }
        if (!capabilities.isOnline()) {
            _commandStage.value = CommandStage.Error(
                MaxErrors.aiOfflineOrFailed("Device is currently offline"),
                utterance
            )
            return
        }

        viewModelScope.launch {
            _commandStage.value = CommandStage.Processing(utterance)
            recordConversationTurn(textSessionId, "USER", utterance, "text")
            val result = governor.execute(
                label = "Understanding command",
                kind = ExecutionKind.USER_COMMAND
            ) { signal, _ ->
                when (val cp = signal.checkpoint()) {
                    is MaxResult.Failure -> cp
                    is MaxResult.Success -> {
                        val vocab = repository.getVocabularySnapshot()
                        val learnedMemories = repository.getMemoriesSnapshot()
                        val recentTurns = repository.getRecentConversationTurns(8)
                        val recentIntents = intentHistoryManager.getRecentSummariesSnapshot(_userSession.value.uid, 10)
                        val effectiveContextHint = contextHint ?: recentIntents.firstOrNull()?.let { latest ->
                            ConversationContextHint(
                                lastActionType = latest.toolName,
                                lastEntityId = latest.targetEntityId,
                                lastSummary = latest.summary,
                                pendingProposalsSummary = null
                            )
                        }
                        val planResult = interpreter.interpretCommand(
                            utterance = utterance,
                            timezoneId = TimeZone.getDefault().id,
                            nowMillis = System.currentTimeMillis(),
                            vocabulary = vocab,
                            contextHint = effectiveContextHint,
                            memories = learnedMemories,
                            recentTurns = recentTurns,
                            recentIntentSummaries = recentIntents,
                            userSession = _userSession.value
                        )
                        if (signal.isInterrupted) {
                            MaxResult.Failure(MaxErrors.interrupted("USER_STOP"))
                        } else {
                            planResult
                        }
                    }
                }
            }

            when (result) {
                is MaxResult.Failure -> {
                    _commandStage.value = CommandStage.Error(result.error, utterance)
                }
                is MaxResult.Success -> {
                    val plan = result.data
                    val replyToSave = plan.clarificationQuestion ?: plan.assistantReply
                    if (replyToSave.isNotBlank()) {
                        recordConversationTurn(textSessionId, "ASSISTANT", replyToSave, "text")
                    }
                    if (plan.needsClarification && !plan.clarificationQuestion.isNullOrBlank()) {
                        val pendingSummary = plan.proposals.joinToString("; ") { "${it.toolName}:${it.title}" }
                        contextHint = ConversationContextHint(
                            lastActionType = "CLARIFICATION",
                            lastEntityId = null,
                            lastSummary = utterance,
                            pendingProposalsSummary = pendingSummary
                        )
                        intentHistoryManager.recordIntentSummary(
                            toolName = "CLARIFICATION",
                            userUtterance = utterance,
                            summary = "Asked clarification: ${plan.clarificationQuestion}",
                            status = IntentSummary.STATUS_CLARIFICATION,
                            source = IntentSummary.SOURCE_TEXT,
                            keyEntities = buildMap {
                                if (pendingSummary.isNotBlank()) put("pending", pendingSummary.take(120))
                            }
                        )
                        _commandStage.value = CommandStage.NeedsClarification(
                            utterance = utterance,
                            question = plan.clarificationQuestion,
                            proposals = plan.proposals
                        )
                        speakIfAllowed(plan.clarificationQuestion)
                    } else if (plan.proposals.isEmpty()) {
                        intentHistoryManager.recordIntentSummary(
                            toolName = "CONVERSATION",
                            userUtterance = utterance,
                            summary = plan.assistantReply.take(400),
                            status = IntentSummary.STATUS_CONVERSATION,
                            source = IntentSummary.SOURCE_TEXT
                        )
                        _commandStage.value = CommandStage.Preview(
                            batchId = plan.batchId,
                            utterance = utterance,
                            assistantReply = plan.assistantReply,
                            proposals = emptyList(),
                            rejectedToolNames = plan.rejectedToolNames
                        )
                        speakIfAllowed(plan.assistantReply)
                    } else {
                        contextHint = ConversationContextHint(
                            lastActionType = plan.proposals.first().toolName,
                            lastEntityId = plan.proposals.first().targetExistingId,
                            lastSummary = utterance,
                            pendingProposalsSummary = plan.proposals.joinToString("; ") { "${it.toolName}:${it.title}" }
                        )
                        _commandStage.value = CommandStage.Preview(
                            batchId = plan.batchId,
                            utterance = utterance,
                            assistantReply = plan.assistantReply,
                            proposals = plan.proposals,
                            rejectedToolNames = plan.rejectedToolNames
                        )
                        speakIfAllowed(plan.assistantReply)
                    }
                }
            }
        }
    }

    fun toggleProposalSelection(proposalId: String) {
        val stage = _commandStage.value as? CommandStage.Preview ?: return
        val updated = stage.proposals.map {
            if (it.proposalId == proposalId) it.copy(selected = !it.selected) else it
        }
        _commandStage.value = stage.copy(proposals = updated)
    }

    fun editProposalTitle(proposalId: String, newTitle: String) {
        val stage = _commandStage.value as? CommandStage.Preview ?: return
        val updated = stage.proposals.map { prop ->
            if (prop.proposalId == proposalId) {
                val edited = prop.copy(title = newTitle)
                val valRes = ToolRegistry.validate(edited)
                edited.copy(validationError = (valRes as? MaxResult.Failure)?.error?.userMessage)
            } else prop
        }
        _commandStage.value = stage.copy(proposals = updated)
    }

    fun editProposalAmount(proposalId: String, amountText: String) {
        val stage = _commandStage.value as? CommandStage.Preview ?: return
        val parsed = amountText.toDoubleOrNull()
        val updated = stage.proposals.map { prop ->
            if (prop.proposalId == proposalId) {
                val edited = prop.copy(amountInr = parsed)
                val valRes = ToolRegistry.validate(edited)
                edited.copy(validationError = (valRes as? MaxResult.Failure)?.error?.userMessage)
            } else prop
        }
        _commandStage.value = stage.copy(proposals = updated)
    }

    fun shiftProposalReminderMinutes(proposalId: String, deltaMinutes: Int) {
        val stage = _commandStage.value as? CommandStage.Preview ?: return
        val updated = stage.proposals.map { prop ->
            if (prop.proposalId == proposalId) {
                val base = prop.triggerAtUtc ?: System.currentTimeMillis()
                val next = (base + deltaMinutes * 60_000L).coerceAtLeast(System.currentTimeMillis() + 60_000L)
                val edited = prop.copy(triggerAtUtc = next, triggerHumanLabel = com.example.data.repository.formatShortTime(next))
                val valRes = ToolRegistry.validate(edited)
                edited.copy(validationError = (valRes as? MaxResult.Failure)?.error?.userMessage)
            } else prop
        }
        _commandStage.value = stage.copy(proposals = updated)
    }

    fun confirmPreviewBatch() {
        val stage = _commandStage.value as? CommandStage.Preview ?: return
        val selected = stage.proposals.filter { it.selected }
        if (selected.isEmpty()) return

        viewModelScope.launch {
            _commandStage.value = CommandStage.Executing("Applying ${selected.size} action(s)...")
            when (val res = repository.executeProposedBatch(stage.batchId, stage.proposals)) {
                is MaxResult.Failure -> {
                    _commandStage.value = CommandStage.Error(res.error, stage.utterance)
                }
                is MaxResult.Success -> {
                    val batch = res.data
                    _commandStage.value = CommandStage.Result(batch)
                    _commandInputText.value = ""
                    speakIfAllowed(batch.headline)

                    // Record each succeeded outcome into IntentHistoryManager & update follow-up context hint
                    val proposalsById = selected.associateBy { it.proposalId }
                    val succeededOutcomes = batch.outcomes.filter { it.operationId != null }
                    succeededOutcomes.forEachIndexed { idx, outcome ->
                        val receipt = db.actionReceiptDao().getById(outcome.operationId!!)
                        if (receipt != null) {
                            val prop = proposalsById[outcome.proposalId]
                            val keyEntities = buildMap<String, String> {
                                if (!prop?.title.isNullOrBlank()) put("title", prop!!.title)
                                if (!prop?.triggerHumanLabel.isNullOrBlank()) put("time", prop!!.triggerHumanLabel)
                                if (!prop?.category.isNullOrBlank() && prop?.category != "General") put("category", prop!!.category)
                                if (prop?.amountInr != null) put("amountInr", prop.amountInr.toString())
                                if (!prop?.merchant.isNullOrBlank()) put("merchant", prop!!.merchant)
                                if (!prop?.quantity.isNullOrBlank() && prop?.quantity != "1") put("quantity", prop!!.quantity)
                                if (!prop?.contactQuery.isNullOrBlank()) put("contact", prop!!.contactQuery!!)
                                if (!prop?.followUpTarget.isNullOrBlank()) put("followUp", prop!!.followUpTarget!!)
                            }
                            intentHistoryManager.recordIntentSummary(
                                toolName = receipt.toolName,
                                userUtterance = stage.utterance,
                                summary = receipt.summary,
                                targetEntityId = receipt.targetEntityId,
                                status = IntentSummary.STATUS_EXECUTED,
                                source = IntentSummary.SOURCE_TEXT,
                                keyEntities = keyEntities
                            )
                            if (idx == 0) {
                                contextHint = ConversationContextHint(
                                    lastActionType = receipt.toolName,
                                    lastEntityId = receipt.targetEntityId,
                                    lastSummary = receipt.summary,
                                    pendingProposalsSummary = null
                                )
                            }
                        }
                    }

                    // Trigger device/UI side effects for special tools
                    selected.forEach { prop ->
                        when (prop.toolName) {
                            ToolRegistry.START_FOCUS_SESSION -> {
                                startFocusTimer(
                                    label = prop.title.ifBlank { "Deep Focus" },
                                    minutes = prop.durationMinutes ?: 25,
                                    phase = PomodoroPhase.FOCUS
                                )
                                _selectedToolsTab.value = 4
                                _navigationRequests.tryEmit("tools")
                            }
                            ToolRegistry.SEARCH_CONTACT_DIAL -> {
                                searchContactsForDial(prop.contactQuery.orEmpty())
                            }
                            ToolRegistry.SEARCH_SAVED_ITEMS -> {
                                _vaultSearchPrefill.value = prop.detail.ifBlank { prop.title }
                                _navigationRequests.tryEmit("vault")
                            }
                            ToolRegistry.DAILY_OVERVIEW -> {
                                _navigationRequests.tryEmit("today")
                            }
                            ToolRegistry.BREAK_DOWN_TASK -> {
                                val matchingTask = tasks.value.firstOrNull {
                                    it.title.contains(prop.title, ignoreCase = true)
                                }
                                if (matchingTask != null) {
                                    requestAiTaskBreakdown(matchingTask)
                                }
                            }
                        }
                    }

                    // Background cloud sync if signed in
                    if (Firebase.auth.currentUser != null && capabilities.isOnline()) {
                        repository.syncWithCloudIfSignedIn()
                    }
                }
            }
        }
    }

    fun resetCommandStage() {
        _commandStage.value = CommandStage.Idle
    }

    fun undoOperation(operationId: String) {
        viewModelScope.launch {
            val receiptBeforeUndo = db.actionReceiptDao().getById(operationId)
            when (val res = repository.undoOperation(operationId)) {
                is MaxResult.Success -> {
                    intentHistoryManager.markIntentUndone(
                        targetEntityId = receiptBeforeUndo?.targetEntityId,
                        fallbackSummary = "Undone: ${receiptBeforeUndo?.summary ?: res.data}"
                    )
                    _bannerEvents.tryEmit(UiBannerEvent(res.data))
                }
                is MaxResult.Failure -> _bannerEvents.tryEmit(UiBannerEvent(res.error.userMessage))
            }
        }
    }

    private fun speakIfAllowed(text: String) {
        val prefs = preferences.value
        if (prefs.ttsSpokenFeedback && !prefs.privateMode) {
            speechController.speak(text)
        }
    }
    // endregion

    // region Task Categories, Tags & Timeline Filters
    fun selectTodayCategory(category: String?) {
        _todayCategoryFilter.value = category
    }

    fun selectTasksCategory(category: String?) {
        _tasksCategoryFilter.value = category
    }

    fun selectTasksTag(tag: String?) {
        _tasksTagFilter.value = if (_tasksTagFilter.value.equals(tag, ignoreCase = true)) null else tag
    }

    fun selectTasksSubFilter(filter: String) {
        _tasksSubFilter.value = filter
    }

    fun openTasksTimelineHistory(categoryFilter: String? = null) {
        _tasksSubFilter.value = "DONE"
        if (categoryFilter != null) {
            _tasksCategoryFilter.value = categoryFilter
        }
        _navigationRequests.tryEmit("tasks")
    }

    fun addCustomCategory(name: String, colorHex: Long) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val created = repository.createTaskCategory(name = name, colorHex = colorHex)
            _bannerEvents.tryEmit(UiBannerEvent("Category \"${created.name}\" added."))
        }
    }

    fun updateTaskCategoryAndTags(taskId: String, category: String, tags: List<String>) {
        viewModelScope.launch {
            val receipt = repository.updateTaskCategoryAndTags(taskId, category, tags)
            if (receipt != null) {
                _bannerEvents.tryEmit(UiBannerEvent(receipt.summary, receipt.operationId))
            }
        }
    }
    // endregion

    // region Manual CRUD & Domain Flows
    fun addTaskManual(
        title: String,
        description: String,
        priority: String,
        category: String,
        topThree: Boolean,
        followUpTarget: String?,
        dueAtUtc: Long? = null,
        tags: List<String> = emptyList()
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val (_, receipt) = repository.createTask(
                title = title,
                description = description,
                priority = priority,
                category = category,
                dueAtUtc = dueAtUtc,
                topThree = topThree,
                followUpTarget = followUpTarget,
                source = "manual",
                tags = tags
            )
            _bannerEvents.tryEmit(UiBannerEvent(receipt.summary, receipt.operationId))
        }
    }

    fun toggleTaskDone(taskId: String) {
        viewModelScope.launch {
            val before = tasks.value.firstOrNull { it.id == taskId }
            val receipt = repository.toggleTaskDone(taskId)
            if (receipt != null) {
                if (before != null && before.status != "DONE") {
                    recordCompletedActivity(
                        id = before.id,
                        kind = MonitoredActivityKind.TASK,
                        title = before.title,
                        message = "Finished! \"${before.title}\" removed from active tasks and flagged COMPLETED.",
                        undoOperationId = receipt.operationId,
                        speak = true,
                        notify = false
                    )
                } else {
                    _bannerEvents.tryEmit(UiBannerEvent(receipt.summary, receipt.operationId))
                }
            }
        }
    }

    fun toggleTopThree(taskId: String) = viewModelScope.launch { repository.toggleTopThree(taskId) }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            val receipt = repository.softDeleteTask(taskId)
            if (receipt != null) _bannerEvents.tryEmit(UiBannerEvent(receipt.summary, receipt.operationId))
        }
    }

    fun toggleTaskStep(stepId: String, done: Boolean) = viewModelScope.launch {
        val targetStep = taskSteps.value.firstOrNull { it.id == stepId }
        repository.toggleTaskStep(stepId, done)
        if (done && targetStep != null) {
            val parentTask = tasks.value.firstOrNull { it.id == targetStep.taskId }
            val siblingSteps = taskSteps.value.filter { it.taskId == targetStep.taskId }
            val allComplete = siblingSteps.isNotEmpty() && siblingSteps.all { step ->
                if (step.id == stepId) true else step.done
            }
            if (allComplete && parentTask != null && parentTask.status != "DONE") {
                val receipt = repository.toggleTaskDone(parentTask.id)
                recordCompletedActivity(
                    id = parentTask.id,
                    kind = MonitoredActivityKind.TASK,
                    title = parentTask.title,
                    message = "Finished! All subtasks for \"${parentTask.title}\" are done — removed from active tasks and flagged COMPLETED.",
                    undoOperationId = receipt?.operationId,
                    speak = true,
                    notify = true
                )
            }
        }
    }

    fun requestAiTaskBreakdown(task: TaskEntity) {
        val prefs = preferences.value
        if (!prefs.aiConsentGranted) {
            _breakdownDialog.value = BreakdownDialogState.Error(task, MaxErrors.aiConsentRequired().userMessage)
            return
        }
        if (!capabilities.isOnline()) {
            _breakdownDialog.value = BreakdownDialogState.Error(task, "You are offline. Connect to generate AI subtasks, or edit manually.")
            return
        }
        viewModelScope.launch {
            _breakdownDialog.value = BreakdownDialogState.Loading(task)
            when (val res = interpreter.suggestTaskBreakdown(task.title, task.description)) {
                is MaxResult.Success -> {
                    _breakdownDialog.value = BreakdownDialogState.Preview(
                        task = task,
                        rationale = res.data.first,
                        editableSteps = res.data.second
                    )
                }
                is MaxResult.Failure -> {
                    _breakdownDialog.value = BreakdownDialogState.Error(task, res.error.userMessage)
                }
            }
        }
    }

    fun updateBreakdownStep(index: Int, newValue: String) {
        val current = _breakdownDialog.value as? BreakdownDialogState.Preview ?: return
        val mutable = current.editableSteps.toMutableList()
        if (index in mutable.indices) {
            mutable[index] = newValue
            _breakdownDialog.value = current.copy(editableSteps = mutable)
        }
    }

    fun removeBreakdownStep(index: Int) {
        val current = _breakdownDialog.value as? BreakdownDialogState.Preview ?: return
        val mutable = current.editableSteps.toMutableList()
        if (index in mutable.indices) {
            mutable.removeAt(index)
            _breakdownDialog.value = current.copy(editableSteps = mutable)
        }
    }

    fun saveApprovedBreakdown() {
        val current = _breakdownDialog.value as? BreakdownDialogState.Preview ?: return
        val cleanSteps = current.editableSteps.map { it.trim() }.filter { it.isNotBlank() }
        viewModelScope.launch {
            repository.saveTaskSteps(current.task.id, cleanSteps)
            _breakdownDialog.value = BreakdownDialogState.Hidden
            _bannerEvents.tryEmit(UiBannerEvent("Saved ${cleanSteps.size} subtasks for ${current.task.title}"))
        }
    }

    fun dismissBreakdownDialog() {
        _breakdownDialog.value = BreakdownDialogState.Hidden
    }

    fun addReminderManual(
        title: String,
        triggerAtUtc: Long,
        recurrenceFreq: String,
        recurrenceInterval: Int,
        priority: String
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val (_, receipt) = repository.createReminder(
                title = title,
                triggerAtUtc = triggerAtUtc,
                recurrenceFreq = recurrenceFreq,
                recurrenceInterval = recurrenceInterval,
                priority = priority
            )
            _bannerEvents.tryEmit(UiBannerEvent(receipt.summary, receipt.operationId))
        }
    }

    fun markReminderDone(id: String) = viewModelScope.launch {
        val existing = reminders.value.firstOrNull { it.id == id }
        val receipt = repository.markReminderDone(id)
        if (receipt != null && existing != null) {
            recordCompletedActivity(
                id = existing.id,
                kind = MonitoredActivityKind.REMINDER,
                title = existing.title,
                message = "Finished! Reminder \"${existing.title}\" removed from active list and flagged COMPLETED.",
                undoOperationId = receipt.operationId,
                speak = true,
                notify = false
            )
        } else if (receipt != null) {
            _bannerEvents.tryEmit(UiBannerEvent(receipt.summary, receipt.operationId))
        }
    }

    fun snoozeReminder(id: String, minutes: Int = 15) = viewModelScope.launch {
        repository.snoozeReminder(id, minutes)?.let { _bannerEvents.tryEmit(UiBannerEvent(it.summary, it.operationId)) }
    }

    fun skipReminder(id: String) = viewModelScope.launch {
        repository.skipReminder(id)?.let { _bannerEvents.tryEmit(UiBannerEvent(it.summary, it.operationId)) }
    }

    fun deleteReminder(id: String) = viewModelScope.launch {
        repository.softDeleteReminder(id)?.let { _bannerEvents.tryEmit(UiBannerEvent(it.summary, it.operationId)) }
    }

    fun addNoteManual(title: String, body: String, tagsCsv: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val (_, receipt) = repository.createNote(title, body, tagsCsv)
            _bannerEvents.tryEmit(UiBannerEvent(receipt.summary, receipt.operationId))
        }
    }

    fun deleteNote(id: String) = viewModelScope.launch {
        repository.softDeleteNote(id)?.let { _bannerEvents.tryEmit(UiBannerEvent(it.summary, it.operationId)) }
    }

    fun addIdeaWithDuplicateCheck(
        title: String,
        description: String,
        module: String,
        category: String,
        priority: String
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val duplicate = repository.findPotentialDuplicateIdea(title)
            if (duplicate != null) {
                _duplicateIdeaPrompt.value = DuplicateIdeaPrompt(
                    proposedTitle = title.trim(),
                    proposedDescription = description.trim(),
                    proposedModule = module.ifBlank { "General" },
                    proposedCategory = category.ifBlank { "Feature" },
                    proposedPriority = priority,
                    existingIdea = duplicate
                )
            } else {
                val (_, receipt) = repository.createIdea(title, description, module, category, priority)
                _bannerEvents.tryEmit(UiBannerEvent(receipt.summary, receipt.operationId))
            }
        }
    }

    fun confirmIdeaDuplicateDecision(linkToExisting: Boolean) {
        val prompt = _duplicateIdeaPrompt.value ?: return
        _duplicateIdeaPrompt.value = null
        viewModelScope.launch {
            val (_, receipt) = repository.createIdea(
                title = prompt.proposedTitle,
                description = prompt.proposedDescription,
                module = prompt.proposedModule,
                category = prompt.proposedCategory,
                priority = prompt.proposedPriority,
                linkedDuplicateId = if (linkToExisting) prompt.existingIdea.id else null
            )
            _bannerEvents.tryEmit(UiBannerEvent(receipt.summary, receipt.operationId))
        }
    }

    fun dismissDuplicateIdeaPrompt() {
        _duplicateIdeaPrompt.value = null
    }

    fun updateIdeaStatus(ideaId: String, status: String) = viewModelScope.launch {
        repository.updateIdeaStatus(ideaId, status)
    }

    fun deleteIdea(ideaId: String) = viewModelScope.launch {
        repository.softDeleteIdea(ideaId)?.let { _bannerEvents.tryEmit(UiBannerEvent(it.summary, it.operationId)) }
    }

    fun addVocabulary(alias: String, canonical: String, category: String) {
        if (alias.isBlank() || canonical.isBlank()) return
        viewModelScope.launch {
            repository.addVocabulary(alias, canonical, category)
            _bannerEvents.tryEmit(UiBannerEvent("Vocabulary saved: $alias → $canonical"))
        }
    }

    fun deleteVocabulary(id: String) = viewModelScope.launch { repository.deleteVocabulary(id) }

    fun addShoppingManual(name: String, quantity: String, category: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val (_, receipt) = repository.addShoppingItem(name, quantity, category)
            _bannerEvents.tryEmit(UiBannerEvent(receipt.summary, receipt.operationId))
        }
    }

    fun toggleShoppingBought(id: String) = viewModelScope.launch {
        val currentItems = shoppingItems.value
        val target = currentItems.firstOrNull { it.id == id }
        repository.toggleShoppingBought(id)
        if (target != null && !target.bought) {
            val remainingUnbought = currentItems.count { it.id != id && !it.bought }
            if (remainingUnbought == 0 && currentItems.isNotEmpty()) {
                recordCompletedActivity(
                    id = "shopping_all_${System.currentTimeMillis()}",
                    kind = MonitoredActivityKind.SHOPPING,
                    title = "Shopping List",
                    message = "Finished! All shopping items checked off and flagged COMPLETED.",
                    undoOperationId = null,
                    speak = true,
                    notify = true
                )
            }
        }
    }
    fun deleteShoppingItem(id: String) = viewModelScope.launch {
        repository.softDeleteShoppingItem(id)?.let { _bannerEvents.tryEmit(UiBannerEvent(it.summary, it.operationId)) }
    }

    fun addExpenseManual(amountInr: Double, category: String, merchant: String, note: String) {
        if (amountInr <= 0.0) return
        viewModelScope.launch {
            val (_, receipt) = repository.addExpense(amountInr, category, merchant, note)
            _bannerEvents.tryEmit(UiBannerEvent(receipt.summary, receipt.operationId))
        }
    }

    fun deleteExpense(id: String) = viewModelScope.launch {
        repository.softDeleteExpense(id)?.let { _bannerEvents.tryEmit(UiBannerEvent(it.summary, it.operationId)) }
    }

    fun updateVaultSearchPrefill(q: String) {
        _vaultSearchPrefill.value = q
    }
    // endregion

    // region Focus Timer (25-Minute Pomodoro Cycle)
    fun selectPomodoroPhase(phase: PomodoroPhase) {
        if (_focusState.value.isRunning) return
        val current = _focusState.value
        val nextLabel = when {
            phase == PomodoroPhase.FOCUS && (current.label == PomodoroPhase.SHORT_BREAK.displayName || current.label == PomodoroPhase.LONG_BREAK.displayName) -> "Deep Focus"
            phase != PomodoroPhase.FOCUS -> phase.displayName
            else -> current.label
        }
        _focusState.value = current.copy(
            label = nextLabel,
            phase = phase,
            plannedMinutes = phase.defaultMinutes,
            remainingSeconds = phase.defaultMinutes * 60,
            isRunning = false,
            startedAtUtc = 0L,
            endAtUtc = 0L,
            completionAlert = null
        )
    }

    fun updateFocusLabel(newLabel: String) {
        _focusState.value = _focusState.value.copy(label = newLabel.take(60))
    }

    fun selectFocusDuration(minutes: Int, label: String = _focusState.value.label) {
        if (_focusState.value.isRunning) return
        val clamped = minutes.coerceIn(1, 180)
        _focusState.value = _focusState.value.copy(
            label = label.ifBlank { _focusState.value.phase.displayName },
            plannedMinutes = clamped,
            remainingSeconds = clamped * 60,
            isRunning = false,
            startedAtUtc = 0L,
            endAtUtc = 0L,
            completionAlert = null
        )
    }

    fun startFocusTimer(
        label: String = _focusState.value.label,
        minutes: Int = _focusState.value.plannedMinutes,
        phase: PomodoroPhase = _focusState.value.phase
    ) {
        focusTickerJob?.cancel()
        val current = _focusState.value
        val clampedMinutes = minutes.coerceIn(1, 180)
        val totalSeconds = clampedMinutes * 60
        val resuming = current.phase == phase &&
            current.plannedMinutes == clampedMinutes &&
            current.remainingSeconds in 1 until totalSeconds
        val remaining = if (resuming) current.remainingSeconds else totalSeconds
        val now = System.currentTimeMillis()
        val started = if (resuming && current.startedAtUtc > 0L) current.startedAtUtc else now
        val targetEndAtUtc = now + remaining * 1_000L

        _focusState.value = current.copy(
            label = label.trim().ifBlank { if (phase == PomodoroPhase.FOCUS) "Deep Focus" else phase.displayName },
            phase = phase,
            plannedMinutes = clampedMinutes,
            remainingSeconds = remaining,
            isRunning = true,
            startedAtUtc = started,
            endAtUtc = targetEndAtUtc,
            completionAlert = null
        )

        focusTickerJob = viewModelScope.launch {
            while (_focusState.value.isRunning) {
                val state = _focusState.value
                val secsLeft = (((state.endAtUtc - System.currentTimeMillis()) + 999L) / 1_000L)
                    .toInt()
                    .coerceAtLeast(0)
                if (secsLeft != state.remainingSeconds) {
                    _focusState.value = state.copy(remainingSeconds = secsLeft)
                }
                if (secsLeft <= 0) {
                    onPomodoroSessionCompleted(
                        finished = _focusState.value,
                        completedMinutes = state.plannedMinutes
                    )
                    break
                }
                delay(500L)
            }
        }
    }

    fun pauseFocusTimer() {
        focusTickerJob?.cancel()
        val current = _focusState.value
        if (!current.isRunning) return
        val secsLeft = if (current.endAtUtc > 0L) {
            (((current.endAtUtc - System.currentTimeMillis()) + 999L) / 1_000L).toInt().coerceAtLeast(0)
        } else {
            current.remainingSeconds
        }
        _focusState.value = current.copy(
            remainingSeconds = secsLeft,
            isRunning = false,
            endAtUtc = 0L
        )
    }

    fun completeFocusEarly() {
        focusTickerJob?.cancel()
        val current = _focusState.value
        val totalSeconds = current.plannedMinutes * 60
        val elapsedSeconds = (totalSeconds - current.remainingSeconds).coerceAtLeast(0)
        val completedMins = if (elapsedSeconds >= 60) {
            (elapsedSeconds / 60).coerceAtMost(current.plannedMinutes)
        } else {
            current.plannedMinutes.coerceAtMost(1)
        }
        viewModelScope.launch {
            onPomodoroSessionCompleted(
                finished = current.copy(
                    startedAtUtc = if (current.startedAtUtc > 0L) current.startedAtUtc else System.currentTimeMillis()
                ),
                completedMinutes = completedMins
            )
        }
    }

    fun resetFocusTimer() {
        focusTickerJob?.cancel()
        val current = _focusState.value
        val elapsedMins = ((current.plannedMinutes * 60 - current.remainingSeconds) / 60).coerceAtLeast(0)
        if (elapsedMins >= 1 && current.startedAtUtc > 0L && current.phase == PomodoroPhase.FOCUS) {
            viewModelScope.launch {
                repository.recordFocusSession(
                    label = current.label,
                    plannedMinutes = current.plannedMinutes,
                    completedMinutes = elapsedMins,
                    status = "CANCELLED",
                    startedAtUtc = current.startedAtUtc
                )
                intentHistoryManager.recordIntentSummary(
                    toolName = ToolRegistry.START_FOCUS_SESSION,
                    userUtterance = "Reset focus timer: ${current.label}",
                    summary = "Stopped Pomodoro \"${current.label}\" after ${elapsedMins}/${current.plannedMinutes} min.",
                    status = IntentSummary.STATUS_EXECUTED,
                    source = IntentSummary.SOURCE_TEXT,
                    keyEntities = mapOf(
                        "label" to current.label,
                        "completedMinutes" to elapsedMins.toString(),
                        "status" to "CANCELLED"
                    )
                )
            }
        }
        _focusState.value = current.copy(
            remainingSeconds = current.plannedMinutes * 60,
            isRunning = false,
            startedAtUtc = 0L,
            endAtUtc = 0L,
            completionAlert = null
        )
    }

    fun dismissFocusCompletionAlert() {
        _focusState.value = _focusState.value.copy(completionAlert = null)
    }

    fun startNextPomodoroPhaseFromAlert() {
        val alert = _focusState.value.completionAlert ?: return
        val nextPhase = alert.nextRecommendedPhase
        val nextLabel = if (nextPhase == PomodoroPhase.FOCUS) "Deep Focus" else nextPhase.displayName
        val resetCycle = alert.completedPhase == PomodoroPhase.LONG_BREAK
        _focusState.value = _focusState.value.copy(
            phase = nextPhase,
            label = nextLabel,
            plannedMinutes = nextPhase.defaultMinutes,
            remainingSeconds = nextPhase.defaultMinutes * 60,
            completedPomodorosInCycle = if (resetCycle) 0 else _focusState.value.completedPomodorosInCycle,
            completionAlert = null
        )
        startFocusTimer(
            label = nextLabel,
            minutes = nextPhase.defaultMinutes,
            phase = nextPhase
        )
    }

    private suspend fun onPomodoroSessionCompleted(
        finished: FocusTimerState,
        completedMinutes: Int
    ) {
        val now = System.currentTimeMillis()
        val startedAt = if (finished.startedAtUtc > 0L) finished.startedAtUtc else now
        val isFocusPhase = finished.phase == PomodoroPhase.FOCUS
        val nextCycleCount = when (finished.phase) {
            PomodoroPhase.FOCUS -> (finished.completedPomodorosInCycle % 4) + 1
            PomodoroPhase.SHORT_BREAK -> finished.completedPomodorosInCycle
            PomodoroPhase.LONG_BREAK -> 0
        }
        val nextRecommendedPhase = when (finished.phase) {
            PomodoroPhase.FOCUS -> if (nextCycleCount >= 4) PomodoroPhase.LONG_BREAK else PomodoroPhase.SHORT_BREAK
            PomodoroPhase.SHORT_BREAK, PomodoroPhase.LONG_BREAK -> PomodoroPhase.FOCUS
        }

        val sessionLabel = if (isFocusPhase) {
            finished.label.ifBlank { "Deep Focus" }
        } else {
            finished.phase.displayName
        }

        // 1. Log session to Room Focus History + Action Receipts log
        repository.recordFocusSession(
            label = sessionLabel,
            plannedMinutes = finished.plannedMinutes,
            completedMinutes = completedMinutes.coerceAtLeast(1),
            status = "COMPLETED",
            startedAtUtc = startedAt
        )

        // 2. Log intent summary for Gemini AI follow-up context
        intentHistoryManager.recordIntentSummary(
            toolName = ToolRegistry.START_FOCUS_SESSION,
            userUtterance = "Completed ${finished.phase.displayName}: $sessionLabel",
            summary = "Completed ${finished.phase.displayName} \"$sessionLabel\" ($completedMinutes/${finished.plannedMinutes} min, Pomodoro $nextCycleCount/4).",
            status = IntentSummary.STATUS_EXECUTED,
            source = IntentSummary.SOURCE_TEXT,
            keyEntities = mapOf(
                "label" to sessionLabel,
                "phase" to finished.phase.name,
                "minutes" to completedMinutes.toString(),
                "cycle" to "$nextCycleCount/4"
            )
        )

        val alertTitle = if (isFocusPhase) {
            "Pomodoro Complete! ($nextCycleCount/4)"
        } else {
            "${finished.phase.displayName} Finished!"
        }
        val alertMessage = if (isFocusPhase) {
            "Finished! \"$sessionLabel\" (${completedMinutes}m) logged to history. Time for a ${nextRecommendedPhase.defaultMinutes}-minute ${nextRecommendedPhase.displayName.lowercase()}."
        } else {
            "Break complete! Ready for your next 25-minute Pomodoro focus session."
        }

        val completionAlert = FocusCompletionAlert(
            label = sessionLabel,
            completedPhase = finished.phase,
            completedMinutes = completedMinutes.coerceAtLeast(1),
            plannedMinutes = finished.plannedMinutes,
            completedPomodorosInCycle = nextCycleCount,
            nextRecommendedPhase = nextRecommendedPhase,
            loggedAtUtc = now
        )

        // Reset timer state cleanly ready for next cycle while surfacing completion alert
        _focusState.value = finished.copy(
            isRunning = false,
            remainingSeconds = nextRecommendedPhase.defaultMinutes * 60,
            plannedMinutes = nextRecommendedPhase.defaultMinutes,
            phase = nextRecommendedPhase,
            label = if (nextRecommendedPhase == PomodoroPhase.FOCUS) "Deep Focus" else nextRecommendedPhase.displayName,
            startedAtUtc = 0L,
            endAtUtc = 0L,
            completedPomodorosInCycle = nextCycleCount,
            completionAlert = completionAlert
        )

        // 3. Fire multi-sensory completion alerts (Notification + Vibration + Chime)
        FocusAlertHelper.triggerCompletionAlert(
            context = getApplication(),
            notificationId = ("focus_done_$now").hashCode(),
            title = alertTitle,
            message = alertMessage,
            privateMode = preferences.value.privateMode
        )

        // 4. Record in Activity Monitor + spoken feedback + live system announcement
        recordCompletedActivity(
            id = "focus_$now",
            kind = MonitoredActivityKind.FOCUS,
            title = sessionLabel,
            message = alertMessage,
            undoOperationId = null,
            speak = true,
            notify = false
        )
    }
    // endregion

    // region Contacts & Dialer
    fun searchContactsForDial(query: String) {
        if (!contactsAdapter.hasPermission()) {
            _contactDisambiguation.value = ContactDisambiguationState(
                query = query,
                candidates = emptyList(),
                permissionNeeded = true
            )
            return
        }
        val candidates = contactsAdapter.searchContacts(query)
        _contactDisambiguation.value = ContactDisambiguationState(
            query = query,
            candidates = candidates,
            permissionNeeded = false
        )
    }

    fun dialCandidate(candidate: ContactCandidate) {
        val opened = contactsAdapter.openDialer(candidate.phoneNumber)
        _contactDisambiguation.value = null
        if (opened) {
            _bannerEvents.tryEmit(UiBannerEvent("Opened dialer for ${candidate.displayName} (${candidate.phoneNumber})"))
        } else {
            _bannerEvents.tryEmit(UiBannerEvent("No dialer app available on this device."))
        }
    }

    fun dismissContactDisambiguation() {
        _contactDisambiguation.value = null
    }
    // endregion

    // region Self-Learning Memory, Google Search Grounding & Image Studio
    fun selectVaultTab(index: Int) {
        _selectedVaultTab.value = index.coerceIn(0, 3)
    }

    fun selectToolsTab(index: Int) {
        _selectedToolsTab.value = index.coerceIn(0, 5)
    }

    fun openAiMemoryTab() {
        _selectedVaultTab.value = 0
        _navigationRequests.tryEmit(ROUTE_VAULT)
    }

    fun openWebSearchTab() {
        _selectedToolsTab.value = 0
        _navigationRequests.tryEmit(ROUTE_TOOLS)
    }

    fun openImageStudioTab() {
        _selectedToolsTab.value = 1
        _navigationRequests.tryEmit(ROUTE_TOOLS)
    }

    private fun recordConversationTurn(sessionId: String, speaker: String, text: String, source: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.saveConversationTurn(sessionId, speaker, text, source)
            turnsSinceLastReflection++
            if (turnsSinceLastReflection >= 4 && !preferences.value.privateMode &&
                preferences.value.aiConsentGranted && capabilities.isOnline()
            ) {
                turnsSinceLastReflection = 0
                reflectAndLearnFromConversations(silent = true)
            }
        }
    }

    fun reflectAndLearnFromConversations(silent: Boolean = false) {
        if (_learningState.value.isLearning) return
        val prefs = preferences.value
        if (!prefs.aiConsentGranted) {
            if (!silent) _bannerEvents.tryEmit(UiBannerEvent("Enable Cloud AI Processing in Settings to run adaptive learning."))
            return
        }
        if (!capabilities.isOnline()) {
            if (!silent) _bannerEvents.tryEmit(UiBannerEvent("Connect to the internet so MAX can reflect on past conversations."))
            return
        }

        viewModelScope.launch {
            _learningState.value = _learningState.value.copy(isLearning = true)
            val recentTurns = repository.getRecentConversationTurns(30)
            val recentIntents = intentHistoryManager.getRecentSummariesSnapshot(_userSession.value.uid, 12)
            if (recentTurns.isEmpty() && recentIntents.isEmpty()) {
                _learningState.value = _learningState.value.copy(isLearning = false)
                if (!silent) _bannerEvents.tryEmit(UiBannerEvent("Talk or type with MAX first so it has conversation history to learn from."))
                return@launch
            }
            val existingMemories = repository.getMemoriesSnapshot()
            when (val res = interpreter.reflectAndLearnFromConversations(recentTurns, existingMemories, recentIntents, _userSession.value)) {
                is MaxResult.Success -> {
                    val data = res.data
                    data.insights.forEach { insight ->
                        repository.upsertOrReinforceMemory(
                            category = insight.category,
                            fact = insight.fact,
                            evidenceSummary = insight.evidenceSummary,
                            confidence = insight.confidence,
                            reinforcesMemoryId = insight.reinforcesMemoryId
                        )
                    }
                    turnsSinceLastReflection = 0
                    _learningState.value = LearningUiState(
                        isLearning = false,
                        lastSummary = data.improvementSummary,
                        lastLearnedAtUtc = System.currentTimeMillis()
                    )
                    if (!silent || data.insights.isNotEmpty()) {
                        val badge = if (data.insights.isNotEmpty()) {
                            "MAX learned ${data.insights.size} insight${if (data.insights.size == 1) "" else "s"} from your conversations."
                        } else {
                            data.improvementSummary
                        }
                        _bannerEvents.tryEmit(UiBannerEvent(badge))
                    }
                    if (Firebase.auth.currentUser != null && capabilities.isOnline()) {
                        repository.syncWithCloudIfSignedIn()
                    }
                }
                is MaxResult.Failure -> {
                    _learningState.value = _learningState.value.copy(isLearning = false)
                    if (!silent) _bannerEvents.tryEmit(UiBannerEvent(res.error.userMessage))
                }
            }
        }
    }

    fun addManualMemory(category: String, fact: String) {
        if (fact.isBlank()) return
        viewModelScope.launch {
            val saved = repository.upsertOrReinforceMemory(
                category = category,
                fact = fact,
                evidenceSummary = "Added manually by you",
                confidence = 1.0
            )
            _bannerEvents.tryEmit(UiBannerEvent("MAX will remember: ${saved.fact.take(60)}"))
            if (Firebase.auth.currentUser != null && capabilities.isOnline()) {
                repository.syncWithCloudIfSignedIn()
            }
        }
    }

    fun toggleMemoryPinned(id: String) = viewModelScope.launch {
        repository.toggleMemoryPinned(id)
    }

    fun deleteMemory(id: String) = viewModelScope.launch {
        repository.softDeleteMemory(id)?.let {
            _bannerEvents.tryEmit(UiBannerEvent(it.summary, it.operationId))
        }
    }

    fun clearConversationHistory() = viewModelScope.launch {
        repository.clearConversationHistory()
        _bannerEvents.tryEmit(UiBannerEvent("Conversation history cleared."))
    }

    fun clearIntentHistory() = viewModelScope.launch {
        contextHint = null
        intentHistoryManager.clearHistory(uid = _userSession.value.uid, clearCloud = true)
        _bannerEvents.tryEmit(UiBannerEvent("Recent intent context cleared."))
    }

    fun askGoogleSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        if (!preferences.value.aiConsentGranted) {
            _webSearchState.value = WebSearchUiState.Error(clean, MaxErrors.aiConsentRequired().userMessage)
            return
        }
        if (!capabilities.isOnline()) {
            _webSearchState.value = WebSearchUiState.Error(clean, "You are offline. Connect to the internet to run Google Search Grounding.")
            return
        }

        viewModelScope.launch {
            _webSearchState.value = WebSearchUiState.Searching(clean)
            recordConversationTurn(textSessionId, "USER", "Search: $clean", "search")
            val learned = repository.getMemoriesSnapshot()
            val recent = repository.getRecentConversationTurns(6)
            val recentIntents = intentHistoryManager.getRecentSummariesSnapshot(_userSession.value.uid, 6)
            when (val res = searchAndImageService.groundedSearch(clean, learned, recent, recentIntents, _userSession.value)) {
                is MaxResult.Success -> {
                    _webSearchState.value = WebSearchUiState.Result(res.data)
                    recordConversationTurn(textSessionId, "ASSISTANT", res.data.answerText.take(600), "search")
                    intentHistoryManager.recordIntentSummary(
                        toolName = "web_search",
                        userUtterance = clean,
                        summary = "Searched \"$clean\": ${res.data.answerText.take(260)}",
                        status = IntentSummary.STATUS_SEARCH,
                        source = IntentSummary.SOURCE_SEARCH,
                        keyEntities = mapOf("query" to clean.take(100))
                    )
                }
                is MaxResult.Failure -> {
                    _webSearchState.value = WebSearchUiState.Error(clean, res.error.userMessage)
                }
            }
        }
    }

    fun clearWebSearch() {
        _webSearchState.value = WebSearchUiState.Idle
    }

    fun setImageStudioMode(mode: String) {
        _imageStudioState.value = _imageStudioState.value.copy(
            mode = if (mode == "EDIT") "EDIT" else "CREATE",
            errorMessage = null
        )
    }

    fun updateImageStudioPrompt(prompt: String) {
        _imageStudioState.value = _imageStudioState.value.copy(prompt = prompt)
    }

    fun setImageStudioSourceBitmap(bitmap: Bitmap?) {
        _imageStudioState.value = _imageStudioState.value.copy(
            sourceBitmap = bitmap,
            mode = if (bitmap != null) "EDIT" else _imageStudioState.value.mode,
            errorMessage = null
        )
    }

    fun useGeneratedImageAsEditSource() {
        val current = _imageStudioState.value
        val generated = current.generatedBitmap ?: return
        _imageStudioState.value = current.copy(
            mode = "EDIT",
            sourceBitmap = generated,
            errorMessage = null,
            statusMessage = "Loaded generated image for editing."
        )
    }

    fun runImageStudioAction() {
        val state = _imageStudioState.value
        if (state.isGenerating) return
        val cleanPrompt = state.prompt.trim()
        if (cleanPrompt.isBlank()) {
            _imageStudioState.value = state.copy(errorMessage = "Enter a prompt describing the image or edit.")
            return
        }
        if (state.mode == "EDIT" && state.sourceBitmap == null) {
            _imageStudioState.value = state.copy(errorMessage = "Pick a photo from your device first to edit it.")
            return
        }
        if (!preferences.value.aiConsentGranted) {
            _imageStudioState.value = state.copy(errorMessage = MaxErrors.aiConsentRequired().userMessage)
            return
        }
        if (!capabilities.isOnline()) {
            _imageStudioState.value = state.copy(errorMessage = "You are offline. Connect to the internet to create or edit images.")
            return
        }

        viewModelScope.launch {
            _imageStudioState.value = _imageStudioState.value.copy(
                isGenerating = true,
                errorMessage = null,
                statusMessage = if (state.mode == "EDIT") "Editing image with Gemini..." else "Creating image with Gemini..."
            )
            val res = if (state.mode == "EDIT") {
                searchAndImageService.editImage(state.sourceBitmap!!, cleanPrompt)
            } else {
                val learned = repository.getMemoriesSnapshot()
                searchAndImageService.generateImage(cleanPrompt, learned)
            }
            when (res) {
                is MaxResult.Success -> {
                    _imageStudioState.value = _imageStudioState.value.copy(
                        generatedBitmap = res.data,
                        isGenerating = false,
                        statusMessage = if (state.mode == "EDIT") "Image edited successfully." else "Image created successfully.",
                        errorMessage = null
                    )
                }
                is MaxResult.Failure -> {
                    _imageStudioState.value = _imageStudioState.value.copy(
                        isGenerating = false,
                        statusMessage = null,
                        errorMessage = res.error.userMessage
                    )
                }
            }
        }
    }
    // endregion

    // region Export & Wipe
    fun exportJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val json = repository.exportAllDataAsJson()
            onReady(json)
        }
    }

    fun wipeAllLocalData() {
        viewModelScope.launch {
            repository.wipeAllLocalData()
            intentHistoryManager.clearAllLocalScopes()
            contextHint = null
            _commandStage.value = CommandStage.Idle
            _webSearchState.value = WebSearchUiState.Idle
            _imageStudioState.value = ImageStudioUiState()
            _learningState.value = LearningUiState()
            _bannerEvents.tryEmit(UiBannerEvent("All local MAX records wiped."))
        }
    }
    // endregion

    // region App-Wide Real-Time Activity Monitor & Auto-Completion
    fun toggleActivityMonitoring(enabled: Boolean) {
        _activityMonitorState.value = _activityMonitorState.value.copy(
            isEnabled = enabled,
            latestAnnouncement = if (enabled) {
                "Activity Monitor active — watching all tasks, reminders, timers, and shopping."
            } else {
                "Activity Monitor paused."
            }
        )
    }

    fun dismissCompletedNotice(id: String) {
        _activityMonitorState.value = _activityMonitorState.value.copy(
            recentlyCompleted = _activityMonitorState.value.recentlyCompleted.filterNot { it.id == id }
        )
    }

    fun finishMonitoredActivityNow(item: MonitoredActivityItem) {
        when (item.kind) {
            MonitoredActivityKind.TASK -> toggleTaskDone(item.id)
            MonitoredActivityKind.REMINDER -> markReminderDone(item.id)
            MonitoredActivityKind.FOCUS -> {
                completeFocusEarly()
            }
            MonitoredActivityKind.SHOPPING -> {
                viewModelScope.launch {
                    val unbought = shoppingItems.value.filter { !it.bought }
                    unbought.forEach { repository.toggleShoppingBought(it.id) }
                    if (unbought.isNotEmpty()) {
                        recordCompletedActivity(
                            id = "shopping_done_${System.currentTimeMillis()}",
                            kind = MonitoredActivityKind.SHOPPING,
                            title = "Shopping List (${unbought.size} items)",
                            message = "Finished! All ${unbought.size} shopping items checked off and flagged COMPLETED.",
                            undoOperationId = null,
                            speak = true,
                            notify = false
                        )
                    }
                }
            }
        }
    }

    private fun startActivityMonitorLoop() {
        activityMonitorJob?.cancel()
        activityMonitorJob = viewModelScope.launch {
            while (true) {
                evaluateMonitoredActivities()
                delay(1_000L)
            }
        }
    }

    private suspend fun evaluateMonitoredActivities() {
        val now = System.currentTimeMillis()
        val monitorEnabled = _activityMonitorState.value.isEnabled
        val monitored = mutableListOf<MonitoredActivityItem>()

        // 1. Focus Timer activity
        val focus = _focusState.value
        if (focus.isRunning && focus.remainingSeconds > 0) {
            val mm = focus.remainingSeconds / 60
            val ss = focus.remainingSeconds % 60
            val label = String.format(java.util.Locale.US, "%02d:%02d left", mm, ss)
            val isUrgent = focus.remainingSeconds <= 60
            monitored += MonitoredActivityItem(
                id = "focus_active",
                kind = MonitoredActivityKind.FOCUS,
                title = focus.label,
                subtitle = "Focus Session • ${focus.plannedMinutes}m",
                targetAtUtc = now + focus.remainingSeconds * 1000L,
                countdownLabel = label,
                isUrgent = isUrgent
            )
            if (monitorEnabled && focus.remainingSeconds == 60) {
                val warnKey = "focus_1m_${focus.startedAtUtc}"
                if (remindedActivityKeys.add(warnKey)) {
                    announceTimelyReminder(
                        notifId = warnKey.hashCode(),
                        title = "Focus almost finished",
                        message = "1 minute left in \"${focus.label}\".",
                        urgent = true
                    )
                }
            }
        }

        // 2. Open Tasks (including timed tasks that auto-complete when over)
        val openTasks = tasks.value.filter { it.status != "DONE" && it.status != "ARCHIVED" }
        val stepsByTask = taskSteps.value.groupBy { it.taskId }
        for (task in openTasks) {
            val due = task.dueAtUtc
            if (due != null) {
                val remainingMs = due - now
                if (monitorEnabled && remainingMs <= 0L) {
                    val doneKey = "task_auto_done_${task.id}_$due"
                    if (autoCompletedActivityKeys.add(doneKey)) {
                        val receipt = repository.toggleTaskDone(task.id)
                        recordCompletedActivity(
                            id = task.id,
                            kind = MonitoredActivityKind.TASK,
                            title = task.title,
                            message = "Finished! Task \"${task.title}\" is over — removed from active tasks and flagged COMPLETED.",
                            undoOperationId = receipt?.operationId,
                            speak = true,
                            notify = true
                        )
                    }
                    continue
                }
                if (monitorEnabled && remainingMs in 60_001L..600_000L) {
                    val key10m = "task_10m_${task.id}_$due"
                    if (remindedActivityKeys.add(key10m)) {
                        val mins = ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
                        announceTimelyReminder(
                            notifId = key10m.hashCode(),
                            title = "Task due soon",
                            message = "Upcoming task in $mins min: \"${task.title}\".",
                            urgent = false
                        )
                    }
                } else if (monitorEnabled && remainingMs in 1_000L..60_000L) {
                    val key1m = "task_1m_${task.id}_$due"
                    if (remindedActivityKeys.add(key1m)) {
                        announceTimelyReminder(
                            notifId = key1m.hashCode(),
                            title = "Task due in 1 minute",
                            message = "1 minute left for task \"${task.title}\".",
                            urgent = true
                        )
                    }
                }
                monitored += MonitoredActivityItem(
                    id = task.id,
                    kind = MonitoredActivityKind.TASK,
                    title = task.title,
                    subtitle = "${task.category} • ${task.priority}",
                    targetAtUtc = due,
                    countdownLabel = formatCountdown(remainingMs),
                    isUrgent = remainingMs <= 120_000L || task.priority == "URGENT"
                )
            } else {
                val steps = stepsByTask[task.id].orEmpty()
                val stepProgress = if (steps.isNotEmpty()) {
                    "${steps.count { it.done }}/${steps.size} steps"
                } else {
                    "Active task"
                }
                monitored += MonitoredActivityItem(
                    id = task.id,
                    kind = MonitoredActivityKind.TASK,
                    title = task.title,
                    subtitle = "${task.category} • ${task.priority}",
                    targetAtUtc = null,
                    countdownLabel = stepProgress,
                    isUrgent = task.priority == "URGENT" || task.topThree
                )
            }
        }

        // 3. Active Reminders (timely alert + auto-finish when elapsed)
        val activeReminders = reminders.value.filter {
            it.state == "SCHEDULED" || it.state == "SNOOZED" || it.state == "MISSED"
        }
        for (rem in activeReminders) {
            val remainingMs = rem.triggerAtUtc - now
            val autoFinishDelayMs = if (rem.recurrenceFreq == "NONE") 45_000L else 30_000L
            if (monitorEnabled && remainingMs <= -autoFinishDelayMs) {
                val doneKey = "rem_auto_done_${rem.id}_${rem.triggerAtUtc}"
                if (autoCompletedActivityKeys.add(doneKey)) {
                    val receipt = repository.markReminderDone(rem.id)
                    recordCompletedActivity(
                        id = rem.id,
                        kind = MonitoredActivityKind.REMINDER,
                        title = rem.title,
                        message = "Finished! Reminder \"${rem.title}\" is over — removed from active list and flagged COMPLETED.",
                        undoOperationId = receipt?.operationId,
                        speak = true,
                        notify = true
                    )
                }
                continue
            }
            if (monitorEnabled && remainingMs in 60_001L..300_000L) {
                val key5m = "rem_5m_${rem.id}_${rem.triggerAtUtc}"
                if (remindedActivityKeys.add(key5m)) {
                    val mins = ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
                    announceTimelyReminder(
                        notifId = key5m.hashCode(),
                        title = "Upcoming reminder",
                        message = "Reminder in $mins min: \"${rem.title}\".",
                        urgent = false
                    )
                }
            } else if (monitorEnabled && remainingMs <= 0L) {
                val keyNow = "rem_now_${rem.id}_${rem.triggerAtUtc}"
                if (remindedActivityKeys.add(keyNow)) {
                    announceTimelyReminder(
                        notifId = keyNow.hashCode(),
                        title = "Reminder due now",
                        message = "Time now: \"${rem.title}\".",
                        urgent = true
                    )
                }
            }
            monitored += MonitoredActivityItem(
                id = rem.id,
                kind = MonitoredActivityKind.REMINDER,
                title = rem.title,
                subtitle = if (rem.recurrenceFreq != "NONE") "Reminder • ${rem.recurrenceFreq}" else "Reminder",
                targetAtUtc = rem.triggerAtUtc,
                countdownLabel = if (remainingMs <= 0L) "Due now" else formatCountdown(remainingMs),
                isUrgent = remainingMs <= 120_000L
            )
        }

        // 4. Pending Shopping list
        val unboughtShopping = shoppingItems.value.filter { !it.bought }
        if (unboughtShopping.isNotEmpty()) {
            monitored += MonitoredActivityItem(
                id = "shopping_active",
                kind = MonitoredActivityKind.SHOPPING,
                title = "Shopping List",
                subtitle = unboughtShopping.take(3).joinToString(", ") { it.name },
                targetAtUtc = null,
                countdownLabel = "${unboughtShopping.size} item${if (unboughtShopping.size == 1) "" else "s"} left",
                isUrgent = false
            )
        }

        val sorted = monitored.sortedWith(
            compareBy<MonitoredActivityItem>(
                { it.targetAtUtc == null },
                { it.targetAtUtc ?: Long.MAX_VALUE },
                { !it.isUrgent }
            )
        )

        _activityMonitorState.value = _activityMonitorState.value.copy(
            activeItems = sorted,
            lastTickUtc = now
        )
    }

    private fun announceTimelyReminder(
        notifId: Int,
        title: String,
        message: String,
        urgent: Boolean
    ) {
        _activityMonitorState.value = _activityMonitorState.value.copy(latestAnnouncement = message)
        _bannerEvents.tryEmit(UiBannerEvent(message))
        liveController.announceSystemEvent(message)
        ReminderScheduler.showActivityMonitorNotification(
            context = getApplication(),
            notificationId = notifId,
            title = title,
            body = message,
            urgent = urgent
        )
        speakIfAllowed(message)
    }

    private fun recordCompletedActivity(
        id: String,
        kind: MonitoredActivityKind,
        title: String,
        message: String,
        undoOperationId: String?,
        speak: Boolean,
        notify: Boolean
    ) {
        val notice = CompletedActivityNotice(
            id = "${id}_${System.currentTimeMillis()}",
            kind = kind,
            title = title,
            message = message,
            completedAtUtc = System.currentTimeMillis(),
            undoOperationId = undoOperationId
        )
        val current = _activityMonitorState.value
        _activityMonitorState.value = current.copy(
            recentlyCompleted = (listOf(notice) + current.recentlyCompleted).take(8),
            latestAnnouncement = message
        )
        _bannerEvents.tryEmit(UiBannerEvent(message, undoOperationId))
        liveController.announceSystemEvent(message, undoOperationId)
        if (notify) {
            ReminderScheduler.showActivityMonitorNotification(
                context = getApplication(),
                notificationId = notice.id.hashCode(),
                title = "Completed: $title",
                body = message,
                urgent = false
            )
        }
        if (speak) {
            speakIfAllowed(message)
        }
    }

    private fun formatCountdown(remainingMs: Long): String {
        val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
        return when {
            totalSec <= 0L -> "Finishing..."
            totalSec < 60L -> "${totalSec}s left"
            totalSec < 3600L -> {
                val mins = totalSec / 60L
                val secs = totalSec % 60L
                if (mins < 5L) "${mins}m ${secs}s left" else "${mins}m left"
            }
            totalSec < 86_400L -> {
                val hrs = totalSec / 3600L
                val mins = (totalSec % 3600L) / 60L
                if (mins > 0L) "${hrs}h ${mins}m left" else "${hrs}h left"
            }
            else -> {
                val days = totalSec / 86_400L
                "${days}d left"
            }
        }
    }
    // endregion

    override fun onCleared() {
        super.onCleared()
        focusTickerJob?.cancel()
        activityMonitorJob?.cancel()
        liveController.stopLiveSession()
        speechController.release()
    }
}
