package com.example.platform

import android.content.Context
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.example.platform.ReminderScheduler

private const val FOCUS_ALERT_TAG = "FocusAlertHelper"

/**
 * Triggers unmistakable multi-sensory alerts when a Pomodoro focus or break cycle finishes:
 * - High-priority Android notification (via ReminderScheduler)
 * - Gentle tactile vibration pattern
 * - Short notification chime (automatically suppressed when Private Mode is enabled)
 */
object FocusAlertHelper {

    fun triggerCompletionAlert(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        privateMode: Boolean
    ) {
        ReminderScheduler.showActivityMonitorNotification(
            context = context,
            notificationId = notificationId,
            title = title,
            body = message,
            urgent = true
        )
        vibrateCompletionPattern(context)
        if (!privateMode) {
            playCompletionChime(context)
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateCompletionPattern(context: Context) {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return
            val timings = longArrayOf(0L, 220L, 140L, 220L, 140L, 380L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amplitudes = intArrayOf(0, 180, 0, 180, 0, 230)
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                vibrator.vibrate(timings, -1)
            }
        }.onFailure {
            Log.w(FOCUS_ALERT_TAG, "Vibration unavailable on this device", it)
        }
    }

    private fun playCompletionChime(context: Context) {
        val playedRingtone = runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            val ringtone = uri?.let { RingtoneManager.getRingtone(context.applicationContext, it) }
            if (ringtone != null) {
                ringtone.play()
                true
            } else {
                false
            }
        }.getOrDefault(false)

        if (!playedRingtone) {
            runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
                tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 500)
            }.onFailure {
                Log.w(FOCUS_ALERT_TAG, "Completion chime unavailable on this device", it)
            }
        }
    }
}
