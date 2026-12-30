package com.suhaas.pratinitya.data.backup

import com.suhaas.pratinitya.data.local.DatabaseTransactionRunner
import com.suhaas.pratinitya.data.local.dao.BackupDao
import com.suhaas.pratinitya.data.local.entity.AreaEntity
import com.suhaas.pratinitya.data.local.entity.AttachmentEntity
import com.suhaas.pratinitya.data.local.entity.ProjectEntity
import com.suhaas.pratinitya.data.local.entity.ProjectHeadingEntity
import com.suhaas.pratinitya.data.local.entity.ReminderEntity
import com.suhaas.pratinitya.data.local.entity.SubtaskEntity
import com.suhaas.pratinitya.data.local.entity.TagEntity
import com.suhaas.pratinitya.data.local.entity.TaskEntity
import com.suhaas.pratinitya.data.local.entity.TaskTagCrossRef
import com.suhaas.pratinitya.data.local.entity.TimeSessionEntity
import com.suhaas.pratinitya.data.preferences.AppPreferencesRepository
import com.suhaas.pratinitya.domain.model.AppPreferences
import com.suhaas.pratinitya.domain.model.AppThemeMode
import com.suhaas.pratinitya.domain.model.AttachmentType
import com.suhaas.pratinitya.domain.model.CompletionSoundStyle
import com.suhaas.pratinitya.domain.model.DefaultStartScreen
import com.suhaas.pratinitya.domain.model.FocusTimerStyle
import com.suhaas.pratinitya.domain.model.FocusPhase
import com.suhaas.pratinitya.domain.model.RecurrenceFrequency
import com.suhaas.pratinitya.domain.model.RecurrenceMode
import com.suhaas.pratinitya.domain.model.ScheduleBucket
import com.suhaas.pratinitya.domain.model.StartOfWeekPreference
import com.suhaas.pratinitya.domain.model.TaskStatus
import com.suhaas.pratinitya.domain.model.TimeFormatPreference
import com.suhaas.pratinitya.domain.model.TimeSessionStatus
import com.suhaas.pratinitya.domain.model.TimeTrackingMode
import com.suhaas.pratinitya.domain.model.TodayViewMode
import com.suhaas.pratinitya.notification.FocusTimerController
import com.suhaas.pratinitya.notification.NoOpFocusTimerController
import com.suhaas.pratinitya.notification.ReminderScheduler
import com.suhaas.pratinitya.widget.NoOpWidgetUpdater
import com.suhaas.pratinitya.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class BackupSummary(
    val tasksCount: Int,
    val areasCount: Int,
    val projectsCount: Int,
    val subtasksCount: Int,
    val remindersCount: Int
)

/**
 * Lossless, 100% offline JSON backup & restore engine for Pratinitya.
 */
@Singleton
class PratinityaBackupManager @Inject constructor(
    private val backupDao: BackupDao,
    private val transactionRunner: DatabaseTransactionRunner,
    private val preferencesRepository: AppPreferencesRepository,
    private val reminderScheduler: ReminderScheduler,
    private val widgetUpdater: WidgetUpdater = NoOpWidgetUpdater,
    private val focusTimerController: FocusTimerController = NoOpFocusTimerController
) {
    suspend fun exportToJson(): Pair<String, BackupSummary> = withContext(Dispatchers.IO) {
        val snapshot = transactionRunner.runInTransaction {
            ExportSnapshot(
                areas = backupDao.getAllAreasOnce(),
                projects = backupDao.getAllProjectsOnce(),
                headings = backupDao.getAllHeadingsOnce(),
                tasks = backupDao.getAllTasksOnce(),
                subtasks = backupDao.getAllSubtasksOnce(),
                reminders = backupDao.getAllRemindersOnce(),
                attachments = backupDao.getAllAttachmentsOnce(),
                timeSessions = backupDao.getAllTimeSessionsOnce(),
                tags = backupDao.getAllTagsOnce(),
                taskTags = backupDao.getAllTaskTagsOnce()
            )
        }
        val areas = snapshot.areas
        val projects = snapshot.projects
        val headings = snapshot.headings
        val tasks = snapshot.tasks
        val subtasks = snapshot.subtasks
        val reminders = snapshot.reminders
        val attachments = snapshot.attachments
        val timeSessions = snapshot.timeSessions
        val tags = snapshot.tags
        val taskTags = snapshot.taskTags
        val prefs = preferencesRepository.preferences.value

        val root = JSONObject().apply {
            put("app", "Pratinitya")
            put("backupVersion", BACKUP_VERSION)
            put("exportedAtMillis", System.currentTimeMillis())
            put("preferences", prefs.toJson())
            put("areas", JSONArray().apply { areas.forEach { put(it.toJson()) } })
            put("projects", JSONArray().apply { projects.forEach { put(it.toJson()) } })
            put("headings", JSONArray().apply { headings.forEach { put(it.toJson()) } })
            put("tasks", JSONArray().apply { tasks.forEach { put(it.toJson()) } })
            put("subtasks", JSONArray().apply { subtasks.forEach { put(it.toJson()) } })
            put("reminders", JSONArray().apply { reminders.forEach { put(it.toJson()) } })
            put("attachments", JSONArray().apply { attachments.forEach { put(it.toJson()) } })
            put("timeSessions", JSONArray().apply { timeSessions.forEach { put(it.toJson()) } })
            put("tags", JSONArray().apply { tags.forEach { put(it.toJson()) } })
            put("taskTags", JSONArray().apply { taskTags.forEach { put(it.toJson()) } })
        }

        val summary = BackupSummary(
            tasksCount = tasks.count { !it.isRecurringTemplate },
            areasCount = areas.size,
            projectsCount = projects.size,
            subtasksCount = subtasks.size,
            remindersCount = reminders.size
        )
        root.toString(2) to summary
    }

    suspend fun restoreFromJson(jsonText: String): BackupSummary = withContext(Dispatchers.IO) {
        val root = JSONObject(jsonText)
        val appTag = root.optString("app", "")
        if (appTag != "Pratinitya" && !root.has("tasks")) {
            throw IllegalArgumentException("Not a valid Pratinitya backup file")
        }

        val areas = root.optJSONArray("areas").toList { it.toAreaEntity() }
        val projects = root.optJSONArray("projects").toList { it.toProjectEntity() }
        val headings = root.optJSONArray("headings").toList { it.toHeadingEntity() }
        val tasks = root.optJSONArray("tasks").toList { it.toTaskEntity() }
        val subtasks = root.optJSONArray("subtasks").toList { it.toSubtaskEntity() }
        val reminders = root.optJSONArray("reminders").toList { it.toReminderEntity() }
        val attachments = root.optJSONArray("attachments").toList { it.toAttachmentEntity() }
        val timeSessions = root.optJSONArray("timeSessions").toList { it.toTimeSessionEntity() }
        val tags = root.optJSONArray("tags").toList { it.toTagEntity() }
        val taskTags = root.optJSONArray("taskTags").toList { it.toTaskTagCrossRef() }
        val restoredPrefs = root.optJSONObject("preferences")?.toAppPreferences()

        val existingReminders = backupDao.getAllRemindersOnce()
        val now = System.currentTimeMillis()

        // Sanitize all foreign-key references so partial/legacy backups never fail with SQLiteConstraintException
        val areaIds = areas.mapTo(mutableSetOf()) { it.id }
        val sanitizedProjects = projects.map { project ->
            if (project.areaId != null && project.areaId !in areaIds) project.copy(areaId = null) else project
        }
        val projectIds = sanitizedProjects.mapTo(mutableSetOf()) { it.id }
        val sanitizedHeadings = headings.filter { it.projectId in projectIds }
        val headingProjectById = sanitizedHeadings.associate { it.id to it.projectId }
        val taskIds = tasks.mapTo(mutableSetOf()) { it.id }
        val sanitizedTasks = tasks.map { task ->
            val validAreaId = task.areaId?.takeIf { it in areaIds }
            val validProjectId = task.projectId?.takeIf { it in projectIds }
            val validHeadingId = if (validProjectId != null) {
                task.headingId?.takeIf { headingProjectById[it] == validProjectId }
            } else {
                null
            }
            val validParentId = task.parentTemplateId?.takeIf { it != task.id && it in taskIds }
            task.copy(
                areaId = validAreaId,
                projectId = validProjectId,
                headingId = validHeadingId,
                parentTemplateId = validParentId
            )
        }
        val sanitizedSubtasks = subtasks.filter { it.taskId in taskIds }
        val sanitizedReminders = reminders
            .filter { it.taskId in taskIds }
            .map { rem ->
                if (rem.triggerAtMillis <= now && !rem.isTriggered) rem.copy(isTriggered = true) else rem
            }
        val sanitizedAttachments = attachments.filter { it.taskId in taskIds }
        val sanitizedTimeSessions = timeSessions.map { session ->
            val validTaskId = session.taskId?.takeIf { it in taskIds }
            if (session.status == TimeSessionStatus.RUNNING) {
                session.copy(
                    taskId = validTaskId,
                    status = TimeSessionStatus.PAUSED
                )
            } else {
                session.copy(taskId = validTaskId)
            }
        }
        // Deduplicate tags by name (case-insensitive) and remap task_tags so UNIQUE REPLACE never breaks FKs
        val survivingTags = mutableListOf<TagEntity>()
        val tagIdRemap = mutableMapOf<Long, Long>()
        val tagIdByName = mutableMapOf<String, Long>()
        tags.forEach { tag ->
            val key = tag.name.trim().lowercase()
            val existingId = tagIdByName[key]
            if (existingId != null) {
                tagIdRemap[tag.id] = existingId
            } else {
                tagIdByName[key] = tag.id
                tagIdRemap[tag.id] = tag.id
                survivingTags.add(tag)
            }
        }
        val survivingTagIds = survivingTags.mapTo(mutableSetOf()) { it.id }
        val sanitizedTaskTags = taskTags
            .mapNotNull { crossRef ->
                val mappedTagId = tagIdRemap[crossRef.tagId] ?: return@mapNotNull null
                if (crossRef.taskId in taskIds && mappedTagId in survivingTagIds) {
                    TaskTagCrossRef(taskId = crossRef.taskId, tagId = mappedTagId)
                } else {
                    null
                }
            }
            .distinct()

        transactionRunner.runInTransaction {
            backupDao.clearTaskTags()
            backupDao.clearTags()
            backupDao.clearTimeSessions()
            backupDao.clearAttachments()
            backupDao.clearReminders()
            backupDao.clearSubtasks()
            backupDao.clearTasks()
            backupDao.clearHeadings()
            backupDao.clearProjects()
            backupDao.clearAreas()

            if (areas.isNotEmpty()) backupDao.insertAreas(areas)
            if (sanitizedProjects.isNotEmpty()) backupDao.insertProjects(sanitizedProjects)
            if (sanitizedHeadings.isNotEmpty()) backupDao.insertHeadings(sanitizedHeadings)

            // Insert tasks topologically (parents before children) so multi-level parentTemplateId chains succeed
            val insertedTaskIds = mutableSetOf<Long>()
            var remaining = sanitizedTasks
            while (remaining.isNotEmpty()) {
                val (ready, deferred) = remaining.partition {
                    it.parentTemplateId == null || it.parentTemplateId in insertedTaskIds
                }
                if (ready.isEmpty()) {
                    // Break any cycle safely by clearing parentTemplateId on remaining rows
                    backupDao.insertTasks(deferred.map { it.copy(parentTemplateId = null) })
                    break
                }
                backupDao.insertTasks(ready)
                insertedTaskIds.addAll(ready.map { it.id })
                remaining = deferred
            }

            if (sanitizedSubtasks.isNotEmpty()) backupDao.insertSubtasks(sanitizedSubtasks)
            if (sanitizedReminders.isNotEmpty()) backupDao.insertReminders(sanitizedReminders)
            if (sanitizedAttachments.isNotEmpty()) backupDao.insertAttachments(sanitizedAttachments)
            if (sanitizedTimeSessions.isNotEmpty()) backupDao.insertTimeSessions(sanitizedTimeSessions)
            if (survivingTags.isNotEmpty()) backupDao.insertTags(survivingTags)
            if (sanitizedTaskTags.isNotEmpty()) backupDao.insertTaskTags(sanitizedTaskTags)
        }

        // Only disarm old alarms and stop old timer AFTER the DB transaction succeeds
        focusTimerController.stopTimer()
        existingReminders.forEach { reminderScheduler.cancelReminder(it.id) }

        restoredPrefs?.let {
            val currentPrefs = preferencesRepository.preferences.value
            preferencesRepository.saveAll(
                it.copy(
                    hasSeenTutorial = currentPrefs.hasSeenTutorial,
                    hasSeenFocusTimerGuide = currentPrefs.hasSeenFocusTimerGuide
                )
            )
        }
        widgetUpdater.refreshAllWidgets()

        // Reschedule active future reminders for open tasks
        val taskById = sanitizedTasks.associateBy { it.id }
        sanitizedReminders.filter { it.isEnabled && !it.isTriggered && it.triggerAtMillis > now }.forEach { rem ->
            val task = taskById[rem.taskId]
            if (task != null && task.status == TaskStatus.OPEN && task.deletedAt == null) {
                reminderScheduler.scheduleReminder(
                    reminderId = rem.id,
                    taskTitle = task.title,
                    taskNotes = task.notes,
                    triggerAtMillis = rem.triggerAtMillis
                )
            }
        }

        BackupSummary(
            tasksCount = sanitizedTasks.count { !it.isRecurringTemplate },
            areasCount = areas.size,
            projectsCount = sanitizedProjects.size,
            subtasksCount = sanitizedSubtasks.size,
            remindersCount = sanitizedReminders.size
        )
    }

    private fun <T> JSONArray?.toList(mapper: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        return List(length()) { idx -> mapper(getJSONObject(idx)) }
    }

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (has(key) && !isNull(key)) getLong(key) else null

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) getInt(key) else null

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) getString(key) else null

    private fun AppPreferences.toJson() = JSONObject().apply {
        put("themeMode", themeMode.name)
        put("timeFormat", timeFormat.name)
        put("startOfWeek", startOfWeek.name)
        put("defaultStartScreen", defaultStartScreen.name)
        put("nlpEnabledByDefault", nlpEnabledByDefault)
        put("confirmBeforeDelete", confirmBeforeDelete)
        put("defaultFocusMinutes", defaultFocusMinutes)
        put("lastCustomFocusMinutes", lastCustomFocusMinutes)
        put("focusTimerStyle", focusTimerStyle.name)
        put("todayViewMode", todayViewMode.name)
        put("compactTaskRows", compactTaskRows)
        put("completionSoundStyle", completionSoundStyle.name)
        put("hapticsEnabled", hapticsEnabled)
    }

    private fun JSONObject.toAppPreferences() = AppPreferences(
        themeMode = optString("themeMode")
            .let { runCatching { AppThemeMode.valueOf(it) }.getOrDefault(AppThemeMode.SYSTEM) }
            .let { if (it == AppThemeMode.E_INK) AppThemeMode.SYSTEM else it },
        timeFormat = optString("timeFormat").let { runCatching { TimeFormatPreference.valueOf(it) }.getOrDefault(TimeFormatPreference.SYSTEM) },
        startOfWeek = optString("startOfWeek").let { runCatching { StartOfWeekPreference.valueOf(it) }.getOrDefault(StartOfWeekPreference.MONDAY) },
        defaultStartScreen = optString("defaultStartScreen").let { runCatching { DefaultStartScreen.valueOf(it) }.getOrDefault(DefaultStartScreen.INBOX) },
        nlpEnabledByDefault = optBoolean("nlpEnabledByDefault", true),
        confirmBeforeDelete = optBoolean("confirmBeforeDelete", false),
        defaultFocusMinutes = optInt("defaultFocusMinutes", 25).coerceIn(5, 120),
        lastCustomFocusMinutes = optInt("lastCustomFocusMinutes", 30).coerceIn(1, 180),
        focusTimerStyle = optString("focusTimerStyle").let {
            runCatching { FocusTimerStyle.valueOf(it) }.getOrDefault(FocusTimerStyle.RING)
        },
        todayViewMode = optString("todayViewMode").let {
            runCatching { TodayViewMode.valueOf(it) }.getOrDefault(TodayViewMode.LIST)
        },
        compactTaskRows = optBoolean("compactTaskRows", false),
        completionSoundStyle = optString("completionSoundStyle").let {
            runCatching { CompletionSoundStyle.valueOf(it) }.getOrDefault(CompletionSoundStyle.BUBBLE_POP)
        },
        hapticsEnabled = optBoolean("hapticsEnabled", true)
    )

    private fun AreaEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("notes", notes)
        put("colorHex", colorHex ?: JSONObject.NULL)
        put("iconName", iconName ?: JSONObject.NULL)
        put("sortOrder", sortOrder)
        put("createdAt", createdAt)
        put("updatedAt", updatedAt)
    }

    private fun JSONObject.toAreaEntity() = AreaEntity(
        id = getLong("id"),
        title = getString("title"),
        notes = optString("notes", ""),
        colorHex = optLongOrNull("colorHex"),
        iconName = optStringOrNull("iconName"),
        sortOrder = optInt("sortOrder", 0),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun ProjectEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("notes", notes)
        put("areaId", areaId ?: JSONObject.NULL)
        put("scheduleBucket", scheduleBucket.name)
        put("scheduledDateEpochDay", scheduledDateEpochDay ?: JSONObject.NULL)
        put("deadlineEpochDay", deadlineEpochDay ?: JSONObject.NULL)
        put("status", status.name)
        put("colorHex", colorHex ?: JSONObject.NULL)
        put("iconName", iconName ?: JSONObject.NULL)
        put("completedAt", completedAt ?: JSONObject.NULL)
        put("sortOrder", sortOrder)
        put("createdAt", createdAt)
        put("updatedAt", updatedAt)
    }

    private fun JSONObject.toProjectEntity() = ProjectEntity(
        id = getLong("id"),
        title = getString("title"),
        notes = optString("notes", ""),
        areaId = optLongOrNull("areaId"),
        scheduleBucket = optString("scheduleBucket").let { runCatching { ScheduleBucket.valueOf(it) }.getOrDefault(ScheduleBucket.ANYTIME) },
        scheduledDateEpochDay = optLongOrNull("scheduledDateEpochDay"),
        deadlineEpochDay = optLongOrNull("deadlineEpochDay"),
        status = optString("status").let { runCatching { TaskStatus.valueOf(it) }.getOrDefault(TaskStatus.OPEN) },
        colorHex = optLongOrNull("colorHex"),
        iconName = optStringOrNull("iconName"),
        completedAt = optLongOrNull("completedAt"),
        sortOrder = optInt("sortOrder", 0),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun ProjectHeadingEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("projectId", projectId)
        put("title", title)
        put("sortOrder", sortOrder)
        put("createdAt", createdAt)
    }

    private fun JSONObject.toHeadingEntity() = ProjectHeadingEntity(
        id = getLong("id"),
        projectId = getLong("projectId"),
        title = getString("title"),
        sortOrder = optInt("sortOrder", 0),
        createdAt = optLong("createdAt", System.currentTimeMillis())
    )

    private fun TaskEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("notes", notes)
        put("status", status.name)
        put("priority", priority)
        put("scheduleBucket", scheduleBucket.name)
        put("scheduledDateEpochDay", scheduledDateEpochDay ?: JSONObject.NULL)
        put("scheduledTimeMinutes", scheduledTimeMinutes ?: JSONObject.NULL)
        put("endDateEpochDay", endDateEpochDay ?: JSONObject.NULL)
        put("endTimeMinutes", endTimeMinutes ?: JSONObject.NULL)
        put("deadlineEpochDay", deadlineEpochDay ?: JSONObject.NULL)
        put("deadlineTimeMinutes", deadlineTimeMinutes ?: JSONObject.NULL)
        put("areaId", areaId ?: JSONObject.NULL)
        put("projectId", projectId ?: JSONObject.NULL)
        put("headingId", headingId ?: JSONObject.NULL)
        put("recurrenceMode", recurrenceMode.name)
        put("recurrenceFrequency", recurrenceFrequency?.name ?: JSONObject.NULL)
        put("recurrenceInterval", recurrenceInterval)
        put("recurrenceDaysOfWeekBitmask", recurrenceDaysOfWeekBitmask)
        put("recurrenceDayOfMonth", recurrenceDayOfMonth ?: JSONObject.NULL)
        put("recurrenceEndEpochDay", recurrenceEndEpochDay ?: JSONObject.NULL)
        put("isRecurringTemplate", isRecurringTemplate)
        put("parentTemplateId", parentTemplateId ?: JSONObject.NULL)
        put("sortOrder", sortOrder)
        put("completedAt", completedAt ?: JSONObject.NULL)
        put("deletedAt", deletedAt ?: JSONObject.NULL)
        put("createdAt", createdAt)
        put("updatedAt", updatedAt)
    }

    private fun JSONObject.toTaskEntity() = TaskEntity(
        id = getLong("id"),
        title = getString("title"),
        notes = optString("notes", ""),
        status = optString("status").let { runCatching { TaskStatus.valueOf(it) }.getOrDefault(TaskStatus.OPEN) },
        priority = optInt("priority", 0),
        scheduleBucket = optString("scheduleBucket").let { runCatching { ScheduleBucket.valueOf(it) }.getOrDefault(ScheduleBucket.INBOX) },
        scheduledDateEpochDay = optLongOrNull("scheduledDateEpochDay"),
        scheduledTimeMinutes = optIntOrNull("scheduledTimeMinutes"),
        endDateEpochDay = optLongOrNull("endDateEpochDay"),
        endTimeMinutes = optIntOrNull("endTimeMinutes"),
        deadlineEpochDay = optLongOrNull("deadlineEpochDay"),
        deadlineTimeMinutes = optIntOrNull("deadlineTimeMinutes"),
        areaId = optLongOrNull("areaId"),
        projectId = optLongOrNull("projectId"),
        headingId = optLongOrNull("headingId"),
        recurrenceMode = optString("recurrenceMode").let { runCatching { RecurrenceMode.valueOf(it) }.getOrDefault(RecurrenceMode.NONE) },
        recurrenceFrequency = optStringOrNull("recurrenceFrequency")?.let { runCatching { RecurrenceFrequency.valueOf(it) }.getOrNull() },
        recurrenceInterval = optInt("recurrenceInterval", 1),
        recurrenceDaysOfWeekBitmask = optInt("recurrenceDaysOfWeekBitmask", 0),
        recurrenceDayOfMonth = optIntOrNull("recurrenceDayOfMonth"),
        recurrenceEndEpochDay = optLongOrNull("recurrenceEndEpochDay"),
        isRecurringTemplate = optBoolean("isRecurringTemplate", false),
        parentTemplateId = optLongOrNull("parentTemplateId"),
        sortOrder = optInt("sortOrder", 0),
        completedAt = optLongOrNull("completedAt"),
        deletedAt = optLongOrNull("deletedAt"),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun SubtaskEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("taskId", taskId)
        put("title", title)
        put("isCompleted", isCompleted)
        put("sortOrder", sortOrder)
        put("completedAt", completedAt ?: JSONObject.NULL)
        put("createdAt", createdAt)
    }

    private fun JSONObject.toSubtaskEntity() = SubtaskEntity(
        id = getLong("id"),
        taskId = getLong("taskId"),
        title = getString("title"),
        isCompleted = optBoolean("isCompleted", false),
        sortOrder = optInt("sortOrder", 0),
        completedAt = optLongOrNull("completedAt"),
        createdAt = optLong("createdAt", System.currentTimeMillis())
    )

    private fun ReminderEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("taskId", taskId)
        put("triggerAtMillis", triggerAtMillis)
        put("offsetMinutesBefore", offsetMinutesBefore ?: JSONObject.NULL)
        put("isEnabled", isEnabled)
        put("isTriggered", isTriggered)
        put("createdAt", createdAt)
    }

    private fun JSONObject.toReminderEntity() = ReminderEntity(
        id = getLong("id"),
        taskId = getLong("taskId"),
        triggerAtMillis = getLong("triggerAtMillis"),
        offsetMinutesBefore = optIntOrNull("offsetMinutesBefore"),
        isEnabled = optBoolean("isEnabled", true),
        isTriggered = optBoolean("isTriggered", false),
        createdAt = optLong("createdAt", System.currentTimeMillis())
    )

    private fun AttachmentEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("taskId", taskId)
        put("type", type.name)
        put("uri", uri)
        put("displayName", displayName)
        put("mimeType", mimeType ?: JSONObject.NULL)
        put("sizeBytes", sizeBytes ?: JSONObject.NULL)
        put("createdAt", createdAt)
    }

    private fun JSONObject.toAttachmentEntity() = AttachmentEntity(
        id = getLong("id"),
        taskId = getLong("taskId"),
        type = optString("type").let { runCatching { AttachmentType.valueOf(it) }.getOrDefault(AttachmentType.FILE) },
        uri = getString("uri"),
        displayName = getString("displayName"),
        mimeType = optStringOrNull("mimeType"),
        sizeBytes = optLongOrNull("sizeBytes"),
        createdAt = optLong("createdAt", System.currentTimeMillis())
    )

    private fun TimeSessionEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("taskId", taskId ?: JSONObject.NULL)
        put("mode", mode.name)
        put("phase", phase.name)
        put("status", status.name)
        put("startedAtMillis", startedAtMillis)
        put("endedAtMillis", endedAtMillis ?: JSONObject.NULL)
        put("targetDurationSeconds", targetDurationSeconds ?: JSONObject.NULL)
        put("elapsedSeconds", elapsedSeconds)
        put("notes", notes)
        put("createdAt", createdAt)
    }

    private fun JSONObject.toTimeSessionEntity() = TimeSessionEntity(
        id = getLong("id"),
        taskId = optLongOrNull("taskId"),
        mode = optString("mode").let { runCatching { TimeTrackingMode.valueOf(it) }.getOrDefault(TimeTrackingMode.FOCUS_TIMER) },
        phase = optString("phase").let { runCatching { FocusPhase.valueOf(it) }.getOrDefault(FocusPhase.FOCUS) },
        status = optString("status").let { runCatching { TimeSessionStatus.valueOf(it) }.getOrDefault(TimeSessionStatus.COMPLETED) },
        startedAtMillis = optLong("startedAtMillis", System.currentTimeMillis()),
        endedAtMillis = optLongOrNull("endedAtMillis"),
        targetDurationSeconds = optIntOrNull("targetDurationSeconds"),
        elapsedSeconds = optInt("elapsedSeconds", 0),
        notes = optString("notes", ""),
        createdAt = optLong("createdAt", System.currentTimeMillis())
    )

    private fun TagEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("createdAt", createdAt)
    }

    private fun JSONObject.toTagEntity() = TagEntity(
        id = getLong("id"),
        name = getString("name"),
        createdAt = optLong("createdAt", System.currentTimeMillis())
    )

    private fun TaskTagCrossRef.toJson() = JSONObject().apply {
        put("taskId", taskId)
        put("tagId", tagId)
    }

    private fun JSONObject.toTaskTagCrossRef() = TaskTagCrossRef(
        taskId = getLong("taskId"),
        tagId = getLong("tagId")
    )

    companion object {
        const val BACKUP_VERSION = 1
    }

    private data class ExportSnapshot(
        val areas: List<AreaEntity>,
        val projects: List<ProjectEntity>,
        val headings: List<ProjectHeadingEntity>,
        val tasks: List<TaskEntity>,
        val subtasks: List<SubtaskEntity>,
        val reminders: List<ReminderEntity>,
        val attachments: List<AttachmentEntity>,
        val timeSessions: List<TimeSessionEntity>,
        val tags: List<TagEntity>,
        val taskTags: List<TaskTagCrossRef>
    )
}
