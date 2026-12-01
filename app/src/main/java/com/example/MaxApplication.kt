package com.example

import android.app.Application
import android.os.Trace
import com.example.data.local.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application-level startup coordinator for MAX.
 *
 * Keeps [onCreate] strictly lightweight on the main thread and avoids CPU/Binder contention
 * with Frame 1 rendering. Secondary Firebase services, Room database warm-up queries, and
 * system-level initialization are deferred to [Dispatchers.IO] after the first frame is posted.
 */
class MaxApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        Trace.beginSection("MaxApp.applicationCreate")
        try {
            super.onCreate()
            // Only warm the tiny fast-boot preference snapshot early on Dispatchers.IO.
            appScope.launch {
                runCatching { UserPreferencesRepository.preloadInitialSnapshot(this@MaxApplication) }
            }
        } finally {
            Trace.endSection()
        }
    }
}
