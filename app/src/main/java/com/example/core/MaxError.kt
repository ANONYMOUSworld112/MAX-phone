package com.example.core

import java.util.UUID

enum class ErrorCategory {
    VALIDATION,
    POLICY,
    PERMISSION,
    PLATFORM,
    NETWORK,
    PROVIDER_AI,
    AUTH,
    CONFLICT,
    EXECUTION,
    DATA,
    INTERNAL
}

enum class RetryPolicy {
    NO,
    SAFE_RETRY,
    USER_ACTION
}

enum class RecoveryAction {
    RETRY,
    OPEN_SETTINGS,
    REAUTHORIZE,
    EDIT_FIELD,
    UNDO,
    USE_MANUAL_FORM
}

data class MaxError(
    val code: String,
    val category: ErrorCategory,
    val retryPolicy: RetryPolicy,
    val userMessage: String,
    val dataChanged: Boolean = false,
    val recoveryActions: List<RecoveryAction> = emptyList(),
    val correlationId: String = UUID.randomUUID().toString().take(8),
    val technicalDetail: String? = null
)

sealed interface MaxResult<out T> {
    data class Success<T>(val data: T) : MaxResult<T>
    data class Failure(val error: MaxError) : MaxResult<Nothing>
}

object MaxErrors {
    fun busy(queueDepth: Int) = MaxError(
        code = "MAX-E-EXEC-001",
        category = ErrorCategory.EXECUTION,
        retryPolicy = RetryPolicy.SAFE_RETRY,
        userMessage = "MAX is finishing your current action. Queue is full ($queueDepth).",
        recoveryActions = listOf(RecoveryAction.RETRY)
    )

    fun interrupted(reason: String) = MaxError(
        code = "MAX-E-EXEC-002",
        category = ErrorCategory.EXECUTION,
        retryPolicy = RetryPolicy.NO,
        userMessage = "Action stopped before making changes.",
        dataChanged = false,
        technicalDetail = "Interrupt reason: $reason"
    )

    fun fenced() = MaxError(
        code = "MAX-E-EXEC-004",
        category = ErrorCategory.EXECUTION,
        retryPolicy = RetryPolicy.SAFE_RETRY,
        userMessage = "Another action updated state first. Please retry.",
        recoveryActions = listOf(RecoveryAction.RETRY)
    )

    fun unregisteredTool(toolName: String) = MaxError(
        code = "MAX-E-POLICY-001",
        category = ErrorCategory.POLICY,
        retryPolicy = RetryPolicy.NO,
        userMessage = "MAX blocked an unsupported action proposal. Nothing was changed.",
        technicalDetail = "Unregistered tool rejected: $toolName"
    )

    fun validationFailed(reason: String) = MaxError(
        code = "MAX-E-VAL-001",
        category = ErrorCategory.VALIDATION,
        retryPolicy = RetryPolicy.USER_ACTION,
        userMessage = reason,
        recoveryActions = listOf(RecoveryAction.EDIT_FIELD)
    )

    fun aiConsentRequired() = MaxError(
        code = "MAX-E-POLICY-002",
        category = ErrorCategory.POLICY,
        retryPolicy = RetryPolicy.USER_ACTION,
        userMessage = "Enable Cloud AI Processing in Privacy Center to interpret natural-language commands, or use manual forms offline.",
        recoveryActions = listOf(RecoveryAction.OPEN_SETTINGS, RecoveryAction.USE_MANUAL_FORM)
    )

    fun aiOfflineOrFailed(detail: String?) = MaxError(
        code = "MAX-E-AI-001",
        category = ErrorCategory.PROVIDER_AI,
        retryPolicy = RetryPolicy.SAFE_RETRY,
        userMessage = "Could not reach Gemini right now. Your local tasks, reminders, notes, and tools remain fully usable offline.",
        recoveryActions = listOf(RecoveryAction.RETRY, RecoveryAction.USE_MANUAL_FORM),
        technicalDetail = detail
    )

    fun aiTimeout() = MaxError(
        code = "MAX-E-AI-002",
        category = ErrorCategory.PROVIDER_AI,
        retryPolicy = RetryPolicy.SAFE_RETRY,
        userMessage = "Interpretation took too long and timed out. Nothing was changed.",
        recoveryActions = listOf(RecoveryAction.RETRY, RecoveryAction.USE_MANUAL_FORM),
        technicalDetail = "Timeout exceeded 60s window"
    )

    fun permissionMissing(permissionLabel: String) = MaxError(
        code = "MAX-E-PERM-001",
        category = ErrorCategory.PERMISSION,
        retryPolicy = RetryPolicy.USER_ACTION,
        userMessage = "$permissionLabel permission is needed for this action.",
        recoveryActions = listOf(RecoveryAction.OPEN_SETTINGS)
    )

    fun dataFailure(message: String, detail: String? = null) = MaxError(
        code = "MAX-E-DATA-001",
        category = ErrorCategory.DATA,
        retryPolicy = RetryPolicy.SAFE_RETRY,
        userMessage = message,
        recoveryActions = listOf(RecoveryAction.RETRY),
        technicalDetail = detail
    )
}
