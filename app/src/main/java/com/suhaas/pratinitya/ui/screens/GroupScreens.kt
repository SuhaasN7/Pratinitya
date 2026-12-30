package com.suhaas.pratinitya.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.suhaas.pratinitya.ui.icons.PratinityaIcons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhaas.pratinitya.audio.LocalFeedbackManager
import com.suhaas.pratinitya.audio.SoundCue
import com.suhaas.pratinitya.domain.model.Project
import com.suhaas.pratinitya.domain.model.ScheduleBucket
import com.suhaas.pratinitya.domain.model.Task
import com.suhaas.pratinitya.domain.model.TaskStatus
import com.suhaas.pratinitya.ui.components.AnimatedIconButton
import com.suhaas.pratinitya.ui.components.AreaProjectEditorDialog
import com.suhaas.pratinitya.ui.components.DailySummaryStatsCard
import com.suhaas.pratinitya.ui.components.DragHit
import com.suhaas.pratinitya.ui.components.EntityGlyph
import com.suhaas.pratinitya.ui.components.TaskListSection
import com.suhaas.pratinitya.ui.components.PratinityaMenuItem
import com.suhaas.pratinitya.ui.components.containerVerticalDragToReorder
import com.suhaas.pratinitya.ui.components.containsPoint
import com.suhaas.pratinitya.ui.components.resolvedColor
import com.suhaas.pratinitya.ui.theme.LocalIsEInkTheme
import com.suhaas.pratinitya.ui.theme.PriorityHighColor
import com.suhaas.pratinitya.ui.theme.PratinityaMotion
import com.suhaas.pratinitya.ui.theme.PratinityaAnytimeTeal
import com.suhaas.pratinitya.ui.theme.PratinityaBlue
import com.suhaas.pratinitya.ui.theme.PratinityaLogbookGreen
import com.suhaas.pratinitya.ui.theme.PratinityaSomedayAmber
import kotlinx.coroutines.delay

@Composable
fun SomedayScreen(
    onMenuClick: () -> Unit,
    onOpenTask: (Task) -> Unit,
    onStartTaskFocus: (Task) -> Unit,
    onOpenFocusTimer: () -> Unit,
    viewModel: TaskViewModel = hiltViewModel()
) {
    val tasks by viewModel.somedayTasks.collectAsStateWithLifecycle()
    val areas by viewModel.areas.collectAsStateWithLifecycle()
    val projects by viewModel.activeProjects.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()

    TaskListScreen(
        title = "Someday",
        titleIcon = PratinityaIcons.Archive,
        titleIconTint = PratinityaSomedayAmber,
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
        defaultBucket = ScheduleBucket.SOMEDAY,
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

@Composable
fun LogbookScreen(
    onMenuClick: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenTask: (Task) -> Unit,
    onStartTaskFocus: (Task) -> Unit,
    onOpenFocusTimer: () -> Unit,
    viewModel: TaskViewModel = hiltViewModel()
) {
    val tasks by viewModel.logbookTasks.collectAsStateWithLifecycle()
    val dailyStats by viewModel.dailyFocusStats.collectAsStateWithLifecycle()
    val areas by viewModel.areas.collectAsStateWithLifecycle()
    val activeProjects by viewModel.activeProjects.collectAsStateWithLifecycle()
    val completedProjects by viewModel.completedProjects.collectAsStateWithLifecycle()
    val allTasks by viewModel.tasks.collectAsStateWithLifecycle()

    TaskListScreen(
        title = "Logbook",
        titleIcon = PratinityaIcons.MenuBook,
        titleIconTint = PratinityaLogbookGreen,
        tasks = tasks,
        areas = areas,
        projects = activeProjects,
        allowAdd = false,
        showListWhenEmpty = true,
        onBulkAssignAreaProject = viewModel::bulkAssignAreaProject,
        onBulkSetPriority = viewModel::bulkSetPriority,
        onBulkDelete = viewModel::bulkDeleteTasks,
        headerContent = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DailySummaryStatsCard(
                    stats = dailyStats,
                    modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                )
                if (completedProjects.isNotEmpty()) {
                    Text(
                        text = "Completed Projects",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                    )
                    completedProjects.forEach { project ->
                        val projectTasks = allTasks.filter { it.projectId == project.id }
                        CompletedProjectCard(
                            project = project,
                            taskCount = projectTasks.size,
                            onOpen = { onOpenProject(project.id) },
                            onReopen = { viewModel.toggleProjectComplete(project) }
                        )
                    }
                    if (tasks.isNotEmpty()) {
                        Text(
                            text = "Completed To-Dos",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(top = 6.dp, start = 2.dp)
                        )
                    }
                }
            }
        },
        onMenuClick = onMenuClick,
        onTaskClick = onOpenTask,
        onToggleComplete = viewModel::toggleComplete,
        onDeleteTask = viewModel::deleteTask,
        onSetPriority = viewModel::setPriority,
        onStartTaskFocus = onStartTaskFocus,
        onOpenFocusTimer = onOpenFocusTimer,
        onAddTask = {}
    )
}

@Composable
fun AreaScreen(
    areaId: Long,
    onMenuClick: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenTask: (Task) -> Unit,
    onStartTaskFocus: (Task) -> Unit,
    onOpenFocusTimer: () -> Unit,
    onNavigateInbox: () -> Unit,
    viewModel: TaskViewModel = hiltViewModel()
) {
    val areas by viewModel.areas.collectAsStateWithLifecycle()
    val projects by viewModel.activeProjects.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val allTasks by viewModel.tasks.collectAsStateWithLifecycle()

    val area = areas.find { it.id == areaId }
    val areaProjects = remember(projects, areaId) {
        projects.filter { it.areaId == areaId }
    }
    val directTasks = remember(allTasks, areaId) {
        allTasks.filter { it.areaId == areaId && it.projectId == null }
    }

    var showCreateProjectDialog by remember { mutableStateOf(false) }
    var showEditAreaDialog by remember { mutableStateOf(false) }
    var showDeleteAreaDialog by remember { mutableStateOf(false) }

    TaskListScreen(
        title = area?.title ?: "Area",
        titleIcon = PratinityaIcons.Folder,
        titleEmoji = area?.iconName,
        titleIconTint = area?.resolvedColor() ?: PratinityaAnytimeTeal,
        tasks = directTasks,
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
        allowAdd = area != null,
        defaultBucket = ScheduleBucket.ANYTIME,
        defaultAreaId = area?.id,
        showBelongsToBadge = false,
        showListWhenEmpty = areaProjects.isNotEmpty(),
        collapseCompletedSection = true,
        scopeKey = "area_$areaId",
        onMenuClick = onMenuClick,
        onTaskClick = onOpenTask,
        onToggleComplete = viewModel::toggleComplete,
        onDeleteTask = viewModel::deleteTask,
        onSetPriority = viewModel::setPriority,
        onStartTaskFocus = onStartTaskFocus,
        onOpenFocusTimer = onOpenFocusTimer,
        extraOverflowMenuItems = { dismiss ->
            if (area != null) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                PratinityaMenuItem(
                    text = "Customize Area",
                    icon = PratinityaIcons.Edit,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    onClick = {
                        dismiss()
                        showEditAreaDialog = true
                    }
                )
                PratinityaMenuItem(
                    text = "Delete Area",
                    icon = PratinityaIcons.Delete,
                    iconTint = PriorityHighColor,
                    textColor = PriorityHighColor,
                    onClick = {
                        dismiss()
                        showDeleteAreaDialog = true
                    }
                )
            }
        },
        headerContent = {
            var localProjects by remember { mutableStateOf(areaProjects) }
            var draggedProjectId by remember { mutableStateOf<Long?>(null) }
            var projectDragOffsetY by remember { mutableFloatStateOf(0f) }
            val projectRects = remember { mutableStateMapOf<Long, Rect>() }
            val haptic = LocalHapticFeedback.current
            val feedbackManager = LocalFeedbackManager.current
            val handleZonePx = with(LocalDensity.current) { 52.dp.toPx() }

            LaunchedEffect(areaProjects) {
                if (draggedProjectId == null) {
                    localProjects = areaProjects
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Projects",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    TextButton(
                        onClick = { showCreateProjectDialog = true },
                        enabled = area != null
                    ) {
                        Icon(PratinityaIcons.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Project")
                    }
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .containerVerticalDragToReorder(
                            enabled = localProjects.size > 1,
                            findItemAt = { pos ->
                                val hit = localProjects.firstOrNull { proj ->
                                    projectRects[proj.id]?.containsPoint(pos) == true
                                } ?: return@containerVerticalDragToReorder null
                                val rect = projectRects[hit.id] ?: return@containerVerticalDragToReorder null
                                DragHit(
                                    id = hit.id,
                                    isDirectHandle = pos.x >= rect.right - handleZonePx
                                )
                            },
                            onDragStart = { id, _ ->
                                feedbackManager.playCue(SoundCue.DRAG_PICKUP)
                                draggedProjectId = id
                                projectDragOffsetY = 0f
                            },
                            onDrag = { deltaY, _ ->
                                val activeId = draggedProjectId ?: return@containerVerticalDragToReorder
                                projectDragOffsetY += deltaY
                                val idx = localProjects.indexOfFirst { it.id == activeId }
                                val activeRect = projectRects[activeId] ?: return@containerVerticalDragToReorder
                                val centerY = activeRect.center.y + projectDragOffsetY
                                if (projectDragOffsetY > 0f && idx in 0 until localProjects.lastIndex) {
                                    val nextId = localProjects[idx + 1].id
                                    val nextRect = projectRects[nextId]
                                    if (nextRect != null && centerY > nextRect.center.y) {
                                        val spacing = (nextRect.top - activeRect.bottom).coerceAtLeast(0f)
                                        val mutable = localProjects.toMutableList()
                                        val moved = mutable.removeAt(idx)
                                        mutable.add(idx + 1, moved)
                                        localProjects = mutable
                                        projectDragOffsetY -= (nextRect.height + spacing)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                } else if (projectDragOffsetY < 0f && idx > 0) {
                                    val prevId = localProjects[idx - 1].id
                                    val prevRect = projectRects[prevId]
                                    if (prevRect != null && centerY < prevRect.center.y) {
                                        val shift = (activeRect.top - prevRect.top).coerceAtLeast(prevRect.height)
                                        val mutable = localProjects.toMutableList()
                                        val moved = mutable.removeAt(idx)
                                        mutable.add(idx - 1, moved)
                                        localProjects = mutable
                                        projectDragOffsetY += shift
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            },
                            onDragEnd = {
                                val finalOrder = localProjects
                                draggedProjectId = null
                                projectDragOffsetY = 0f
                                if (finalOrder.map { it.id } != areaProjects.map { it.id }) {
                                    viewModel.reorderProjects(finalOrder)
                                }
                            },
                            onDragCancel = {
                                draggedProjectId = null
                                projectDragOffsetY = 0f
                                localProjects = areaProjects
                            }
                        )
                ) {
                    localProjects.forEach { project ->
                        val projectTasks = allTasks.filter { it.projectId == project.id }
                        val isDraggingProj = draggedProjectId == project.id
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDraggingProj) 20f else 0f)
                                .onGloballyPositioned { coords ->
                                    projectRects[project.id] = coords.boundsInParent()
                                }
                        ) {
                            ProjectSummaryCard(
                                project = project,
                                tasks = projectTasks,
                                showDragHandle = localProjects.size > 1,
                                isDragging = isDraggingProj,
                                onClick = { onOpenProject(project.id) },
                                modifier = Modifier.graphicsLayer {
                                    translationY = if (isDraggingProj) projectDragOffsetY else 0f
                                    scaleX = if (isDraggingProj) 1.02f else 1f
                                    scaleY = if (isDraggingProj) 1.02f else 1f
                                }
                            )
                        }
                    }
                }
                if (directTasks.any { it.status == TaskStatus.OPEN }) {
                    Text(
                        text = "To-Dos",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        },
        onAddTask = { draft ->
            val currentArea = area ?: return@TaskListScreen
            viewModel.addTaskDraft(
                draft.copy(
                    scheduleBucket = if (draft.scheduleBucket == ScheduleBucket.INBOX) ScheduleBucket.ANYTIME else draft.scheduleBucket,
                    areaId = draft.areaId ?: currentArea.id
                )
            )
        }
    )

    if (showCreateProjectDialog && area != null) {
        AreaProjectEditorDialog(
            dialogTitle = "New Project",
            fieldLabel = "Project title",
            confirmLabel = "Create",
            onDismiss = { showCreateProjectDialog = false },
            onConfirm = { title, colorHex, emoji ->
                viewModel.addProject(
                    title = title,
                    areaId = areaId,
                    colorHex = colorHex,
                    iconName = emoji
                )
                showCreateProjectDialog = false
            }
        )
    }

    if (showEditAreaDialog && area != null) {
        AreaProjectEditorDialog(
            dialogTitle = "Customize Area",
            fieldLabel = "Area name",
            initialTitle = area.title,
            initialEmoji = area.iconName,
            showColorPicker = false,
            confirmLabel = "Save",
            onDismiss = { showEditAreaDialog = false },
            onConfirm = { title, _, emoji ->
                viewModel.updateArea(
                    area.copy(
                        title = title,
                        colorHex = null,
                        iconName = emoji,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                showEditAreaDialog = false
            }
        )
    }

    if (showDeleteAreaDialog && area != null) {
        ConfirmDeleteDialog(
            title = "Delete \"${area.title}\"?",
            message = "This area will be permanently removed. Any projects and to-dos inside it will remain unassigned.",
            onDismiss = { showDeleteAreaDialog = false },
            onConfirm = {
                showDeleteAreaDialog = false
                viewModel.deleteArea(area)
                onNavigateInbox()
            }
        )
    }
}

@Composable
fun ProjectScreen(
    projectId: Long,
    onMenuClick: () -> Unit,
    onOpenTask: (Task) -> Unit,
    onStartTaskFocus: (Task) -> Unit,
    onOpenFocusTimer: () -> Unit,
    onNavigateInbox: () -> Unit,
    viewModel: TaskViewModel = hiltViewModel()
) {
    val areas by viewModel.areas.collectAsStateWithLifecycle()
    val allProjects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProjects by viewModel.activeProjects.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val allTasks by viewModel.tasks.collectAsStateWithLifecycle()
    val headingsFlow = remember(projectId) { viewModel.headingsForProject(projectId) }
    val headings by headingsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val project = allProjects.find { it.id == projectId }
    val isProjectCompleted = project?.status == TaskStatus.COMPLETED
    val projectTasks = remember(allTasks, projectId) {
        allTasks.filter { it.projectId == projectId }
    }
    val notesHolder = remember(project?.id) {
        object {
            var currentProject: Project? = project
            var draft: String = project?.notes.orEmpty()
            var lastFlushed: String = project?.notes.orEmpty()
            var isDeleting: Boolean = false
        }
    }
    notesHolder.currentProject = project
    var projectNotes by remember(project?.id) {
        mutableStateOf(project?.notes.orEmpty())
    }
    notesHolder.draft = projectNotes
    var isDeletingProject by remember(project?.id) { mutableStateOf(false) }
    notesHolder.isDeleting = isDeletingProject
    var showCreateHeadingDialog by remember { mutableStateOf(false) }
    var showEditProjectDialog by remember { mutableStateOf(false) }
    var showDeleteProjectDialog by remember { mutableStateOf(false) }

    fun flushProjectNotesIfNeeded() {
        if (notesHolder.isDeleting) return
        val current = notesHolder.currentProject ?: return
        val draft = notesHolder.draft
        if (draft != notesHolder.lastFlushed) {
            notesHolder.lastFlushed = draft
            viewModel.updateProject(current.copy(notes = draft))
        }
    }

    LaunchedEffect(project?.id, projectNotes) {
        if (notesHolder.currentProject == null || projectNotes == notesHolder.lastFlushed) return@LaunchedEffect
        delay(400L)
        flushProjectNotesIfNeeded()
    }

    DisposableEffect(project?.id) {
        val outgoingHolder = notesHolder
        onDispose {
            if (!outgoingHolder.isDeleting) {
                val current = outgoingHolder.currentProject
                val draft = outgoingHolder.draft
                if (current != null && draft != outgoingHolder.lastFlushed) {
                    outgoingHolder.lastFlushed = draft
                    viewModel.updateProject(current.copy(notes = draft))
                }
            }
        }
    }

    val countableProjectTasks = remember(projectTasks) {
        projectTasks.filter { it.status != TaskStatus.CANCELED }
    }
    val totalCount = countableProjectTasks.size
    val completedCount = countableProjectTasks.count { it.isCompleted }
    val progress = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f

    TaskListScreen(
        title = project?.title ?: "Project",
        titleIcon = PratinityaIcons.ViewAgenda,
        titleEmoji = project?.iconName,
        titleIconTint = project?.resolvedColor() ?: PratinityaBlue,
        tasks = projectTasks,
        areas = areas,
        projects = activeProjects,
        tags = tags,
        headingsProvider = viewModel::headingsForProject,
        onCreateArea = { title, cb -> viewModel.addArea(title, onCreated = cb) },
        onCreateProject = { title, areaId, cb -> viewModel.addProject(title, areaId, onCreated = cb) },
        onReorderTasks = viewModel::reorderTasks,
        onMoveTaskToSection = if (headings.isNotEmpty()) {
            { task, targetSectionId, orderedTasksInTarget ->
                val targetHeadingId = when {
                    targetSectionId == "project_${projectId}_ungrouped" -> null
                    targetSectionId.startsWith("project_heading_") ->
                        targetSectionId.removePrefix("project_heading_").toLongOrNull()
                    else -> task.headingId
                }
                viewModel.moveTaskToHeadingAndReorder(
                    task = task,
                    targetHeadingId = targetHeadingId,
                    orderedTasksInTargetSection = orderedTasksInTarget
                )
            }
        } else {
            null
        },
        defaultTopSectionId = "project_${projectId}_ungrouped",
        onBulkMoveToToday = viewModel::bulkMoveToToday,
        onBulkScheduleDate = viewModel::bulkScheduleToDate,
        onBulkMoveToSomeday = viewModel::bulkMoveToSomeday,
        onBulkAssignAreaProject = viewModel::bulkAssignAreaProject,
        onBulkSetPriority = viewModel::bulkSetPriority,
        onBulkDelete = viewModel::bulkDeleteTasks,
        allowAdd = project != null && !isProjectCompleted,
        defaultBucket = ScheduleBucket.ANYTIME,
        defaultAreaId = project?.areaId,
        defaultProjectId = project?.id,
        showBelongsToBadge = false,
        showListWhenEmpty = headings.isNotEmpty(),
        collapseCompletedSection = true,
        scopeKey = "project_$projectId",
        onMenuClick = onMenuClick,
        onTaskClick = onOpenTask,
        onToggleComplete = viewModel::toggleComplete,
        onDeleteTask = viewModel::deleteTask,
        onSetPriority = viewModel::setPriority,
        onStartTaskFocus = onStartTaskFocus,
        onOpenFocusTimer = onOpenFocusTimer,
        extraOverflowMenuItems = { dismiss ->
            if (project != null) {
                val isCompleted = project.status == TaskStatus.COMPLETED
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                PratinityaMenuItem(
                    text = "Customize Project",
                    icon = PratinityaIcons.Edit,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    onClick = {
                        dismiss()
                        showEditProjectDialog = true
                    }
                )
                PratinityaMenuItem(
                    text = if (isCompleted) "Reopen Project" else "Complete Project",
                    icon = PratinityaIcons.CheckCircle,
                    iconTint = PratinityaLogbookGreen,
                    onClick = {
                        dismiss()
                        notesHolder.lastFlushed = projectNotes
                        viewModel.toggleProjectComplete(project.copy(notes = projectNotes))
                    }
                )
                PratinityaMenuItem(
                    text = "Delete Project",
                    icon = PratinityaIcons.Delete,
                    iconTint = PriorityHighColor,
                    textColor = PriorityHighColor,
                    onClick = {
                        dismiss()
                        showDeleteProjectDialog = true
                    }
                )
            }
        },
        headerContent = {
            if (project != null) {
                val isEInk = LocalIsEInkTheme.current
                val doneAccent = if (isEInk) MaterialTheme.colorScheme.primary else PratinityaLogbookGreen
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    AnimatedVisibility(
                        visible = isProjectCompleted,
                        enter = expandVertically(PratinityaMotion.emphasizedTween(220)) + fadeIn(),
                        exit = shrinkVertically(PratinityaMotion.emphasizedTween(160)) + fadeOut()
                    ) {
                        Surface(
                            color = if (isEInk) MaterialTheme.colorScheme.surface else doneAccent.copy(alpha = 0.11f),
                            shape = RoundedCornerShape(14.dp),
                            border = if (isEInk) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Icon(
                                    imageVector = PratinityaIcons.CheckCircle,
                                    contentDescription = null,
                                    tint = doneAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Project completed · archived in Logbook",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        notesHolder.lastFlushed = projectNotes
                                        viewModel.toggleProjectComplete(project.copy(notes = projectNotes))
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                ) {
                                    Text("Reopen", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ProjectProgressRing(progress = progress, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (totalCount == 0) "No to-dos yet" else "$completedCount of $totalCount completed",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isProjectCompleted) {
                            TextButton(onClick = { showCreateHeadingDialog = true }) {
                                Icon(PratinityaIcons.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Heading")
                            }
                        }
                    }
                    OutlinedTextField(
                        value = projectNotes,
                        onValueChange = { projectNotes = it },
                        placeholder = { Text("Project notes...") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        sectionsProvider = { filteredTasks ->
            val ungrouped = filteredTasks.filter { task ->
                task.headingId == null || headings.none { it.id == task.headingId }
            }
            buildList {
                if (ungrouped.isNotEmpty() || headings.isEmpty()) {
                    add(
                        TaskListSection(
                            id = "project_${projectId}_ungrouped",
                            tasks = ungrouped,
                            onReorderSection = viewModel::reorderTasks
                        )
                    )
                }
                headings.forEach { heading ->
                    val headingTasks = filteredTasks.filter { it.headingId == heading.id }
                    add(
                        TaskListSection(
                            id = "project_heading_${heading.id}",
                            tasks = headingTasks,
                            onReorderSection = viewModel::reorderTasks,
                            header = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 14.dp, bottom = 4.dp, start = 4.dp)
                                ) {
                                    Text(
                                        text = heading.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = project?.resolvedColor() ?: PratinityaBlue,
                                        modifier = Modifier.weight(1f)
                                    )
                                    AnimatedIconButton(
                                        onClick = { viewModel.deleteHeading(heading) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = PratinityaIcons.Close,
                                            contentDescription = "Delete heading",
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        )
                    )
                }
            }
        },
        onAddTask = { draft ->
            val currentProject = project ?: return@TaskListScreen
            viewModel.addTaskDraft(
                draft.copy(
                    scheduleBucket = if (draft.scheduleBucket == ScheduleBucket.INBOX) ScheduleBucket.ANYTIME else draft.scheduleBucket,
                    areaId = draft.areaId ?: currentProject.areaId,
                    projectId = draft.projectId ?: currentProject.id
                )
            )
        }
    )

    if (showCreateHeadingDialog && project != null) {
        CreateNamedEntityDialog(
            dialogTitle = "New Heading",
            fieldLabel = "Heading title",
            onDismiss = { showCreateHeadingDialog = false },
            onConfirm = { title ->
                viewModel.addHeading(projectId = projectId, title = title)
                showCreateHeadingDialog = false
            }
        )
    }

    if (showEditProjectDialog && project != null) {
        AreaProjectEditorDialog(
            dialogTitle = "Customize Project",
            fieldLabel = "Project title",
            initialTitle = project.title,
            initialColorHex = project.colorHex,
            initialEmoji = project.iconName,
            confirmLabel = "Save",
            onDismiss = { showEditProjectDialog = false },
            onConfirm = { title, colorHex, emoji ->
                viewModel.updateProject(
                    project.copy(
                        title = title,
                        colorHex = colorHex,
                        iconName = emoji,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                showEditProjectDialog = false
            }
        )
    }

    if (showDeleteProjectDialog && project != null) {
        ConfirmDeleteDialog(
            title = "Delete \"${project.title}\"?",
            message = "This project and its headings will be permanently removed. Its to-dos will remain available without a project.",
            onDismiss = { showDeleteProjectDialog = false },
            onConfirm = {
                showDeleteProjectDialog = false
                isDeletingProject = true
                viewModel.deleteProject(project)
                onNavigateInbox()
            }
        )
    }
}

@Composable
private fun CompletedProjectCard(
    project: Project,
    taskCount: Int,
    onOpen: () -> Unit,
    onReopen: () -> Unit
) {
    val isEInk = LocalIsEInkTheme.current
    val accent = if (isEInk) MaterialTheme.colorScheme.primary else PratinityaLogbookGreen
    val reopenTint = if (isEInk) MaterialTheme.colorScheme.primary else PratinityaBlue

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        shadowElevation = if (isEInk) 0.dp else 1.5.dp,
        border = if (isEInk) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = PratinityaIcons.CheckCircle,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (!project.iconName.isNullOrBlank()) "${project.iconName} ${project.title}" else project.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    textDecoration = TextDecoration.LineThrough,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (taskCount > 0) {
                    Text(
                        text = "$taskCount ${if (taskCount == 1) "to-do" else "to-dos"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(reopenTint.copy(alpha = 0.11f))
                    .clickable(onClick = onReopen)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = PratinityaIcons.Restore,
                    contentDescription = "Reopen project",
                    tint = reopenTint,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Reopen",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = reopenTint
                )
            }
        }
    }
}

@Composable
private fun ProjectSummaryCard(
    project: Project,
    tasks: List<Task>,
    showDragHandle: Boolean = false,
    isDragging: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val countable = tasks.filter { it.status != TaskStatus.CANCELED }
    val total = countable.size
    val completed = countable.count { it.isCompleted }
    val progress = if (total > 0) completed.toFloat() / total.toFloat() else 0f
    val accent = project.resolvedColor()

    Surface(
        color = if (isDragging) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (!project.iconName.isNullOrBlank()) {
                EntityGlyph(
                    emoji = project.iconName,
                    fallbackIcon = PratinityaIcons.ViewAgenda,
                    tint = accent,
                    size = 16.dp,
                    badgeSize = 26.dp
                )
            } else {
                ProjectProgressRing(progress = progress, accentColor = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = project.title,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$completed/$total",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            if (showDragHandle) {
                Spacer(Modifier.width(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = PratinityaIcons.DragHandle,
                        contentDescription = "Reorder project",
                        tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ProjectProgressRing(
    progress: Float,
    accentColor: Color = PratinityaBlue,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = PratinityaMotion.emphasizedTween(300),
        label = "projectProgress"
    )
    val trackColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
    val fillColor = accentColor

    Canvas(modifier = modifier) {
        val stroke = 2.5.dp.toPx()
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        if (animatedProgress > 0f) {
            drawArc(
                color = fillColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
fun CreateNamedEntityDialog(
    dialogTitle: String,
    fieldLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(fieldLabel) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name) },
                enabled = name.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = PriorityHighColor)
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
