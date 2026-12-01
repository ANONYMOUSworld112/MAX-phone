package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Immutable
@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["deleted", "status", "priority", "createdAtUtc"]),
        Index(value = ["deleted", "category"])
    ]
)
data class TaskEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val ownerUserId: String = "guest",
    val title: String,
    val description: String = "",
    val status: String = "OPEN", // OPEN, IN_PROGRESS, DONE, ARCHIVED
    val priority: String = "NORMAL", // LOW, NORMAL, HIGH, URGENT
    val dueAtUtc: Long? = null,
    val category: String = "General",
    val tagsCsv: String = "",
    val completedAtUtc: Long? = null,
    val topThree: Boolean = false,
    val followUpTarget: String? = null,
    val source: String = "manual", // manual, voice, text
    val deleted: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val updatedAtUtc: Long = System.currentTimeMillis()
)

fun TaskEntity.parsedTags(): List<String> =
    tagsCsv.split(",")
        .map { it.trim().removePrefix("#") }
        .filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }

@Immutable
@Entity(
    tableName = "task_categories",
    indices = [Index(value = ["name"], unique = true)]
)
data class TaskCategoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val colorHex: Long = 0xFF00ACC1,
    val iconKey: String = "label",
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "task_tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TaskTagEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "task_tag_cross_ref",
    primaryKeys = ["taskId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TaskTagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("taskId"), Index("tagId")]
)
data class TaskTagCrossRef(
    val taskId: String,
    val tagId: String
)

object DefaultTaskCategories {
    val presets: List<TaskCategoryEntity> = listOf(
        TaskCategoryEntity(id = "cat_work", name = "Work", colorHex = 0xFF00ACC1, iconKey = "work", isDefault = true, sortOrder = 0),
        TaskCategoryEntity(id = "cat_personal", name = "Personal", colorHex = 0xFF0EA5E9, iconKey = "personal", isDefault = true, sortOrder = 1),
        TaskCategoryEntity(id = "cat_study", name = "Study", colorHex = 0xFF6366F1, iconKey = "study", isDefault = true, sortOrder = 2),
        TaskCategoryEntity(id = "cat_health", name = "Health", colorHex = 0xFF10B981, iconKey = "health", isDefault = true, sortOrder = 3),
        TaskCategoryEntity(id = "cat_finance", name = "Finance", colorHex = 0xFFF59E0B, iconKey = "finance", isDefault = true, sortOrder = 4),
        TaskCategoryEntity(id = "cat_errands", name = "Errands", colorHex = 0xFFEC4899, iconKey = "errands", isDefault = true, sortOrder = 5),
        TaskCategoryEntity(id = "cat_general", name = "General", colorHex = 0xFF64748B, iconKey = "general", isDefault = true, sortOrder = 6)
    )

    val customColorOptions: List<Long> = listOf(
        0xFF00ACC1, // Cyan
        0xFF0EA5E9, // Sky
        0xFF6366F1, // Indigo
        0xFF10B981, // Emerald
        0xFFF59E0B, // Amber
        0xFFEC4899, // Pink
        0xFF8B5CF6, // Violet
        0xFFEF4444  // Coral
    )
}

@Immutable
@Entity(
    tableName = "task_steps",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("taskId")]
)
data class TaskStepEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val taskId: String,
    val title: String,
    val done: Boolean = false,
    val sortOrder: Int = 0
)

@Immutable
@Entity(
    tableName = "reminders",
    indices = [
        Index(value = ["deleted", "state", "triggerAtUtc"])
    ]
)
data class ReminderEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val ownerUserId: String = "guest",
    val title: String,
    val triggerAtUtc: Long,
    val timezoneId: String,
    val state: String = "SCHEDULED", // SCHEDULED, FIRED, DONE, SNOOZED, SKIPPED, MISSED, CANCELLED
    val recurrenceFreq: String = "NONE", // NONE, DAILY, WEEKLY, MONTHLY, CUSTOM_MINUTES
    val recurrenceInterval: Int = 0,
    val priority: String = "NORMAL", // NORMAL, URGENT
    val linkedTaskId: String? = null,
    val notificationRequestCode: Int = (System.currentTimeMillis() % Int.MAX_VALUE).toInt(),
    val deleted: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val updatedAtUtc: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "notes",
    indices = [
        Index(value = ["deleted", "updatedAtUtc"])
    ]
)
data class NoteEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val ownerUserId: String = "guest",
    val title: String,
    val body: String,
    val tagsCsv: String = "",
    val source: String = "manual",
    val deleted: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val updatedAtUtc: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "ideas",
    indices = [
        Index(value = ["deleted", "createdAtUtc"])
    ]
)
data class IdeaEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val ownerUserId: String = "guest",
    val title: String,
    val description: String = "",
    val module: String = "General",
    val category: String = "Feature",
    val priority: String = "NORMAL", // LOW, NORMAL, HIGH
    val status: String = "NEW", // NEW, TRIAGING, APPROVED, PLANNED, REJECTED, DONE
    val linkedDuplicateId: String? = null,
    val source: String = "manual",
    val deleted: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val updatedAtUtc: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "vocabulary")
data class VocabularyEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val alias: String,
    val canonicalValue: String,
    val category: String = "General", // Person, Project, Place, Acronym
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "shopping_items",
    indices = [
        Index(value = ["deleted", "bought", "createdAtUtc"])
    ]
)
data class ShoppingItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val ownerUserId: String = "guest",
    val listName: String = "Groceries",
    val name: String,
    val quantity: String = "1",
    val category: String = "General",
    val bought: Boolean = false,
    val deleted: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val updatedAtUtc: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["deleted", "occurredAtUtc"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val ownerUserId: String = "guest",
    val amountMinorUnits: Long, // Stored in integer paise (INR * 100)
    val currency: String = "INR",
    val category: String = "General",
    val merchant: String = "",
    val note: String = "",
    val occurredAtUtc: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val updatedAtUtc: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val label: String,
    val plannedMinutes: Int,
    val completedMinutes: Int,
    val status: String = "COMPLETED", // COMPLETED, CANCELLED
    val startedAtUtc: Long,
    val endedAtUtc: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "action_receipts")
data class ActionReceiptEntity(
    @PrimaryKey val operationId: String = UUID.randomUUID().toString(),
    val toolName: String,
    val targetEntityType: String, // TASK, REMINDER, NOTE, IDEA, SHOPPING, EXPENSE, FOCUS, DIALER
    val targetEntityId: String?,
    val summary: String,
    val status: String, // SUCCEEDED, FAILED, UNDONE, PARTIAL
    val reversible: Boolean,
    val undoSnapshotJson: String? = null,
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Entity(tableName = "execution_lock")
data class ExecutionLockEntity(
    @PrimaryKey val lockKey: String = "MAX_GLOBAL_LOCK",
    val ownerId: String = "",
    val executionId: String = "",
    val leaseExpiresAtUtc: Long = 0L,
    val fencingToken: Long = 0L
)

@Entity(tableName = "sync_outbox")
data class SyncOutboxEntity(
    @PrimaryKey val operationId: String = UUID.randomUUID().toString(),
    val entityType: String, // TASK, REMINDER, NOTE, IDEA, SHOPPING, EXPENSE, MEMORY, CONVERSATION
    val entityId: String,
    val operation: String, // UPSERT, DELETE
    val synced: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "conversation_turns",
    indices = [
        Index(value = ["deleted", "createdAtUtc"]),
        Index(value = ["sessionId"])
    ]
)
data class ConversationTurnEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val ownerUserId: String = "guest",
    val sessionId: String,
    val speaker: String, // USER, ASSISTANT, SYSTEM
    val text: String,
    val source: String = "live", // live, text, search
    val deleted: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val updatedAtUtc: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "user_memories",
    indices = [
        Index(value = ["deleted", "pinned", "updatedAtUtc"])
    ]
)
data class UserMemoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val ownerUserId: String = "guest",
    val category: String = "PREFERENCE", // PREFERENCE, HABIT, GOAL, STYLE, CONTEXT
    val fact: String,
    val evidenceSummary: String = "",
    val confidence: Double = 0.85,
    val reinforcementCount: Int = 1,
    val pinned: Boolean = false,
    val deleted: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val updatedAtUtc: Long = System.currentTimeMillis()
)

