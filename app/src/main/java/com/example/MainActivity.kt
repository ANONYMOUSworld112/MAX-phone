package com.example

import android.os.Bundle
import android.os.Trace
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.data.local.MaxDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.GoogleAuthHelper
import com.example.platform.ReminderScheduler
import com.example.ui.MaxApp
import com.example.ui.MaxViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        Trace.beginSection("MaxApp.activityCreate")
        try {
            super.onCreate(savedInstanceState)

            // STEP 1: Configure App Check with launch intent BEFORE setContent, ViewModels,
            // or any Firebase operations so Firebase AI Logic attestation succeeds immediately.
            configureAppCheck(this, intent)

            // STEP 2: Critical-path UI setup
            enableEdgeToEdge()
            setContent {
                val viewModel: MaxViewModel = viewModel()
                MaxApp(viewModel = viewModel)
            }

            // STEP 3: Defer non-essential Room database warmup, font caching, and system-level
            // initialization to Dispatchers.IO after the first frame is posted.
            window.decorView.post {
                scheduleBackgroundStartup()
            }
        } finally {
            Trace.endSection()
        }
    }

    private fun scheduleBackgroundStartup() {
        val appContext = applicationContext
        if (!backgroundBootstrapScheduled.compareAndSet(false, true)) return

        lifecycleScope.launch(Dispatchers.IO) {
            // Give the first Compose measure/layout/draw pass exclusive CPU priority.
            delay(250L)

            Trace.beginSection("MaxApp.backgroundStartupIO")
            try {
                runCatching { UserPreferencesRepository.preloadInitialSnapshot(appContext) }
                runCatching {
                    ResourcesCompat.getFont(appContext, R.font.space_grotesk)
                    ResourcesCompat.getFont(appContext, R.font.plus_jakarta_sans)
                    ResourcesCompat.getFont(appContext, R.font.jetbrains_mono)
                }
                runCatching { GoogleAuthHelper.ensureAuthInitialized(appContext) }
                // Warm up Room SQLite connection & schema off the main thread
                runCatching { MaxDatabase.getInstance(appContext).openHelper.readableDatabase }
                runCatching { ReminderScheduler.ensureNotificationChannels(appContext) }
            } finally {
                Trace.endSection()
            }
        }
    }

    companion object {
        private val backgroundBootstrapScheduled = AtomicBoolean(false)
    }
}
