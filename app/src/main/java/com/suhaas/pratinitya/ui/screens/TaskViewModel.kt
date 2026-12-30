package com.suhaas.pratinitya.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.suhaas.pratinitya.audio.FeedbackManager
import com.suhaas.pratinitya.audio.NoOpFeedbackManager
import com.suhaas.pratinitya.audio.SoundCue
import com.suhaas.pratinitya.data.repository.TaskRepository
import com.suhaas.pratinitya.domain.model.Area
import com.suhaas.pratinitya.domain.model.Attachment
import com.suhaas.pratinitya.domain.model.AttachmentType
import com.suhaas.pratinitya.domain.model.NewTaskDraft
import com.suhaas.pratinitya.domain.model.FocusPhase
import com.suhaas.pratinitya.domain.model.Priority
import com.suhaas.pratinitya.domain.model.Project
import com.suhaas.pratinitya.domain.model.ProjectHeading
import com.suhaas.pratinitya.domain.model.RecurrenceRule
import com.suhaas.pratinitya.domain.model.Reminder
import com.suhaas.pratinitya.domain.model.ScheduleBucket
import com.suhaas.pratinitya.domain.model.Subtask
import com.suhaas.pratinitya.domain.model.Tag
import com.suhaas.pratinitya.domain.model.Task
import com.suhaas.pratinitya.domain.model.TaskStatus
import com.suhaas.pratinitya.domain.model.TimeSession
import com.suhaas.pratinitya.domain.model.TimeSessionStatus
import com.suhaas.pratinitya.domain.model.TimeTrackingMode
import com.suhaas.pratinitya.domain.time.ClockProvider
import com.suhaas.pratinitya.notification.FocusTimerController
import com.suhaas.pratinitya.notification.ReminderScheduler
import com.suhaas.pratinitya.widget.NoOpWidgetUpdater
import com.suhaas.pratinitya.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class DailyFocusStats(
    val completedToday: Int = 0,
    val focusedSecondsToday: Int = 0,
    val currentStreakDays: Int = 0,
    val totalCompleted: Int = 0
)

data class FocusCompletionPrompt(
    val completedPhase: FocusPhase,
    val taskId: Long?,
    val completedAtMillis: Long
) {
    val suggestsBreak: Boolean get() = completedPhase == FocusPhase.FOCUS
    val nextPhase: FocusPhase
        get() = if (suggestsBreak) FocusPhase.SHORT_BREAK else FocusPhase.FOCUS
}

@HiltViewModel
class TaskViewModel @Inject constructor(
    private val repository: TaskRepository,
    private val reminderScheduler: ReminderScheduler,
    private val focusTimerController: FocusTimerController,
    private val clockProvider: ClockProvider,
    private val feedbackManager: FeedbackManager = NoOpFeedbackManager,
    private val widgetUpdater: WidgetUpdater = NoOpWidgetUpdater
) : ViewModel() {

    private val _currentEpochDay = MutableStateFlow(clockProvider.today().toEpochDay())
    val currentEpochDay: StateFlow<Long> = _currentEpochDay.asStateFlow()

    private val _currentTimeMillis = MutableStateFlow(clockProvider.nowMillis())
    val currentTimeMillis: StateFlow<Long> = _currentTimeMillis.asStateFlow()

    val tasks: StateFlow<List<Task>> = repository.getTasks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val inboxTasks: StateFlow<List<Task>> = tasks
        .map { list ->
            list.filter {
                it.status == TaskStatus.OPEN && (
                    it.scheduleBucket == ScheduleBucket.INBOX ||
                        (it.scheduleBucket == ScheduleBucket.ANYTIME &&
                            it.areaId == null &&
                            it.projectId == null &&
                            it.scheduledDateEpochDay == null)
                    )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayTasks: StateFlow<List<Task>> = combine(tasks, currentEpochDay) { list, today ->
        sortTodayListByTime(
            list.filter { task ->
                val isEvening = task.scheduleBucket == ScheduleBucket.EVENING
                val isOverdueOpen = task.status == TaskStatus.OPEN &&
                    task.scheduledDateEpochDay != null &&
                    task.scheduledDateEpochDay < today
                if (isOverdueOpen) return@filter false
                val scheduledForToday = task.scheduledDateEpochDay == today
                val isTodayBucket = task.scheduleBucket == ScheduleBucket.TODAY &&
                    (task.scheduledDateEpochDay == null || task.scheduledDateEpochDay == today)
                val openToday = task.status == TaskStatus.OPEN && !isEvening && (isTodayBucket || scheduledForToday)
                val completedToday = task.status == TaskStatus.COMPLETED && !isEvening && isCompletedToday(task, today) &&
                    (task.scheduleBucket == ScheduleBucket.TODAY ||
                        (task.scheduledDateEpochDay != null && task.scheduledDateEpochDay <= today))
                openToday || completedToday
            }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val eveningTasks: StateFlow<List<Task>> = combine(tasks, currentEpochDay) { list, today ->
        sortTodayListByTime(
            list.filter { task ->
                val isOverdueOpen = task.status == TaskStatus.OPEN &&
                    task.scheduledDateEpochDay != null &&
                    task.scheduledDateEpochDay < today
                !isOverdueOpen &&
                    task.scheduleBucket == ScheduleBucket.EVENING &&
                    (task.status == TaskStatus.OPEN ||
                        (task.status == TaskStatus.COMPLETED && isCompletedToday(task, today)))
            }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val upcomingTasks: StateFlow<List<Task>> = combine(
        tasks,
        currentEpochDay,
        currentTimeMillis
    ) { list, today, nowMillis ->
        val zone = clockProvider.zoneId()
        list.mapNotNull { task ->
            val targetDay = resolveUpcomingEpochDay(
                task = task,
                todayEpochDay = today,
                nowMillis = nowMillis,
                zoneId = zone
            ) ?: return@mapNotNull null
            task to targetDay
        }.sortedWith(
            compareBy<Pair<Task, Long>> { it.second }
                .thenBy { (task, targetDay) ->
                    resolveUpcomingSortMinutes(
                        task = task,
                        upcomingEpochDay = targetDay,
                        todayEpochDay = today,
                        nowMillis = nowMillis,
                        zoneId = zone
                    )
                }
                .thenBy { it.first.sortOrder }
                .thenBy { it.first.createdAt }
        ).map { it.first }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun upcomingEpochDayFor(task: Task): Long? = resolveUpcomingEpochDay(
        task = task,
        todayEpochDay = _currentEpochDay.value,
        nowMillis = _currentTimeMillis.value,
        zoneId = clockProvider.zoneId()
    )

    val overdueTasks: StateFlow<List<Task>> = combine(tasks, currentEpochDay) { list, today ->
        list.filter { task ->
            task.status == TaskStatus.OPEN &&
                task.scheduledDateEpochDay != null &&
                task.scheduledDateEpochDay < today
        }.sortedWith(
            compareBy<Task> { it.scheduledDateEpochDay }
                .thenByDescending { it.priority.level }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val somedayTasks: StateFlow<List<Task>> = tasks
        .map { list ->
            list.filter {
                it.status == TaskStatus.OPEN && it.scheduleBucket == ScheduleBucket.SOMEDAY
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logbookTasks: StateFlow<List<Task>> = tasks
        .map { list ->
            list.filter {
                it.status == TaskStatus.COMPLETED || it.status == TaskStatus.CANCELED
            }.sortedByDescending { it.completedAt ?: it.updatedAt }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedTasks: StateFlow<List<Task>> = repository.getDeletedTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val areas: StateFlow<List<Area>> = repository.getAreas()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<Project>> = repository.getProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tags: StateFlow<List<Tag>> = repository.getTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProjects: StateFlow<List<Project>> = projects
        .map { list -> list.filter { it.status == TaskStatus.OPEN } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completedProjects: StateFlow<List<Project>> = projects
        .map { list ->
            list.filter { it.status == TaskStatus.COMPLETED }
                .sortedByDescending { it.completedAt ?: it.updatedAt }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTimeSession: StateFlow<TimeSession?> = repository.getActiveTimeSession()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val dailyFocusStats: StateFlow<DailyFocusStats> = combine(
        tasks,
        currentEpochDay,
        repository.getSessionsInRange(0L, Long.MAX_VALUE)
    ) { allTasks, todayDay, allSessions ->
        val zone = clockProvider.zoneId()
        val completedTasks = allTasks.filter { it.status == TaskStatus.COMPLETED }
        val completedDays = completedTasks.mapNotNull { t ->
            t.completedAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toEpochDay() }
        }.toSet()
        val completedToday = completedTasks.count { t ->
            val ts = t.completedAt ?: return@count false
            Instant.ofEpochMilli(ts).atZone(zone).toLocalDate().toEpochDay() == todayDay
        }
        val focusedSecondsToday = allSessions
            .filter { session ->
                session.status != TimeSessionStatus.CANCELED &&
                    (session.phase == FocusPhase.FOCUS || session.phase == FocusPhase.FREE_TRACK) &&
                    Instant.ofEpochMilli(session.startedAtMillis).atZone(zone).toLocalDate().toEpochDay() == todayDay
            }
            .sumOf { it.elapsedSeconds }

        var streak = 0
        var cursor = if (todayDay in completedDays) todayDay else todayDay - 1
        while (cursor in completedDays) {
            streak++
            cursor--
        }

        DailyFocusStats(
            completedToday = completedToday,
            focusedSecondsToday = focusedSecondsToday,
            currentStreakDays = streak,
            totalCompleted = completedTasks.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DailyFocusStats())

    private val _timerElapsedSeconds = MutableStateFlow(0)
    val timerElapsedSeconds: StateFlow<Int> = _timerElapsedSeconds.asStateFlow()

    private val _focusCompletionPrompt = MutableStateFlow<FocusCompletionPrompt?>(null)
    val focusCompletionPrompt: StateFlow<FocusCompletionPrompt?> = _focusCompletionPrompt.asStateFlow()

    private val _deletedTaskEvents = MutableSharedFlow<Task>(extraBufferCapacity = 1)
    val deletedTaskEvents: SharedFlow<Task> = _deletedTaskEvents.asSharedFlow()

    private val _deletedBatchEvents = MutableSharedFlow<List<Task>>(extraBufferCapacity = 1)
    val deletedBatchEvents: SharedFlow<List<Task>> = _deletedBatchEvents.asSharedFlow()

    private val missedReminderCatchupMutex = Mutex()
    private var startOfWeekDay: DayOfWeek = DayOfWeek.MONDAY
    private var tickerJob: Job? = null

    fun setStartOfWeek(day: DayOfWeek) {
        startOfWeekDay = day
    }

    init {
        observeActiveTimer()
        scheduleMidnightRollover()
        purgeExpiredTrash()
    }

    private fun observeActiveTimer() {
        viewModelScope.launch {
            activeTimeSession.collectLatest { session ->
                tickerJob?.cancel()
                if (session == null) {
                    _timerElapsedSeconds.value = 0
                    focusTimerController.syncSession(null, null)
                } else {
                    val now = clockProvider.nowMillis()
                    val currentElapsed = session.computeElapsedSeconds(now)
                    _timerElapsedSeconds.value = currentElapsed

                    if (session.isFocusTimerExpired(now)) {
                        val completed = repository.completeFocusSessionIfRunning(
                            sessionId = session.id,
                            completedAtMillis = now
                        )
                        if (completed != null) {
                            val expiredTitle = completed.taskId?.let { id ->
                                tasks.value.find { it.id == id }?.title
                                    ?: repository.getTaskSnapshot(id)?.title
                            }
                            feedbackManager.playCue(SoundCue.FOCUS_COMPLETE)
                            focusTimerController.notifySessionCompleted(completed, expiredTitle)
                            if (completed.mode == TimeTrackingMode.FOCUS_TIMER) {
                                _focusCompletionPrompt.value = FocusCompletionPrompt(
                                    completedPhase = completed.phase,
                                    taskId = completed.taskId,
                                    completedAtMillis = now
                                )
                            }
                            widgetUpdater.refreshAllWidgets()
                        }
                        focusTimerController.syncSession(null, null)
                        return@collectLatest
                    }

                    val linkedTitle = session.taskId?.let { id ->
                        tasks.value.find { it.id == id }?.title
                            ?: repository.getTaskSnapshot(id)?.title
                    }
                    focusTimerController.syncSession(session, linkedTitle)

                    if (session.status == TimeSessionStatus.RUNNING) {
                        tickerJob = viewModelScope.launch {
                            while (true) {
                                delay(1000L)
                                val tickNow = clockProvider.nowMillis()
                                val updatedElapsed = session.computeElapsedSeconds(tickNow)
                                _timerElapsedSeconds.value = updatedElapsed
                                if (session.isFocusTimerExpired(tickNow)) {
                                    val completed = repository.completeFocusSessionIfRunning(
                                        sessionId = session.id,
                                        completedAtMillis = tickNow
                                    )
                                    if (completed != null) {
                                        feedbackManager.playCue(SoundCue.FOCUS_COMPLETE)
                                        focusTimerController.notifySessionCompleted(completed, linkedTitle)
                                        if (completed.mode == TimeTrackingMode.FOCUS_TIMER) {
                                            _focusCompletionPrompt.value = FocusCompletionPrompt(
                                                completedPhase = completed.phase,
                                                taskId = completed.taskId,
                                                completedAtMillis = tickNow
                                            )
                                        }
                                        widgetUpdater.refreshAllWidgets()
                                    }
                                    break
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun scheduleMidnightRollover() {
        viewModelScope.launch {
            while (true) {
                val nowMillis = clockProvider.nowMillis()
                val zone = clockProvider.zoneId()
                val nextMidnightMillis = clockProvider.today()
                    .plusDays(1)
                    .atStartOfDay(zone)
                    .toInstant()
                    .toEpochMilli()
                val waitMillis = (nextMidnightMillis - nowMillis).coerceAtLeast(1_000L)
                delay(waitMillis)
                refreshCurrentDate()
            }
        }
    }

    fun refreshCurrentDate() {
        val todayEpoch = clockProvider.today().toEpochDay()
        _currentTimeMillis.value = clockProvider.nowMillis()
        if (_currentEpochDay.value != todayEpoch) {
            _currentEpochDay.value = todayEpoch
            widgetUpdater.refreshAllWidgets()
        }
        val active = activeTimeSession.value
        if (active != null && active.status == TimeSessionStatus.RUNNING) {
            _timerElapsedSeconds.value = active.computeElapsedSeconds(clockProvider.nowMillis())
        }
        purgeExpiredTrash()
    }

    fun refreshCurrentTime() {
        val todayEpoch = clockProvider.today().toEpochDay()
        _currentTimeMillis.value = clockProvider.nowMillis()
        if (_currentEpochDay.value != todayEpoch) {
            _currentEpochDay.value = todayEpoch
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun purgeExpiredTrash() {
        viewModelScope.launch {
            val cutoff = clockProvider.nowMillis() - TRASH_RETENTION_MILLIS
            repository.purgeExpiredTrash(cutoff)
        }
    }

    // --- Task CRUD ---

    fun addTask(
        title: String,
        dueDate: Long? = null,
        scheduledDateEpochDay: Long? = null,
        priority: Priority = Priority.NONE,
        notes: String = "",
        scheduleBucket: ScheduleBucket? = null,
        scheduledTimeMinutes: Int? = null,
        endDateEpochDay: Long? = null,
        endTimeMinutes: Int? = null,
        deadlineEpochDay: Long? = null,
        deadlineTimeMinutes: Int? = null,
        areaId: Long? = null,
        projectId: Long? = null,
        headingId: Long? = null,
        recurrenceRule: RecurrenceRule = RecurrenceRule()
    ) {
        if (title.isBlank()) return
        refreshCurrentTime()
        viewModelScope.launch {
            repository.addTask(
                title = title.trim(),
                dueDate = dueDate,
                scheduledDateEpochDay = scheduledDateEpochDay,
                priority = priority,
                notes = notes,
                scheduleBucket = scheduleBucket,
                scheduledTimeMinutes = scheduledTimeMinutes,
                endDateEpochDay = endDateEpochDay,
                endTimeMinutes = endTimeMinutes,
                deadlineEpochDay = deadlineEpochDay,
                deadlineTimeMinutes = deadlineTimeMinutes,
                areaId = areaId,
                projectId = projectId,
                headingId = headingId,
                recurrenceRule = recurrenceRule
            )
            feedbackManager.playCue(SoundCue.TASK_SAVED)
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun addTaskDraft(draft: NewTaskDraft) {
        if (draft.title.isBlank()) return
        refreshCurrentTime()
        viewModelScope.launch {
            val now = clockProvider.nowMillis()
            val created = repository.createTaskWithExtras(draft, nowMillis = now)
            created.createdReminders
                .filter { it.isEnabled && !it.isTriggered && it.triggerAtMillis > now }
                .forEach { reminder ->
                    reminderScheduler.scheduleReminder(
                        reminderId = reminder.id,
                        taskTitle = created.title,
                        taskNotes = created.notes,
                        triggerAtMillis = reminder.triggerAtMillis
                    )
                }
            feedbackManager.playCue(SoundCue.TASK_SAVED)
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun updateTask(task: Task) {
        refreshCurrentTime()
        viewModelScope.launch {
            repository.updateTask(task)
            syncRemindersForTask(task)
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun toggleComplete(task: Task) {
        viewModelScope.launch {
            val completing = !task.isCompleted
            val existingReminders = repository.getRemindersForTaskOnce(task.id)
            val result = repository.toggleComplete(
                task = task,
                completionDate = clockProvider.today(),
                zoneId = clockProvider.zoneId(),
                nowMillis = clockProvider.nowMillis(),
                weekStartDay = startOfWeekDay
            )
            if (completing) {
                (existingReminders.map { it.id } + task.reminders.map { it.id })
                    .distinct()
                    .forEach { reminderScheduler.cancelReminder(it) }
                val now = clockProvider.nowMillis()
                result.createdReminders
                    .filter { it.isEnabled && !it.isTriggered && it.triggerAtMillis > now }
                    .forEach { reminder ->
                        reminderScheduler.scheduleReminder(
                            reminderId = reminder.id,
                            taskTitle = result.nextTaskTitle,
                            taskNotes = result.nextTaskNotes,
                            triggerAtMillis = reminder.triggerAtMillis
                        )
                    }
                feedbackManager.playCue(SoundCue.TASK_COMPLETE)
            } else {
                syncRemindersForTask(task.copy(status = TaskStatus.OPEN))
                feedbackManager.performLightTickHaptic()
            }
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun cancelTask(task: Task) {
        viewModelScope.launch {
            val now = clockProvider.nowMillis()
            val nextStatus = if (task.status == TaskStatus.CANCELED) TaskStatus.OPEN else TaskStatus.CANCELED
            val updated = task.copy(
                status = nextStatus,
                completedAt = if (nextStatus == TaskStatus.CANCELED) now else null
            )
            repository.updateTask(updated)
            if (nextStatus == TaskStatus.CANCELED) {
                repository.markPastRemindersTriggeredForTask(taskId = task.id, nowMillis = now)
                cancelTaskReminders(updated)
            } else {
                rescheduleFutureReminders(updated)
            }
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            cancelTaskReminders(task)
            repository.softDeleteTask(task, deletedAtMillis = clockProvider.nowMillis())
            feedbackManager.playCue(SoundCue.SWIPE_DELETE)
            _deletedTaskEvents.tryEmit(task)
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun restoreTask(task: Task) {
        viewModelScope.launch {
            repository.restoreTask(task)
            if (task.status == TaskStatus.OPEN) {
                rescheduleFutureReminders(task)
            }
            feedbackManager.performLightTickHaptic()
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun permanentlyDeleteTask(task: Task) {
        viewModelScope.launch {
            cancelTaskReminders(task)
            repository.permanentlyDeleteTask(task)
            feedbackManager.playCue(SoundCue.SWIPE_DELETE)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            trashedTasks.value.forEach { cancelTaskReminders(it) }
            repository.emptyTrash()
            feedbackManager.playCue(SoundCue.SWIPE_DELETE)
        }
    }

    fun bulkMoveToToday(selectedTasks: List<Task>) {
        bulkScheduleToDate(selectedTasks, targetEpochDay = clockProvider.today().toEpochDay())
    }

    fun bulkScheduleToDate(selectedTasks: List<Task>, targetEpochDay: Long) {
        if (selectedTasks.isEmpty()) return
        viewModelScope.launch {
            val todayEpochDay = clockProvider.today().toEpochDay()
            repository.bulkScheduleToDate(
                tasks = selectedTasks,
                targetEpochDay = targetEpochDay,
                todayEpochDay = todayEpochDay
            )
            selectedTasks.forEach { task ->
                repository.getTaskSnapshot(task.id)?.let { updated ->
                    syncRemindersForTask(updated)
                }
            }
            feedbackManager.playCue(SoundCue.TASK_SAVED)
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun bulkMoveToSomeday(selectedTasks: List<Task>) {
        if (selectedTasks.isEmpty()) return
        viewModelScope.launch {
            repository.bulkMoveToSomeday(selectedTasks)
            selectedTasks.forEach { task ->
                repository.getTaskSnapshot(task.id)?.let { updated ->
                    syncRemindersForTask(updated)
                }
            }
            feedbackManager.playCue(SoundCue.TASK_SAVED)
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun bulkAssignAreaProject(selectedTasks: List<Task>, areaId: Long?, projectId: Long?) {
        if (selectedTasks.isEmpty()) return
        viewModelScope.launch {
            repository.bulkAssignAreaProject(selectedTasks, areaId = areaId, projectId = projectId)
            feedbackManager.playCue(SoundCue.TASK_SAVED)
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun bulkSetPriority(selectedTasks: List<Task>, priority: Priority) {
        if (selectedTasks.isEmpty()) return
        viewModelScope.launch {
            repository.bulkSetPriority(selectedTasks, priority = priority)
            feedbackManager.playCue(SoundCue.TASK_SAVED)
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun bulkDeleteTasks(selectedTasks: List<Task>) {
        if (selectedTasks.isEmpty()) return
        viewModelScope.launch {
            selectedTasks.forEach { cancelTaskReminders(it) }
            repository.softDeleteTasks(
                taskIds = selectedTasks.map { it.id },
                deletedAtMillis = clockProvider.nowMillis()
            )
            feedbackManager.playCue(SoundCue.SWIPE_DELETE)
            _deletedBatchEvents.tryEmit(selectedTasks)
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun bulkRestoreTasks(selectedTasks: List<Task>) {
        if (selectedTasks.isEmpty()) return
        viewModelScope.launch {
            repository.restoreTasks(selectedTasks.map { it.id })
            selectedTasks.filter { it.status == TaskStatus.OPEN }.forEach { rescheduleFutureReminders(it) }
            feedbackManager.performLightTickHaptic()
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun setPriority(task: Task, priority: Priority) {
        updateTask(task.copy(priority = priority))
    }

    // --- Areas & Projects & Headings ---

    fun headingsForProject(projectId: Long): Flow<List<ProjectHeading>> =
        repository.getHeadingsForProject(projectId)

    fun addArea(
        title: String,
        colorHex: Long? = null,
        iconName: String? = null,
        onCreated: (Long) -> Unit = {}
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val id = repository.addArea(
                Area(
                    title = title.trim(),
                    colorHex = colorHex,
                    iconName = iconName
                )
            )
            onCreated(id)
        }
    }

    fun updateArea(area: Area) {
        viewModelScope.launch { repository.updateArea(area) }
    }

    fun deleteArea(area: Area) {
        viewModelScope.launch { repository.deleteArea(area) }
    }

    fun addProject(
        title: String,
        areaId: Long? = null,
        notes: String = "",
        colorHex: Long? = null,
        iconName: String? = null,
        onCreated: (Long) -> Unit = {}
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val id = repository.addProject(
                Project(
                    title = title.trim(),
                    areaId = areaId,
                    notes = notes,
                    colorHex = colorHex,
                    iconName = iconName
                )
            )
            onCreated(id)
        }
    }

    fun reorderTasks(orderedTasks: List<Task>) {
        viewModelScope.launch {
            repository.reorderTasks(orderedTasks)
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun moveTaskToHeadingAndReorder(
        task: Task,
        targetHeadingId: Long?,
        orderedTasksInTargetSection: List<Task>
    ) {
        if (orderedTasksInTargetSection.isEmpty()) return
        viewModelScope.launch {
            repository.moveTaskToHeadingAndReorder(
                task = task,
                targetHeadingId = targetHeadingId,
                orderedTasksInTargetSection = orderedTasksInTargetSection
            )
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun moveTaskToDateAndReorder(
        task: Task,
        targetEpochDay: Long,
        orderedTasksInTargetSection: List<Task>
    ) {
        val currentEpoch = upcomingEpochDayFor(task) ?: task.scheduledDateEpochDay
        if (currentEpoch == targetEpochDay) {
            if (orderedTasksInTargetSection.size > 1) {
                reorderTasks(orderedTasksInTargetSection)
            }
            return
        }
        val todayEpoch = clockProvider.today().toEpochDay()
        val bucket = if (targetEpochDay <= todayEpoch) ScheduleBucket.TODAY else ScheduleBucket.SCHEDULED
        val resolvedEndDate = when {
            task.endDateEpochDay != null && task.scheduledDateEpochDay != null -> {
                val spanDays = (task.endDateEpochDay - task.scheduledDateEpochDay).coerceAtLeast(0L)
                if (spanDays > 0L || task.endTimeMinutes != null) targetEpochDay + spanDays else null
            }
            task.endTimeMinutes != null -> targetEpochDay
            else -> null
        }
        val movedTask = task.copy(
            scheduleBucket = bucket,
            scheduledDateEpochDay = targetEpochDay,
            endDateEpochDay = resolvedEndDate
        )
        viewModelScope.launch {
            repository.updateTask(movedTask)
            val reordered = orderedTasksInTargetSection.map {
                if (it.id == task.id) movedTask else it
            }
            if (reordered.size > 1) {
                repository.reorderTasks(reordered)
            }
            repository.getTaskSnapshot(task.id)?.let { updated ->
                syncRemindersForTask(updated)
            }
            feedbackManager.playCue(SoundCue.TASK_SAVED)
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun reorderSubtasks(orderedSubtasks: List<Subtask>) {
        viewModelScope.launch { repository.reorderSubtasks(orderedSubtasks) }
    }

    fun reorderProjects(orderedProjects: List<Project>) {
        viewModelScope.launch { repository.reorderProjects(orderedProjects) }
    }

    fun moveProjectToArea(project: Project, targetAreaId: Long?) {
        viewModelScope.launch { repository.moveProjectToArea(project, targetAreaId) }
    }

    fun moveProjectToAreaAndReorder(
        project: Project,
        targetAreaId: Long?,
        orderedProjectsInTargetArea: List<Project>
    ) {
        if (orderedProjectsInTargetArea.isEmpty()) return
        viewModelScope.launch {
            repository.moveProjectToAreaAndReorder(
                project = project,
                targetAreaId = targetAreaId,
                orderedProjectsInTargetArea = orderedProjectsInTargetArea
            )
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun updateProject(project: Project) {
        viewModelScope.launch { repository.updateProject(project) }
    }

    fun toggleProjectComplete(project: Project) {
        val completing = project.status != TaskStatus.COMPLETED
        val nextStatus = if (completing) TaskStatus.COMPLETED else TaskStatus.OPEN
        updateProject(
            project.copy(
                status = nextStatus,
                completedAt = if (completing) clockProvider.nowMillis() else null
            )
        )
        if (completing) {
            feedbackManager.playCue(SoundCue.TASK_COMPLETE)
        } else {
            feedbackManager.performLightTickHaptic()
        }
    }

    fun deleteProject(project: Project) {
        viewModelScope.launch { repository.deleteProject(project) }
    }

    fun addHeading(projectId: Long, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addHeading(ProjectHeading(projectId = projectId, title = title.trim()))
        }
    }

    fun deleteHeading(heading: ProjectHeading) {
        viewModelScope.launch { repository.deleteHeading(heading) }
    }

    // --- Subtasks ---

    fun addSubtask(taskId: Long, title: String, sortOrder: Int? = null) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addSubtask(taskId = taskId, title = title.trim(), sortOrder = sortOrder)
        }
    }

    fun toggleSubtask(subtask: Subtask) {
        viewModelScope.launch {
            val completing = !subtask.isCompleted
            repository.toggleSubtask(subtask)
            if (completing) {
                feedbackManager.playCue(SoundCue.SUBTASK_TICK)
            } else {
                feedbackManager.performLightTickHaptic()
            }
        }
    }

    fun deleteSubtask(subtask: Subtask) {
        viewModelScope.launch { repository.deleteSubtask(subtask) }
    }

    // --- Reminders ---

    fun addReminder(task: Task, triggerAtMillis: Long, offsetMinutesBefore: Int? = null) {
        refreshCurrentTime()
        viewModelScope.launch {
            val nowMillis = clockProvider.nowMillis()
            val reminderId = repository.addReminder(
                reminder = Reminder(
                    taskId = task.id,
                    triggerAtMillis = triggerAtMillis,
                    offsetMinutesBefore = offsetMinutesBefore
                ),
                nowMillis = nowMillis
            )
            if (task.status == TaskStatus.OPEN && triggerAtMillis > nowMillis) {
                reminderScheduler.scheduleReminder(
                    reminderId = reminderId,
                    taskTitle = task.title,
                    taskNotes = task.notes,
                    triggerAtMillis = triggerAtMillis
                )
            }
        }
    }

    fun deleteReminder(reminder: Reminder) {
        viewModelScope.launch {
            reminderScheduler.cancelReminder(reminder.id)
            repository.deleteReminder(reminder)
        }
    }

    fun rescheduleActiveReminders() {
        viewModelScope.launch {
            val active = repository.getActiveFutureRemindersWithTasks(
                nowMillis = clockProvider.nowMillis()
            )
            active.forEach { (reminder, task) ->
                reminderScheduler.scheduleReminder(
                    reminderId = reminder.id,
                    taskTitle = task.title,
                    taskNotes = task.notes,
                    triggerAtMillis = reminder.triggerAtMillis
                )
            }
        }
    }

    fun deliverMissedRecentReminders(
        maxAgeMillis: Long = 12 * 60 * 60 * 1000L,
        onNotify: (Reminder, Task) -> Unit
    ) {
        viewModelScope.launch {
            missedReminderCatchupMutex.withLock {
                val nowMillis = clockProvider.nowMillis()
                val earliestAllowed = nowMillis - maxAgeMillis
                val due = repository.getDueRemindersWithTasks(nowMillis = nowMillis)
                due.forEach { (reminder, task) ->
                    reminderScheduler.cancelReminder(reminder.id)
                    if (repository.claimReminderIfUntriggered(reminder.id) &&
                        reminder.triggerAtMillis >= earliestAllowed
                    ) {
                        onNotify(reminder, task)
                    }
                }
            }
        }
    }

    private suspend fun syncRemindersForTask(task: Task) {
        val syncResult = repository.syncRemindersForUpdatedTask(
            task = task,
            zoneId = clockProvider.zoneId(),
            nowMillis = clockProvider.nowMillis()
        )
        syncResult.reminderIdsToCancel.forEach { reminderScheduler.cancelReminder(it) }
        syncResult.remindersToSchedule.forEach { reminder ->
            reminderScheduler.scheduleReminder(
                reminderId = reminder.id,
                taskTitle = task.title,
                taskNotes = task.notes,
                triggerAtMillis = reminder.triggerAtMillis
            )
        }
    }

    private fun cancelTaskReminders(task: Task) {
        task.reminders.forEach { reminderScheduler.cancelReminder(it.id) }
    }

    private fun rescheduleFutureReminders(task: Task) {
        val now = clockProvider.nowMillis()
        task.reminders
            .filter { it.isEnabled && !it.isTriggered && it.triggerAtMillis > now }
            .forEach { reminder ->
                reminderScheduler.scheduleReminder(
                    reminderId = reminder.id,
                    taskTitle = task.title,
                    taskNotes = task.notes,
                    triggerAtMillis = reminder.triggerAtMillis
                )
            }
    }

    // --- Attachments ---

    fun addAttachment(
        taskId: Long,
        type: AttachmentType,
        uri: String,
        displayName: String,
        mimeType: String? = null,
        sizeBytes: Long? = null
    ) {
        if (uri.isBlank()) return
        viewModelScope.launch {
            repository.addAttachment(
                Attachment(
                    taskId = taskId,
                    type = type,
                    uri = uri.trim(),
                    displayName = displayName.ifBlank { uri.trim() },
                    mimeType = mimeType,
                    sizeBytes = sizeBytes
                )
            )
        }
    }

    fun deleteAttachment(attachment: Attachment) {
        viewModelScope.launch { repository.deleteAttachment(attachment) }
    }

    // --- Tags ---

    fun createTag(rawName: String) {
        viewModelScope.launch {
            val created = repository.getOrCreateTag(rawName)
            if (created != null) {
                feedbackManager.performLightTickHaptic()
            }
        }
    }

    fun addTagToTask(taskId: Long, rawName: String) {
        viewModelScope.launch {
            repository.addTagToTask(taskId, rawName)
            feedbackManager.performLightTickHaptic()
        }
    }

    fun removeTagFromTask(taskId: Long, tagId: Long) {
        viewModelScope.launch {
            repository.removeTagFromTask(taskId, tagId)
            feedbackManager.performLightTickHaptic()
        }
    }

    fun toggleTagOnTask(task: Task, tag: Tag) {
        val hasTag = task.tags.any { it.id == tag.id }
        if (hasTag) {
            removeTagFromTask(task.id, tag.id)
        } else {
            addTagToTask(task.id, tag.name)
        }
    }

    fun deleteTag(tag: Tag) {
        viewModelScope.launch {
            repository.deleteTag(tag)
        }
    }

    // --- Focus Session & Simple Time Tracker ---

    fun dismissFocusCompletionPrompt() {
        _focusCompletionPrompt.value = null
    }

    fun moveTaskToDate(
        task: Task,
        epochDay: Long,
        startTimeMinutes: Int? = task.scheduledTimeMinutes,
        endTimeMinutes: Int? = task.endTimeMinutes,
        endDateEpochDay: Long? = null
    ) {
        val todayEpoch = clockProvider.today().toEpochDay()
        val bucket = when {
            epochDay <= todayEpoch -> ScheduleBucket.TODAY
            else -> ScheduleBucket.SCHEDULED
        }
        val normalizedEndTime = endTimeMinutes?.let {
            if (it >= 24 * 60) it % (24 * 60) else it.coerceIn(0, 23 * 60 + 59)
        }
        val extraOvernightDays = endTimeMinutes?.let {
            if (it >= 24 * 60) (it / (24 * 60)).toLong() else 0L
        } ?: 0L
        val resolvedEndDate = when {
            endDateEpochDay != null -> endDateEpochDay + extraOvernightDays
            extraOvernightDays > 0L -> epochDay + extraOvernightDays
            normalizedEndTime != null && startTimeMinutes != null && normalizedEndTime < startTimeMinutes -> epochDay + 1L
            task.endDateEpochDay != null && task.scheduledDateEpochDay != null -> {
                val spanDays = (task.endDateEpochDay - task.scheduledDateEpochDay).coerceAtLeast(0L)
                if (spanDays > 0L || normalizedEndTime != null) epochDay + spanDays else null
            }
            normalizedEndTime != null -> epochDay
            else -> null
        }
        updateTask(
            task.copy(
                scheduleBucket = bucket,
                scheduledDateEpochDay = epochDay,
                scheduledTimeMinutes = startTimeMinutes,
                endDateEpochDay = resolvedEndDate,
                endTimeMinutes = normalizedEndTime
            )
        )
    }

    fun moveTaskToSomeday(task: Task) {
        updateTask(
            task.copy(
                scheduleBucket = ScheduleBucket.SOMEDAY,
                scheduledDateEpochDay = null,
                scheduledTimeMinutes = null,
                endDateEpochDay = null,
                endTimeMinutes = null
            )
        )
    }

    fun scheduleTaskTimeSlot(
        task: Task,
        epochDay: Long,
        startTimeMinutes: Int,
        durationMinutes: Int? = null
    ) {
        val safeStart = startTimeMinutes.coerceIn(0, 23 * 60 + 59)
        val rawEnd = durationMinutes?.let { mins ->
            safeStart + mins.coerceAtLeast(5)
        }
        val (resolvedEndDay, safeEnd) = when {
            rawEnd == null -> null to null
            rawEnd >= 24 * 60 -> {
                val extraDays = (rawEnd / (24 * 60)).toLong()
                (epochDay + extraDays) to (rawEnd % (24 * 60))
            }
            else -> epochDay to rawEnd
        }
        moveTaskToDate(
            task = task,
            epochDay = epochDay,
            startTimeMinutes = safeStart,
            endTimeMinutes = safeEnd,
            endDateEpochDay = resolvedEndDay
        )
    }

    fun addStarterPracticeTasks() {
        viewModelScope.launch {
            val existingTitles = tasks.value
                .filter { it.status == TaskStatus.OPEN }
                .map { it.title }
                .toSet()
            val starterDrafts = listOf(
                NewTaskDraft(
                    title = "Tap my clock icon to try Focus Timer",
                    notes = "Opens Focus Timer ready whenever you want to start.",
                    scheduleBucket = ScheduleBucket.INBOX
                ),
                NewTaskDraft(
                    title = "Long-press & drag me to reorder",
                    notes = "You can drag tasks up or down in any list.",
                    scheduleBucket = ScheduleBucket.INBOX
                ),
                NewTaskDraft(
                    title = "Swipe me left to test Trash & Undo",
                    notes = "Deleted tasks stay safe in Trash for 30 days.",
                    scheduleBucket = ScheduleBucket.INBOX
                )
            )
            var addedAny = false
            starterDrafts.forEach { draft ->
                if (draft.title !in existingTitles) {
                    repository.addTask(
                        title = draft.title,
                        notes = draft.notes,
                        scheduleBucket = draft.scheduleBucket
                    )
                    addedAny = true
                }
            }
            if (addedAny) {
                widgetUpdater.refreshAllWidgets()
            }
        }
    }

    fun startTimer(
        taskId: Long?,
        mode: TimeTrackingMode,
        phase: FocusPhase = if (mode == TimeTrackingMode.FOCUS_TIMER) FocusPhase.FOCUS else FocusPhase.FREE_TRACK,
        targetDurationSeconds: Int? = if (mode == TimeTrackingMode.FOCUS_TIMER) phaseDefaultSeconds(phase) else null
    ) {
        _focusCompletionPrompt.value = null
        viewModelScope.launch {
            val now = clockProvider.nowMillis()
            repository.replaceActiveTimeSession(
                taskId = taskId,
                mode = mode,
                phase = phase,
                targetDurationSeconds = targetDurationSeconds,
                startedAtMillis = now
            )
        }
    }

    fun pauseTimer() {
        viewModelScope.launch {
            val current = activeTimeSession.value ?: repository.getActiveTimeSessionOnce() ?: return@launch
            if (current.status != TimeSessionStatus.RUNNING) return@launch
            val now = clockProvider.nowMillis()
            val accumulated = current.computeElapsedSeconds(now)
            _timerElapsedSeconds.value = accumulated
            repository.updateTimeSession(
                current.copy(
                    status = TimeSessionStatus.PAUSED,
                    elapsedSeconds = accumulated
                )
            )
        }
    }

    fun resumeTimer() {
        viewModelScope.launch {
            val current = activeTimeSession.value ?: repository.getActiveTimeSessionOnce() ?: return@launch
            if (current.status != TimeSessionStatus.PAUSED) return@launch
            val now = clockProvider.nowMillis()
            repository.updateTimeSession(
                current.copy(
                    status = TimeSessionStatus.RUNNING,
                    startedAtMillis = now
                )
            )
        }
    }

    fun completeTimer() {
        viewModelScope.launch {
            val current = activeTimeSession.value ?: repository.getActiveTimeSessionOnce() ?: return@launch
            val now = clockProvider.nowMillis()
            repository.updateTimeSession(
                current.copy(
                    status = TimeSessionStatus.COMPLETED,
                    elapsedSeconds = current.computeElapsedSeconds(now),
                    endedAtMillis = now
                )
            )
            if (current.mode == TimeTrackingMode.FOCUS_TIMER) {
                feedbackManager.playCue(SoundCue.FOCUS_COMPLETE)
                _focusCompletionPrompt.value = FocusCompletionPrompt(
                    completedPhase = current.phase,
                    taskId = current.taskId,
                    completedAtMillis = now
                )
            } else {
                feedbackManager.playCue(SoundCue.TASK_COMPLETE)
            }
            widgetUpdater.refreshAllWidgets()
        }
    }

    fun cancelTimer() {
        _focusCompletionPrompt.value = null
        viewModelScope.launch {
            val current = activeTimeSession.value ?: repository.getActiveTimeSessionOnce() ?: return@launch
            val now = clockProvider.nowMillis()
            repository.updateTimeSession(
                current.copy(
                    status = TimeSessionStatus.CANCELED,
                    elapsedSeconds = current.computeElapsedSeconds(now),
                    endedAtMillis = now
                )
            )
        }
    }

    private fun isCompletedToday(task: Task, todayEpochDay: Long): Boolean {
        val completedAt = task.completedAt ?: return false
        val completedDay = Instant.ofEpochMilli(completedAt)
            .atZone(clockProvider.zoneId())
            .toLocalDate()
            .toEpochDay()
        return completedDay == todayEpochDay
    }

    companion object {
        const val TRASH_RETENTION_DAYS = 30L
        const val TRASH_RETENTION_MILLIS = TRASH_RETENTION_DAYS * 24L * 60L * 60L * 1000L

        internal fun sortTodayListByTime(tasks: List<Task>): List<Task> =
            tasks.sortedWith(
                compareBy<Task> { it.isCompleted }
                    .thenBy { it.scheduledTimeMinutes ?: Int.MAX_VALUE }
                    .thenBy { it.endTimeMinutes ?: Int.MAX_VALUE }
                    .thenBy { it.sortOrder }
                    .thenByDescending { it.priority.level }
            )

        internal fun resolveUpcomingEpochDay(
            task: Task,
            todayEpochDay: Long,
            nowMillis: Long,
            zoneId: ZoneId
        ): Long? {
            if (task.status != TaskStatus.OPEN) return null

            val nowTime = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalTime()
            val currentMinuteOfDay = nowTime.hour * 60 + nowTime.minute

            val scheduledDay = task.scheduledDateEpochDay
                ?: if (task.scheduleBucket == ScheduleBucket.TODAY || task.scheduleBucket == ScheduleBucket.EVENING) {
                    todayEpochDay
                } else {
                    null
                }

            // 1. Scheduled for a future calendar day (tomorrow or later)
            if (scheduledDay != null && scheduledDay > todayEpochDay) {
                return scheduledDay
            }

            // 2. Scheduled for today at a time still ahead (start time or deadline time)
            if (scheduledDay == todayEpochDay) {
                val hasFutureStartTime = task.scheduledTimeMinutes != null &&
                    task.scheduledTimeMinutes >= currentMinuteOfDay
                val hasFutureDeadlineToday = task.deadlineEpochDay == todayEpochDay &&
                    task.deadlineTimeMinutes != null &&
                    task.deadlineTimeMinutes >= currentMinuteOfDay
                if (hasFutureStartTime || hasFutureDeadlineToday) {
                    return todayEpochDay
                }
            }

            // 3. Any open task with an active future reminder (including untimed/unscheduled tasks)
            val earliestFutureReminderMillis = task.reminders
                .asSequence()
                .filter { it.isEnabled && !it.isTriggered && it.triggerAtMillis > nowMillis }
                .minOfOrNull { it.triggerAtMillis }
            if (earliestFutureReminderMillis != null) {
                return Instant.ofEpochMilli(earliestFutureReminderMillis)
                    .atZone(zoneId)
                    .toLocalDate()
                    .toEpochDay()
            }

            return null
        }

        internal fun resolveUpcomingSortMinutes(
            task: Task,
            upcomingEpochDay: Long,
            todayEpochDay: Long,
            nowMillis: Long,
            zoneId: ZoneId
        ): Int {
            val effectiveScheduledDay = task.scheduledDateEpochDay
                ?: if (task.scheduleBucket == ScheduleBucket.TODAY || task.scheduleBucket == ScheduleBucket.EVENING) {
                    todayEpochDay
                } else {
                    null
                }
            if (effectiveScheduledDay == upcomingEpochDay && task.scheduledTimeMinutes != null) {
                return task.scheduledTimeMinutes
            }
            if (task.deadlineEpochDay == upcomingEpochDay && task.deadlineTimeMinutes != null) {
                return task.deadlineTimeMinutes
            }
            val reminderMinutes = task.reminders
                .asSequence()
                .filter { it.isEnabled && !it.isTriggered && it.triggerAtMillis > nowMillis }
                .map { Instant.ofEpochMilli(it.triggerAtMillis).atZone(zoneId) }
                .filter { it.toLocalDate().toEpochDay() == upcomingEpochDay }
                .map { it.hour * 60 + it.minute }
                .minOrNull()
            return reminderMinutes ?: Int.MAX_VALUE
        }

        fun phaseDefaultSeconds(phase: FocusPhase): Int? = when (phase) {
            FocusPhase.FOCUS -> 25 * 60
            FocusPhase.SHORT_BREAK -> 5 * 60
            FocusPhase.LONG_BREAK -> 15 * 60
            FocusPhase.FREE_TRACK -> null
        }
    }
}
