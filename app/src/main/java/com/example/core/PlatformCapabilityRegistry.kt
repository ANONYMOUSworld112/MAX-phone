package com.example.core

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

enum class PlatformCapability(val title: String, val honestNote: String) {
    IN_APP_VOICE(
        "In-App Voice Capture",
        "Uses Android SpeechRecognizer while MAX is open. Always-on wake word is intentionally not promised."
    ),
    NOTIFICATIONS(
        "Actionable Reminders",
        "Scheduled locally via AlarmManager. Delivery can still be affected by OEM battery savers."
    ),
    EXACT_ALARMS(
        "Exact Alarm Timing",
        "Uses exact alarms when permitted; falls back gracefully to inexact scheduling otherwise."
    ),
    CONTACTS_LOOKUP(
        "Contact Search & Disambiguation",
        "Reads matching contacts only after permission; always asks if multiple contacts match."
    ),
    NATIVE_DIALER(
        "Native Dialer Handoff",
        "Opens the Android dialer with the chosen number so you always confirm the call."
    ),
    PHONEX_BRIDGE(
        "PHONEX Ecosystem Bridge",
        "Reserved capability seam. No proprietary hardware APIs active on stock Android."
    )
}

data class CapabilityStatus(
    val capability: PlatformCapability,
    val available: Boolean,
    val detail: String
)

/**
 * Reserved PHONEX ecosystem seam (Section 6.5).
 * MAX runs completely independently on stock Android via NoOpPhonexBridge.
 */
interface PhonexBridgePort {
    val isConnected: Boolean
    fun supportedExtensionKeys(): Set<String>
}

class NoOpPhonexBridge : PhonexBridgePort {
    override val isConnected: Boolean = false
    override fun supportedExtensionKeys(): Set<String> = emptySet()
}

class PlatformCapabilityRegistry(
    private val context: Context,
    private val phonexBridge: PhonexBridgePort = NoOpPhonexBridge()
) {
    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasNotificationPermission(): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun canScheduleExactAlarms(): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    private val cachedSpeechAvailable: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) {
        runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
    }

    private val cachedDialerAvailable: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) {
        runCatching {
            val intent = Intent(Intent.ACTION_DIAL)
            intent.resolveActivity(context.packageManager) != null
        }.getOrDefault(true)
    }

    fun isSpeechRecognitionAvailable(): Boolean = cachedSpeechAvailable

    fun isDialerAvailable(): Boolean = cachedDialerAvailable

    fun defaultSnapshot(): List<CapabilityStatus> = listOf(
        CapabilityStatus(
            PlatformCapability.IN_APP_VOICE,
            true,
            "Available (Mic requested on tap)"
        ),
        CapabilityStatus(
            PlatformCapability.NOTIFICATIONS,
            true,
            "Enabled"
        ),
        CapabilityStatus(
            PlatformCapability.EXACT_ALARMS,
            true,
            "Exact timing active"
        ),
        CapabilityStatus(
            PlatformCapability.CONTACTS_LOOKUP,
            false,
            "Requested on first contact search"
        ),
        CapabilityStatus(
            PlatformCapability.NATIVE_DIALER,
            true,
            "ACTION_DIAL handoff supported"
        ),
        CapabilityStatus(
            PlatformCapability.PHONEX_BRIDGE,
            phonexBridge.isConnected,
            if (phonexBridge.isConnected) "Connected" else "No-op stock Android mode"
        )
    )

    fun snapshot(): List<CapabilityStatus> {
        val speechAvailable = isSpeechRecognitionAvailable()
        val micGranted = hasMicPermission()
        val notifGranted = hasNotificationPermission()
        val exactAlarmsGranted = canScheduleExactAlarms()
        val contactsGranted = hasContactsPermission()
        val dialerAvailable = isDialerAvailable()
        val phonexConnected = phonexBridge.isConnected

        return listOf(
            CapabilityStatus(
                PlatformCapability.IN_APP_VOICE,
                speechAvailable,
                if (speechAvailable) {
                    if (micGranted) "Ready (Mic granted)" else "Available (Mic requested on tap)"
                } else {
                    "Speech service unavailable on this device — text capture ready"
                }
            ),
            CapabilityStatus(
                PlatformCapability.NOTIFICATIONS,
                notifGranted,
                if (notifGranted) "Enabled" else "Permission needed for reminder alerts"
            ),
            CapabilityStatus(
                PlatformCapability.EXACT_ALARMS,
                exactAlarmsGranted,
                if (exactAlarmsGranted) "Exact timing active" else "Using standard inexact alarm fallback"
            ),
            CapabilityStatus(
                PlatformCapability.CONTACTS_LOOKUP,
                contactsGranted,
                if (contactsGranted) "Contacts access granted" else "Requested on first contact search"
            ),
            CapabilityStatus(
                PlatformCapability.NATIVE_DIALER,
                dialerAvailable,
                if (dialerAvailable) "ACTION_DIAL handoff supported" else "No dialer app found"
            ),
            CapabilityStatus(
                PlatformCapability.PHONEX_BRIDGE,
                phonexConnected,
                if (phonexConnected) "Connected" else "No-op stock Android mode"
            )
        )
    }
}
