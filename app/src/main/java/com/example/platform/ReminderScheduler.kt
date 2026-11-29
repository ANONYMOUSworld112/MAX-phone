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
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.ExpenseEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.TaskEntity
import com.example.data.repository.formatInr
import com.example.data.repository.isSameLocalDay
import java.util.Calendar
import java.util.TimeZone

@Immutable
data class DailyDigestSummary(
    val generatedAtUtc: Long,
    val completedTasksCount: Int,
    val openTasksCount: Int,
    val completedTaskTitles: List<String>,
    val loggedExpensesCount: Int,
    val totalExpenseMinorUnits: Long,
    val totalExpenseFormatted: String,
    val topExpenseCategory: String?,
    val expenseHighlights: List<String>,
    val title: String,
    val shortSummary: String,
    val detailedBody: String
)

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

    const val DAILY_DIGEST_NOTIFICATION_ID = 904_200
    const val DAILY_DIGEST_REQUEST_CODE = 904_201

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
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Daily digest of completed tasks and logged expenses" },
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

    fun schedulePersistentFollowUp(
        context: Context,
        reminder: ReminderEntity,
        delayMinutes: Int = 10
    ): Boolean {
        if (reminder.deleted || (reminder.state != "SCHEDULED" && reminder.state != "SNOOZED" && reminder.state != "MISSED")) {
            cancel(context, reminder)
            return false
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val pendingIntent = buildAlarmPendingIntent(context, reminder)
        val triggerAt = System.currentTimeMillis() + delayMinutes.coerceIn(1, 120) * 60_000L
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
            Log.w(TAG, "Exact alarm permission denied for follow-up; falling back to inexact alarm", e)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule persistent follow-up for reminder ${reminder.id}", e)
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

    /**
     * Computes the next UTC timestamp for the user's preferred daily digest time (hour:minute)
     * in the given timezone. If today's time has already passed, schedules for tomorrow.
     */
    fun computeNextDailyDigestTriggerUtc(
        hour: Int,
        minute: Int,
        nowUtc: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowUtc
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowUtc) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun scheduleDailyDigest(
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int,
        nowUtc: Long = System.currentTimeMillis()
    ): Long? {
        if (!enabled) {
            cancelDailyDigest(context)
            return null
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
        val triggerAt = computeNextDailyDigestTriggerUtc(hour = hour, minute = minute, nowUtc = nowUtc)
        val pendingIntent = buildDailyDigestPendingIntent(context)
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
            triggerAt
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm permission denied for daily digest; falling back to inexact alarm", e)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            triggerAt
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule daily digest alarm", e)
            null
        }
    }

    fun cancelDailyDigest(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildDailyDigestPendingIntent(context)
        alarmManager.cancel(pendingIntent)
    }

    private fun buildDailyDigestPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DailyDigestAlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            DAILY_DIGEST_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Compiles today's completed tasks and logged expenses into a structured DailyDigestSummary
     * ready for both notification delivery and in-app display.
     */
    fun compileDailyDigest(
        tasks: List<TaskEntity>,
        expenses: List<ExpenseEntity>,
        nowUtc: Long = System.currentTimeMillis()
    ): DailyDigestSummary {
        val activeTasks = tasks.filter { !it.deleted }
        val completedToday = activeTasks
            .filter { it.status == "DONE" && isSameLocalDay(it.completedAtUtc ?: it.updatedAtUtc, nowUtc) }
            .sortedByDescending { it.completedAtUtc ?: it.updatedAtUtc }
        val openTasksCount = activeTasks.count { it.status != "DONE" && it.status != "ARCHIVED" }

        val expensesToday = expenses
            .filter { !it.deleted && isSameLocalDay(it.occurredAtUtc, nowUtc) }
            .sortedByDescending { it.occurredAtUtc }

        val totalExpenseMinor = expensesToday.sumOf { it.amountMinorUnits }
        val totalExpenseFormatted = formatInr(totalExpenseMinor)

        val topExpenseCategory = expensesToday
            .groupBy { it.category.ifBlank { "General" } }
            .maxByOrNull { (_, list) -> list.sumOf { it.amountMinorUnits } }
            ?.key

        val completedTitles = completedToday.take(4).map { task ->
            if (task.category.isNotBlank() && !task.category.equals("General", ignoreCase = true)) {
                "${task.title} (${task.category})"
            } else {
                task.title
            }
        }

        val expenseHighlights = expensesToday.take(3).map { exp ->
            val label = exp.merchant.ifBlank { exp.note.ifBlank { exp.category } }
            "$label: ${formatInr(exp.amountMinorUnits)}"
        }

        val taskWord = if (completedToday.size == 1) "task" else "tasks"
        val expWord = if (expensesToday.size == 1) "expense" else "expenses"

        val title = "MAX Daily Digest • ${completedToday.size} Done • $totalExpenseFormatted"
        val shortSummary =
            "${completedToday.size} $taskWord completed today • $totalExpenseFormatted across ${expensesToday.size} $expWord"

        val detailedBody = buildString {
            appendLine("Tasks Completed Today (${completedToday.size}):")
            if (completedTitles.isEmpty()) {
                appendLine("• No tasks marked completed yet today ($openTasksCount open).")
            } else {
                completedTitles.forEach { appendLine("• ✓ $it") }
                if (completedToday.size > completedTitles.size) {
                    appendLine("• +${completedToday.size - completedTitles.size} more completed")
                }
            }
            appendLine()
            appendLine("Expenses Logged Today (${expensesToday.size} • Total $totalExpenseFormatted):")
            if (expenseHighlights.isEmpty()) {
                append("• No expenses logged today.")
            } else {
                expenseHighlights.forEach { appendLine("• $it") }
                if (topExpenseCategory != null) {
                    append("Top spend category: $topExpenseCategory")
                }
            }
        }.trim()

        return DailyDigestSummary(
            generatedAtUtc = nowUtc,
            completedTasksCount = completedToday.size,
            openTasksCount = openTasksCount,
            completedTaskTitles = completedTitles,
            loggedExpensesCount = expensesToday.size,
            totalExpenseMinorUnits = totalExpenseMinor,
            totalExpenseFormatted = totalExpenseFormatted,
            topExpenseCategory = topExpenseCategory,
            expenseHighlights = expenseHighlights,
            title = title,
            shortSummary = shortSummary,
            detailedBody = detailedBody
        )
    }

    fun showDailyDigestNotification(
        context: Context,
        summary: DailyDigestSummary,
        privateMode: Boolean = false
    ): Boolean {
        ensureNotificationChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            DAILY_DIGEST_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val publicNotification = NotificationCompat.Builder(context, CHANNEL_DIGEST)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("MAX Daily Digest")
            .setContentText("Unlock device to view your daily task & expense summary")
            .build()

        val displayTitle = if (privateMode) "MAX Daily Digest Ready" else summary.title
        val displayShort = if (privateMode) "Tap to open your daily task and expense summary in MAX." else summary.shortSummary
        val displayExpanded = if (privateMode) displayShort else summary.detailedBody

        val notification = NotificationCompat.Builder(context, CHANNEL_DIGEST)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(displayTitle)
            .setContentText(displayShort)
            .setStyle(NotificationCompat.BigTextStyle().bigText(displayExpanded))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicNotification)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(DAILY_DIGEST_NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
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
        val publicNotification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("MAX Activity Monitor")
            .setContentText("Unlock device to view activity update")
            .build()
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (urgent) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicNotification)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
