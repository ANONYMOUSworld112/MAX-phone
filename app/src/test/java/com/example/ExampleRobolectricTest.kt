package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.content.ContextCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.ExecutionGovernor
import com.example.core.MaxResult
import com.example.core.PlatformCapabilityRegistry
import com.example.core.ProposedAction
import com.example.core.ToolRegistry
import com.example.data.history.IntentHistoryManager
import com.example.data.history.IntentSummary
import com.example.data.local.DefaultTaskCategories
import com.example.data.local.ExpenseEntity
import com.example.data.local.MaxDatabase
import com.example.data.local.TaskEntity
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.GeminiLiveConnectionState
import com.example.data.remote.GeminiLiveUiState
import com.example.data.remote.VoiceInteractionPhase
import com.example.data.repository.MAX_ACTIVE_REMINDERS
import com.example.data.repository.MAX_ACTIVE_TASKS
import com.example.data.repository.MaxRepository
import com.example.platform.SpeechState
import com.example.ui.ActivityMonitorState
import com.example.ui.AuthUiState
import com.example.ui.BreakdownDialogState
import com.example.ui.CommandStage
import com.example.ui.FocusTimerState
import com.example.ui.ImageStudioUiState
import com.example.ui.InteractionMode
import com.example.ui.MonitoredActivityItem
import com.example.ui.MonitoredActivityKind
import com.example.ui.PomodoroPhase
import com.example.ui.WebSearchUiState
import com.example.ui.screens.CommandHomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsPrivacyScreen
import com.example.ui.screens.TasksRemindersActions
import com.example.ui.screens.TasksRemindersScreen
import com.example.ui.screens.TasksRemindersUiState
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.MaxTheme
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h1200dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: MaxDatabase
    private lateinit var repository: MaxRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MaxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val governor = ExecutionGovernor(db.governanceDao())
        val cloudSync = FirestoreSyncRepository(context)
        val capabilities = PlatformCapabilityRegistry(context)
        repository = MaxRepository(
            context = context,
            db = db,
            governor = governor,
            cloudSync = cloudSync,
            capabilities = capabilities
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun appContextAndBrandResources_resolveProperly() {
        val appName = context.getString(R.string.app_name)
        assertEquals("MAX", appName)
        assertEquals("com.aistudio.maxcommand.kxrqvn", context.packageName)

        // Custom SVG brand logo and launcher drawables must exist and load cleanly
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_brand_logo))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_logo))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_background))
    }

    @Test
    fun maxRepository_taskCategoriesTagsCompletionAndReversibleUndoLifecycle() = runBlocking {
        // 1. Initialize default categories
        repository.ensureDefaultCategories()
        val categories = repository.taskCategoriesFlow.first()
        assertTrue(categories.size >= DefaultTaskCategories.presets.size)

        // 2. Create custom category with luxury champagne gold default
        val customCat = repository.createTaskCategory("Client Ops")
        assertEquals("Client Ops", customCat.name)
        assertEquals(0xFFD4AF37, customCat.colorHex)

        // 3. Create task with category and tags
        val (task, createReceipt) = repository.createTask(
            title = "Review architecture blueprint",
            description = "Validate Room v3 and Firestore sync",
            priority = "URGENT",
            category = "Client Ops",
            topThree = true,
            tags = listOf("#architecture", "release", "Architecture")
        )
        assertEquals("Client Ops", task.category)
        assertEquals("architecture, release", task.tagsCsv)

        val storedTags = repository.taskTagsFlow.first()
        assertEquals(2, storedTags.size)

        // 4. Update task category & tags and verify undo restores previous tags and category
        val updateMetaReceipt = repository.updateTaskCategoryAndTags(
            taskId = task.id,
            category = "Work",
            tags = listOf("urgent-fix")
        )
        assertNotNull(updateMetaReceipt)
        val afterMetaUpdate = db.taskDao().getById(task.id)!!
        assertEquals("Work", afterMetaUpdate.category)
        assertEquals("urgent-fix", afterMetaUpdate.tagsCsv)

        val undoMetaRes = repository.undoOperation(updateMetaReceipt!!.operationId)
        assertTrue(undoMetaRes is MaxResult.Success)
        val afterMetaUndo = db.taskDao().getById(task.id)!!
        assertEquals("Client Ops", afterMetaUndo.category)
        assertEquals("architecture, release", afterMetaUndo.tagsCsv)

        // 5. Complete task -> sets status=DONE and completedAtUtc, then undo reopens it
        val doneReceipt = repository.toggleTaskDone(task.id)
        assertNotNull(doneReceipt)
        val completedTask = db.taskDao().getById(task.id)!!
        assertEquals("DONE", completedTask.status)
        assertNotNull(completedTask.completedAtUtc)

        val undoDoneRes = repository.undoOperation(doneReceipt!!.operationId)
        assertTrue(undoDoneRes is MaxResult.Success)
        val reopenedTask = db.taskDao().getById(task.id)!!
        assertEquals("OPEN", reopenedTask.status)
        assertNull(reopenedTask.completedAtUtc)

        // 6. Save subtasks and toggle subtask completion
        repository.saveTaskSteps(task.id, listOf("Step 1: Schema", "Step 2: UI"))
        val steps = repository.allTaskStepsFlow.first().filter { it.taskId == task.id }
        assertEquals(2, steps.size)
        repository.toggleTaskStep(steps[0].id, true)
        val updatedSteps = repository.allTaskStepsFlow.first().filter { it.taskId == task.id }
        assertTrue(updatedSteps.first { it.id == steps[0].id }.done)

        // 7. Undo task creation marks task deleted and clears tag cross-refs
        val undoCreateRes = repository.undoOperation(createReceipt.operationId)
        assertTrue(undoCreateRes is MaxResult.Success)
        assertTrue(db.taskDao().getById(task.id)!!.deleted)
        assertTrue(db.taskTagDao().observeAllCrossRefs().first().none { it.taskId == task.id })
    }

    @Test
    fun maxRepository_remindersNotesIdeasShoppingExpensesFocusMemoriesAndExport() = runBlocking {
        val futureTime = System.currentTimeMillis() + 3_600_000L

        // 1. Reminder creation, update, snooze, done, and undo
        val (reminder, remReceipt) = repository.createReminder(
            title = "Submit tax documents",
            triggerAtUtc = futureTime,
            priority = "URGENT"
        )
        assertEquals("SCHEDULED", reminder.state)

        val snoozeReceipt = repository.snoozeReminder(reminder.id, minutes = 15)
        assertNotNull(snoozeReceipt)
        assertEquals("SNOOZED", db.reminderDao().getById(reminder.id)!!.state)

        val markDoneReceipt = repository.markReminderDone(reminder.id)
        assertNotNull(markDoneReceipt)
        assertEquals("DONE", db.reminderDao().getById(reminder.id)!!.state)

        repository.undoOperation(markDoneReceipt!!.operationId)
        assertEquals("SNOOZED", db.reminderDao().getById(reminder.id)!!.state)
        repository.undoOperation(remReceipt.operationId)
        assertTrue(db.reminderDao().getById(reminder.id)!!.deleted)

        // 2. Notes & near-duplicate Idea detection
        val (note, _) = repository.createNote("Server Credentials Guide", "Use BuildConfig secrets", "security,ops")
        assertEquals("Server Credentials Guide", note.title)

        val (idea1, _) = repository.createIdea(
            title = "Offline voice command cache",
            description = "Queue voice intents while offline"
        )
        val duplicateMatch = repository.findPotentialDuplicateIdea("Offline voice command caching")
        assertNotNull(duplicateMatch)
        assertEquals(idea1.id, duplicateMatch?.id)

        // 3. Shopping & INR Expenses (stored in exact integer paise)
        val (shopItem, _) = repository.addShoppingItem("Almond Milk", "2L", "Groceries")
        repository.toggleShoppingBought(shopItem.id)
        assertTrue(db.shoppingDao().getById(shopItem.id)!!.bought)

        val (expense, _) = repository.addExpense(249.50, "Food", "Blue Tokai", "Morning coffee")
        assertEquals(24_950L, expense.amountMinorUnits)
        val updatedExpPair = repository.updateExpense(expense.id, 300.0, "Food", "Blue Tokai", "Coffee + Croissant")
        assertEquals(30_000L, updatedExpPair?.first?.amountMinorUnits)

        // 4. Focus Session & Self-Improving User Memory reinforcement
        val startedAt = System.currentTimeMillis() - 25 * 60_000L
        repository.recordFocusSession("Deep Focus", 25, 25, "COMPLETED", startedAt)
        assertEquals(1, repository.focusSessionsFlow.first().size)

        val mem1 = repository.upsertOrReinforceMemory(
            category = "PREFERENCE",
            fact = "User prefers concise morning briefings at 8 AM",
            evidenceSummary = "Mentioned in Live chat",
            confidence = 0.85
        )
        assertEquals(1, mem1.reinforcementCount)

        // Reinforcing similar fact increments reinforcementCount instead of duplicating
        val mem2 = repository.upsertOrReinforceMemory(
            category = "PREFERENCE",
            fact = "User prefers concise morning briefings at 8 AM",
            evidenceSummary = "Confirmed again",
            confidence = 0.95
        )
        assertEquals(mem1.id, mem2.id)
        assertEquals(2, mem2.reinforcementCount)
        assertEquals(0.95, mem2.confidence, 0.001)

        // 5. Governed batch execution
        val batchRes = repository.executeProposedBatch(
            batchId = "batch-test-1",
            proposals = listOf(
                ProposedAction(
                    toolName = ToolRegistry.CAPTURE_TASK,
                    title = "Prepare sprint demo",
                    category = "Work",
                    priority = "HIGH"
                ),
                ProposedAction(
                    toolName = ToolRegistry.RECORD_EXPENSE,
                    title = "Cloud hosting",
                    amountInr = 1200.0,
                    category = "Tech"
                )
            )
        )
        assertTrue(batchRes is MaxResult.Success)
        assertTrue((batchRes as MaxResult.Success).data.allSucceeded)

        // 6. Complete JSON Export includes tasks, taskCategories, focusSessions, memories, expenses
        val exportedJson = JSONObject(repository.exportAllDataAsJson())
        assertEquals("MAX Personal AI Command Center", exportedJson.getString("app"))
        assertTrue(exportedJson.getJSONArray("tasks").length() >= 1)
        assertTrue(exportedJson.getJSONArray("taskCategories").length() >= DefaultTaskCategories.presets.size)
        assertEquals(1, exportedJson.getJSONArray("focusSessions").length())
        assertEquals(1, exportedJson.getJSONArray("memories").length())
        assertTrue(exportedJson.getJSONArray("expenses").length() >= 2)

        // 7. Full local wipe resets user records and re-seeds default categories
        repository.wipeAllLocalData()
        assertTrue(repository.tasksFlow.first().isEmpty())
        assertTrue(repository.expensesFlow.first().isEmpty())
        assertTrue(repository.memoriesFlow.first().isEmpty())
        assertTrue(repository.taskCategoriesFlow.first().isNotEmpty())
    }

    @Test
    fun intentHistoryManager_persistsAndScopesSummariesInDataStore() = runBlocking {
        val manager = IntentHistoryManager(context = context)
        manager.clearAllLocalScopes()

        val recorded = manager.recordIntentSummary(
            toolName = ToolRegistry.CAPTURE_TASK,
            userUtterance = "Add a task to finish the quarterly report",
            summary = "Task added: Finish the quarterly report",
            targetEntityId = "task-77",
            status = IntentSummary.STATUS_EXECUTED,
            source = IntentSummary.SOURCE_VOICE,
            keyEntities = mapOf("title" to "Finish the quarterly report", "category" to "Work")
        )

        val snapshot = manager.getRecentSummariesSnapshot(uid = null, limit = 10)
        assertEquals(1, snapshot.size)
        assertEquals(recorded.id, snapshot.first().id)
        assertEquals("task-77", snapshot.first().targetEntityId)

        // Mark intent undone updates status to UNDONE
        manager.markIntentUndone(targetEntityId = "task-77", fallbackSummary = "Undone task")
        val afterUndo = manager.getRecentSummariesSnapshot(uid = null, limit = 10)
        assertEquals(IntentSummary.STATUS_UNDONE, afterUndo.first().status)

        // Clear history empties the scope
        manager.clearHistory(uid = null, clearCloud = false)
        assertTrue(manager.getRecentSummariesSnapshot(uid = null, limit = 10).isEmpty())
    }

    @Test
    fun onboardingScreen_rendersLogoConsentAndEnablesGoogleAndGuestSignIn() {
        var googleClicked = false
        var guestClicked = false

        composeTestRule.setContent {
            MaxTheme(preference = ThemePreference.DARK) {
                OnboardingScreen(
                    isSigningIn = false,
                    authErrorMessage = null,
                    onContinueGoogle = { googleClicked = true },
                    onStartGuest = { guestClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("MAX").assertIsDisplayed()
        composeTestRule.onNodeWithText("Your personal AI voice assistant.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_google_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(googleClicked)

        composeTestRule.onNodeWithTag("onboarding_guest_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(guestClicked)
    }

    @Test
    fun commandHomeScreen_rendersInteractiveTalkOrbModeSwitcherAndActivityMonitor() {
        val previewStage = CommandStage.Preview(
            batchId = "batch-1",
            utterance = "Schedule evening workout",
            assistantReply = "Ready to schedule your reminder.",
            proposals = listOf(
                ProposedAction(
                    proposalId = "prop-1",
                    toolName = ToolRegistry.CAPTURE_REMINDER,
                    title = "Evening workout",
                    triggerAtUtc = System.currentTimeMillis() + 3_600_000L
                )
            ),
            rejectedToolNames = emptyList()
        )
        val monitorState = ActivityMonitorState(
            isEnabled = true,
            activeItems = listOf(
                MonitoredActivityItem(
                    id = "focus_active",
                    kind = MonitoredActivityKind.FOCUS,
                    title = "Deep Focus",
                    subtitle = "Focus Session • 25m",
                    targetAtUtc = System.currentTimeMillis() + 1500_000L,
                    countdownLabel = "25:00 left",
                    isUrgent = false
                )
            ),
            latestAnnouncement = "Activity Monitor active"
        )

        composeTestRule.setContent {
            MaxTheme(preference = ThemePreference.DARK) {
                CommandHomeScreen(
                    liveState = GeminiLiveUiState(
                        connectionState = GeminiLiveConnectionState.LIVE,
                        voicePhase = VoiceInteractionPhase.LISTENING
                    ),
                    authState = AuthUiState(isSignedIn = true, displayName = "Aarav"),
                    isSigningIn = false,
                    stage = previewStage,
                    inputText = "",
                    speechState = SpeechState(),
                    activityMonitor = monitorState,
                    recentReceipts = emptyList(),
                    learnedMemoryCount = 3,
                    isLearningNow = false,
                    privateMode = false,
                    isOnline = true,
                    onStartGeminiLive = {},
                    onTogglePauseLive = {},
                    onStopGeminiLive = {},
                    onSwitchToListening = {},
                    onSpeakBriefing = {},
                    onSelectLiveVoice = {},
                    onToggleMonitoring = {},
                    onFinishActivityNow = {},
                    onDismissCompletedNotice = {},
                    onSignInGoogle = {},
                    onOpenAiMemory = {},
                    onOpenWebSearch = {},
                    onOpenImageStudio = {},
                    onInputChange = {},
                    onSubmitCommand = {},
                    onToggleProposal = {},
                    onEditProposalTitle = { _, _ -> },
                    onEditProposalAmount = { _, _ -> },
                    onShiftProposalReminderMinutes = { _, _ -> },
                    onConfirmBatch = {},
                    onResetStage = {},
                    onUndoOperation = {},
                    onOpenSettings = {},
                    onOpenManualTasks = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("voice_orb_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_pill_idle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_pill_listening").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_pill_processing").assertIsDisplayed()
        composeTestRule.onNodeWithTag("activity_monitor_card").assertIsDisplayed()
    }

    @Test
    fun tasksRemindersScreen_rendersCategoriesTagsAndFilters() {
        var selectedCat: String? = null

        composeTestRule.setContent {
            MaxTheme(preference = ThemePreference.DARK) {
                TasksRemindersScreen(
                    state = TasksRemindersUiState(
                        tasks = emptyList(),
                        taskSteps = emptyList(),
                        categories = DefaultTaskCategories.presets,
                        tags = emptyList(),
                        selectedCategory = selectedCat,
                        selectedTag = null,
                        taskFilter = "OPEN",
                        reminders = emptyList(),
                        breakdownDialog = BreakdownDialogState.Hidden,
                        notificationsEnabled = true,
                        exactAlarmsEnabled = true
                    ),
                    actions = TasksRemindersActions(
                        onSelectCategory = { selectedCat = it }
                    )
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tab_tasks").assertIsDisplayed()
        composeTestRule.onNodeWithTag("task_filter_open").assertIsDisplayed()
        composeTestRule.onNodeWithTag("task_filter_done").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tasks_cat_work").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Work", selectedCat)
    }

    @Test
    fun toolsScreen_rendersPomodoroFocusTimerAndStartsSession() {
        var focusStarted = false

        composeTestRule.setContent {
            MaxTheme(preference = ThemePreference.DARK) {
                ToolsScreen(
                    selectedTab = 4,
                    onSelectTab = {},
                    webSearchState = WebSearchUiState.Idle,
                    imageStudioState = ImageStudioUiState(),
                    shoppingItems = emptyList(),
                    expenses = emptyList(),
                    focusState = FocusTimerState(
                        phase = PomodoroPhase.FOCUS,
                        label = "Deep Focus",
                        plannedMinutes = 25,
                        remainingSeconds = 25 * 60,
                        isRunning = false
                    ),
                    focusSessions = emptyList(),
                    hasContactsPermission = false,
                    onAskGoogleSearch = {},
                    onClearWebSearch = {},
                    onSetImageMode = {},
                    onUpdateImagePrompt = {},
                    onPickImageForEdit = {},
                    onClearSourceImage = {},
                    onUseGeneratedAsEditSource = {},
                    onRunImageStudio = {},
                    onAddShopping = { _, _, _ -> },
                    onToggleShoppingBought = {},
                    onDeleteShopping = {},
                    onAddExpense = { _, _, _, _ -> },
                    onDeleteExpense = {},
                    onSelectFocusDuration = { _, _ -> },
                    onStartFocus = { focusStarted = true },
                    onPauseFocus = {},
                    onResetFocus = {},
                    onRequestContactsPermission = {},
                    onSearchContacts = { emptyList() },
                    onDialCandidate = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("focus_timer_readout").assertIsDisplayed()
        composeTestRule.onNodeWithText("25:00").assertIsDisplayed()
        composeTestRule.onNodeWithTag("focus_start_pause_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(focusStarted)
    }

    @Test
    fun toolsScreen_rendersImageStudioWithEnabledGenerateButtonAndPresets() {
        var generateRunCount = 0
        var latestPrompt = ImageStudioUiState().prompt

        composeTestRule.setContent {
            MaxTheme(preference = ThemePreference.DARK) {
                ToolsScreen(
                    selectedTab = 1,
                    onSelectTab = {},
                    webSearchState = WebSearchUiState.Idle,
                    imageStudioState = ImageStudioUiState(prompt = latestPrompt),
                    shoppingItems = emptyList(),
                    expenses = emptyList(),
                    focusState = FocusTimerState(),
                    focusSessions = emptyList(),
                    hasContactsPermission = false,
                    onAskGoogleSearch = {},
                    onClearWebSearch = {},
                    onSetImageMode = {},
                    onUpdateImagePrompt = { latestPrompt = it },
                    onPickImageForEdit = {},
                    onClearSourceImage = {},
                    onUseGeneratedAsEditSource = {},
                    onRunImageStudio = { generateRunCount++ },
                    onAddShopping = { _, _, _ -> },
                    onToggleShoppingBought = {},
                    onDeleteShopping = {},
                    onAddExpense = { _, _, _, _ -> },
                    onDeleteExpense = {},
                    onSelectFocusDuration = { _, _ -> },
                    onStartFocus = {},
                    onPauseFocus = {},
                    onResetFocus = {},
                    onRequestContactsPermission = {},
                    onSearchContacts = { emptyList() },
                    onDialCandidate = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("MAX STUDIO").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_generate_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, generateRunCount)

        composeTestRule.onNodeWithTag("studio_preset_card_0")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(2, generateRunCount)
        assertTrue(latestPrompt.contains("chronograph watch", ignoreCase = true))
    }

    @Test
    fun todayScreenAndPreferences_renderDailyDigestSummaryAndPersistSchedule() = runBlocking {
        // 1. Verify UserPreferencesRepository persists daily digest enabled & preferred delivery time
        val prefsRepo = UserPreferencesRepository(context)
        prefsRepo.setDailyDigestEnabled(true)
        prefsRepo.setDailyDigestTime(21, 30)
        val savedPrefs = prefsRepo.preferencesFlow.first()
        assertTrue(savedPrefs.dailyDigestEnabled)
        assertEquals(21, savedPrefs.dailyDigestHour)
        assertEquals(30, savedPrefs.dailyDigestMinute)

        // 2. Render TodayScreen with completed tasks and logged expenses and trigger Send Digest Now
        val now = System.currentTimeMillis()
        var sendDigestClicked = false

        composeTestRule.setContent {
            MaxTheme(preference = ThemePreference.DARK) {
                TodayScreen(
                    tasks = listOf(
                        TaskEntity(
                            id = "t-done-1",
                            title = "Deploy production build",
                            category = "Work",
                            status = "DONE",
                            completedAtUtc = now,
                            updatedAtUtc = now
                        )
                    ),
                    categories = DefaultTaskCategories.presets,
                    selectedCategory = null,
                    reminders = emptyList(),
                    expenses = listOf(
                        ExpenseEntity(
                            id = "e-today-1",
                            amountMinorUnits = 35_000L,
                            category = "Food",
                            merchant = "Lunch Box",
                            occurredAtUtc = now
                        )
                    ),
                    preferences = savedPrefs,
                    onSelectCategory = {},
                    onToggleTaskDone = {},
                    onMarkReminderDone = {},
                    onSnoozeReminder = {},
                    onSkipReminder = {},
                    onSetDailyDigestEnabled = {},
                    onSetDailyDigestTime = { _, _ -> },
                    onSendDailyDigestNow = { sendDigestClicked = true },
                    onNavigateToCommand = {},
                    onNavigateToTasks = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("today_daily_digest_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_digest_time_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_send_digest_now_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(sendDigestClicked)
    }

    @Test
    fun repositoryAndPreferences_enforceTask20Reminder10LimitsAndPersistApiKeyAndProfile() = runBlocking {
        // 1. Verify active task cap (20) & reminder cap (10) in repository batch execution
        repeat(MAX_ACTIVE_TASKS) { i ->
            repository.createTask(title = "Task #$i", category = "Work")
        }
        assertEquals(MAX_ACTIVE_TASKS, repository.countOpenTasks())

        val overflowTaskBatch = repository.executeProposedBatch(
            batchId = "overflow-task",
            proposals = listOf(
                ProposedAction(toolName = ToolRegistry.CAPTURE_TASK, title = "Task #21")
            )
        )
        assertTrue(overflowTaskBatch is MaxResult.Success)
        assertEquals(
            com.example.core.ActionOutcomeStatus.FAILED,
            (overflowTaskBatch as MaxResult.Success).data.outcomes.first().status
        )

        val futureBase = System.currentTimeMillis() + 600_000L
        repeat(MAX_ACTIVE_REMINDERS) { i ->
            repository.createReminder(title = "Reminder #$i", triggerAtUtc = futureBase + i * 60_000L)
        }
        assertEquals(MAX_ACTIVE_REMINDERS, repository.countActiveReminders())

        val overflowRemBatch = repository.executeProposedBatch(
            batchId = "overflow-rem",
            proposals = listOf(
                ProposedAction(
                    toolName = ToolRegistry.CAPTURE_REMINDER,
                    title = "Reminder #11",
                    triggerAtUtc = futureBase + 900_000L
                )
            )
        )
        assertTrue(overflowRemBatch is MaxResult.Success)
        assertEquals(
            com.example.core.ActionOutcomeStatus.FAILED,
            (overflowRemBatch as MaxResult.Success).data.outcomes.first().status
        )

        // 2. Verify Personal API Key & User Profile persistence in DataStore
        val prefsRepo = UserPreferencesRepository(context)
        prefsRepo.saveCustomApiKey(apiKey = "AIzaTestCustomKey998877", modelName = "gemini-3.8-flash", enableCustomKey = true)
        prefsRepo.saveUserProfile(
            name = "Aarav",
            role = "Student",
            assistantStyle = "Friendly Coach",
            responseStyle = "Brief & Actionable",
            primaryGoal = "Finish semester exams"
        )
        val loaded = prefsRepo.preferencesFlow.first()
        assertTrue(loaded.useCustomApiKey)
        assertTrue(loaded.customApiKeyConfigured)
        assertEquals("Aarav", loaded.profileName)
        assertEquals("Student", loaded.profileRole)
        assertEquals("Friendly Coach", loaded.profileAssistantStyle)
        assertTrue(loaded.profileSetupCompleted)
        assertEquals("AIzaTestCustomKey998877", prefsRepo.getCustomApiKey())

        prefsRepo.clearCustomApiKey()
        assertEquals("", prefsRepo.getCustomApiKey())
    }

    @Test
    fun settingsPrivacyScreen_rendersApiKeyAndPersonalizationCards() {
        composeTestRule.setContent {
            MaxTheme(preference = ThemePreference.DARK) {
                SettingsPrivacyScreen(
                    preferences = UserPreferences(
                        useCustomApiKey = true,
                        customApiKeyConfigured = true,
                        customApiKeyMasked = "AIza••••9876",
                        profileName = "Aarav"
                    ),
                    authState = AuthUiState(isSignedIn = false),
                    pendingSyncCount = 0,
                    capabilities = emptyList(),
                    receipts = emptyList(),
                    onBack = {},
                    onSignInGoogle = {},
                    onSyncNow = {},
                    onSignOut = {},
                    onSetAiConsent = {},
                    onSetPrivateMode = {},
                    onSetTtsFeedback = {},
                    onSetQuietHours = {},
                    onSetTheme = {},
                    onOpenAppSettings = {},
                    onExportJson = {},
                    onWipeAllData = {},
                    onUndoOperation = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_api_key_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_api_key_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_save_api_key_button").assertIsDisplayed()
    }

    @Test
    fun twoModeUnifiedInteraction_switchesBetweenLiveAndChatSharingSameConversationHistory(): Unit = runBlocking {
        val sharedSessionId = "shared-session-1"
        repository.saveConversationTurn(sharedSessionId, "USER", "Remind me to study DBMS at 7 PM", "live")
        repository.saveConversationTurn(sharedSessionId, "SYSTEM", "Reminder set: Study DBMS (7:00 PM)", "live")
        repository.saveConversationTurn(sharedSessionId, "ASSISTANT", "I've scheduled your Study DBMS reminder for 7:00 PM.", "live")
        repository.saveConversationTurn(sharedSessionId, "USER", "Also add a task to revise SQL joins", "text")
        repository.saveConversationTurn(sharedSessionId, "ASSISTANT", "Added task: Revise SQL joins.", "text")

        val sharedTurns = repository.observeConversationTurnsWindowed(80).first()
        val totalCount = repository.conversationTurnCountFlow.first()
        assertEquals(5, totalCount)
        assertEquals(5, sharedTurns.size)

        val currentMode = androidx.compose.runtime.mutableStateOf(InteractionMode.LIVE)

        composeTestRule.setContent {
            MaxTheme(preference = ThemePreference.DARK) {
                CommandHomeScreen(
                    liveState = GeminiLiveUiState(
                        connectionState = GeminiLiveConnectionState.IDLE,
                        voicePhase = VoiceInteractionPhase.IDLE
                    ),
                    authState = AuthUiState(isSignedIn = true, displayName = "Aarav"),
                    isSigningIn = false,
                    stage = CommandStage.Idle,
                    inputText = "",
                    speechState = SpeechState(),
                    activityMonitor = ActivityMonitorState(),
                    recentReceipts = emptyList(),
                    learnedMemoryCount = 2,
                    isLearningNow = false,
                    privateMode = false,
                    isOnline = true,
                    onStartGeminiLive = {},
                    onTogglePauseLive = {},
                    onStopGeminiLive = {},
                    onSwitchToListening = {},
                    onSpeakBriefing = {},
                    onSelectLiveVoice = {},
                    onToggleMonitoring = {},
                    onFinishActivityNow = {},
                    onDismissCompletedNotice = {},
                    onSignInGoogle = {},
                    onOpenAiMemory = {},
                    onOpenWebSearch = {},
                    onOpenImageStudio = {},
                    onInputChange = {},
                    onSubmitCommand = {},
                    onToggleProposal = {},
                    onEditProposalTitle = { _, _ -> },
                    onEditProposalAmount = { _, _ -> },
                    onShiftProposalReminderMinutes = { _, _ -> },
                    onConfirmBatch = {},
                    onResetStage = {},
                    onUndoOperation = {},
                    onOpenSettings = {},
                    onOpenManualTasks = {},
                    interactionMode = currentMode.value,
                    onSelectInteractionMode = { currentMode.value = it },
                    sharedConversationTurns = sharedTurns,
                    totalConversationTurnCount = totalCount
                )
            }
        }
        composeTestRule.waitForIdle()

        // Both mode buttons are visible at the top of the screen
        composeTestRule.onNodeWithTag("interaction_mode_live").assertIsDisplayed()
        composeTestRule.onNodeWithTag("interaction_mode_chat").assertIsDisplayed()

        // Switch from LIVE to CHAT mode
        composeTestRule.onNodeWithTag("interaction_mode_chat").performClick()
        composeTestRule.waitForIdle()
        assertEquals(InteractionMode.CHAT, currentMode.value)

        // Verify unified chat list and shared voice + text turns are displayed in CHAT mode
        composeTestRule.onNodeWithTag("unified_chat_list").assertIsDisplayed()
        composeTestRule.onNodeWithText("Remind me to study DBMS at 7 PM").assertIsDisplayed()
        composeTestRule.onNodeWithText("Reminder set: Study DBMS (7:00 PM)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Also add a task to revise SQL joins").assertIsDisplayed()

        // Switch back to LIVE mode and verify the orb stage is restored
        composeTestRule.onNodeWithTag("interaction_mode_live").performClick()
        composeTestRule.waitForIdle()
        assertEquals(InteractionMode.LIVE, currentMode.value)
        composeTestRule.onNodeWithTag("voice_orb_button").assertIsDisplayed()
        Unit
    }

    @Test
    fun highVolumeDataset_500Tasks300Reminders1000ConversationTurns_indexedQueriesAndWindowing(): Unit = runBlocking {
        val baseUtc = System.currentTimeMillis()

        // Seed 500 tasks
        repeat(500) { i ->
            db.taskDao().upsert(
                TaskEntity(
                    id = "perf_task_$i",
                    title = "High volume task #$i",
                    category = if (i % 2 == 0) "Work" else "Study",
                    priority = if (i % 5 == 0) "URGENT" else "NORMAL",
                    status = if (i % 3 == 0) "DONE" else "OPEN",
                    createdAtUtc = baseUtc - i * 1_000L,
                    updatedAtUtc = baseUtc - i * 1_000L
                )
            )
        }

        // Seed 300 reminders
        repeat(300) { i ->
            db.reminderDao().upsert(
                com.example.data.local.ReminderEntity(
                    id = "perf_rem_$i",
                    title = "High volume reminder #$i",
                    triggerAtUtc = baseUtc + (i + 1) * 60_000L,
                    timezoneId = "UTC",
                    state = "SCHEDULED",
                    createdAtUtc = baseUtc - i * 1_000L,
                    updatedAtUtc = baseUtc - i * 1_000L
                )
            )
        }

        // Seed 1,000 conversation turns across LIVE and CHAT
        repeat(1_000) { i ->
            db.conversationDao().upsert(
                com.example.data.local.ConversationTurnEntity(
                    id = "perf_turn_$i",
                    sessionId = "shared_perf_session",
                    speaker = if (i % 2 == 0) "USER" else "ASSISTANT",
                    text = "Shared conversation turn #$i",
                    source = if (i % 4 < 2) "live" else "text",
                    createdAtUtc = baseUtc - (1_000 - i) * 1_000L,
                    updatedAtUtc = baseUtc - (1_000 - i) * 1_000L
                )
            )
        }

        val activeTasks = repository.tasksFlow.first()
        val activeReminders = repository.remindersFlow.first()
        val totalTurns = repository.conversationTurnCountFlow.first()
        val firstWindow = repository.observeConversationTurnsWindowed(80).first()
        val expandedWindow = repository.observeConversationTurnsWindowed(160).first()

        assertEquals(500, activeTasks.size)
        assertEquals(300, activeReminders.size)
        assertEquals(1_000, totalTurns)
        assertEquals(80, firstWindow.size)
        assertEquals(160, expandedWindow.size)
        // Newest turn is first in DESC window query
        assertEquals("Shared conversation turn #999", firstWindow.first().text)
    }

    @Test
    @Suppress("DEPRECATION")
    fun voiceNoteRecorderAndLoudSpeakerRoute_enforcesMicPermissionAndEnablesSpeakerphone() {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        audioManager.mode = android.media.AudioManager.MODE_IN_COMMUNICATION
        audioManager.isSpeakerphoneOn = false

        val speechController = com.example.platform.SpeechAndTtsController(context)
        speechController.ensureLoudSpeakerRoute()

        assertEquals(android.media.AudioManager.MODE_NORMAL, audioManager.mode)
        assertTrue(audioManager.isSpeakerphoneOn)
        speechController.release()

        val shadowApp = org.robolectric.Shadows.shadowOf(context as android.app.Application)
        shadowApp.denyPermissions(android.Manifest.permission.RECORD_AUDIO)

        // Starting recording without RECORD_AUDIO permission must fail gracefully
        val deniedStart = com.example.platform.VoiceNoteRecorderEngine.startRecording(context)
        assertTrue(deniedStart is MaxResult.Failure)
        assertTrue(!com.example.platform.VoiceNoteRecorderEngine.state.value.isRecording)

        // Grant RECORD_AUDIO permission and record a voice note for Firebase AI intent extraction
        shadowApp.grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        val grantedStart = com.example.platform.VoiceNoteRecorderEngine.startRecording(context, "Remind me to buy notebooks")
        assertTrue(grantedStart is MaxResult.Success)
        assertTrue(com.example.platform.VoiceNoteRecorderEngine.state.value.isRecording)

        com.example.platform.VoiceNoteRecorderEngine.updateLiveTranscriptHint("Remind me to buy notebooks and log 120 rupees stationery")
        val stopRes = com.example.platform.VoiceNoteRecorderEngine.stopRecording(context)
        assertTrue(stopRes is MaxResult.Success)
        val payload = (stopRes as MaxResult.Success).data
        assertTrue(payload.audioBytes.isNotEmpty())
        assertEquals("Remind me to buy notebooks and log 120 rupees stationery", payload.transcriptHint)

        com.example.platform.VoiceNoteRecorderEngine.markProcessingComplete("Extracted 2 intent(s)")
        assertEquals("Extracted 2 intent(s)", com.example.platform.VoiceNoteRecorderEngine.state.value.lastExtractedSummary)
    }
}


