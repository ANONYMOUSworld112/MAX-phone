package com.example.data.history

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.example.core.ToolRegistry
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

private const val TAG = "IntentHistoryManager"
private const val MAX_STORED_INTENTS = 25

private val Context.intentHistoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "max_intent_history"
)

data class IntentSummary(
    val id: String = UUID.randomUUID().toString(),
    val toolName: String,
    val intentLabel: String,
    val userUtterance: String,
    val summary: String,
    val targetEntityId: String? = null,
    val status: String = STATUS_EXECUTED,
    val source: String = SOURCE_TEXT,
    val keyEntities: Map<String, String> = emptyMap(),
    val timestampUtc: Long = System.currentTimeMillis(),
    val deleted: Boolean = false
) {
    val keyEntitiesSummary: String
        get() = keyEntities.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .take(6)
            .joinToString("; ") { "${it.key.trim()}=${it.value.trim()}" }
            .take(400)

    companion object {
        const val STATUS_PROPOSED = "PROPOSED"
        const val STATUS_EXECUTED = "EXECUTED"
        const val STATUS_CLARIFICATION = "CLARIFICATION"
        const val STATUS_UNDONE = "UNDONE"
        const val STATUS_LIVE_TOOL = "LIVE_TOOL"
        const val STATUS_SEARCH = "SEARCH"
        const val STATUS_CONVERSATION = "CONVERSATION"

        const val SOURCE_TEXT = "text"
        const val SOURCE_VOICE = "voice"
        const val SOURCE_LIVE = "live"
        const val SOURCE_SEARCH = "search"

        val VALID_STATUSES = setOf(
            STATUS_PROPOSED,
            STATUS_EXECUTED,
            STATUS_CLARIFICATION,
            STATUS_UNDONE,
            STATUS_LIVE_TOOL,
            STATUS_SEARCH,
            STATUS_CONVERSATION
        )

        val VALID_SOURCES = setOf(
            SOURCE_TEXT,
            SOURCE_VOICE,
            SOURCE_LIVE,
            SOURCE_SEARCH
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudIntentSummaryDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val toolName: String = "",
    val intentLabel: String = "",
    val userUtterance: String = "",
    val summary: String = "",
    val targetEntityId: String? = null,
    val status: String = IntentSummary.STATUS_EXECUTED,
    val source: String = IntentSummary.SOURCE_TEXT,
    val keyEntitiesSummary: String = "",
    val timestampUtc: Long = 0L,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Hybrid DataStore + Firestore history manager storing recent structured intent summaries.
 * - Immediately persists locally in Preferences DataStore (scoped per guest or Firebase UID)
 *   so follow-up context survives app restarts and works offline.
 * - Automatically syncs with Firestore (`/users/{uid}/intent_history/{summaryId}`) on the
 *   configured named database when signed in with Google.
 * - Formats compact intent context blocks for Gemini Command Interpreter, Gemini Live,
 *   Grounded Search, and Self-Learning Reflection.
 */
class IntentHistoryManager private constructor(
    private val context: Context,
    private val dbProvider: () -> FirebaseFirestore
) {
    private val appContext = context.applicationContext

    private val db: FirebaseFirestore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        dbProvider()
    }

    constructor(context: Context, db: FirebaseFirestore) : this(context, { db })

    constructor(context: Context) : this(
        context = context,
        dbProvider = {
            val appCtx = context.applicationContext
            if (com.google.firebase.FirebaseApp.getApps(appCtx).isEmpty()) {
                runCatching { com.google.firebase.FirebaseApp.initializeApp(appCtx) }
            }
            FirebaseFirestore.getInstance(
                appCtx.getString(R.string.firestore_database_id)
            )
        }
    )

    private fun scopeKeyFor(uid: String?): Preferences.Key<String> {
        val safeScope = uid?.takeIf { it.isNotBlank() }?.let { "user_$it" } ?: "guest"
        return stringPreferencesKey("intent_history_json_$safeScope")
    }

    private fun activeUid(): String? =
        runCatching { Firebase.auth.currentUser?.uid }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun requireUserId(): String {
        val uid = activeUid()
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Google Sign-In is required before syncing intent history to Firestore.")
        }
        return uid
    }

    fun observeHistory(uid: String?): Flow<List<IntentSummary>> {
        val key = scopeKeyFor(uid)
        return appContext.intentHistoryDataStore.data.map { prefs ->
            decodeList(prefs[key])
                .filter { !it.deleted }
                .sortedByDescending { it.timestampUtc }
                .take(MAX_STORED_INTENTS)
        }.flowOn(Dispatchers.IO)
    }

    suspend fun getRecentSummariesSnapshot(uid: String? = activeUid(), limit: Int = 10): List<IntentSummary> {
        val key = scopeKeyFor(uid)
        val raw = appContext.intentHistoryDataStore.data.first()[key]
        return decodeList(raw)
            .filter { !it.deleted }
            .sortedByDescending { it.timestampUtc }
            .take(limit.coerceIn(1, MAX_STORED_INTENTS))
    }

    suspend fun recordIntentSummary(
        toolName: String,
        userUtterance: String,
        summary: String,
        targetEntityId: String? = null,
        status: String = IntentSummary.STATUS_EXECUTED,
        source: String = IntentSummary.SOURCE_TEXT,
        keyEntities: Map<String, String> = emptyMap(),
        intentLabel: String = friendlyIntentLabel(toolName)
    ): IntentSummary {
        val uid = activeUid()
        val sanitizedStatus = status.uppercase().takeIf { it in IntentSummary.VALID_STATUSES }
            ?: IntentSummary.STATUS_EXECUTED
        val sanitizedSource = source.lowercase().takeIf { it in IntentSummary.VALID_SOURCES }
            ?: IntentSummary.SOURCE_TEXT
        val cleanSummary = summary.trim().take(600).ifBlank { intentLabel }
        val cleanTool = toolName.trim().take(64).ifBlank { "conversation" }
        val entry = IntentSummary(
            id = UUID.randomUUID().toString(),
            toolName = cleanTool,
            intentLabel = intentLabel.trim().take(80).ifBlank { "Intent" },
            userUtterance = userUtterance.trim().take(500),
            summary = cleanSummary,
            targetEntityId = targetEntityId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            status = sanitizedStatus,
            source = sanitizedSource,
            keyEntities = keyEntities.entries
                .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                .take(6)
                .associate { it.key.trim().take(40) to it.value.trim().take(120) },
            timestampUtc = System.currentTimeMillis(),
            deleted = false
        )

        upsertLocal(uid, entry)
        if (uid != null) {
            pushToFirestore(uid, entry)
        }
        return entry
    }

    suspend fun markIntentUndone(targetEntityId: String?, fallbackSummary: String? = null) {
        val uid = activeUid()
        val key = scopeKeyFor(uid)
        var updatedEntry: IntentSummary? = null

        appContext.intentHistoryDataStore.edit { prefs ->
            val list = decodeList(prefs[key]).toMutableList()
            val matchIdx = if (!targetEntityId.isNullOrBlank()) {
                list.indexOfFirst { it.targetEntityId == targetEntityId && !it.deleted }
            } else {
                -1
            }
            if (matchIdx >= 0) {
                val existing = list[matchIdx]
                val updated = existing.copy(
                    status = IntentSummary.STATUS_UNDONE,
                    summary = "${existing.summary} (Undone by user)".take(600),
                    timestampUtc = System.currentTimeMillis()
                )
                list[matchIdx] = updated
                updatedEntry = updated
            } else if (!fallbackSummary.isNullOrBlank()) {
                val undoEntry = IntentSummary(
                    toolName = "undo_action",
                    intentLabel = "Undone Action",
                    userUtterance = "Undo previous action",
                    summary = fallbackSummary.trim().take(600),
                    targetEntityId = targetEntityId?.take(128),
                    status = IntentSummary.STATUS_UNDONE,
                    source = IntentSummary.SOURCE_TEXT,
                    timestampUtc = System.currentTimeMillis()
                )
                list.add(0, undoEntry)
                updatedEntry = undoEntry
            }
            val capped = list
                .sortedByDescending { it.timestampUtc }
                .take(MAX_STORED_INTENTS)
            prefs[key] = encodeList(capped)
        }

        val entry = updatedEntry
        if (uid != null && entry != null) {
            pushToFirestore(uid, entry)
        }
    }

    suspend fun syncWithCloud(): Result<Int> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/intent_history"
        return try {
            val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            val remoteDocs = db.collection("users")
                .document(uid)
                .collection("intent_history")
                .orderBy("timestampUtc", Query.Direction.DESCENDING)
                .limit(MAX_STORED_INTENTS.toLong())
                .get()
                .await()
                .toObjects(CloudIntentSummaryDto::class.java, est)

            val remoteSummaries = remoteDocs.map { dto ->
                IntentSummary(
                    id = dto.id.ifBlank { UUID.randomUUID().toString() },
                    toolName = dto.toolName.ifBlank { "conversation" },
                    intentLabel = dto.intentLabel.ifBlank { friendlyIntentLabel(dto.toolName) },
                    userUtterance = dto.userUtterance,
                    summary = dto.summary,
                    targetEntityId = dto.targetEntityId?.takeIf { it.isNotBlank() },
                    status = dto.status.takeIf { it in IntentSummary.VALID_STATUSES } ?: IntentSummary.STATUS_EXECUTED,
                    source = dto.source.takeIf { it in IntentSummary.VALID_SOURCES } ?: IntentSummary.SOURCE_TEXT,
                    keyEntities = parseEntitiesSummary(dto.keyEntitiesSummary),
                    timestampUtc = dto.timestampUtc.takeIf { it > 0L }
                        ?: dto.updatedAt?.toDate()?.time
                        ?: System.currentTimeMillis(),
                    deleted = dto.deleted
                )
            }

            val localKey = scopeKeyFor(uid)
            val localSummaries = decodeList(appContext.intentHistoryDataStore.data.first()[localKey])
            val remoteById = remoteSummaries.associateBy { it.id }

            // Merge by id keeping the freshest timestamp
            val mergedMap = linkedMapOf<String, IntentSummary>()
            (remoteSummaries + localSummaries).forEach { item ->
                val prev = mergedMap[item.id]
                if (prev == null || item.timestampUtc >= prev.timestampUtc) {
                    mergedMap[item.id] = item
                }
            }
            val merged = mergedMap.values
                .filter { !it.deleted }
                .sortedByDescending { it.timestampUtc }
                .take(MAX_STORED_INTENTS)

            appContext.intentHistoryDataStore.edit { prefs ->
                prefs[localKey] = encodeList(merged)
            }

            // Push any local-only or newer local summaries up to Firestore
            var pushedCount = 0
            localSummaries.forEach { local ->
                val remote = remoteById[local.id]
                if (remote == null || local.timestampUtc > remote.timestampUtc) {
                    val pushRes = pushToFirestore(uid, local)
                    if (pushRes.isSuccess) pushedCount++
                }
            }

            Result.success(merged.size + pushedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun clearHistory(uid: String? = activeUid(), clearCloud: Boolean = true): Result<Unit> {
        val key = scopeKeyFor(uid)
        appContext.intentHistoryDataStore.edit { prefs ->
            prefs.remove(key)
        }
        if (!clearCloud || uid.isNullOrBlank()) {
            return Result.success(Unit)
        }
        val path = "users/$uid/intent_history"
        return try {
            val docs = db.collection("users")
                .document(uid)
                .collection("intent_history")
                .get()
                .await()
            for (doc in docs.documents) {
                doc.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllLocalScopes() {
        appContext.intentHistoryDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private suspend fun upsertLocal(uid: String?, entry: IntentSummary) {
        val key = scopeKeyFor(uid)
        appContext.intentHistoryDataStore.edit { prefs ->
            val current = decodeList(prefs[key])
                .filterNot { it.id == entry.id }
                .toMutableList()
            current.add(0, entry)
            val capped = current
                .sortedByDescending { it.timestampUtc }
                .take(MAX_STORED_INTENTS)
            prefs[key] = encodeList(capped)
        }
    }

    private suspend fun pushToFirestore(uid: String, entry: IntentSummary): Result<Unit> {
        val docRef = db.collection("users")
            .document(uid)
            .collection("intent_history")
            .document(entry.id)
        val path = docRef.path
        return try {
            val baseFields = mapOf<String, Any?>(
                "userId" to uid,
                "toolName" to entry.toolName.trim().take(64).ifBlank { "conversation" },
                "intentLabel" to entry.intentLabel.trim().take(80).ifBlank { "Intent" },
                "userUtterance" to entry.userUtterance.trim().take(500),
                "summary" to entry.summary.trim().take(600).ifBlank { entry.intentLabel },
                "targetEntityId" to entry.targetEntityId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
                "status" to (entry.status.uppercase().takeIf { it in IntentSummary.VALID_STATUSES }
                    ?: IntentSummary.STATUS_EXECUTED),
                "source" to (entry.source.lowercase().takeIf { it in IntentSummary.VALID_SOURCES }
                    ?: IntentSummary.SOURCE_TEXT),
                "keyEntitiesSummary" to entry.keyEntitiesSummary.take(400),
                "timestampUtc" to entry.timestampUtc.coerceAtLeast(1L),
                "deleted" to entry.deleted
            ).filterValues { it != null }

            val snap = docRef.get().await()
            if (!snap.exists()) {
                val createPayload = baseFields + mapOf(
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = baseFields.filterKeys { it != "userId" } + mapOf(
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

    private fun encodeList(items: List<IntentSummary>): String {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("toolName", item.toolName)
                put("intentLabel", item.intentLabel)
                put("userUtterance", item.userUtterance)
                put("summary", item.summary)
                if (!item.targetEntityId.isNullOrBlank()) {
                    put("targetEntityId", item.targetEntityId)
                }
                put("status", item.status)
                put("source", item.source)
                put("keyEntitiesSummary", item.keyEntitiesSummary)
                put("timestampUtc", item.timestampUtc)
                put("deleted", item.deleted)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun decodeList(raw: String?): List<IntentSummary> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val result = mutableListOf<IntentSummary>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
                val toolName = obj.optString("toolName", "conversation").ifBlank { "conversation" }
                val summary = obj.optString("summary", "").trim()
                if (summary.isBlank()) continue
                result += IntentSummary(
                    id = id,
                    toolName = toolName,
                    intentLabel = obj.optString("intentLabel", friendlyIntentLabel(toolName)),
                    userUtterance = obj.optString("userUtterance", ""),
                    summary = summary,
                    targetEntityId = obj.optString("targetEntityId", "").takeIf { it.isNotBlank() && it != "null" },
                    status = obj.optString("status", IntentSummary.STATUS_EXECUTED)
                        .takeIf { it in IntentSummary.VALID_STATUSES } ?: IntentSummary.STATUS_EXECUTED,
                    source = obj.optString("source", IntentSummary.SOURCE_TEXT)
                        .takeIf { it in IntentSummary.VALID_SOURCES } ?: IntentSummary.SOURCE_TEXT,
                    keyEntities = parseEntitiesSummary(obj.optString("keyEntitiesSummary", "")),
                    timestampUtc = obj.optLong("timestampUtc", System.currentTimeMillis()),
                    deleted = obj.optBoolean("deleted", false)
                )
            }
            result
        }.onFailure {
            Log.w(TAG, "Failed to decode cached intent history JSON; starting fresh", it)
        }.getOrDefault(emptyList())
    }

    private fun parseEntitiesSummary(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return raw.split(";")
            .mapNotNull { segment ->
                val idx = segment.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                val k = segment.substring(0, idx).trim()
                val v = segment.substring(idx + 1).trim()
                if (k.isNotBlank() && v.isNotBlank()) k to v else null
            }
            .toMap()
    }

    companion object {
        fun friendlyIntentLabel(toolName: String): String = when (toolName) {
            ToolRegistry.CAPTURE_TASK, "create_task" -> "Task"
            ToolRegistry.COMPLETE_TASK -> "Task Done"
            ToolRegistry.CAPTURE_REMINDER, "create_reminder" -> "Reminder"
            ToolRegistry.UPDATE_REMINDER -> "Reminder Update"
            ToolRegistry.CAPTURE_NOTE, "save_note" -> "Note"
            ToolRegistry.CAPTURE_IDEA, "log_idea" -> "Idea"
            ToolRegistry.CAPTURE_SHOPPING_ITEM, "add_shopping_item" -> "Shopping"
            ToolRegistry.RECORD_EXPENSE, "log_expense" -> "Expense"
            ToolRegistry.UPDATE_EXPENSE -> "Expense Update"
            ToolRegistry.START_FOCUS_SESSION -> "Focus Timer"
            ToolRegistry.SEARCH_CONTACT_DIAL -> "Call Contact"
            ToolRegistry.SEARCH_SAVED_ITEMS -> "Vault Search"
            ToolRegistry.DAILY_OVERVIEW, "get_daily_summary" -> "Daily Summary"
            ToolRegistry.BREAK_DOWN_TASK -> "Task Breakdown"
            ToolRegistry.UNDO_OPERATION, "undo_action" -> "Undone Action"
            "web_search" -> "Web Search"
            "remember_about_user" -> "Learned Memory"
            "CLARIFICATION" -> "Clarification"
            "CONVERSATION" -> "Conversation"
            else -> toolName.replace('_', ' ').replaceFirstChar { it.uppercase() }
        }

        /**
         * Formats recent persisted intent summaries chronologically (oldest -> newest)
         * so Gemini AI can accurately resolve pronouns ("it", "that"), corrections
         * ("make that 8 PM", "actually 160 rupees"), and chained follow-up commands.
         */
        fun formatForGeminiContext(
            summaries: List<IntentSummary>,
            timezoneId: String = TimeZone.getDefault().id,
            maxItems: Int = 8
        ): String {
            val active = summaries.filter { !it.deleted }.take(maxItems).reversed()
            if (active.isEmpty()) return "No recent intent summaries."
            val sdf = SimpleDateFormat("dd MMM h:mm a", Locale.US).apply {
                timeZone = TimeZone.getTimeZone(timezoneId)
            }
            return active.mapIndexed { idx, item ->
                val timeLabel = sdf.format(Date(item.timestampUtc))
                val entityPart = item.targetEntityId?.let { " | entityId=$it" }.orEmpty()
                val entitiesPart = item.keyEntitiesSummary.takeIf { it.isNotBlank() }?.let { " | details: $it" }.orEmpty()
                val utterancePart = item.userUtterance.takeIf { it.isNotBlank() }?.let { " | user said: \"${it.take(120)}\"" }.orEmpty()
                "${idx + 1}. [$timeLabel | ${item.status} | ${item.toolName}$entityPart] ${item.summary}$entitiesPart$utterancePart"
            }.joinToString("\n")
        }

        /**
         * Resolves the best matching targetEntityId from persisted intent history when the user
         * issues a follow-up edit or correction (e.g. "actually make that 8 PM" -> latest reminder ID).
         */
        fun findMostRecentEntityId(
            summaries: List<IntentSummary>,
            requestedToolName: String? = null
        ): String? {
            val candidates = summaries.filter {
                !it.deleted &&
                    !it.targetEntityId.isNullOrBlank() &&
                    it.status != IntentSummary.STATUS_UNDONE
            }
            if (candidates.isEmpty()) return null

            val matchingFamily: Set<String> = when (requestedToolName) {
                ToolRegistry.UPDATE_REMINDER, ToolRegistry.CAPTURE_REMINDER, "create_reminder" ->
                    setOf(ToolRegistry.CAPTURE_REMINDER, ToolRegistry.UPDATE_REMINDER, "create_reminder")
                ToolRegistry.UPDATE_EXPENSE, ToolRegistry.RECORD_EXPENSE, "log_expense" ->
                    setOf(ToolRegistry.RECORD_EXPENSE, ToolRegistry.UPDATE_EXPENSE, "log_expense")
                ToolRegistry.COMPLETE_TASK, ToolRegistry.CAPTURE_TASK, "create_task" ->
                    setOf(ToolRegistry.CAPTURE_TASK, ToolRegistry.COMPLETE_TASK, "create_task")
                else -> emptySet()
            }

            if (matchingFamily.isNotEmpty()) {
                candidates.firstOrNull { it.toolName in matchingFamily }?.targetEntityId?.let { return it }
            }
            return candidates.firstOrNull()?.targetEntityId
        }
    }
}
