package com.example

import com.example.core.ActionOutcomeItem
import com.example.core.ActionOutcomeStatus
import com.example.core.BatchExecutionResult
import com.example.core.InterruptReason
import com.example.core.InterruptSignal
import com.example.core.MaxResult
import com.example.core.ProposedAction
import com.example.core.RiskClass
import com.example.core.ToolRegistry
import com.example.core.UserSessionContext
import com.example.data.history.IntentHistoryManager
import com.example.data.history.IntentSummary
import com.example.data.local.ExpenseEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.TaskEntity
import com.example.data.local.UserPreferences
import com.example.data.local.formatDigestTimeLabel
import com.example.data.local.maskApiKey
import com.example.data.local.parsedTags
import com.example.data.remote.AiBackendConfig
import com.example.data.remote.GeminiDirectApiClient
import com.example.data.remote.GeminiLiveConnectionState
import com.example.data.remote.GeminiLiveController
import com.example.data.remote.GeminiLiveUiState
import com.example.data.remote.VoiceInteractionPhase
import com.example.data.repository.MAX_ACTIVE_REMINDERS
import com.example.data.repository.MAX_ACTIVE_TASKS
import com.example.data.repository.formatDateHeader
import com.example.data.repository.formatDateKey
import com.example.data.repository.formatInr
import com.example.data.repository.isSameLocalDay
import com.example.platform.ReminderScheduler
import com.example.platform.SpeechState
import com.example.ui.CommandStage
import com.example.ui.PomodoroPhase
import com.example.ui.components.TalkButtonState
import com.example.ui.components.groupTasksDateAndTimeWise
import com.example.ui.components.resolveTalkButtonState
import com.example.ui.components.timelineTimestampUtc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ExampleUnitTest {

    @Test
    fun toolRegistry_validatesAllRegisteredToolsAndRejectsUnregistered() {
        assertEquals(25, ToolRegistry.specs.size)

        // Unregistered tool must always fail
        val badTool = ProposedAction(toolName = "shell_exec", title = "rm -rf")
        val badRes = ToolRegistry.validate(badTool)
        assertTrue(badRes is MaxResult.Failure)

        // Empty title for capture tools must fail
        for (tool in listOf(
            ToolRegistry.CAPTURE_TASK,
            ToolRegistry.CAPTURE_NOTE,
            ToolRegistry.CAPTURE_IDEA,
            ToolRegistry.CAPTURE_SHOPPING_ITEM,
            ToolRegistry.CAPTURE_REMINDER
        )) {
            val emptyTitle = ProposedAction(toolName = tool, title = "   ")
            assertTrue("Expected failure for empty title on $tool", ToolRegistry.validate(emptyTitle) is MaxResult.Failure)
        }

        // Valid capture_task succeeds
        val validTask = ProposedAction(
            toolName = ToolRegistry.CAPTURE_TASK,
            title = "Prepare DBMS presentation",
            category = "Study",
            priority = "HIGH"
        )
        val validTaskRes = ToolRegistry.validate(validTask)
        assertTrue(validTaskRes is MaxResult.Success)
        assertEquals(RiskClass.REVERSIBLE_LOCAL_WRITE, (validTaskRes as MaxResult.Success).data.riskClass)

        // Reminder in the past (> 60s ago) must fail
        val pastReminder = ProposedAction(
            toolName = ToolRegistry.CAPTURE_REMINDER,
            title = "Call Mom",
            triggerAtUtc = System.currentTimeMillis() - 120_000L
        )
        assertTrue(ToolRegistry.validate(pastReminder) is MaxResult.Failure)

        // Future reminder succeeds
        val futureReminder = ProposedAction(
            toolName = ToolRegistry.CAPTURE_REMINDER,
            title = "Call Mom",
            triggerAtUtc = System.currentTimeMillis() + 3_600_000L
        )
        assertTrue(ToolRegistry.validate(futureReminder) is MaxResult.Success)

        // Expense validation: <= 0 or > 10,000,000 fails; valid positive INR succeeds
        assertTrue(
            ToolRegistry.validate(ProposedAction(toolName = ToolRegistry.RECORD_EXPENSE, amountInr = 0.0)) is MaxResult.Failure
        )
        assertTrue(
            ToolRegistry.validate(ProposedAction(toolName = ToolRegistry.RECORD_EXPENSE, amountInr = -50.0)) is MaxResult.Failure
        )
        assertTrue(
            ToolRegistry.validate(ProposedAction(toolName = ToolRegistry.RECORD_EXPENSE, amountInr = 250.75)) is MaxResult.Success
        )

        // Focus session duration validation (1..180 mins)
        assertTrue(
            ToolRegistry.validate(ProposedAction(toolName = ToolRegistry.START_FOCUS_SESSION, durationMinutes = 25)) is MaxResult.Success
        )
        assertTrue(
            ToolRegistry.validate(ProposedAction(toolName = ToolRegistry.START_FOCUS_SESSION, durationMinutes = 0)) is MaxResult.Failure
        )
        assertTrue(
            ToolRegistry.validate(ProposedAction(toolName = ToolRegistry.START_FOCUS_SESSION, durationMinutes = 240)) is MaxResult.Failure
        )

        // Contact dial validation
        assertTrue(
            ToolRegistry.validate(ProposedAction(toolName = ToolRegistry.SEARCH_CONTACT_DIAL, contactQuery = "")) is MaxResult.Failure
        )
        assertTrue(
            ToolRegistry.validate(ProposedAction(toolName = ToolRegistry.SEARCH_CONTACT_DIAL, contactQuery = "Amma")) is MaxResult.Success
        )
    }

    @Test
    fun talkButtonStateController_resolvesAllThreeStatesDeterministically() {
        // 1. Default Idle state
        assertEquals(
            TalkButtonState.IDLE,
            resolveTalkButtonState(
                liveState = GeminiLiveUiState(),
                speechState = SpeechState(),
                commandStage = CommandStage.Idle
            )
        )

        // 2. Listening states: Live LISTENING or SpeechRecognizer isListening
        assertEquals(
            TalkButtonState.LISTENING,
            resolveTalkButtonState(
                liveState = GeminiLiveUiState(
                    connectionState = GeminiLiveConnectionState.LIVE,
                    voicePhase = VoiceInteractionPhase.LISTENING
                ),
                speechState = SpeechState(),
                commandStage = CommandStage.Idle
            )
        )
        assertEquals(
            TalkButtonState.LISTENING,
            resolveTalkButtonState(
                liveState = GeminiLiveUiState(),
                speechState = SpeechState(isListening = true),
                commandStage = CommandStage.Idle
            )
        )

        // 3. Processing states: Connecting, Live SPEAKING, TTS isSpeaking, or CommandStage.Processing
        assertEquals(
            TalkButtonState.PROCESSING,
            resolveTalkButtonState(
                liveState = GeminiLiveUiState(
                    connectionState = GeminiLiveConnectionState.CONNECTING,
                    voicePhase = VoiceInteractionPhase.CONNECTING
                ),
                speechState = SpeechState(),
                commandStage = CommandStage.Idle
            )
        )
        assertEquals(
            TalkButtonState.PROCESSING,
            resolveTalkButtonState(
                liveState = GeminiLiveUiState(
                    connectionState = GeminiLiveConnectionState.LIVE,
                    voicePhase = VoiceInteractionPhase.SPEAKING
                ),
                speechState = SpeechState(),
                commandStage = CommandStage.Idle
            )
        )
        assertEquals(
            TalkButtonState.PROCESSING,
            resolveTalkButtonState(
                liveState = GeminiLiveUiState(),
                speechState = SpeechState(isSpeaking = true),
                commandStage = CommandStage.Idle
            )
        )
        assertEquals(
            TalkButtonState.PROCESSING,
            resolveTalkButtonState(
                liveState = GeminiLiveUiState(),
                speechState = SpeechState(),
                commandStage = CommandStage.Processing("Log 120 rupees for coffee")
            )
        )
    }

    @Test
    fun reminderScheduler_computesNextOccurrenceForRecurringReminders() {
        val now = System.currentTimeMillis()
        val tzId = TimeZone.getDefault().id

        // NONE returns null
        val oneShot = ReminderEntity(
            title = "One shot",
            triggerAtUtc = now - 60_000L,
            timezoneId = tzId,
            recurrenceFreq = "NONE"
        )
        assertNull(ReminderScheduler.computeNextOccurrenceUtc(oneShot))

        // DAILY advances into the future
        val daily = ReminderEntity(
            title = "Daily standup",
            triggerAtUtc = now - 3_600_000L,
            timezoneId = tzId,
            recurrenceFreq = "DAILY",
            recurrenceInterval = 1
        )
        val nextDaily = ReminderScheduler.computeNextOccurrenceUtc(daily)
        assertNotNull(nextDaily)
        assertTrue(nextDaily!! > now)

        // WEEKLY advances into the future
        val weekly = daily.copy(recurrenceFreq = "WEEKLY", recurrenceInterval = 1)
        val nextWeekly = ReminderScheduler.computeNextOccurrenceUtc(weekly)
        assertNotNull(nextWeekly)
        assertTrue(nextWeekly!! > nextDaily)

        // CUSTOM_MINUTES advances by custom interval
        val customMins = daily.copy(
            triggerAtUtc = now - 10 * 60_000L,
            recurrenceFreq = "CUSTOM_MINUTES",
            recurrenceInterval = 30
        )
        val nextCustom = ReminderScheduler.computeNextOccurrenceUtc(customMins)
        assertNotNull(nextCustom)
        assertTrue(nextCustom!! > now)
    }

    @Test
    fun taskTagsAndDateTimeGrouping_groupsChronologicallyByDateAndTime() {
        val now = System.currentTimeMillis()
        val yesterday = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis

        val taskTodayMorning = TaskEntity(
            id = "t1",
            title = "Morning workout",
            category = "Health",
            tagsCsv = "#fitness, cardio, #Fitness",
            status = "DONE",
            completedAtUtc = now - 7_200_000L,
            createdAtUtc = now - 10_000_000L,
            updatedAtUtc = now - 7_200_000L
        )
        val taskTodayRecent = TaskEntity(
            id = "t2",
            title = "Ship Android release",
            category = "Work",
            tagsCsv = "android, release",
            status = "DONE",
            completedAtUtc = now - 600_000L,
            createdAtUtc = now - 3_600_000L,
            updatedAtUtc = now - 600_000L
        )
        val taskYesterday = TaskEntity(
            id = "t3",
            title = "Pay electricity bill",
            category = "Finance",
            tagsCsv = "bills",
            status = "DONE",
            completedAtUtc = yesterday,
            createdAtUtc = yesterday - 3_600_000L,
            updatedAtUtc = yesterday
        )

        // Verify tag parsing deduplicates case-insensitively and strips '#'
        assertEquals(listOf("fitness", "cardio"), taskTodayMorning.parsedTags())

        // Verify date-wise and time-wise grouping
        val groups = groupTasksDateAndTimeWise(
            listOf(taskTodayMorning, taskYesterday, taskTodayRecent),
            nowMillis = now
        )
        assertEquals(2, groups.size)
        assertTrue(groups[0].dateHeader.startsWith("Today"))
        assertEquals(listOf("t2", "t1"), groups[0].items.map { it.id })
        assertTrue(groups[1].dateHeader.startsWith("Yesterday"))
        assertEquals(listOf("t3"), groups[1].items.map { it.id })
        assertEquals(taskTodayRecent.completedAtUtc, taskTodayRecent.timelineTimestampUtc())
        assertTrue(isSameLocalDay(now, now - 1_000L))
        assertEquals(formatDateKey(now), groups[0].dateKey)
        assertTrue(formatDateHeader(now, now).startsWith("Today"))
    }

    @Test
    fun intentHistoryManager_formatsPromptContextAndResolvesEntities() {
        val now = System.currentTimeMillis()
        val summaries = listOf(
            IntentSummary(
                id = "i2",
                toolName = ToolRegistry.CAPTURE_REMINDER,
                intentLabel = "Reminder",
                userUtterance = "Remind me to call Rahul at 6 PM",
                summary = "Reminder set: Call Rahul",
                targetEntityId = "rem-202",
                status = IntentSummary.STATUS_EXECUTED,
                source = IntentSummary.SOURCE_LIVE,
                keyEntities = mapOf("title" to "Call Rahul", "time" to "6:00 PM"),
                timestampUtc = now - 5_000L
            ),
            IntentSummary(
                id = "i1",
                toolName = ToolRegistry.RECORD_EXPENSE,
                intentLabel = "Expense",
                userUtterance = "Spent 150 on chai",
                summary = "Expense logged: ₹150 (Food)",
                targetEntityId = "exp-101",
                status = IntentSummary.STATUS_EXECUTED,
                source = IntentSummary.SOURCE_VOICE,
                keyEntities = mapOf("amountInr" to "150.0", "category" to "Food"),
                timestampUtc = now - 20_000L
            )
        )

        val formatted = IntentHistoryManager.formatForGeminiContext(summaries, maxItems = 5)
        assertTrue(formatted.contains("record_expense"))
        assertTrue(formatted.contains("capture_reminder"))
        assertTrue(formatted.contains("entityId=rem-202"))
        assertTrue(formatted.contains("amountInr=150.0"))

        assertEquals("rem-202", IntentHistoryManager.findMostRecentEntityId(summaries, ToolRegistry.UPDATE_REMINDER))
        assertEquals("exp-101", IntentHistoryManager.findMostRecentEntityId(summaries, ToolRegistry.UPDATE_EXPENSE))
    }

    @Test
    fun currencyUserSessionPomodoroAndInterruptSignal_workAccurately() {
        // INR paise formatting
        assertEquals("₹150", formatInr(15_000L))
        assertEquals("₹99.50", formatInr(9_950L))
        assertEquals("₹0", formatInr(0L))

        // UserSessionContext formatting
        val guestSession = UserSessionContext()
        assertNull(guestSession.firstName)
        assertTrue(guestSession.toAiConversationContext().contains("Local Guest Mode"))

        val authedSession = UserSessionContext(
            uid = "uid-999",
            displayName = "Aarav Sharma",
            email = "aarav@example.com",
            isSignedIn = true
        )
        assertEquals("Aarav", authedSession.firstName)
        assertTrue(authedSession.toAiConversationContext().contains("Aarav Sharma"))
        assertTrue(authedSession.toAiConversationContext().contains("aarav@example.com"))

        // Pomodoro phase defaults
        assertEquals(25, PomodoroPhase.FOCUS.defaultMinutes)
        assertEquals(5, PomodoroPhase.SHORT_BREAK.defaultMinutes)
        assertEquals(15, PomodoroPhase.LONG_BREAK.defaultMinutes)

        // InterruptSignal cooperative checkpoint
        val signal = InterruptSignal()
        assertFalse(signal.isInterrupted)
        assertTrue(signal.checkpoint() is MaxResult.Success)
        signal.trigger(InterruptReason.USER_STOP)
        assertTrue(signal.isInterrupted)
        assertEquals(InterruptReason.USER_STOP, signal.reason)
        assertTrue(signal.checkpoint() is MaxResult.Failure)

        // BatchExecutionResult status helpers
        val batchAllOk = BatchExecutionResult(
            batchId = "b1",
            headline = "Done",
            outcomes = listOf(
                ActionOutcomeItem("p1", ToolRegistry.CAPTURE_TASK, "Task 1", ActionOutcomeStatus.SUCCEEDED)
            )
        )
        assertTrue(batchAllOk.allSucceeded)
        assertFalse(batchAllOk.partialSuccess)
    }

    @Test
    fun dailyDigest_compilesCompletedTasksAndLoggedExpensesAndSchedulesNextTime() {
        // 1. Time label formatting
        assertEquals("8:00 PM", formatDigestTimeLabel(20, 0))
        assertEquals("8:30 AM", formatDigestTimeLabel(8, 30))
        assertEquals("12:15 PM", formatDigestTimeLabel(12, 15))
        assertEquals("12:00 AM", formatDigestTimeLabel(0, 0))

        // 2. Compile daily digest for today vs yesterday
        val tz = TimeZone.getDefault()
        val todayNoonCal = Calendar.getInstance(tz).apply {
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = todayNoonCal.timeInMillis
        val yesterday = Calendar.getInstance(tz).apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis

        val tasks = listOf(
            TaskEntity(
                id = "t1",
                title = "Finalize sprint backlog",
                status = "DONE",
                completedAtUtc = now - 3_600_000L,
                updatedAtUtc = now - 3_600_000L
            ),
            TaskEntity(
                id = "t2",
                title = "Review pull requests",
                status = "DONE",
                completedAtUtc = now - 1_800_000L,
                updatedAtUtc = now - 1_800_000L
            ),
            TaskEntity(
                id = "t3",
                title = "Prepare release notes",
                status = "OPEN",
                updatedAtUtc = now - 900_000L
            ),
            TaskEntity(
                id = "t4",
                title = "Old completed task",
                status = "DONE",
                completedAtUtc = yesterday,
                updatedAtUtc = yesterday
            )
        )

        val expenses = listOf(
            ExpenseEntity(
                id = "e1",
                amountMinorUnits = 25_000L, // ₹250
                category = "Food",
                merchant = "Blue Tokai",
                occurredAtUtc = now - 7_200_000L
            ),
            ExpenseEntity(
                id = "e2",
                amountMinorUnits = 45_000L, // ₹450
                category = "Transport",
                merchant = "Uber",
                occurredAtUtc = now - 3_600_000L
            ),
            ExpenseEntity(
                id = "e3",
                amountMinorUnits = 99_900L,
                category = "Shopping",
                merchant = "Yesterday Store",
                occurredAtUtc = yesterday
            )
        )

        val summary = ReminderScheduler.compileDailyDigest(
            tasks = tasks,
            expenses = expenses,
            nowUtc = now
        )
        assertEquals(2, summary.completedTasksCount)
        assertEquals(1, summary.openTasksCount)
        assertEquals(2, summary.loggedExpensesCount)
        assertEquals(70_000L, summary.totalExpenseMinorUnits)
        assertEquals("₹700", summary.totalExpenseFormatted)
        assertEquals("Transport", summary.topExpenseCategory)
        assertEquals(2, summary.completedTaskTitles.size)
        assertEquals(2, summary.expenseHighlights.size)
        assertTrue(summary.shortSummary.contains("2 tasks completed"))
        assertTrue(summary.shortSummary.contains("₹700"))
        assertTrue(summary.detailedBody.contains("Finalize sprint backlog"))
        assertTrue(summary.detailedBody.contains("Blue Tokai"))

        // 3. Next trigger calculation: 8:00 PM when current time is 2:00 PM triggers later today
        val triggerLaterToday = ReminderScheduler.computeNextDailyDigestTriggerUtc(
            hour = 20,
            minute = 0,
            nowUtc = now,
            timeZone = tz
        )
        assertTrue(triggerLaterToday > now)
        assertTrue(isSameLocalDay(triggerLaterToday, now))

        // 9:00 AM when current time is 2:00 PM rolls over to tomorrow
        val triggerTomorrow = ReminderScheduler.computeNextDailyDigestTriggerUtc(
            hour = 9,
            minute = 0,
            nowUtc = now,
            timeZone = tz
        )
        assertTrue(triggerTomorrow > now)
        assertFalse(isSameLocalDay(triggerTomorrow, now))
    }

    @Test
    fun voiceToolsCapacityLimitsApiKeyMaskAndProfilePrompt_workCorrectly() {
        // Capacity limits: up to 20 active tasks and 10 active reminders
        assertEquals(20, MAX_ACTIVE_TASKS)
        assertEquals(10, MAX_ACTIVE_REMINDERS)

        // New voice-control tools validate properly
        assertTrue(
            ToolRegistry.validate(ProposedAction(toolName = ToolRegistry.COMPLETE_REMINDER, title = "Take medicine")) is MaxResult.Success
        )
        assertTrue(
            ToolRegistry.validate(ProposedAction(toolName = ToolRegistry.SNOOZE_REMINDER, title = "Standup", durationMinutes = 15)) is MaxResult.Success
        )
        assertTrue(
            ToolRegistry.validate(ProposedAction(toolName = ToolRegistry.DELETE_TASK, title = "Old draft")) is MaxResult.Success
        )
        assertTrue(
            ToolRegistry.validate(ProposedAction(toolName = ToolRegistry.GENERATE_IMAGE, title = "Neon workspace", detail = "Neon workspace")) is MaxResult.Success
        )
        assertTrue(
            ToolRegistry.validate(ProposedAction(toolName = ToolRegistry.NAVIGATE_SCREEN, title = "tools", detail = "tools")) is MaxResult.Success
        )

        // Personal API key masking & backend routing config
        assertEquals("AIza••••••9876", maskApiKey("AIzaSyA12345678909876"))
        assertEquals("", maskApiKey("   "))
        val customConfig = AiBackendConfig(useCustomApiKey = true, apiKey = "AIzaTestKey123456789")
        assertTrue(customConfig.isCustomKeyActive)
        assertEquals("API KEY", customConfig.activeBackendLabel)

        val firebaseConfig = AiBackendConfig(useCustomApiKey = false, apiKey = "")
        assertFalse(firebaseConfig.isCustomKeyActive)
        assertEquals("FIREBASE AI", firebaseConfig.activeBackendLabel)

        // JSON code-fence stripping
        val stripped = GeminiDirectApiClient.stripJsonCodeFences("```json\n{\"spokenReply\":\"Hi\"}\n```")
        assertEquals("{\"spokenReply\":\"Hi\"}", stripped)

        // User Profile & AI Persona prompt block
        val prefs = UserPreferences(
            profileName = "Kiran",
            profileRole = "Software Engineer",
            profileAssistantStyle = "Direct & Concise",
            profileResponseStyle = "Brief & Actionable",
            profilePrimaryGoal = "Ship MAX v2 smoothly"
        )
        val promptBlock = prefs.buildAiProfilePromptBlock()
        assertTrue(promptBlock.contains("Kiran"))
        assertTrue(promptBlock.contains("Software Engineer"))
        assertTrue(promptBlock.contains("Direct & Concise"))
        assertTrue(promptBlock.contains("Ship MAX v2 smoothly"))
    }

    @Test
    fun geminiLiveController_parsesActionsCombinesInterruptionAndRejectsSelfEcho() {
        // 1. Parse Live JSON response with multiple actions
        val parsed = GeminiLiveController.parseLiveJsonResponse(
            """
            ```json
            {
              "spokenReply": "Added your task and marked the reminder complete.",
              "actions": [
                { "name": "create_task", "args": { "title": "Submit report", "priority": "HIGH" } },
                { "name": "complete_reminder", "args": { "query": "call mom" } }
              ]
            }
            ```
            """.trimIndent()
        )
        assertEquals("Added your task and marked the reminder complete.", parsed.spokenReply)
        assertEquals(2, parsed.actions.size)
        assertEquals("create_task", parsed.actions[0].name)
        assertEquals("Submit report", parsed.actions[0].args["title"])
        assertEquals("complete_reminder", parsed.actions[1].name)

        // 2. Interruption context combination preserves prior history + interrupted reply + new input
        val combined = GeminiLiveController.combineContextWithInterruption(
            history = listOf("user" to "What tasks do I have?"),
            interruptedReply = "You have three tasks starting with DBMS notes...",
            latestUserUtterance = "Actually mark DBMS notes as done"
        )
        assertEquals(3, combined.size)
        assertTrue(combined[1].second.contains("Interrupted by user"))
        assertEquals("Actually mark DBMS notes as done", combined[2].second)

        // 3. Self-echo rejection blocks MAX's own TTS output tail while allowing genuine user follow-ups
        val lastReply = "Sure Kiran, I have added buy milk to your shopping list and set a reminder for 6 PM."
        assertTrue(
            GeminiLiveController.isLikelySelfEcho(
                heardText = "added buy milk to your shopping list and set a reminder for 6 PM",
                lastSpokenReply = lastReply,
                elapsedSinceTtsFinishedMs = 900L
            )
        )
        assertFalse(
            GeminiLiveController.isLikelySelfEcho(
                heardText = "Now start a 25 minute Pomodoro focus timer",
                lastSpokenReply = lastReply,
                elapsedSinceTtsFinishedMs = 900L
            )
        )
        assertFalse(
            GeminiLiveController.isLikelySelfEcho(
                heardText = "added buy milk to your shopping list",
                lastSpokenReply = lastReply,
                elapsedSinceTtsFinishedMs = 9_000L
            )
        )
    }
}

