package com.example.core

import android.annotation.SuppressLint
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

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

@Volatile
private var appCheckConfigured = false

@SuppressLint("ApplySharedPref")
fun configureAppCheck(context: Context, intent: Intent?) {
    val appContext = context.applicationContext
    try {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }

        if (!appCheckConfigured) {
            if (BuildConfig.DEBUG) {
                val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
                if (!debugToken.isNullOrEmpty()) {
                    // Scrub the token from the Activity Intent immediately so it cannot be leaked or re-logged.
                    runCatching { intent.removeExtra(DEBUG_TOKEN_EXTRA) }
                    val persistenceKey = FirebaseApp.getInstance().persistenceKey
                    val prefs = appContext.getSharedPreferences(
                        "$DEBUG_STORE_PREFIX$persistenceKey",
                        Context.MODE_PRIVATE
                    )
                    // Synchronous commit is required before DebugAppCheckProviderFactory reads it.
                    prefs.edit(commit = true) {
                        putString(DEBUG_SECRET_KEY, debugToken)
                    }
                    Log.d(TAG, "App Check debug secret configured.")
                }

                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
            } else {
                // Production builds strictly exclude DebugAppCheckProviderFactory and use attestation provider.
                runCatching { intent?.removeExtra(DEBUG_TOKEN_EXTRA) }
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

        // Initialize the shared FirebaseAuth instance right after FirebaseApp & AppCheck
        // so downstream services (Firestore/UI) never trigger "getAuth() called before any FirebaseAuth instance was initialized".
        GoogleAuthHelper.ensureAuthInitialized(appContext)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

