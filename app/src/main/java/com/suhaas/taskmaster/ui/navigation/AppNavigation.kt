package com.suhaas.taskmaster.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.suhaas.taskmaster.ui.icons.TaskMasterIcons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.suhaas.taskmaster.audio.LocalFeedbackManager
import com.suhaas.taskmaster.audio.SoundCue
import com.suhaas.taskmaster.notification.ExactAlarmPermissionHelper
import com.suhaas.taskmaster.domain.model.Area
import com.suhaas.taskmaster.domain.model.DefaultStartScreen
import com.suhaas.taskmaster.domain.model.FocusTimerStyle
import com.suhaas.taskmaster.domain.model.PomodoroPhase
import com.suhaas.taskmaster.domain.model.Project
import com.suhaas.taskmaster.domain.model.Task
import com.suhaas.taskmaster.domain.model.TaskStatus
import com.suhaas.taskmaster.domain.model.TimeTrackingMode
import com.suhaas.taskmaster.domain.model.TodayViewMode
import com.suhaas.taskmaster.ui.components.AreaProjectEditorDialog
import com.suhaas.taskmaster.ui.components.DragHit
import com.suhaas.taskmaster.ui.components.EntityGlyph
import com.suhaas.taskmaster.ui.components.FocusTimerSheet
import com.suhaas.taskmaster.ui.components.MiniTimerBar
import com.suhaas.taskmaster.ui.components.TaskDetailSheet
import com.suhaas.taskmaster.ui.components.containerVerticalDragToReorder
import com.suhaas.taskmaster.ui.components.containsPoint
import com.suhaas.taskmaster.ui.components.pressScale
import com.suhaas.taskmaster.ui.components.resolvedColor
import com.suhaas.taskmaster.ui.screens.AreaScreen
import com.suhaas.taskmaster.ui.screens.CreateNamedEntityDialog
import com.suhaas.taskmaster.ui.screens.FeatureGuideBottomSheet
import com.suhaas.taskmaster.ui.screens.FeatureGuideType
import com.suhaas.taskmaster.ui.screens.GuidedTourStep
import com.suhaas.taskmaster.ui.screens.InboxScreen
import com.suhaas.taskmaster.ui.screens.LiveSpotlightTourOverlay
import com.suhaas.taskmaster.ui.screens.LocalOpenSearch
import com.suhaas.taskmaster.ui.screens.LocalSnackbarHostState
import com.suhaas.taskmaster.ui.screens.LogbookScreen
import com.suhaas.taskmaster.ui.screens.ManageTagsScreen
import com.suhaas.taskmaster.ui.screens.ProjectScreen
import com.suhaas.taskmaster.ui.screens.SearchOverlay
import com.suhaas.taskmaster.ui.screens.SettingsScreen
import com.suhaas.taskmaster.ui.screens.SomedayScreen
import com.suhaas.taskmaster.ui.screens.TagScreen
import com.suhaas.taskmaster.ui.screens.TaskViewModel
import com.suhaas.taskmaster.ui.screens.TodayScreen
import com.suhaas.taskmaster.ui.screens.TrashScreen
import com.suhaas.taskmaster.ui.screens.UpcomingScreen
import com.suhaas.taskmaster.ui.screens.WelcomeSlidesOverlay
import com.suhaas.taskmaster.ui.theme.LocalAppPreferences
import com.suhaas.taskmaster.ui.theme.LocalIsEInkTheme
import com.suhaas.taskmaster.ui.theme.PriorityHighColor
import com.suhaas.taskmaster.ui.theme.TaskMasterMotion
import com.suhaas.taskmaster.ui.theme.Things3AnytimeTeal
import com.suhaas.taskmaster.ui.theme.Things3Blue
import com.suhaas.taskmaster.ui.theme.Things3LogbookGreen
import com.suhaas.taskmaster.ui.theme.Things3SomedayAmber
import com.suhaas.taskmaster.ui.theme.Things3TextSecondary
import com.suhaas.taskmaster.ui.theme.Things3TodayYellow
import com.suhaas.taskmaster.widget.WidgetLaunchContract
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class WidgetLaunchRequest(
    val action: String,
    val taskId: Long? = null,
    val nonce: Long = System.nanoTime()
)

object Routes {
    const val INBOX = "inbox"
    const val TODAY = "today"
    const val UPCOMING = "upcoming"
    const val SOMEDAY = "someday"
    const val LOGBOOK = "logbook"
    const val TRASH = "trash"
    const val AREA = "area/{areaId}"
    const val PROJECT = "project/{projectId}"
    const val MANAGE_TAGS = "manage_tags"
    const val TAG = "tag/{tagId}"

    fun area(areaId: Long) = "area/$areaId"
    fun project(projectId: Long) = "project/$projectId"
    fun tag(tagId: Long) = "tag/$tagId"
}

private data class DrawerDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val order: Int
)

private val smartDestinations = listOf(
    DrawerDestination(Routes.INBOX, "Inbox", TaskMasterIcons.Inbox, Things3Blue, 0),
    DrawerDestination(Routes.TODAY, "Today", TaskMasterIcons.Star, Things3TodayYellow, 1),
    DrawerDestination(Routes.UPCOMING, "Upcoming", TaskMasterIcons.DateRange, PriorityHighColor, 2),
    DrawerDestination(Routes.SOMEDAY, "Someday", TaskMasterIcons.Archive, Things3SomedayAmber, 3),
    DrawerDestination(Routes.LOGBOOK, "Logbook", TaskMasterIcons.MenuBook, Things3LogbookGreen, 4),
    DrawerDestination(Routes.TRASH, "Trash", TaskMasterIcons.Delete, Things3TextSecondary, 5)
)

private fun routeOrder(route: String?): Int =
    smartDestinations.find { it.route == route }?.order ?: 10

@Composable
fun AppNavigation(
    widgetLaunchRequest: WidgetLaunchRequest? = null,
    onConsumeWidgetLaunchRequest: () -> Unit = {},
    onMarkTutorialSeen: () -> Unit = {},
    onMarkFocusTimerGuideSeen: () -> Unit = {},
    onCustomPomodoroMinutesChange: (Int) -> Unit = {},
    onFocusTimerStyleChange: (FocusTimerStyle) -> Unit = {},
    onTodayViewModeChange: (TodayViewMode) -> Unit = {},
    viewModel: TaskViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val appContext = LocalContext.current
    var hadExactAlarmPermission by remember {
        mutableStateOf(ExactAlarmPermissionHelper.canScheduleExactAlarms(appContext))
    }

    DisposableEffect(lifecycleOwner, viewModel, appContext) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshCurrentDate()
                val nowAllowed = ExactAlarmPermissionHelper.canScheduleExactAlarms(appContext)
                if (!hadExactAlarmPermission && nowAllowed) {
                    viewModel.rescheduleActiveReminders()
                }
                hadExactAlarmPermission = nowAllowed
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(drawerState.isOpen) {
        if (drawerState.isOpen) {
            viewModel.refreshCurrentTime()
        }
    }

    LaunchedEffect(viewModel, snackbarHostState) {
        viewModel.deletedTaskEvents.collectLatest { deletedTask ->
            val shortTitle = if (deletedTask.title.length > 32) {
                "${deletedTask.title.take(31)}…"
            } else {
                deletedTask.title
            }
            val result = snackbarHostState.showSnackbar(
                message = "Moved \"$shortTitle\" to Trash",
                actionLabel = "Undo",
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreTask(deletedTask)
            }
        }
    }

    LaunchedEffect(viewModel, snackbarHostState) {
        viewModel.deletedBatchEvents.collectLatest { deletedTasks ->
            val count = deletedTasks.size
            val result = snackbarHostState.showSnackbar(
                message = "Moved $count ${if (count == 1) "task" else "tasks"} to Trash",
                actionLabel = "Undo",
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.bulkRestoreTasks(deletedTasks)
            }
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.INBOX
    val currentAreaId = backStackEntry?.arguments?.getLong("areaId")
    val currentProjectId = backStackEntry?.arguments?.getLong("projectId")
    val currentTagId = backStackEntry?.arguments?.getLong("tagId")

    val allTasks by viewModel.tasks.collectAsStateWithLifecycle()
    val inboxTasks by viewModel.inboxTasks.collectAsStateWithLifecycle()
    val todayTasks by viewModel.todayTasks.collectAsStateWithLifecycle()
    val eveningTasks by viewModel.eveningTasks.collectAsStateWithLifecycle()
    val upcomingTasks by viewModel.upcomingTasks.collectAsStateWithLifecycle()
    val somedayTasks by viewModel.somedayTasks.collectAsStateWithLifecycle()
    val trashedTasks by viewModel.trashedTasks.collectAsStateWithLifecycle()
    val areas by viewModel.areas.collectAsStateWithLifecycle()
    val allProjects by viewModel.projects.collectAsStateWithLifecycle()
    val projects by viewModel.activeProjects.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeTimeSession.collectAsStateWithLifecycle()
    val elapsedSeconds by viewModel.timerElapsedSeconds.collectAsStateWithLifecycle()
    val dailyStats by viewModel.dailyFocusStats.collectAsStateWithLifecycle()
    val pomodoroCompletionPrompt by viewModel.pomodoroCompletionPrompt.collectAsStateWithLifecycle()

    var selectedTaskId by remember { mutableStateOf<Long?>(null) }
    var quickAddTodayNonce by remember { mutableStateOf<Long?>(null) }
    var showTimerSheet by remember { mutableStateOf(false) }
    var showSearchOverlay by remember { mutableStateOf(false) }
    var showSettingsOverlay by remember { mutableStateOf(false) }
    var timerTargetTaskId by remember { mutableStateOf<Long?>(null) }
    var timerSuggestedMinutes by remember { mutableStateOf<Int?>(null) }
    var showNewAreaDialog by remember { mutableStateOf(false) }
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var draggedDrawerProjectId by remember { mutableStateOf<Long?>(null) }

    val appPrefs = LocalAppPreferences.current
    val isEInk = LocalIsEInkTheme.current
    val drawerLazyListState = rememberLazyListState()
    var guidedTourStep by remember {
        mutableStateOf<GuidedTourStep?>(
            if (!appPrefs.hasSeenTutorial && widgetLaunchRequest == null) GuidedTourStep.WELCOME else null
        )
    }
    var activeFeatureGuide by remember { mutableStateOf<FeatureGuideType?>(null) }
    var pendingOpenTimerAfterGuide by remember { mutableStateOf(false) }
    var todayModeSwitchBounds by remember { mutableStateOf<Rect?>(null) }
    var drawerListsBounds by remember { mutableStateOf<Rect?>(null) }
    var drawerAreasHeaderBounds by remember { mutableStateOf<Rect?>(null) }

    LaunchedEffect(guidedTourStep) {
        if (guidedTourStep == GuidedTourStep.MENU_LISTS || guidedTourStep == GuidedTourStep.MENU_AREAS_PROJECTS) {
            drawerLazyListState.animateScrollToItem(0)
        }
    }

    val openFocusTimerWithGuideCheck: (Long?, Int?) -> Unit = { taskId, suggestedMins ->
        if (taskId != null || activeSession == null) {
            timerTargetTaskId = taskId
            timerSuggestedMinutes = suggestedMins
        }
        if (!appPrefs.hasSeenFocusTimerGuide && activeSession == null) {
            onMarkFocusTimerGuideSeen()
            pendingOpenTimerAfterGuide = true
            activeFeatureGuide = FeatureGuideType.FOCUS_TIMER
        } else {
            showTimerSheet = true
        }
    }

    val finishGuidedTour: () -> Unit = {
        guidedTourStep = null
        scope.launch { drawerState.close() }
        if (!appPrefs.hasSeenTutorial) {
            onMarkTutorialSeen()
        }
    }

    LaunchedEffect(pomodoroCompletionPrompt, showTimerSheet) {
        val prompt = pomodoroCompletionPrompt ?: return@LaunchedEffect
        if (!showTimerSheet) {
            val message = if (prompt.suggestsBreak) "Focus session complete" else "Break complete"
            val action = if (prompt.suggestsBreak) "Start 5m Break" else "Back to Focus"
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = action,
                withDismissAction = true,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                timerTargetTaskId = prompt.taskId
                if (prompt.suggestsBreak) {
                    viewModel.startTimer(
                        taskId = prompt.taskId,
                        mode = TimeTrackingMode.POMODORO,
                        phase = PomodoroPhase.SHORT_BREAK,
                        targetDurationSeconds = 5 * 60
                    )
                } else {
                    viewModel.startTimer(
                        taskId = prompt.taskId,
                        mode = TimeTrackingMode.POMODORO,
                        phase = PomodoroPhase.FOCUS,
                        targetDurationSeconds = appPrefs.defaultPomodoroMinutes * 60
                    )
                }
                showTimerSheet = true
            } else {
                viewModel.dismissPomodoroCompletionPrompt()
            }
        }
    }
    val initialStartRoute = remember {
        when (appPrefs.defaultStartScreen) {
            DefaultStartScreen.TODAY -> Routes.TODAY
            DefaultStartScreen.INBOX -> Routes.INBOX
        }
    }

    val selectedTask = remember(allTasks, selectedTaskId) {
        selectedTaskId?.let { id -> allTasks.find { it.id == id } }
    }
    val headingsForSelectedTask by remember(selectedTask?.projectId) {
        val pid = selectedTask?.projectId
        if (pid != null) viewModel.headingsForProject(pid) else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val timerLinkedTask = remember(allTasks, activeSession, timerTargetTaskId) {
        val id = activeSession?.taskId ?: timerTargetTaskId
        id?.let { taskId -> allTasks.find { it.id == taskId } }
    }

    val navigateToRoute: (String) -> Unit = { route ->
        navController.navigate(route) {
            launchSingleTop = true
        }
        scope.launch { drawerState.close() }
    }

    val navigateToTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.startDestinationId) {
                inclusive = false
            }
            launchSingleTop = true
        }
        scope.launch { drawerState.close() }
    }

    val navigateAfterDelete: (String) -> Unit = { targetRoute ->
        val currentDestId = navController.currentBackStackEntry?.destination?.id
        val popped = navController.popBackStack()
        navController.navigate(targetRoute) {
            launchSingleTop = true
            if (!popped && currentDestId != null) {
                popUpTo(currentDestId) { inclusive = true }
            }
        }
        scope.launch { drawerState.close() }
    }

    LaunchedEffect(widgetLaunchRequest) {
        val req = widgetLaunchRequest ?: return@LaunchedEffect
        guidedTourStep = null
        activeFeatureGuide = null
        pendingOpenTimerAfterGuide = false
        showSearchOverlay = false
        showSettingsOverlay = false
        showTimerSheet = false
        when (req.action) {
            WidgetLaunchContract.ACTION_QUICK_ADD_TODAY -> {
                selectedTaskId = null
                navigateToRoute(Routes.TODAY)
                quickAddTodayNonce = req.nonce
            }
            WidgetLaunchContract.ACTION_OPEN_TODAY -> {
                navigateToRoute(Routes.TODAY)
                if (req.taskId != null) {
                    selectedTaskId = req.taskId
                }
            }
            WidgetLaunchContract.ACTION_OPEN_LOGBOOK -> {
                selectedTaskId = null
                navigateToRoute(Routes.LOGBOOK)
            }
        }
        onConsumeWidgetLaunchRequest()
    }

    CompositionLocalProvider(
        LocalSnackbarHostState provides snackbarHostState,
        LocalOpenSearch provides { showSearchOverlay = true }
    ) {
        val detailRecedeScale by animateFloatAsState(
            targetValue = if (selectedTask != null) 0.97f else 1f,
            animationSpec = TaskMasterMotion.emphasizedTween(260),
            label = "detailBackgroundRecede"
        )
        Box(modifier = Modifier.fillMaxSize()) {
        ModalNavigationDrawer(
        modifier = Modifier.graphicsLayer {
            scaleX = detailRecedeScale
            scaleY = detailRecedeScale
        },
        drawerState = drawerState,
        gesturesEnabled = selectedTask == null && !showSearchOverlay && !showSettingsOverlay && guidedTourStep == null,
        drawerContent = {
            ModalDrawerSheet {
                val primaryDrawerDestinations = remember {
                    smartDestinations.filter { it.route != Routes.TRASH }
                }
                val trashDestination = remember {
                    smartDestinations.first { it.route == Routes.TRASH }
                }
                val drawerFeedback = LocalFeedbackManager.current
                val drawerHaptic = LocalHapticFeedback.current
                val drawerHandleZonePx = with(LocalDensity.current) { 56.dp.toPx() }

                val liveDrawerRows = remember(areas, projects) {
                    buildList<DrawerStreamRow> {
                        areas.forEach { area ->
                            add(DrawerStreamRow.AreaRow(area))
                            projects.filter { it.areaId == area.id }.forEach { proj ->
                                add(DrawerStreamRow.ProjectRow(proj))
                            }
                        }
                        if (areas.isNotEmpty()) {
                            add(DrawerStreamRow.StandaloneDivider)
                        }
                        projects.filter { it.areaId == null }.forEach { proj ->
                            add(DrawerStreamRow.ProjectRow(proj))
                        }
                    }
                }
                var dragDrawerRows by remember { mutableStateOf<List<DrawerStreamRow>?>(null) }
                var draggedProjectOffsetY by remember { mutableFloatStateOf(0f) }

                LaunchedEffect(liveDrawerRows, draggedDrawerProjectId, dragDrawerRows) {
                    val pending = dragDrawerRows
                    if (draggedDrawerProjectId == null && pending != null) {
                        if (liveDrawerRows.map { it.key } == pending.map { it.key }) {
                            dragDrawerRows = null
                        } else {
                            kotlinx.coroutines.delay(240L)
                            if (draggedDrawerProjectId == null) {
                                dragDrawerRows = null
                            }
                        }
                    }
                }

                val canDragDrawerProjects = projects.isNotEmpty() && (projects.size > 1 || areas.isNotEmpty())
                val activeDrawerRows = dragDrawerRows ?: liveDrawerRows

                val drawerDragModifier = Modifier.containerVerticalDragToReorder(
                    enabled = canDragDrawerProjects && guidedTourStep == null,
                    findItemAt = { pos ->
                        val layoutInfo = drawerLazyListState.layoutInfo
                        val adjustedY = pos.y - layoutInfo.beforeContentPadding
                        val hitInfo = layoutInfo.visibleItemsInfo.firstOrNull { info ->
                            adjustedY >= info.offset && adjustedY <= info.offset + info.size
                        } ?: return@containerVerticalDragToReorder null
                        val keyStr = hitInfo.key as? String ?: return@containerVerticalDragToReorder null
                        if (!keyStr.startsWith("drawer_project_")) return@containerVerticalDragToReorder null
                        val projectId = keyStr.removePrefix("drawer_project_").toLongOrNull()
                            ?: return@containerVerticalDragToReorder null
                        val viewportWidth = layoutInfo.viewportSize.width.toFloat()
                        DragHit(
                            id = projectId,
                            isDirectHandle = pos.x >= viewportWidth - drawerHandleZonePx
                        )
                    },
                    onDragStart = { id, _ ->
                        if (liveDrawerRows.any { (it as? DrawerStreamRow.ProjectRow)?.project?.id == id }) {
                            drawerFeedback.playCue(SoundCue.DRAG_PICKUP)
                            draggedDrawerProjectId = id
                            dragDrawerRows = liveDrawerRows
                            draggedProjectOffsetY = 0f
                        }
                    },
                    onDrag = { deltaY, _ ->
                        val activeId = draggedDrawerProjectId ?: return@containerVerticalDragToReorder
                        val currentRows = dragDrawerRows ?: return@containerVerticalDragToReorder
                        draggedProjectOffsetY += deltaY

                        val activeKey = "drawer_project_$activeId"
                        val visible = drawerLazyListState.layoutInfo.visibleItemsInfo
                        val draggedInfo = visible.firstOrNull { it.key == activeKey }
                            ?: return@containerVerticalDragToReorder
                        val curIdx = currentRows.indexOfFirst { it.key == activeKey }
                        if (curIdx < 0) return@containerVerticalDragToReorder

                        val draggedCenterY = draggedInfo.offset + draggedInfo.size / 2f + draggedProjectOffsetY

                        if (draggedProjectOffsetY > 0f && curIdx < currentRows.lastIndex) {
                            val nextRow = currentRows[curIdx + 1]
                            val nextInfo = visible.firstOrNull { it.key == nextRow.key }
                            if (nextInfo != null && draggedCenterY > nextInfo.offset + nextInfo.size / 2f) {
                                val spacing = (nextInfo.offset - (draggedInfo.offset + draggedInfo.size)).coerceAtLeast(0)
                                val mutable = currentRows.toMutableList()
                                val moved = mutable.removeAt(curIdx)
                                mutable.add(curIdx + 1, moved)
                                dragDrawerRows = mutable
                                draggedProjectOffsetY -= (nextInfo.size + spacing).toFloat()
                                drawerHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        } else if (draggedProjectOffsetY < 0f && curIdx > 0) {
                            val prevRow = currentRows[curIdx - 1]
                            val prevInfo = visible.firstOrNull { it.key == prevRow.key }
                            if (prevInfo != null && draggedCenterY < prevInfo.offset + prevInfo.size / 2f) {
                                val spacing = (draggedInfo.offset - (prevInfo.offset + prevInfo.size)).coerceAtLeast(0)
                                val mutable = currentRows.toMutableList()
                                val moved = mutable.removeAt(curIdx)
                                mutable.add(curIdx - 1, moved)
                                dragDrawerRows = mutable
                                draggedProjectOffsetY += (prevInfo.size + spacing).toFloat()
                                drawerHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    },
                    onDragEnd = {
                        val activeId = draggedDrawerProjectId
                        val finalRows = dragDrawerRows
                        draggedDrawerProjectId = null
                        draggedProjectOffsetY = 0f

                        if (activeId != null && finalRows != null) {
                            val orderChanged = finalRows.map { it.key } != liveDrawerRows.map { it.key }
                            if (!orderChanged) {
                                dragDrawerRows = null
                            } else {
                                val grouped = linkedMapOf<Long?, MutableList<Project>>()
                                var currentArea: Long? = null
                                var targetAreaForActive: Long? = null
                                var movedProject: Project? = null
                                finalRows.forEach { row ->
                                    when (row) {
                                        is DrawerStreamRow.AreaRow -> currentArea = row.area.id
                                        DrawerStreamRow.StandaloneDivider -> currentArea = null
                                        is DrawerStreamRow.ProjectRow -> {
                                            grouped.getOrPut(currentArea) { mutableListOf() }.add(row.project)
                                            if (row.project.id == activeId) {
                                                targetAreaForActive = currentArea
                                                movedProject = row.project
                                            }
                                        }
                                    }
                                }
                                val proj = movedProject
                                val targetList = grouped[targetAreaForActive].orEmpty()
                                if (proj != null && targetList.isNotEmpty()) {
                                    viewModel.moveProjectToAreaAndReorder(
                                        project = proj,
                                        targetAreaId = targetAreaForActive,
                                        orderedProjectsInTargetArea = targetList
                                    )
                                } else {
                                    dragDrawerRows = null
                                }
                            }
                        } else {
                            dragDrawerRows = null
                        }
                    },
                    onDragCancel = {
                        draggedDrawerProjectId = null
                        draggedProjectOffsetY = 0f
                        dragDrawerRows = null
                    }
                )

                LazyColumn(
                    state = drawerLazyListState,
                    userScrollEnabled = draggedDrawerProjectId == null,
                    contentPadding = PaddingValues(vertical = 16.dp),
                    modifier = Modifier
                        .fillMaxHeight()
                        .then(drawerDragModifier)
                ) {
                    item(key = "drawer_primary_lists", contentType = "primary_lists") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    drawerListsBounds = coords.boundsInRoot()
                                }
                        ) {
                            primaryDrawerDestinations.forEach { destination ->
                                val selected = currentRoute == destination.route
                                val badgeCount = when (destination.route) {
                                    Routes.INBOX -> inboxTasks.size
                                    Routes.TODAY -> todayTasks.count { it.status == TaskStatus.OPEN } + eveningTasks.count { it.status == TaskStatus.OPEN }
                                    Routes.UPCOMING -> upcomingTasks.size
                                    Routes.SOMEDAY -> somedayTasks.size
                                    else -> 0
                                }
                                AnimatedDrawerItem(
                                    label = destination.label,
                                    icon = destination.icon,
                                    iconTint = if (isEInk) MaterialTheme.colorScheme.primary else destination.tint,
                                    selected = selected,
                                    badgeCount = badgeCount,
                                    onClick = {
                                        if (currentRoute != destination.route) {
                                            navigateToTopLevel(destination.route)
                                        } else {
                                            scope.launch { drawerState.close() }
                                        }
                                    }
                                )
                            }
                        }
                    }

                    item(key = "drawer_trash", contentType = "trash") {
                        AnimatedDrawerItem(
                            label = trashDestination.label,
                            icon = trashDestination.icon,
                            iconTint = if (isEInk) MaterialTheme.colorScheme.primary else trashDestination.tint,
                            selected = currentRoute == trashDestination.route,
                            badgeCount = trashedTasks.size,
                            onClick = {
                                if (currentRoute != trashDestination.route) {
                                    navigateToTopLevel(trashDestination.route)
                                } else {
                                    scope.launch { drawerState.close() }
                                }
                            }
                        )
                    }

                    item(key = "drawer_focus_timer", contentType = "focus_timer") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                            AnimatedDrawerItem(
                                label = "Focus Timer",
                                icon = TaskMasterIcons.Timer,
                                iconTint = Things3Blue,
                                selected = false,
                                badgeCount = 0,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    openFocusTimerWithGuideCheck(null, null)
                                }
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                        }
                    }

                    item(key = "drawer_areas_header", contentType = "areas_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    drawerAreasHeaderBounds = coords.boundsInRoot()
                                }
                                .padding(horizontal = 20.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Areas & Projects",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Row {
                                TextButton(onClick = { showNewAreaDialog = true }) {
                                    Icon(TaskMasterIcons.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Text("Area")
                                }
                                TextButton(onClick = { showNewProjectDialog = true }) {
                                    Icon(TaskMasterIcons.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Text("Project")
                                }
                            }
                        }
                    }

                    itemsIndexed(
                        items = activeDrawerRows,
                        key = { _, row -> row.key },
                        contentType = { _, row ->
                            when (row) {
                                is DrawerStreamRow.AreaRow -> "area"
                                DrawerStreamRow.StandaloneDivider -> "standalone_divider"
                                is DrawerStreamRow.ProjectRow -> "project"
                            }
                        }
                    ) { index, row ->
                        when (row) {
                            is DrawerStreamRow.AreaRow -> {
                                val area = row.area
                                val isAreaSelected = currentRoute == Routes.AREA && currentAreaId == area.id
                                val areaTint = if (isEInk) MaterialTheme.colorScheme.primary else area.resolvedColor()
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = TaskMasterMotion.emphasizedTween(200),
                                            placementSpec = TaskMasterMotion.ItemPlacementSpring,
                                            fadeOutSpec = TaskMasterMotion.emphasizedTween(160)
                                        )
                                ) {
                                    AnimatedDrawerItem(
                                        label = area.title,
                                        icon = TaskMasterIcons.Folder,
                                        emoji = area.iconName,
                                        iconTint = areaTint,
                                        selected = isAreaSelected,
                                        badgeCount = allTasks.count { it.areaId == area.id && it.status == TaskStatus.OPEN },
                                        onClick = { navigateToRoute(Routes.area(area.id)) }
                                    )
                                }
                            }
                            DrawerStreamRow.StandaloneDivider -> {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 12.dp)
                                        .animateItem(
                                            fadeInSpec = TaskMasterMotion.emphasizedTween(200),
                                            placementSpec = TaskMasterMotion.ItemPlacementSpring,
                                            fadeOutSpec = TaskMasterMotion.emphasizedTween(160)
                                        )
                                ) {
                                    HorizontalDivider()
                                }
                            }
                            is DrawerStreamRow.ProjectRow -> {
                                val project = row.project
                                val isProjectSelected = currentRoute == Routes.PROJECT && currentProjectId == project.id
                                val isDraggingThis = draggedDrawerProjectId == project.id
                                val projTint = if (isEInk) MaterialTheme.colorScheme.primary else project.resolvedColor()
                                val isUnderArea = remember(activeDrawerRows, index) {
                                    var currentArea: Long? = null
                                    for (i in 0 until index) {
                                        when (val prev = activeDrawerRows[i]) {
                                            is DrawerStreamRow.AreaRow -> currentArea = prev.area.id
                                            DrawerStreamRow.StandaloneDivider -> currentArea = null
                                            is DrawerStreamRow.ProjectRow -> Unit
                                        }
                                    }
                                    currentArea != null
                                }
                                val placementModifier = if (isDraggingThis) {
                                    Modifier
                                } else {
                                    Modifier.animateItem(
                                        fadeInSpec = TaskMasterMotion.emphasizedTween(200),
                                        placementSpec = TaskMasterMotion.ItemPlacementSpring,
                                        fadeOutSpec = TaskMasterMotion.emphasizedTween(160)
                                    )
                                }
                                val dragScale by animateFloatAsState(
                                    targetValue = if (isDraggingThis) 1.02f else 1f,
                                    animationSpec = TaskMasterMotion.emphasizedTween(140),
                                    label = "drawerProjectDragScale"
                                )
                                Box(
                                    modifier = placementModifier
                                        .fillMaxWidth()
                                        .zIndex(if (isDraggingThis) 20f else 0f)
                                        .graphicsLayer {
                                            translationY = if (isDraggingThis) draggedProjectOffsetY else 0f
                                            scaleX = dragScale
                                            scaleY = dragScale
                                        }
                                ) {
                                    AnimatedDrawerItem(
                                        label = project.title,
                                        icon = TaskMasterIcons.ViewAgenda,
                                        emoji = project.iconName,
                                        iconTint = projTint,
                                        selected = isProjectSelected && !isDraggingThis,
                                        isDragging = isDraggingThis,
                                        badgeCount = allTasks.count { it.projectId == project.id && it.status == TaskStatus.OPEN },
                                        showDragHandle = true,
                                        indent = isUnderArea,
                                        onClick = { navigateToRoute(Routes.project(project.id)) }
                                    )
                                }
                            }
                        }
                    }

                    item(key = "drawer_bottom_actions", contentType = "bottom_actions") {
                        val hasBottomStandalone = areas.isEmpty() ||
                            activeDrawerRows.dropWhile { it != DrawerStreamRow.StandaloneDivider }
                                .drop(1)
                                .any { it is DrawerStreamRow.ProjectRow }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (hasBottomStandalone) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
                            }

                            AnimatedDrawerItem(
                                label = "Manage Tags",
                                icon = TaskMasterIcons.Tag,
                                iconTint = MaterialTheme.colorScheme.secondary,
                                selected = currentRoute == Routes.MANAGE_TAGS || currentRoute == Routes.TAG,
                                badgeCount = tags.size,
                                onClick = { navigateToRoute(Routes.MANAGE_TAGS) }
                            )

                            AnimatedDrawerItem(
                                label = "Settings",
                                icon = TaskMasterIcons.Settings,
                                iconTint = MaterialTheme.colorScheme.secondary,
                                selected = showSettingsOverlay,
                                badgeCount = 0,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    showSettingsOverlay = true
                                }
                            )
                        }
                    }
                }
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                NavHost(
                    navController = navController,
                    startDestination = initialStartRoute,
                    enterTransition = {
                        val forward = routeOrder(targetState.destination.route) >= routeOrder(initialState.destination.route)
                        slideInHorizontally(
                            animationSpec = TaskMasterMotion.emphasizedTween(TaskMasterMotion.DurationMedium),
                            initialOffsetX = { fullWidth -> if (forward) fullWidth / 6 else -fullWidth / 6 }
                        ) + fadeIn(
                            animationSpec = TaskMasterMotion.emphasizedTween(TaskMasterMotion.DurationMedium)
                        ) + scaleIn(
                            initialScale = 0.97f,
                            animationSpec = TaskMasterMotion.emphasizedTween(TaskMasterMotion.DurationMedium)
                        )
                    },
                    exitTransition = {
                        val forward = routeOrder(targetState.destination.route) >= routeOrder(initialState.destination.route)
                        slideOutHorizontally(
                            animationSpec = TaskMasterMotion.emphasizedTween(TaskMasterMotion.DurationFast),
                            targetOffsetX = { fullWidth -> if (forward) -fullWidth / 10 else fullWidth / 10 }
                        ) + fadeOut(
                            animationSpec = TaskMasterMotion.emphasizedTween(TaskMasterMotion.DurationFast)
                        ) + scaleOut(
                            targetScale = 0.98f,
                            animationSpec = TaskMasterMotion.emphasizedTween(TaskMasterMotion.DurationFast)
                        )
                    },
                    popEnterTransition = {
                        slideInHorizontally(
                            animationSpec = TaskMasterMotion.emphasizedTween(TaskMasterMotion.DurationMedium),
                            initialOffsetX = { fullWidth -> -fullWidth / 6 }
                        ) + fadeIn(
                            animationSpec = TaskMasterMotion.emphasizedTween(TaskMasterMotion.DurationMedium)
                        )
                    },
                    popExitTransition = {
                        slideOutHorizontally(
                            animationSpec = TaskMasterMotion.emphasizedTween(TaskMasterMotion.DurationFast),
                            targetOffsetX = { fullWidth -> fullWidth / 10 }
                        ) + fadeOut(
                            animationSpec = TaskMasterMotion.emphasizedTween(TaskMasterMotion.DurationFast)
                        )
                    }
                ) {
                    val openMenu: () -> Unit = { scope.launch { drawerState.open() } }
                    val openTask: (Task) -> Unit = { task -> selectedTaskId = task.id }
                    val openTaskFocus: (Task) -> Unit = { task ->
                        openFocusTimerWithGuideCheck(task.id, null)
                    }
                    val openTaskFocusWithMinutes: (Task, Int?) -> Unit = { task, suggestedMins ->
                        openFocusTimerWithGuideCheck(task.id, suggestedMins)
                    }
                    val openTimer: () -> Unit = {
                        openFocusTimerWithGuideCheck(null, null)
                    }

                    composable(Routes.INBOX) {
                        InboxScreen(openMenu, openTask, openTaskFocus, openTimer, viewModel)
                    }
                    composable(Routes.TODAY) {
                        TodayScreen(
                            onMenuClick = openMenu,
                            onOpenTask = openTask,
                            onStartTaskFocus = openTaskFocusWithMinutes,
                            onOpenFocusTimer = openTimer,
                            onTodayViewModeChange = onTodayViewModeChange,
                            onModeSwitchBoundsChanged = { todayModeSwitchBounds = it },
                            externalQuickAddNonce = quickAddTodayNonce,
                            onConsumeExternalQuickAdd = { quickAddTodayNonce = null },
                            viewModel = viewModel
                        )
                    }
                    composable(Routes.UPCOMING) {
                        UpcomingScreen(openMenu, openTask, openTaskFocus, openTimer, viewModel)
                    }
                    composable(Routes.SOMEDAY) {
                        SomedayScreen(openMenu, openTask, openTaskFocus, openTimer, viewModel)
                    }
                    composable(Routes.LOGBOOK) {
                        LogbookScreen(
                            onMenuClick = openMenu,
                            onOpenProject = { pid -> navigateToRoute(Routes.project(pid)) },
                            onOpenTask = openTask,
                            onStartTaskFocus = openTaskFocus,
                            onOpenFocusTimer = openTimer,
                            viewModel = viewModel
                        )
                    }
                    composable(Routes.TRASH) {
                        TrashScreen(openMenu, viewModel)
                    }
                    composable(
                        route = Routes.AREA,
                        arguments = listOf(navArgument("areaId") { type = NavType.LongType })
                    ) { entry ->
                        val areaId = entry.arguments?.getLong("areaId") ?: 0L
                        AreaScreen(
                            areaId = areaId,
                            onMenuClick = openMenu,
                            onOpenProject = { pid -> navigateToRoute(Routes.project(pid)) },
                            onOpenTask = openTask,
                            onStartTaskFocus = openTaskFocus,
                            onOpenFocusTimer = openTimer,
                            onNavigateInbox = { navigateAfterDelete(Routes.INBOX) },
                            viewModel = viewModel
                        )
                    }
                    composable(
                        route = Routes.PROJECT,
                        arguments = listOf(navArgument("projectId") { type = NavType.LongType })
                    ) { entry ->
                        val projectId = entry.arguments?.getLong("projectId") ?: 0L
                        ProjectScreen(
                            projectId = projectId,
                            onMenuClick = openMenu,
                            onOpenTask = openTask,
                            onStartTaskFocus = openTaskFocus,
                            onOpenFocusTimer = openTimer,
                            onNavigateInbox = { navigateAfterDelete(Routes.INBOX) },
                            viewModel = viewModel
                        )
                    }
                    composable(Routes.MANAGE_TAGS) {
                        ManageTagsScreen(
                            onMenuClick = openMenu,
                            onOpenTag = { tagId -> navigateToRoute(Routes.tag(tagId)) },
                            viewModel = viewModel
                        )
                    }
                    composable(
                        route = Routes.TAG,
                        arguments = listOf(navArgument("tagId") { type = NavType.LongType })
                    ) { entry ->
                        val tagId = entry.arguments?.getLong("tagId") ?: 0L
                        TagScreen(
                            tagId = tagId,
                            onMenuClick = openMenu,
                            onOpenTask = openTask,
                            onStartTaskFocus = openTaskFocus,
                            onOpenFocusTimer = openTimer,
                            onNavigateInbox = { navigateAfterDelete(Routes.MANAGE_TAGS) },
                            viewModel = viewModel
                        )
                    }
                }
            }

            MiniTimerBar(
                session = activeSession,
                elapsedSeconds = elapsedSeconds,
                linkedTask = timerLinkedTask,
                onPause = viewModel::pauseTimer,
                onResume = viewModel::resumeTimer,
                onComplete = viewModel::completeTimer,
                onExpand = { showTimerSheet = true }
            )
        }
    }

        AnimatedVisibility(
            visible = showSearchOverlay,
            enter = fadeIn(TaskMasterMotion.emphasizedTween(200)),
            exit = fadeOut(TaskMasterMotion.emphasizedTween(160)),
            modifier = Modifier.fillMaxSize()
        ) {
            SearchOverlay(
                allTasks = allTasks,
                areas = areas,
                projects = allProjects,
                tags = tags,
                onDismiss = { showSearchOverlay = false },
                onOpenTask = { task -> selectedTaskId = task.id },
                onOpenArea = { areaId -> navigateToRoute(Routes.area(areaId)) },
                onOpenProject = { projectId -> navigateToRoute(Routes.project(projectId)) },
                onToggleComplete = viewModel::toggleComplete,
                onDeleteTask = viewModel::deleteTask,
                onSetPriority = viewModel::setPriority,
                onStartTaskFocus = { task ->
                    openFocusTimerWithGuideCheck(task.id, null)
                }
            )
        }

        var lastVisibleTask by remember { mutableStateOf<Task?>(null) }
        if (selectedTask != null) {
            lastVisibleTask = selectedTask
        }
        AnimatedVisibility(
            visible = selectedTask != null,
            enter = slideInHorizontally(TaskMasterMotion.emphasizedTween(260)) { it / 8 } + fadeIn(TaskMasterMotion.emphasizedTween(200)),
            exit = slideOutHorizontally(TaskMasterMotion.emphasizedTween(190)) { it / 8 } + fadeOut(TaskMasterMotion.emphasizedTween(160)),
            modifier = Modifier.fillMaxSize()
        ) {
            val taskToShow = selectedTask ?: lastVisibleTask
            if (taskToShow != null) {
                androidx.compose.runtime.key(taskToShow.id) {
                TaskDetailSheet(
                    task = taskToShow,
                    areas = areas,
                    projects = projects,
                    availableTags = tags,
                    headingsForSelectedProject = headingsForSelectedTask,
                    onDismiss = { selectedTaskId = null },
                    onUpdateTask = viewModel::updateTask,
                    onToggleComplete = viewModel::toggleComplete,
                    onCancelTask = viewModel::cancelTask,
                    onDeleteTask = { viewModel.deleteTask(taskToShow) },
                    onAddSubtask = { title -> viewModel.addSubtask(taskToShow.id, title) },
                    onToggleSubtask = viewModel::toggleSubtask,
                    onDeleteSubtask = viewModel::deleteSubtask,
                    onReorderSubtasks = viewModel::reorderSubtasks,
                    onAddTag = { tagName -> viewModel.addTagToTask(taskToShow.id, tagName) },
                    onRemoveTag = { tagId -> viewModel.removeTagFromTask(taskToShow.id, tagId) },
                    onAddReminder = viewModel::addReminder,
                    onDeleteReminder = viewModel::deleteReminder,
                    onAddAttachment = { type, uri, name, mime, size ->
                        viewModel.addAttachment(taskToShow.id, type, uri, name, mime, size)
                    },
                    onDeleteAttachment = viewModel::deleteAttachment,
                    onCreateArea = { title, cb -> viewModel.addArea(title, onCreated = cb) },
                    onCreateProject = { title, areaId, cb -> viewModel.addProject(title, areaId, onCreated = cb) },
                    onStartTimer = { mode, phase, target ->
                        timerTargetTaskId = taskToShow.id
                        viewModel.startTimer(taskToShow.id, mode, phase, target)
                        selectedTaskId = null
                        showTimerSheet = true
                    }
                )
                }
            }
        }

        AnimatedVisibility(
            visible = showSettingsOverlay,
            enter = slideInHorizontally(TaskMasterMotion.emphasizedTween(260)) { it / 6 } + fadeIn(TaskMasterMotion.emphasizedTween(200)),
            exit = slideOutHorizontally(TaskMasterMotion.emphasizedTween(200)) { it / 6 } + fadeOut(TaskMasterMotion.emphasizedTween(160)),
            modifier = Modifier.fillMaxSize()
        ) {
            SettingsScreen(
                onBack = { showSettingsOverlay = false },
                onOpenTutorial = {
                    showSettingsOverlay = false
                    scope.launch { drawerState.close() }
                    guidedTourStep = GuidedTourStep.WELCOME
                },
                onOpenFeatureGuide = { guide ->
                    pendingOpenTimerAfterGuide = false
                    activeFeatureGuide = guide
                }
            )
        }

        val isIntroSlideStep = guidedTourStep == GuidedTourStep.WELCOME || guidedTourStep == GuidedTourStep.DAILY_ACTIONS
        var lastIntroStep by remember { mutableStateOf(GuidedTourStep.WELCOME) }
        if (isIntroSlideStep && guidedTourStep != null) {
            lastIntroStep = guidedTourStep!!
        }

        AnimatedVisibility(
            visible = isIntroSlideStep,
            enter = fadeIn(TaskMasterMotion.emphasizedTween(220)),
            exit = fadeOut(TaskMasterMotion.emphasizedTween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            WelcomeSlidesOverlay(
                step = lastIntroStep,
                onNext = {
                    if (lastIntroStep == GuidedTourStep.WELCOME) {
                        guidedTourStep = GuidedTourStep.DAILY_ACTIONS
                    } else {
                        navigateToTopLevel(Routes.TODAY)
                        guidedTourStep = GuidedTourStep.TODAY_VIEWS
                    }
                },
                onBack = {
                    guidedTourStep = GuidedTourStep.WELCOME
                },
                onSkip = finishGuidedTour
            )
        }

        val isSpotlightStep = guidedTourStep == GuidedTourStep.TODAY_VIEWS ||
            guidedTourStep == GuidedTourStep.MENU_LISTS ||
            guidedTourStep == GuidedTourStep.MENU_AREAS_PROJECTS
        var lastSpotlightStep by remember { mutableStateOf(GuidedTourStep.TODAY_VIEWS) }
        if (isSpotlightStep && guidedTourStep != null) {
            lastSpotlightStep = guidedTourStep!!
        }

        AnimatedVisibility(
            visible = isSpotlightStep,
            enter = fadeIn(TaskMasterMotion.emphasizedTween(220)),
            exit = fadeOut(TaskMasterMotion.emphasizedTween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            val activeTargetBounds = when (lastSpotlightStep) {
                GuidedTourStep.TODAY_VIEWS -> todayModeSwitchBounds
                GuidedTourStep.MENU_LISTS -> drawerListsBounds
                GuidedTourStep.MENU_AREAS_PROJECTS -> drawerAreasHeaderBounds
                else -> null
            }
            LiveSpotlightTourOverlay(
                step = lastSpotlightStep,
                targetBoundsInRoot = activeTargetBounds,
                todayViewMode = appPrefs.todayViewMode,
                onSelectTodayView = { targetMode ->
                    if (targetMode != appPrefs.todayViewMode) {
                        onTodayViewModeChange(targetMode)
                    }
                },
                onNext = {
                    when (lastSpotlightStep) {
                        GuidedTourStep.TODAY_VIEWS -> {
                            scope.launch { drawerState.open() }
                            guidedTourStep = GuidedTourStep.MENU_LISTS
                        }
                        GuidedTourStep.MENU_LISTS -> {
                            guidedTourStep = GuidedTourStep.MENU_AREAS_PROJECTS
                        }
                        GuidedTourStep.MENU_AREAS_PROJECTS -> {
                            finishGuidedTour()
                        }
                        else -> Unit
                    }
                },
                onBack = {
                    when (lastSpotlightStep) {
                        GuidedTourStep.TODAY_VIEWS -> {
                            guidedTourStep = GuidedTourStep.DAILY_ACTIONS
                        }
                        GuidedTourStep.MENU_LISTS -> {
                            scope.launch { drawerState.close() }
                            guidedTourStep = GuidedTourStep.TODAY_VIEWS
                        }
                        GuidedTourStep.MENU_AREAS_PROJECTS -> {
                            guidedTourStep = GuidedTourStep.MENU_LISTS
                        }
                        else -> Unit
                    }
                },
                onSkip = finishGuidedTour
            )
        }
        }
    }

    activeFeatureGuide?.let { guide ->
        FeatureGuideBottomSheet(
            guide = guide,
            onDismiss = {
                val shouldOpenTimer = pendingOpenTimerAfterGuide && guide == FeatureGuideType.FOCUS_TIMER
                activeFeatureGuide = null
                pendingOpenTimerAfterGuide = false
                if (shouldOpenTimer) {
                    showTimerSheet = true
                }
            }
        )
    }

    if (showTimerSheet) {
        FocusTimerSheet(
            activeSession = activeSession,
            elapsedSeconds = elapsedSeconds,
            linkedTask = timerLinkedTask,
            dailyStats = dailyStats,
            suggestedMinutes = timerSuggestedMinutes,
            completionPrompt = pomodoroCompletionPrompt,
            onDismissCompletionPrompt = viewModel::dismissPomodoroCompletionPrompt,
            onCustomMinutesChange = onCustomPomodoroMinutesChange,
            onTimerStyleChange = onFocusTimerStyleChange,
            onStart = { mode, phase, target ->
                timerSuggestedMinutes = null
                viewModel.startTimer(
                    taskId = activeSession?.taskId ?: timerTargetTaskId,
                    mode = mode,
                    phase = phase,
                    targetDurationSeconds = target
                )
            },
            onPause = viewModel::pauseTimer,
            onResume = viewModel::resumeTimer,
            onComplete = {
                val wasPomodoro = activeSession?.mode == TimeTrackingMode.POMODORO
                viewModel.completeTimer()
                if (!wasPomodoro) {
                    showTimerSheet = false
                    timerTargetTaskId = null
                    timerSuggestedMinutes = null
                }
            },
            onCancel = {
                viewModel.cancelTimer()
                showTimerSheet = false
                timerTargetTaskId = null
                timerSuggestedMinutes = null
            },
            onDismiss = {
                showTimerSheet = false
                timerSuggestedMinutes = null
                viewModel.dismissPomodoroCompletionPrompt()
                if (activeSession == null) {
                    timerTargetTaskId = null
                }
            }
        )
    }

    if (showNewAreaDialog) {
        AreaProjectEditorDialog(
            dialogTitle = "New Area",
            fieldLabel = "Area name",
            showColorPicker = false,
            confirmLabel = "Create",
            onDismiss = { showNewAreaDialog = false },
            onConfirm = { name, _, emoji ->
                viewModel.addArea(title = name, colorHex = null, iconName = emoji)
                showNewAreaDialog = false
            }
        )
    }

    if (showNewProjectDialog) {
        AreaProjectEditorDialog(
            dialogTitle = "New Project",
            fieldLabel = "Project title",
            confirmLabel = "Create",
            onDismiss = { showNewProjectDialog = false },
            onConfirm = { name, colorHex, emoji ->
                viewModel.addProject(title = name, colorHex = colorHex, iconName = emoji)
                showNewProjectDialog = false
            }
        )
    }
}

@Composable
private fun AnimatedDrawerItem(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    selected: Boolean,
    badgeCount: Int,
    emoji: String? = null,
    trailingHint: String? = null,
    showDragHandle: Boolean = false,
    indent: Boolean = false,
    isDragging: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isEInk = LocalIsEInkTheme.current
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.14f else 1f,
        animationSpec = TaskMasterMotion.BouncySpringFloat,
        label = "drawerIconScale"
    )
    val startPadding by animateDpAsState(
        targetValue = if (indent) 28.dp else 12.dp,
        animationSpec = TaskMasterMotion.emphasizedTween(180),
        label = "drawerItemIndent"
    )
    Surface(
        color = if (isDragging) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            Color.Transparent
        },
        shape = RoundedCornerShape(14.dp),
        shadowElevation = if (isDragging && !isEInk) 4.dp else 0.dp,
        modifier = Modifier
            .padding(
                start = startPadding,
                end = 12.dp,
                top = 1.dp,
                bottom = 1.dp
            )
            .pressScale(interactionSource, pressedScale = 0.96f)
    ) {
        NavigationDrawerItem(
            label = { Text(label) },
            shape = RoundedCornerShape(14.dp),
            colors = NavigationDrawerItemDefaults.colors(
                unselectedContainerColor = Color.Transparent
            ),
            icon = {
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
                ) {
                    EntityGlyph(
                        emoji = emoji,
                        fallbackIcon = icon,
                        tint = iconTint,
                        size = 20.dp
                    )
                }
            },
            badge = when {
                trailingHint != null -> {
                    {
                        Text(
                            text = trailingHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = iconTint
                        )
                    }
                }
                showDragHandle || badgeCount > 0 -> {
                    {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (badgeCount > 0) {
                                Text(
                                    text = badgeCount.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (showDragHandle) {
                                Icon(
                                    imageVector = TaskMasterIcons.DragHandle,
                                    contentDescription = "Drag to move or reorder project",
                                    tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                else -> null
            },
            selected = selected,
            interactionSource = interactionSource,
            onClick = onClick
        )
    }
}

private sealed interface DrawerStreamRow {
    val key: String

    data class AreaRow(val area: Area) : DrawerStreamRow {
        override val key: String get() = "drawer_area_${area.id}"
    }

    data object StandaloneDivider : DrawerStreamRow {
        override val key: String get() = "drawer_standalone_divider"
    }

    data class ProjectRow(val project: Project) : DrawerStreamRow {
        override val key: String get() = "drawer_project_${project.id}"
    }
}
