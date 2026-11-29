package com.example.platform

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.ExecutionGovernor
import com.example.core.ExecutionKind
import com.example.core.MaxResult
import com.example.data.local.ActionReceiptEntity
import com.example.data.local.MaxDatabase
import com.example.data.local.SyncOutboxEntity
import com.example.data.local.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val fallbackTitle = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_TITLE) ?: "MAX Reminder"
        val fallbackPriority = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_PRIORITY) ?: "NORMAL"
        val requestCode = intent.getIntExtra(ReminderScheduler.EXTRA_REQUEST_CODE, reminderId.hashCode())

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderScheduler.ensureNotificationChannels(context)
                val db = MaxDatabase.getInstance(context)
                val existing = db.reminderDao().getById(reminderId)

                // If user already explicitly marked this reminder DONE / SKIPPED / CANCELLED / deleted, stop nagging!
                if (existing != null && (existing.deleted || existing.state == "DONE" || existing.state == "SKIPPED" || existing.state == "CANCELLED")) {
                    ReminderScheduler.cancel(context, existing)
                    return@launch
                }

                val title = existing?.title ?: fallbackTitle
                val priority = existing?.priority ?: fallbackPriority
                val effectiveRequestCode = existing?.notificationRequestCode ?: requestCode

                // Keep reminding every 10 minutes until the user explicitly marks Done, Snoozes, or Skips
                if (existing != null) {
                    ReminderScheduler.schedulePersistentFollowUp(context, existing, delayMinutes = 10)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    return@launch
                }

                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openPending = PendingIntent.getActivity(
                    context,
                    effectiveRequestCode,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val channelId = if (priority == "URGENT") ReminderScheduler.CHANNEL_URGENT else ReminderScheduler.CHANNEL_REMINDERS

                val publicNotification = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("MAX Persistent Reminder")
                    .setContentText("Unlock device to confirm completion")
                    .build()

                val notification = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title)
                    .setContentText("Pending completion — tap Done or tell MAX you completed it")
                    .setStyle(
                        NotificationCompat.BigTextStyle().bigText(
                            "\"$title\" will keep reminding you until you tap Done or tell MAX you completed it."
                        )
                    )
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .setPublicVersion(publicNotification)
                    .setContentIntent(openPending)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .addAction(0, "Done", buildActionIntent(context, reminderId, effectiveRequestCode, ReminderActionReceiver.ACTION_DONE, 1))
                    .addAction(0, "Snooze 15m", buildActionIntent(context, reminderId, effectiveRequestCode, ReminderActionReceiver.ACTION_SNOOZE, 2))
                    .addAction(0, "Skip", buildActionIntent(context, reminderId, effectiveRequestCode, ReminderActionReceiver.ACTION_SKIP, 3))
                    .build()

                NotificationManagerCompat.from(context).notify(effectiveRequestCode, notification)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun buildActionIntent(
        context: Context,
        reminderId: String,
        requestCode: Int,
        action: String,
        offset: Int
    ): PendingIntent {
        val intent = Intent(context, ReminderActionReceiver::class.java).apply {
            this.action = action
            putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
            putExtra(ReminderScheduler.EXTRA_REQUEST_CODE, requestCode)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode + offset * 1000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class ReminderActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_DONE = "com.example.max.ACTION_REMINDER_DONE"
        const val ACTION_SNOOZE = "com.example.max.ACTION_REMINDER_SNOOZE"
        const val ACTION_SKIP = "com.example.max.ACTION_REMINDER_SKIP"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val requestCode = intent.getIntExtra(ReminderScheduler.EXTRA_REQUEST_CODE, 0)
        val action = intent.action ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = MaxDatabase.getInstance(context)
                val governor = ExecutionGovernor(db.governanceDao())
                governor.execute("Notification action", ExecutionKind.NOTIFICATION_ACTION) { _, _ ->
                    val existing = db.reminderDao().getById(reminderId)
                    if (existing != null && !existing.deleted) {
                        val now = System.currentTimeMillis()
                        val updated = when (action) {
                            ACTION_DONE -> {
                                val next = ReminderScheduler.computeNextOccurrenceUtc(existing)
                                if (next != null) {
                                    existing.copy(triggerAtUtc = next, state = "SCHEDULED", updatedAtUtc = now)
                                } else {
                                    existing.copy(state = "DONE", updatedAtUtc = now)
                                }
                            }
                            ACTION_SNOOZE -> existing.copy(
                                triggerAtUtc = now + 15 * 60_000L,
                                state = "SNOOZED",
                                updatedAtUtc = now
                            )
                            ACTION_SKIP -> {
                                val next = ReminderScheduler.computeNextOccurrenceUtc(existing)
                                if (next != null) {
                                    existing.copy(triggerAtUtc = next, state = "SCHEDULED", updatedAtUtc = now)
                                } else {
                                    existing.copy(state = "SKIPPED", updatedAtUtc = now)
                                }
                            }
                            else -> existing
                        }
                        db.reminderDao().upsert(updated)
                        db.governanceDao().enqueueOutbox(
                            SyncOutboxEntity(entityType = "REMINDER", entityId = updated.id, operation = "UPSERT")
                        )
                        if (updated.state == "SCHEDULED" || updated.state == "SNOOZED") {
                            ReminderScheduler.schedule(context, updated)
                        } else {
                            ReminderScheduler.cancel(context, updated)
                        }
                        db.actionReceiptDao().upsert(
                            ActionReceiptEntity(
                                toolName = "notification_${action.substringAfterLast('_').lowercase()}",
                                targetEntityType = "REMINDER",
                                targetEntityId = updated.id,
                                summary = "Reminder '${updated.title}' marked ${updated.state}",
                                status = "SUCCEEDED",
                                reversible = false
                            )
                        )
                    }
                    MaxResult.Success(Unit)
                }
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(requestCode)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class DailyDigestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefsRepo = UserPreferencesRepository(context)
                val prefs = prefsRepo.preferencesFlow.first()
                if (!prefs.dailyDigestEnabled) {
                    ReminderScheduler.cancelDailyDigest(context)
                    return@launch
                }

                val db = MaxDatabase.getInstance(context)
                val tasks = db.taskDao().getAllNonDeleted()
                val expenses = db.expenseDao().getAllNonDeleted()
                val now = System.currentTimeMillis()
                val summary = ReminderScheduler.compileDailyDigest(tasks = tasks, expenses = expenses, nowUtc = now)

                ReminderScheduler.showDailyDigestNotification(
                    context = context,
                    summary = summary,
                    privateMode = prefs.privateMode
                )
                prefsRepo.recordDailyDigestSent(now)

                db.actionReceiptDao().upsert(
                    ActionReceiptEntity(
                        toolName = "daily_digest_notification",
                        targetEntityType = "DIGEST",
                        targetEntityId = "digest_$now",
                        summary = "Daily Digest delivered: ${summary.shortSummary}",
                        status = "SUCCEEDED",
                        reversible = false
                    )
                )

                // Schedule the next day's daily digest alarm at the user's preferred time
                ReminderScheduler.scheduleDailyDigest(
                    context = context,
                    enabled = prefs.dailyDigestEnabled,
                    hour = prefs.dailyDigestHour,
                    minute = prefs.dailyDigestMinute,
                    nowUtc = now + 1_000L
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderScheduler.ensureNotificationChannels(context)
                val db = MaxDatabase.getInstance(context)
                val active = db.reminderDao().getSchedulableReminders()
                active.forEach { ReminderScheduler.schedule(context, it) }

                val prefs = UserPreferencesRepository(context).preferencesFlow.first()
                ReminderScheduler.scheduleDailyDigest(
                    context = context,
                    enabled = prefs.dailyDigestEnabled,
                    hour = prefs.dailyDigestHour,
                    minute = prefs.dailyDigestMinute
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
