package com.suhaas.pratinitya.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.suhaas.pratinitya.MainActivity
import com.suhaas.pratinitya.R
import com.suhaas.pratinitya.data.repository.TaskRepository
import com.suhaas.pratinitya.domain.model.TaskStatus
import com.suhaas.pratinitya.domain.time.ClockProvider
import com.suhaas.pratinitya.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {

    @Inject
    lateinit var repository: TaskRepository

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    @Inject
    lateinit var clockProvider: ClockProvider

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, 0L)
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L)
        val fallbackTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: "Task Reminder"
        val fallbackNotes = intent.getStringExtra(EXTRA_TASK_NOTES).orEmpty()

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = runCatching {
            powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "Pratinitya:ReminderWakeLock"
            )?.apply {
                setReferenceCounted(false)
                acquire(10_000L)
            }
        }.getOrNull()

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_COMPLETE -> {
                        handleCompleteAction(context, reminderId, taskId)
                    }
                    ACTION_SNOOZE_15M -> {
                        handleSnoozeAction(context, reminderId, 15 * 60_000L, fallbackTitle, fallbackNotes)
                    }
                    ACTION_SNOOZE_1H -> {
                        handleSnoozeAction(context, reminderId, 60 * 60_000L, fallbackTitle, fallbackNotes)
                    }
                    else -> {
                        var resolvedTitle = fallbackTitle
                        var resolvedNotes = fallbackNotes
                        var resolvedTaskId = taskId
                        var shouldNotify = true

                        if (reminderId > 0L) {
                            try {
                                val reminder = repository.getReminderById(reminderId)
                                val nowMillis = clockProvider.nowMillis()
                                if (reminder == null || !reminder.isEnabled || reminder.isTriggered) {
                                    shouldNotify = false
                                } else if (reminder.triggerAtMillis > nowMillis + 60_000L) {
                                    // Stale alarm from an earlier schedule after reminder was moved later.
                                    shouldNotify = false
                                } else if (!repository.claimReminderIfUntriggered(reminderId)) {
                                    shouldNotify = false
                                } else {
                                    resolvedTaskId = reminder.taskId
                                    val task = repository.getTaskSnapshot(reminder.taskId)
                                    if (task == null || task.status != TaskStatus.OPEN || task.isDeleted) {
                                        shouldNotify = false
                                    } else {
                                        resolvedTitle = task.title
                                        resolvedNotes = task.notes
                                    }
                                }
                            } catch (_: Exception) {
                                // Cold-start DB hiccup: fall back to intent extras so the alert still fires.
                                shouldNotify = true
                            }
                        }

                        if (shouldNotify) {
                            postReminderNotification(
                                context = context,
                                reminderId = reminderId,
                                taskId = resolvedTaskId,
                                title = resolvedTitle,
                                notes = resolvedNotes
                            )
                        }
                    }
                }
            } finally {
                runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleCompleteAction(context: Context, reminderId: Long, extraTaskId: Long) {
        val resolvedTaskId = if (extraTaskId > 0L) {
            extraTaskId
        } else if (reminderId > 0L) {
            repository.getReminderById(reminderId)?.taskId ?: 0L
        } else {
            0L
        }
        if (resolvedTaskId > 0L) {
            val task = repository.getTaskSnapshot(resolvedTaskId)
            if (task != null && task.status == TaskStatus.OPEN && !task.isDeleted) {
                val taskReminders = repository.getRemindersForTaskOnce(resolvedTaskId)
                val result = repository.toggleComplete(
                    task = task,
                    completionDate = clockProvider.today(),
                    zoneId = clockProvider.zoneId()
                )
                taskReminders.forEach { rem ->
                    reminderScheduler.cancelReminder(rem.id)
                    NotificationManagerCompat.from(context).cancel(rem.id.toInt())
                }
                val now = clockProvider.nowMillis()
                result.createdReminders
                    .filter { it.isEnabled && !it.isTriggered && it.triggerAtMillis > now }
                    .forEach { rem ->
                        reminderScheduler.scheduleReminder(
                            reminderId = rem.id,
                            taskTitle = result.nextTaskTitle,
                            taskNotes = result.nextTaskNotes,
                            triggerAtMillis = rem.triggerAtMillis
                        )
                    }
                widgetUpdater.refreshAllWidgets()
            }
        }
        NotificationManagerCompat.from(context).cancel(reminderId.toInt())
    }

    private suspend fun handleSnoozeAction(
        context: Context,
        reminderId: Long,
        delayMillis: Long,
        fallbackTitle: String,
        fallbackNotes: String
    ) {
        if (reminderId > 0L) {
            val existing = repository.getReminderById(reminderId)
            val task = existing?.let { repository.getTaskSnapshot(it.taskId) }
            if (existing != null && task != null && task.status == TaskStatus.OPEN && !task.isDeleted) {
                val newTrigger = System.currentTimeMillis() + delayMillis
                val updated = repository.snoozeReminder(reminderId, newTrigger)
                if (updated != null) {
                    reminderScheduler.scheduleReminder(
                        reminderId = updated.id,
                        taskTitle = task.title.ifBlank { fallbackTitle },
                        taskNotes = task.notes.ifBlank { fallbackNotes },
                        triggerAtMillis = newTrigger
                    )
                }
            }
        }
        NotificationManagerCompat.from(context).cancel(reminderId.toInt())
    }

    companion object {
        const val CHANNEL_ID = "pratinitya_reminders"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_TASK_NOTES = "extra_task_notes"

        const val ACTION_REMINDER_TRIGGER = "com.suhaas.pratinitya.action.REMINDER_TRIGGER"

        const val ACTION_COMPLETE = "com.suhaas.pratinitya.action.REMINDER_COMPLETE"
        const val ACTION_SNOOZE_15M = "com.suhaas.pratinitya.action.REMINDER_SNOOZE_15M"
        const val ACTION_SNOOZE_1H = "com.suhaas.pratinitya.action.REMINDER_SNOOZE_1H"

        fun postReminderNotification(
            context: Context,
            reminderId: Long,
            taskId: Long,
            title: String,
            notes: String
        ) {
            ensureChannel(context)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                reminderId.toInt(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val completeIntent = buildActionPendingIntent(
                context = context,
                action = ACTION_COMPLETE,
                requestCode = reminderId.toInt() * 3 + 1,
                reminderId = reminderId,
                taskId = taskId,
                title = title,
                notes = notes
            )
            val snooze15Intent = buildActionPendingIntent(
                context = context,
                action = ACTION_SNOOZE_15M,
                requestCode = reminderId.toInt() * 3 + 2,
                reminderId = reminderId,
                taskId = taskId,
                title = title,
                notes = notes
            )
            val snooze1hIntent = buildActionPendingIntent(
                context = context,
                action = ACTION_SNOOZE_1H,
                requestCode = reminderId.toInt() * 3 + 3,
                reminderId = reminderId,
                taskId = taskId,
                title = title,
                notes = notes
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(notes.ifBlank { "Scheduled reminder" })
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .addAction(0, "Complete", completeIntent)
                .addAction(0, "Snooze 15m", snooze15Intent)
                .addAction(0, "Snooze 1h", snooze1hIntent)
                .build()

            try {
                NotificationManagerCompat.from(context).notify(reminderId.toInt(), notification)
            } catch (_: SecurityException) {
                // POST_NOTIFICATIONS permission not granted on Android 13+; ignore safely.
            }
        }

        private fun buildActionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int,
            reminderId: Long,
            taskId: Long,
            title: String,
            notes: String
        ): PendingIntent {
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                this.action = action
                putExtra(EXTRA_REMINDER_ID, reminderId)
                putExtra(EXTRA_TASK_ID, taskId)
                putExtra(EXTRA_TASK_TITLE, title)
                putExtra(EXTRA_TASK_NOTES, notes)
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Task Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifications for scheduled task reminders"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }
}
