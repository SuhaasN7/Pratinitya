package com.suhaas.pratinitya.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.suhaas.pratinitya.MainActivity
import com.suhaas.pratinitya.R
import com.suhaas.pratinitya.audio.FeedbackManager
import com.suhaas.pratinitya.audio.SoundCue
import com.suhaas.pratinitya.data.repository.TaskRepository
import com.suhaas.pratinitya.domain.model.FocusPhase
import com.suhaas.pratinitya.domain.model.TimeSession
import com.suhaas.pratinitya.domain.model.TimeSessionStatus
import com.suhaas.pratinitya.domain.model.TimeTrackingMode
import com.suhaas.pratinitya.domain.time.ClockProvider
import com.suhaas.pratinitya.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/**
 * Foreground service that displays an ongoing Focus Timer notification with a native
 * chronometer, handles notification Pause/Finish actions, and completes Focus Session sessions
 * with a high-priority alert even while the app is backgrounded.
 */
@AndroidEntryPoint
class FocusTimerService : Service() {

    @Inject
    lateinit var repository: TaskRepository

    @Inject
    lateinit var clockProvider: ClockProvider

    @Inject
    lateinit var feedbackManager: FeedbackManager

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val commandMutex = Mutex()
    private var completionJob: Job? = null
    @Volatile
    private var latestStartId: Int = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        if (intent == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        ensureChannels(this)
        when (intent.action) {
            ACTION_PAUSE -> {
                serviceScope.launch {
                    commandMutex.withLock {
                        val active = repository.getActiveTimeSessionOnce()
                        if (active != null && active.status == TimeSessionStatus.RUNNING) {
                            val now = clockProvider.nowMillis()
                            repository.updateTimeSession(
                                active.copy(
                                    status = TimeSessionStatus.PAUSED,
                                    elapsedSeconds = active.computeElapsedSeconds(now)
                                )
                            )
                        }
                        stopForegroundAndSelf(startId)
                    }
                }
            }

            ACTION_COMPLETE -> {
                serviceScope.launch {
                    commandMutex.withLock {
                        val active = repository.getActiveTimeSessionOnce()
                        if (active != null) {
                            val now = clockProvider.nowMillis()
                            repository.updateTimeSession(
                                active.copy(
                                    status = TimeSessionStatus.COMPLETED,
                                    elapsedSeconds = active.computeElapsedSeconds(now),
                                    endedAtMillis = now
                                )
                            )
                            widgetUpdater.refreshAllWidgets()
                        }
                        stopForegroundAndSelf(startId)
                    }
                }
            }

            else -> {
                val hintTitle = intent.getStringExtra(EXTRA_TASK_TITLE)
                // Immediately satisfy startForegroundService() contract on API 26+.
                if (!promoteToForeground(buildPlaceholderNotification(hintTitle))) {
                    stopSelf(startId)
                    return START_NOT_STICKY
                }
                serviceScope.launch {
                    commandMutex.withLock {
                        syncActiveSession(hintTitle, startId)
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun syncActiveSession(hintTitle: String?, startId: Int) {
        completionJob?.cancel()
        val session = repository.getActiveTimeSessionOnce()
        if (session == null || session.status != TimeSessionStatus.RUNNING) {
            stopForegroundAndSelf(startId)
            return
        }

        val now = clockProvider.nowMillis()
        val resolvedTitle = hintTitle
            ?: session.taskId?.let { repository.getTaskSnapshot(it)?.title }

        if (session.isFocusTimerExpired(now)) {
            finishFocusSession(session, resolvedTitle, startId)
            return
        }

        if (!promoteToForeground(buildOngoingNotification(session, resolvedTitle, now))) {
            stopForegroundAndSelf(startId)
            return
        }

        val remainingMillis = session.remainingMillis(now)
        if (remainingMillis != null) {
            // Schedule Doze-safe wakeup alarm so screen-off / deep sleep cannot freeze completion.
            FocusTimerAlarmReceiver.scheduleWakeup(
                context = this,
                sessionId = session.id,
                taskTitle = resolvedTitle,
                triggerAtMillis = now + remainingMillis + 800L
            )
            completionJob = serviceScope.launch {
                // Slight cushion so foreground ViewModel handles completion first without double chime.
                delay(remainingMillis + 800L)
                commandMutex.withLock {
                    val latest = repository.getActiveTimeSessionOnce()
                    if (latest != null && latest.id == session.id && latest.status == TimeSessionStatus.RUNNING) {
                        finishFocusSession(latest, resolvedTitle, startId)
                    } else if (latest == null || latest.status != TimeSessionStatus.RUNNING) {
                        stopForegroundAndSelf(startId)
                    }
                }
            }
        } else {
            FocusTimerAlarmReceiver.cancelWakeup(this)
        }
    }

    private suspend fun finishFocusSession(session: TimeSession, taskTitle: String?, startId: Int) {
        val now = clockProvider.nowMillis()
        val completed = repository.completeFocusSessionIfRunning(
            sessionId = session.id,
            completedAtMillis = now
        )
        if (completed != null) {
            feedbackManager.playCue(SoundCue.FOCUS_COMPLETE)
            widgetUpdater.refreshAllWidgets()
            postCompletionAlert(this, completed, taskTitle)
        }
        stopForegroundAndSelf(startId)
    }

    private fun promoteToForeground(notification: Notification): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    ONGOING_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(ONGOING_NOTIFICATION_ID, notification)
            }
            true
        } catch (_: IllegalStateException) {
            // Includes ForegroundServiceStartNotAllowedException on Android 12+.
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun stopForegroundAndSelf(startId: Int) {
        if (startId != latestStartId) {
            // A newer start command is queued behind commandMutex; do not tear down its session.
            return
        }
        completionJob?.cancel()
        FocusTimerAlarmReceiver.cancelWakeup(this)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    private fun buildPlaceholderNotification(taskTitle: String?): Notification {
        return NotificationCompat.Builder(this, ONGOING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(taskTitle ?: "Focus Timer")
            .setContentText("Session active")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(buildOpenAppIntent(this))
            .build()
    }

    private fun buildOngoingNotification(
        session: TimeSession,
        taskTitle: String?,
        nowMillis: Long
    ): Notification {
        val phaseLabel = session.notificationPhaseLabel()
        val title = taskTitle ?: phaseLabel
        val builder = NotificationCompat.Builder(this, ONGOING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(if (taskTitle != null) phaseLabel else "Timer running")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(buildOpenAppIntent(this))
            .setUsesChronometer(true)
            .addAction(
                0,
                "Pause",
                buildServiceActionIntent(ACTION_PAUSE, REQUEST_PAUSE)
            )
            .addAction(
                0,
                "Finish",
                buildServiceActionIntent(ACTION_COMPLETE, REQUEST_COMPLETE)
            )

        val remainingMillis = session.remainingMillis(nowMillis)
        if (session.mode == TimeTrackingMode.FOCUS_TIMER && remainingMillis != null) {
            builder
                .setChronometerCountDown(true)
                .setWhen(nowMillis + remainingMillis)
        } else {
            val elapsedMillis = session.computeElapsedSeconds(nowMillis) * 1000L
            builder
                .setChronometerCountDown(false)
                .setWhen(nowMillis - elapsedMillis)
        }
        return builder.build()
    }

    private fun buildServiceActionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, FocusTimerService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onDestroy() {
        completionJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ONGOING_CHANNEL_ID = "pratinitya_timer_ongoing"
        const val ALERT_CHANNEL_ID = "pratinitya_timer_alerts"
        private const val ONGOING_NOTIFICATION_ID = 9001
        private const val COMPLETION_NOTIFICATION_ID = 9002
        private const val REQUEST_OPEN_APP = 9100
        private const val REQUEST_PAUSE = 9101
        private const val REQUEST_COMPLETE = 9102

        const val ACTION_SYNC = "com.suhaas.pratinitya.action.TIMER_SYNC"
        const val ACTION_PAUSE = "com.suhaas.pratinitya.action.TIMER_PAUSE"
        const val ACTION_COMPLETE = "com.suhaas.pratinitya.action.TIMER_COMPLETE"
        const val EXTRA_TASK_TITLE = "extra_task_title"

        fun createSyncIntent(context: Context, taskTitle: String?): Intent =
            Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_SYNC
                if (taskTitle != null) {
                    putExtra(EXTRA_TASK_TITLE, taskTitle)
                }
            }

        private fun TimeSession.notificationPhaseLabel(): String = when {
            mode == TimeTrackingMode.STOPWATCH -> "Time Tracker"
            phase == FocusPhase.FOCUS -> "Focus Session"
            phase == FocusPhase.SHORT_BREAK -> "Short Break"
            phase == FocusPhase.LONG_BREAK -> "Long Break"
            else -> "Focus"
        }

        private fun buildOpenAppIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                REQUEST_OPEN_APP,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun postCompletionAlert(context: Context, session: TimeSession, taskTitle: String?) {
            val phaseLabel = session.notificationPhaseLabel()
            val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("$phaseLabel complete")
                .setContentText(taskTitle ?: "Great work! Your timer finished.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(buildOpenAppIntent(context))
                .build()

            try {
                NotificationManagerCompat.from(context).notify(COMPLETION_NOTIFICATION_ID, notification)
            } catch (_: SecurityException) {
                // POST_NOTIFICATIONS permission not granted; ignore safely.
            }
        }

        fun ensureChannels(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(ONGOING_CHANNEL_ID) == null) {
                val ongoing = NotificationChannel(
                    ONGOING_CHANNEL_ID,
                    "Active Focus Timer",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Ongoing timer status while a focus timer or stopwatch is running"
                    setShowBadge(false)
                }
                manager.createNotificationChannel(ongoing)
            }
            if (manager.getNotificationChannel(ALERT_CHANNEL_ID) == null) {
                val alert = NotificationChannel(
                    ALERT_CHANNEL_ID,
                    "Focus Timer Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts when a focus or break session completes"
                }
                manager.createNotificationChannel(alert)
            }
        }
    }
}
