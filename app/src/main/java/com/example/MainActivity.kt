package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.core.extractAndScrubDebugToken
import com.example.data.local.MaxDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.GoogleAuthHelper
import com.example.platform.ReminderScheduler
import com.example.ui.MaxApp
import com.example.ui.MaxViewModel
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Critical-path main-thread setup only: edge-to-edge window + Compose root.
        val debugToken = extractAndScrubDebugToken(intent)
        enableEdgeToEdge()
        setContent {
            val viewModel: MaxViewModel = viewModel()
            MaxApp(viewModel = viewModel)
        }

        // Wait until the first frame is posted before launching non-essential Firebase,
        // Room database warmup, font caching, and system-level initialization on Dispatchers.IO.
        window.decorView.post {
            scheduleBackgroundStartup(debugToken)
        }
    }

    private fun scheduleBackgroundStartup(debugToken: String?) {
        val appContext = applicationContext
        val shouldRunFullBootstrap = backgroundBootstrapScheduled.compareAndSet(false, true)
        if (!shouldRunFullBootstrap && debugToken == null) return

        lifecycleScope.launch(Dispatchers.IO) {
            // Give the first Compose measure/layout/draw pass exclusive CPU priority.
            delay(250L)

            if (shouldRunFullBootstrap) {
                runCatching { UserPreferencesRepository.preloadInitialSnapshot(appContext) }
                runCatching {
                    ResourcesCompat.getFont(appContext, R.font.space_grotesk)
                    ResourcesCompat.getFont(appContext, R.font.plus_jakarta_sans)
                    ResourcesCompat.getFont(appContext, R.font.jetbrains_mono)
                }
            }

            // Secondary Firebase services (App Check & FirebaseAuth)
            runCatching {
                if (FirebaseApp.getApps(appContext).isEmpty()) {
                    FirebaseApp.initializeApp(appContext)
                }
                configureAppCheck(appContext, explicitDebugToken = debugToken)
            }

            if (shouldRunFullBootstrap) {
                runCatching { GoogleAuthHelper.ensureAuthInitialized(appContext) }
                // Warm up Room SQLite connection & schema off the main thread
                runCatching { MaxDatabase.getInstance(appContext).openHelper.readableDatabase }
                runCatching { ReminderScheduler.ensureNotificationChannels(appContext) }
            }
        }
    }

    companion object {
        private val backgroundBootstrapScheduled = AtomicBoolean(false)
    }
}
