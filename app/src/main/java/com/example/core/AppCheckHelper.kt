package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.edit
import com.example.BuildConfig
import com.example.R
import com.example.data.remote.GoogleAuthHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.util.UUID

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val ROTATION_PREFS = "max_appcheck_security_state"
private const val KEY_ROTATED_COMPROMISED_TOKEN_V2 = "rotated_compromised_debug_token_v2"

@Volatile
private var appCheckConfigured = false

/**
 * Extracts and scrubs any debug token extra from the incoming launch [Intent] on the main thread
 * in O(1) without performing disk I/O or Firebase initialization on the UI thread.
 */
fun extractAndScrubDebugToken(intent: Intent?): String? {
    if (intent == null) return null
    val token = runCatching { intent.getStringExtra(DEBUG_TOKEN_EXTRA) }.getOrNull()
    if (!token.isNullOrEmpty()) {
        runCatching { intent.removeExtra(DEBUG_TOKEN_EXTRA) }
    }
    return token?.takeIf { it.isNotBlank() }
}

/**
 * Configures FirebaseApp, Firebase App Check, and FirebaseAuth.
 * Safe to invoke from a background [kotlinx.coroutines.Dispatchers.IO] coroutine so startup frames
 * never block on SharedPreferences disk reads or provider installation.
 */
@Synchronized
fun configureAppCheck(context: Context, intent: Intent? = null, explicitDebugToken: String? = null) {
    val appContext = context.applicationContext
    try {
        val incomingToken = explicitDebugToken ?: extractAndScrubDebugToken(intent)

        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }

        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val debugStore = appContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val securityPrefs = appContext.getSharedPreferences(ROTATION_PREFS, Context.MODE_PRIVATE)

            if (!incomingToken.isNullOrEmpty()) {
                val existingSecret = debugStore.getString(DEBUG_SECRET_KEY, null)
                if (existingSecret != incomingToken) {
                    debugStore.edit { putString(DEBUG_SECRET_KEY, incomingToken) }
                }
                securityPrefs.edit { putBoolean(KEY_ROTATED_COMPROMISED_TOKEN_V2, true) }
            } else if (!securityPrefs.getBoolean(KEY_ROTATED_COMPROMISED_TOKEN_V2, false)) {
                // Rotate any previously persisted debug token that was exposed in shared Logcat logs.
                debugStore.edit { putString(DEBUG_SECRET_KEY, UUID.randomUUID().toString()) }
                securityPrefs.edit { putBoolean(KEY_ROTATED_COMPROMISED_TOKEN_V2, true) }
            }
        }

        if (!appCheckConfigured) {
            if (BuildConfig.DEBUG) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
            } else {
                val siteKey = runCatching { appContext.getString(R.string.recaptcha_site_key) }.getOrNull().orEmpty()
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                } else {
                    Log.e(TAG, "Production App Check attestation key is missing.")
                }
            }
            appCheckConfigured = true
        }

        GoogleAuthHelper.ensureAuthInitialized(appContext)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
