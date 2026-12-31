package com.suhaas.pratinitya

import com.suhaas.pratinitya.data.local.DatabaseTransactionRunner
import com.suhaas.pratinitya.data.local.converter.PratinityaConverters
import com.suhaas.pratinitya.data.local.entity.AreaEntity
import com.suhaas.pratinitya.data.local.entity.ProjectEntity
import com.suhaas.pratinitya.data.local.entity.ProjectHeadingEntity
import com.suhaas.pratinitya.data.local.entity.TaskEntity
import com.suhaas.pratinitya.domain.model.Area
import com.suhaas.pratinitya.domain.model.Attachment
import com.suhaas.pratinitya.domain.model.AttachmentType
import com.suhaas.pratinitya.domain.model.FocusPhase
import com.suhaas.pratinitya.domain.model.Priority
import com.suhaas.pratinitya.domain.model.Project
import com.suhaas.pratinitya.domain.model.ProjectHeading
import com.suhaas.pratinitya.domain.model.RecurrenceFrequency
import com.suhaas.pratinitya.domain.model.RecurrenceMode
import com.suhaas.pratinitya.domain.model.RecurrenceRule
import com.suhaas.pratinitya.domain.model.Reminder
import com.suhaas.pratinitya.domain.model.ScheduleBucket
import com.suhaas.pratinitya.domain.model.Subtask
import com.suhaas.pratinitya.domain.model.Task
import com.suhaas.pratinitya.domain.model.TaskStatus
import com.suhaas.pratinitya.domain.model.TimeSession
import com.suhaas.pratinitya.domain.model.TimeSessionStatus
import com.suhaas.pratinitya.domain.model.TimeTrackingMode
import com.suhaas.pratinitya.domain.recurrence.RecurrenceCalculator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.TimeZone

class RecurrenceAndDatabaseTest {

    @Test
    fun fixedSchedule_weeklyDaysOfWeek_advancesAcrossSelectedDaysAndInterval() {
        val rule = RecurrenceRule(
            mode = RecurrenceMode.FIXED_SCHEDULE,
            frequency = RecurrenceFrequency.WEEKLY,
            interval = 2,
            daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)
        )
        val monday = LocalDate.of(2026, 12, 7) // Monday

        val nextSameWeek = RecurrenceCalculator.nextOccurrenceDate(
            rule = rule,
            scheduledDate = monday,
            completionDate = monday
        )
        assertEquals(LocalDate.of(2026, 12, 9), nextSameWeek) // Wednesday same week

        val nextAfterWednesday = RecurrenceCalculator.nextOccurrenceDate(
            rule = rule,
            scheduledDate = LocalDate.of(2026, 12, 9),
            completionDate = LocalDate.of(2026, 12, 9)
        )
        assertEquals(LocalDate.of(2026, 12, 21), nextAfterWednesday) // Monday 2 weeks later
    }

    @Test
    fun fixedSchedule_monthlyClampsEndOfMonth() {
        val rule = RecurrenceRule(
            mode = RecurrenceMode.FIXED_SCHEDULE,
            frequency = RecurrenceFrequency.MONTHLY,
            interval = 1,
            dayOfMonth = 31
        )
        val jan31 = LocalDate.of(2026, 1, 31)

        val next = RecurrenceCalculator.nextOccurrenceDate(
            rule = rule,
            scheduledDate = jan31,
            completionDate = jan31
        )
        assertEquals(LocalDate.of(2026, 2, 28), next)
    }

    @Test
    fun afterCompletion_usesCompletionDateInsteadOfOriginalSchedule() {
        val rule = RecurrenceRule(
            mode = RecurrenceMode.AFTER_COMPLETION,
            frequency = RecurrenceFrequency.DAILY,
            interval = 3
        )
        val scheduled = LocalDate.of(2026, 12, 1)
        val completedLate = LocalDate.of(2026, 12, 5)

        val next = RecurrenceCalculator.nextOccurrenceDate(
            rule = rule,
            scheduledDate = scheduled,
            completionDate = completedLate
        )
        assertEquals(LocalDate.of(2026, 12, 8), next)
    }

    @Test
    fun recurrenceStopsWhenPastEndDate() {
        val rule = RecurrenceRule(
            mode = RecurrenceMode.FIXED_SCHEDULE,
            frequency = RecurrenceFrequency.DAILY,
            interval = 1,
            endDateEpochDay = LocalDate.of(2026, 12, 5).toEpochDay()
        )
        val dec5 = LocalDate.of(2026, 12, 5)

        val next = RecurrenceCalculator.nextOccurrenceDate(
            rule = rule,
            scheduledDate = dec5,
            completionDate = dec5
        )
        assertNull(next)
    }

    @Test
    fun fixedSchedule_weeklyRespectsSundayWeekStart() {
        val rule = RecurrenceRule(
            mode = RecurrenceMode.FIXED_SCHEDULE,
            frequency = RecurrenceFrequency.WEEKLY,
            interval = 2,
            daysOfWeek = setOf(DayOfWeek.SUNDAY, DayOfWeek.WEDNESDAY)
        )
        val sunday = LocalDate.of(2026, 12, 6) // Sunday
        val next = RecurrenceCalculator.nextOccurrenceDate(
            rule = rule,
            scheduledDate = sunday,
            completionDate = sunday,
            weekStartDay = DayOfWeek.SUNDAY
        )
        // With Sunday start-of-week, Wednesday Dec 9 is later in the SAME week
        assertEquals(LocalDate.of(2026, 12, 9), next)
    }

    @Test
    fun fixedSchedule_overdueMonthlyCatchupPreservesOriginalDayOfMonth() {
        val rule = RecurrenceRule(
            mode = RecurrenceMode.FIXED_SCHEDULE,
            frequency = RecurrenceFrequency.MONTHLY,
            interval = 1,
            dayOfMonth = null
        )
        val jan31 = LocalDate.of(2026, 1, 31)
        val completedMar10 = LocalDate.of(2026, 3, 10)
        val next = RecurrenceCalculator.nextOccurrenceDate(
            rule = rule,
            scheduledDate = jan31,
            completionDate = completedMar10
        )
        // Must pin original anchor day (31) across Feb 28 instead of drifting to Mar 28
        assertEquals(LocalDate.of(2026, 3, 31), next)
    }

    @Test
    fun fixedSchedule_yesterdayDailyTaskCompletedTodayMorningSpawnsToday() {
        val rule = RecurrenceRule(
            mode = RecurrenceMode.FIXED_SCHEDULE,
            frequency = RecurrenceFrequency.DAILY,
            interval = 1
        )
        val yesterday = LocalDate.of(2026, 12, 30)
        val today = LocalDate.of(2026, 12, 31)

        // Completing yesterday's daily task this morning must spawn TODAY (Dec 31), not skip to Jan 1
        val next = RecurrenceCalculator.nextOccurrenceDate(
            rule = rule,
            scheduledDate = yesterday,
            completionDate = today
        )
        assertEquals(today, next)

        // Completing today's daily task today still spawns TOMORROW (Jan 1)
        val nextAfterToday = RecurrenceCalculator.nextOccurrenceDate(
            rule = rule,
            scheduledDate = today,
            completionDate = today
        )
        assertEquals(LocalDate.of(2027, 1, 1), nextAfterToday)

        // Completing a 4-day-overdue daily task today catches up to TODAY (Dec 31) without flooding past days
        val nextAfterMultiDayOverdue = RecurrenceCalculator.nextOccurrenceDate(
            rule = rule,
            scheduledDate = LocalDate.of(2026, 12, 27),
            completionDate = today
        )
        assertEquals(today, nextAfterMultiDayOverdue)
    }

    @Test
    fun totalTrackedSeconds_excludesCanceledSessions() {
        val task = Task(
            id = 1L,
            title = "Study",
            timeSessions = listOf(
                TimeSession(id = 1L, taskId = 1L, mode = TimeTrackingMode.FOCUS_TIMER, phase = FocusPhase.FOCUS, status = TimeSessionStatus.COMPLETED, startedAtMillis = 100L, elapsedSeconds = 1500),
                TimeSession(id = 2L, taskId = 1L, mode = TimeTrackingMode.FOCUS_TIMER, phase = FocusPhase.FOCUS, status = TimeSessionStatus.CANCELED, startedAtMillis = 200L, elapsedSeconds = 600)
            )
        )
        assertEquals(1500, task.totalTrackedSeconds)
    }

    @Test
    fun nlpTimeOnly_marksImplicitTimeDateSoFutureSelectionIsPreserved() {
        val parsed = com.suhaas.pratinitya.domain.nlp.TaskNaturalLanguageParser.parse(
            input = "Gym 7am",
            today = LocalDate.of(2026, 12, 30)
        )
        assertTrue(parsed.isImplicitTimeDate)

        val explicitParsed = com.suhaas.pratinitya.domain.nlp.TaskNaturalLanguageParser.parse(
            input = "Gym tomorrow 7am",
            today = LocalDate.of(2026, 12, 30)
        )
        assertFalse(explicitParsed.isImplicitTimeDate)
    }

    @Test
    fun completingRecurringTask_createsNextOccurrenceWithResetSubtasks() = runBlocking {
        val taskDao = FakeTaskDao()
        val subtaskDao = FakeSubtaskDao()
        val repository = createTestRepository(taskDao = taskDao, subtaskDao = subtaskDao)

        val rule = RecurrenceRule(
            mode = RecurrenceMode.AFTER_COMPLETION,
            frequency = RecurrenceFrequency.DAILY,
            interval = 2
        )
        val today = LocalDate.of(2026, 12, 5)
        val taskId = repository.addTask(
            title = "Water plants",
            priority = Priority.MEDIUM,
            scheduleBucket = ScheduleBucket.TODAY,
            recurrenceRule = rule
        )
        subtaskDao.insertSubtask(
            com.suhaas.pratinitya.data.local.entity.SubtaskEntity(
                taskId = taskId,
                title = "Living room",
                isCompleted = true
            )
        )

        val initialTask = repository.getTasks().first().single()
        repository.toggleComplete(initialTask, completionDate = today)

        val allTasks = repository.getTasks().first()
        assertEquals(2, allTasks.size)

        val completed = allTasks.first { it.isCompleted }
        val next = allTasks.first { !it.isCompleted }

        assertEquals(TaskStatus.COMPLETED, completed.status)
        assertNotNull(completed.completedAt)
        assertEquals(LocalDate.of(2026, 12, 7).toEpochDay(), next.scheduledDateEpochDay)
        assertEquals(ScheduleBucket.SCHEDULED, next.scheduleBucket)
        assertEquals(Priority.MEDIUM, next.priority)
        assertEquals(completed.id, next.parentTemplateId)

        val clonedSubtasks = subtaskDao.getSubtasksForTaskOnce(next.id)
        assertEquals(1, clonedSubtasks.size)
        assertEquals("Living room", clonedSubtasks.single().title)
        assertFalse(clonedSubtasks.single().isCompleted)
    }

    @Test
    fun recompletingRecurringTask_doesNotSpawnDuplicateOccurrence_andRunsInTransaction() = runBlocking {
        var transactionCount = 0
        val countingRunner = object : DatabaseTransactionRunner {
            override suspend fun <R> runInTransaction(block: suspend () -> R): R {
                transactionCount++
                return block()
            }
        }
        val taskDao = FakeTaskDao()
        val repository = createTestRepository(taskDao = taskDao, transactionRunner = countingRunner)

        val rule = RecurrenceRule(
            mode = RecurrenceMode.FIXED_SCHEDULE,
            frequency = RecurrenceFrequency.DAILY,
            interval = 1
        )
        val dec5 = LocalDate.of(2026, 12, 5)
        repository.addTask(
            title = "Daily review",
            scheduledDateEpochDay = dec5.toEpochDay(),
            scheduleBucket = ScheduleBucket.TODAY,
            recurrenceRule = rule
        )

        val original = repository.getTasks().first().single()
        repository.toggleComplete(original, completionDate = dec5)
        assertEquals(2, repository.getTasks().first().size)
        assertEquals(1, transactionCount)

        // Uncheck and re-check the original occurrence: must NOT create a duplicate Dec 6 task.
        val completedOriginal = repository.getTasks().first().first { it.id == original.id }
        repository.toggleComplete(completedOriginal, completionDate = dec5)
        val reopenedOriginal = repository.getTasks().first().first { it.id == original.id }
        repository.toggleComplete(reopenedOriginal, completionDate = dec5)

        val tasksAfterRecomplete = repository.getTasks().first()
        assertEquals(2, tasksAfterRecomplete.size)
        assertEquals(3, transactionCount)

        // Completing the Dec 6 occurrence legitimately creates Dec 7.
        val dec6Occurrence = tasksAfterRecomplete.first { !it.isCompleted }
        repository.toggleComplete(dec6Occurrence, completionDate = LocalDate.of(2026, 12, 6))
        val tasksAfterSecond = repository.getTasks().first()
        assertEquals(3, tasksAfterSecond.size)
        assertEquals(
            LocalDate.of(2026, 12, 7).toEpochDay(),
            tasksAfterSecond.first { !it.isCompleted }.scheduledDateEpochDay
        )
    }

    @Test
    fun restoreTask_recreatesTaskWithChildrenAndSanitizesMissingForeignKeys() = runBlocking {
        val taskDao = FakeTaskDao()
        val areaDao = FakeAreaDao(listOf(AreaEntity(id = 10L, title = "Work")))
        val projectDao = FakeProjectDao(
            initialProjects = listOf(ProjectEntity(id = 20L, title = "Launch", areaId = 10L))
        )
        val subtaskDao = FakeSubtaskDao()
        val reminderDao = FakeReminderDao()
        val attachmentDao = FakeAttachmentDao()
        val timeSessionDao = FakeTimeSessionDao()
        var transactionCount = 0
        val runner = object : DatabaseTransactionRunner {
            override suspend fun <R> runInTransaction(block: suspend () -> R): R {
                transactionCount++
                return block()
            }
        }
        val repository = createTestRepository(
            taskDao = taskDao,
            areaDao = areaDao,
            projectDao = projectDao,
            subtaskDao = subtaskDao,
            reminderDao = reminderDao,
            attachmentDao = attachmentDao,
            timeSessionDao = timeSessionDao,
            transactionRunner = runner
        )

        val deletedTask = Task(
            id = 42L,
            title = "Prepare release notes",
            notes = "Include changelog",
            priority = Priority.HIGH,
            areaId = 10L,
            projectId = 20L,
            headingId = 999L, // Missing heading should be cleared safely
            subtasks = listOf(Subtask(id = 1L, taskId = 42L, title = "Draft bullet points")),
            reminders = listOf(Reminder(id = 2L, taskId = 42L, triggerAtMillis = 999_999L)),
            attachments = listOf(
                Attachment(id = 3L, taskId = 42L, type = AttachmentType.LINK, uri = "https://example.com", displayName = "Spec")
            ),
            timeSessions = listOf(
                TimeSession(id = 4L, taskId = 42L, status = TimeSessionStatus.COMPLETED, elapsedSeconds = 1500)
            )
        )

        val restoredId = repository.restoreTask(deletedTask)

        assertEquals(1, transactionCount)
        assertEquals(42L, restoredId)
        val restored = repository.getTasks().first().single()
        assertEquals("Prepare release notes", restored.title)
        assertEquals(10L, restored.areaId)
        assertEquals(20L, restored.projectId)
        assertNull(restored.headingId)
        assertEquals(1, subtaskDao.getSubtasksForTaskOnce(42L).size)
        assertEquals(1, reminderDao.items.value.size)
        assertEquals(1, attachmentDao.items.value.size)
        assertEquals(1, timeSessionDao.items.value.size)
    }

    @Test
    fun daysBitmaskAndConverters_roundTripCleanly() {
        val days = setOf(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY, DayOfWeek.SUNDAY)
        val bitmask = RecurrenceRule(daysOfWeek = days).toDaysBitmask()
        assertEquals(days, RecurrenceRule.fromDaysBitmask(bitmask))

        val converters = PratinityaConverters()
        assertEquals(TaskStatus.CANCELED, converters.toTaskStatus(converters.fromTaskStatus(TaskStatus.CANCELED)))
        assertEquals(ScheduleBucket.EVENING, converters.toScheduleBucket(converters.fromScheduleBucket(ScheduleBucket.EVENING)))
        assertEquals(RecurrenceMode.AFTER_COMPLETION, converters.toRecurrenceMode(converters.fromRecurrenceMode(RecurrenceMode.AFTER_COMPLETION)))
        assertEquals(RecurrenceFrequency.YEARLY, converters.toRecurrenceFrequency(converters.fromRecurrenceFrequency(RecurrenceFrequency.YEARLY)))
        assertEquals(AttachmentType.AUDIO, converters.toAttachmentType(converters.fromAttachmentType(AttachmentType.AUDIO)))
        assertEquals(TimeTrackingMode.STOPWATCH, converters.toTimeTrackingMode(converters.fromTimeTrackingMode(TimeTrackingMode.STOPWATCH)))
        assertEquals(FocusPhase.SHORT_BREAK, converters.toFocusPhase(converters.fromFocusPhase(FocusPhase.SHORT_BREAK)))
        assertEquals(TimeSessionStatus.PAUSED, converters.toTimeSessionStatus(converters.fromTimeSessionStatus(TimeSessionStatus.PAUSED)))
        assertTrue(converters.toRecurrenceFrequency(null) == null)
    }

    @Test
    fun datePickerUtcHelpers_roundTripAcrossNegativeAndPositiveTimezones() {
        val originalZone = TimeZone.getDefault()
        val targetDate = LocalDate.of(2026, 12, 17)
        val epochDay = targetDate.toEpochDay()
        try {
            listOf("UTC", "Asia/Kolkata", "America/Los_Angeles", "Pacific/Kiritimati").forEach { zoneId ->
                TimeZone.setDefault(TimeZone.getTimeZone(zoneId))
                val utcMillis = Task.epochDayToUtcMillis(epochDay)
                assertEquals(
                    "Round-trip failed in timezone $zoneId",
                    epochDay,
                    Task.utcMillisToEpochDay(utcMillis)
                )
            }
        } finally {
            TimeZone.setDefault(originalZone)
        }
    }

    @Test
    fun monthlyAndYearlyRecurrence_preservesOriginalAnchorDayAcrossShortMonths() = runBlocking {
        val taskDao = FakeTaskDao()
        val repository = createTestRepository(taskDao = taskDao)
        val jan31 = LocalDate.of(2026, 1, 31)
        val id = repository.addTask(
            title = "Pay rent",
            scheduledDateEpochDay = jan31.toEpochDay(),
            recurrenceRule = RecurrenceRule(
                mode = RecurrenceMode.FIXED_SCHEDULE,
                frequency = RecurrenceFrequency.MONTHLY,
                interval = 1
            )
        )

        // Jan 31 -> Feb 28 (anchor day 31 saved)
        val first = repository.getTasks().first().first { it.id == id }
        val r1 = repository.toggleComplete(first, completionDate = jan31, zoneId = java.time.ZoneOffset.UTC)
        val second = repository.getTasks().first().first { it.id == r1.nextTaskId }
        assertEquals(LocalDate.of(2026, 2, 28).toEpochDay(), second.scheduledDateEpochDay)
        assertEquals(31, second.recurrenceRule.dayOfMonth)

        // Feb 28 -> Mar 31 (no drift!)
        val r2 = repository.toggleComplete(second, completionDate = LocalDate.of(2026, 2, 28), zoneId = java.time.ZoneOffset.UTC)
        val third = repository.getTasks().first().first { it.id == r2.nextTaskId }
        assertEquals(LocalDate.of(2026, 3, 31).toEpochDay(), third.scheduledDateEpochDay)

        // Yearly Feb 29 leap year anchor -> Feb 28 -> Feb 29 next leap year
        val leapRule = RecurrenceRule(
            mode = RecurrenceMode.FIXED_SCHEDULE,
            frequency = RecurrenceFrequency.YEARLY,
            interval = 1,
            dayOfMonth = 29
        )
        val next2025 = RecurrenceCalculator.nextOccurrenceDate(leapRule, LocalDate.of(2024, 2, 29), LocalDate.of(2024, 2, 29))
        assertEquals(LocalDate.of(2025, 2, 28), next2025)
        val next2028 = RecurrenceCalculator.nextOccurrenceDate(leapRule, LocalDate.of(2027, 2, 28), LocalDate.of(2027, 2, 28))
        assertEquals(LocalDate.of(2028, 2, 29), next2028)
    }

    @Test
    fun recurringCompletion_copiesTagsAndShiftsRemindersOntoNextOccurrence() = runBlocking {
        val zone = java.time.ZoneOffset.UTC
        val day1 = LocalDate.of(2026, 12, 20)
        val day1Trigger = day1.atTime(20, 0).atZone(zone).toInstant().toEpochMilli()
        val taskDao = FakeTaskDao()
        val reminderDao = FakeReminderDao()
        val copiedCrossRefs = mutableListOf<com.suhaas.pratinitya.data.local.entity.TaskTagCrossRef>()
        val tagDao = object : com.suhaas.pratinitya.data.local.dao.TagDao by com.suhaas.pratinitya.data.local.dao.NoOpTagDao {
            override suspend fun getTagIdsForTask(taskId: Long): List<Long> =
                copiedCrossRefs.filter { it.taskId == taskId }.map { it.tagId }
            override suspend fun insertTaskTagCrossRef(crossRef: com.suhaas.pratinitya.data.local.entity.TaskTagCrossRef) {
                copiedCrossRefs.add(crossRef)
            }
        }
        val repository = createTestRepository(taskDao = taskDao, reminderDao = reminderDao, tagDao = tagDao)

        val taskId = repository.addTask(
            title = "Prepare oats",
            scheduledDateEpochDay = day1.toEpochDay(),
            scheduledTimeMinutes = 20 * 60,
            recurrenceRule = RecurrenceRule(
                mode = RecurrenceMode.FIXED_SCHEDULE,
                frequency = RecurrenceFrequency.DAILY,
                interval = 1
            )
        )
        copiedCrossRefs.add(com.suhaas.pratinitya.data.local.entity.TaskTagCrossRef(taskId = taskId, tagId = 7L))
        repository.addReminder(
            Reminder(
                taskId = taskId,
                triggerAtMillis = day1Trigger,
                offsetMinutesBefore = 0
            )
        )

        val task = repository.getTasks().first().first { it.id == taskId }
        val result = repository.toggleComplete(task, completionDate = day1, zoneId = zone)

        assertNotNull(result.nextTaskId)
        val nextTaskId = result.nextTaskId!!
        assertEquals(listOf(7L), tagDao.getTagIdsForTask(nextTaskId))
        assertEquals(1, result.createdReminders.size)
        val expectedDay2Trigger = day1.plusDays(1).atTime(20, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedDay2Trigger, result.createdReminders.single().triggerAtMillis)
        assertEquals(0, result.createdReminders.single().offsetMinutesBefore)
    }

    @Test
    fun syncReminders_recomputesOnRescheduleDisablesOnSomedayAndHandlesTimezoneAndDue() = runBlocking {
        val utc = java.time.ZoneOffset.UTC
        val day1 = LocalDate.of(2026, 12, 27)
        val nowMillis = day1.atTime(10, 0).atZone(utc).toInstant().toEpochMilli()
        val taskDao = FakeTaskDao()
        val reminderDao = FakeReminderDao()
        val repository = createTestRepository(taskDao = taskDao, reminderDao = reminderDao)

        val taskId = repository.addTask(
            title = "Call Mom",
            scheduledDateEpochDay = day1.toEpochDay(),
            scheduledTimeMinutes = 14 * 60
        )
        val remId = repository.addReminder(
            Reminder(
                taskId = taskId,
                triggerAtMillis = day1.atTime(14, 0).atZone(utc).toInstant().toEpochMilli(),
                offsetMinutesBefore = 0
            )
        )

        // Reschedule to 16:00 -> offset reminder shifts to 16:00
        val movedTask = repository.getTasks().first().single().copy(scheduledTimeMinutes = 16 * 60)
        repository.updateTask(movedTask)
        val rescheduled = repository.syncRemindersForUpdatedTask(movedTask, utc, nowMillis)
        assertEquals(1, rescheduled.remindersToSchedule.size)
        assertEquals(
            day1.atTime(16, 0).atZone(utc).toInstant().toEpochMilli(),
            rescheduled.remindersToSchedule.single().triggerAtMillis
        )

        // Timezone shift (+05:30) recomputes wall-clock 16:00 in new zone
        val ist = java.time.ZoneId.of("Asia/Kolkata")
        repository.recomputeOffsetRemindersForTimezone(ist, nowMillis)
        assertEquals(
            day1.atTime(16, 0).atZone(ist).toInstant().toEpochMilli(),
            reminderDao.getReminderById(remId)?.triggerAtMillis
        )

        // Due reminder catch-up returns open task's missed reminder
        val afterDue = day1.atTime(17, 0).atZone(ist).toInstant().toEpochMilli()
        val due = repository.getDueRemindersWithTasks(afterDue)
        assertEquals(1, due.size)
        assertEquals(remId, due.single().first.id)

        // Move to Someday -> disables reminder and cancels alarm
        val somedayTask = movedTask.copy(
            scheduleBucket = ScheduleBucket.SOMEDAY,
            scheduledDateEpochDay = null,
            scheduledTimeMinutes = null
        )
        repository.updateTask(somedayTask)
        val somedaySync = repository.syncRemindersForUpdatedTask(somedayTask, ist, nowMillis)
        assertTrue(somedaySync.remindersToSchedule.isEmpty())
        assertEquals(listOf(remId), somedaySync.reminderIdsToCancel)
        assertEquals(false, reminderDao.getReminderById(remId)?.isEnabled)
    }

    @Test
    fun completeFocusSessionIfRunning_isAtomicAndSingleWinner() = runBlocking {
        val timeSessionDao = FakeTimeSessionDao()
        val repository = createTestRepository(timeSessionDao = timeSessionDao)
        val sessionId = repository.startTimeSession(
            taskId = null,
            mode = TimeTrackingMode.FOCUS_TIMER,
            phase = FocusPhase.FOCUS,
            targetDurationSeconds = 1500,
            startedAtMillis = 1_000L
        )

        val firstWinner = repository.completeFocusSessionIfRunning(sessionId, completedAtMillis = 1_501_000L)
        val secondCaller = repository.completeFocusSessionIfRunning(sessionId, completedAtMillis = 1_501_500L)

        assertNotNull(firstWinner)
        assertEquals(TimeSessionStatus.COMPLETED, firstWinner?.status)
        assertEquals(1500, firstWinner?.elapsedSeconds)
        assertNull(secondCaller)
    }

    @Test
    fun deleteAreaAndProject_movesUndatedAnytimeTasksToInboxAndBulkMoveShiftsMultiDay() = runBlocking {
        val areaDao = FakeAreaDao(listOf(AreaEntity(id = 1L, title = "Temp Area")))
        val projectDao = FakeProjectDao(listOf(ProjectEntity(id = 2L, title = "Temp Project", areaId = null)))
        val taskDao = FakeTaskDao(
            listOf(
                TaskEntity(id = 10L, title = "Area undated", areaId = 1L, projectId = null, scheduleBucket = ScheduleBucket.ANYTIME),
                TaskEntity(id = 11L, title = "Project undated", areaId = null, projectId = 2L, scheduleBucket = ScheduleBucket.ANYTIME),
                TaskEntity(
                    id = 12L,
                    title = "Multi-day",
                    scheduleBucket = ScheduleBucket.SCHEDULED,
                    scheduledDateEpochDay = 100L,
                    endDateEpochDay = 103L
                )
            )
        )
        val repository = createTestRepository(taskDao = taskDao, areaDao = areaDao, projectDao = projectDao)

        repository.deleteArea(Area(id = 1L, title = "Temp Area"))
        assertEquals(ScheduleBucket.INBOX, taskDao.getTaskById(10L)?.scheduleBucket)

        repository.deleteProject(Project(id = 2L, title = "Temp Project"))
        assertEquals(ScheduleBucket.INBOX, taskDao.getTaskById(11L)?.scheduleBucket)

        val multiDay = repository.getTasks().first().first { it.id == 12L }
        repository.bulkMoveToToday(listOf(multiDay), todayEpochDay = 200L)
        val shifted = taskDao.getTaskById(12L)
        assertEquals(200L, shifted?.scheduledDateEpochDay)
        assertEquals(203L, shifted?.endDateEpochDay)
    }

    @Test
    fun recurringCompletion_stillSpawnsNextOccurrenceWhenOlderOccurrenceWasReopened() = runBlocking {
        val zone = java.time.ZoneOffset.UTC
        val day1 = LocalDate.of(2026, 12, 20)
        val day2 = day1.plusDays(1)
        val taskDao = FakeTaskDao()
        val repository = createTestRepository(taskDao = taskDao)

        val day1Id = repository.addTask(
            title = "Daily journal",
            scheduledDateEpochDay = day1.toEpochDay(),
            recurrenceRule = RecurrenceRule(
                mode = RecurrenceMode.FIXED_SCHEDULE,
                frequency = RecurrenceFrequency.DAILY,
                interval = 1
            )
        )
        val day1Task = repository.getTasks().first().first { it.id == day1Id }
        val r1 = repository.toggleComplete(day1Task, completionDate = day1, zoneId = zone)
        assertNotNull(r1.nextTaskId)

        // User accidentally reopens Day 1, then completes Day 2 -> Day 3 MUST still be spawned!
        val completedDay1 = repository.getTasks().first().first { it.id == day1Id }
        repository.toggleComplete(completedDay1, completionDate = day2, zoneId = zone)

        val day2Task = repository.getTasks().first().first { it.id == r1.nextTaskId }
        val r2 = repository.toggleComplete(day2Task, completionDate = day2, zoneId = zone)
        assertNotNull(r2.nextTaskId)
        val day3Task = repository.getTasks().first().first { it.id == r2.nextTaskId }
        assertEquals(day2.plusDays(1).toEpochDay(), day3Task.scheduledDateEpochDay)
    }

    @Test
    fun deleteHeadingClearsTaskHeadingIdsAndUpdateTaskSanitizesStaleForeignKeys() = runBlocking {
        val projectDao = FakeProjectDao(
            initialProjects = listOf(
                ProjectEntity(id = 10L, title = "Project A"),
                ProjectEntity(id = 20L, title = "Project B")
            ),
            initialHeadings = listOf(
                ProjectHeadingEntity(id = 100L, projectId = 10L, title = "Phase 1"),
                ProjectHeadingEntity(id = 200L, projectId = 20L, title = "Other Heading")
            )
        )
        val taskDao = FakeTaskDao(
            listOf(
                TaskEntity(
                    id = 1L,
                    title = "Under Phase 1",
                    scheduleBucket = ScheduleBucket.ANYTIME,
                    projectId = 10L,
                    headingId = 100L
                )
            )
        )
        val repository = createTestRepository(taskDao = taskDao, projectDao = projectDao)

        // Deleting heading explicitly clears headingId on tasks so Room invalidates tasks Flow
        repository.deleteHeading(ProjectHeading(id = 100L, projectId = 10L, title = "Phase 1"))
        val afterDelete = taskDao.getTaskById(1L)
        assertEquals(10L, afterDelete?.projectId)
        assertNull(afterDelete?.headingId)

        // Updating a task with a stale deleted headingId or cross-project headingId sanitizes to null
        val loaded = repository.getTasks().first().first { it.id == 1L }
        repository.updateTask(loaded.copy(title = "Edited", headingId = 100L))
        assertNull(taskDao.getTaskById(1L)?.headingId)
        assertEquals("Edited", taskDao.getTaskById(1L)?.title)

        repository.updateTask(loaded.copy(title = "Cross-project", headingId = 200L))
        assertNull(taskDao.getTaskById(1L)?.headingId)
    }

    @Test
    fun moveTaskToHeadingAndReorderUpdatesHeadingAndSortOrderAtomically() = runBlocking {
        val projectDao = FakeProjectDao(
            initialProjects = listOf(ProjectEntity(id = 10L, title = "Goa Trip")),
            initialHeadings = listOf(
                ProjectHeadingEntity(id = 101L, projectId = 10L, title = "Before Leaving"),
                ProjectHeadingEntity(id = 102L, projectId = 10L, title = "At the Beach")
            )
        )
        val taskDao = FakeTaskDao(
            listOf(
                TaskEntity(id = 1L, title = "Book flights", projectId = 10L, headingId = null, sortOrder = 10),
                TaskEntity(id = 2L, title = "Pack bags", projectId = 10L, headingId = 101L, sortOrder = 10),
                TaskEntity(id = 3L, title = "Print tickets", projectId = 10L, headingId = 101L, sortOrder = 20)
            )
        )
        val repository = createTestRepository(taskDao = taskDao, projectDao = projectDao)
        val tasksById = repository.getTasks().first().associateBy { it.id }

        // Drag "Book flights" between "Pack bags" and "Print tickets" under Heading 101
        repository.moveTaskToHeadingAndReorder(
            task = tasksById[1L]!!,
            targetHeadingId = 101L,
            orderedTasksInTargetSection = listOf(tasksById[2L]!!, tasksById[1L]!!, tasksById[3L]!!)
        )

        assertEquals(101L, taskDao.getTaskById(1L)?.headingId)
        assertEquals(10, taskDao.getTaskById(2L)?.sortOrder)
        assertEquals(20, taskDao.getTaskById(1L)?.sortOrder)
        assertEquals(30, taskDao.getTaskById(3L)?.sortOrder)

        // Drag "Book flights" back above Heading 101 into Ungrouped (headingId = null)
        val updated1 = repository.getTasks().first().first { it.id == 1L }
        repository.moveTaskToHeadingAndReorder(
            task = updated1,
            targetHeadingId = null,
            orderedTasksInTargetSection = listOf(updated1)
        )
        assertNull(taskDao.getTaskById(1L)?.headingId)
        assertEquals(10, taskDao.getTaskById(1L)?.sortOrder)
    }

    @Test
    fun moveProjectToAreaAndReorderSyncsTasksAndOrderAtomically() = runBlocking {
        val areaDao = FakeAreaDao(listOf(AreaEntity(id = 1L, title = "Home")))
        val projectDao = FakeProjectDao(
            initialProjects = listOf(
                ProjectEntity(id = 10L, title = "Goa Trip", areaId = null, sortOrder = 10),
                ProjectEntity(id = 11L, title = "Kitchen Reno", areaId = 1L, sortOrder = 10)
            )
        )
        val taskDao = FakeTaskDao(
            listOf(TaskEntity(id = 100L, title = "Book flights", projectId = 10L, areaId = null))
        )
        val repository = createTestRepository(taskDao = taskDao, areaDao = areaDao, projectDao = projectDao)
        val projectsById = repository.getProjects().first().associateBy { it.id }

        // Move "Goa Trip" into Area 1 above "Kitchen Reno"
        repository.moveProjectToAreaAndReorder(
            project = projectsById[10L]!!,
            targetAreaId = 1L,
            orderedProjectsInTargetArea = listOf(projectsById[10L]!!, projectsById[11L]!!)
        )
        assertEquals(1L, projectDao.getProjectById(10L)?.areaId)
        assertEquals(10, projectDao.getProjectById(10L)?.sortOrder)
        assertEquals(20, projectDao.getProjectById(11L)?.sortOrder)
        assertEquals(1L, taskDao.getTaskById(100L)?.areaId)

        // Move "Goa Trip" back out to Standalone (areaId = null)
        val moved = repository.getProjects().first().first { it.id == 10L }
        repository.moveProjectToAreaAndReorder(
            project = moved,
            targetAreaId = null,
            orderedProjectsInTargetArea = listOf(moved)
        )
        assertNull(projectDao.getProjectById(10L)?.areaId)
        assertNull(taskDao.getTaskById(100L)?.areaId)
    }
}
