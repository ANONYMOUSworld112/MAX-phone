package com.example.data.local

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

import java.util.Locale

private val Context.maxPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "max_prefs")

@Immutable
data class UserPreferences(
    val onboardingComplete: Boolean = false,
    val aiConsentGranted: Boolean = true,
    val privateMode: Boolean = false,
    val ttsSpokenFeedback: Boolean = false,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val themePreference: ThemePreference = ThemePreference.DARK,
    val cloudSyncEnabled: Boolean = false,
    val persistedUserUid: String? = null,
    val persistedUserName: String? = null,
    val persistedUserEmail: String? = null,
    val persistedUserPhotoUrl: String? = null,
    val lastSignedInAtUtc: Long = 0L,
    val dailyDigestEnabled: Boolean = true,
    val dailyDigestHour: Int = 20,
    val dailyDigestMinute: Int = 0,
    val lastDailyDigestSentAtUtc: Long = 0L,
    val useCustomApiKey: Boolean = false,
    val customApiKeyConfigured: Boolean = false,
    val customApiKeyMasked: String = "",
    val customGeminiModel: String = "gemini-3.8-flash",
    val liveHandsFreeBargeIn: Boolean = false,
    val profileName: String = "",
    val profileRole: String = "",
    val profileAssistantStyle: String = "Friendly & Encouraging",
    val profileResponseStyle: String = "Balanced",
    val profilePrimaryGoal: String = "",
    val profileSetupCompleted: Boolean = false
) {
    /**
     * Compact prompt block injected into Gemini Live, Multi-Intent Voice/Text parsing,
     * and Web Search so MAX adapts its personality, tone, and answers to the user.
     */
    fun buildAiProfilePromptBlock(): String {
        val lines = buildList {
            if (profileName.isNotBlank()) add("- Preferred name: ${profileName.trim()}")
            if (profileRole.isNotBlank()) add("- User role / context: ${profileRole.trim()}")
            if (profileAssistantStyle.isNotBlank()) add("- Desired MAX persona & interaction style: ${profileAssistantStyle.trim()}")
            if (profileResponseStyle.isNotBlank()) add("- Preferred response depth: ${profileResponseStyle.trim()}")
            if (profilePrimaryGoal.isNotBlank()) add("- User's current focus / main goal: ${profilePrimaryGoal.trim()}")
        }
        return if (lines.isEmpty()) {
            ""
        } else {
            "User Personalization & Assistant Persona (always tailor your tone, phrasing, and advice to match):\n" +
                lines.joinToString("\n")
        }
    }
}

val ASSISTANT_STYLE_OPTIONS = listOf(
    "Friendly & Encouraging",
    "Concise & Executive",
    "Accountability Coach",
    "Casual & Witty",
    "Detailed & Analytical"
)

val USER_ROLE_OPTIONS = listOf(
    "Student",
    "Developer",
    "Entrepreneur",
    "Working Professional",
    "Designer / Creator",
    "Personal Organizer"
)

val RESPONSE_STYLE_OPTIONS = listOf(
    "Quick & Direct",
    "Balanced",
    "Thorough"
)

fun maskApiKey(raw: String): String {
    val clean = raw.trim()
    if (clean.isBlank()) return ""
    if (clean.length <= 8) return "••••${clean.takeLast(2)}"
    return "${clean.take(4)}••••••${clean.takeLast(4)}"
}

fun formatDigestTimeLabel(hour24: Int, minute: Int): String {
    val safeHour = hour24.coerceIn(0, 23)
    val safeMin = minute.coerceIn(0, 59)
    val amPm = if (safeHour < 12) "AM" else "PM"
    val hour12 = when {
        safeHour == 0 -> 12
        safeHour > 12 -> safeHour - 12
        else -> safeHour
    }
    return String.format(Locale.US, "%d:%02d %s", hour12, safeMin, amPm)
}

class UserPreferencesRepository(private val context: Context) {
    private val localKeyStore by lazy {
        context.applicationContext.getSharedPreferences("max_secure_ai_keys", Context.MODE_PRIVATE)
    }
    private val fastBootStore by lazy {
        context.applicationContext.getSharedPreferences(FAST_BOOT_PREFS, Context.MODE_PRIVATE)
    }

    private object Keys {
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val AI_CONSENT = booleanPreferencesKey("ai_consent_granted")
        val PRIVATE_MODE = booleanPreferencesKey("private_mode")
        val TTS_FEEDBACK = booleanPreferencesKey("tts_spoken_feedback")
        val QUIET_HOURS = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START = intPreferencesKey("quiet_start_hour")
        val QUIET_END = intPreferencesKey("quiet_end_hour")
        val THEME = stringPreferencesKey("theme_preference")
        val CLOUD_SYNC = booleanPreferencesKey("cloud_sync_enabled")
        val USER_UID = stringPreferencesKey("persisted_user_uid")
        val USER_NAME = stringPreferencesKey("persisted_user_name")
        val USER_EMAIL = stringPreferencesKey("persisted_user_email")
        val USER_PHOTO = stringPreferencesKey("persisted_user_photo_url")
        val LAST_SIGNED_IN_UTC = longPreferencesKey("last_signed_in_at_utc")
        val DAILY_DIGEST_ENABLED = booleanPreferencesKey("daily_digest_enabled")
        val DAILY_DIGEST_HOUR = intPreferencesKey("daily_digest_hour")
        val DAILY_DIGEST_MINUTE = intPreferencesKey("daily_digest_minute")
        val LAST_DAILY_DIGEST_SENT_UTC = longPreferencesKey("last_daily_digest_sent_utc")
        val USE_CUSTOM_API_KEY = booleanPreferencesKey("use_custom_api_key")
        val CUSTOM_API_KEY_CONFIGURED = booleanPreferencesKey("custom_api_key_configured")
        val CUSTOM_API_KEY_MASKED = stringPreferencesKey("custom_api_key_masked")
        val CUSTOM_GEMINI_MODEL = stringPreferencesKey("custom_gemini_model")
        val LIVE_HANDS_FREE_BARGE_IN = booleanPreferencesKey("live_hands_free_barge_in")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val PROFILE_ROLE = stringPreferencesKey("profile_role")
        val PROFILE_ASSISTANT_STYLE = stringPreferencesKey("profile_assistant_style")
        val PROFILE_RESPONSE_STYLE = stringPreferencesKey("profile_response_style")
        val PROFILE_PRIMARY_GOAL = stringPreferencesKey("profile_primary_goal")
        val PROFILE_SETUP_COMPLETED = booleanPreferencesKey("profile_setup_completed")
    }

    /**
     * Returns an instant in-memory initial [UserPreferences] snapshot so Frame 1 renders the
     * correct destination (`OnboardingScreen` vs `CommandHomeScreen`) without waiting for DataStore
     * disk I/O and without causing a full-screen teardown on Frame 2.
     */
    fun getInitialPreferencesSnapshot(): UserPreferences {
        cachedInitialPreferences?.let { return it }
        return UserPreferences()
    }

    private fun mirrorToFastBoot(prefs: UserPreferences) {
        cachedInitialPreferences = prefs
        runCatching {
            fastBootStore.edit()
                .putBoolean("onboarding_complete", prefs.onboardingComplete)
                .putBoolean("ai_consent_granted", prefs.aiConsentGranted)
                .putBoolean("private_mode", prefs.privateMode)
                .putString("theme_preference", prefs.themePreference.name)
                .putString("persisted_user_uid", prefs.persistedUserUid)
                .putString("persisted_user_name", prefs.persistedUserName)
                .putString("persisted_user_email", prefs.persistedUserEmail)
                .putBoolean("profile_setup_completed", prefs.profileSetupCompleted)
                .apply()
        }
    }

    val preferencesFlow: Flow<UserPreferences> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        context.maxPrefsDataStore.data.map { prefs ->
            val themeName = prefs[Keys.THEME] ?: ThemePreference.DARK.name
            val theme = ThemePreference.entries.firstOrNull { it.name == themeName } ?: ThemePreference.DARK
            val hasLocalKey = getCustomApiKey().isNotBlank()
            UserPreferences(
                onboardingComplete = prefs[Keys.ONBOARDING_COMPLETE] ?: false,
                aiConsentGranted = prefs[Keys.AI_CONSENT] ?: true,
                privateMode = prefs[Keys.PRIVATE_MODE] ?: false,
                ttsSpokenFeedback = prefs[Keys.TTS_FEEDBACK] ?: false,
                quietHoursEnabled = prefs[Keys.QUIET_HOURS] ?: true,
                quietStartHour = prefs[Keys.QUIET_START] ?: 22,
                quietEndHour = prefs[Keys.QUIET_END] ?: 7,
                themePreference = theme,
                cloudSyncEnabled = prefs[Keys.CLOUD_SYNC] ?: false,
                persistedUserUid = prefs[Keys.USER_UID],
                persistedUserName = prefs[Keys.USER_NAME],
                persistedUserEmail = prefs[Keys.USER_EMAIL],
                persistedUserPhotoUrl = prefs[Keys.USER_PHOTO],
                lastSignedInAtUtc = prefs[Keys.LAST_SIGNED_IN_UTC] ?: 0L,
                dailyDigestEnabled = prefs[Keys.DAILY_DIGEST_ENABLED] ?: true,
                dailyDigestHour = (prefs[Keys.DAILY_DIGEST_HOUR] ?: 20).coerceIn(0, 23),
                dailyDigestMinute = (prefs[Keys.DAILY_DIGEST_MINUTE] ?: 0).coerceIn(0, 59),
                lastDailyDigestSentAtUtc = prefs[Keys.LAST_DAILY_DIGEST_SENT_UTC] ?: 0L,
                useCustomApiKey = (prefs[Keys.USE_CUSTOM_API_KEY] ?: false) && hasLocalKey,
                customApiKeyConfigured = (prefs[Keys.CUSTOM_API_KEY_CONFIGURED] ?: false) && hasLocalKey,
                customApiKeyMasked = if (hasLocalKey) (prefs[Keys.CUSTOM_API_KEY_MASKED] ?: maskApiKey(getCustomApiKey())) else "",
                customGeminiModel = prefs[Keys.CUSTOM_GEMINI_MODEL]?.takeIf { it.isNotBlank() } ?: "gemini-3.8-flash",
                liveHandsFreeBargeIn = prefs[Keys.LIVE_HANDS_FREE_BARGE_IN] ?: false,
                profileName = prefs[Keys.PROFILE_NAME].orEmpty(),
                profileRole = prefs[Keys.PROFILE_ROLE].orEmpty(),
                profileAssistantStyle = prefs[Keys.PROFILE_ASSISTANT_STYLE]?.takeIf { it.isNotBlank() } ?: "Friendly & Encouraging",
                profileResponseStyle = prefs[Keys.PROFILE_RESPONSE_STYLE]?.takeIf { it.isNotBlank() } ?: "Balanced",
                profilePrimaryGoal = prefs[Keys.PROFILE_PRIMARY_GOAL].orEmpty(),
                profileSetupCompleted = prefs[Keys.PROFILE_SETUP_COMPLETED] ?: false
            ).also { snapshot ->
                mirrorToFastBoot(snapshot)
            }
        }.flowOn(Dispatchers.IO)
    }

    suspend fun completeOnboarding(aiConsent: Boolean) {
        val current = cachedInitialPreferences ?: UserPreferences()
        mirrorToFastBoot(current.copy(onboardingComplete = true, aiConsentGranted = aiConsent))
        context.maxPrefsDataStore.edit {
            it[Keys.ONBOARDING_COMPLETE] = true
            it[Keys.AI_CONSENT] = aiConsent
        }
    }

    suspend fun saveUserProfile(
        name: String,
        role: String,
        assistantStyle: String,
        responseStyle: String,
        primaryGoal: String
    ) {
        context.maxPrefsDataStore.edit {
            it[Keys.PROFILE_NAME] = name.trim().take(80)
            it[Keys.PROFILE_ROLE] = role.trim().take(80)
            it[Keys.PROFILE_ASSISTANT_STYLE] = assistantStyle.trim().ifBlank { "Friendly & Encouraging" }.take(80)
            it[Keys.PROFILE_RESPONSE_STYLE] = responseStyle.trim().ifBlank { "Balanced" }.take(40)
            it[Keys.PROFILE_PRIMARY_GOAL] = primaryGoal.trim().take(240)
            it[Keys.PROFILE_SETUP_COMPLETED] = true
        }
    }

    suspend fun setAiConsent(granted: Boolean) {
        context.maxPrefsDataStore.edit { it[Keys.AI_CONSENT] = granted }
    }

    suspend fun setPrivateMode(enabled: Boolean) {
        context.maxPrefsDataStore.edit { it[Keys.PRIVATE_MODE] = enabled }
    }

    suspend fun setTtsFeedback(enabled: Boolean) {
        context.maxPrefsDataStore.edit { it[Keys.TTS_FEEDBACK] = enabled }
    }

    suspend fun setQuietHours(enabled: Boolean, startHour: Int = 22, endHour: Int = 7) {
        context.maxPrefsDataStore.edit {
            it[Keys.QUIET_HOURS] = enabled
            it[Keys.QUIET_START] = startHour
            it[Keys.QUIET_END] = endHour
        }
    }

    suspend fun setDailyDigestEnabled(enabled: Boolean) {
        context.maxPrefsDataStore.edit {
            it[Keys.DAILY_DIGEST_ENABLED] = enabled
        }
    }

    suspend fun setDailyDigestTime(hour: Int, minute: Int) {
        context.maxPrefsDataStore.edit {
            it[Keys.DAILY_DIGEST_HOUR] = hour.coerceIn(0, 23)
            it[Keys.DAILY_DIGEST_MINUTE] = minute.coerceIn(0, 59)
            it[Keys.DAILY_DIGEST_ENABLED] = true
        }
    }

    suspend fun recordDailyDigestSent(timestampUtc: Long = System.currentTimeMillis()) {
        context.maxPrefsDataStore.edit {
            it[Keys.LAST_DAILY_DIGEST_SENT_UTC] = timestampUtc
        }
    }

    suspend fun saveCustomApiKey(
        apiKey: String,
        modelName: String = "gemini-3.8-flash",
        enableCustomKey: Boolean = true
    ) {
        val clean = apiKey.trim()
        val safeModel = modelName.trim().ifBlank { "gemini-3.8-flash" }
        if (clean.isBlank()) {
            clearCustomApiKey()
            return
        }
        localKeyStore.edit().putString(LOCAL_KEY_PREF, clean).apply()
        context.maxPrefsDataStore.edit {
            it[Keys.CUSTOM_API_KEY_CONFIGURED] = true
            it[Keys.CUSTOM_API_KEY_MASKED] = maskApiKey(clean)
            it[Keys.CUSTOM_GEMINI_MODEL] = safeModel
            it[Keys.USE_CUSTOM_API_KEY] = enableCustomKey
        }
    }

    fun getCustomApiKey(): String = localKeyStore.getString(LOCAL_KEY_PREF, "").orEmpty().trim()

    suspend fun setUseCustomApiKey(enabled: Boolean) {
        val hasKey = getCustomApiKey().isNotBlank()
        context.maxPrefsDataStore.edit {
            it[Keys.USE_CUSTOM_API_KEY] = enabled && hasKey
        }
    }

    suspend fun setCustomGeminiModel(modelName: String) {
        val safeModel = modelName.trim().ifBlank { "gemini-3.8-flash" }
        context.maxPrefsDataStore.edit {
            it[Keys.CUSTOM_GEMINI_MODEL] = safeModel
        }
    }

    suspend fun clearCustomApiKey() {
        localKeyStore.edit().remove(LOCAL_KEY_PREF).apply()
        context.maxPrefsDataStore.edit {
            it[Keys.USE_CUSTOM_API_KEY] = false
            it[Keys.CUSTOM_API_KEY_CONFIGURED] = false
            it.remove(Keys.CUSTOM_API_KEY_MASKED)
        }
    }

    suspend fun setLiveHandsFreeBargeIn(enabled: Boolean) {
        context.maxPrefsDataStore.edit {
            it[Keys.LIVE_HANDS_FREE_BARGE_IN] = enabled
        }
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        context.maxPrefsDataStore.edit { it[Keys.THEME] = preference.name }
    }

    suspend fun setCloudSyncEnabled(enabled: Boolean) {
        context.maxPrefsDataStore.edit { it[Keys.CLOUD_SYNC] = enabled }
    }

    suspend fun savePersistedUserSession(
        uid: String,
        displayName: String?,
        email: String?,
        photoUrl: String?
    ) {
        context.maxPrefsDataStore.edit {
            it[Keys.USER_UID] = uid
            if (!displayName.isNullOrBlank()) it[Keys.USER_NAME] = displayName else it.remove(Keys.USER_NAME)
            if (!email.isNullOrBlank()) it[Keys.USER_EMAIL] = email else it.remove(Keys.USER_EMAIL)
            if (!photoUrl.isNullOrBlank()) it[Keys.USER_PHOTO] = photoUrl else it.remove(Keys.USER_PHOTO)
            it[Keys.LAST_SIGNED_IN_UTC] = System.currentTimeMillis()
            it[Keys.CLOUD_SYNC] = true
        }
    }

    suspend fun clearPersistedUserSession() {
        context.maxPrefsDataStore.edit {
            it.remove(Keys.USER_UID)
            it.remove(Keys.USER_NAME)
            it.remove(Keys.USER_EMAIL)
            it.remove(Keys.USER_PHOTO)
            it.remove(Keys.LAST_SIGNED_IN_UTC)
            it[Keys.CLOUD_SYNC] = false
        }
    }

    companion object {
        private const val LOCAL_KEY_PREF = "gemini_personal_api_key"
        private const val FAST_BOOT_PREFS = "max_fast_boot_prefs"

        @Volatile
        private var cachedInitialPreferences: UserPreferences? = null

        /**
         * Preloads fast-boot preferences on a background [Dispatchers.IO] thread during
         * [com.example.MaxApplication.onCreate] so [getInitialPreferencesSnapshot] is instant on the main thread.
         */
        fun preloadInitialSnapshot(context: Context): UserPreferences {
            cachedInitialPreferences?.let { return it }
            val store = context.applicationContext.getSharedPreferences(FAST_BOOT_PREFS, Context.MODE_PRIVATE)
            val themeName = store.getString("theme_preference", ThemePreference.DARK.name) ?: ThemePreference.DARK.name
            val theme = ThemePreference.entries.firstOrNull { it.name == themeName } ?: ThemePreference.DARK
            val snapshot = UserPreferences(
                onboardingComplete = store.getBoolean("onboarding_complete", false),
                aiConsentGranted = store.getBoolean("ai_consent_granted", true),
                privateMode = store.getBoolean("private_mode", false),
                themePreference = theme,
                persistedUserUid = store.getString("persisted_user_uid", null),
                persistedUserName = store.getString("persisted_user_name", null),
                persistedUserEmail = store.getString("persisted_user_email", null),
                profileSetupCompleted = store.getBoolean("profile_setup_completed", false)
            )
            cachedInitialPreferences = snapshot
            return snapshot
        }
    }
}
