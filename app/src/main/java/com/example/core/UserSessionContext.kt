package com.example.core

import com.google.firebase.auth.FirebaseUser

/**
 * Immutable snapshot of the authenticated Firebase Auth user session (or Guest Mode),
 * persisted across app launches and injected into every AI conversation context.
 */
data class UserSessionContext(
    val uid: String? = null,
    val displayName: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val isSignedIn: Boolean = false,
    val lastSignedInAtUtc: Long = 0L
) {
    val firstName: String?
        get() = displayName?.trim()?.substringBefore(" ")?.takeIf { it.isNotBlank() }

    /**
     * Compact, privacy-conscious prompt block injected into Gemini Live, Command Interpretation,
     * Self-Learning Reflection, and Google Search Grounding.
     */
    fun toAiConversationContext(): String {
        if (!isSignedIn || uid.isNullOrBlank()) {
            return "User session: Local Guest Mode (not signed in with Google; records are stored locally on-device)."
        }
        val namePart = displayName?.takeIf { it.isNotBlank() } ?: "Signed-in User"
        val emailPart = email?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        return "Authenticated Google user session (persisted & cloud-synced): $namePart$emailPart. " +
            "Address them naturally by their first name (${firstName ?: namePart}) when warm or helpful, and maintain continuity across sessions."
    }

    companion object {
        fun fromFirebaseUser(user: FirebaseUser?, lastSignedInAtUtc: Long = System.currentTimeMillis()): UserSessionContext {
            if (user == null) return UserSessionContext()
            return UserSessionContext(
                uid = user.uid,
                displayName = user.displayName?.takeIf { it.isNotBlank() },
                email = user.email?.takeIf { it.isNotBlank() },
                photoUrl = user.photoUrl?.toString()?.takeIf { it.isNotBlank() },
                isSignedIn = true,
                lastSignedInAtUtc = lastSignedInAtUtc
            )
        }
    }
}
