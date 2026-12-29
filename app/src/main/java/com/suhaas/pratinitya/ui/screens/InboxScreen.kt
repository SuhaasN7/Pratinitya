package com.suhaas.pratinitya.ui.screens

import com.suhaas.pratinitya.ui.icons.PratinityaIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhaas.pratinitya.domain.model.ScheduleBucket
import com.suhaas.pratinitya.domain.model.Task
import com.suhaas.pratinitya.ui.theme.PratinityaBlue

@Composable
fun InboxScreen(
    onMenuClick: () -> Unit,
    onOpenTask: (Task) -> Unit,
    onStartTaskFocus: (Task) -> Unit,
    onOpenFocusTimer: () -> Unit,
    viewModel: TaskViewModel = hiltViewModel()
) {
    val tasks by viewModel.inboxTasks.collectAsStateWithLifecycle()
    val areas by viewModel.areas.collectAsStateWithLifecycle()
    val projects by viewModel.activeProjects.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()

    TaskListScreen(
        title = "Inbox",
        titleIcon = PratinityaIcons.Inbox,
        titleIconTint = PratinityaBlue,
        tasks = tasks,
        areas = areas,
        projects = projects,
        tags = tags,
        headingsProvider = viewModel::headingsForProject,
        onCreateArea = { title, cb -> viewModel.addArea(title, onCreated = cb) },
        onCreateProject = { title, areaId, cb -> viewModel.addProject(title, areaId, onCreated = cb) },
        onReorderTasks = viewModel::reorderTasks,
        onBulkMoveToToday = viewModel::bulkMoveToToday,
        onBulkScheduleDate = viewModel::bulkScheduleToDate,
        onBulkMoveToSomeday = viewModel::bulkMoveToSomeday,
        onBulkAssignAreaProject = viewModel::bulkAssignAreaProject,
        onBulkSetPriority = viewModel::bulkSetPriority,
        onBulkDelete = viewModel::bulkDeleteTasks,
        defaultBucket = ScheduleBucket.INBOX,
        onMenuClick = onMenuClick,
        onTaskClick = onOpenTask,
        onToggleComplete = viewModel::toggleComplete,
        onDeleteTask = viewModel::deleteTask,
        onSetPriority = viewModel::setPriority,
        onStartTaskFocus = onStartTaskFocus,
        onOpenFocusTimer = onOpenFocusTimer,
        onAddTask = viewModel::addTaskDraft
    )
}
