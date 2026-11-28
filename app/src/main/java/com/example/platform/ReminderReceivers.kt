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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_TITLE) ?: "MAX Reminder"
        val priority = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_PRIORITY) ?: "NORMAL"
        val requestCode = intent.getIntExtra(ReminderScheduler.EXTRA_REQUEST_CODE, reminderId.hashCode())

        ReminderScheduler.ensureNotificationChannels(context)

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
            requestCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (priority == "URGENT") ReminderScheduler.CHANNEL_URGENT else ReminderScheduler.CHANNEL_REMINDERS

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText("MAX reminder — tap Done, Snooze, or Skip")
            .setPriority(if (priority == "URGENT") NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .addAction(0, "Done", buildActionIntent(context, reminderId, requestCode, ReminderActionReceiver.ACTION_DONE, 1))
            .addAction(0, "Snooze 15m", buildActionIntent(context, reminderId, requestCode, ReminderActionReceiver.ACTION_SNOOZE, 2))
            .addAction(0, "Skip", buildActionIntent(context, reminderId, requestCode, ReminderActionReceiver.ACTION_SKIP, 3))
            .build()

        NotificationManagerCompat.from(context).notify(requestCode, notification)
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
            } finally {
                pendingResult.finish()
            }
        }
    }
}
