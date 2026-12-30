package com.suhaas.pratinitya.notification

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.suhaas.pratinitya.domain.model.TimeSession
import com.suhaas.pratinitya.domain.model.TimeSessionStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface FocusTimerController {
    fun syncSession(session: TimeSession?, taskTitle: String?)
    fun notifySessionCompleted(session: TimeSession, taskTitle: String?) {}
    fun stopTimer() {}
}

object NoOpFocusTimerController : FocusTimerController {
    override fun syncSession(session: TimeSession?, taskTitle: String?) = Unit
}

@Singleton
class AndroidFocusTimerController @Inject constructor(
    @ApplicationContext private val context: Context
) : FocusTimerController {

    private var lastSyncedKey: String? = null
    private var hasStoppedService: Boolean = false

    override fun notifySessionCompleted(session: TimeSession, taskTitle: String?) {
        if (!isAppInForeground()) {
            FocusTimerService.ensureChannels(context)
            FocusTimerService.postCompletionAlert(context, session, taskTitle)
        }
    }

    private fun isAppInForeground(): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        val processes = am.runningAppProcesses ?: return false
        return processes.any { proc ->
            proc.processName == context.packageName &&
                proc.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        }
    }

    override fun stopTimer() {
        lastSyncedKey = null
        hasStoppedService = true
        FocusTimerAlarmReceiver.cancelWakeup(context)
        context.stopService(Intent(context, FocusTimerService::class.java))
    }

    override fun syncSession(session: TimeSession?, taskTitle: String?) {
        if (session == null || session.status != TimeSessionStatus.RUNNING) {
            if (lastSyncedKey != null || !hasStoppedService) {
                stopTimer()
            }
            return
        }

        val key = "${session.id}:${session.startedAtMillis}:${session.elapsedSeconds}:${session.phase}:${taskTitle.orEmpty()}"
        if (key == lastSyncedKey) return
        lastSyncedKey = key
        hasStoppedService = false

        val now = System.currentTimeMillis()
        val remainingMillis = session.remainingMillis(now)
        if (remainingMillis != null && remainingMillis > 0L) {
            FocusTimerAlarmReceiver.scheduleWakeup(
                context = context,
                sessionId = session.id,
                taskTitle = taskTitle,
                triggerAtMillis = now + remainingMillis + 800L
            )
        } else {
            FocusTimerAlarmReceiver.cancelWakeup(context)
        }

        val intent = FocusTimerService.createSyncIntent(
            context = context,
            taskTitle = taskTitle
        )
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (_: IllegalStateException) {
            // App may not be permitted to launch an FGS from a background transition;
            // wall-clock calculation + AlarmManager wakeup still handle completion.
            lastSyncedKey = null
        } catch (_: SecurityException) {
            lastSyncedKey = null
        }
    }
}
