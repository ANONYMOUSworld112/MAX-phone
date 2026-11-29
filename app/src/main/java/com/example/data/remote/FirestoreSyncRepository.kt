package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.ConversationTurnEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.IdeaEntity
import com.example.data.local.NoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.TaskEntity
import com.example.data.local.UserMemoryEntity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.TimeZone

@Keep
@IgnoreExtraProperties
data class CloudTaskDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val status: String = "OPEN",
    val priority: String = "NORMAL",
    val dueAtUtc: Long? = null,
    val category: String = "General",
    val topThree: Boolean = false,
    val followUpTarget: String? = null,
    val source: String = "manual",
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudReminderDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val triggerAtUtc: Long = 0L,
    val timezoneId: String = "Asia/Kolkata",
    val state: String = "SCHEDULED",
    val recurrenceFreq: String = "NONE",
    val recurrenceInterval: Int = 0,
    val priority: String = "NORMAL",
    val linkedTaskId: String? = null,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudNoteDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val tags: List<String> = emptyList(),
    val source: String = "manual",
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudIdeaDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val module: String = "General",
    val category: String = "Feature",
    val priority: String = "NORMAL",
    val status: String = "NEW",
    val source: String = "manual",
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudShoppingDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val listName: String = "Groceries",
    val name: String = "",
    val quantity: String = "1",
    val category: String = "General",
    val bought: Boolean = false,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudExpenseDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amountMinorUnits: Long = 0L,
    val currency: String = "INR",
    val category: String = "General",
    val merchant: String = "",
    val note: String = "",
    val occurredAtUtc: Long = 0L,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudConversationTurnDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val speaker: String = "USER",
    val text: String = "",
    val source: String = "live",
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudUserMemoryDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "PREFERENCE",
    val fact: String = "",
    val evidenceSummary: String = "",
    val confidence: Double = 0.85,
    val reinforcementCount: Int = 1,
    val pinned: Boolean = false,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CloudPullBundle(
    val tasks: List<TaskEntity>,
    val reminders: List<ReminderEntity>,
    val notes: List<NoteEntity>,
    val ideas: List<IdeaEntity>,
    val shopping: List<ShoppingItemEntity>,
    val expenses: List<ExpenseEntity>,
    val conversations: List<ConversationTurnEntity> = emptyList(),
    val memories: List<UserMemoryEntity> = emptyList()
)

/**
 * Opt-in per-user Firestore cloud backup & sync.
 * Strictly gated behind authenticated Google UID and named R.string.firestore_database_id.
 */
class FirestoreSyncRepository private constructor(
    private val dbProvider: () -> FirebaseFirestore
) {
    private val db: FirebaseFirestore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        dbProvider()
    }

    constructor(db: FirebaseFirestore) : this({ db })

    constructor(context: Context) : this({
        val appContext = context.applicationContext
        if (com.google.firebase.FirebaseApp.getApps(appContext).isEmpty()) {
            runCatching { com.google.firebase.FirebaseApp.initializeApp(appContext) }
        }
        GoogleAuthHelper.ensureAuthInitialized(appContext)
        FirebaseFirestore.getInstance(
            appContext.getString(R.string.firestore_database_id)
        )
    })

    private fun requireUserId(): String {
        val uid = GoogleAuthHelper.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Google Sign-In is required before syncing to cloud.")
        }
        return uid
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        val user = GoogleAuthHelper.currentUser
        val uid = user?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "MAX User").take(100)
            val email = user.email?.take(200)
            val tz = TimeZone.getDefault().id.take(64)

            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "timezoneId" to tz,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val update = mapOf(
                    "displayName" to displayName,
                    "email" to email,
                    "timezoneId" to tz,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(update).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushTask(task: TaskEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("tasks").document(task.id)
        return upsertPreservingCreatedAt(
            docRef = docRef,
            path = docRef.path,
            baseFields = mapOf(
                "userId" to uid,
                "title" to task.title.trim().take(200).ifBlank { "Untitled" },
                "description" to task.description.take(2000),
                "status" to task.status,
                "priority" to task.priority,
                "dueAtUtc" to task.dueAtUtc,
                "category" to task.category.take(60),
                "topThree" to task.topThree,
                "followUpTarget" to task.followUpTarget?.take(120),
                "source" to task.source.take(32).ifBlank { "manual" },
                "deleted" to task.deleted
            )
        )
    }

    suspend fun pushReminder(reminder: ReminderEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("reminders").document(reminder.id)
        return upsertPreservingCreatedAt(
            docRef = docRef,
            path = docRef.path,
            baseFields = mapOf(
                "userId" to uid,
                "title" to reminder.title.trim().take(200).ifBlank { "Reminder" },
                "triggerAtUtc" to reminder.triggerAtUtc.coerceAtLeast(1L),
                "timezoneId" to reminder.timezoneId.take(64).ifBlank { "UTC" },
                "state" to reminder.state,
                "recurrenceFreq" to reminder.recurrenceFreq,
                "recurrenceInterval" to reminder.recurrenceInterval.coerceIn(0, 10080),
                "priority" to reminder.priority,
                "linkedTaskId" to reminder.linkedTaskId?.take(128),
                "deleted" to reminder.deleted
            )
        )
    }

    suspend fun pushNote(note: NoteEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("notes").document(note.id)
        val tags = note.tagsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(15)
        return upsertPreservingCreatedAt(
            docRef = docRef,
            path = docRef.path,
            baseFields = mapOf(
                "userId" to uid,
                "title" to note.title.trim().take(200).ifBlank { "Note" },
                "body" to note.body.take(10000),
                "tags" to tags,
                "source" to note.source.take(32).ifBlank { "manual" },
                "deleted" to note.deleted
            )
        )
    }

    suspend fun pushIdea(idea: IdeaEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("ideas").document(idea.id)
        return upsertPreservingCreatedAt(
            docRef = docRef,
            path = docRef.path,
            baseFields = mapOf(
                "userId" to uid,
                "title" to idea.title.trim().take(200).ifBlank { "Idea" },
                "description" to idea.description.take(4000),
                "module" to idea.module.take(64),
                "category" to idea.category.take(64),
                "priority" to idea.priority,
                "status" to idea.status,
                "source" to idea.source.take(32).ifBlank { "manual" },
                "deleted" to idea.deleted
            )
        )
    }

    suspend fun pushShoppingItem(item: ShoppingItemEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("shopping").document(item.id)
        return upsertPreservingCreatedAt(
            docRef = docRef,
            path = docRef.path,
            baseFields = mapOf(
                "userId" to uid,
                "listName" to item.listName.trim().take(64).ifBlank { "Groceries" },
                "name" to item.name.trim().take(150).ifBlank { "Item" },
                "quantity" to item.quantity.take(40),
                "category" to item.category.take(60),
                "bought" to item.bought,
                "deleted" to item.deleted
            )
        )
    }

    suspend fun pushExpense(expense: ExpenseEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("expenses").document(expense.id)
        return upsertPreservingCreatedAt(
            docRef = docRef,
            path = docRef.path,
            baseFields = mapOf(
                "userId" to uid,
                "amountMinorUnits" to expense.amountMinorUnits.coerceIn(0L, 100_000_000_000L),
                "currency" to expense.currency.take(8).ifBlank { "INR" },
                "category" to expense.category.take(60).ifBlank { "General" },
                "merchant" to expense.merchant.take(120),
                "note" to expense.note.take(500),
                "occurredAtUtc" to expense.occurredAtUtc.coerceAtLeast(1L),
                "deleted" to expense.deleted
            )
        )
    }

    suspend fun pushConversationTurn(turn: ConversationTurnEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("conversations").document(turn.id)
        val validSpeaker = turn.speaker.uppercase().takeIf { it in listOf("USER", "ASSISTANT", "SYSTEM") } ?: "USER"
        val validSource = turn.source.lowercase().takeIf { it in listOf("live", "text", "search") } ?: "live"
        return upsertPreservingCreatedAt(
            docRef = docRef,
            path = docRef.path,
            baseFields = mapOf(
                "userId" to uid,
                "sessionId" to turn.sessionId.trim().take(128).ifBlank { "default" },
                "speaker" to validSpeaker,
                "text" to turn.text.trim().take(4000).ifBlank { "..." },
                "source" to validSource,
                "deleted" to turn.deleted
            )
        )
    }

    suspend fun pushUserMemory(memory: UserMemoryEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("memories").document(memory.id)
        val validCategory = memory.category.uppercase()
            .takeIf { it in listOf("PREFERENCE", "HABIT", "GOAL", "STYLE", "CONTEXT") } ?: "PREFERENCE"
        return upsertPreservingCreatedAt(
            docRef = docRef,
            path = docRef.path,
            baseFields = mapOf(
                "userId" to uid,
                "category" to validCategory,
                "fact" to memory.fact.trim().take(500).ifBlank { "User preference" },
                "evidenceSummary" to memory.evidenceSummary.trim().take(1000),
                "confidence" to memory.confidence.coerceIn(0.0, 1.0),
                "reinforcementCount" to memory.reinforcementCount.coerceIn(1, 10_000),
                "pinned" to memory.pinned,
                "deleted" to memory.deleted
            )
        )
    }

    suspend fun pullAllUserRecords(): Result<CloudPullBundle> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val userDoc = db.collection("users").document(uid)
        return try {
            val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            val tasks = userDoc.collection("tasks").get().await()
                .toObjects(CloudTaskDto::class.java, est)
                .map { dto ->
                    TaskEntity(
                        id = dto.id,
                        ownerUserId = uid,
                        title = dto.title,
                        description = dto.description,
                        status = dto.status,
                        priority = dto.priority,
                        dueAtUtc = dto.dueAtUtc,
                        category = dto.category,
                        topThree = dto.topThree,
                        followUpTarget = dto.followUpTarget,
                        source = dto.source,
                        deleted = dto.deleted,
                        createdAtUtc = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAtUtc = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            val reminders = userDoc.collection("reminders").get().await()
                .toObjects(CloudReminderDto::class.java, est)
                .map { dto ->
                    ReminderEntity(
                        id = dto.id,
                        ownerUserId = uid,
                        title = dto.title,
                        triggerAtUtc = dto.triggerAtUtc,
                        timezoneId = dto.timezoneId,
                        state = dto.state,
                        recurrenceFreq = dto.recurrenceFreq,
                        recurrenceInterval = dto.recurrenceInterval,
                        priority = dto.priority,
                        linkedTaskId = dto.linkedTaskId,
                        deleted = dto.deleted,
                        createdAtUtc = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAtUtc = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            val notes = userDoc.collection("notes").get().await()
                .toObjects(CloudNoteDto::class.java, est)
                .map { dto ->
                    NoteEntity(
                        id = dto.id,
                        ownerUserId = uid,
                        title = dto.title,
                        body = dto.body,
                        tagsCsv = dto.tags.joinToString(", "),
                        source = dto.source,
                        deleted = dto.deleted,
                        createdAtUtc = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAtUtc = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            val ideas = userDoc.collection("ideas").get().await()
                .toObjects(CloudIdeaDto::class.java, est)
                .map { dto ->
                    IdeaEntity(
                        id = dto.id,
                        ownerUserId = uid,
                        title = dto.title,
                        description = dto.description,
                        module = dto.module,
                        category = dto.category,
                        priority = dto.priority,
                        status = dto.status,
                        source = dto.source,
                        deleted = dto.deleted,
                        createdAtUtc = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAtUtc = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            val shopping = userDoc.collection("shopping").get().await()
                .toObjects(CloudShoppingDto::class.java, est)
                .map { dto ->
                    ShoppingItemEntity(
                        id = dto.id,
                        ownerUserId = uid,
                        listName = dto.listName,
                        name = dto.name,
                        quantity = dto.quantity,
                        category = dto.category,
                        bought = dto.bought,
                        deleted = dto.deleted,
                        createdAtUtc = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAtUtc = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            val expenses = userDoc.collection("expenses").get().await()
                .toObjects(CloudExpenseDto::class.java, est)
                .map { dto ->
                    ExpenseEntity(
                        id = dto.id,
                        ownerUserId = uid,
                        amountMinorUnits = dto.amountMinorUnits,
                        currency = dto.currency,
                        category = dto.category,
                        merchant = dto.merchant,
                        note = dto.note,
                        occurredAtUtc = dto.occurredAtUtc,
                        deleted = dto.deleted,
                        createdAtUtc = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAtUtc = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            val conversations = userDoc.collection("conversations").get().await()
                .toObjects(CloudConversationTurnDto::class.java, est)
                .map { dto ->
                    ConversationTurnEntity(
                        id = dto.id,
                        ownerUserId = uid,
                        sessionId = dto.sessionId,
                        speaker = dto.speaker,
                        text = dto.text,
                        source = dto.source,
                        deleted = dto.deleted,
                        createdAtUtc = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAtUtc = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            val memories = userDoc.collection("memories").get().await()
                .toObjects(CloudUserMemoryDto::class.java, est)
                .map { dto ->
                    UserMemoryEntity(
                        id = dto.id,
                        ownerUserId = uid,
                        category = dto.category,
                        fact = dto.fact,
                        evidenceSummary = dto.evidenceSummary,
                        confidence = dto.confidence,
                        reinforcementCount = dto.reinforcementCount,
                        pinned = dto.pinned,
                        deleted = dto.deleted,
                        createdAtUtc = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAtUtc = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            Result.success(CloudPullBundle(tasks, reminders, notes, ideas, shopping, expenses, conversations, memories))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid")
            Result.failure(e)
        }
    }

    private suspend fun upsertPreservingCreatedAt(
        docRef: com.google.firebase.firestore.DocumentReference,
        path: String,
        baseFields: Map<String, Any?>
    ): Result<Unit> {
        return try {
            val snap = docRef.get().await()
            val cleaned = baseFields.filterValues { it != null }
            if (!snap.exists()) {
                val createPayload = cleaned + mapOf(
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                // Exclude immutable userId on update so affectedKeys().hasOnly(...) passes strictly
                val updatePayload = cleaned.filterKeys { it != "userId" } + mapOf(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
