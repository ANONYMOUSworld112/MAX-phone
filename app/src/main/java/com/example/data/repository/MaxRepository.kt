package com.example.data.repository

import android.content.Context
import com.example.core.ActionOutcomeItem
import com.example.core.ActionOutcomeStatus
import com.example.core.BatchExecutionResult
import com.example.core.ExecutionGovernor
import com.example.core.ExecutionKind
import com.example.core.MaxErrors
import com.example.core.MaxResult
import com.example.core.PlatformCapabilityRegistry
import com.example.core.ProposedAction
import com.example.core.ToolRegistry
import com.example.data.local.ActionReceiptEntity
import com.example.data.local.ConversationTurnEntity
import com.example.data.local.DefaultTaskCategories
import com.example.data.local.ExpenseEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.IdeaEntity
import com.example.data.local.MaxDatabase
import com.example.data.local.NoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.SyncOutboxEntity
import com.example.data.local.TaskCategoryEntity
import com.example.data.local.TaskEntity
import com.example.data.local.TaskStepEntity
import com.example.data.local.TaskTagCrossRef
import com.example.data.local.TaskTagEntity
import com.example.data.local.UserMemoryEntity
import com.example.data.local.VocabularyEntity
import com.example.data.local.parsedTags
import com.example.data.remote.FirestoreSyncRepository
import com.example.platform.ReminderScheduler
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.roundToLong

private const val SNAPSHOT_CREATED = "__CREATED__"
const val MAX_ACTIVE_TASKS = 20
const val MAX_ACTIVE_REMINDERS = 10

class MaxRepository(
    private val context: Context,
    private val db: MaxDatabase,
    val governor: ExecutionGovernor,
    private val cloudSync: FirestoreSyncRepository,
    val capabilities: PlatformCapabilityRegistry
) {
    val tasksFlow: Flow<List<TaskEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.taskDao().observeActiveTasks().flowOn(Dispatchers.IO)
    }
    val taskCategoriesFlow: Flow<List<TaskCategoryEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.taskCategoryDao().observeCategories().flowOn(Dispatchers.IO)
    }
    val taskTagsFlow: Flow<List<TaskTagEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.taskTagDao().observeAllTags().flowOn(Dispatchers.IO)
    }
    val allTaskStepsFlow: Flow<List<TaskStepEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.taskDao().observeAllSteps().flowOn(Dispatchers.IO)
    }
    val remindersFlow: Flow<List<ReminderEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.reminderDao().observeActiveReminders().flowOn(Dispatchers.IO)
    }
    val notesFlow: Flow<List<NoteEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.noteDao().observeNotes().flowOn(Dispatchers.IO)
    }
    val ideasFlow: Flow<List<IdeaEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.ideaDao().observeIdeas().flowOn(Dispatchers.IO)
    }
    val vocabularyFlow: Flow<List<VocabularyEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.vocabularyDao().observeVocabulary().flowOn(Dispatchers.IO)
    }
    val shoppingFlow: Flow<List<ShoppingItemEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.shoppingDao().observeItems().flowOn(Dispatchers.IO)
    }
    val expensesFlow: Flow<List<ExpenseEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.expenseDao().observeExpenses().flowOn(Dispatchers.IO)
    }
    val focusSessionsFlow: Flow<List<FocusSessionEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.focusDao().observeSessions().flowOn(Dispatchers.IO)
    }
    val receiptsFlow: Flow<List<ActionReceiptEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.actionReceiptDao().observeReceipts().flowOn(Dispatchers.IO)
    }
    val pendingSyncCountFlow: Flow<Int> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.governanceDao().observePendingOutboxCount().flowOn(Dispatchers.IO)
    }
    val conversationTurnsFlow: Flow<List<ConversationTurnEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.conversationDao().observeRecentTurns().flowOn(Dispatchers.IO)
    }
    val conversationTurnCountFlow: Flow<Int> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.conversationDao().observeTurnCount().flowOn(Dispatchers.IO)
    }
    val memoriesFlow: Flow<List<UserMemoryEntity>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        db.userMemoryDao().observeMemories().flowOn(Dispatchers.IO)
    }

    fun observeConversationTurnsWindowed(limit: Int): Flow<List<ConversationTurnEntity>> =
        db.conversationDao().observeRecentTurnsWindowed(limit.coerceIn(20, 2000)).flowOn(Dispatchers.IO)

    private fun currentOwnerId(): String =
        runCatching { Firebase.auth.currentUser?.uid }.getOrNull()?.takeIf { it.isNotBlank() } ?: "guest"

    suspend fun getVocabularySnapshot(): List<VocabularyEntity> = withContext(Dispatchers.IO) {
        db.vocabularyDao().getAll()
    }

    suspend fun getMemoriesSnapshot(): List<UserMemoryEntity> = withContext(Dispatchers.IO) {
        db.userMemoryDao().getAllNonDeleted()
    }

    suspend fun getRecentConversationTurns(limit: Int = 30): List<ConversationTurnEntity> = withContext(Dispatchers.IO) {
        db.conversationDao().getRecentTurns(limit)
    }

    // region Conversation History & Self-Learned Memory
    suspend fun saveConversationTurn(
        sessionId: String,
        speaker: String,
        text: String,
        source: String = "live"
    ): ConversationTurnEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val validSpeaker = speaker.uppercase().takeIf { it in listOf("USER", "ASSISTANT", "SYSTEM") } ?: "USER"
        val validSource = source.lowercase().takeIf { it in listOf("live", "text", "search") } ?: "live"
        val turn = ConversationTurnEntity(
            ownerUserId = currentOwnerId(),
            sessionId = sessionId.take(128).ifBlank { "default" },
            speaker = validSpeaker,
            text = text.trim().take(4000),
            source = validSource,
            createdAtUtc = now,
            updatedAtUtc = now
        )
        db.conversationDao().upsert(turn)
        enqueueOutbox("CONVERSATION", turn.id, "UPSERT")
        turn
    }

    suspend fun upsertOrReinforceMemory(
        category: String,
        fact: String,
        evidenceSummary: String = "",
        confidence: Double = 0.85,
        reinforcesMemoryId: String? = null
    ): UserMemoryEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cleanFact = fact.trim().take(500)
        val validCategory = category.uppercase()
            .takeIf { it in listOf("PREFERENCE", "HABIT", "GOAL", "STYLE", "CONTEXT") } ?: "PREFERENCE"

        val existingById = reinforcesMemoryId?.let { db.userMemoryDao().getById(it) }
            ?.takeIf { !it.deleted }
        val existingSimilar = existingById ?: findSimilarMemory(cleanFact)

        val saved = if (existingSimilar != null) {
            existingSimilar.copy(
                category = validCategory,
                fact = cleanFact,
                evidenceSummary = evidenceSummary.trim().take(1000).ifBlank { existingSimilar.evidenceSummary },
                confidence = maxOf(existingSimilar.confidence, confidence).coerceIn(0.0, 1.0),
                reinforcementCount = (existingSimilar.reinforcementCount + 1).coerceAtMost(10_000),
                updatedAtUtc = now
            )
        } else {
            UserMemoryEntity(
                ownerUserId = currentOwnerId(),
                category = validCategory,
                fact = cleanFact,
                evidenceSummary = evidenceSummary.trim().take(1000),
                confidence = confidence.coerceIn(0.0, 1.0),
                reinforcementCount = 1,
                pinned = false,
                deleted = false,
                createdAtUtc = now,
                updatedAtUtc = now
            )
        }
        db.userMemoryDao().upsert(saved)
        enqueueOutbox("MEMORY", saved.id, "UPSERT")
        saved
    }

    private suspend fun findSimilarMemory(fact: String): UserMemoryEntity? {
        val tokens = normalizeTokens(fact)
        if (tokens.isEmpty()) return null
        return db.userMemoryDao().getAllNonDeleted().firstOrNull { candidate ->
            val candTokens = normalizeTokens(candidate.fact)
            if (candTokens.isEmpty()) return@firstOrNull false
            val inter = tokens.intersect(candTokens).size.toDouble()
            val union = tokens.union(candTokens).size.toDouble()
            val jaccard = if (union > 0.0) inter / union else 0.0
            jaccard >= 0.6 || candidate.fact.equals(fact, ignoreCase = true)
        }
    }

    suspend fun toggleMemoryPinned(memoryId: String) = withContext(Dispatchers.IO) {
        val existing = db.userMemoryDao().getById(memoryId) ?: return@withContext
        val updated = existing.copy(pinned = !existing.pinned, updatedAtUtc = System.currentTimeMillis())
        db.userMemoryDao().upsert(updated)
        enqueueOutbox("MEMORY", updated.id, "UPSERT")
    }

    suspend fun updateMemoryFact(memoryId: String, category: String, fact: String): UserMemoryEntity? = withContext(Dispatchers.IO) {
        val existing = db.userMemoryDao().getById(memoryId) ?: return@withContext null
        val updated = existing.copy(
            category = category.trim().ifBlank { existing.category },
            fact = fact.trim().ifBlank { existing.fact },
            updatedAtUtc = System.currentTimeMillis()
        )
        db.userMemoryDao().upsert(updated)
        enqueueOutbox("MEMORY", updated.id, "UPSERT")
        updated
    }

    suspend fun softDeleteMemory(memoryId: String): ActionReceiptEntity? = withContext(Dispatchers.IO) {
        val existing = db.userMemoryDao().getById(memoryId) ?: return@withContext null
        val snapshot = memoryToJson(existing)
        val deleted = existing.copy(deleted = true, updatedAtUtc = System.currentTimeMillis())
        db.userMemoryDao().upsert(deleted)
        enqueueOutbox("MEMORY", deleted.id, "DELETE")
        recordReceipt(
            toolName = "forget_memory",
            entityType = "MEMORY",
            entityId = deleted.id,
            summary = "Forgot insight: ${deleted.fact.take(60)}",
            reversible = true,
            undoSnapshotJson = snapshot
        )
    }

    suspend fun clearConversationHistory() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        db.conversationDao().getAllNonDeleted().forEach { turn ->
            db.conversationDao().upsert(turn.copy(deleted = true, updatedAtUtc = now))
            enqueueOutbox("CONVERSATION", turn.id, "DELETE")
        }
    }
    // endregion

    suspend fun reconcileAllReminders() = withContext(Dispatchers.IO) {
        ReminderScheduler.ensureNotificationChannels(context)
        val now = System.currentTimeMillis()
        val active = db.reminderDao().getSchedulableReminders()
        active.forEach { reminder ->
            if (reminder.triggerAtUtc <= now - 5 * 60_000L) {
                val next = ReminderScheduler.computeNextOccurrenceUtc(reminder)
                if (next != null) {
                    val updated = reminder.copy(
                        triggerAtUtc = next,
                        state = "SCHEDULED",
                        updatedAtUtc = now
                    )
                    db.reminderDao().upsert(updated)
                    ReminderScheduler.schedule(context, updated)
                } else {
                    val missed = reminder.copy(state = "MISSED", updatedAtUtc = now)
                    db.reminderDao().upsert(missed)
                }
            } else {
                ReminderScheduler.schedule(context, reminder)
            }
        }
    }

    // region Task Categories & Tags
    suspend fun ensureDefaultCategories() = withContext(Dispatchers.IO) {
        db.taskCategoryDao().insertIgnore(DefaultTaskCategories.presets)
        // Ensure any custom categories already present on tasks exist in task_categories
        val existingNames = db.taskCategoryDao().getAllCategories().map { it.name.lowercase() }.toMutableSet()
        var nextSort = existingNames.size
        db.taskDao().getAllNonDeleted().forEach { task ->
            val clean = task.category.trim().ifBlank { "General" }
            if (clean.lowercase() !in existingNames) {
                val color = DefaultTaskCategories.customColorOptions[nextSort % DefaultTaskCategories.customColorOptions.size]
                db.taskCategoryDao().upsert(
                    TaskCategoryEntity(
                        name = clean,
                        colorHex = color,
                        iconKey = "label",
                        isDefault = false,
                        sortOrder = nextSort++
                    )
                )
                existingNames.add(clean.lowercase())
            }
        }
    }

    suspend fun createTaskCategory(
        name: String,
        colorHex: Long = 0xFFD4AF37,
        iconKey: String = "label"
    ): TaskCategoryEntity = withContext(Dispatchers.IO) {
        val clean = name.trim().take(40).ifBlank { "General" }
        val existing = db.taskCategoryDao().getByName(clean)
        if (existing != null) return@withContext existing
        val currentCount = db.taskCategoryDao().getAllCategories().size
        val created = TaskCategoryEntity(
            name = clean,
            colorHex = colorHex,
            iconKey = iconKey,
            isDefault = false,
            sortOrder = currentCount
        )
        db.taskCategoryDao().upsert(created)
        created
    }

    suspend fun deleteCustomCategory(categoryId: String) = withContext(Dispatchers.IO) {
        db.taskCategoryDao().deleteCustomById(categoryId)
    }

    private suspend fun ensureCategoryExistsInternal(categoryName: String): String {
        val clean = categoryName.trim().take(60).ifBlank { "General" }
        val existing = db.taskCategoryDao().getByName(clean)
        if (existing != null) return existing.name
        val count = db.taskCategoryDao().getAllCategories().size
        val color = DefaultTaskCategories.customColorOptions[count % DefaultTaskCategories.customColorOptions.size]
        db.taskCategoryDao().upsert(
            TaskCategoryEntity(
                name = clean,
                colorHex = color,
                iconKey = "label",
                isDefault = false,
                sortOrder = count
            )
        )
        return clean
    }

    private suspend fun syncTaskTagsInternal(taskId: String, rawTags: List<String>): String {
        val cleanTags = rawTags
            .flatMap { it.split(",") }
            .map { it.trim().removePrefix("#").take(32) }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .take(10)

        db.taskTagDao().clearCrossRefsForTask(taskId)
        if (cleanTags.isEmpty()) return ""

        val crossRefs = mutableListOf<TaskTagCrossRef>()
        for (tagName in cleanTags) {
            val existing = db.taskTagDao().getByName(tagName)
            val tagEntity = existing ?: TaskTagEntity(name = tagName).also { db.taskTagDao().upsertTag(it) }
            crossRefs.add(TaskTagCrossRef(taskId = taskId, tagId = tagEntity.id))
        }
        db.taskTagDao().upsertCrossRefs(crossRefs)
        return cleanTags.joinToString(", ")
    }
    // endregion

    // region Tasks
    suspend fun countOpenTasks(): Int = withContext(Dispatchers.IO) {
        db.taskDao().getAllNonDeleted().count { it.status != "DONE" && it.status != "ARCHIVED" }
    }

    suspend fun countActiveReminders(): Int = withContext(Dispatchers.IO) {
        db.reminderDao().getAllNonDeleted().count {
            it.state == "SCHEDULED" || it.state == "SNOOZED" || it.state == "MISSED"
        }
    }

    suspend fun createTask(
        title: String,
        description: String = "",
        priority: String = "NORMAL",
        category: String = "General",
        dueAtUtc: Long? = null,
        topThree: Boolean = false,
        followUpTarget: String? = null,
        source: String = "manual",
        tags: List<String> = emptyList()
    ): Pair<TaskEntity, ActionReceiptEntity> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val resolvedCategory = ensureCategoryExistsInternal(category)
        val cleanTagsCsv = tags
            .flatMap { it.split(",") }
            .map { it.trim().removePrefix("#").take(32) }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .take(10)
            .joinToString(", ")

        val task = TaskEntity(
            ownerUserId = currentOwnerId(),
            title = title.trim().take(200),
            description = description.trim().take(2000),
            priority = priority,
            category = resolvedCategory,
            tagsCsv = cleanTagsCsv,
            completedAtUtc = null,
            dueAtUtc = dueAtUtc,
            topThree = topThree,
            followUpTarget = followUpTarget?.trim()?.takeIf { it.isNotBlank() },
            source = source,
            createdAtUtc = now,
            updatedAtUtc = now
        )
        db.taskDao().upsert(task)
        if (tags.isNotEmpty()) {
            syncTaskTagsInternal(task.id, tags)
        }
        enqueueOutbox("TASK", task.id, "UPSERT")
        val receipt = recordReceipt(
            toolName = ToolRegistry.CAPTURE_TASK,
            entityType = "TASK",
            entityId = task.id,
            summary = "Task added: ${task.title}",
            reversible = true,
            undoSnapshotJson = SNAPSHOT_CREATED
        )
        task to receipt
    }

    suspend fun updateTaskCategoryAndTags(
        taskId: String,
        category: String,
        tags: List<String>
    ): ActionReceiptEntity? = withContext(Dispatchers.IO) {
        val existing = db.taskDao().getById(taskId) ?: return@withContext null
        val snapshot = taskToJson(existing)
        val resolvedCategory = ensureCategoryExistsInternal(category)
        val cleanTagsCsv = syncTaskTagsInternal(taskId, tags)
        val updated = existing.copy(
            category = resolvedCategory,
            tagsCsv = cleanTagsCsv,
            updatedAtUtc = System.currentTimeMillis()
        )
        db.taskDao().upsert(updated)
        enqueueOutbox("TASK", updated.id, "UPSERT")
        recordReceipt(
            toolName = "update_task_meta",
            entityType = "TASK",
            entityId = updated.id,
            summary = "Updated \"${updated.title}\" • $resolvedCategory",
            reversible = true,
            undoSnapshotJson = snapshot
        )
    }

    suspend fun toggleTaskDone(taskId: String): ActionReceiptEntity? = withContext(Dispatchers.IO) {
        val existing = db.taskDao().getById(taskId) ?: return@withContext null
        val snapshot = taskToJson(existing)
        val now = System.currentTimeMillis()
        val nextStatus = if (existing.status == "DONE") "OPEN" else "DONE"
        val updated = existing.copy(
            status = nextStatus,
            completedAtUtc = if (nextStatus == "DONE") now else null,
            updatedAtUtc = now
        )
        db.taskDao().upsert(updated)
        enqueueOutbox("TASK", updated.id, "UPSERT")
        recordReceipt(
            toolName = ToolRegistry.COMPLETE_TASK,
            entityType = "TASK",
            entityId = updated.id,
            summary = if (nextStatus == "DONE") "Completed task: ${updated.title}" else "Reopened task: ${updated.title}",
            reversible = true,
            undoSnapshotJson = snapshot
        )
    }

    suspend fun toggleTopThree(taskId: String) = withContext(Dispatchers.IO) {
        val existing = db.taskDao().getById(taskId) ?: return@withContext
        val updated = existing.copy(topThree = !existing.topThree, updatedAtUtc = System.currentTimeMillis())
        db.taskDao().upsert(updated)
        enqueueOutbox("TASK", updated.id, "UPSERT")
    }

    suspend fun softDeleteTask(taskId: String): ActionReceiptEntity? = withContext(Dispatchers.IO) {
        val existing = db.taskDao().getById(taskId) ?: return@withContext null
        val snapshot = taskToJson(existing)
        val deleted = existing.copy(deleted = true, updatedAtUtc = System.currentTimeMillis())
        db.taskDao().upsert(deleted)
        enqueueOutbox("TASK", deleted.id, "DELETE")
        recordReceipt(
            toolName = "delete_task",
            entityType = "TASK",
            entityId = deleted.id,
            summary = "Deleted task: ${deleted.title}",
            reversible = true,
            undoSnapshotJson = snapshot
        )
    }

    suspend fun saveTaskSteps(taskId: String, stepTitles: List<String>) = withContext(Dispatchers.IO) {
        val entities = stepTitles.mapIndexed { index, title ->
            TaskStepEntity(
                taskId = taskId,
                title = title.trim().take(160),
                done = false,
                sortOrder = index
            )
        }
        if (entities.isNotEmpty()) {
            db.taskDao().upsertSteps(entities)
            recordReceipt(
                toolName = ToolRegistry.BREAK_DOWN_TASK,
                entityType = "TASK",
                entityId = taskId,
                summary = "Added ${entities.size} subtasks",
                reversible = false
            )
        }
    }

    suspend fun toggleTaskStep(stepId: String, done: Boolean) = withContext(Dispatchers.IO) {
        db.taskDao().setStepDone(stepId, done)
    }
    // endregion

    // region Reminders
    suspend fun createReminder(
        title: String,
        triggerAtUtc: Long,
        recurrenceFreq: String = "NONE",
        recurrenceInterval: Int = 0,
        priority: String = "NORMAL",
        linkedTaskId: String? = null
    ): Pair<ReminderEntity, ActionReceiptEntity> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val reminder = ReminderEntity(
            ownerUserId = currentOwnerId(),
            title = title.trim().take(200),
            triggerAtUtc = triggerAtUtc,
            timezoneId = TimeZone.getDefault().id,
            state = "SCHEDULED",
            recurrenceFreq = recurrenceFreq,
            recurrenceInterval = recurrenceInterval,
            priority = priority,
            linkedTaskId = linkedTaskId,
            notificationRequestCode = ((now xor UUID.randomUUID().hashCode().toLong()) and 0x7FFFFFFF).toInt(),
            createdAtUtc = now,
            updatedAtUtc = now
        )
        db.reminderDao().upsert(reminder)
        ReminderScheduler.schedule(context, reminder)
        enqueueOutbox("REMINDER", reminder.id, "UPSERT")
        val receipt = recordReceipt(
            toolName = ToolRegistry.CAPTURE_REMINDER,
            entityType = "REMINDER",
            entityId = reminder.id,
            summary = "Reminder set: ${reminder.title} (${formatShortTime(reminder.triggerAtUtc)})",
            reversible = true,
            undoSnapshotJson = SNAPSHOT_CREATED
        )
        reminder to receipt
    }

    suspend fun updateReminder(
        reminderId: String,
        newTitle: String? = null,
        newTriggerAtUtc: Long? = null,
        newRecurrenceFreq: String? = null,
        newRecurrenceInterval: Int? = null,
        newPriority: String? = null
    ): Pair<ReminderEntity, ActionReceiptEntity>? = withContext(Dispatchers.IO) {
        val existing = db.reminderDao().getById(reminderId) ?: return@withContext null
        val snapshot = reminderToJson(existing)
        val updated = existing.copy(
            title = newTitle?.trim()?.takeIf { it.isNotBlank() } ?: existing.title,
            triggerAtUtc = newTriggerAtUtc ?: existing.triggerAtUtc,
            recurrenceFreq = newRecurrenceFreq ?: existing.recurrenceFreq,
            recurrenceInterval = newRecurrenceInterval ?: existing.recurrenceInterval,
            priority = newPriority ?: existing.priority,
            state = "SCHEDULED",
            updatedAtUtc = System.currentTimeMillis()
        )
        db.reminderDao().upsert(updated)
        ReminderScheduler.schedule(context, updated)
        enqueueOutbox("REMINDER", updated.id, "UPSERT")
        val receipt = recordReceipt(
            toolName = ToolRegistry.UPDATE_REMINDER,
            entityType = "REMINDER",
            entityId = updated.id,
            summary = "Updated reminder: ${updated.title} (${formatShortTime(updated.triggerAtUtc)})",
            reversible = true,
            undoSnapshotJson = snapshot
        )
        updated to receipt
    }

    suspend fun markReminderDone(reminderId: String): ActionReceiptEntity? = withContext(Dispatchers.IO) {
        val existing = db.reminderDao().getById(reminderId) ?: return@withContext null
        val snapshot = reminderToJson(existing)
        ReminderScheduler.cancel(context, existing)
        val nextTrigger = ReminderScheduler.computeNextOccurrenceUtc(existing)
        val updated = if (nextTrigger != null) {
            existing.copy(triggerAtUtc = nextTrigger, state = "SCHEDULED", updatedAtUtc = System.currentTimeMillis())
        } else {
            existing.copy(state = "DONE", updatedAtUtc = System.currentTimeMillis())
        }
        db.reminderDao().upsert(updated)
        if (updated.state == "SCHEDULED") ReminderScheduler.schedule(context, updated)
        enqueueOutbox("REMINDER", updated.id, "UPSERT")
        recordReceipt(
            toolName = "complete_reminder",
            entityType = "REMINDER",
            entityId = updated.id,
            summary = if (nextTrigger != null) {
                "Completed & scheduled next: ${updated.title}"
            } else {
                "Reminder completed: ${updated.title}"
            },
            reversible = true,
            undoSnapshotJson = snapshot
        )
    }

    suspend fun snoozeReminder(reminderId: String, minutes: Int = 15): ActionReceiptEntity? = withContext(Dispatchers.IO) {
        val existing = db.reminderDao().getById(reminderId) ?: return@withContext null
        val snapshot = reminderToJson(existing)
        val nextAt = System.currentTimeMillis() + minutes * 60_000L
        val updated = existing.copy(
            triggerAtUtc = nextAt,
            state = "SNOOZED",
            updatedAtUtc = System.currentTimeMillis()
        )
        db.reminderDao().upsert(updated)
        ReminderScheduler.schedule(context, updated)
        enqueueOutbox("REMINDER", updated.id, "UPSERT")
        recordReceipt(
            toolName = "snooze_reminder",
            entityType = "REMINDER",
            entityId = updated.id,
            summary = "Snoozed ${existing.title} by ${minutes}m",
            reversible = true,
            undoSnapshotJson = snapshot
        )
    }

    suspend fun skipReminder(reminderId: String): ActionReceiptEntity? = withContext(Dispatchers.IO) {
        val existing = db.reminderDao().getById(reminderId) ?: return@withContext null
        val snapshot = reminderToJson(existing)
        ReminderScheduler.cancel(context, existing)
        val nextTrigger = ReminderScheduler.computeNextOccurrenceUtc(existing)
        val updated = if (nextTrigger != null) {
            existing.copy(triggerAtUtc = nextTrigger, state = "SCHEDULED", updatedAtUtc = System.currentTimeMillis())
        } else {
            existing.copy(state = "SKIPPED", updatedAtUtc = System.currentTimeMillis())
        }
        db.reminderDao().upsert(updated)
        if (updated.state == "SCHEDULED") ReminderScheduler.schedule(context, updated)
        enqueueOutbox("REMINDER", updated.id, "UPSERT")
        recordReceipt(
            toolName = "skip_reminder",
            entityType = "REMINDER",
            entityId = updated.id,
            summary = "Skipped reminder: ${updated.title}",
            reversible = true,
            undoSnapshotJson = snapshot
        )
    }

    suspend fun softDeleteReminder(reminderId: String): ActionReceiptEntity? = withContext(Dispatchers.IO) {
        val existing = db.reminderDao().getById(reminderId) ?: return@withContext null
        val snapshot = reminderToJson(existing)
        ReminderScheduler.cancel(context, existing)
        val deleted = existing.copy(deleted = true, state = "CANCELLED", updatedAtUtc = System.currentTimeMillis())
        db.reminderDao().upsert(deleted)
        enqueueOutbox("REMINDER", deleted.id, "DELETE")
        recordReceipt(
            toolName = "delete_reminder",
            entityType = "REMINDER",
            entityId = deleted.id,
            summary = "Deleted reminder: ${deleted.title}",
            reversible = true,
            undoSnapshotJson = snapshot
        )
    }
    // endregion

    // region Notes, Ideas & Vocabulary
    suspend fun createNote(
        title: String,
        body: String,
        tagsCsv: String = "",
        source: String = "manual"
    ): Pair<NoteEntity, ActionReceiptEntity> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val note = NoteEntity(
            ownerUserId = currentOwnerId(),
            title = title.trim().take(200),
            body = body.trim().take(10_000),
            tagsCsv = tagsCsv.trim(),
            source = source,
            createdAtUtc = now,
            updatedAtUtc = now
        )
        db.noteDao().upsert(note)
        enqueueOutbox("NOTE", note.id, "UPSERT")
        val receipt = recordReceipt(
            toolName = ToolRegistry.CAPTURE_NOTE,
            entityType = "NOTE",
            entityId = note.id,
            summary = "Note saved: ${note.title}",
            reversible = true,
            undoSnapshotJson = SNAPSHOT_CREATED
        )
        note to receipt
    }

    suspend fun softDeleteNote(noteId: String): ActionReceiptEntity? = withContext(Dispatchers.IO) {
        val existing = db.noteDao().getById(noteId) ?: return@withContext null
        val snapshot = noteToJson(existing)
        val deleted = existing.copy(deleted = true, updatedAtUtc = System.currentTimeMillis())
        db.noteDao().upsert(deleted)
        enqueueOutbox("NOTE", deleted.id, "DELETE")
        recordReceipt(
            toolName = "delete_note",
            entityType = "NOTE",
            entityId = deleted.id,
            summary = "Deleted note: ${deleted.title}",
            reversible = true,
            undoSnapshotJson = snapshot
        )
    }

    suspend fun findPotentialDuplicateIdea(title: String): IdeaEntity? = withContext(Dispatchers.IO) {
        val normalizedNew = normalizeTokens(title)
        if (normalizedNew.isEmpty()) return@withContext null
        val existing = db.ideaDao().getAllNonDeleted()
        existing.firstOrNull { candidate ->
            val candTokens = normalizeTokens(candidate.title)
            if (candTokens.isEmpty()) return@firstOrNull false
            val intersection = normalizedNew.intersect(candTokens).size.toDouble()
            val union = normalizedNew.union(candTokens).size.toDouble()
            val jaccard = if (union > 0) intersection / union else 0.0
            val substringMatch = candidate.title.lowercase().contains(title.trim().lowercase()) ||
                title.trim().lowercase().contains(candidate.title.lowercase())
            jaccard >= 0.5 || (substringMatch && title.trim().length >= 8)
        }
    }

    suspend fun createIdea(
        title: String,
        description: String = "",
        module: String = "General",
        category: String = "Feature",
        priority: String = "NORMAL",
        linkedDuplicateId: String? = null,
        source: String = "manual"
    ): Pair<IdeaEntity, ActionReceiptEntity> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val idea = IdeaEntity(
            ownerUserId = currentOwnerId(),
            title = title.trim().take(200),
            description = description.trim().take(4000),
            module = module.ifBlank { "General" },
            category = category.ifBlank { "Feature" },
            priority = priority,
            status = "NEW",
            linkedDuplicateId = linkedDuplicateId,
            source = source,
            createdAtUtc = now,
            updatedAtUtc = now
        )
        db.ideaDao().upsert(idea)
        enqueueOutbox("IDEA", idea.id, "UPSERT")
        val receipt = recordReceipt(
            toolName = ToolRegistry.CAPTURE_IDEA,
            entityType = "IDEA",
            entityId = idea.id,
            summary = "Idea logged: ${idea.title}",
            reversible = true,
            undoSnapshotJson = SNAPSHOT_CREATED
        )
        idea to receipt
    }

    suspend fun updateIdeaStatus(ideaId: String, newStatus: String) = withContext(Dispatchers.IO) {
        val existing = db.ideaDao().getById(ideaId) ?: return@withContext
        val updated = existing.copy(status = newStatus, updatedAtUtc = System.currentTimeMillis())
        db.ideaDao().upsert(updated)
        enqueueOutbox("IDEA", updated.id, "UPSERT")
    }

    suspend fun softDeleteIdea(ideaId: String): ActionReceiptEntity? = withContext(Dispatchers.IO) {
        val existing = db.ideaDao().getById(ideaId) ?: return@withContext null
        val snapshot = ideaToJson(existing)
        val deleted = existing.copy(deleted = true, updatedAtUtc = System.currentTimeMillis())
        db.ideaDao().upsert(deleted)
        enqueueOutbox("IDEA", deleted.id, "DELETE")
        recordReceipt(
            toolName = "delete_idea",
            entityType = "IDEA",
            entityId = deleted.id,
            summary = "Deleted idea: ${deleted.title}",
            reversible = true,
            undoSnapshotJson = snapshot
        )
    }

    suspend fun addVocabulary(alias: String, canonicalValue: String, category: String = "General") =
        withContext(Dispatchers.IO) {
            db.vocabularyDao().upsert(
                VocabularyEntity(
                    alias = alias.trim(),
                    canonicalValue = canonicalValue.trim(),
                    category = category.ifBlank { "General" }
                )
            )
        }

    suspend fun deleteVocabulary(id: String) = withContext(Dispatchers.IO) {
        db.vocabularyDao().deleteById(id)
    }
    // endregion

    // region Shopping, Expenses & Focus
    suspend fun addShoppingItem(
        name: String,
        quantity: String = "1",
        category: String = "General",
        listName: String = "Groceries"
    ): Pair<ShoppingItemEntity, ActionReceiptEntity> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val item = ShoppingItemEntity(
            ownerUserId = currentOwnerId(),
            listName = listName.ifBlank { "Groceries" },
            name = name.trim().take(150),
            quantity = quantity.ifBlank { "1" },
            category = category.ifBlank { "General" },
            createdAtUtc = now,
            updatedAtUtc = now
        )
        db.shoppingDao().upsert(item)
        enqueueOutbox("SHOPPING", item.id, "UPSERT")
        val receipt = recordReceipt(
            toolName = ToolRegistry.CAPTURE_SHOPPING_ITEM,
            entityType = "SHOPPING",
            entityId = item.id,
            summary = "Shopping added: ${item.name} (${item.quantity})",
            reversible = true,
            undoSnapshotJson = SNAPSHOT_CREATED
        )
        item to receipt
    }

    suspend fun toggleShoppingBought(itemId: String) = withContext(Dispatchers.IO) {
        val existing = db.shoppingDao().getById(itemId) ?: return@withContext
        val updated = existing.copy(bought = !existing.bought, updatedAtUtc = System.currentTimeMillis())
        db.shoppingDao().upsert(updated)
        enqueueOutbox("SHOPPING", updated.id, "UPSERT")
    }

    suspend fun softDeleteShoppingItem(itemId: String): ActionReceiptEntity? = withContext(Dispatchers.IO) {
        val existing = db.shoppingDao().getById(itemId) ?: return@withContext null
        val snapshot = shoppingToJson(existing)
        val deleted = existing.copy(deleted = true, updatedAtUtc = System.currentTimeMillis())
        db.shoppingDao().upsert(deleted)
        enqueueOutbox("SHOPPING", deleted.id, "DELETE")
        recordReceipt(
            toolName = "delete_shopping",
            entityType = "SHOPPING",
            entityId = deleted.id,
            summary = "Removed shopping item: ${deleted.name}",
            reversible = true,
            undoSnapshotJson = snapshot
        )
    }

    suspend fun addExpense(
        amountInr: Double,
        category: String = "General",
        merchant: String = "",
        note: String = ""
    ): Pair<ExpenseEntity, ActionReceiptEntity> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val minorUnits = (amountInr * 100.0).roundToLong().coerceAtLeast(1L)
        val expense = ExpenseEntity(
            ownerUserId = currentOwnerId(),
            amountMinorUnits = minorUnits,
            currency = "INR",
            category = category.ifBlank { "General" },
            merchant = merchant.trim().take(120),
            note = note.trim().take(500),
            occurredAtUtc = now,
            createdAtUtc = now,
            updatedAtUtc = now
        )
        db.expenseDao().upsert(expense)
        enqueueOutbox("EXPENSE", expense.id, "UPSERT")
        val formatted = formatInr(minorUnits)
        val receipt = recordReceipt(
            toolName = ToolRegistry.RECORD_EXPENSE,
            entityType = "EXPENSE",
            entityId = expense.id,
            summary = "Expense logged: $formatted (${expense.category})",
            reversible = true,
            undoSnapshotJson = SNAPSHOT_CREATED
        )
        expense to receipt
    }

    suspend fun updateExpense(
        expenseId: String,
        newAmountInr: Double,
        newCategory: String? = null,
        newMerchant: String? = null,
        newNote: String? = null
    ): Pair<ExpenseEntity, ActionReceiptEntity>? = withContext(Dispatchers.IO) {
        val existing = db.expenseDao().getById(expenseId) ?: return@withContext null
        val snapshot = expenseToJson(existing)
        val minorUnits = (newAmountInr * 100.0).roundToLong().coerceAtLeast(1L)
        val updated = existing.copy(
            amountMinorUnits = minorUnits,
            category = newCategory?.takeIf { it.isNotBlank() } ?: existing.category,
            merchant = newMerchant?.takeIf { it.isNotBlank() } ?: existing.merchant,
            note = newNote?.takeIf { it.isNotBlank() } ?: existing.note,
            updatedAtUtc = System.currentTimeMillis()
        )
        db.expenseDao().upsert(updated)
        enqueueOutbox("EXPENSE", updated.id, "UPSERT")
        val receipt = recordReceipt(
            toolName = ToolRegistry.UPDATE_EXPENSE,
            entityType = "EXPENSE",
            entityId = updated.id,
            summary = "Expense updated to ${formatInr(updated.amountMinorUnits)} (${updated.category})",
            reversible = true,
            undoSnapshotJson = snapshot
        )
        updated to receipt
    }

    suspend fun softDeleteExpense(expenseId: String): ActionReceiptEntity? = withContext(Dispatchers.IO) {
        val existing = db.expenseDao().getById(expenseId) ?: return@withContext null
        val snapshot = expenseToJson(existing)
        val deleted = existing.copy(deleted = true, updatedAtUtc = System.currentTimeMillis())
        db.expenseDao().upsert(deleted)
        enqueueOutbox("EXPENSE", deleted.id, "DELETE")
        recordReceipt(
            toolName = "delete_expense",
            entityType = "EXPENSE",
            entityId = deleted.id,
            summary = "Deleted expense: ${formatInr(deleted.amountMinorUnits)}",
            reversible = true,
            undoSnapshotJson = snapshot
        )
    }

    suspend fun recordFocusSession(
        label: String,
        plannedMinutes: Int,
        completedMinutes: Int,
        status: String,
        startedAtUtc: Long
    ) = withContext(Dispatchers.IO) {
        val session = FocusSessionEntity(
            label = label.ifBlank { "Deep Focus" },
            plannedMinutes = plannedMinutes,
            completedMinutes = completedMinutes,
            status = status,
            startedAtUtc = startedAtUtc,
            endedAtUtc = System.currentTimeMillis()
        )
        db.focusDao().upsert(session)
        recordReceipt(
            toolName = ToolRegistry.START_FOCUS_SESSION,
            entityType = "FOCUS",
            entityId = session.id,
            summary = "Focus session ($status): ${session.label} (${session.completedMinutes}/${session.plannedMinutes}m)",
            reversible = false
        )
    }
    // endregion

    // region Governed Batch Execution & Undo
    suspend fun executeProposedBatch(
        batchId: String,
        proposals: List<ProposedAction>
    ): MaxResult<BatchExecutionResult> {
        val selected = proposals.filter { it.selected }
        if (selected.isEmpty()) {
            return MaxResult.Failure(MaxErrors.validationFailed("Select at least one proposed action to apply."))
        }

        return governor.execute(
            label = "Applying ${selected.size} action${if (selected.size == 1) "" else "s"}",
            kind = ExecutionKind.USER_COMMAND,
            operationId = batchId
        ) { signal, fencingToken ->
            val outcomes = mutableListOf<ActionOutcomeItem>()

            for (proposal in selected) {
                when (val cp = signal.checkpoint()) {
                    is MaxResult.Failure -> {
                        outcomes.add(
                            ActionOutcomeItem(
                                proposalId = proposal.proposalId,
                                toolName = proposal.toolName,
                                summary = "Stopped before applying: ${proposal.title.ifBlank { proposal.toolName }}",
                                status = ActionOutcomeStatus.SKIPPED,
                                errorDetail = cp.error.userMessage
                            )
                        )
                        continue
                    }
                    is MaxResult.Success -> Unit
                }

                if (!governor.verifyFencingToken(fencingToken)) {
                    outcomes.add(
                        ActionOutcomeItem(
                            proposalId = proposal.proposalId,
                            toolName = proposal.toolName,
                            summary = "Skipped due to newer operation",
                            status = ActionOutcomeStatus.FAILED,
                            errorDetail = MaxErrors.fenced().userMessage
                        )
                    )
                    continue
                }

                when (val validation = ToolRegistry.validate(proposal)) {
                    is MaxResult.Failure -> {
                        outcomes.add(
                            ActionOutcomeItem(
                                proposalId = proposal.proposalId,
                                toolName = proposal.toolName,
                                summary = proposal.title.ifBlank { proposal.toolName },
                                status = ActionOutcomeStatus.FAILED,
                                errorDetail = validation.error.userMessage
                            )
                        )
                        continue
                    }
                    is MaxResult.Success -> Unit
                }

                val outcome = runSingleProposal(proposal)
                outcomes.add(outcome)
            }

            val succeededCount = outcomes.count { it.status == ActionOutcomeStatus.SUCCEEDED }
            val failedCount = outcomes.count { it.status == ActionOutcomeStatus.FAILED }
            val headline = when {
                succeededCount == outcomes.size -> "Completed $succeededCount action${if (succeededCount == 1) "" else "s"}."
                succeededCount > 0 && failedCount > 0 -> "$succeededCount succeeded, $failedCount could not be applied."
                succeededCount > 0 -> "$succeededCount completed; remaining stopped."
                else -> "No actions were applied."
            }
            MaxResult.Success(BatchExecutionResult(batchId, headline, outcomes))
        }
    }

    suspend fun findOpenTaskByQuery(query: String): TaskEntity? = withContext(Dispatchers.IO) {
        val clean = query.trim().lowercase()
        val open = db.taskDao().getAllNonDeleted().filter { it.status != "DONE" && it.status != "ARCHIVED" }
        if (clean.isBlank()) return@withContext open.firstOrNull()
        open.firstOrNull { it.title.equals(clean, ignoreCase = true) }
            ?: open.firstOrNull { it.title.contains(clean, ignoreCase = true) || clean.contains(it.title.lowercase()) }
            ?: run {
                val qTokens = normalizeTokens(clean)
                open.maxByOrNull { candidate ->
                    val cTokens = normalizeTokens(candidate.title)
                    if (cTokens.isEmpty() || qTokens.isEmpty()) 0 else qTokens.intersect(cTokens).size
                }?.takeIf { candidate ->
                    normalizeTokens(candidate.title).intersect(qTokens).isNotEmpty()
                }
            }
    }

    suspend fun findActiveReminderByQuery(query: String): ReminderEntity? = withContext(Dispatchers.IO) {
        val clean = query.trim().lowercase()
        val active = db.reminderDao().getAllNonDeleted()
            .filter { it.state == "SCHEDULED" || it.state == "SNOOZED" || it.state == "MISSED" }
            .sortedBy { it.triggerAtUtc }
        if (clean.isBlank()) return@withContext active.firstOrNull()
        active.firstOrNull { it.title.equals(clean, ignoreCase = true) }
            ?: active.firstOrNull { it.title.contains(clean, ignoreCase = true) || clean.contains(it.title.lowercase()) }
            ?: run {
                val qTokens = normalizeTokens(clean)
                active.maxByOrNull { candidate ->
                    val cTokens = normalizeTokens(candidate.title)
                    if (cTokens.isEmpty() || qTokens.isEmpty()) 0 else qTokens.intersect(cTokens).size
                }?.takeIf { candidate ->
                    normalizeTokens(candidate.title).intersect(qTokens).isNotEmpty()
                }
            }
    }

    suspend fun findUnboughtShoppingByQuery(query: String): ShoppingItemEntity? = withContext(Dispatchers.IO) {
        val clean = query.trim().lowercase()
        val unbought = db.shoppingDao().getAllNonDeleted().filter { !it.bought }
        if (clean.isBlank()) return@withContext unbought.firstOrNull()
        unbought.firstOrNull { it.name.equals(clean, ignoreCase = true) }
            ?: unbought.firstOrNull { it.name.contains(clean, ignoreCase = true) || clean.contains(it.name.lowercase()) }
            ?: run {
                val qTokens = normalizeTokens(clean)
                unbought.maxByOrNull { candidate ->
                    val cTokens = normalizeTokens(candidate.name)
                    if (cTokens.isEmpty() || qTokens.isEmpty()) 0 else qTokens.intersect(cTokens).size
                }?.takeIf { candidate ->
                    normalizeTokens(candidate.name).intersect(qTokens).isNotEmpty()
                }
            }
    }

    private suspend fun runSingleProposal(proposal: ProposedAction): ActionOutcomeItem {
        return try {
            when (proposal.toolName) {
                ToolRegistry.CAPTURE_TASK -> {
                    val openCount = countOpenTasks()
                    if (openCount >= MAX_ACTIVE_TASKS) {
                        ActionOutcomeItem(
                            proposal.proposalId,
                            proposal.toolName,
                            "Task limit reached ($MAX_ACTIVE_TASKS/$MAX_ACTIVE_TASKS)",
                            ActionOutcomeStatus.FAILED,
                            errorDetail = "You can have up to $MAX_ACTIVE_TASKS active tasks. Complete or delete an open task first."
                        )
                    } else {
                        val (_, receipt) = createTask(
                            title = proposal.title,
                            description = proposal.detail,
                            priority = proposal.priority,
                            category = proposal.category,
                            dueAtUtc = proposal.triggerAtUtc,
                            followUpTarget = proposal.followUpTarget,
                            source = "voice"
                        )
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, receipt.summary, ActionOutcomeStatus.SUCCEEDED, receipt.operationId, true)
                    }
                }

                ToolRegistry.COMPLETE_TASK -> {
                    val target = if (proposal.targetExistingId != null) {
                        db.taskDao().getById(proposal.targetExistingId)
                    } else {
                        findOpenTaskByQuery(proposal.title)
                    }
                    if (target == null) {
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Task not found: ${proposal.title}", ActionOutcomeStatus.FAILED, errorDetail = "No matching open task found.")
                    } else if (target.status == "DONE") {
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Task already completed: ${target.title}", ActionOutcomeStatus.SUCCEEDED)
                    } else {
                        val receipt = toggleTaskDone(target.id)
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, receipt?.summary ?: "Task completed: ${target.title}", ActionOutcomeStatus.SUCCEEDED, receipt?.operationId, true)
                    }
                }

                ToolRegistry.DELETE_TASK -> {
                    val target = if (proposal.targetExistingId != null) {
                        db.taskDao().getById(proposal.targetExistingId)
                    } else {
                        findOpenTaskByQuery(proposal.title)
                            ?: db.taskDao().getAllNonDeleted().firstOrNull { it.title.contains(proposal.title, ignoreCase = true) }
                    }
                    if (target == null) {
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Task not found: ${proposal.title}", ActionOutcomeStatus.FAILED, errorDetail = "No matching task found to delete.")
                    } else {
                        val receipt = softDeleteTask(target.id)
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, receipt?.summary ?: "Deleted task: ${target.title}", ActionOutcomeStatus.SUCCEEDED, receipt?.operationId, true)
                    }
                }

                ToolRegistry.CAPTURE_REMINDER -> {
                    val activeRemCount = countActiveReminders()
                    if (activeRemCount >= MAX_ACTIVE_REMINDERS) {
                        ActionOutcomeItem(
                            proposal.proposalId,
                            proposal.toolName,
                            "Reminder limit reached ($MAX_ACTIVE_REMINDERS/$MAX_ACTIVE_REMINDERS)",
                            ActionOutcomeStatus.FAILED,
                            errorDetail = "You can have up to $MAX_ACTIVE_REMINDERS active reminders. Complete or delete an active reminder first."
                        )
                    } else {
                        val trigger = proposal.triggerAtUtc ?: (System.currentTimeMillis() + 60 * 60_000L)
                        val (_, receipt) = createReminder(
                            title = proposal.title,
                            triggerAtUtc = trigger,
                            recurrenceFreq = proposal.recurrenceFreq,
                            recurrenceInterval = proposal.recurrenceInterval,
                            priority = if (proposal.priority == "URGENT") "URGENT" else "NORMAL"
                        )
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, receipt.summary, ActionOutcomeStatus.SUCCEEDED, receipt.operationId, true)
                    }
                }

                ToolRegistry.UPDATE_REMINDER -> {
                    val target = if (proposal.targetExistingId != null) {
                        db.reminderDao().getById(proposal.targetExistingId)
                    } else {
                        findActiveReminderByQuery(proposal.title)
                            ?: db.reminderDao().getAllNonDeleted()
                                .filter { it.state == "SCHEDULED" || it.state == "SNOOZED" || it.state == "MISSED" }
                                .maxByOrNull { it.updatedAtUtc }
                    }
                    if (target == null) {
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, "No active reminder to update", ActionOutcomeStatus.FAILED, errorDetail = "Could not find a recent reminder to modify.")
                    } else {
                        val result = updateReminder(
                            reminderId = target.id,
                            newTitle = proposal.title.takeIf { it.isNotBlank() },
                            newTriggerAtUtc = proposal.triggerAtUtc,
                            newRecurrenceFreq = proposal.recurrenceFreq.takeIf { it != "NONE" },
                            newRecurrenceInterval = proposal.recurrenceInterval.takeIf { it > 0 }
                        )
                        val receipt = result?.second
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, receipt?.summary ?: "Reminder updated", ActionOutcomeStatus.SUCCEEDED, receipt?.operationId, true)
                    }
                }

                ToolRegistry.COMPLETE_REMINDER -> {
                    val target = if (proposal.targetExistingId != null) {
                        db.reminderDao().getById(proposal.targetExistingId)
                    } else {
                        findActiveReminderByQuery(proposal.title)
                    }
                    if (target == null) {
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Reminder not found: ${proposal.title}", ActionOutcomeStatus.FAILED, errorDetail = "No active reminder matched.")
                    } else {
                        val receipt = markReminderDone(target.id)
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, receipt?.summary ?: "Reminder completed: ${target.title}", ActionOutcomeStatus.SUCCEEDED, receipt?.operationId, true)
                    }
                }

                ToolRegistry.SNOOZE_REMINDER -> {
                    val target = if (proposal.targetExistingId != null) {
                        db.reminderDao().getById(proposal.targetExistingId)
                    } else {
                        findActiveReminderByQuery(proposal.title)
                    }
                    if (target == null) {
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Reminder not found: ${proposal.title}", ActionOutcomeStatus.FAILED, errorDetail = "No active reminder matched to snooze.")
                    } else {
                        val mins = (proposal.durationMinutes ?: 15).coerceIn(1, 1440)
                        val receipt = snoozeReminder(target.id, mins)
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, receipt?.summary ?: "Snoozed ${target.title} by ${mins}m", ActionOutcomeStatus.SUCCEEDED, receipt?.operationId, true)
                    }
                }

                ToolRegistry.DELETE_REMINDER -> {
                    val target = if (proposal.targetExistingId != null) {
                        db.reminderDao().getById(proposal.targetExistingId)
                    } else {
                        findActiveReminderByQuery(proposal.title)
                            ?: db.reminderDao().getAllNonDeleted().firstOrNull { it.title.contains(proposal.title, ignoreCase = true) }
                    }
                    if (target == null) {
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Reminder not found: ${proposal.title}", ActionOutcomeStatus.FAILED, errorDetail = "No matching reminder found to delete.")
                    } else {
                        val receipt = softDeleteReminder(target.id)
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, receipt?.summary ?: "Deleted reminder: ${target.title}", ActionOutcomeStatus.SUCCEEDED, receipt?.operationId, true)
                    }
                }

                ToolRegistry.CAPTURE_NOTE -> {
                    val (_, receipt) = createNote(
                        title = proposal.title,
                        body = proposal.detail.ifBlank { proposal.title },
                        tagsCsv = proposal.category,
                        source = "voice"
                    )
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, receipt.summary, ActionOutcomeStatus.SUCCEEDED, receipt.operationId, true)
                }

                ToolRegistry.CAPTURE_IDEA -> {
                    val duplicate = findPotentialDuplicateIdea(proposal.title)
                    val (_, receipt) = createIdea(
                        title = proposal.title,
                        description = proposal.detail,
                        module = proposal.category,
                        priority = if (proposal.priority == "HIGH" || proposal.priority == "URGENT") "HIGH" else "NORMAL",
                        linkedDuplicateId = duplicate?.id,
                        source = "voice"
                    )
                    val noteSuffix = if (duplicate != null) " (linked near-duplicate: ${duplicate.title})" else ""
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, receipt.summary + noteSuffix, ActionOutcomeStatus.SUCCEEDED, receipt.operationId, true)
                }

                ToolRegistry.CAPTURE_SHOPPING_ITEM -> {
                    val (_, receipt) = addShoppingItem(
                        name = proposal.title,
                        quantity = proposal.quantity,
                        category = proposal.category
                    )
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, receipt.summary, ActionOutcomeStatus.SUCCEEDED, receipt.operationId, true)
                }

                ToolRegistry.COMPLETE_SHOPPING_ITEM -> {
                    val target = if (proposal.targetExistingId != null) {
                        db.shoppingDao().getById(proposal.targetExistingId)
                    } else {
                        findUnboughtShoppingByQuery(proposal.title)
                    }
                    if (target == null) {
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Shopping item not found: ${proposal.title}", ActionOutcomeStatus.FAILED, errorDetail = "No matching unbought shopping item.")
                    } else {
                        if (!target.bought) toggleShoppingBought(target.id)
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Marked bought: ${target.name}", ActionOutcomeStatus.SUCCEEDED)
                    }
                }

                ToolRegistry.RECORD_EXPENSE -> {
                    val amount = proposal.amountInr ?: 0.0
                    val (_, receipt) = addExpense(
                        amountInr = amount,
                        category = proposal.category,
                        merchant = proposal.merchant,
                        note = proposal.detail.ifBlank { proposal.title }
                    )
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, receipt.summary, ActionOutcomeStatus.SUCCEEDED, receipt.operationId, true)
                }

                ToolRegistry.UPDATE_EXPENSE -> {
                    val target = if (proposal.targetExistingId != null) {
                        db.expenseDao().getById(proposal.targetExistingId)
                    } else {
                        db.expenseDao().getAllNonDeleted().maxByOrNull { it.updatedAtUtc }
                    }
                    if (target == null || proposal.amountInr == null) {
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, "No recent expense to update", ActionOutcomeStatus.FAILED, errorDetail = "Missing target expense or amount.")
                    } else {
                        val res = updateExpense(target.id, proposal.amountInr, proposal.category, proposal.merchant, proposal.detail)
                        val receipt = res?.second
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, receipt?.summary ?: "Expense updated", ActionOutcomeStatus.SUCCEEDED, receipt?.operationId, true)
                    }
                }

                ToolRegistry.UNDO_OPERATION -> {
                    val latest = getLatestReversibleReceipt()
                    if (latest == null) {
                        ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Nothing left to undo", ActionOutcomeStatus.FAILED, errorDetail = "No recent reversible action found.")
                    } else {
                        when (val undoRes = undoOperationInternal(latest.operationId)) {
                            is MaxResult.Success -> ActionOutcomeItem(proposal.proposalId, proposal.toolName, undoRes.data, ActionOutcomeStatus.SUCCEEDED)
                            is MaxResult.Failure -> ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Undo failed", ActionOutcomeStatus.FAILED, errorDetail = undoRes.error.userMessage)
                        }
                    }
                }

                ToolRegistry.START_FOCUS_SESSION -> {
                    val mins = proposal.durationMinutes ?: 25
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Focus timer ready: ${proposal.title.ifBlank { "Deep Focus" }} ($mins min)", ActionOutcomeStatus.SUCCEEDED)
                }

                ToolRegistry.STOP_FOCUS_SESSION -> {
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Stopped active focus timer", ActionOutcomeStatus.SUCCEEDED)
                }

                ToolRegistry.SEARCH_CONTACT_DIAL -> {
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Searching contacts for \"${proposal.contactQuery.orEmpty()}\"", ActionOutcomeStatus.SUCCEEDED)
                }

                ToolRegistry.SEARCH_SAVED_ITEMS -> {
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Opened Vault search for \"${proposal.detail.ifBlank { proposal.title }}\"", ActionOutcomeStatus.SUCCEEDED)
                }

                ToolRegistry.DAILY_OVERVIEW -> {
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Opened Daily Overview", ActionOutcomeStatus.SUCCEEDED)
                }

                ToolRegistry.SEND_DAILY_DIGEST -> {
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Compiled & sent Daily Digest", ActionOutcomeStatus.SUCCEEDED)
                }

                ToolRegistry.WEB_SEARCH -> {
                    val query = proposal.detail.ifBlank { proposal.title }
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Searching web for \"$query\"", ActionOutcomeStatus.SUCCEEDED)
                }

                ToolRegistry.GENERATE_IMAGE -> {
                    val prompt = proposal.detail.ifBlank { proposal.title }
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Generating image: \"$prompt\"", ActionOutcomeStatus.SUCCEEDED)
                }

                ToolRegistry.NAVIGATE_SCREEN -> {
                    val target = proposal.title.ifBlank { proposal.detail }
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Opening $target", ActionOutcomeStatus.SUCCEEDED)
                }

                ToolRegistry.BREAK_DOWN_TASK -> {
                    ActionOutcomeItem(proposal.proposalId, proposal.toolName, "Prepared breakdown for \"${proposal.title}\"", ActionOutcomeStatus.SUCCEEDED)
                }

                else -> ActionOutcomeItem(
                    proposal.proposalId,
                    proposal.toolName,
                    "Blocked unregistered tool",
                    ActionOutcomeStatus.FAILED,
                    errorDetail = MaxErrors.unregisteredTool(proposal.toolName).userMessage
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            ActionOutcomeItem(
                proposalId = proposal.proposalId,
                toolName = proposal.toolName,
                summary = "Failed: ${proposal.title.ifBlank { proposal.toolName }}",
                status = ActionOutcomeStatus.FAILED,
                errorDetail = e.localizedMessage ?: "Unexpected local error"
            )
        }
    }

    private suspend fun getLatestReversibleReceipt(): ActionReceiptEntity? = withContext(Dispatchers.IO) {
        db.actionReceiptDao().getLatestReversible()
    }

    suspend fun undoOperation(operationId: String): MaxResult<String> {
        return governor.execute("Undoing action", ExecutionKind.USER_COMMAND) { _, _ ->
            undoOperationInternal(operationId)
        }
    }

    private suspend fun undoOperationInternal(operationId: String): MaxResult<String> = withContext(Dispatchers.IO) {
        val receipt = db.actionReceiptDao().getById(operationId)
            ?: return@withContext MaxResult.Failure(MaxErrors.dataFailure("Action receipt not found."))
        if (!receipt.reversible || receipt.status == "UNDONE") {
            return@withContext MaxResult.Failure(MaxErrors.validationFailed("This action has already been undone or cannot be reversed."))
        }
        val snapshot = receipt.undoSnapshotJson
            ?: return@withContext MaxResult.Failure(MaxErrors.validationFailed("No undo snapshot recorded for this action."))
        val entityId = receipt.targetEntityId
            ?: return@withContext MaxResult.Failure(MaxErrors.dataFailure("Target record ID missing."))

        val now = System.currentTimeMillis()
        when (receipt.targetEntityType) {
            "TASK" -> {
                if (snapshot == SNAPSHOT_CREATED) {
                    db.taskDao().getById(entityId)?.let {
                        db.taskDao().upsert(it.copy(deleted = true, updatedAtUtc = now))
                        db.taskTagDao().clearCrossRefsForTask(entityId)
                        enqueueOutbox("TASK", entityId, "DELETE")
                    }
                } else {
                    val restored = jsonToTask(snapshot).copy(updatedAtUtc = now)
                    db.taskDao().upsert(restored)
                    ensureCategoryExistsInternal(restored.category)
                    syncTaskTagsInternal(restored.id, restored.parsedTags())
                    enqueueOutbox("TASK", entityId, "UPSERT")
                }
            }
            "REMINDER" -> {
                if (snapshot == SNAPSHOT_CREATED) {
                    db.reminderDao().getById(entityId)?.let {
                        ReminderScheduler.cancel(context, it)
                        db.reminderDao().upsert(it.copy(deleted = true, state = "CANCELLED", updatedAtUtc = now))
                        enqueueOutbox("REMINDER", entityId, "DELETE")
                    }
                } else {
                    val restored = jsonToReminder(snapshot).copy(updatedAtUtc = now)
                    db.reminderDao().upsert(restored)
                    if (!restored.deleted && (restored.state == "SCHEDULED" || restored.state == "SNOOZED")) {
                        ReminderScheduler.schedule(context, restored)
                    } else {
                        ReminderScheduler.cancel(context, restored)
                    }
                    enqueueOutbox("REMINDER", entityId, "UPSERT")
                }
            }
            "NOTE" -> {
                if (snapshot == SNAPSHOT_CREATED) {
                    db.noteDao().getById(entityId)?.let {
                        db.noteDao().upsert(it.copy(deleted = true, updatedAtUtc = now))
                        enqueueOutbox("NOTE", entityId, "DELETE")
                    }
                } else {
                    db.noteDao().upsert(jsonToNote(snapshot).copy(updatedAtUtc = now))
                    enqueueOutbox("NOTE", entityId, "UPSERT")
                }
            }
            "IDEA" -> {
                if (snapshot == SNAPSHOT_CREATED) {
                    db.ideaDao().getById(entityId)?.let {
                        db.ideaDao().upsert(it.copy(deleted = true, updatedAtUtc = now))
                        enqueueOutbox("IDEA", entityId, "DELETE")
                    }
                } else {
                    db.ideaDao().upsert(jsonToIdea(snapshot).copy(updatedAtUtc = now))
                    enqueueOutbox("IDEA", entityId, "UPSERT")
                }
            }
            "SHOPPING" -> {
                if (snapshot == SNAPSHOT_CREATED) {
                    db.shoppingDao().getById(entityId)?.let {
                        db.shoppingDao().upsert(it.copy(deleted = true, updatedAtUtc = now))
                        enqueueOutbox("SHOPPING", entityId, "DELETE")
                    }
                } else {
                    db.shoppingDao().upsert(jsonToShopping(snapshot).copy(updatedAtUtc = now))
                    enqueueOutbox("SHOPPING", entityId, "UPSERT")
                }
            }
            "EXPENSE" -> {
                if (snapshot == SNAPSHOT_CREATED) {
                    db.expenseDao().getById(entityId)?.let {
                        db.expenseDao().upsert(it.copy(deleted = true, updatedAtUtc = now))
                        enqueueOutbox("EXPENSE", entityId, "DELETE")
                    }
                } else {
                    db.expenseDao().upsert(jsonToExpense(snapshot).copy(updatedAtUtc = now))
                    enqueueOutbox("EXPENSE", entityId, "UPSERT")
                }
            }
            "MEMORY" -> {
                if (snapshot == SNAPSHOT_CREATED) {
                    db.userMemoryDao().getById(entityId)?.let {
                        db.userMemoryDao().upsert(it.copy(deleted = true, updatedAtUtc = now))
                        enqueueOutbox("MEMORY", entityId, "DELETE")
                    }
                } else {
                    db.userMemoryDao().upsert(jsonToMemory(snapshot).copy(updatedAtUtc = now))
                    enqueueOutbox("MEMORY", entityId, "UPSERT")
                }
            }
            else -> return@withContext MaxResult.Failure(MaxErrors.validationFailed("Undo is not supported for ${receipt.targetEntityType}."))
        }

        db.actionReceiptDao().upsert(receipt.copy(status = "UNDONE", reversible = false))
        MaxResult.Success("Undid: ${receipt.summary}")
    }
    // endregion

    // region Cloud Sync (Opt-in Google Sign-In)
    suspend fun syncWithCloudIfSignedIn(): MaxResult<String> {
        val uid = Firebase.auth.currentUser?.uid
            ?: return MaxResult.Failure(MaxErrors.validationFailed("Sign in with Google to enable cloud backup."))
        if (!capabilities.isOnline()) {
            return MaxResult.Failure(MaxErrors.dataFailure("You are offline. Changes are safely queued locally."))
        }

        return governor.execute("Syncing cloud backup", ExecutionKind.SYSTEM_JOB) { signal, _ ->
            withContext(Dispatchers.IO) {
                val profileRes = cloudSync.ensureUserProfile()
                if (profileRes.isFailure) {
                    return@withContext MaxResult.Failure(
                        MaxErrors.dataFailure("Could not initialize cloud profile.", profileRes.exceptionOrNull()?.localizedMessage)
                    )
                }

                // 1. Push pending outbox items
                val outbox = db.governanceDao().getPendingOutbox()
                var pushed = 0
                for (item in outbox) {
                    if (signal.isInterrupted) return@withContext MaxResult.Failure(MaxErrors.interrupted("SYNC_PREEMPTED"))
                    val res = when (item.entityType) {
                        "TASK" -> db.taskDao().getById(item.entityId)?.let { cloudSync.pushTask(it) }
                        "REMINDER" -> db.reminderDao().getById(item.entityId)?.let { cloudSync.pushReminder(it) }
                        "NOTE" -> db.noteDao().getById(item.entityId)?.let { cloudSync.pushNote(it) }
                        "IDEA" -> db.ideaDao().getById(item.entityId)?.let { cloudSync.pushIdea(it) }
                        "SHOPPING" -> db.shoppingDao().getById(item.entityId)?.let { cloudSync.pushShoppingItem(it) }
                        "EXPENSE" -> db.expenseDao().getById(item.entityId)?.let { cloudSync.pushExpense(it) }
                        "CONVERSATION" -> db.conversationDao().getById(item.entityId)?.let { cloudSync.pushConversationTurn(it) }
                        "MEMORY" -> db.userMemoryDao().getById(item.entityId)?.let { cloudSync.pushUserMemory(it) }
                        else -> Result.success(Unit)
                    }
                    if (res == null || res.isSuccess) {
                        db.governanceDao().markSynced(item.operationId)
                        pushed++
                    }
                }

                // 2. Migrate any guest-owned records on first sign-in
                db.taskDao().getAllNonDeleted().filter { it.ownerUserId == "guest" }.forEach {
                    val claimed = it.copy(ownerUserId = uid)
                    db.taskDao().upsert(claimed)
                    if (cloudSync.pushTask(claimed).isSuccess) pushed++
                }
                db.reminderDao().getAllNonDeleted().filter { it.ownerUserId == "guest" }.forEach {
                    val claimed = it.copy(ownerUserId = uid)
                    db.reminderDao().upsert(claimed)
                    if (cloudSync.pushReminder(claimed).isSuccess) pushed++
                }
                db.noteDao().getAllNonDeleted().filter { it.ownerUserId == "guest" }.forEach {
                    val claimed = it.copy(ownerUserId = uid)
                    db.noteDao().upsert(claimed)
                    if (cloudSync.pushNote(claimed).isSuccess) pushed++
                }
                db.ideaDao().getAllNonDeleted().filter { it.ownerUserId == "guest" }.forEach {
                    val claimed = it.copy(ownerUserId = uid)
                    db.ideaDao().upsert(claimed)
                    if (cloudSync.pushIdea(claimed).isSuccess) pushed++
                }
                db.shoppingDao().getAllNonDeleted().filter { it.ownerUserId == "guest" }.forEach {
                    val claimed = it.copy(ownerUserId = uid)
                    db.shoppingDao().upsert(claimed)
                    if (cloudSync.pushShoppingItem(claimed).isSuccess) pushed++
                }
                db.expenseDao().getAllNonDeleted().filter { it.ownerUserId == "guest" }.forEach {
                    val claimed = it.copy(ownerUserId = uid)
                    db.expenseDao().upsert(claimed)
                    if (cloudSync.pushExpense(claimed).isSuccess) pushed++
                }
                db.conversationDao().getAllNonDeleted().filter { it.ownerUserId == "guest" }.forEach {
                    val claimed = it.copy(ownerUserId = uid)
                    db.conversationDao().upsert(claimed)
                    if (cloudSync.pushConversationTurn(claimed).isSuccess) pushed++
                }
                db.userMemoryDao().getAllNonDeleted().filter { it.ownerUserId == "guest" }.forEach {
                    val claimed = it.copy(ownerUserId = uid)
                    db.userMemoryDao().upsert(claimed)
                    if (cloudSync.pushUserMemory(claimed).isSuccess) pushed++
                }

                // 3. Pull remote records and merge into Room
                val pullRes = cloudSync.pullAllUserRecords()
                if (pullRes.isFailure) {
                    return@withContext MaxResult.Failure(
                        MaxErrors.dataFailure("Uploaded $pushed item(s), but pull failed.", pullRes.exceptionOrNull()?.localizedMessage)
                    )
                }
                val bundle = pullRes.getOrThrow()
                var merged = 0
                bundle.tasks.forEach { remote ->
                    val local = db.taskDao().getById(remote.id)
                    if (local == null || remote.updatedAtUtc > local.updatedAtUtc) {
                        val mergedTask = remote.copy(
                            tagsCsv = remote.tagsCsv.ifBlank { local?.tagsCsv.orEmpty() },
                            completedAtUtc = when {
                                remote.status != "DONE" -> null
                                remote.completedAtUtc != null -> remote.completedAtUtc
                                local?.completedAtUtc != null -> local.completedAtUtc
                                else -> remote.updatedAtUtc
                            }
                        )
                        db.taskDao().upsert(mergedTask)
                        ensureCategoryExistsInternal(mergedTask.category)
                        if (mergedTask.tagsCsv.isNotBlank()) {
                            syncTaskTagsInternal(mergedTask.id, mergedTask.parsedTags())
                        }
                        merged++
                    }
                }
                bundle.reminders.forEach { remote ->
                    val local = db.reminderDao().getById(remote.id)
                    if (local == null || remote.updatedAtUtc > local.updatedAtUtc) {
                        db.reminderDao().upsert(remote)
                        merged++
                    }
                }
                bundle.notes.forEach { remote ->
                    val local = db.noteDao().getById(remote.id)
                    if (local == null || remote.updatedAtUtc > local.updatedAtUtc) {
                        db.noteDao().upsert(remote)
                        merged++
                    }
                }
                bundle.ideas.forEach { remote ->
                    val local = db.ideaDao().getById(remote.id)
                    if (local == null || remote.updatedAtUtc > local.updatedAtUtc) {
                        db.ideaDao().upsert(remote)
                        merged++
                    }
                }
                bundle.shopping.forEach { remote ->
                    val local = db.shoppingDao().getById(remote.id)
                    if (local == null || remote.updatedAtUtc > local.updatedAtUtc) {
                        db.shoppingDao().upsert(remote)
                        merged++
                    }
                }
                bundle.expenses.forEach { remote ->
                    val local = db.expenseDao().getById(remote.id)
                    if (local == null || remote.updatedAtUtc > local.updatedAtUtc) {
                        db.expenseDao().upsert(remote)
                        merged++
                    }
                }
                bundle.conversations.forEach { remote ->
                    val local = db.conversationDao().getById(remote.id)
                    if (local == null || remote.updatedAtUtc > local.updatedAtUtc) {
                        db.conversationDao().upsert(remote)
                        merged++
                    }
                }
                bundle.memories.forEach { remote ->
                    val local = db.userMemoryDao().getById(remote.id)
                    if (local == null || remote.updatedAtUtc > local.updatedAtUtc) {
                        db.userMemoryDao().upsert(remote)
                        merged++
                    }
                }

                reconcileAllReminders()
                MaxResult.Success("Cloud sync complete ($pushed uploaded, $merged synced).")
            }
        }
    }
    // endregion

    // region Export & Wipe
    suspend fun exportAllDataAsJson(): String = withContext(Dispatchers.IO) {
        ensureDefaultCategories()
        val root = JSONObject()
        root.put("exportedAtUtc", System.currentTimeMillis())
        root.put("app", "MAX Personal AI Command Center")
        root.put("tasks", JSONArray(db.taskDao().getAllNonDeleted().map { JSONObject(taskToJson(it)) }))
        root.put("taskCategories", JSONArray(db.taskCategoryDao().getAllCategories().map {
            JSONObject().apply {
                put("id", it.id)
                put("name", it.name)
                put("colorHex", it.colorHex)
                put("iconKey", it.iconKey)
                put("isDefault", it.isDefault)
                put("sortOrder", it.sortOrder)
            }
        }))
        root.put("reminders", JSONArray(db.reminderDao().getAllNonDeleted().map { JSONObject(reminderToJson(it)) }))
        root.put("notes", JSONArray(db.noteDao().getAllNonDeleted().map { JSONObject(noteToJson(it)) }))
        root.put("ideas", JSONArray(db.ideaDao().getAllNonDeleted().map { JSONObject(ideaToJson(it)) }))
        root.put("shopping", JSONArray(db.shoppingDao().getAllNonDeleted().map { JSONObject(shoppingToJson(it)) }))
        root.put("expenses", JSONArray(db.expenseDao().getAllNonDeleted().map { JSONObject(expenseToJson(it)) }))
        root.put("focusSessions", JSONArray(db.focusDao().getAllSessions().map {
            JSONObject().apply {
                put("id", it.id)
                put("label", it.label)
                put("plannedMinutes", it.plannedMinutes)
                put("completedMinutes", it.completedMinutes)
                put("status", it.status)
                put("startedAtUtc", it.startedAtUtc)
                put("endedAtUtc", it.endedAtUtc)
            }
        }))
        root.put("memories", JSONArray(db.userMemoryDao().getAllNonDeleted().map { JSONObject(memoryToJson(it)) }))
        root.put("conversations", JSONArray(db.conversationDao().getAllNonDeleted().map {
            JSONObject().apply {
                put("id", it.id)
                put("sessionId", it.sessionId)
                put("speaker", it.speaker)
                put("text", it.text)
                put("source", it.source)
                put("createdAtUtc", it.createdAtUtc)
            }
        }))
        root.put("vocabulary", JSONArray(db.vocabularyDao().getAll().map {
            JSONObject().apply {
                put("alias", it.alias)
                put("canonicalValue", it.canonicalValue)
                put("category", it.category)
            }
        }))
        root.toString(2)
    }

    suspend fun wipeAllLocalData() = withContext(Dispatchers.IO) {
        db.reminderDao().getAllNonDeleted().forEach { ReminderScheduler.cancel(context, it) }
        db.taskTagDao().clearAllCrossRefs()
        db.taskTagDao().clearAllTags()
        db.taskCategoryDao().clearCustomCategories()
        db.taskDao().clearAll()
        db.reminderDao().clearAll()
        db.noteDao().clearAll()
        db.ideaDao().clearAll()
        db.vocabularyDao().clearAll()
        db.shoppingDao().clearAll()
        db.expenseDao().clearAll()
        db.focusDao().clearAll()
        db.conversationDao().clearAll()
        db.userMemoryDao().clearAll()
        db.actionReceiptDao().clearAll()
        db.governanceDao().clearOutbox()
        ensureDefaultCategories()
    }
    // endregion

    // region Private Helpers & Serialization
    private suspend fun enqueueOutbox(entityType: String, entityId: String, operation: String) {
        db.governanceDao().enqueueOutbox(
            SyncOutboxEntity(entityType = entityType, entityId = entityId, operation = operation)
        )
    }

    private suspend fun recordReceipt(
        toolName: String,
        entityType: String,
        entityId: String?,
        summary: String,
        reversible: Boolean,
        undoSnapshotJson: String? = null
    ): ActionReceiptEntity {
        val receipt = ActionReceiptEntity(
            toolName = toolName,
            targetEntityType = entityType,
            targetEntityId = entityId,
            summary = summary,
            status = "SUCCEEDED",
            reversible = reversible,
            undoSnapshotJson = undoSnapshotJson
        )
        db.actionReceiptDao().upsert(receipt)
        return receipt
    }

    private fun normalizeTokens(text: String): Set<String> =
        text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 3 }
            .toSet()

    private fun taskToJson(t: TaskEntity): String = JSONObject().apply {
        put("id", t.id)
        put("ownerUserId", t.ownerUserId)
        put("title", t.title)
        put("description", t.description)
        put("status", t.status)
        put("priority", t.priority)
        put("dueAtUtc", t.dueAtUtc ?: JSONObject.NULL)
        put("category", t.category)
        put("tagsCsv", t.tagsCsv)
        put("completedAtUtc", t.completedAtUtc ?: JSONObject.NULL)
        put("topThree", t.topThree)
        put("followUpTarget", t.followUpTarget ?: JSONObject.NULL)
        put("source", t.source)
        put("deleted", t.deleted)
        put("createdAtUtc", t.createdAtUtc)
        put("updatedAtUtc", t.updatedAtUtc)
    }.toString()

    private fun jsonToTask(raw: String): TaskEntity {
        val o = JSONObject(raw)
        return TaskEntity(
            id = o.getString("id"),
            ownerUserId = o.optString("ownerUserId", "guest"),
            title = o.getString("title"),
            description = o.optString("description", ""),
            status = o.optString("status", "OPEN"),
            priority = o.optString("priority", "NORMAL"),
            dueAtUtc = if (o.isNull("dueAtUtc")) null else o.optLong("dueAtUtc"),
            category = o.optString("category", "General"),
            tagsCsv = o.optString("tagsCsv", ""),
            completedAtUtc = if (o.isNull("completedAtUtc")) null else o.optLong("completedAtUtc"),
            topThree = o.optBoolean("topThree", false),
            followUpTarget = if (o.isNull("followUpTarget")) null else o.optString("followUpTarget"),
            source = o.optString("source", "manual"),
            deleted = o.optBoolean("deleted", false),
            createdAtUtc = o.optLong("createdAtUtc", System.currentTimeMillis()),
            updatedAtUtc = o.optLong("updatedAtUtc", System.currentTimeMillis())
        )
    }

    private fun reminderToJson(r: ReminderEntity): String = JSONObject().apply {
        put("id", r.id)
        put("ownerUserId", r.ownerUserId)
        put("title", r.title)
        put("triggerAtUtc", r.triggerAtUtc)
        put("timezoneId", r.timezoneId)
        put("state", r.state)
        put("recurrenceFreq", r.recurrenceFreq)
        put("recurrenceInterval", r.recurrenceInterval)
        put("priority", r.priority)
        put("linkedTaskId", r.linkedTaskId ?: JSONObject.NULL)
        put("notificationRequestCode", r.notificationRequestCode)
        put("deleted", r.deleted)
        put("createdAtUtc", r.createdAtUtc)
        put("updatedAtUtc", r.updatedAtUtc)
    }.toString()

    private fun jsonToReminder(raw: String): ReminderEntity {
        val o = JSONObject(raw)
        return ReminderEntity(
            id = o.getString("id"),
            ownerUserId = o.optString("ownerUserId", "guest"),
            title = o.getString("title"),
            triggerAtUtc = o.optLong("triggerAtUtc", System.currentTimeMillis()),
            timezoneId = o.optString("timezoneId", TimeZone.getDefault().id),
            state = o.optString("state", "SCHEDULED"),
            recurrenceFreq = o.optString("recurrenceFreq", "NONE"),
            recurrenceInterval = o.optInt("recurrenceInterval", 0),
            priority = o.optString("priority", "NORMAL"),
            linkedTaskId = if (o.isNull("linkedTaskId")) null else o.optString("linkedTaskId"),
            notificationRequestCode = o.optInt("notificationRequestCode", 1001),
            deleted = o.optBoolean("deleted", false),
            createdAtUtc = o.optLong("createdAtUtc", System.currentTimeMillis()),
            updatedAtUtc = o.optLong("updatedAtUtc", System.currentTimeMillis())
        )
    }

    private fun noteToJson(n: NoteEntity): String = JSONObject().apply {
        put("id", n.id)
        put("ownerUserId", n.ownerUserId)
        put("title", n.title)
        put("body", n.body)
        put("tagsCsv", n.tagsCsv)
        put("source", n.source)
        put("deleted", n.deleted)
        put("createdAtUtc", n.createdAtUtc)
        put("updatedAtUtc", n.updatedAtUtc)
    }.toString()

    private fun jsonToNote(raw: String): NoteEntity {
        val o = JSONObject(raw)
        return NoteEntity(
            id = o.getString("id"),
            ownerUserId = o.optString("ownerUserId", "guest"),
            title = o.getString("title"),
            body = o.optString("body", ""),
            tagsCsv = o.optString("tagsCsv", ""),
            source = o.optString("source", "manual"),
            deleted = o.optBoolean("deleted", false),
            createdAtUtc = o.optLong("createdAtUtc", System.currentTimeMillis()),
            updatedAtUtc = o.optLong("updatedAtUtc", System.currentTimeMillis())
        )
    }

    private fun ideaToJson(i: IdeaEntity): String = JSONObject().apply {
        put("id", i.id)
        put("ownerUserId", i.ownerUserId)
        put("title", i.title)
        put("description", i.description)
        put("module", i.module)
        put("category", i.category)
        put("priority", i.priority)
        put("status", i.status)
        put("linkedDuplicateId", i.linkedDuplicateId ?: JSONObject.NULL)
        put("source", i.source)
        put("deleted", i.deleted)
        put("createdAtUtc", i.createdAtUtc)
        put("updatedAtUtc", i.updatedAtUtc)
    }.toString()

    private fun jsonToIdea(raw: String): IdeaEntity {
        val o = JSONObject(raw)
        return IdeaEntity(
            id = o.getString("id"),
            ownerUserId = o.optString("ownerUserId", "guest"),
            title = o.getString("title"),
            description = o.optString("description", ""),
            module = o.optString("module", "General"),
            category = o.optString("category", "Feature"),
            priority = o.optString("priority", "NORMAL"),
            status = o.optString("status", "NEW"),
            linkedDuplicateId = if (o.isNull("linkedDuplicateId")) null else o.optString("linkedDuplicateId"),
            source = o.optString("source", "manual"),
            deleted = o.optBoolean("deleted", false),
            createdAtUtc = o.optLong("createdAtUtc", System.currentTimeMillis()),
            updatedAtUtc = o.optLong("updatedAtUtc", System.currentTimeMillis())
        )
    }

    private fun shoppingToJson(s: ShoppingItemEntity): String = JSONObject().apply {
        put("id", s.id)
        put("ownerUserId", s.ownerUserId)
        put("listName", s.listName)
        put("name", s.name)
        put("quantity", s.quantity)
        put("category", s.category)
        put("bought", s.bought)
        put("deleted", s.deleted)
        put("createdAtUtc", s.createdAtUtc)
        put("updatedAtUtc", s.updatedAtUtc)
    }.toString()

    private fun jsonToShopping(raw: String): ShoppingItemEntity {
        val o = JSONObject(raw)
        return ShoppingItemEntity(
            id = o.getString("id"),
            ownerUserId = o.optString("ownerUserId", "guest"),
            listName = o.optString("listName", "Groceries"),
            name = o.getString("name"),
            quantity = o.optString("quantity", "1"),
            category = o.optString("category", "General"),
            bought = o.optBoolean("bought", false),
            deleted = o.optBoolean("deleted", false),
            createdAtUtc = o.optLong("createdAtUtc", System.currentTimeMillis()),
            updatedAtUtc = o.optLong("updatedAtUtc", System.currentTimeMillis())
        )
    }

    private fun expenseToJson(e: ExpenseEntity): String = JSONObject().apply {
        put("id", e.id)
        put("ownerUserId", e.ownerUserId)
        put("amountMinorUnits", e.amountMinorUnits)
        put("currency", e.currency)
        put("category", e.category)
        put("merchant", e.merchant)
        put("note", e.note)
        put("occurredAtUtc", e.occurredAtUtc)
        put("deleted", e.deleted)
        put("createdAtUtc", e.createdAtUtc)
        put("updatedAtUtc", e.updatedAtUtc)
    }.toString()

    private fun jsonToExpense(raw: String): ExpenseEntity {
        val o = JSONObject(raw)
        return ExpenseEntity(
            id = o.getString("id"),
            ownerUserId = o.optString("ownerUserId", "guest"),
            amountMinorUnits = o.optLong("amountMinorUnits", 0L),
            currency = o.optString("currency", "INR"),
            category = o.optString("category", "General"),
            merchant = o.optString("merchant", ""),
            note = o.optString("note", ""),
            occurredAtUtc = o.optLong("occurredAtUtc", System.currentTimeMillis()),
            deleted = o.optBoolean("deleted", false),
            createdAtUtc = o.optLong("createdAtUtc", System.currentTimeMillis()),
            updatedAtUtc = o.optLong("updatedAtUtc", System.currentTimeMillis())
        )
    }

    private fun memoryToJson(m: UserMemoryEntity): String = JSONObject().apply {
        put("id", m.id)
        put("ownerUserId", m.ownerUserId)
        put("category", m.category)
        put("fact", m.fact)
        put("evidenceSummary", m.evidenceSummary)
        put("confidence", m.confidence)
        put("reinforcementCount", m.reinforcementCount)
        put("pinned", m.pinned)
        put("deleted", m.deleted)
        put("createdAtUtc", m.createdAtUtc)
        put("updatedAtUtc", m.updatedAtUtc)
    }.toString()

    private fun jsonToMemory(raw: String): UserMemoryEntity {
        val o = JSONObject(raw)
        return UserMemoryEntity(
            id = o.getString("id"),
            ownerUserId = o.optString("ownerUserId", "guest"),
            category = o.optString("category", "PREFERENCE"),
            fact = o.getString("fact"),
            evidenceSummary = o.optString("evidenceSummary", ""),
            confidence = o.optDouble("confidence", 0.85),
            reinforcementCount = o.optInt("reinforcementCount", 1),
            pinned = o.optBoolean("pinned", false),
            deleted = o.optBoolean("deleted", false),
            createdAtUtc = o.optLong("createdAtUtc", System.currentTimeMillis()),
            updatedAtUtc = o.optLong("updatedAtUtc", System.currentTimeMillis())
        )
    }
    // endregion
}

fun formatInr(amountMinorUnits: Long): String {
    val rupees = amountMinorUnits / 100.0
    return if (amountMinorUnits % 100L == 0L) {
        "₹${amountMinorUnits / 100L}"
    } else {
        "₹${String.format(Locale.US, "%.2f", rupees)}"
    }
}

private val shortTimeFormatThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault())
}

private val timeOnlyFormatThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
}

private val dateKeyFormatThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
}

private val shortDayMonthFormatThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd MMM", Locale.getDefault())
}

private val weekdayShortMonthFormatThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEE, dd MMM", Locale.getDefault())
}

private val weekdayMonthYearFormatThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault())
}

private val primaryCalendarThreadLocal = object : ThreadLocal<Calendar>() {
    override fun initialValue(): Calendar = Calendar.getInstance()
}

private val secondaryCalendarThreadLocal = object : ThreadLocal<Calendar>() {
    override fun initialValue(): Calendar = Calendar.getInstance()
}

fun formatShortTime(epochMillis: Long): String {
    return shortTimeFormatThreadLocal.get()!!.format(Date(epochMillis))
}

fun formatTimeOnly(epochMillis: Long): String {
    return timeOnlyFormatThreadLocal.get()!!.format(Date(epochMillis))
}

fun formatDateKey(epochMillis: Long): String {
    return dateKeyFormatThreadLocal.get()!!.format(Date(epochMillis))
}

fun formatDateHeader(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val targetCal = primaryCalendarThreadLocal.get()!!.apply { timeInMillis = epochMillis }
    val refCal = secondaryCalendarThreadLocal.get()!!.apply { timeInMillis = nowMillis }
    val targetYear = targetCal.get(Calendar.YEAR)
    val targetDay = targetCal.get(Calendar.DAY_OF_YEAR)
    val todayYear = refCal.get(Calendar.YEAR)
    val todayDay = refCal.get(Calendar.DAY_OF_YEAR)

    refCal.add(Calendar.DAY_OF_YEAR, -1)
    val yesterdayYear = refCal.get(Calendar.YEAR)
    val yesterdayDay = refCal.get(Calendar.DAY_OF_YEAR)

    val date = Date(epochMillis)
    return when {
        targetYear == todayYear && targetDay == todayDay ->
            "Today • ${shortDayMonthFormatThreadLocal.get()!!.format(date)}"
        targetYear == yesterdayYear && targetDay == yesterdayDay ->
            "Yesterday • ${shortDayMonthFormatThreadLocal.get()!!.format(date)}"
        targetYear == todayYear ->
            weekdayShortMonthFormatThreadLocal.get()!!.format(date)
        else ->
            weekdayMonthYearFormatThreadLocal.get()!!.format(date)
    }
}

fun isSameLocalDay(epochA: Long, epochB: Long = System.currentTimeMillis()): Boolean {
    val calA = primaryCalendarThreadLocal.get()!!.apply { timeInMillis = epochA }
    val calB = secondaryCalendarThreadLocal.get()!!.apply { timeInMillis = epochB }
    return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
        calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
}

