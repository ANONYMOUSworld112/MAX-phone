package com.example.platform

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.ReminderEntity
import java.util.Calendar
import java.util.TimeZone

object ReminderScheduler {
    private const val TAG = "ReminderScheduler"

    const val CHANNEL_URGENT = "max_urgent"
    const val CHANNEL_REMINDERS = "max_reminders"
    const val CHANNEL_DIGEST = "max_digest"
    const val CHANNEL_SILENT = "max_silent"

    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
    const val EXTRA_REMINDER_PRIORITY = "extra_reminder_priority"
    const val EXTRA_REQUEST_CODE = "extra_request_code"

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val channels = listOf(
            NotificationChannel(
                CHANNEL_URGENT,
                context.getString(R.string.reminder_channel_urgent_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "High-priority alerts and urgent deadlines" },
            NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.reminder_channel_reminders_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Scheduled personal reminders with quick actions" },
            NotificationChannel(
                CHANNEL_DIGEST,
                context.getString(R.string.reminder_channel_digest_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Grouped daily overview and low-noise summaries" },
            NotificationChannel(
                CHANNEL_SILENT,
                context.getString(R.string.reminder_channel_silent_name),
                NotificationManager.IMPORTANCE_MIN
            ).apply { description = "Background status updates" }
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun schedule(context: Context, reminder: ReminderEntity): Boolean {
        if (reminder.deleted || (reminder.state != "SCHEDULED" && reminder.state != "SNOOZED")) {
            cancel(context, reminder)
            return false
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val pendingIntent = buildAlarmPendingIntent(context, reminder)
        val triggerAt = reminder.triggerAtUtc.coerceAtLeast(System.currentTimeMillis() + 1_500L)

        return try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm permission denied; falling back to inexact alarm", e)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule alarm for reminder ${reminder.id}", e)
            false
        }
    }

    fun cancel(context: Context, reminder: ReminderEntity) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(context, reminder)
        alarmManager.cancel(pendingIntent)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        notificationManager?.cancel(reminder.notificationRequestCode)
    }

    fun computeNextOccurrenceUtc(reminder: ReminderEntity): Long? {
        if (reminder.recurrenceFreq == "NONE") return null
        val interval = reminder.recurrenceInterval.coerceAtLeast(1)
        val tz = TimeZone.getTimeZone(reminder.timezoneId)
        val cal = Calendar.getInstance(tz).apply {
            timeInMillis = reminder.triggerAtUtc
        }
        val now = System.currentTimeMillis()
        var safety = 0
        do {
            when (reminder.recurrenceFreq) {
                "DAILY" -> cal.add(Calendar.DAY_OF_YEAR, interval)
                "WEEKLY" -> cal.add(Calendar.WEEK_OF_YEAR, interval)
                "MONTHLY" -> cal.add(Calendar.MONTH, interval)
                "CUSTOM_MINUTES" -> cal.add(Calendar.MINUTE, interval)
                else -> return null
            }
            safety++
        } while (cal.timeInMillis <= now && safety < 500)
        return cal.timeInMillis
    }

    private fun buildAlarmPendingIntent(context: Context, reminder: ReminderEntity): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_REMINDER_TITLE, reminder.title)
            putExtra(EXTRA_REMINDER_PRIORITY, reminder.priority)
            putExtra(EXTRA_REQUEST_CODE, reminder.notificationRequestCode)
        }
        return PendingIntent.getBroadcast(
            context,
            reminder.notificationRequestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showActivityMonitorNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        urgent: Boolean = false
    ) {
        ensureNotificationChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val channelId = if (urgent) CHANNEL_URGENT else CHANNEL_REMINDERS
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (urgent) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
