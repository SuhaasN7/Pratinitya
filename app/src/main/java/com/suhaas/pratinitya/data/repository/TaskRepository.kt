package com.suhaas.pratinitya.data.repository

import com.suhaas.pratinitya.data.local.DatabaseTransactionRunner
import com.suhaas.pratinitya.data.local.dao.AreaDao
import com.suhaas.pratinitya.data.local.dao.AttachmentDao
import com.suhaas.pratinitya.data.local.dao.NoOpTagDao
import com.suhaas.pratinitya.data.local.dao.ProjectDao
import com.suhaas.pratinitya.data.local.dao.ReminderDao
import com.suhaas.pratinitya.data.local.dao.SubtaskDao
import com.suhaas.pratinitya.data.local.dao.TagDao
import com.suhaas.pratinitya.data.local.dao.TaskDao
import com.suhaas.pratinitya.data.local.dao.TimeSessionDao
import com.suhaas.pratinitya.data.local.entity.ReminderEntity
import com.suhaas.pratinitya.data.local.entity.SubtaskEntity
import com.suhaas.pratinitya.data.local.entity.TagEntity
import com.suhaas.pratinitya.data.local.entity.TaskEntity
import com.suhaas.pratinitya.data.local.entity.TaskTagCrossRef
import com.suhaas.pratinitya.data.mapper.toDomain
import com.suhaas.pratinitya.data.mapper.toEntity
import com.suhaas.pratinitya.domain.model.Area
import com.suhaas.pratinitya.domain.model.Attachment
import com.suhaas.pratinitya.domain.model.CreatedTaskResult
import com.suhaas.pratinitya.domain.model.NewTaskDraft
import com.suhaas.pratinitya.domain.model.FocusPhase
import com.suhaas.pratinitya.domain.model.Priority
import com.suhaas.pratinitya.domain.model.Project
import com.suhaas.pratinitya.domain.model.ProjectHeading
import com.suhaas.pratinitya.domain.model.RecurrenceFrequency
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
import com.suhaas.pratinitya.domain.recurrence.RecurrenceCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class ToggleCompleteResult(
    val nextTaskId: Long? = null,
    val nextTaskTitle: String = "",
    val nextTaskNotes: String = "",
    val createdReminders: List<Reminder> = emptyList()
)

data class TaskReminderSyncResult(
    val remindersToSchedule: List<Reminder> = emptyList(),
    val reminderIdsToCancel: List<Long> = emptyList()
)

@Singleton
class TaskRepository @Inject constructor(
    private val taskDao: TaskDao,
    private val areaDao: AreaDao,
    private val projectDao: ProjectDao,
    private val subtaskDao: SubtaskDao,
    private val reminderDao: ReminderDao,
    private val attachmentDao: AttachmentDao,
    private val timeSessionDao: TimeSessionDao,
    private val transactionRunner: DatabaseTransactionRunner = DatabaseTransactionRunner.NoOp,
    private val tagDao: TagDao = NoOpTagDao
) {
    fun getTasks(): Flow<List<Task>> =
        taskDao.getAllTaskDetails().map { list ->
            list.map { it.toDomain() }.sortedWith(TASK_COMPARATOR)
        }

    fun getInboxTasks(): Flow<List<Task>> =
        taskDao.getInboxTaskDetails().map { list ->
            list.map { it.toDomain() }.sortedWith(TASK_COMPARATOR)
        }

    fun getTodayTasks(todayEpochDay: Long = LocalDate.now().toEpochDay()): Flow<List<Task>> =
        taskDao.getTodayTaskDetails(todayEpochDay).map { list ->
            list.map { it.toDomain() }.sortedWith(TASK_COMPARATOR)
        }

    fun getUpcomingTasks(todayEpochDay: Long = LocalDate.now().toEpochDay()): Flow<List<Task>> =
        taskDao.getUpcomingTaskDetails(todayEpochDay).map { list ->
            list.map { it.toDomain() }
        }

    fun getAnytimeTasks(): Flow<List<Task>> =
        taskDao.getAnytimeTaskDetails().map { list ->
            list.map { it.toDomain() }.sortedWith(TASK_COMPARATOR)
        }

    fun getSomedayTasks(): Flow<List<Task>> =
        taskDao.getSomedayTaskDetails().map { list ->
            list.map { it.toDomain() }.sortedWith(TASK_COMPARATOR)
        }

    fun getLogbookTasks(): Flow<List<Task>> =
        taskDao.getLogbookTaskDetails().map { list ->
            list.map { it.toDomain() }
        }

    fun getDeletedTasks(): Flow<List<Task>> =
        taskDao.getDeletedTaskDetails().map { list ->
            list.map { it.toDomain() }
        }

    fun getTasksByProject(projectId: Long): Flow<List<Task>> =
        taskDao.getTaskDetailsByProject(projectId).map { list ->
            list.map { it.toDomain() }.sortedWith(TASK_COMPARATOR)
        }

    fun getDirectAreaTasks(areaId: Long): Flow<List<Task>> =
        taskDao.getDirectAreaTaskDetails(areaId).map { list ->
            list.map { it.toDomain() }.sortedWith(TASK_COMPARATOR)
        }

    fun getTaskById(taskId: Long): Flow<Task?> =
        taskDao.getTaskDetailsById(taskId).map { it?.toDomain() }

    suspend fun getTaskSnapshot(taskId: Long): Task? =
        taskDao.getTaskById(taskId)?.toDomain()

    suspend fun addTask(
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
    ): Long {
        val scheduledEpochDay = scheduledDateEpochDay ?: dueDate?.let { Task.millisToEpochDay(it) }
        val resolvedBucket = scheduleBucket ?: resolveScheduleBucket(
            scheduledEpochDay = scheduledEpochDay,
            areaId = areaId,
            projectId = projectId
        )
        val now = System.currentTimeMillis()
        val nextSortOrder = taskDao.getMaxSortOrder() + 10
        return taskDao.insertTask(
            TaskEntity(
                title = title,
                notes = notes,
                priority = priority.level,
                scheduleBucket = resolvedBucket,
                scheduledDateEpochDay = scheduledEpochDay,
                scheduledTimeMinutes = scheduledTimeMinutes,
                endDateEpochDay = endDateEpochDay,
                endTimeMinutes = endTimeMinutes,
                deadlineEpochDay = deadlineEpochDay,
                deadlineTimeMinutes = deadlineTimeMinutes,
                areaId = areaId,
                projectId = projectId,
                headingId = headingId,
                recurrenceMode = recurrenceRule.mode,
                recurrenceFrequency = recurrenceRule.frequency,
                recurrenceInterval = recurrenceRule.interval,
                recurrenceDaysOfWeekBitmask = recurrenceRule.toDaysBitmask(),
                recurrenceDayOfMonth = recurrenceRule.dayOfMonth,
                recurrenceEndEpochDay = recurrenceRule.endDateEpochDay,
                sortOrder = nextSortOrder,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun createTaskWithExtras(
        draft: NewTaskDraft,
        nowMillis: Long = System.currentTimeMillis()
    ): CreatedTaskResult =
        transactionRunner.runInTransaction {
            val cleanTitle = draft.title.trim()
            val cleanNotes = draft.notes.trim()
            val validAreaId = draft.areaId?.takeIf { areaDao.getAreaById(it) != null }
            val validProject = draft.projectId?.let { projectDao.getProjectById(it) }
            val validProjectId = validProject?.id
            val resolvedAreaId = validAreaId ?: validProject?.areaId?.takeIf { areaDao.getAreaById(it) != null }
            val validHeadingId = if (validProjectId != null) {
                draft.headingId?.takeIf { projectDao.getHeadingById(it)?.projectId == validProjectId }
            } else {
                null
            }
            val resolvedBucket = draft.scheduleBucket ?: resolveScheduleBucket(
                scheduledEpochDay = draft.scheduledDateEpochDay,
                areaId = resolvedAreaId,
                projectId = validProjectId
            )
            val now = nowMillis
            val nextSortOrder = taskDao.getMaxSortOrder() + 10
            val taskId = taskDao.insertTask(
                TaskEntity(
                    title = cleanTitle,
                    notes = cleanNotes,
                    priority = draft.priority.level,
                    scheduleBucket = resolvedBucket,
                    scheduledDateEpochDay = draft.scheduledDateEpochDay,
                    scheduledTimeMinutes = draft.scheduledTimeMinutes,
                    endDateEpochDay = draft.endDateEpochDay,
                    endTimeMinutes = draft.endTimeMinutes,
                    deadlineEpochDay = draft.deadlineEpochDay,
                    deadlineTimeMinutes = draft.deadlineTimeMinutes,
                    areaId = resolvedAreaId,
                    projectId = validProjectId,
                    headingId = validHeadingId,
                    recurrenceMode = draft.recurrenceRule.mode,
                    recurrenceFrequency = draft.recurrenceRule.frequency,
                    recurrenceInterval = draft.recurrenceRule.interval,
                    recurrenceDaysOfWeekBitmask = draft.recurrenceRule.toDaysBitmask(),
                    recurrenceDayOfMonth = draft.recurrenceRule.dayOfMonth,
                    recurrenceEndEpochDay = draft.recurrenceRule.endDateEpochDay,
                    sortOrder = nextSortOrder,
                    createdAt = now,
                    updatedAt = now
                )
            )

            val cleanSubtasks = draft.subtasks.map { it.trim() }.filter { it.isNotEmpty() }
            if (cleanSubtasks.isNotEmpty()) {
                subtaskDao.insertSubtasks(
                    cleanSubtasks.mapIndexed { index, subTitle ->
                        SubtaskEntity(
                            taskId = taskId,
                            title = subTitle,
                            isCompleted = false,
                            sortOrder = index,
                            createdAt = now
                        )
                    }
                )
            }

            val insertedReminders = draft.reminders.map { rem ->
                val reminder = Reminder(
                    taskId = taskId,
                    triggerAtMillis = rem.triggerAtMillis,
                    offsetMinutesBefore = rem.offsetMinutesBefore,
                    isTriggered = rem.triggerAtMillis <= now,
                    createdAt = now
                )
                val remId = reminderDao.insertReminder(reminder.toEntity())
                reminder.copy(id = remId)
            }

            if (draft.attachments.isNotEmpty()) {
                attachmentDao.insertAttachments(
                    draft.attachments.map { att ->
                        Attachment(
                            taskId = taskId,
                            type = att.type,
                            uri = att.uri.trim(),
                            displayName = att.displayName.ifBlank { att.uri.trim() },
                            mimeType = att.mimeType,
                            sizeBytes = att.sizeBytes,
                            createdAt = now
                        ).toEntity()
                    }
                )
            }

            if (draft.tagNames.isNotEmpty()) {
                attachTagNamesInternal(taskId = taskId, rawTagNames = draft.tagNames, nowMillis = now)
            }

            CreatedTaskResult(
                taskId = taskId,
                title = cleanTitle,
                notes = cleanNotes,
                createdReminders = insertedReminders
            )
        }

    // --- Tags ---

    fun getTags(): Flow<List<Tag>> =
        tagDao.getAllTags().map { list -> list.map { it.toDomain() } }

    suspend fun getOrCreateTag(rawName: String): Tag? {
        val normalized = Tag.normalizeName(rawName)
        if (normalized.isEmpty()) return null
        val existing = tagDao.findByNameIgnoreCase(normalized)
        if (existing != null) return existing.toDomain()
        val now = System.currentTimeMillis()
        val insertedId = tagDao.insertTag(TagEntity(name = normalized, createdAt = now))
        return if (insertedId > 0L) {
            Tag(id = insertedId, name = normalized, createdAt = now)
        } else {
            tagDao.findByNameIgnoreCase(normalized)?.toDomain()
        }
    }

    suspend fun addTagToTask(taskId: Long, rawName: String) {
        val tag = getOrCreateTag(rawName) ?: return
        tagDao.insertTaskTagCrossRef(TaskTagCrossRef(taskId = taskId, tagId = tag.id))
    }

    suspend fun removeTagFromTask(taskId: Long, tagId: Long) {
        tagDao.deleteTaskTagCrossRef(taskId = taskId, tagId = tagId)
    }

    suspend fun deleteTag(tag: Tag) {
        tagDao.deleteTag(tag.toEntity())
    }

    private suspend fun attachTagNamesInternal(taskId: Long, rawTagNames: List<String>, nowMillis: Long) {
        val uniqueNormalized = rawTagNames.mapNotNull { Tag.normalizeName(it).takeIf(String::isNotEmpty) }.distinct()
        uniqueNormalized.forEach { name ->
            val existing = tagDao.findByNameIgnoreCase(name)
            val tagId = if (existing != null) {
                existing.id
            } else {
                val id = tagDao.insertTag(TagEntity(name = name, createdAt = nowMillis))
                if (id > 0L) id else tagDao.findByNameIgnoreCase(name)?.id ?: -1L
            }
            if (tagId > 0L) {
                tagDao.insertTaskTagCrossRef(TaskTagCrossRef(taskId = taskId, tagId = tagId))
            }
        }
    }

    suspend fun toggleComplete(
        task: Task,
        completionDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY
    ): ToggleCompleteResult {
        return transactionRunner.runInTransaction {
            val now = nowMillis
            val completing = !task.isCompleted
            val nextStatus = if (completing) TaskStatus.COMPLETED else TaskStatus.OPEN
            val completedAt = if (completing) now else null

            taskDao.updateTask(
                task.toEntity(
                    status = nextStatus,
                    completedAt = completedAt,
                    updatedAt = now
                )
            )

            if (completing) {
                reminderDao.markPastRemindersTriggeredForTask(taskId = task.id, nowMillis = now)
            }

            if (completing && task.recurrenceRule.isRecurring) {
                scheduleNextRecurrence(
                    task = task,
                    completionDate = completionDate,
                    nowMillis = now,
                    zoneId = zoneId,
                    weekStartDay = weekStartDay
                )
            } else {
                ToggleCompleteResult()
            }
        }
    }

    private suspend fun scheduleNextRecurrence(
        task: Task,
        completionDate: LocalDate,
        nowMillis: Long,
        zoneId: ZoneId,
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY
    ): ToggleCompleteResult {
        val currentScheduled = task.scheduledDateEpochDay?.let { LocalDate.ofEpochDay(it) }
        val nextDate = RecurrenceCalculator.nextOccurrenceDate(
            rule = task.recurrenceRule,
            scheduledDate = currentScheduled,
            completionDate = completionDate,
            weekStartDay = weekStartDay
        ) ?: return ToggleCompleteResult()

        val nextEpochDay = nextDate.toEpochDay()
        val templateId = task.parentTemplateId ?: task.id
        if (taskDao.hasExistingRecurrenceSuccessor(
                templateId = templateId,
                nextEpochDay = nextEpochDay,
                excludeTaskId = task.id
            )
        ) {
            return ToggleCompleteResult()
        }

        val todayEpochDay = completionDate.toEpochDay()
        val nextBucket = if (nextEpochDay <= todayEpochDay) {
            ScheduleBucket.TODAY
        } else {
            ScheduleBucket.SCHEDULED
        }
        val nextEndDateEpochDay = if (task.endDateEpochDay != null && task.scheduledDateEpochDay != null) {
            val spanDays = task.endDateEpochDay - task.scheduledDateEpochDay
            nextEpochDay + spanDays
        } else {
            null
        }
        val nextDeadlineEpochDay = if (task.deadlineEpochDay != null && task.scheduledDateEpochDay != null) {
            val deltaDays = task.deadlineEpochDay - task.scheduledDateEpochDay
            nextEpochDay + deltaDays
        } else {
            null
        }
        val nextRecurrenceRule = when (task.recurrenceRule.frequency) {
            RecurrenceFrequency.MONTHLY, RecurrenceFrequency.YEARLY -> {
                val anchorDay = task.recurrenceRule.dayOfMonth ?: currentScheduled?.dayOfMonth
                task.recurrenceRule.copy(dayOfMonth = anchorDay)
            }
            else -> task.recurrenceRule
        }

        val nextSortOrder = taskDao.getMaxSortOrder() + 10
        val nextTaskId = taskDao.insertTask(
            task.copy(
                id = 0,
                status = TaskStatus.OPEN,
                scheduleBucket = nextBucket,
                scheduledDateEpochDay = nextEpochDay,
                endDateEpochDay = nextEndDateEpochDay,
                endTimeMinutes = if (nextEndDateEpochDay != null || task.endTimeMinutes != null) task.endTimeMinutes else null,
                deadlineEpochDay = nextDeadlineEpochDay,
                deadlineTimeMinutes = if (nextDeadlineEpochDay != null) task.deadlineTimeMinutes else null,
                recurrenceRule = nextRecurrenceRule,
                parentTemplateId = templateId,
                sortOrder = nextSortOrder,
                completedAt = null,
                createdAt = nowMillis,
                updatedAt = nowMillis
            ).toEntity()
        )

        val sourceSubtasks = subtaskDao.getSubtasksForTaskOnce(task.id)
        if (sourceSubtasks.isNotEmpty()) {
            subtaskDao.insertSubtasks(
                sourceSubtasks.map { subtask ->
                    SubtaskEntity(
                        taskId = nextTaskId,
                        title = subtask.title,
                        isCompleted = false,
                        sortOrder = subtask.sortOrder,
                        completedAt = null,
                        createdAt = nowMillis
                    )
                }
            )
        }

        val sourceTagIds = tagDao.getTagIdsForTask(task.id).ifEmpty { task.tags.map { it.id } }
        sourceTagIds.distinct().forEach { tagId ->
            tagDao.insertTaskTagCrossRef(TaskTagCrossRef(taskId = nextTaskId, tagId = tagId))
        }

        val sourceReminders = reminderDao.getRemindersForTaskOnce(task.id)
            .map { it.toDomain() }
            .ifEmpty { task.reminders }
            .filter { it.isEnabled }
        val baseEpochDay = task.scheduledDateEpochDay ?: completionDate.toEpochDay()
        val dayDelta = nextEpochDay - baseEpochDay
        val createdReminders = sourceReminders.mapNotNull { rem ->
            val nextTrigger = if (rem.offsetMinutesBefore != null) {
                computeOffsetReminderTriggerMillis(
                    scheduledDateEpochDay = nextEpochDay,
                    scheduledTimeMinutes = task.scheduledTimeMinutes,
                    deadlineEpochDay = nextDeadlineEpochDay,
                    deadlineTimeMinutes = if (nextDeadlineEpochDay != null) task.deadlineTimeMinutes else null,
                    offsetMinutesBefore = rem.offsetMinutesBefore,
                    zoneId = zoneId
                )
            } else {
                Instant.ofEpochMilli(rem.triggerAtMillis)
                    .atZone(zoneId)
                    .plusDays(dayDelta)
                    .toInstant()
                    .toEpochMilli()
            } ?: return@mapNotNull null

            val newEntity = ReminderEntity(
                taskId = nextTaskId,
                triggerAtMillis = nextTrigger,
                offsetMinutesBefore = rem.offsetMinutesBefore,
                isEnabled = true,
                isTriggered = nextTrigger <= nowMillis,
                createdAt = nowMillis
            )
            val newId = reminderDao.insertReminder(newEntity)
            newEntity.copy(id = newId).toDomain()
        }

        return ToggleCompleteResult(
            nextTaskId = nextTaskId,
            nextTaskTitle = task.title,
            nextTaskNotes = task.notes,
            createdReminders = createdReminders
        )
    }

    suspend fun deleteTask(task: Task) {
        taskDao.deleteTask(task.toEntity())
    }

    suspend fun softDeleteTask(task: Task, deletedAtMillis: Long = System.currentTimeMillis()) =
        transactionRunner.runInTransaction {
            reminderDao.markPastRemindersTriggeredForTask(taskId = task.id, nowMillis = deletedAtMillis)
            taskDao.softDeleteTask(
                taskId = task.id,
                deletedAt = deletedAtMillis,
                updatedAt = deletedAtMillis
            )
        }

    suspend fun softDeleteTasks(taskIds: List<Long>, deletedAtMillis: Long = System.currentTimeMillis()) =
        transactionRunner.runInTransaction {
            if (taskIds.isEmpty()) return@runInTransaction
            taskIds.forEach { id ->
                reminderDao.markPastRemindersTriggeredForTask(taskId = id, nowMillis = deletedAtMillis)
            }
            taskDao.softDeleteTasks(
                taskIds = taskIds,
                deletedAt = deletedAtMillis,
                updatedAt = deletedAtMillis
            )
        }

    suspend fun restoreTask(task: Task): Long = transactionRunner.runInTransaction {
        val existing = taskDao.getTaskById(task.id)
        if (existing != null) {
            taskDao.restoreSoftDeletedTask(taskId = task.id, updatedAt = System.currentTimeMillis())
            return@runInTransaction task.id
        }

        val validAreaId = task.areaId?.takeIf { areaDao.getAreaById(it) != null }
        val validProjectId = task.projectId?.takeIf { projectDao.getProjectById(it) != null }
        val validHeadingId = if (validProjectId != null) {
            task.headingId?.takeIf { projectDao.getHeadingById(it) != null }
        } else {
            null
        }
        val validParentTemplateId = task.parentTemplateId?.takeIf { taskDao.getTaskById(it) != null }

        val restoredId = taskDao.insertTask(
            task.copy(
                areaId = validAreaId,
                projectId = validProjectId,
                headingId = validHeadingId,
                parentTemplateId = validParentTemplateId,
                deletedAt = null
            ).toEntity()
        )

        if (task.subtasks.isNotEmpty()) {
            subtaskDao.insertSubtasks(task.subtasks.map { it.copy(taskId = restoredId).toEntity() })
        }
        if (task.reminders.isNotEmpty()) {
            reminderDao.insertReminders(task.reminders.map { it.copy(taskId = restoredId).toEntity() })
        }
        if (task.attachments.isNotEmpty()) {
            attachmentDao.insertAttachments(task.attachments.map { it.copy(taskId = restoredId).toEntity() })
        }
        if (task.timeSessions.isNotEmpty()) {
            timeSessionDao.insertSessions(task.timeSessions.map { it.copy(taskId = restoredId).toEntity() })
        }
        if (task.tags.isNotEmpty()) {
            attachTagNamesInternal(restoredId, task.tags.map { it.name }, System.currentTimeMillis())
        }
        restoredId
    }

    suspend fun restoreTasks(taskIds: List<Long>) {
        if (taskIds.isEmpty()) return
        taskDao.restoreSoftDeletedTasks(taskIds = taskIds, updatedAt = System.currentTimeMillis())
    }

    suspend fun permanentlyDeleteTask(task: Task) = transactionRunner.runInTransaction {
        // Preserve historical focus stats by detaching sessions before CASCADE task deletion
        timeSessionDao.detachTaskFromSessions(task.id)
        taskDao.permanentlyDeleteTaskById(task.id)
    }

    suspend fun emptyTrash() = transactionRunner.runInTransaction {
        timeSessionDao.detachTrashedTasksFromSessions()
        taskDao.emptyTrash()
    }

    suspend fun purgeExpiredTrash(cutoffMillis: Long) = transactionRunner.runInTransaction {
        timeSessionDao.detachExpiredTrashedTasksFromSessions(cutoffMillis)
        taskDao.purgeExpiredTrash(cutoffMillis)
    }

    suspend fun bulkMoveToToday(tasks: List<Task>, todayEpochDay: Long) =
        bulkScheduleToDate(tasks = tasks, targetEpochDay = todayEpochDay, todayEpochDay = todayEpochDay)

    suspend fun bulkScheduleToDate(
        tasks: List<Task>,
        targetEpochDay: Long,
        todayEpochDay: Long
    ) = transactionRunner.runInTransaction {
        val now = System.currentTimeMillis()
        val bucket = if (targetEpochDay <= todayEpochDay) ScheduleBucket.TODAY else ScheduleBucket.SCHEDULED
        tasks.forEach { task ->
            val shiftedEndDay = when {
                task.endDateEpochDay != null && task.scheduledDateEpochDay != null -> {
                    val spanDays = (task.endDateEpochDay - task.scheduledDateEpochDay).coerceAtLeast(0L)
                    targetEpochDay + spanDays
                }
                task.endDateEpochDay != null -> maxOf(task.endDateEpochDay, targetEpochDay)
                else -> null
            }
            taskDao.updateTask(
                task.copy(
                    status = TaskStatus.OPEN,
                    completedAt = null,
                    scheduleBucket = bucket,
                    scheduledDateEpochDay = targetEpochDay,
                    endDateEpochDay = shiftedEndDay,
                    updatedAt = now
                ).toEntity()
            )
        }
    }

    suspend fun bulkMoveToSomeday(tasks: List<Task>) = transactionRunner.runInTransaction {
        val now = System.currentTimeMillis()
        tasks.forEach { task ->
            taskDao.updateTask(
                task.copy(
                    status = TaskStatus.OPEN,
                    completedAt = null,
                    scheduleBucket = ScheduleBucket.SOMEDAY,
                    scheduledDateEpochDay = null,
                    scheduledTimeMinutes = null,
                    endDateEpochDay = null,
                    endTimeMinutes = null,
                    updatedAt = now
                ).toEntity()
            )
        }
    }

    suspend fun bulkAssignAreaProject(
        tasks: List<Task>,
        areaId: Long?,
        projectId: Long?
    ) = transactionRunner.runInTransaction {
        val now = System.currentTimeMillis()
        val resolvedAreaId = if (projectId != null) {
            areaId ?: projectDao.getProjectById(projectId)?.areaId
        } else {
            areaId
        }
        tasks.forEach { task ->
            val projectChanged = task.projectId != projectId
            val nextBucket = when {
                (resolvedAreaId != null || projectId != null) && task.scheduleBucket == ScheduleBucket.INBOX ->
                    ScheduleBucket.ANYTIME
                resolvedAreaId == null && projectId == null && task.scheduleBucket == ScheduleBucket.ANYTIME ->
                    ScheduleBucket.INBOX
                else -> task.scheduleBucket
            }
            taskDao.updateTask(
                task.copy(
                    areaId = resolvedAreaId,
                    projectId = projectId,
                    headingId = if (projectChanged) null else task.headingId,
                    scheduleBucket = nextBucket,
                    updatedAt = now
                ).toEntity()
            )
        }
    }

    suspend fun bulkSetPriority(tasks: List<Task>, priority: Priority) = transactionRunner.runInTransaction {
        val now = System.currentTimeMillis()
        tasks.forEach { task ->
            if (task.priority != priority) {
                taskDao.updateTask(
                    task.copy(
                        priority = priority,
                        updatedAt = now
                    ).toEntity()
                )
            }
        }
    }

    suspend fun updateTask(task: Task) {
        val validAreaId = task.areaId?.takeIf { areaDao.getAreaById(it) != null }
        val validProject = task.projectId?.let { projectDao.getProjectById(it) }
        val validProjectId = validProject?.id
        val validHeadingId = if (validProjectId != null) {
            task.headingId?.takeIf { projectDao.getHeadingById(it)?.projectId == validProjectId }
        } else {
            null
        }
        val validParentTemplateId = task.parentTemplateId?.takeIf {
            it != task.id && taskDao.getTaskById(it) != null
        }
        taskDao.updateTask(
            task.copy(
                areaId = validAreaId,
                projectId = validProjectId,
                headingId = validHeadingId,
                parentTemplateId = validParentTemplateId,
                updatedAt = System.currentTimeMillis()
            ).toEntity()
        )
    }

    // --- Areas & Projects ---

    fun getAreas(): Flow<List<Area>> =
        areaDao.getAllAreas().map { list -> list.map { it.toDomain() } }

    suspend fun addArea(area: Area): Long = areaDao.insertArea(area.toEntity())

    suspend fun updateArea(area: Area) =
        areaDao.updateArea(area.copy(updatedAt = System.currentTimeMillis()).toEntity())

    suspend fun deleteArea(area: Area) = transactionRunner.runInTransaction {
        val now = System.currentTimeMillis()
        taskDao.moveDirectAreaAnytimeTasksToInbox(areaId = area.id, updatedAt = now)
        taskDao.clearAreaForTasks(areaId = area.id, updatedAt = now)
        projectDao.clearAreaForProjects(areaId = area.id, updatedAt = now)
        areaDao.deleteArea(area.toEntity())
    }

    fun getProjects(): Flow<List<Project>> =
        projectDao.getAllProjects().map { list -> list.map { it.toDomain() } }

    fun getProjectsByArea(areaId: Long): Flow<List<Project>> =
        projectDao.getProjectsByArea(areaId).map { list -> list.map { it.toDomain() } }

    suspend fun addProject(project: Project): Long {
        val nextSortOrder = if (project.sortOrder > 0) project.sortOrder else projectDao.getMaxSortOrder() + 10
        return projectDao.insertProject(project.copy(sortOrder = nextSortOrder).toEntity())
    }

    suspend fun updateProject(project: Project) =
        projectDao.updateProject(project.copy(updatedAt = System.currentTimeMillis()).toEntity())

    suspend fun deleteProject(project: Project) = transactionRunner.runInTransaction {
        val now = System.currentTimeMillis()
        taskDao.moveProjectAnytimeTasksToInbox(projectId = project.id, updatedAt = now)
        taskDao.clearProjectForTasks(projectId = project.id, updatedAt = now)
        projectDao.deleteProject(project.toEntity())
    }

    fun getHeadingsForProject(projectId: Long): Flow<List<ProjectHeading>> =
        projectDao.getHeadingsForProject(projectId).map { list -> list.map { it.toDomain() } }

    suspend fun addHeading(heading: ProjectHeading): Long {
        if (projectDao.getProjectById(heading.projectId) == null) return -1L
        return projectDao.insertHeading(heading.toEntity())
    }

    suspend fun deleteHeading(heading: ProjectHeading) = transactionRunner.runInTransaction {
        val now = System.currentTimeMillis()
        taskDao.clearHeadingForTasks(headingId = heading.id, updatedAt = now)
        projectDao.deleteHeading(heading.toEntity())
    }

    // --- Subtasks ---

    fun getSubtasksForTask(taskId: Long): Flow<List<Subtask>> =
        subtaskDao.getSubtasksForTask(taskId).map { list -> list.map { it.toDomain() } }

    suspend fun addSubtask(taskId: Long, title: String, sortOrder: Int? = null): Long {
        val resolvedSortOrder = sortOrder ?: (
            (subtaskDao.getSubtasksForTaskOnce(taskId).maxOfOrNull { it.sortOrder } ?: -1) + 1
        )
        return subtaskDao.insertSubtask(
            SubtaskEntity(taskId = taskId, title = title, sortOrder = resolvedSortOrder)
        )
    }

    suspend fun toggleSubtask(subtask: Subtask) {
        val nextCompleted = !subtask.isCompleted
        subtaskDao.setSubtaskCompleted(
            subtaskId = subtask.id,
            isCompleted = nextCompleted,
            completedAt = if (nextCompleted) System.currentTimeMillis() else null
        )
    }

    suspend fun deleteSubtask(subtask: Subtask) = subtaskDao.deleteSubtask(subtask.toEntity())

    suspend fun reorderTasks(orderedTasks: List<Task>) = transactionRunner.runInTransaction {
        val now = System.currentTimeMillis()
        orderedTasks.forEachIndexed { idx, task ->
            val targetOrder = (idx + 1) * 10
            if (task.sortOrder != targetOrder) {
                taskDao.updateTask(task.copy(sortOrder = targetOrder, updatedAt = now).toEntity())
            }
        }
    }

    suspend fun moveTaskToHeadingAndReorder(
        task: Task,
        targetHeadingId: Long?,
        orderedTasksInTargetSection: List<Task>
    ) = transactionRunner.runInTransaction {
        val validHeadingId = if (targetHeadingId != null && task.projectId != null) {
            targetHeadingId.takeIf { projectDao.getHeadingById(it)?.projectId == task.projectId }
        } else {
            null
        }
        val now = System.currentTimeMillis()
        orderedTasksInTargetSection.forEachIndexed { idx, item ->
            val targetOrder = (idx + 1) * 10
            val nextHeadingId = if (item.id == task.id) validHeadingId else item.headingId
            if (item.headingId != nextHeadingId || item.sortOrder != targetOrder) {
                taskDao.updateTask(
                    item.copy(
                        headingId = nextHeadingId,
                        sortOrder = targetOrder,
                        updatedAt = now
                    ).toEntity()
                )
            }
        }
    }

    suspend fun reorderSubtasks(orderedSubtasks: List<Subtask>) = transactionRunner.runInTransaction {
        orderedSubtasks.forEachIndexed { idx, subtask ->
            val targetOrder = (idx + 1) * 10
            if (subtask.sortOrder != targetOrder) {
                subtaskDao.updateSubtask(subtask.copy(sortOrder = targetOrder).toEntity())
            }
        }
    }

    suspend fun reorderProjects(orderedProjects: List<Project>) = transactionRunner.runInTransaction {
        val now = System.currentTimeMillis()
        orderedProjects.forEachIndexed { idx, project ->
            val targetOrder = (idx + 1) * 10
            if (project.sortOrder != targetOrder) {
                projectDao.updateProject(project.copy(sortOrder = targetOrder, updatedAt = now).toEntity())
            }
        }
    }

    suspend fun moveProjectToArea(project: Project, targetAreaId: Long?, targetSortOrder: Int? = null) {
        if (targetAreaId != null && areaDao.getAreaById(targetAreaId) == null) return
        if (projectDao.getProjectById(project.id) == null) return
        transactionRunner.runInTransaction {
            val now = System.currentTimeMillis()
            projectDao.updateProject(
                project.copy(
                    areaId = targetAreaId,
                    sortOrder = targetSortOrder ?: project.sortOrder,
                    updatedAt = now
                ).toEntity()
            )
            taskDao.updateAreaForProjectTasks(
                projectId = project.id,
                newAreaId = targetAreaId,
                updatedAt = now
            )
        }
    }

    suspend fun moveProjectToAreaAndReorder(
        project: Project,
        targetAreaId: Long?,
        orderedProjectsInTargetArea: List<Project>
    ) {
        val validAreaId = targetAreaId?.takeIf { areaDao.getAreaById(it) != null }
        if (targetAreaId != null && validAreaId == null) return
        if (projectDao.getProjectById(project.id) == null) return
        transactionRunner.runInTransaction {
            val now = System.currentTimeMillis()
            val areaChanged = project.areaId != validAreaId
            orderedProjectsInTargetArea.forEachIndexed { idx, item ->
                val targetOrder = (idx + 1) * 10
                val nextAreaId = if (item.id == project.id) validAreaId else item.areaId
                if (item.areaId != nextAreaId || item.sortOrder != targetOrder) {
                    projectDao.updateProject(
                        item.copy(
                            areaId = nextAreaId,
                            sortOrder = targetOrder,
                            updatedAt = now
                        ).toEntity()
                    )
                }
            }
            if (areaChanged) {
                taskDao.updateAreaForProjectTasks(
                    projectId = project.id,
                    newAreaId = validAreaId,
                    updatedAt = now
                )
            }
        }
    }

    // --- Reminders ---

    fun getRemindersForTask(taskId: Long): Flow<List<Reminder>> =
        reminderDao.getRemindersForTask(taskId).map { list -> list.map { it.toDomain() } }

    suspend fun getRemindersForTaskOnce(taskId: Long): List<Reminder> =
        reminderDao.getRemindersForTaskOnce(taskId).map { it.toDomain() }

    suspend fun getReminderById(reminderId: Long): Reminder? =
        reminderDao.getReminderById(reminderId)?.toDomain()

    suspend fun markReminderTriggered(reminderId: Long) =
        reminderDao.markTriggered(reminderId)

    suspend fun claimReminderIfUntriggered(reminderId: Long): Boolean =
        reminderDao.claimReminderIfUntriggered(reminderId) > 0

    suspend fun markPastRemindersTriggeredForTask(taskId: Long, nowMillis: Long) =
        reminderDao.markPastRemindersTriggeredForTask(taskId, nowMillis)

    suspend fun snoozeReminder(reminderId: Long, newTriggerAtMillis: Long): Reminder? {
        val existing = reminderDao.getReminderById(reminderId) ?: return null
        val updated = existing.copy(
            triggerAtMillis = newTriggerAtMillis,
            offsetMinutesBefore = null,
            isEnabled = true,
            isTriggered = false
        )
        reminderDao.updateReminder(updated)
        return updated.toDomain()
    }

    suspend fun getActiveFutureRemindersWithTasks(nowMillis: Long): List<Pair<Reminder, Task>> {
        val activeReminders = reminderDao.getActiveFutureReminders(nowMillis)
        return activeReminders.mapNotNull { entity ->
            val task = taskDao.getTaskById(entity.taskId)?.toDomain() ?: return@mapNotNull null
            if (task.status != TaskStatus.OPEN || task.isDeleted) return@mapNotNull null
            entity.toDomain() to task
        }
    }

    suspend fun getDueRemindersWithTasks(nowMillis: Long): List<Pair<Reminder, Task>> {
        val dueReminders = reminderDao.getDueReminders(nowMillis)
        return dueReminders.mapNotNull { entity ->
            val task = taskDao.getTaskById(entity.taskId)?.toDomain() ?: return@mapNotNull null
            if (task.status != TaskStatus.OPEN || task.isDeleted) return@mapNotNull null
            entity.toDomain() to task
        }
    }

    suspend fun syncRemindersForUpdatedTask(
        task: Task,
        zoneId: ZoneId,
        nowMillis: Long
    ): TaskReminderSyncResult {
        val existing = reminderDao.getRemindersForTaskOnce(task.id)
        if (existing.isEmpty()) return TaskReminderSyncResult()

        if (task.status != TaskStatus.OPEN || task.isDeleted) {
            return TaskReminderSyncResult(reminderIdsToCancel = existing.map { it.id })
        }

        val toSchedule = mutableListOf<Reminder>()
        val toCancel = mutableListOf<Long>()

        if (task.scheduleBucket == ScheduleBucket.SOMEDAY) {
            existing.forEach { entity ->
                if (entity.isEnabled) {
                    reminderDao.updateReminder(entity.copy(isEnabled = false))
                }
                toCancel.add(entity.id)
            }
            return TaskReminderSyncResult(reminderIdsToCancel = toCancel)
        }

        existing.forEach { entity ->
            val offset = entity.offsetMinutesBefore
            if (offset != null) {
                val recomputed = computeOffsetReminderTriggerMillis(
                    scheduledDateEpochDay = task.scheduledDateEpochDay,
                    scheduledTimeMinutes = task.scheduledTimeMinutes,
                    deadlineEpochDay = task.deadlineEpochDay,
                    deadlineTimeMinutes = task.deadlineTimeMinutes,
                    offsetMinutesBefore = offset,
                    zoneId = zoneId
                )
                if (recomputed == null) {
                    if (entity.isEnabled) {
                        reminderDao.updateReminder(entity.copy(isEnabled = false))
                    }
                    toCancel.add(entity.id)
                } else {
                    val needsUpdate = recomputed != entity.triggerAtMillis ||
                        !entity.isEnabled ||
                        (entity.isTriggered && recomputed > nowMillis)
                    val effective = if (needsUpdate) {
                        entity.copy(
                            triggerAtMillis = recomputed,
                            isEnabled = true,
                            isTriggered = if (recomputed > nowMillis) false else entity.isTriggered
                        ).also { reminderDao.updateReminder(it) }
                    } else {
                        entity
                    }
                    if (effective.isEnabled && !effective.isTriggered && effective.triggerAtMillis > nowMillis) {
                        toSchedule.add(effective.toDomain())
                    } else {
                        toCancel.add(effective.id)
                    }
                }
            } else {
                if (entity.isEnabled && !entity.isTriggered && entity.triggerAtMillis > nowMillis) {
                    toSchedule.add(entity.toDomain())
                } else {
                    toCancel.add(entity.id)
                }
            }
        }

        return TaskReminderSyncResult(
            remindersToSchedule = toSchedule,
            reminderIdsToCancel = toCancel
        )
    }

    suspend fun recomputeOffsetRemindersForTimezone(zoneId: ZoneId, nowMillis: Long) {
        val enabledReminders = reminderDao.getAllEnabledReminders()
        val taskCache = mutableMapOf<Long, Task?>()
        enabledReminders.forEach { entity ->
            val offset = entity.offsetMinutesBefore ?: return@forEach
            val task = taskCache.getOrPut(entity.taskId) {
                taskDao.getTaskById(entity.taskId)?.toDomain()
            } ?: return@forEach
            if (task.status != TaskStatus.OPEN || task.isDeleted || task.scheduleBucket == ScheduleBucket.SOMEDAY) {
                return@forEach
            }
            val recomputed = computeOffsetReminderTriggerMillis(
                scheduledDateEpochDay = task.scheduledDateEpochDay,
                scheduledTimeMinutes = task.scheduledTimeMinutes,
                deadlineEpochDay = task.deadlineEpochDay,
                deadlineTimeMinutes = task.deadlineTimeMinutes,
                offsetMinutesBefore = offset,
                zoneId = zoneId
            ) ?: return@forEach
            if (recomputed != entity.triggerAtMillis) {
                reminderDao.updateReminder(
                    entity.copy(
                        triggerAtMillis = recomputed,
                        isTriggered = if (recomputed > nowMillis) false else entity.isTriggered
                    )
                )
            }
        }
    }

    suspend fun addReminder(reminder: Reminder, nowMillis: Long = System.currentTimeMillis()): Long {
        val normalized = if (!reminder.isTriggered && reminder.triggerAtMillis <= nowMillis) {
            reminder.copy(isTriggered = true)
        } else {
            reminder
        }
        return reminderDao.insertReminder(normalized.toEntity())
    }

    suspend fun deleteReminder(reminder: Reminder) = reminderDao.deleteReminder(reminder.toEntity())

    // --- Attachments ---

    fun getAttachmentsForTask(taskId: Long): Flow<List<Attachment>> =
        attachmentDao.getAttachmentsForTask(taskId).map { list -> list.map { it.toDomain() } }

    suspend fun addAttachment(attachment: Attachment): Long =
        attachmentDao.insertAttachment(attachment.toEntity())

    suspend fun deleteAttachment(attachment: Attachment) =
        attachmentDao.deleteAttachment(attachment.toEntity())

    // --- Time Tracking (Focus Session & Stopwatch) ---

    fun getSessionsForTask(taskId: Long): Flow<List<TimeSession>> =
        timeSessionDao.getSessionsForTask(taskId).map { list -> list.map { it.toDomain() } }

    fun getActiveTimeSession(): Flow<TimeSession?> =
        timeSessionDao.getActiveSession().map { it?.toDomain() }

    suspend fun getActiveTimeSessionOnce(): TimeSession? =
        timeSessionDao.getActiveSessionOnce()?.toDomain()

    fun getTotalTrackedSecondsForTask(taskId: Long): Flow<Int> =
        timeSessionDao.getTotalTrackedSecondsForTask(taskId)

    suspend fun startTimeSession(
        taskId: Long?,
        mode: TimeTrackingMode,
        phase: FocusPhase = if (mode == TimeTrackingMode.FOCUS_TIMER) FocusPhase.FOCUS else FocusPhase.FREE_TRACK,
        targetDurationSeconds: Int? = if (mode == TimeTrackingMode.FOCUS_TIMER) 25 * 60 else null,
        startedAtMillis: Long = System.currentTimeMillis()
    ): Long = timeSessionDao.insertSession(
        TimeSession(
            taskId = taskId,
            mode = mode,
            phase = phase,
            status = TimeSessionStatus.RUNNING,
            startedAtMillis = startedAtMillis,
            targetDurationSeconds = targetDurationSeconds,
            elapsedSeconds = 0,
            createdAt = startedAtMillis
        ).toEntity()
    )

    suspend fun replaceActiveTimeSession(
        taskId: Long?,
        mode: TimeTrackingMode,
        phase: FocusPhase,
        targetDurationSeconds: Int?,
        startedAtMillis: Long
    ): Long = transactionRunner.runInTransaction {
        val current = timeSessionDao.getActiveSessionOnce()?.toDomain()
        if (current != null) {
            timeSessionDao.updateSession(
                current.copy(
                    status = TimeSessionStatus.CANCELED,
                    elapsedSeconds = current.computeElapsedSeconds(startedAtMillis),
                    endedAtMillis = startedAtMillis
                ).toEntity()
            )
        }
        startTimeSession(
            taskId = taskId,
            mode = mode,
            phase = phase,
            targetDurationSeconds = targetDurationSeconds,
            startedAtMillis = startedAtMillis
        )
    }

    fun getSessionsInRange(startMillis: Long, endMillis: Long): Flow<List<TimeSession>> =
        timeSessionDao.getSessionsInRange(startMillis, endMillis).map { list -> list.map { it.toDomain() } }

    suspend fun updateTimeSession(session: TimeSession) =
        timeSessionDao.updateSession(session.toEntity())

    suspend fun completeFocusSessionIfRunning(
        sessionId: Long,
        completedAtMillis: Long
    ): TimeSession? = transactionRunner.runInTransaction {
        val current = timeSessionDao.getActiveSessionOnce()?.toDomain() ?: return@runInTransaction null
        if (current.id != sessionId || current.status != TimeSessionStatus.RUNNING) {
            return@runInTransaction null
        }
        val target = current.targetDurationSeconds ?: current.computeElapsedSeconds(completedAtMillis)
        val completed = current.copy(
            status = TimeSessionStatus.COMPLETED,
            elapsedSeconds = target,
            endedAtMillis = completedAtMillis
        )
        timeSessionDao.updateSession(completed.toEntity())
        completed
    }

    private fun resolveScheduleBucket(
        scheduledEpochDay: Long?,
        areaId: Long?,
        projectId: Long?
    ): ScheduleBucket {
        if (scheduledEpochDay != null) {
            val today = LocalDate.now().toEpochDay()
            return if (scheduledEpochDay <= today) ScheduleBucket.TODAY else ScheduleBucket.SCHEDULED
        }
        return if (areaId != null || projectId != null) {
            ScheduleBucket.ANYTIME
        } else {
            ScheduleBucket.INBOX
        }
    }

    companion object {
        fun computeOffsetReminderTriggerMillis(
            scheduledDateEpochDay: Long?,
            scheduledTimeMinutes: Int?,
            deadlineEpochDay: Long?,
            deadlineTimeMinutes: Int?,
            offsetMinutesBefore: Int,
            zoneId: ZoneId
        ): Long? {
            val anchorEpochDay = scheduledDateEpochDay ?: deadlineEpochDay ?: return null
            val anchorMinutes = if (scheduledDateEpochDay != null) {
                scheduledTimeMinutes ?: (9 * 60)
            } else {
                deadlineTimeMinutes ?: (9 * 60)
            }
            val baseDate = LocalDate.ofEpochDay(anchorEpochDay)
            val baseTime = LocalTime.of((anchorMinutes / 60).coerceIn(0, 23), (anchorMinutes % 60).coerceIn(0, 59))
            return LocalDateTime.of(baseDate, baseTime)
                .minusMinutes(offsetMinutesBefore.toLong())
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()
        }

        val TASK_COMPARATOR: Comparator<Task> = compareBy<Task> { it.isCompleted }
            .thenBy { it.sortOrder }
            .thenBy { it.createdAt }
    }
}
