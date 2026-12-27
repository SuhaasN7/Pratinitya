package com.suhaas.taskmaster.domain.timeline

import com.suhaas.taskmaster.domain.model.ScheduleBucket
import com.suhaas.taskmaster.domain.model.Task
import com.suhaas.taskmaster.domain.model.TaskStatus
import java.time.Instant
import java.time.ZoneId

data class TimelineBlock(
    val task: Task,
    val startMinutes: Int,
    val endMinutes: Int?,
    val durationMinutes: Int?,
    val isNow: Boolean,
    val isPast: Boolean,
    val remainingMinutes: Int?,
    val elapsedFraction: Float,
    val overlapMinutes: Int = 0,
    val isStaggeredOverlap: Boolean = false
) {
    val hasExplicitDuration: Boolean
        get() = endMinutes != null && durationMinutes != null
}

data class TimelineGap(
    val startMinutes: Int,
    val endMinutes: Int,
    val durationMinutes: Int,
    val isPast: Boolean
)

sealed interface TimelineEntry {
    data class Block(val block: TimelineBlock) : TimelineEntry
    data class Gap(val gap: TimelineGap) : TimelineEntry
}

data class DayTimelineSnapshot(
    val epochDay: Long,
    val entries: List<TimelineEntry>,
    val unscheduledTasks: List<Task>,
    val totalPlannedMinutes: Int,
    val openCount: Int,
    val completedCount: Int,
    val currentMinuteOfDay: Int = 0
)

/**
 * Pure, deterministic builder for TaskMaster's Minimal Pulse Spine daily timeline.
 * Handles today vs. future/past dates, overlapping blocks, free-time gap collapsing,
 * and live "Up Now" progress + remaining minutes calculation.
 */
object TodayTimelineEngine {
    const val DEFAULT_BLOCK_DURATION_MINUTES = 30
    const val MIN_FREE_GAP_MINUTES = 45
    private const val MINUTES_PER_DAY = 24 * 60

    fun buildForDay(
        allTasks: List<Task>,
        targetEpochDay: Long,
        todayEpochDay: Long,
        currentMinuteOfDay: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DayTimelineSnapshot {
        val isToday = targetEpochDay == todayEpochDay
        val isPastDay = targetEpochDay < todayEpochDay

        val dayTasks = allTasks.filter { task ->
            if (task.isDeleted || task.isRecurringTemplate) return@filter false
            if (task.status == TaskStatus.CANCELED) return@filter false

            val completedOnTargetDay = task.status == TaskStatus.COMPLETED &&
                task.completedAt?.let { ts ->
                    Instant.ofEpochMilli(ts).atZone(zoneId).toLocalDate().toEpochDay() == targetEpochDay
                } == true

            if (isToday) {
                val isOverdueOpen = task.status == TaskStatus.OPEN &&
                    task.scheduledDateEpochDay != null &&
                    task.scheduledDateEpochDay < todayEpochDay
                if (isOverdueOpen) {
                    // Overdue items are surfaced cleanly in the Overdue Review Banner on Today Timeline
                    return@filter false
                }
                val belongsToday = task.scheduleBucket == ScheduleBucket.TODAY ||
                    task.scheduleBucket == ScheduleBucket.EVENING ||
                    task.scheduledDateEpochDay == todayEpochDay
                (task.status == TaskStatus.OPEN && belongsToday) || (completedOnTargetDay && belongsToday)
            } else {
                val scheduledForDay = task.scheduledDateEpochDay == targetEpochDay
                (task.status == TaskStatus.OPEN && scheduledForDay) || (completedOnTargetDay && scheduledForDay)
            }
        }

        val timedTasks = dayTasks
            .filter { it.scheduledTimeMinutes != null }
            .sortedWith(
                compareBy<Task> { it.scheduledTimeMinutes!! }
                    .thenBy { resolveEndMinutes(it) ?: it.scheduledTimeMinutes!! }
                    .thenByDescending { it.priority.level }
                    .thenBy { it.sortOrder }
            )

        val unscheduledTasks = dayTasks
            .filter { it.scheduledTimeMinutes == null }
            .sortedWith(
                compareBy<Task> { it.isCompleted }
                    .thenBy { if (it.scheduleBucket == ScheduleBucket.EVENING) 1 else 0 }
                    .thenBy { it.sortOrder }
            )

        val entries = mutableListOf<TimelineEntry>()
        val openIntervals = mutableListOf<Pair<Int, Int>>()
        var maxEndSoFar = -1
        var totalPlannedMinutes = 0

        for (task in timedTasks) {
            val start = task.scheduledTimeMinutes!!.coerceIn(0, MINUTES_PER_DAY - 1)
            val end = resolveEndMinutes(task)
            val duration = end?.let { (it - start).coerceAtLeast(1) }
            if (end != null) {
                val plannedForDay = (minOf(end, MINUTES_PER_DAY) - start).coerceAtLeast(1)
                totalPlannedMinutes += plannedForDay
            }

            if (maxEndSoFar >= 0 && start - maxEndSoFar >= MIN_FREE_GAP_MINUTES) {
                val gapDuration = start - maxEndSoFar
                val gapIsPast = isPastDay || (isToday && start <= currentMinuteOfDay)
                entries.add(
                    TimelineEntry.Gap(
                        TimelineGap(
                            startMinutes = maxEndSoFar,
                            endMinutes = start,
                            durationMinutes = gapDuration,
                            isPast = gapIsPast
                        )
                    )
                )
            }

            // Compute overlap against earlier OPEN duration blocks only (completed tasks never trigger overlap)
            val overlapMinutes: Int
            val isStaggeredOverlap: Boolean
            if (!task.isCompleted && end != null) {
                overlapMinutes = openIntervals.maxOfOrNull { (prevStart, prevEnd) ->
                    (minOf(end, prevEnd) - maxOf(start, prevStart)).coerceAtLeast(0)
                } ?: 0
                isStaggeredOverlap = overlapMinutes > 0 && openIntervals.any { (prevStart, prevEnd) ->
                    start > prevStart && start < prevEnd
                }
                openIntervals.add(start to end)
            } else {
                overlapMinutes = 0
                isStaggeredOverlap = false
            }

            val isNow = end != null && isToday && !task.isCompleted && currentMinuteOfDay in start until end
            val isPast = if (end != null) {
                isPastDay || (isToday && end <= currentMinuteOfDay)
            } else {
                isPastDay || (isToday && start < currentMinuteOfDay)
            }
            val remaining = if (end != null && duration != null) {
                if (isNow) (end - currentMinuteOfDay).coerceAtLeast(1) else duration
            } else {
                null
            }
            val elapsedFraction = if (isNow && duration != null) {
                ((currentMinuteOfDay - start).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            } else if (isPast) {
                1f
            } else {
                0f
            }

            entries.add(
                TimelineEntry.Block(
                    TimelineBlock(
                        task = task,
                        startMinutes = start,
                        endMinutes = end,
                        durationMinutes = duration,
                        isNow = isNow,
                        isPast = isPast,
                        remainingMinutes = remaining,
                        elapsedFraction = elapsedFraction,
                        overlapMinutes = overlapMinutes,
                        isStaggeredOverlap = isStaggeredOverlap
                    )
                )
            )

            val effectiveEndForGap = (end ?: start).coerceAtMost(MINUTES_PER_DAY)
            if (effectiveEndForGap > maxEndSoFar) {
                maxEndSoFar = effectiveEndForGap
            }
        }

        val allShown = timedTasks + unscheduledTasks
        return DayTimelineSnapshot(
            epochDay = targetEpochDay,
            entries = entries,
            unscheduledTasks = unscheduledTasks,
            totalPlannedMinutes = totalPlannedMinutes,
            openCount = allShown.count { !it.isCompleted },
            completedCount = allShown.count { it.isCompleted },
            currentMinuteOfDay = currentMinuteOfDay
        )
    }

    fun resolveEndMinutes(task: Task): Int? {
        val start = (task.scheduledTimeMinutes ?: return null).coerceIn(0, MINUTES_PER_DAY - 1)
        val rawEnd = task.endTimeMinutes ?: return null
        val safeRawEnd = rawEnd.coerceIn(0, MINUTES_PER_DAY)
        val startDay = task.scheduledDateEpochDay
        val endDay = task.endDateEpochDay
        val dayDiff = if (startDay != null && endDay != null && endDay > startDay) {
            (endDay - startDay).coerceAtMost(7L).toInt()
        } else {
            0
        }
        return when {
            dayDiff > 0 -> dayDiff * MINUTES_PER_DAY + safeRawEnd
            safeRawEnd > start -> safeRawEnd
            else -> null
        }
    }

    fun formatDurationShort(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }
}
