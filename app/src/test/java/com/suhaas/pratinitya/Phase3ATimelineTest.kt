package com.suhaas.pratinitya

import com.suhaas.pratinitya.domain.model.AppPreferences
import com.suhaas.pratinitya.domain.model.Priority
import com.suhaas.pratinitya.domain.model.ScheduleBucket
import com.suhaas.pratinitya.domain.model.Task
import com.suhaas.pratinitya.domain.model.TaskStatus
import com.suhaas.pratinitya.domain.model.TodayViewMode
import com.suhaas.pratinitya.domain.timeline.TimelineEntry
import com.suhaas.pratinitya.domain.timeline.TodayTimelineEngine
import com.suhaas.pratinitya.ui.components.TimelineRenderItem
import com.suhaas.pratinitya.ui.components.groupTimelineEntriesForSpine
import com.suhaas.pratinitya.ui.screens.formatTimeMinutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class Phase3ATimelineTest {

    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 25).toEpochDay()
    private val tomorrow = today + 1L
    private val yesterday = today - 1L

    private fun task(
        id: Long,
        title: String,
        bucket: ScheduleBucket = ScheduleBucket.TODAY,
        day: Long? = today,
        startMins: Int? = null,
        endMins: Int? = null,
        status: TaskStatus = TaskStatus.OPEN,
        priority: Priority = Priority.NONE,
        completedAt: Long? = null,
        deletedAt: Long? = null
    ) = Task(
        id = id,
        title = title,
        scheduleBucket = bucket,
        scheduledDateEpochDay = day,
        scheduledTimeMinutes = startMins,
        endTimeMinutes = endMins,
        status = status,
        priority = priority,
        completedAt = completedAt,
        deletedAt = deletedAt
    )

    @Test
    fun splitsTimedAndUntimedAndInsertsFreeGapsCleanly() {
        val list = listOf(
            task(1, "Deep Work", startMins = 14 * 60, endMins = 15 * 60),
            task(2, "Morning Walk", startMins = 8 * 60, endMins = 8 * 60 + 45),
            task(3, "Quick Call", startMins = 9 * 60 + 15, endMins = 9 * 60 + 45), // 30m gap -> ignored (< 45m)
            task(4, "Pay bill", startMins = null), // untimed
            task(5, "Read tonight", bucket = ScheduleBucket.EVENING, startMins = null)
        )

        val snap = TodayTimelineEngine.buildForDay(
            allTasks = list,
            targetEpochDay = today,
            todayEpochDay = today,
            currentMinuteOfDay = 14 * 60 + 15,
            zoneId = zone
        )

        // Expected timeline entries: Walk (8:00-8:45), Call (9:15-9:45), Gap (9:45-14:00 = 255m), Deep Work (14:00-15:00)
        assertEquals(4, snap.entries.size)
        assertTrue(snap.entries[0] is TimelineEntry.Block)
        assertEquals("Morning Walk", (snap.entries[0] as TimelineEntry.Block).block.task.title)
        assertTrue((snap.entries[0] as TimelineEntry.Block).block.isPast)

        assertTrue(snap.entries[1] is TimelineEntry.Block)
        assertEquals("Quick Call", (snap.entries[1] as TimelineEntry.Block).block.task.title)

        assertTrue(snap.entries[2] is TimelineEntry.Gap)
        val gap = (snap.entries[2] as TimelineEntry.Gap).gap
        assertEquals(9 * 60 + 45, gap.startMinutes)
        assertEquals(14 * 60, gap.endMinutes)
        assertEquals(255, gap.durationMinutes)
        assertTrue(gap.isPast)

        assertTrue(snap.entries[3] is TimelineEntry.Block)
        val active = (snap.entries[3] as TimelineEntry.Block).block
        assertEquals("Deep Work", active.task.title)
        assertTrue(active.isNow)
        assertEquals(45, active.remainingMinutes)
        assertEquals(0.25f, active.elapsedFraction, 0.01f)

        // Planned total: 45 + 30 + 60 = 135m
        assertEquals(135, snap.totalPlannedMinutes)
        // Untimed tasks: Pay bill first, Read tonight (Evening) second
        assertEquals(listOf("Pay bill", "Read tonight"), snap.unscheduledTasks.map { it.title })
        assertEquals(5, snap.openCount)
        assertEquals(0, snap.completedCount)
    }

    @Test
    fun overlappingBlocksReportOverlapMinutesAndIgnoreCompletedBlocks() {
        val completedMillis = LocalDate.ofEpochDay(today).atTime(9, 5).toInstant(ZoneOffset.UTC).toEpochMilli()
        val list = listOf(
            // Completed 09:00-10:00 should NOT flag 09:30-10:00 as overlapping
            task(1, "Finished block", startMins = 9 * 60, endMins = 10 * 60, status = TaskStatus.COMPLETED, completedAt = completedMillis),
            task(2, "Next block", startMins = 9 * 60 + 30, endMins = 10 * 60),
            // Same-start overlap at 14:00 (14:00-14:45 vs 14:00-16:00) -> 45m overlap, NOT staggered
            task(3, "Deep work", startMins = 14 * 60, endMins = 16 * 60),
            task(4, "Client sync", startMins = 14 * 60, endMins = 14 * 60 + 45),
            // Staggered overlap at 14:30 (14:30-15:00 inside 14:00-16:00) -> 30m overlap, staggered = true
            task(5, "Quick call", startMins = 14 * 60 + 30, endMins = 15 * 60)
        )

        val snap = TodayTimelineEngine.buildForDay(
            allTasks = list,
            targetEpochDay = today,
            todayEpochDay = today,
            currentMinuteOfDay = 14 * 60 + 15,
            zoneId = zone
        )

        val blocks = snap.entries.filterIsInstance<TimelineEntry.Block>().map { it.block }
        val nextBlock = blocks.first { it.task.title == "Next block" }
        assertEquals(0, nextBlock.overlapMinutes)
        assertFalse(nextBlock.isStaggeredOverlap)

        val deepWork = blocks.first { it.task.title == "Deep work" }
        val clientSync = blocks.first { it.task.title == "Client sync" }
        // Client sync (ends 14:45) sorts before Deep work (ends 16:00), so Deep work overlaps Client sync by 45m (same-start -> not staggered)
        assertEquals(0, clientSync.overlapMinutes)
        assertEquals(45, deepWork.overlapMinutes)
        assertFalse(deepWork.isStaggeredOverlap)

        val quickCall = blocks.first { it.task.title == "Quick call" }
        assertEquals(30, quickCall.overlapMinutes)
        assertTrue(quickCall.isStaggeredOverlap)
    }

    @Test
    fun overlappingBlocksNeverProduceNegativeGaps() {
        val list = listOf(
            task(1, "Long Workshop", startMins = 10 * 60, endMins = 12 * 60),
            task(2, "Side Check-in", startMins = 10 * 60 + 30, endMins = 11 * 60),
            task(3, "Afternoon Sync", startMins = 13 * 60, endMins = 13 * 60 + 30)
        )

        val snap = TodayTimelineEngine.buildForDay(
            allTasks = list,
            targetEpochDay = today,
            todayEpochDay = today,
            currentMinuteOfDay = 9 * 60,
            zoneId = zone
        )

        // Blocks: Workshop (10-12), Side Check-in (10:30-11), Gap (12:00-13:00 = 60m), Sync (13-13:30)
        assertEquals(4, snap.entries.size)
        val gap = (snap.entries[2] as TimelineEntry.Gap).gap
        assertEquals(12 * 60, gap.startMinutes)
        assertEquals(13 * 60, gap.endMinutes)
        assertEquals(60, gap.durationMinutes)
        assertFalse(gap.isPast)
    }

    @Test
    fun completedActiveBlockIsNotMarkedUpNow() {
        val completedTodayMillis = LocalDate.ofEpochDay(today)
            .atTime(14, 10)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()
        val list = listOf(
            task(
                id = 1,
                title = "Finished Sprint",
                startMins = 14 * 60,
                endMins = 15 * 60,
                status = TaskStatus.COMPLETED,
                completedAt = completedTodayMillis
            )
        )

        val snap = TodayTimelineEngine.buildForDay(
            allTasks = list,
            targetEpochDay = today,
            todayEpochDay = today,
            currentMinuteOfDay = 14 * 60 + 20,
            zoneId = zone
        )

        assertEquals(1, snap.entries.size)
        val block = (snap.entries[0] as TimelineEntry.Block).block
        assertFalse(block.isNow)
        assertEquals(0, snap.openCount)
        assertEquals(1, snap.completedCount)
    }

    @Test
    fun overdueTasksAreExcludedFromTodayTimelineAndTomorrowFiltersCleanly() {
        val list = listOf(
            task(1, "Yesterday leftover", bucket = ScheduleBucket.SCHEDULED, day = yesterday, startMins = 10 * 60),
            task(2, "Today task", bucket = ScheduleBucket.TODAY, day = today, startMins = 11 * 60),
            task(3, "Tomorrow gym", bucket = ScheduleBucket.SCHEDULED, day = tomorrow, startMins = 7 * 60, endMins = 8 * 60),
            task(4, "Tomorrow untimed", bucket = ScheduleBucket.SCHEDULED, day = tomorrow, startMins = null),
            task(5, "Deleted task", bucket = ScheduleBucket.TODAY, day = today, startMins = 12 * 60, deletedAt = 1234L)
        )

        val todaySnap = TodayTimelineEngine.buildForDay(
            allTasks = list,
            targetEpochDay = today,
            todayEpochDay = today,
            currentMinuteOfDay = 9 * 60,
            zoneId = zone
        )
        assertEquals(1, todaySnap.entries.size)
        assertEquals("Today task", (todaySnap.entries[0] as TimelineEntry.Block).block.task.title)

        val tomorrowSnap = TodayTimelineEngine.buildForDay(
            allTasks = list,
            targetEpochDay = tomorrow,
            todayEpochDay = today,
            currentMinuteOfDay = 7 * 60 + 30, // even if clock matches 7:30, Tomorrow is NOT "Up Now"
            zoneId = zone
        )
        assertEquals(1, tomorrowSnap.entries.size)
        val gymBlock = (tomorrowSnap.entries[0] as TimelineEntry.Block).block
        assertEquals("Tomorrow gym", gymBlock.task.title)
        assertFalse(gymBlock.isNow)
        assertFalse(gymBlock.isPast)
        assertEquals(listOf("Tomorrow untimed"), tomorrowSnap.unscheduledTasks.map { it.title })
    }

    @Test
    fun startOnlyTask_hasNoFakeDurationOrEndTimeOnTimeline() {
        val list = listOf(
            task(1, "Prepare oats", startMins = 20 * 60, endMins = null),
            task(2, "Evening journal", startMins = 21 * 60, endMins = 21 * 60 + 20)
        )

        val snap = TodayTimelineEngine.buildForDay(
            allTasks = list,
            targetEpochDay = today,
            todayEpochDay = today,
            currentMinuteOfDay = 20 * 60 + 5,
            zoneId = zone
        )

        // Prepare oats (20:00 point-in-time), Gap (20:00-21:00 = 60m), Evening journal (21:00-21:20)
        assertEquals(3, snap.entries.size)
        val oats = (snap.entries[0] as TimelineEntry.Block).block
        assertEquals(20 * 60, oats.startMinutes)
        assertNull(oats.endMinutes)
        assertNull(oats.durationMinutes)
        assertNull(oats.remainingMinutes)
        assertFalse(oats.hasExplicitDuration)
        assertFalse(oats.isNow)
        assertTrue(oats.isPast)

        val gap = (snap.entries[1] as TimelineEntry.Gap).gap
        assertEquals(20 * 60, gap.startMinutes)
        assertEquals(21 * 60, gap.endMinutes)
        assertEquals(60, gap.durationMinutes)

        // Planned total only counts tasks with explicit end time (20m, not 20 + fake 30)
        assertEquals(20, snap.totalPlannedMinutes)
    }

    @Test
    fun midnightBoundaryDurationComputesTrueRemainingAndFormatsProperly() {
        val startOnlyLateTask = task(1, "Late deploy", startMins = 23 * 60 + 45, endMins = null)
        assertNull(TodayTimelineEngine.resolveEndMinutes(startOnlyLateTask))

        val crossMidnightTask = task(2, "Overnight build", startMins = 23 * 60 + 45, endMins = 15)
            .copy(endDateEpochDay = tomorrow)
        assertEquals(24 * 60 + 15, TodayTimelineEngine.resolveEndMinutes(crossMidnightTask))
        assertEquals("00:15", formatTimeMinutes(24 * 60 + 15, use24Hour = true))

        val snap = TodayTimelineEngine.buildForDay(
            allTasks = listOf(crossMidnightTask),
            targetEpochDay = today,
            todayEpochDay = today,
            currentMinuteOfDay = 23 * 60 + 50,
            zoneId = zone
        )
        val active = (snap.entries.single() as TimelineEntry.Block).block
        assertTrue(active.isNow)
        assertEquals(30, active.durationMinutes)
        assertEquals(25, active.remainingMinutes)

        assertEquals("0m", TodayTimelineEngine.formatDurationShort(0))
        assertEquals("30m", TodayTimelineEngine.formatDurationShort(30))
        assertEquals("1h", TodayTimelineEngine.formatDurationShort(60))
        assertEquals("1h 30m", TodayTimelineEngine.formatDurationShort(90))
        assertEquals(TodayViewMode.LIST, AppPreferences().todayViewMode)
    }

    @Test
    fun nowLinePlacement_positionsBetweenTasksAndAutoHidesDuringUpNowOrOtherDays() {
        val list = listOf(
            task(1, "Morning walk", startMins = 8 * 60),
            task(2, "Deep work", startMins = 14 * 60, endMins = 16 * 60),
            task(3, "Grocery run", startMins = 20 * 60, endMins = 21 * 60)
        )

        // 07:15 (before first) -> NowMarker at index 0
        val earlySnap = TodayTimelineEngine.buildForDay(list, today, today, currentMinuteOfDay = 7 * 60 + 15, zoneId = zone)
        val earlyItems = groupTimelineEntriesForSpine(earlySnap.entries, isToday = true, currentMinuteOfDay = earlySnap.currentMinuteOfDay)
        assertTrue(earlyItems.first() is TimelineRenderItem.NowMarker)
        assertEquals(7 * 60 + 15, (earlyItems.first() as TimelineRenderItem.NowMarker).minuteOfDay)

        // 08:52 (between 08:00 and 14:00 gap) -> right after Morning walk, before gap
        val midSnap = TodayTimelineEngine.buildForDay(list, today, today, currentMinuteOfDay = 8 * 60 + 52, zoneId = zone)
        val midItems = groupTimelineEntriesForSpine(midSnap.entries, isToday = true, currentMinuteOfDay = midSnap.currentMinuteOfDay)
        assertTrue(midItems[0] is TimelineRenderItem.SlotGroup)
        assertTrue(midItems[1] is TimelineRenderItem.NowMarker)
        assertTrue(midItems[2] is TimelineRenderItem.Gap)

        // 14:30 (during active Deep work Up Now) -> auto-hidden
        val activeSnap = TodayTimelineEngine.buildForDay(list, today, today, currentMinuteOfDay = 14 * 60 + 30, zoneId = zone)
        val activeItems = groupTimelineEntriesForSpine(activeSnap.entries, isToday = true, currentMinuteOfDay = activeSnap.currentMinuteOfDay)
        assertTrue(activeItems.none { it is TimelineRenderItem.NowMarker })

        // 21:15 (after last task) -> NowMarker at end
        val lateSnap = TodayTimelineEngine.buildForDay(list, today, today, currentMinuteOfDay = 21 * 60 + 15, zoneId = zone)
        val lateItems = groupTimelineEntriesForSpine(lateSnap.entries, isToday = true, currentMinuteOfDay = lateSnap.currentMinuteOfDay)
        assertTrue(lateItems.last() is TimelineRenderItem.NowMarker)

        // Tomorrow -> never shows NowMarker
        val tomorrowItems = groupTimelineEntriesForSpine(midSnap.entries, isToday = false, currentMinuteOfDay = 8 * 60 + 52)
        assertTrue(tomorrowItems.none { it is TimelineRenderItem.NowMarker })
    }
}
