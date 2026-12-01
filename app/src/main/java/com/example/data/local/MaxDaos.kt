package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE deleted = 0 ORDER BY topThree DESC, CASE priority WHEN 'URGENT' THEN 0 WHEN 'HIGH' THEN 1 WHEN 'NORMAL' THEN 2 ELSE 3 END, createdAtUtc DESC")
    fun observeActiveTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TaskEntity?

    @Query("SELECT * FROM tasks WHERE deleted = 0 ORDER BY createdAtUtc DESC")
    suspend fun getAllNonDeleted(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Query("SELECT * FROM task_steps WHERE taskId = :taskId ORDER BY sortOrder ASC")
    fun observeSteps(taskId: String): Flow<List<TaskStepEntity>>

    @Query("SELECT * FROM task_steps ORDER BY sortOrder ASC")
    fun observeAllSteps(): Flow<List<TaskStepEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSteps(steps: List<TaskStepEntity>)

    @Query("UPDATE task_steps SET done = :done WHERE id = :stepId")
    suspend fun setStepDone(stepId: String, done: Boolean)

    @Query("SELECT * FROM tasks WHERE deleted = 0 AND LOWER(category) = LOWER(:category) ORDER BY topThree DESC, CASE priority WHEN 'URGENT' THEN 0 WHEN 'HIGH' THEN 1 WHEN 'NORMAL' THEN 2 ELSE 3 END, createdAtUtc DESC")
    fun observeTasksByCategory(category: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE deleted = 0 AND status = 'DONE' ORDER BY COALESCE(completedAtUtc, updatedAtUtc) DESC")
    fun observeCompletedTasksChronological(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE deleted = 0 AND COALESCE(completedAtUtc, dueAtUtc, createdAtUtc) BETWEEN :startUtc AND :endUtc ORDER BY COALESCE(completedAtUtc, dueAtUtc, createdAtUtc) DESC")
    fun observeTasksByDateRange(startUtc: Long, endUtc: Long): Flow<List<TaskEntity>>

    @Query("DELETE FROM tasks")
    suspend fun clearAll()
}

@Dao
interface TaskCategoryDao {
    @Query("SELECT * FROM task_categories ORDER BY sortOrder ASC, name ASC")
    fun observeCategories(): Flow<List<TaskCategoryEntity>>

    @Query("SELECT * FROM task_categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllCategories(): List<TaskCategoryEntity>

    @Query("SELECT * FROM task_categories WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByName(name: String): TaskCategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(categories: List<TaskCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: TaskCategoryEntity)

    @Query("DELETE FROM task_categories WHERE id = :id AND isDefault = 0")
    suspend fun deleteCustomById(id: String)

    @Query("DELETE FROM task_categories WHERE isDefault = 0")
    suspend fun clearCustomCategories()
}

@Dao
interface TaskTagDao {
    @Query("SELECT * FROM task_tags ORDER BY name ASC")
    fun observeAllTags(): Flow<List<TaskTagEntity>>

    @Query("SELECT * FROM task_tags ORDER BY name ASC")
    suspend fun getAllTags(): List<TaskTagEntity>

    @Query("SELECT * FROM task_tags WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByName(name: String): TaskTagEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTag(tag: TaskTagEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCrossRefs(refs: List<TaskTagCrossRef>)

    @Query("DELETE FROM task_tag_cross_ref WHERE taskId = :taskId")
    suspend fun clearCrossRefsForTask(taskId: String)

    @Query("SELECT * FROM task_tag_cross_ref")
    fun observeAllCrossRefs(): Flow<List<TaskTagCrossRef>>

    @Query("DELETE FROM task_tag_cross_ref")
    suspend fun clearAllCrossRefs()

    @Query("DELETE FROM task_tags")
    suspend fun clearAllTags()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE deleted = 0 ORDER BY triggerAtUtc ASC")
    fun observeActiveReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE deleted = 0 AND state IN ('SCHEDULED', 'SNOOZED') ORDER BY triggerAtUtc ASC")
    suspend fun getSchedulableReminders(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE deleted = 0 ORDER BY triggerAtUtc ASC")
    suspend fun getAllNonDeleted(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: ReminderEntity)

    @Query("DELETE FROM reminders")
    suspend fun clearAll()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE deleted = 0 ORDER BY updatedAtUtc DESC")
    fun observeNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): NoteEntity?

    @Query("SELECT * FROM notes WHERE deleted = 0 ORDER BY updatedAtUtc DESC")
    suspend fun getAllNonDeleted(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NoteEntity)

    @Query("DELETE FROM notes")
    suspend fun clearAll()
}

@Dao
interface IdeaDao {
    @Query("SELECT * FROM ideas WHERE deleted = 0 ORDER BY createdAtUtc DESC")
    fun observeIdeas(): Flow<List<IdeaEntity>>

    @Query("SELECT * FROM ideas WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): IdeaEntity?

    @Query("SELECT * FROM ideas WHERE deleted = 0 ORDER BY createdAtUtc DESC")
    suspend fun getAllNonDeleted(): List<IdeaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(idea: IdeaEntity)

    @Query("DELETE FROM ideas")
    suspend fun clearAll()
}

@Dao
interface VocabularyDao {
    @Query("SELECT * FROM vocabulary ORDER BY alias ASC")
    fun observeVocabulary(): Flow<List<VocabularyEntity>>

    @Query("SELECT * FROM vocabulary ORDER BY alias ASC")
    suspend fun getAll(): List<VocabularyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: VocabularyEntity)

    @Query("DELETE FROM vocabulary WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM vocabulary")
    suspend fun clearAll()
}

@Dao
interface ShoppingDao {
    @Query("SELECT * FROM shopping_items WHERE deleted = 0 ORDER BY bought ASC, createdAtUtc DESC")
    fun observeItems(): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ShoppingItemEntity?

    @Query("SELECT * FROM shopping_items WHERE deleted = 0 ORDER BY createdAtUtc DESC")
    suspend fun getAllNonDeleted(): List<ShoppingItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ShoppingItemEntity)

    @Query("DELETE FROM shopping_items")
    suspend fun clearAll()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE deleted = 0 ORDER BY occurredAtUtc DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ExpenseEntity?

    @Query("SELECT * FROM expenses WHERE deleted = 0 ORDER BY occurredAtUtc DESC")
    suspend fun getAllNonDeleted(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(expense: ExpenseEntity)

    @Query("DELETE FROM expenses")
    suspend fun clearAll()
}

@Dao
interface FocusDao {
    @Query("SELECT * FROM focus_sessions ORDER BY endedAtUtc DESC LIMIT 30")
    fun observeSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY endedAtUtc DESC")
    suspend fun getAllSessions(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: FocusSessionEntity)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAll()
}

@Dao
interface ActionReceiptDao {
    @Query("SELECT * FROM action_receipts ORDER BY createdAtUtc DESC LIMIT 50")
    fun observeReceipts(): Flow<List<ActionReceiptEntity>>

    @Query("SELECT * FROM action_receipts WHERE operationId = :operationId LIMIT 1")
    suspend fun getById(operationId: String): ActionReceiptEntity?

    @Query("SELECT * FROM action_receipts WHERE reversible = 1 AND status = 'SUCCEEDED' ORDER BY createdAtUtc DESC LIMIT 1")
    suspend fun getLatestReversible(): ActionReceiptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(receipt: ActionReceiptEntity)

    @Query("DELETE FROM action_receipts")
    suspend fun clearAll()
}

@Dao
interface GovernanceDao {
    @Query("SELECT * FROM execution_lock WHERE lockKey = 'MAX_GLOBAL_LOCK' LIMIT 1")
    suspend fun getLock(): ExecutionLockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLock(lock: ExecutionLockEntity)

    @Query("SELECT * FROM sync_outbox WHERE synced = 0 ORDER BY createdAtUtc ASC")
    suspend fun getPendingOutbox(): List<SyncOutboxEntity>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE synced = 0")
    fun observePendingOutboxCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueOutbox(entry: SyncOutboxEntity)

    @Query("UPDATE sync_outbox SET synced = 1 WHERE operationId = :operationId")
    suspend fun markSynced(operationId: String)

    @Query("DELETE FROM sync_outbox")
    suspend fun clearOutbox()
}

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversation_turns WHERE deleted = 0 ORDER BY createdAtUtc DESC LIMIT 80")
    fun observeRecentTurns(): Flow<List<ConversationTurnEntity>>

    @Query("SELECT * FROM conversation_turns WHERE deleted = 0 ORDER BY createdAtUtc DESC LIMIT :limit")
    fun observeRecentTurnsWindowed(limit: Int): Flow<List<ConversationTurnEntity>>

    @Query("SELECT COUNT(*) FROM conversation_turns WHERE deleted = 0")
    fun observeTurnCount(): Flow<Int>

    @Query("SELECT * FROM conversation_turns WHERE deleted = 0 ORDER BY createdAtUtc DESC LIMIT :limit")
    suspend fun getRecentTurns(limit: Int = 30): List<ConversationTurnEntity>

    @Query("SELECT * FROM conversation_turns WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ConversationTurnEntity?

    @Query("SELECT * FROM conversation_turns WHERE deleted = 0 ORDER BY createdAtUtc DESC")
    suspend fun getAllNonDeleted(): List<ConversationTurnEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(turn: ConversationTurnEntity)

    @Query("DELETE FROM conversation_turns")
    suspend fun clearAll()
}

@Dao
interface UserMemoryDao {
    @Query("SELECT * FROM user_memories WHERE deleted = 0 ORDER BY pinned DESC, reinforcementCount DESC, updatedAtUtc DESC")
    fun observeMemories(): Flow<List<UserMemoryEntity>>

    @Query("SELECT * FROM user_memories WHERE deleted = 0 ORDER BY pinned DESC, reinforcementCount DESC, updatedAtUtc DESC")
    suspend fun getAllNonDeleted(): List<UserMemoryEntity>

    @Query("SELECT * FROM user_memories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): UserMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(memory: UserMemoryEntity)

    @Query("DELETE FROM user_memories")
    suspend fun clearAll()
}

