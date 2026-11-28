package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.maxPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "max_prefs")

data class UserPreferences(
    val onboardingComplete: Boolean = false,
    val aiConsentGranted: Boolean = true,
    val privateMode: Boolean = false,
    val ttsSpokenFeedback: Boolean = false,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val cloudSyncEnabled: Boolean = false,
    val persistedUserUid: String? = null,
    val persistedUserName: String? = null,
    val persistedUserEmail: String? = null,
    val persistedUserPhotoUrl: String? = null,
    val lastSignedInAtUtc: Long = 0L
)

class UserPreferencesRepository(private val context: Context) {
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
    }

    val preferencesFlow: Flow<UserPreferences> = context.maxPrefsDataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME] ?: ThemePreference.SYSTEM.name
        val theme = ThemePreference.entries.firstOrNull { it.name == themeName } ?: ThemePreference.SYSTEM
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
            lastSignedInAtUtc = prefs[Keys.LAST_SIGNED_IN_UTC] ?: 0L
        )
    }

    suspend fun completeOnboarding(aiConsent: Boolean) {
        context.maxPrefsDataStore.edit {
            it[Keys.ONBOARDING_COMPLETE] = true
            it[Keys.AI_CONSENT] = aiConsent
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
}
