package com.suhaas.pratinitya.domain.model

data class Subtask(
    val id: Long = 0,
    val taskId: Long,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class Reminder(
    val id: Long = 0,
    val taskId: Long,
    val triggerAtMillis: Long,
    val offsetMinutesBefore: Int? = null,
    val isEnabled: Boolean = true,
    val isTriggered: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class Attachment(
    val id: Long = 0,
    val taskId: Long,
    val type: AttachmentType,
    val uri: String,
    val displayName: String,
    val mimeType: String? = null,
    val sizeBytes: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class TimeSession(
    val id: Long = 0,
    val taskId: Long? = null,
    val mode: TimeTrackingMode = TimeTrackingMode.FOCUS_TIMER,
    val phase: FocusPhase = FocusPhase.FOCUS,
    val status: TimeSessionStatus = TimeSessionStatus.RUNNING,
    val startedAtMillis: Long = System.currentTimeMillis(),
    val endedAtMillis: Long? = null,
    val targetDurationSeconds: Int? = 25 * 60,
    val elapsedSeconds: Int = 0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    /**
     * Computes live elapsed seconds using wall-clock delta for [TimeSessionStatus.RUNNING]
     * sessions so backgrounding or process death never loses tracked time.
     */
    fun computeElapsedSeconds(nowMillis: Long): Int {
        val raw = if (status == TimeSessionStatus.RUNNING) {
            val deltaSeconds = ((nowMillis - startedAtMillis).coerceAtLeast(0L) / 1000L).toInt()
            elapsedSeconds + deltaSeconds
        } else {
            elapsedSeconds
        }
        val target = targetDurationSeconds
        return if (mode == TimeTrackingMode.FOCUS_TIMER && target != null) {
            raw.coerceIn(0, target)
        } else {
            raw.coerceAtLeast(0)
        }
    }

    fun isFocusTimerExpired(nowMillis: Long): Boolean {
        val target = targetDurationSeconds ?: return false
        return mode == TimeTrackingMode.FOCUS_TIMER &&
            status == TimeSessionStatus.RUNNING &&
            computeElapsedSeconds(nowMillis) >= target
    }

    fun remainingMillis(nowMillis: Long): Long? {
        val target = targetDurationSeconds ?: return null
        if (mode != TimeTrackingMode.FOCUS_TIMER) return null
        val totalElapsedMillis = if (status == TimeSessionStatus.RUNNING) {
            elapsedSeconds * 1000L + (nowMillis - startedAtMillis).coerceAtLeast(0L)
        } else {
            elapsedSeconds * 1000L
        }
        return (target * 1000L - totalElapsedMillis).coerceAtLeast(0L)
    }
}
