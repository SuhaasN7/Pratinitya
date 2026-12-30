package com.suhaas.pratinitya.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.suhaas.pratinitya.audio.FeedbackManager
import com.suhaas.pratinitya.audio.SoundCue
import com.suhaas.pratinitya.data.repository.TaskRepository
import com.suhaas.pratinitya.domain.time.ClockProvider
import com.suhaas.pratinitya.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Doze-safe AlarmManager wakeup receiver that finishes a running Focus Session session
 * even when the device screen is off and coroutine `delay()` timers are paused.
 */
@AndroidEntryPoint
class FocusTimerAlarmReceiver : BroadcastReceiver() {

    @Inject
    lateinit var repository: TaskRepository

    @Inject
    lateinit var clockProvider: ClockProvider

    @Inject
    lateinit var feedbackManager: FeedbackManager

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TIMER_EXPIRED) return
        val sessionId = intent.getLongExtra(EXTRA_SESSION_ID, 0L)
        if (sessionId <= 0L) return
        val hintTitle = intent.getStringExtra(EXTRA_TASK_TITLE)

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = runCatching {
            powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "Pratinitya:FocusTimerWakeLock"
            )?.apply {
                setReferenceCounted(false)
                acquire(10_000L)
            }
        }.getOrNull()

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val now = clockProvider.nowMillis()
                val active = repository.getActiveTimeSessionOnce() ?: return@launch
                if (active.id != sessionId || !active.isFocusTimerExpired(now)) {
                    return@launch
                }
                val completed = repository.completeFocusSessionIfRunning(
                    sessionId = sessionId,
                    completedAtMillis = now
                ) ?: return@launch

                val resolvedTitle = hintTitle
                    ?: completed.taskId?.let { repository.getTaskSnapshot(it)?.title }
                FocusTimerService.ensureChannels(context)
                feedbackManager.playCue(SoundCue.FOCUS_COMPLETE)
                widgetUpdater.refreshAllWidgets()
                FocusTimerService.postCompletionAlert(context, completed, resolvedTitle)
                context.stopService(Intent(context, FocusTimerService::class.java))
            } finally {
                runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TIMER_EXPIRED = "com.suhaas.pratinitya.action.TIMER_EXPIRED"
        private const val EXTRA_SESSION_ID = "extra_session_id"
        private const val EXTRA_TASK_TITLE = "extra_task_title"
        private const val REQUEST_WAKEUP = 9201

        fun scheduleWakeup(
            context: Context,
            sessionId: Long,
            taskTitle: String?,
            triggerAtMillis: Long
        ) {
            if (triggerAtMillis <= System.currentTimeMillis()) return
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pendingIntent = buildPendingIntent(context, sessionId, taskTitle)
            val canUseExact = ExactAlarmPermissionHelper.canScheduleExactAlarms(context)
            try {
                if (canUseExact) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                }
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        }

        fun cancelWakeup(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pendingIntent = buildPendingIntent(context, 0L, null)
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }

        private fun buildPendingIntent(
            context: Context,
            sessionId: Long,
            taskTitle: String?
        ): PendingIntent {
            val intent = Intent(context, FocusTimerAlarmReceiver::class.java).apply {
                action = ACTION_TIMER_EXPIRED
                putExtra(EXTRA_SESSION_ID, sessionId)
                if (taskTitle != null) {
                    putExtra(EXTRA_TASK_TITLE, taskTitle)
                }
            }
            return PendingIntent.getBroadcast(
                context,
                REQUEST_WAKEUP,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
