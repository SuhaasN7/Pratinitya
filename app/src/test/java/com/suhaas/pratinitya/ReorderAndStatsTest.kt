package com.suhaas.pratinitya

import androidx.lifecycle.viewModelScope
import com.suhaas.pratinitya.data.local.entity.AreaEntity
import com.suhaas.pratinitya.data.local.entity.ProjectEntity
import com.suhaas.pratinitya.data.local.entity.ReminderEntity
import com.suhaas.pratinitya.data.local.entity.SubtaskEntity
import com.suhaas.pratinitya.data.local.entity.TaskEntity
import com.suhaas.pratinitya.data.local.entity.TimeSessionEntity
import com.suhaas.pratinitya.domain.model.FocusPhase
import com.suhaas.pratinitya.domain.model.Priority
import com.suhaas.pratinitya.domain.model.ScheduleBucket
import com.suhaas.pratinitya.domain.model.TaskStatus
import com.suhaas.pratinitya.domain.model.TimeSession
import com.suhaas.pratinitya.domain.model.TimeSessionStatus
import com.suhaas.pratinitya.domain.model.TimeTrackingMode
import com.suhaas.pratinitya.domain.time.ClockProvider
import com.suhaas.pratinitya.notification.FocusTimerController
import com.suhaas.pratinitya.notification.ReminderScheduler
import com.suhaas.pratinitya.ui.screens.TaskViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class ReorderAndStatsTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun reorderTasks_persistsCustomOrderAcrossPriorities() = runTest {
        val taskDao = FakeTaskDao(
            listOf(
                TaskEntity(id = 1L, title = "High task", priority = Priority.HIGH.level, scheduleBucket = ScheduleBucket.INBOX, createdAt = 100L),
                TaskEntity(id = 2L, title = "Normal task", priority = Priority.NONE.level, scheduleBucket = ScheduleBucket.INBOX, createdAt = 200L),
                TaskEntity(id = 3L, title = "Low task", priority = Priority.LOW.level, scheduleBucket = ScheduleBucket.INBOX, createdAt = 300L)
            )
        )
        val repository = createTestRepository(taskDao = taskDao)

        // Default order appends by sortOrder ASC then createdAt ASC: [1, 2, 3]
        val initial = repository.getTasks().first()
        assertEquals(listOf(1L, 2L, 3L), initial.map { it.id })

        // Drag Normal task to the top -> [2, 1, 3]
        val reorderedInput = listOf(initial[1], initial[0], initial[2])
        repository.reorderTasks(reorderedInput)

        val afterReorder = repository.getTasks().first()
        assertEquals(listOf(2L, 1L, 3L), afterReorder.map { it.id })
        assertEquals(listOf(10, 20, 30), afterReorder.map { it.sortOrder })
    }

    @Test
    fun reorderSubtasks_persistsNewSequence() = runTest {
        val subtaskDao = FakeSubtaskDao()
        val repository = createTestRepository(subtaskDao = subtaskDao)
        subtaskDao.insertSubtasks(
            listOf(
                SubtaskEntity(id = 10L, taskId = 1L, title = "Step A", sortOrder = 0),
                SubtaskEntity(id = 11L, taskId = 1L, title = "Step B", sortOrder = 1),
                SubtaskEntity(id = 12L, taskId = 1L, title = "Step C", sortOrder = 2)
            )
        )
        val current = repository.getSubtasksForTask(1L).first()
        repository.reorderSubtasks(listOf(current[2], current[0], current[1]))

        val updated = subtaskDao.getSubtasksForTaskOnce(1L).sortedBy { it.sortOrder }
        assertEquals(listOf("Step C", "Step A", "Step B"), updated.map { it.title })
        assertEquals(listOf(10, 20, 30), updated.map { it.sortOrder })
    }

    @Test
    fun reorderAndMoveProjects_movesAcrossAreasAndToStandalonePreservingStyle() = runTest {
        val areaDao = FakeAreaDao(
            listOf(
                AreaEntity(id = 1L, title = "Work", colorHex = 0xFF3E7BF6, iconName = "💼"),
                AreaEntity(id = 2L, title = "Home", colorHex = 0xFF2FA968, iconName = "🏠")
            )
        )
        val projectDao = FakeProjectDao(
            initialProjects = listOf(
                ProjectEntity(id = 10L, areaId = 1L, title = "Launch v2", colorHex = 0xFF5856D6, iconName = "🚀", sortOrder = 1),
                ProjectEntity(id = 11L, areaId = 1L, title = "Docs", sortOrder = 2),
                ProjectEntity(id = 12L, areaId = 2L, title = "Renovation", sortOrder = 1)
            )
        )
        val repository = createTestRepository(areaDao = areaDao, projectDao = projectDao)

        // Reorder within Work: Docs before Launch v2
        val workProjects = repository.getProjects().first().filter { it.areaId == 1L }
        repository.reorderProjects(listOf(workProjects[1], workProjects[0]))
        val afterLocalReorder = repository.getProjects().first().filter { it.areaId == 1L }.sortedBy { it.sortOrder }
        assertEquals(listOf("Docs", "Launch v2"), afterLocalReorder.map { it.title })

        // Move "Launch v2" from Work (1) to Home (2)
        val launch = afterLocalReorder.last()
        repository.moveProjectToArea(project = launch, targetAreaId = 2L, targetSortOrder = 2)
        val movedToHome = projectDao.getProjectById(10L)
        assertNotNull(movedToHome)
        assertEquals(2L, movedToHome?.areaId)
        assertEquals(0xFF5856D6, movedToHome?.colorHex)
        assertEquals("🚀", movedToHome?.iconName)

        // Move "Launch v2" out of Home to standalone (null)
        repository.moveProjectToArea(
            project = repository.getProjects().first().first { it.id == 10L },
            targetAreaId = null,
            targetSortOrder = 1
        )
        val standalone = projectDao.getProjectById(10L)
        assertNull(standalone?.areaId)
        assertEquals("🚀", standalone?.iconName)

        // Attempting to move into a deleted/nonexistent area must be ignored safely
        repository.moveProjectToArea(
            project = repository.getProjects().first().first { it.id == 10L },
            targetAreaId = 999L
        )
        assertNull(projectDao.getProjectById(10L)?.areaId)

        // Creating a task referencing deleted Area/Project drops stale FKs instead of failing
        val created = repository.createTaskWithExtras(
            com.suhaas.pratinitya.domain.model.NewTaskDraft(
                title = "Orphan guarded task",
                areaId = 999L,
                projectId = 888L,
                headingId = 777L
            )
        )
        val savedTask = repository.getTaskSnapshot(created.taskId)
        assertNotNull(savedTask)
        assertNull(savedTask?.areaId)
        assertNull(savedTask?.projectId)
        assertNull(savedTask?.headingId)

        // Adding subtasks without explicit sortOrder appends after max existing sortOrder
        val subtaskDao = FakeSubtaskDao()
        val subRepo = createTestRepository(subtaskDao = subtaskDao)
        subtaskDao.insertSubtasks(
            listOf(
                com.suhaas.pratinitya.data.local.entity.SubtaskEntity(id = 1L, taskId = 50L, title = "First", sortOrder = 10),
                com.suhaas.pratinitya.data.local.entity.SubtaskEntity(id = 2L, taskId = 50L, title = "Second", sortOrder = 20)
            )
        )
        subRepo.addSubtask(taskId = 50L, title = "Third")
        val ordered = subtaskDao.getSubtasksForTaskOnce(50L).sortedBy { it.sortOrder }
        assertEquals(listOf("First", "Second", "Third"), ordered.map { it.title })
        assertEquals(21, ordered.last().sortOrder)
    }

    @Test
    fun snoozeReminder_updatesTriggerAndClearsTriggeredFlag() = runTest {
        val reminderDao = FakeReminderDao()
        reminderDao.insertReminder(
            ReminderEntity(
                id = 42L,
                taskId = 1L,
                triggerAtMillis = 1_000_000L,
                isEnabled = true,
                isTriggered = true
            )
        )
        val repository = createTestRepository(reminderDao = reminderDao)

        val snoozed = repository.snoozeReminder(reminderId = 42L, newTriggerAtMillis = 1_900_000L)

        assertNotNull(snoozed)
        assertEquals(1_900_000L, snoozed?.triggerAtMillis)
        assertFalse(snoozed?.isTriggered ?: true)
        val persisted = reminderDao.getReminderById(42L)
        assertEquals(1_900_000L, persisted?.triggerAtMillis)
        assertFalse(persisted?.isTriggered ?: true)
    }

    @Test
    fun dailyFocusStats_computesTodayCompletionsFocusSecondsAndStreak() = runTest(testDispatcher) {
        val zone = ZoneOffset.UTC
        val today = LocalDate.of(2026, 12, 18)
        val todayNoon = LocalDateTime.of(2026, 12, 18, 12, 0).toInstant(zone).toEpochMilli()
        val yesterdayNoon = LocalDateTime.of(2026, 12, 17, 12, 0).toInstant(zone).toEpochMilli()
        val twoDaysAgoNoon = LocalDateTime.of(2026, 12, 16, 12, 0).toInstant(zone).toEpochMilli()
        val fourDaysAgoNoon = LocalDateTime.of(2026, 12, 14, 12, 0).toInstant(zone).toEpochMilli()

        val clock = object : ClockProvider {
            override fun nowMillis(): Long = todayNoon
            override fun today(): LocalDate = today
            override fun zoneId(): ZoneId = zone
        }

        val taskDao = FakeTaskDao(
            listOf(
                TaskEntity(id = 1L, title = "Today 1", status = TaskStatus.COMPLETED, completedAt = todayNoon - 10_000L),
                TaskEntity(id = 2L, title = "Today 2", status = TaskStatus.COMPLETED, completedAt = todayNoon - 5_000L),
                TaskEntity(id = 3L, title = "Yesterday", status = TaskStatus.COMPLETED, completedAt = yesterdayNoon),
                TaskEntity(id = 4L, title = "Two days ago", status = TaskStatus.COMPLETED, completedAt = twoDaysAgoNoon),
                TaskEntity(id = 5L, title = "Four days ago", status = TaskStatus.COMPLETED, completedAt = fourDaysAgoNoon),
                TaskEntity(id = 6L, title = "Still open", status = TaskStatus.OPEN)
            )
        )
        val timeSessionDao = FakeTimeSessionDao()
        timeSessionDao.insertSessions(
            listOf(
                TimeSessionEntity(
                    id = 1L,
                    mode = TimeTrackingMode.FOCUS_TIMER,
                    phase = FocusPhase.FOCUS,
                    status = TimeSessionStatus.COMPLETED,
                    startedAtMillis = todayNoon - 3_600_000L,
                    endedAtMillis = todayNoon - 2_100_000L,
                    targetDurationSeconds = 1500,
                    elapsedSeconds = 1500
                ),
                TimeSessionEntity(
                    id = 2L,
                    mode = TimeTrackingMode.FOCUS_TIMER,
                    phase = FocusPhase.SHORT_BREAK,
                    status = TimeSessionStatus.COMPLETED,
                    startedAtMillis = todayNoon - 2_000_000L,
                    endedAtMillis = todayNoon - 1_700_000L,
                    targetDurationSeconds = 300,
                    elapsedSeconds = 300
                ),
                TimeSessionEntity(
                    id = 3L,
                    mode = TimeTrackingMode.STOPWATCH,
                    phase = FocusPhase.FOCUS,
                    status = TimeSessionStatus.COMPLETED,
                    startedAtMillis = todayNoon - 1_200_000L,
                    endedAtMillis = todayNoon - 600_000L,
                    elapsedSeconds = 600
                ),
                TimeSessionEntity(
                    id = 4L,
                    mode = TimeTrackingMode.FOCUS_TIMER,
                    phase = FocusPhase.FOCUS,
                    status = TimeSessionStatus.COMPLETED,
                    startedAtMillis = yesterdayNoon,
                    endedAtMillis = yesterdayNoon + 1_500_000L,
                    elapsedSeconds = 1500
                ),
                TimeSessionEntity(
                    id = 5L,
                    mode = TimeTrackingMode.FOCUS_TIMER,
                    phase = FocusPhase.FOCUS,
                    status = TimeSessionStatus.CANCELED,
                    startedAtMillis = todayNoon - 900_000L,
                    endedAtMillis = todayNoon - 300_000L,
                    targetDurationSeconds = 1500,
                    elapsedSeconds = 600
                )
            )
        )

        val viewModel = TaskViewModel(
            repository = createTestRepository(taskDao = taskDao, timeSessionDao = timeSessionDao),
            reminderScheduler = object : ReminderScheduler {
                override fun scheduleReminder(reminderId: Long, taskTitle: String, taskNotes: String, triggerAtMillis: Long) = Unit
                override fun cancelReminder(reminderId: Long) = Unit
            },
            focusTimerController = object : FocusTimerController {
                override fun syncSession(session: TimeSession?, taskTitle: String?) = Unit
            },
            clockProvider = clock
        )
        val statsCollector = backgroundScope.launch { viewModel.dailyFocusStats.collect {} }
        try {
            runCurrent()
            val stats = viewModel.dailyFocusStats.value
            assertEquals(2, stats.completedToday)
            // Only non-canceled FOCUS + STOPWATCH sessions from today count (1500 + 600 = 2100s; SHORT_BREAK, CANCELED, and yesterday excluded)
            assertEquals(2100, stats.focusedSecondsToday)
            // Dec 18 + Dec 17 + Dec 16 = 3-day streak (Dec 15 missing breaks streak before Dec 14)
            assertEquals(3, stats.currentStreakDays)
            assertEquals(5, stats.totalCompleted)
        } finally {
            statsCollector.cancel()
            viewModel.viewModelScope.cancel()
        }
    }

    @Test
    fun moveProjectToArea_syncsChildTasksAreaAndPermanentDeletePreservesFocusSessions() = runTest(testDispatcher) {
        val areaDao = FakeAreaDao(
            listOf(
                AreaEntity(id = 1L, title = "Work"),
                AreaEntity(id = 2L, title = "Personal")
            )
        )
        val projectDao = FakeProjectDao(
            listOf(ProjectEntity(id = 10L, areaId = 1L, title = "Website"))
        )
        val taskDao = FakeTaskDao(
            listOf(TaskEntity(id = 100L, title = "Ship hero", areaId = 1L, projectId = 10L))
        )
        val timeSessionDao = FakeTimeSessionDao()
        timeSessionDao.insertSession(
            TimeSessionEntity(
                id = 55L,
                taskId = 100L,
                mode = TimeTrackingMode.FOCUS_TIMER,
                phase = FocusPhase.FOCUS,
                status = TimeSessionStatus.COMPLETED,
                startedAtMillis = 1_000L,
                elapsedSeconds = 1500
            )
        )
        val repository = createTestRepository(
            taskDao = taskDao,
            areaDao = areaDao,
            projectDao = projectDao,
            timeSessionDao = timeSessionDao
        )

        val proj = repository.getProjects().first().single()
        repository.moveProjectToArea(proj, targetAreaId = 2L)
        assertEquals(2L, taskDao.getTaskById(100L)?.areaId)

        val task = repository.getTasks().first().single()
        repository.permanentlyDeleteTask(task)
        assertNull(taskDao.getTaskById(100L))
        // Session preserved with taskId detached to null
        val survivingSession = timeSessionDao.items.value.single()
        assertNull(survivingSession.taskId)
        assertEquals(1500, survivingSession.elapsedSeconds)
    }

    @Test
    fun eveningTasks_excludesCanceledTasksWithCompletedTimestampToday() = runTest(testDispatcher) {
        val zone = ZoneOffset.UTC
        val today = LocalDate.of(2026, 12, 27)
        val todayNoon = today.atTime(12, 0).toInstant(zone).toEpochMilli()
        val clock = object : ClockProvider {
            override fun nowMillis(): Long = todayNoon
            override fun today(): LocalDate = today
            override fun zoneId(): ZoneId = zone
        }
        val taskDao = FakeTaskDao(
            listOf(
                TaskEntity(
                    id = 1L,
                    title = "Open evening",
                    scheduleBucket = ScheduleBucket.EVENING,
                    scheduledDateEpochDay = today.toEpochDay(),
                    status = TaskStatus.OPEN
                ),
                TaskEntity(
                    id = 2L,
                    title = "Canceled evening",
                    scheduleBucket = ScheduleBucket.EVENING,
                    scheduledDateEpochDay = today.toEpochDay(),
                    status = TaskStatus.CANCELED,
                    completedAt = todayNoon - 1_000L
                )
            )
        )
        val viewModel = TaskViewModel(
            repository = createTestRepository(taskDao = taskDao),
            reminderScheduler = object : ReminderScheduler {
                override fun scheduleReminder(reminderId: Long, taskTitle: String, taskNotes: String, triggerAtMillis: Long) = Unit
                override fun cancelReminder(reminderId: Long) = Unit
            },
            focusTimerController = object : FocusTimerController {
                override fun syncSession(session: TimeSession?, taskTitle: String?) = Unit
            },
            clockProvider = clock
        )
        val collector = backgroundScope.launch { viewModel.eveningTasks.collect {} }
        try {
            runCurrent()
            assertEquals(listOf("Open evening"), viewModel.eveningTasks.value.map { it.title })
        } finally {
            collector.cancel()
            viewModel.viewModelScope.cancel()
        }
    }
}
