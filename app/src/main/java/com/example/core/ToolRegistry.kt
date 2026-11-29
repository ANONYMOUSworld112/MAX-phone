package com.example.core

import java.util.UUID

enum class RiskClass(val label: String) {
    READ_ONLY("Read-only"),
    REVERSIBLE_LOCAL_WRITE("Reversible local write"),
    SENSITIVE_DEVICE_ACTION("Sensitive device action")
}

enum class InterruptClass {
    PURE_READ,
    PREPARE_THEN_COMMIT
}

data class ToolSpec(
    val name: String,
    val displayTitle: String,
    val riskClass: RiskClass,
    val interruptClass: InterruptClass,
    val requiresConfirmation: Boolean
)

/**
 * Strict allowlist of registered MAX tools (R06: AI Proposes, Application Disposes).
 * Any tool name outside this registry is rejected 100% of the time.
 */
object ToolRegistry {
    const val CAPTURE_TASK = "capture_task"
    const val COMPLETE_TASK = "complete_task"
    const val DELETE_TASK = "delete_task"
    const val BREAK_DOWN_TASK = "break_down_task"
    const val CAPTURE_REMINDER = "capture_reminder"
    const val UPDATE_REMINDER = "update_reminder"
    const val COMPLETE_REMINDER = "complete_reminder"
    const val SNOOZE_REMINDER = "snooze_reminder"
    const val DELETE_REMINDER = "delete_reminder"
    const val CAPTURE_NOTE = "capture_note"
    const val CAPTURE_IDEA = "capture_idea"
    const val CAPTURE_SHOPPING_ITEM = "capture_shopping_item"
    const val COMPLETE_SHOPPING_ITEM = "complete_shopping_item"
    const val RECORD_EXPENSE = "record_expense"
    const val UPDATE_EXPENSE = "update_expense"
    const val START_FOCUS_SESSION = "start_focus_session"
    const val STOP_FOCUS_SESSION = "stop_focus_session"
    const val SEARCH_SAVED_ITEMS = "search_saved_items"
    const val SEARCH_CONTACT_DIAL = "search_contact_dial"
    const val DAILY_OVERVIEW = "daily_overview"
    const val SEND_DAILY_DIGEST = "send_daily_digest"
    const val WEB_SEARCH = "web_search"
    const val GENERATE_IMAGE = "generate_image"
    const val NAVIGATE_SCREEN = "navigate_screen"
    const val UNDO_OPERATION = "undo_operation"

    val specs: Map<String, ToolSpec> = listOf(
        ToolSpec(CAPTURE_TASK, "Create Task", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, true),
        ToolSpec(COMPLETE_TASK, "Complete Task", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, false),
        ToolSpec(DELETE_TASK, "Delete Task", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, true),
        ToolSpec(BREAK_DOWN_TASK, "Break Down Task", RiskClass.READ_ONLY, InterruptClass.PURE_READ, true),
        ToolSpec(CAPTURE_REMINDER, "Schedule Reminder", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, true),
        ToolSpec(UPDATE_REMINDER, "Update Reminder", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, true),
        ToolSpec(COMPLETE_REMINDER, "Complete Reminder", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, false),
        ToolSpec(SNOOZE_REMINDER, "Snooze Reminder", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, false),
        ToolSpec(DELETE_REMINDER, "Delete Reminder", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, true),
        ToolSpec(CAPTURE_NOTE, "Save Note", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, true),
        ToolSpec(CAPTURE_IDEA, "Log Idea", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, true),
        ToolSpec(CAPTURE_SHOPPING_ITEM, "Add to Shopping", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, true),
        ToolSpec(COMPLETE_SHOPPING_ITEM, "Mark Item Bought", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, false),
        ToolSpec(RECORD_EXPENSE, "Record Expense", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, true),
        ToolSpec(UPDATE_EXPENSE, "Update Expense", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, true),
        ToolSpec(START_FOCUS_SESSION, "Start Focus Timer", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, false),
        ToolSpec(STOP_FOCUS_SESSION, "Stop Focus Timer", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, false),
        ToolSpec(SEARCH_SAVED_ITEMS, "Search Vault", RiskClass.READ_ONLY, InterruptClass.PURE_READ, false),
        ToolSpec(SEARCH_CONTACT_DIAL, "Call Contact", RiskClass.SENSITIVE_DEVICE_ACTION, InterruptClass.PURE_READ, true),
        ToolSpec(DAILY_OVERVIEW, "Daily Briefing", RiskClass.READ_ONLY, InterruptClass.PURE_READ, false),
        ToolSpec(SEND_DAILY_DIGEST, "Send Daily Digest", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, false),
        ToolSpec(WEB_SEARCH, "Web Search", RiskClass.READ_ONLY, InterruptClass.PURE_READ, false),
        ToolSpec(GENERATE_IMAGE, "Generate Image", RiskClass.READ_ONLY, InterruptClass.PURE_READ, false),
        ToolSpec(NAVIGATE_SCREEN, "Open Screen", RiskClass.READ_ONLY, InterruptClass.PURE_READ, false),
        ToolSpec(UNDO_OPERATION, "Undo Last Action", RiskClass.REVERSIBLE_LOCAL_WRITE, InterruptClass.PREPARE_THEN_COMMIT, false)
    ).associateBy { it.name }

    fun validate(proposal: ProposedAction): MaxResult<ToolSpec> {
        val spec = specs[proposal.toolName]
            ?: return MaxResult.Failure(MaxErrors.unregisteredTool(proposal.toolName))

        when (proposal.toolName) {
            CAPTURE_TASK, CAPTURE_NOTE, CAPTURE_IDEA, CAPTURE_SHOPPING_ITEM -> {
                if (proposal.title.isBlank()) {
                    return MaxResult.Failure(MaxErrors.validationFailed("Title cannot be empty for ${spec.displayTitle}."))
                }
            }
            COMPLETE_TASK, DELETE_TASK, COMPLETE_REMINDER, DELETE_REMINDER, COMPLETE_SHOPPING_ITEM -> {
                if (proposal.title.isBlank() && proposal.targetExistingId.isNullOrBlank()) {
                    return MaxResult.Failure(MaxErrors.validationFailed("Specify which item to update for ${spec.displayTitle}."))
                }
            }
            SNOOZE_REMINDER -> {
                if (proposal.title.isBlank() && proposal.targetExistingId.isNullOrBlank()) {
                    return MaxResult.Failure(MaxErrors.validationFailed("Specify which reminder to snooze."))
                }
                val mins = proposal.durationMinutes ?: 15
                if (mins !in 1..1440) {
                    return MaxResult.Failure(MaxErrors.validationFailed("Snooze duration must be between 1 and 1440 minutes."))
                }
            }
            CAPTURE_REMINDER, UPDATE_REMINDER -> {
                if (proposal.title.isBlank() && proposal.toolName == CAPTURE_REMINDER) {
                    return MaxResult.Failure(MaxErrors.validationFailed("Reminder needs a clear title."))
                }
                val trigger = proposal.triggerAtUtc
                if (trigger != null && trigger < System.currentTimeMillis() - 60_000L) {
                    return MaxResult.Failure(MaxErrors.validationFailed("Reminder time appears to be in the past. Please adjust it."))
                }
            }
            RECORD_EXPENSE, UPDATE_EXPENSE -> {
                val amount = proposal.amountInr ?: 0.0
                if (amount <= 0.0 || amount > 10_000_000.0) {
                    return MaxResult.Failure(MaxErrors.validationFailed("Expense amount must be a valid positive number."))
                }
            }
            START_FOCUS_SESSION -> {
                val mins = proposal.durationMinutes ?: 25
                if (mins !in 1..180) {
                    return MaxResult.Failure(MaxErrors.validationFailed("Focus session duration must be between 1 and 180 minutes."))
                }
            }
            SEARCH_CONTACT_DIAL -> {
                if (proposal.contactQuery.isNullOrBlank()) {
                    return MaxResult.Failure(MaxErrors.validationFailed("Specify who you want to call."))
                }
            }
            WEB_SEARCH, GENERATE_IMAGE -> {
                if (proposal.title.isBlank() && proposal.detail.isBlank()) {
                    return MaxResult.Failure(MaxErrors.validationFailed("Provide a prompt or query for ${spec.displayTitle}."))
                }
            }
            NAVIGATE_SCREEN -> {
                if (proposal.title.isBlank() && proposal.detail.isBlank()) {
                    return MaxResult.Failure(MaxErrors.validationFailed("Specify which screen to open."))
                }
            }
        }
        return MaxResult.Success(spec)
    }
}

data class ProposedAction(
    val proposalId: String = UUID.randomUUID().toString(),
    val toolName: String,
    val title: String = "",
    val detail: String = "",
    val category: String = "General",
    val priority: String = "NORMAL",
    val triggerAtUtc: Long? = null,
    val triggerHumanLabel: String = "",
    val recurrenceFreq: String = "NONE",
    val recurrenceInterval: Int = 0,
    val quantity: String = "1",
    val amountInr: Double? = null,
    val merchant: String = "",
    val durationMinutes: Int? = null,
    val contactQuery: String? = null,
    val followUpTarget: String? = null,
    val targetExistingId: String? = null,
    val confidence: Double = 0.9,
    val selected: Boolean = true,
    val validationError: String? = null
)

data class InterpretationPlan(
    val batchId: String = UUID.randomUUID().toString(),
    val assistantReply: String,
    val needsClarification: Boolean = false,
    val clarificationQuestion: String? = null,
    val proposals: List<ProposedAction> = emptyList(),
    val rejectedToolNames: List<String> = emptyList()
)

enum class ActionOutcomeStatus { SUCCEEDED, FAILED, SKIPPED }

data class ActionOutcomeItem(
    val proposalId: String,
    val toolName: String,
    val summary: String,
    val status: ActionOutcomeStatus,
    val operationId: String? = null,
    val reversible: Boolean = false,
    val errorDetail: String? = null
)

data class BatchExecutionResult(
    val batchId: String,
    val headline: String,
    val outcomes: List<ActionOutcomeItem>
) {
    val allSucceeded: Boolean get() = outcomes.isNotEmpty() && outcomes.all { it.status == ActionOutcomeStatus.SUCCEEDED }
    val partialSuccess: Boolean get() = outcomes.any { it.status == ActionOutcomeStatus.SUCCEEDED } &&
        outcomes.any { it.status == ActionOutcomeStatus.FAILED }
}
