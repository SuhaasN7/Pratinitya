package com.suhaas.pratinitya.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.suhaas.pratinitya.audio.LocalFeedbackManager
import com.suhaas.pratinitya.audio.SoundCue
import com.suhaas.pratinitya.ui.icons.PratinityaIcons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.suhaas.pratinitya.domain.model.Area
import com.suhaas.pratinitya.domain.model.NewTaskDraft
import com.suhaas.pratinitya.domain.model.Priority
import com.suhaas.pratinitya.domain.model.Project
import com.suhaas.pratinitya.domain.model.ProjectHeading
import com.suhaas.pratinitya.domain.model.ScheduleBucket
import com.suhaas.pratinitya.domain.model.Tag
import com.suhaas.pratinitya.domain.model.Task
import com.suhaas.pratinitya.domain.model.TaskStatus
import com.suhaas.pratinitya.ui.components.AddTaskComposerOverlay
import com.suhaas.pratinitya.ui.components.AnimatedIconButton
import com.suhaas.pratinitya.ui.components.ComposerStage
import com.suhaas.pratinitya.ui.components.DragHit
import com.suhaas.pratinitya.ui.components.EntityGlyph
import com.suhaas.pratinitya.ui.components.PriorityFilterMenu
import com.suhaas.pratinitya.ui.components.PriorityMenu
import com.suhaas.pratinitya.ui.components.RollingCountContent
import com.suhaas.pratinitya.ui.components.SwipeableTaskRow
import com.suhaas.pratinitya.ui.components.TaskDatePickerDialog
import com.suhaas.pratinitya.ui.components.TaskListSection
import com.suhaas.pratinitya.ui.components.PratinityaDropdownMenu
import com.suhaas.pratinitya.ui.components.PratinityaMenuItem
import com.suhaas.pratinitya.ui.components.containerVerticalDragToReorder
import com.suhaas.pratinitya.ui.components.displayColor
import com.suhaas.pratinitya.ui.components.flagIcon
import com.suhaas.pratinitya.ui.components.lazyColumnScrollbar
import com.suhaas.pratinitya.ui.components.pressScale
import com.suhaas.pratinitya.ui.components.resolvedColor
import com.suhaas.pratinitya.ui.theme.LocalAppPreferences
import com.suhaas.pratinitya.ui.theme.LocalIsEInkTheme
import com.suhaas.pratinitya.ui.theme.PriorityHighColor
import com.suhaas.pratinitya.ui.theme.PriorityMediumColor
import com.suhaas.pratinitya.ui.theme.PratinityaMotion
import com.suhaas.pratinitya.ui.theme.PratinityaBlue
import com.suhaas.pratinitya.ui.theme.FocusTimerCoral
import com.suhaas.pratinitya.ui.theme.PratinityaSomedayAmber
import com.suhaas.pratinitya.ui.theme.PratinityaTodayYellow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

val LocalSnackbarHostState = compositionLocalOf<SnackbarHostState?> { null }
val LocalOpenSearch = staticCompositionLocalOf<() -> Unit> { {} }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
    title: String,
    tasks: List<Task>,
    onMenuClick: () -> Unit,
    onTaskClick: (Task) -> Unit,
    onToggleComplete: (Task) -> Unit,
    onDeleteTask: (Task) -> Unit,
    onSetPriority: (Task, Priority) -> Unit,
    onStartTaskFocus: (Task) -> Unit,
    onOpenFocusTimer: () -> Unit,
    onAddTask: (NewTaskDraft) -> Unit,
    titleIcon: ImageVector? = null,
    titleEmoji: String? = null,
    titleIconTint: Color = MaterialTheme.colorScheme.primary,
    defaultBucket: ScheduleBucket = ScheduleBucket.INBOX,
    defaultScheduledEpochDay: Long? = null,
    defaultScheduledTimeMinutes: Int? = null,
    defaultEndTimeMinutes: Int? = null,
    defaultAreaId: Long? = null,
    defaultProjectId: Long? = null,
    areas: List<Area> = emptyList(),
    projects: List<Project> = emptyList(),
    tags: List<Tag> = emptyList(),
    headingsProvider: (Long) -> Flow<List<ProjectHeading>> = { flowOf(emptyList()) },
    onCreateArea: (String, (Long) -> Unit) -> Unit = { _, _ -> },
    onCreateProject: (String, Long?, (Long) -> Unit) -> Unit = { _, _, _ -> },
    onReorderTasks: ((List<Task>) -> Unit)? = null,
    onMoveTaskToSection: ((Task, String, List<Task>) -> Unit)? = null,
    defaultTopSectionId: String? = null,
    onBulkMoveToToday: ((List<Task>) -> Unit)? = null,
    onBulkScheduleDate: ((List<Task>, Long) -> Unit)? = null,
    onBulkMoveToSomeday: ((List<Task>) -> Unit)? = null,
    onBulkAssignAreaProject: ((List<Task>, Long?, Long?) -> Unit)? = null,
    onBulkSetPriority: ((List<Task>, Priority) -> Unit)? = null,
    onBulkDelete: ((List<Task>) -> Unit)? = null,
    showBelongsToBadge: Boolean = true,
    allowAdd: Boolean = true,
    allowSelection: Boolean = true,
    allowPriorityFilter: Boolean = true,
    showListWhenEmpty: Boolean = false,
    collapseCompletedSection: Boolean = false,
    scopeKey: Any = title,
    externalQuickAddNonce: Long? = null,
    onConsumeExternalQuickAdd: () -> Unit = {},
    onComposerDismissed: () -> Unit = {},
    canReorderPair: (Task, Task) -> Boolean = { a, b -> a.isCompleted == b.isCompleted },
    topBarExtraAction: @Composable () -> Unit = {},
    extraOverflowMenuItems: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit = {},
    headerContent: @Composable () -> Unit = {},
    bodyContentOverride: (@Composable (defaultBody: @Composable () -> Unit) -> Unit)? = null,
    sectionsProvider: ((filteredTasks: List<Task>) -> List<TaskListSection>)? = null,
    customListContent: (LazyListScope.(filteredTasks: List<Task>) -> Unit)? = null
) {
    var composerStage by remember(scopeKey) { mutableStateOf(ComposerStage.FAB) }
    var selectedPriorityFilter by remember(scopeKey) { mutableStateOf<Priority?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var pendingDeleteTask by remember { mutableStateOf<Task?>(null) }
    var isSelectionMode by remember(scopeKey) { mutableStateOf(false) }
    var selectedTaskIds by remember(scopeKey) { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkAssignDialog by remember { mutableStateOf(false) }
    var showBulkPriorityMenu by remember { mutableStateOf(false) }
    var showBulkScheduleMenu by remember { mutableStateOf(false) }
    var showBulkDatePicker by remember { mutableStateOf(false) }
    var pendingBulkDeleteTasks by remember { mutableStateOf<List<Task>?>(null) }
    var isCompletedSectionExpanded by remember(scopeKey) { mutableStateOf(false) }
    val appPrefs = LocalAppPreferences.current
    val openSearch = LocalOpenSearch.current
    val feedbackManager = LocalFeedbackManager.current

    val hasBulkSchedule = onBulkMoveToToday != null || onBulkScheduleDate != null || onBulkMoveToSomeday != null
    val hasBulkActions = allowSelection && (
        hasBulkSchedule ||
            onBulkAssignAreaProject != null ||
            onBulkSetPriority != null ||
            onBulkDelete != null
        )

    val requestDeleteTask: (Task) -> Unit = { task ->
        if (appPrefs.confirmBeforeDelete) {
            pendingDeleteTask = task
        } else {
            onDeleteTask(task)
        }
    }

    val displayedTasks = remember(tasks, selectedPriorityFilter) {
        if (selectedPriorityFilter == null) {
            tasks
        } else {
            tasks.filter { it.priority == selectedPriorityFilter }
        }
    }

    val activeDisplayedTasks = remember(displayedTasks, collapseCompletedSection) {
        if (collapseCompletedSection) {
            displayedTasks.filter { it.status == TaskStatus.OPEN }
        } else {
            displayedTasks
        }
    }

    val completedDisplayedTasks = remember(displayedTasks, collapseCompletedSection) {
        if (collapseCompletedSection) {
            displayedTasks
                .filter { it.status != TaskStatus.OPEN }
                .sortedByDescending { it.completedAt ?: it.updatedAt }
        } else {
            emptyList()
        }
    }

    val selectableTasks = if (collapseCompletedSection && !isCompletedSectionExpanded) {
        activeDisplayedTasks
    } else {
        displayedTasks
    }

    LaunchedEffect(selectableTasks, isSelectionMode) {
        if (isSelectionMode) {
            val validIds = selectableTasks.mapTo(mutableSetOf()) { it.id }
            val pruned = selectedTaskIds.intersect(validIds)
            if (pruned.size != selectedTaskIds.size) {
                selectedTaskIds = pruned
            }
            if (selectableTasks.isEmpty()) {
                isSelectionMode = false
                selectedTaskIds = emptySet()
            }
        }
    }

    val selectedTasks = remember(selectableTasks, selectedTaskIds) {
        selectableTasks.filter { it.id in selectedTaskIds }
    }

    fun exitSelectionMode() {
        isSelectionMode = false
        selectedTaskIds = emptySet()
        showBulkPriorityMenu = false
        showBulkScheduleMenu = false
        showBulkDatePicker = false
        showBulkAssignDialog = false
    }

    BackHandler(enabled = isSelectionMode) {
        exitSelectionMode()
    }

    LaunchedEffect(externalQuickAddNonce) {
        if (externalQuickAddNonce != null && allowAdd) {
            exitSelectionMode()
            composerStage = ComposerStage.MINI
            onConsumeExternalQuickAdd()
        }
    }

    val backgroundScale by animateFloatAsState(
        targetValue = if (composerStage == ComposerStage.FAB) 1f else 0.96f,
        animationSpec = PratinityaMotion.emphasizedTween(340),
        label = "composerBgScale"
    )

    val snackbarHostState = LocalSnackbarHostState.current

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = backgroundScale
                    scaleY = backgroundScale
                },
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                if (snackbarHostState != null) {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (allowAdd) 72.dp else 0.dp)
                    )
                }
            },
            topBar = {
                AnimatedContent(
                    targetState = isSelectionMode,
                    transitionSpec = {
                        fadeIn(PratinityaMotion.emphasizedTween(180))
                            .togetherWith(fadeOut(PratinityaMotion.emphasizedTween(140)))
                    },
                    label = "topBarSelectionMode"
                ) { selecting ->
                    if (selecting) {
                        val allSelected = selectableTasks.isNotEmpty() && selectedTaskIds.size == selectableTasks.size
                        TopAppBar(
                            title = {
                                Text(
                                    text = if (selectedTaskIds.isEmpty()) "Select tasks" else "${selectedTaskIds.size} selected",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            navigationIcon = {
                                AnimatedIconButton(onClick = { exitSelectionMode() }) {
                                    Icon(
                                        imageVector = PratinityaIcons.Close,
                                        contentDescription = "Exit selection"
                                    )
                                }
                            },
                            actions = {
                                TextButton(
                                    onClick = {
                                        feedbackManager.performLightTickHaptic()
                                        selectedTaskIds = if (allSelected) {
                                            emptySet()
                                        } else {
                                            selectableTasks.mapTo(mutableSetOf()) { it.id }
                                        }
                                    }
                                ) {
                                    Text(
                                        text = if (allSelected) "None" else "All",
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                titleContentColor = MaterialTheme.colorScheme.onBackground,
                                navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                            )
                        )
                    } else {
                        TopAppBar(
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!titleEmoji.isNullOrBlank()) {
                                        Text(
                                            text = titleEmoji,
                                            fontSize = 20.sp,
                                            modifier = Modifier.padding(end = 10.dp)
                                        )
                                    } else if (titleIcon != null) {
                                        Icon(
                                            imageVector = titleIcon,
                                            contentDescription = null,
                                            tint = titleIconTint,
                                            modifier = Modifier
                                                .padding(end = 10.dp)
                                                .size(22.dp)
                                        )
                                    }
                                    AnimatedContent(
                                        targetState = title,
                                        transitionSpec = {
                                            fadeIn(PratinityaMotion.emphasizedTween(220))
                                                .togetherWith(fadeOut(PratinityaMotion.emphasizedTween(150)))
                                        },
                                        modifier = Modifier.weight(1f, fill = false),
                                        label = "topBarTitle"
                                    ) { screenTitle ->
                                        Text(
                                            text = screenTitle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            navigationIcon = {
                                AnimatedIconButton(onClick = onMenuClick) {
                                    Icon(
                                        imageVector = PratinityaIcons.Menu,
                                        contentDescription = "Open menu"
                                    )
                                }
                            },
                            actions = {
                                topBarExtraAction()
                                Box {
                                    AnimatedIconButton(onClick = { showOverflowMenu = true }) {
                                        Box {
                                            Icon(
                                                imageVector = PratinityaIcons.MoreHoriz,
                                                contentDescription = "More options",
                                                tint = if (selectedPriorityFilter != null) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            androidx.compose.animation.AnimatedVisibility(
                                                visible = selectedPriorityFilter != null,
                                                enter = scaleIn(PratinityaMotion.BouncySpringFloat) + fadeIn(),
                                                exit = scaleOut() + fadeOut(),
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(7.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(CircleShape)
                                                        .background(
                                                            selectedPriorityFilter?.displayColor()
                                                                ?: MaterialTheme.colorScheme.primary
                                                        )
                                                )
                                            }
                                        }
                                    }

                                    val isEInkMenu = LocalIsEInkTheme.current
                                    PratinityaDropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false }
                                    ) {
                                        if (hasBulkActions && selectableTasks.isNotEmpty()) {
                                            PratinityaMenuItem(
                                                text = "Select Tasks",
                                                icon = PratinityaIcons.SelectMultiple,
                                                iconTint = if (isEInkMenu) MaterialTheme.colorScheme.primary else PratinityaBlue,
                                                onClick = {
                                                    showOverflowMenu = false
                                                    feedbackManager.performLightTickHaptic()
                                                    isSelectionMode = true
                                                    selectedTaskIds = emptySet()
                                                }
                                            )
                                        }
                                        PratinityaMenuItem(
                                            text = "Focus Timer",
                                            icon = PratinityaIcons.Timer,
                                            iconTint = if (isEInkMenu) MaterialTheme.colorScheme.primary else FocusTimerCoral,
                                            onClick = {
                                                showOverflowMenu = false
                                                onOpenFocusTimer()
                                            }
                                        )
                                        if (allowPriorityFilter) {
                                            PratinityaMenuItem(
                                                text = selectedPriorityFilter?.let { "Priority: ${it.label}" } ?: "Filter by Priority",
                                                icon = selectedPriorityFilter?.flagIcon() ?: PratinityaIcons.FilterList,
                                                iconTint = when {
                                                    selectedPriorityFilter != null -> selectedPriorityFilter!!.displayColor()
                                                    isEInkMenu -> MaterialTheme.colorScheme.primary
                                                    else -> PriorityMediumColor
                                                },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    showFilterMenu = true
                                                }
                                            )
                                        }
                                        extraOverflowMenuItems { showOverflowMenu = false }
                                    }

                                    if (allowPriorityFilter) {
                                        PriorityFilterMenu(
                                            expanded = showFilterMenu,
                                            selectedPriority = selectedPriorityFilter,
                                            onSelectPriority = { priority ->
                                                selectedPriorityFilter = priority
                                                showFilterMenu = false
                                            },
                                            onDismiss = { showFilterMenu = false }
                                        )
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                titleContentColor = MaterialTheme.colorScheme.onBackground,
                                navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                            )
                        )
                    }
                }
            }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(vertical = 4.dp)
        ) {
            AnimatedVisibility(
                visible = selectedPriorityFilter != null,
                enter = expandVertically(PratinityaMotion.emphasizedTween()) +
                    fadeIn(PratinityaMotion.emphasizedTween()),
                exit = shrinkVertically(PratinityaMotion.emphasizedTween(PratinityaMotion.DurationFast)) +
                    fadeOut(PratinityaMotion.emphasizedTween(PratinityaMotion.DurationFast)),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                val activePriority = selectedPriorityFilter
                if (activePriority != null) {
                    ActiveFilterChipBar(
                        priority = activePriority,
                        onClear = { selectedPriorityFilter = null }
                    )
                }
            }

            LaunchedEffect(allowSelection) {
                if (!allowSelection && isSelectionMode) {
                    isSelectionMode = false
                    selectedTaskIds = emptySet()
                }
            }
            LaunchedEffect(allowPriorityFilter) {
                if (!allowPriorityFilter && selectedPriorityFilter != null) {
                    selectedPriorityFilter = null
                    showFilterMenu = false
                }
            }

            val defaultBody: @Composable () -> Unit = {
                val showEmptyState = displayedTasks.isEmpty() && !showListWhenEmpty
                AnimatedContent(
                    targetState = showEmptyState,
                    transitionSpec = {
                        fadeIn(PratinityaMotion.emphasizedTween(240))
                            .togetherWith(fadeOut(PratinityaMotion.emphasizedTween(160)))
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "taskListOrEmpty"
                ) { isEmpty ->
                    if (isEmpty) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val viewportMinHeight = maxHeight
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .heightIn(min = viewportMinHeight)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    headerContent()
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                ) {
                                    EmptyTaskState(
                                        filteredPriority = selectedPriorityFilter,
                                        onClearFilter = { selectedPriorityFilter = null }
                                    )
                                }
                            }
                        }
                    } else {
                        val sections = sectionsProvider?.invoke(activeDisplayedTasks)
                            ?: remember(activeDisplayedTasks, onReorderTasks) {
                                listOf(
                                    TaskListSection(
                                        id = "default",
                                        tasks = activeDisplayedTasks,
                                        onReorderSection = onReorderTasks
                                    )
                                )
                            }
                        val lazyListState = rememberLazyListState()
                        var dragOverrideSection by remember {
                            mutableStateOf<Pair<String, List<Task>>?>(null)
                        }
                        var dragFlatRows by remember {
                            mutableStateOf<List<FlatStreamRow>?>(null)
                        }
                        var draggedTaskId by remember { mutableStateOf<Long?>(null) }
                        var draggedSectionId by remember { mutableStateOf<String?>(null) }
                        var dragOffsetY by remember { mutableFloatStateOf(0f) }
                        val haptic = LocalHapticFeedback.current

                        val canMoveAcrossSections = onMoveTaskToSection != null &&
                            (sections.size > 1 || (defaultTopSectionId != null && sections.any { it.id != defaultTopSectionId }))
                        val liveFlatRows = if (canMoveAcrossSections) {
                            buildList<FlatStreamRow> {
                                sections.forEach { sec ->
                                    sec.header?.let { add(FlatStreamRow.Header(sec.id, it)) }
                                    sec.tasks.forEach { add(FlatStreamRow.TaskRow(it)) }
                                }
                            }
                        } else {
                            emptyList()
                        }

                        // Hold the dropped flat-stream order briefly until Room emits the matching order
                        // so the card settles straight into its new spot with zero snap-back blink.
                        LaunchedEffect(liveFlatRows, draggedTaskId, dragFlatRows) {
                            val pending = dragFlatRows
                            if (draggedTaskId == null && pending != null) {
                                if (liveFlatRows.map { it.key } == pending.map { it.key }) {
                                    dragFlatRows = null
                                } else {
                                    kotlinx.coroutines.delay(240L)
                                    if (draggedTaskId == null) {
                                        dragFlatRows = null
                                    }
                                }
                            }
                        }

                        // Same zero-blink hold for intra-section drops (Inbox, Today, Someday, Area, Tag)
                        LaunchedEffect(sections, draggedTaskId, dragOverrideSection) {
                            val pending = dragOverrideSection
                            if (draggedTaskId == null && pending != null) {
                                val matchingSection = sections.firstOrNull { it.id == pending.first }
                                if (matchingSection == null ||
                                    matchingSection.tasks.map { it.id } == pending.second.map { it.id }
                                ) {
                                    dragOverrideSection = null
                                } else {
                                    kotlinx.coroutines.delay(240L)
                                    if (draggedTaskId == null) {
                                        dragOverrideSection = null
                                    }
                                }
                            }
                        }

                        val hasAnyReorderableSection = remember(
                            sections,
                            customListContent,
                            isSelectionMode,
                            selectedPriorityFilter,
                            canMoveAcrossSections
                        ) {
                            !isSelectionMode &&
                                selectedPriorityFilter == null &&
                                customListContent == null &&
                                (
                                    (canMoveAcrossSections && sections.any { it.tasks.isNotEmpty() }) ||
                                        sections.any { it.onReorderSection != null && it.tasks.size > 1 }
                                    )
                        }

                        val dragContainerModifier = Modifier.containerVerticalDragToReorder(
                            enabled = hasAnyReorderableSection,
                            findItemAt = { downPos ->
                                val adjustedY = downPos.y - lazyListState.layoutInfo.beforeContentPadding
                                val hitInfo = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                    adjustedY >= info.offset && adjustedY <= info.offset + info.size
                                } ?: return@containerVerticalDragToReorder null
                                val taskId = hitInfo.key as? Long ?: return@containerVerticalDragToReorder null
                                val owning = sections.firstOrNull { sec ->
                                    sec.tasks.any { it.id == taskId } &&
                                        (canMoveAcrossSections || (sec.onReorderSection != null && sec.tasks.size > 1))
                                } ?: return@containerVerticalDragToReorder null
                                DragHit(id = taskId, isDirectHandle = false)
                            },
                            onDragStart = { taskId, _ ->
                                val owning = sections.firstOrNull { sec ->
                                    sec.tasks.any { it.id == taskId }
                                }
                                if (owning != null) {
                                    feedbackManager.playCue(SoundCue.DRAG_PICKUP)
                                    draggedTaskId = taskId
                                    draggedSectionId = owning.id
                                    if (canMoveAcrossSections) {
                                        dragFlatRows = liveFlatRows
                                    } else {
                                        dragOverrideSection = owning.id to owning.tasks
                                    }
                                    dragOffsetY = 0f
                                }
                            },
                            onDrag = { deltaY, _ ->
                                val activeId = draggedTaskId ?: return@containerVerticalDragToReorder
                                dragOffsetY += deltaY

                                val visible = lazyListState.layoutInfo.visibleItemsInfo
                                val draggedInfo = visible.firstOrNull { it.key == activeId }
                                    ?: return@containerVerticalDragToReorder
                                val draggedCenterY = draggedInfo.offset + draggedInfo.size / 2f + dragOffsetY

                                if (canMoveAcrossSections) {
                                    val currentRows = dragFlatRows ?: return@containerVerticalDragToReorder
                                    val curIdx = currentRows.indexOfFirst {
                                        (it as? FlatStreamRow.TaskRow)?.task?.id == activeId
                                    }
                                    if (curIdx < 0) return@containerVerticalDragToReorder

                                    if (dragOffsetY > 0f && curIdx < currentRows.lastIndex) {
                                        val nextRow = currentRows[curIdx + 1]
                                        val nextInfo = visible.firstOrNull { it.key == nextRow.key }
                                        if (nextInfo != null &&
                                            draggedCenterY > nextInfo.offset + nextInfo.size / 2f
                                        ) {
                                            val spacing = (nextInfo.offset - (draggedInfo.offset + draggedInfo.size)).coerceAtLeast(0)
                                            val mutable = currentRows.toMutableList()
                                            val moved = mutable.removeAt(curIdx)
                                            mutable.add(curIdx + 1, moved)
                                            dragFlatRows = mutable
                                            dragOffsetY -= (nextInfo.size + spacing).toFloat()
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    } else if (dragOffsetY < 0f && curIdx > 0 &&
                                        !(defaultTopSectionId == null && curIdx == 1 && currentRows[0] is FlatStreamRow.Header)
                                    ) {
                                        val prevRow = currentRows[curIdx - 1]
                                        val prevInfo = visible.firstOrNull { it.key == prevRow.key }
                                        if (prevInfo != null &&
                                            draggedCenterY < prevInfo.offset + prevInfo.size / 2f
                                        ) {
                                            val spacing = (draggedInfo.offset - (prevInfo.offset + prevInfo.size)).coerceAtLeast(0)
                                            val mutable = currentRows.toMutableList()
                                            val moved = mutable.removeAt(curIdx)
                                            mutable.add(curIdx - 1, moved)
                                            dragFlatRows = mutable
                                            dragOffsetY += (prevInfo.size + spacing).toFloat()
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                    return@containerVerticalDragToReorder
                                }

                                val secId = draggedSectionId ?: return@containerVerticalDragToReorder
                                val currentList = dragOverrideSection
                                    ?.takeIf { it.first == secId }
                                    ?.second
                                    ?: return@containerVerticalDragToReorder
                                val curIdx = currentList.indexOfFirst { it.id == activeId }
                                if (curIdx < 0) return@containerVerticalDragToReorder
                                val activeTask = currentList[curIdx]

                                if (dragOffsetY > 0f && curIdx < currentList.lastIndex) {
                                    val nextTask = currentList[curIdx + 1]
                                    val nextInfo = visible.firstOrNull { it.key == nextTask.id }
                                    if (nextInfo != null &&
                                        canReorderPair(activeTask, nextTask) &&
                                        draggedCenterY > nextInfo.offset + nextInfo.size / 2f
                                    ) {
                                        val spacing = (nextInfo.offset - (draggedInfo.offset + draggedInfo.size)).coerceAtLeast(0)
                                        val mutable = currentList.toMutableList()
                                        val moved = mutable.removeAt(curIdx)
                                        mutable.add(curIdx + 1, moved)
                                        dragOverrideSection = secId to mutable
                                        dragOffsetY -= (nextInfo.size + spacing).toFloat()
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                } else if (dragOffsetY < 0f && curIdx > 0) {
                                    val prevTask = currentList[curIdx - 1]
                                    val prevInfo = visible.firstOrNull { it.key == prevTask.id }
                                    if (prevInfo != null &&
                                        canReorderPair(activeTask, prevTask) &&
                                        draggedCenterY < prevInfo.offset + prevInfo.size / 2f
                                    ) {
                                        val shift = (draggedInfo.offset - prevInfo.offset).coerceAtLeast(prevInfo.size)
                                        val mutable = currentList.toMutableList()
                                        val moved = mutable.removeAt(curIdx)
                                        mutable.add(curIdx - 1, moved)
                                        dragOverrideSection = secId to mutable
                                        dragOffsetY += shift.toFloat()
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            },
                            onDragEnd = {
                                val activeId = draggedTaskId
                                val secId = draggedSectionId
                                val finalFlat = dragFlatRows
                                val finalOrder = dragOverrideSection?.takeIf { it.first == secId }?.second
                                val sec = secId?.let { id -> sections.firstOrNull { it.id == id } }
                                draggedTaskId = null
                                draggedSectionId = null
                                dragOffsetY = 0f

                                if (canMoveAcrossSections && finalFlat != null && activeId != null) {
                                    dragOverrideSection = null
                                    val orderChanged = finalFlat.map { it.key } != liveFlatRows.map { it.key }
                                    if (!orderChanged) {
                                        dragFlatRows = null
                                    } else {
                                        val grouped = linkedMapOf<String, MutableList<Task>>()
                                        var currentSec = defaultTopSectionId ?: sections.firstOrNull()?.id.orEmpty()
                                        var targetSecForActive = currentSec
                                        var activeTaskObj: Task? = null
                                        finalFlat.forEach { row ->
                                            when (row) {
                                                is FlatStreamRow.Header -> currentSec = row.sectionId
                                                is FlatStreamRow.TaskRow -> {
                                                    grouped.getOrPut(currentSec) { mutableListOf() }.add(row.task)
                                                    if (row.task.id == activeId) {
                                                        targetSecForActive = currentSec
                                                        activeTaskObj = row.task
                                                    }
                                                }
                                            }
                                        }
                                        val movedTask = activeTaskObj
                                        val targetTasks = grouped[targetSecForActive].orEmpty()
                                        if (movedTask != null && targetTasks.isNotEmpty()) {
                                            onMoveTaskToSection(movedTask, targetSecForActive, targetTasks)
                                        } else {
                                            dragFlatRows = null
                                        }
                                    }
                                } else {
                                    dragFlatRows = null
                                    if (sec != null && finalOrder != null && finalOrder.map { it.id } != sec.tasks.map { it.id }) {
                                        sec.onReorderSection?.invoke(finalOrder)
                                    } else {
                                        dragOverrideSection = null
                                    }
                                }
                            },
                            onDragCancel = {
                                draggedTaskId = null
                                draggedSectionId = null
                                dragOverrideSection = null
                                dragFlatRows = null
                                dragOffsetY = 0f
                            }
                        )

                        LazyColumn(
                            state = lazyListState,
                            userScrollEnabled = draggedTaskId == null,
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(if (appPrefs.compactTaskRows) 4.dp else 6.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .lazyColumnScrollbar(lazyListState, alwaysVisibleWhenScrollable = false)
                                .then(dragContainerModifier)
                        ) {
                            item(key = "screen_header", contentType = "screen_header") {
                                headerContent()
                            }
                            if (customListContent != null) {
                                customListContent(displayedTasks)
                            } else if (canMoveAcrossSections) {
                                val activeFlatRows = dragFlatRows ?: liveFlatRows
                                items(
                                    items = activeFlatRows,
                                    key = { it.key },
                                    contentType = { if (it is FlatStreamRow.Header) "header" else "task" }
                                ) { row ->
                                    when (row) {
                                        is FlatStreamRow.Header -> {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .animateItem(
                                                        fadeInSpec = PratinityaMotion.emphasizedTween(200),
                                                        placementSpec = PratinityaMotion.ItemPlacementSpring,
                                                        fadeOutSpec = PratinityaMotion.emphasizedTween(160)
                                                    )
                                            ) {
                                                row.content()
                                            }
                                        }
                                        is FlatStreamRow.TaskRow -> {
                                            val task = row.task
                                            val isDragging = draggedTaskId == task.id
                                            val placementModifier = if (isDragging) {
                                                Modifier
                                            } else {
                                                Modifier.animateItem(
                                                    fadeInSpec = PratinityaMotion.emphasizedTween(220),
                                                    placementSpec = PratinityaMotion.ItemPlacementSpring,
                                                    fadeOutSpec = PratinityaMotion.emphasizedTween(180)
                                                )
                                            }
                                            val dragScale by animateFloatAsState(
                                                targetValue = if (isDragging) 1.02f else 1f,
                                                animationSpec = PratinityaMotion.emphasizedTween(140),
                                                label = "taskDragScale"
                                            )
                                            Box(
                                                modifier = placementModifier
                                                    .zIndex(if (isDragging) 20f else 0f)
                                                    .graphicsLayer {
                                                        translationY = if (isDragging) dragOffsetY else 0f
                                                        scaleX = dragScale
                                                        scaleY = dragScale
                                                    }
                                            ) {
                                                SwipeableTaskRow(
                                                    task = task,
                                                    showBelongsToBadge = showBelongsToBadge,
                                                    isDragging = isDragging,
                                                    selectionMode = isSelectionMode,
                                                    isSelected = task.id in selectedTaskIds,
                                                    confirmBeforeDelete = appPrefs.confirmBeforeDelete,
                                                    onToggleSelect = {
                                                        feedbackManager.performLightTickHaptic()
                                                        selectedTaskIds = if (task.id in selectedTaskIds) {
                                                            selectedTaskIds - task.id
                                                        } else {
                                                            selectedTaskIds + task.id
                                                        }
                                                    },
                                                    onTaskClick = { onTaskClick(task) },
                                                    onToggleComplete = { onToggleComplete(task) },
                                                    onSelectPriority = { priority -> onSetPriority(task, priority) },
                                                    onStartFocus = { onStartTaskFocus(task) },
                                                    onDelete = { requestDeleteTask(task) }
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                sections.forEach { section ->
                                    val sectionHeader = section.header
                                    if (sectionHeader != null) {
                                        item(key = "section_header_${section.id}", contentType = "header") {
                                            Box(modifier = Modifier.animateItem()) {
                                                sectionHeader()
                                            }
                                        }
                                    }
                                    val sectionTasks = dragOverrideSection
                                        ?.takeIf {
                                            it.first == section.id &&
                                                (draggedTaskId != null || it.second.map { t -> t.id }.toSet() == section.tasks.map { t -> t.id }.toSet())
                                        }
                                        ?.second
                                        ?: section.tasks
                                    items(
                                        items = sectionTasks,
                                        key = { it.id },
                                        contentType = { "task" }
                                    ) { task ->
                                        val isDragging = draggedTaskId == task.id
                                        val placementModifier = if (isDragging) {
                                            Modifier
                                        } else {
                                            Modifier.animateItem(
                                                fadeInSpec = PratinityaMotion.emphasizedTween(220),
                                                placementSpec = PratinityaMotion.ItemPlacementSpring,
                                                fadeOutSpec = PratinityaMotion.emphasizedTween(180)
                                            )
                                        }
                                        val dragScale by animateFloatAsState(
                                            targetValue = if (isDragging) 1.015f else 1f,
                                            animationSpec = PratinityaMotion.emphasizedTween(140),
                                            label = "taskDragScale"
                                        )
                                        Box(
                                            modifier = placementModifier
                                                .zIndex(if (isDragging) 20f else 0f)
                                                .graphicsLayer {
                                                    translationY = if (isDragging) dragOffsetY else 0f
                                                    scaleX = dragScale
                                                    scaleY = dragScale
                                                }
                                        ) {
                                            SwipeableTaskRow(
                                                task = task,
                                                showBelongsToBadge = showBelongsToBadge,
                                                isDragging = isDragging,
                                                selectionMode = isSelectionMode,
                                                isSelected = task.id in selectedTaskIds,
                                                confirmBeforeDelete = appPrefs.confirmBeforeDelete,
                                                onToggleSelect = {
                                                    feedbackManager.performLightTickHaptic()
                                                    selectedTaskIds = if (task.id in selectedTaskIds) {
                                                        selectedTaskIds - task.id
                                                    } else {
                                                        selectedTaskIds + task.id
                                                    }
                                                },
                                                onTaskClick = { onTaskClick(task) },
                                                onToggleComplete = { onToggleComplete(task) },
                                                onSelectPriority = { priority -> onSetPriority(task, priority) },
                                                onStartFocus = { onStartTaskFocus(task) },
                                                onDelete = { requestDeleteTask(task) }
                                            )
                                        }
                                    }
                                }
                            }

                            if (collapseCompletedSection && completedDisplayedTasks.isNotEmpty()) {
                                item(key = "completed_section_toggle", contentType = "completed_toggle") {
                                    val chevronRotation by animateFloatAsState(
                                        targetValue = if (isCompletedSectionExpanded) 0f else -90f,
                                        animationSpec = PratinityaMotion.emphasizedTween(200),
                                        label = "completedSectionChevron"
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp, bottom = 2.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                feedbackManager.performLightTickHaptic()
                                                isCompletedSectionExpanded = !isCompletedSectionExpanded
                                            }
                                            .animateItem(
                                                fadeInSpec = PratinityaMotion.emphasizedTween(200),
                                                placementSpec = PratinityaMotion.ItemPlacementSpring,
                                                fadeOutSpec = PratinityaMotion.emphasizedTween(160)
                                            )
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = PratinityaIcons.ExpandMore,
                                                    contentDescription = if (isCompletedSectionExpanded) {
                                                        "Collapse completed tasks"
                                                    } else {
                                                        "Expand completed tasks"
                                                    },
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .graphicsLayer { rotationZ = chevronRotation }
                                                )
                                                Text(
                                                    text = "Completed",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                            Text(
                                                text = completedDisplayedTasks.size.toString(),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }

                                if (isCompletedSectionExpanded) {
                                    items(
                                        items = completedDisplayedTasks,
                                        key = { "completed_task_${it.id}" },
                                        contentType = { "completed_task" }
                                    ) { task ->
                                        Box(
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = PratinityaMotion.emphasizedTween(200),
                                                placementSpec = PratinityaMotion.ItemPlacementSpring,
                                                fadeOutSpec = PratinityaMotion.emphasizedTween(160)
                                            )
                                        ) {
                                            SwipeableTaskRow(
                                                task = task,
                                                showBelongsToBadge = showBelongsToBadge,
                                                isDragging = false,
                                                selectionMode = isSelectionMode,
                                                isSelected = task.id in selectedTaskIds,
                                                confirmBeforeDelete = appPrefs.confirmBeforeDelete,
                                                onToggleSelect = {
                                                    feedbackManager.performLightTickHaptic()
                                                    selectedTaskIds = if (task.id in selectedTaskIds) {
                                                        selectedTaskIds - task.id
                                                    } else {
                                                        selectedTaskIds + task.id
                                                    }
                                                },
                                                onTaskClick = { onTaskClick(task) },
                                                onToggleComplete = { onToggleComplete(task) },
                                                onSelectPriority = { priority -> onSetPriority(task, priority) },
                                                onStartFocus = { onStartTaskFocus(task) },
                                                onDelete = { requestDeleteTask(task) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (bodyContentOverride != null) {
                bodyContentOverride(defaultBody)
            } else {
                defaultBody()
            }
        }
        }

        AnimatedVisibility(
            visible = composerStage == ComposerStage.FAB && !isSelectionMode,
            enter = fadeIn(PratinityaMotion.emphasizedTween(220)) + scaleIn(
                initialScale = 0.94f,
                animationSpec = PratinityaMotion.emphasizedTween(220)
            ),
            exit = fadeOut(PratinityaMotion.emphasizedTween(130)) + scaleOut(
                targetScale = 0.94f,
                animationSpec = PratinityaMotion.emphasizedTween(130)
            ),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
        ) {
            val searchInteraction = remember { MutableInteractionSource() }
            val accent = MaterialTheme.colorScheme.primary
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val pillSurface = if (isDark) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surface
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = if (allowAdd) 84.dp else 16.dp,
                        top = 12.dp,
                        bottom = 18.dp
                    )
            ) {
                Surface(
                    color = pillSurface,
                    shape = CircleShape,
                    shadowElevation = if (isDark) 10.dp else 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .pressScale(searchInteraction, pressedScale = 0.97f)
                        .shadow(
                            elevation = if (isDark) 12.dp else 10.dp,
                            shape = CircleShape,
                            ambientColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.14f),
                            spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.22f),
                            clip = false
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = searchInteraction,
                                indication = ripple(color = accent),
                                onClick = openSearch
                            )
                            .padding(horizontal = 18.dp)
                    ) {
                        Icon(
                            imageVector = PratinityaIcons.Search,
                            contentDescription = "Search tasks",
                            tint = accent,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Search tasks...",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.75f else 0.62f),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (allowAdd && !isSelectionMode) {
            AddTaskComposerOverlay(
                stage = composerStage,
                onStageChange = { nextStage ->
                    if (nextStage == ComposerStage.FAB && composerStage != ComposerStage.FAB) {
                        onComposerDismissed()
                    }
                    composerStage = nextStage
                },
                initialPriority = selectedPriorityFilter ?: Priority.NONE,
                defaultBucket = defaultBucket,
                defaultScheduledEpochDay = defaultScheduledEpochDay,
                defaultScheduledTimeMinutes = defaultScheduledTimeMinutes,
                defaultEndTimeMinutes = defaultEndTimeMinutes,
                defaultAreaId = defaultAreaId,
                defaultProjectId = defaultProjectId,
                areas = areas,
                projects = projects,
                availableTags = tags,
                headingsProvider = headingsProvider,
                onCreateArea = onCreateArea,
                onCreateProject = onCreateProject,
                onSaveDraft = onAddTask
            )
        }

        // Floating Bulk Multi-Select Action Bar
        AnimatedVisibility(
            visible = isSelectionMode,
            enter = slideInVertically(PratinityaMotion.emphasizedTween(240)) { it / 2 } +
                fadeIn(PratinityaMotion.emphasizedTween(200)),
            exit = slideOutVertically(PratinityaMotion.emphasizedTween(180)) { it / 2 } +
                fadeOut(PratinityaMotion.emphasizedTween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            BulkSelectionActionBar(
                enabled = selectedTasks.isNotEmpty(),
                showSchedule = hasBulkSchedule,
                showTomorrowAndPickDate = onBulkScheduleDate != null,
                showSomeday = onBulkMoveToSomeday != null,
                showAssign = onBulkAssignAreaProject != null,
                showPriority = onBulkSetPriority != null,
                showDelete = onBulkDelete != null,
                scheduleMenuExpanded = showBulkScheduleMenu,
                onDismissScheduleMenu = { showBulkScheduleMenu = false },
                priorityMenuExpanded = showBulkPriorityMenu,
                onDismissPriorityMenu = { showBulkPriorityMenu = false },
                onOpenSchedule = { showBulkScheduleMenu = true },
                onMoveToToday = {
                    val batch = selectedTasks
                    exitSelectionMode()
                    if (onBulkMoveToToday != null) {
                        onBulkMoveToToday(batch)
                    } else {
                        onBulkScheduleDate?.invoke(batch, LocalDate.now().toEpochDay())
                    }
                },
                onMoveToTomorrow = {
                    val batch = selectedTasks
                    exitSelectionMode()
                    onBulkScheduleDate?.invoke(batch, LocalDate.now().plusDays(1).toEpochDay())
                },
                onMoveToSomeday = {
                    val batch = selectedTasks
                    exitSelectionMode()
                    onBulkMoveToSomeday?.invoke(batch)
                },
                onOpenPickDate = {
                    showBulkScheduleMenu = false
                    showBulkDatePicker = true
                },
                onOpenAssign = { showBulkAssignDialog = true },
                onOpenPriority = { showBulkPriorityMenu = true },
                onSelectPriority = { priority ->
                    val batch = selectedTasks
                    exitSelectionMode()
                    onBulkSetPriority?.invoke(batch, priority)
                },
                onDelete = {
                    val batch = selectedTasks
                    if (appPrefs.confirmBeforeDelete) {
                        pendingBulkDeleteTasks = batch
                    } else {
                        exitSelectionMode()
                        onBulkDelete?.invoke(batch)
                    }
                }
            )
        }

        if (showBulkDatePicker && selectedTasks.isNotEmpty()) {
            TaskDatePickerDialog(
                initialSelectedEpochDay = LocalDate.now().plusDays(1).toEpochDay(),
                confirmLabel = "Schedule",
                onDismiss = { showBulkDatePicker = false },
                onConfirm = { pickedEpochDay ->
                    if (pickedEpochDay != null) {
                        val batch = selectedTasks
                        exitSelectionMode()
                        onBulkScheduleDate?.invoke(batch, pickedEpochDay)
                    } else {
                        showBulkDatePicker = false
                    }
                }
            )
        }

        if (showBulkAssignDialog && selectedTasks.isNotEmpty()) {
            BulkAssignAreaProjectDialog(
                selectedCount = selectedTasks.size,
                areas = areas,
                projects = projects,
                onDismiss = { showBulkAssignDialog = false },
                onAssign = { areaId, projectId ->
                    val batch = selectedTasks
                    exitSelectionMode()
                    onBulkAssignAreaProject?.invoke(batch, areaId, projectId)
                }
            )
        }

        pendingBulkDeleteTasks?.let { targets ->
            AlertDialog(
                onDismissRequest = { pendingBulkDeleteTasks = null },
                title = { Text("Delete ${targets.size} ${if (targets.size == 1) "To-Do" else "To-Dos"}?") },
                text = { Text("Selected tasks will be moved to Trash and kept for 30 days.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val batch = targets
                            pendingBulkDeleteTasks = null
                            exitSelectionMode()
                            onBulkDelete?.invoke(batch)
                        }
                    ) { Text("Delete", color = PriorityHighColor, fontWeight = FontWeight.SemiBold) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingBulkDeleteTasks = null }) { Text("Cancel") }
                }
            )
        }

        pendingDeleteTask?.let { target ->
            AlertDialog(
                onDismissRequest = { pendingDeleteTask = null },
                title = { Text("Delete To-Do?") },
                text = { Text("Are you sure you want to delete \"${target.title}\"?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingDeleteTask = null
                            onDeleteTask(target)
                        }
                    ) { Text("Delete", color = PriorityHighColor) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteTask = null }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
private fun ActiveFilterChipBar(
    priority: Priority,
    onClear: () -> Unit
) {
    val chipInteraction = remember { MutableInteractionSource() }
    val chipColor by animateColorAsState(
        targetValue = priority.displayColor(),
        animationSpec = PratinityaMotion.emphasizedTween(),
        label = "activeFilterChipColor"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InputChip(
            selected = true,
            onClick = onClear,
            interactionSource = chipInteraction,
            modifier = Modifier.pressScale(chipInteraction, pressedScale = 0.94f),
            label = {
                AnimatedContent(
                    targetState = priority,
                    transitionSpec = {
                        fadeIn(PratinityaMotion.emphasizedTween(180))
                            .togetherWith(fadeOut(PratinityaMotion.emphasizedTween(120)))
                    },
                    label = "filterChipLabel"
                ) { target ->
                    Text("${target.label} priority")
                }
            },
            leadingIcon = {
                Icon(
                    imageVector = priority.flagIcon(),
                    contentDescription = null,
                    tint = chipColor,
                    modifier = Modifier.size(16.dp)
                )
            },
            trailingIcon = {
                Icon(
                    imageVector = PratinityaIcons.Close,
                    contentDescription = "Clear filter",
                    modifier = Modifier.size(16.dp)
                )
            }
        )
    }
}

@Composable
fun EmptyTaskState(
    filteredPriority: Priority?,
    onClearFilter: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "emptyFloat")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = PratinityaMotion.EmphasizedEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emptyFloatOffset"
    )
    val clearInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (filteredPriority != null) PratinityaIcons.FlagOutlined else PratinityaIcons.DoneAll,
                contentDescription = null,
                tint = filteredPriority?.displayColor()?.copy(alpha = 0.75f)
                    ?: MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f),
                modifier = Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        translationY = floatOffset.dp.toPx()
                    }
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (filteredPriority != null) {
                    "No ${filteredPriority.label.lowercase()} priority tasks"
                } else {
                    "All caught up"
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.secondary
            )
            AnimatedVisibility(
                visible = filteredPriority != null,
                enter = fadeIn() + scaleIn(PratinityaMotion.BouncySpringFloat),
                exit = fadeOut() + scaleOut()
            ) {
                TextButton(
                    onClick = onClearFilter,
                    interactionSource = clearInteraction,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .pressScale(clearInteraction)
                ) {
                    Text("Clear filter")
                }
            }
        }
    }
}

@Composable
private fun BulkSelectionActionBar(
    enabled: Boolean,
    showSchedule: Boolean,
    showTomorrowAndPickDate: Boolean,
    showSomeday: Boolean,
    showAssign: Boolean,
    showPriority: Boolean,
    showDelete: Boolean,
    scheduleMenuExpanded: Boolean,
    onDismissScheduleMenu: () -> Unit,
    priorityMenuExpanded: Boolean,
    onDismissPriorityMenu: () -> Unit,
    onOpenSchedule: () -> Unit,
    onMoveToToday: () -> Unit,
    onMoveToTomorrow: () -> Unit,
    onMoveToSomeday: () -> Unit,
    onOpenPickDate: () -> Unit,
    onOpenAssign: () -> Unit,
    onOpenPriority: () -> Unit,
    onSelectPriority: (Priority) -> Unit,
    onDelete: () -> Unit
) {
    val isEInk = LocalIsEInkTheme.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val barSurface = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surface
    }

    Surface(
        color = barSurface,
        shape = RoundedCornerShape(22.dp),
        shadowElevation = if (isEInk) 0.dp else if (isDark) 10.dp else 6.dp,
        border = if (isEInk) BorderStroke(1.25.dp, MaterialTheme.colorScheme.outline) else null,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isEInk) {
                    Modifier
                } else {
                    Modifier.shadow(
                        elevation = if (isDark) 12.dp else 10.dp,
                        shape = RoundedCornerShape(22.dp),
                        ambientColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.14f),
                        spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.22f),
                        clip = false
                    )
                }
            )
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            if (showSchedule) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f)
                ) {
                    BulkActionButton(
                        icon = PratinityaIcons.DateRange,
                        label = "When",
                        tint = if (isEInk) MaterialTheme.colorScheme.primary else PratinityaTodayYellow,
                        enabled = enabled,
                        onClick = onOpenSchedule,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PratinityaDropdownMenu(
                        expanded = scheduleMenuExpanded,
                        onDismissRequest = onDismissScheduleMenu
                    ) {
                        PratinityaMenuItem(
                            text = "Today",
                            icon = PratinityaIcons.Star,
                            iconTint = if (isEInk) MaterialTheme.colorScheme.primary else PratinityaTodayYellow,
                            onClick = {
                                onDismissScheduleMenu()
                                onMoveToToday()
                            }
                        )
                        if (showTomorrowAndPickDate) {
                            PratinityaMenuItem(
                                text = "Tomorrow",
                                icon = PratinityaIcons.DateRange,
                                iconTint = if (isEInk) MaterialTheme.colorScheme.primary else PriorityHighColor,
                                onClick = {
                                    onDismissScheduleMenu()
                                    onMoveToTomorrow()
                                }
                            )
                        }
                        if (showSomeday) {
                            PratinityaMenuItem(
                                text = "Someday",
                                icon = PratinityaIcons.Archive,
                                iconTint = if (isEInk) MaterialTheme.colorScheme.primary else PratinityaSomedayAmber,
                                onClick = {
                                    onDismissScheduleMenu()
                                    onMoveToSomeday()
                                }
                            )
                        }
                        if (showTomorrowAndPickDate) {
                            PratinityaMenuItem(
                                text = "Pick Date…",
                                icon = PratinityaIcons.Event,
                                iconTint = if (isEInk) MaterialTheme.colorScheme.primary else PratinityaBlue,
                                onClick = onOpenPickDate
                            )
                        }
                    }
                }
            }
            if (showAssign) {
                BulkActionButton(
                    icon = PratinityaIcons.Folder,
                    label = "Move",
                    tint = if (isEInk) MaterialTheme.colorScheme.primary else PratinityaBlue,
                    enabled = enabled,
                    onClick = onOpenAssign,
                    modifier = Modifier.weight(1f)
                )
            }
            if (showPriority) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f)
                ) {
                    BulkActionButton(
                        icon = PratinityaIcons.Flag,
                        label = "Priority",
                        tint = if (isEInk) MaterialTheme.colorScheme.primary else PriorityMediumColor,
                        enabled = enabled,
                        onClick = onOpenPriority,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PriorityMenu(
                        expanded = priorityMenuExpanded,
                        selectedPriority = Priority.NONE,
                        onSelectPriority = onSelectPriority,
                        onDismiss = onDismissPriorityMenu
                    )
                }
            }
            if (showDelete) {
                BulkActionButton(
                    icon = PratinityaIcons.Delete,
                    label = "Delete",
                    tint = if (isEInk) MaterialTheme.colorScheme.primary else PriorityHighColor,
                    enabled = enabled,
                    onClick = onDelete,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BulkActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val contentAlpha = if (enabled) 1f else 0.38f
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .pressScale(interaction, pressedScale = 0.93f)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick
            )
            .padding(vertical = 6.dp, horizontal = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint.copy(alpha = contentAlpha),
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BulkAssignAreaProjectDialog(
    selectedCount: Int,
    areas: List<Area>,
    projects: List<Project>,
    onDismiss: () -> Unit,
    onAssign: (areaId: Long?, projectId: Long?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Move $selectedCount ${if (selectedCount == 1) "task" else "tasks"}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                BulkAssignOptionRow(
                    label = "No Area or Project (Inbox)",
                    icon = PratinityaIcons.Inbox,
                    emoji = null,
                    tint = PratinityaBlue,
                    indented = false,
                    onClick = { onAssign(null, null) }
                )

                if (areas.isNotEmpty() || projects.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                }

                areas.forEach { area ->
                    BulkAssignOptionRow(
                        label = area.title,
                        icon = PratinityaIcons.Folder,
                        emoji = area.iconName,
                        tint = area.resolvedColor(),
                        indented = false,
                        onClick = { onAssign(area.id, null) }
                    )
                    projects.filter { it.areaId == area.id }.forEach { project ->
                        BulkAssignOptionRow(
                            label = project.title,
                            icon = PratinityaIcons.ViewAgenda,
                            emoji = project.iconName,
                            tint = project.resolvedColor(),
                            indented = true,
                            onClick = { onAssign(area.id, project.id) }
                        )
                    }
                }

                val standalone = projects.filter { it.areaId == null }
                if (standalone.isNotEmpty()) {
                    if (areas.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    }
                    standalone.forEach { project ->
                        BulkAssignOptionRow(
                            label = project.title,
                            icon = PratinityaIcons.ViewAgenda,
                            emoji = project.iconName,
                            tint = project.resolvedColor(),
                            indented = false,
                            onClick = { onAssign(null, project.id) }
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun BulkAssignOptionRow(
    label: String,
    icon: ImageVector,
    emoji: String?,
    tint: Color,
    indented: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(
                start = if (indented) 28.dp else 8.dp,
                end = 8.dp,
                top = 9.dp,
                bottom = 9.dp
            )
    ) {
        EntityGlyph(
            emoji = emoji,
            fallbackIcon = icon,
            tint = tint,
            size = 18.dp
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private sealed interface FlatStreamRow {
    val key: Any

    data class Header(
        val sectionId: String,
        val content: @Composable () -> Unit
    ) : FlatStreamRow {
        override val key: Any get() = "section_header_$sectionId"
    }

    data class TaskRow(
        val task: Task
    ) : FlatStreamRow {
        override val key: Any get() = task.id
    }
}
