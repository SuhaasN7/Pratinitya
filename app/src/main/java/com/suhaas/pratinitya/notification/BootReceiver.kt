package com.suhaas.pratinitya.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.suhaas.pratinitya.data.repository.TaskRepository
import com.suhaas.pratinitya.domain.model.TimeSessionStatus
import com.suhaas.pratinitya.domain.time.ClockProvider
import com.suhaas.pratinitya.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Restores scheduled [AlarmManager] reminders after device reboot, app update,
 * or system clock / timezone adjustments.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var repository: TaskRepository

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    @Inject
    lateinit var clockProvider: ClockProvider

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val nowMillis = clockProvider.nowMillis()
                if (action == Intent.ACTION_TIMEZONE_CHANGED || action == Intent.ACTION_TIME_CHANGED) {
                    repository.recomputeOffsetRemindersForTimezone(
                        zoneId = clockProvider.zoneId(),
                        nowMillis = nowMillis
                    )
                }

                // Deliver any un-triggered reminders that came due while the device was off
                val dueReminders = repository.getDueRemindersWithTasks(nowMillis = nowMillis)
                dueReminders.forEach { (reminder, task) ->
                    repository.markReminderTriggered(reminder.id)
                    ReminderReceiver.postReminderNotification(
                        context = context,
                        reminderId = reminder.id,
                        taskId = task.id,
                        title = task.title,
                        notes = task.notes
                    )
                }

                // Reschedule all future active reminders
                val activeReminders = repository.getActiveFutureRemindersWithTasks(
                    nowMillis = nowMillis
                )
                activeReminders.forEach { (reminder, task) ->
                    reminderScheduler.scheduleReminder(
                        reminderId = reminder.id,
                        taskTitle = task.title,
                        taskNotes = task.notes,
                        triggerAtMillis = reminder.triggerAtMillis
                    )
                }

                // Recover any active Focus Session timer wakeup alarm lost across reboot / clock shift
                val activeSession = repository.getActiveTimeSessionOnce()
                if (activeSession != null && activeSession.status == TimeSessionStatus.RUNNING) {
                    val linkedTitle = activeSession.taskId?.let { repository.getTaskSnapshot(it)?.title }
                    if (activeSession.isFocusTimerExpired(nowMillis)) {
                        val completed = repository.completeFocusSessionIfRunning(
                            sessionId = activeSession.id,
                            completedAtMillis = nowMillis
                        )
                        if (completed != null) {
                            FocusTimerService.ensureChannels(context)
                            FocusTimerService.postCompletionAlert(context, completed, linkedTitle)
                            widgetUpdater.refreshAllWidgets()
                        }
                    } else {
                        val remaining = activeSession.remainingMillis(nowMillis)
                        if (remaining != null && remaining > 0L) {
                            FocusTimerAlarmReceiver.scheduleWakeup(
                                context = context,
                                sessionId = activeSession.id,
                                taskTitle = linkedTitle,
                                triggerAtMillis = nowMillis + remaining + 800L
                            )
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val ACTION_EXACT_ALARM_PERMISSION_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"

        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            ACTION_EXACT_ALARM_PERMISSION_CHANGED
        )
    }
}
