package com.suhaas.pratinitya.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhaas.pratinitya.audio.LocalFeedbackManager
import com.suhaas.pratinitya.audio.SoundCue
import com.suhaas.pratinitya.domain.model.ScheduleBucket
import com.suhaas.pratinitya.domain.model.Task
import com.suhaas.pratinitya.domain.model.TodayViewMode
import com.suhaas.pratinitya.domain.timeline.TodayTimelineEngine
import com.suhaas.pratinitya.ui.components.OverdueReviewBanner
import com.suhaas.pratinitya.ui.components.OverdueReviewSheet
import com.suhaas.pratinitya.ui.components.TaskListSection
import com.suhaas.pratinitya.ui.components.TodayTimelineContent
import com.suhaas.pratinitya.ui.icons.PratinityaIcons
import com.suhaas.pratinitya.ui.theme.LocalAppPreferences
import com.suhaas.pratinitya.ui.theme.LocalIsEInkTheme
import com.suhaas.pratinitya.ui.theme.PratinityaMotion
import com.suhaas.pratinitya.ui.theme.PratinityaBlue
import com.suhaas.pratinitya.ui.theme.PratinityaEveningIndigo
import com.suhaas.pratinitya.ui.theme.PratinityaLogbookGreen
import com.suhaas.pratinitya.ui.theme.PratinityaTodayYellow
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun TodayScreen(
    onMenuClick: () -> Unit,
    onOpenTask: (Task) -> Unit,
    onStartTaskFocus: (Task, Int?) -> Unit,
    onOpenFocusTimer: () -> Unit,
    onTodayViewModeChange: (TodayViewMode) -> Unit = {},
    onModeSwitchBoundsChanged: (Rect) -> Unit = {},
    externalQuickAddNonce: Long? = null,
    onConsumeExternalQuickAdd: () -> Unit = {},
    viewModel: TaskViewModel = hiltViewModel()
) {
    val allTasks by viewModel.tasks.collectAsStateWithLifecycle()
    val todayTasks by viewModel.todayTasks.collectAsStateWithLifecycle()
    val eveningTasks by viewModel.eveningTasks.collectAsStateWithLifecycle()
    val overdueTasks by viewModel.overdueTasks.collectAsStateWithLifecycle()
    val todayEpochDay by viewModel.currentEpochDay.collectAsStateWithLifecycle()
    val areas by viewModel.areas.collectAsStateWithLifecycle()
    val projects by viewModel.activeProjects.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val feedbackManager = LocalFeedbackManager.current
    val appPrefs = LocalAppPreferences.current
    val viewMode = appPrefs.todayViewMode

    var selectedTimelineEpochDay by remember(todayEpochDay) { mutableLongStateOf(todayEpochDay) }
    var showOverdueReviewSheet by remember { mutableStateOf(false) }

    // Internal quick-add trigger when tapping "+ Plan" on a free gap or empty timeline day
    var localQuickAddNonce by remember { mutableStateOf<Long?>(null) }
    var pendingGapStartMinutes by remember { mutableStateOf<Int?>(null) }
    var pendingGapEndMinutes by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(overdueTasks.isEmpty()) {
        if (overdueTasks.isEmpty()) {
            showOverdueReviewSheet = false
        }
    }

    LaunchedEffect(externalQuickAddNonce) {
        if (externalQuickAddNonce != null) {
            selectedTimelineEpochDay = todayEpochDay
            pendingGapStartMinutes = null
            pendingGapEndMinutes = null
        }
    }

    // Keep live "Up Now" indicator aligned to the exact :00 minute boundary and fresh on resume
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentMinuteOfDay by remember {
        val now = LocalTime.now()
        mutableIntStateOf(now.hour * 60 + now.minute)
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = LocalTime.now()
                currentMinuteOfDay = now.hour * 60 + now.minute
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(viewMode, showOverdueReviewSheet, todayEpochDay) {
        if (viewMode == TodayViewMode.TIMELINE || showOverdueReviewSheet) {
            while (true) {
                val now = LocalTime.now()
                currentMinuteOfDay = now.hour * 60 + now.minute
                if (LocalDate.now().toEpochDay() != todayEpochDay) {
                    viewModel.refreshCurrentDate()
                }
                val millisToNextMinute = ((60 - now.second) * 1000L - (now.nano / 1_000_000L))
                    .coerceAtLeast(250L)
                delay(millisToNextMinute)
            }
        }
    }

    val combinedTasks = remember(todayTasks, eveningTasks) { todayTasks + eveningTasks }
    val openCount = remember(combinedTasks) { combinedTasks.count { !it.isCompleted } }
    val completedCount = remember(combinedTasks) { combinedTasks.count { it.isCompleted } }

    // Trigger rising All-Today-Done chord when open tasks drop from >0 to 0 with >=1 completed today and no overdue pending
    var previousOpenCount by remember { mutableIntStateOf(openCount) }
    LaunchedEffect(openCount, completedCount, overdueTasks.size) {
        if (previousOpenCount > 0 && openCount == 0 && completedCount > 0 && overdueTasks.isEmpty()) {
            delay(170L)
            feedbackManager.playCue(SoundCue.ALL_TODAY_DONE)
        }
        previousOpenCount = openCount
    }

    val timelineSnapshot = remember(allTasks, selectedTimelineEpochDay, todayEpochDay, currentMinuteOfDay) {
        TodayTimelineEngine.buildForDay(
            allTasks = allTasks,
            targetEpochDay = selectedTimelineEpochDay,
            todayEpochDay = todayEpochDay,
            currentMinuteOfDay = currentMinuteOfDay
        )
    }

    val activeQuickAddNonce = externalQuickAddNonce ?: localQuickAddNonce
    val defaultDayForComposer = if (viewMode == TodayViewMode.TIMELINE) selectedTimelineEpochDay else todayEpochDay

    TaskListScreen(
        title = "Today",
        titleIcon = PratinityaIcons.Star,
        titleIconTint = PratinityaTodayYellow,
        tasks = combinedTasks,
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
        defaultBucket = if (defaultDayForComposer > todayEpochDay) ScheduleBucket.SCHEDULED else ScheduleBucket.TODAY,
        defaultScheduledEpochDay = defaultDayForComposer,
        defaultScheduledTimeMinutes = pendingGapStartMinutes,
        defaultEndTimeMinutes = pendingGapEndMinutes,
        onMenuClick = onMenuClick,
        onTaskClick = onOpenTask,
        onToggleComplete = viewModel::toggleComplete,
        onDeleteTask = viewModel::deleteTask,
        onSetPriority = viewModel::setPriority,
        onStartTaskFocus = { task -> onStartTaskFocus(task, null) },
        onOpenFocusTimer = onOpenFocusTimer,
        allowSelection = viewMode == TodayViewMode.LIST,
        allowPriorityFilter = viewMode == TodayViewMode.LIST,
        onComposerDismissed = {
            pendingGapStartMinutes = null
            pendingGapEndMinutes = null
        },
        canReorderPair = { a, b ->
            a.isCompleted == b.isCompleted && a.scheduledTimeMinutes == b.scheduledTimeMinutes
        },
        externalQuickAddNonce = activeQuickAddNonce,
        onConsumeExternalQuickAdd = {
            if (externalQuickAddNonce != null) {
                onConsumeExternalQuickAdd()
            } else {
                localQuickAddNonce = null
            }
        },
        topBarExtraAction = {
            TodayModeSwitchPill(
                mode = viewMode,
                onSelect = { next ->
                    if (next != viewMode) {
                        feedbackManager.performLightTickHaptic()
                        if (next == TodayViewMode.TIMELINE) {
                            selectedTimelineEpochDay = todayEpochDay
                        }
                        onTodayViewModeChange(next)
                    }
                },
                modifier = Modifier.onGloballyPositioned { coords ->
                    onModeSwitchBoundsChanged(coords.boundsInRoot())
                }
            )
        },
        headerContent = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AnimatedVisibility(
                    visible = overdueTasks.isNotEmpty(),
                    enter = expandVertically(PratinityaMotion.emphasizedTween(220)) + fadeIn(),
                    exit = shrinkVertically(PratinityaMotion.emphasizedTween(180)) + fadeOut()
                ) {
                    OverdueReviewBanner(
                        overdueCount = overdueTasks.size,
                        onClick = { showOverdueReviewSheet = true },
                        modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
                    )
                }

                AnimatedVisibility(
                    visible = openCount == 0 && completedCount > 0 && overdueTasks.isEmpty(),
                    enter = expandVertically(PratinityaMotion.emphasizedTween(280)) +
                        fadeIn(PratinityaMotion.emphasizedTween(260)) +
                        scaleIn(initialScale = 0.96f, animationSpec = PratinityaMotion.emphasizedTween(260)),
                    exit = shrinkVertically(PratinityaMotion.emphasizedTween(180)) +
                        fadeOut(PratinityaMotion.emphasizedTween(150))
                ) {
                    TodayZeroCelebrationBanner(
                        completedCount = completedCount,
                        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                    )
                }
            }
        },
        bodyContentOverride = { defaultListBody ->
            AnimatedContent(
                targetState = viewMode,
                transitionSpec = {
                    val toTimeline = targetState == TodayViewMode.TIMELINE
                    val enter = slideInHorizontally(
                        animationSpec = PratinityaMotion.emphasizedTween(280)
                    ) { fullWidth -> if (toTimeline) fullWidth / 4 else -fullWidth / 4 } +
                        fadeIn(PratinityaMotion.emphasizedTween(220)) +
                        scaleIn(
                            initialScale = 0.97f,
                            animationSpec = PratinityaMotion.emphasizedTween(280)
                        )
                    val exit = slideOutHorizontally(
                        animationSpec = PratinityaMotion.emphasizedTween(220)
                    ) { fullWidth -> if (toTimeline) -fullWidth / 4 else fullWidth / 4 } +
                        fadeOut(PratinityaMotion.emphasizedTween(170)) +
                        scaleOut(
                            targetScale = 0.97f,
                            animationSpec = PratinityaMotion.emphasizedTween(220)
                        )
                    (enter togetherWith exit).using(SizeTransform(clip = false))
                },
                modifier = Modifier.fillMaxSize(),
                label = "todayListOrTimeline"
            ) { mode ->
                when (mode) {
                    TodayViewMode.LIST -> defaultListBody()
                    TodayViewMode.TIMELINE -> {
                        TodayTimelineContent(
                            snapshot = timelineSnapshot,
                            todayEpochDay = todayEpochDay,
                            overdueCount = overdueTasks.size,
                            onOpenOverdueReview = { showOverdueReviewSheet = true },
                            onSelectEpochDay = { day ->
                                feedbackManager.performLightTickHaptic()
                                selectedTimelineEpochDay = day
                            },
                            onTaskClick = onOpenTask,
                            onToggleComplete = viewModel::toggleComplete,
                            onSetPriority = viewModel::setPriority,
                            onOpenFocusTimerForBlock = { task, suggestedMins ->
                                onStartTaskFocus(task, suggestedMins)
                            },
                            onPlanInGap = { startMins, endMins ->
                                pendingGapStartMinutes = startMins
                                pendingGapEndMinutes = endMins
                                localQuickAddNonce = System.nanoTime()
                            },
                            onQuickAddForDay = {
                                pendingGapStartMinutes = null
                                pendingGapEndMinutes = null
                                localQuickAddNonce = System.nanoTime()
                            },
                            onScheduleUntimedTask = { task, pickedStartMinutes ->
                                viewModel.scheduleTaskTimeSlot(
                                    task = task,
                                    epochDay = selectedTimelineEpochDay,
                                    startTimeMinutes = pickedStartMinutes,
                                    durationMinutes = null
                                )
                            }
                        )
                    }
                }
            }
        },
        onAddTask = { draft ->
            pendingGapStartMinutes = null
            pendingGapEndMinutes = null
            val resolvedEpochDay = draft.scheduledDateEpochDay ?: defaultDayForComposer
            val bucket = draft.scheduleBucket ?: if (resolvedEpochDay > todayEpochDay) {
                ScheduleBucket.SCHEDULED
            } else {
                ScheduleBucket.TODAY
            }
            viewModel.addTaskDraft(
                draft.copy(
                    scheduleBucket = bucket,
                    scheduledDateEpochDay = if (bucket == ScheduleBucket.SOMEDAY ||
                        bucket == ScheduleBucket.INBOX ||
                        bucket == ScheduleBucket.ANYTIME
                    ) {
                        draft.scheduledDateEpochDay
                    } else {
                        resolvedEpochDay
                    }
                )
            )
        },
        sectionsProvider = if (eveningTasks.isEmpty()) null else { filteredTasks ->
            val dayItems = filteredTasks.filter { it.scheduleBucket != ScheduleBucket.EVENING }
            val eveningItems = filteredTasks.filter { it.scheduleBucket == ScheduleBucket.EVENING }
            buildList {
                if (dayItems.isNotEmpty()) {
                    add(
                        TaskListSection(
                            id = "today_day",
                            tasks = dayItems,
                            onReorderSection = viewModel::reorderTasks
                        )
                    )
                }
                if (eveningItems.isNotEmpty()) {
                    add(
                        TaskListSection(
                            id = "today_evening",
                            tasks = eveningItems,
                            onReorderSection = viewModel::reorderTasks,
                            header = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp, start = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = PratinityaIcons.NightsStay,
                                        contentDescription = null,
                                        tint = PratinityaEveningIndigo,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "This Evening",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PratinityaEveningIndigo
                                    )
                                }
                            }
                        )
                    )
                }
            }
        }
    )

    if (showOverdueReviewSheet && overdueTasks.isNotEmpty()) {
        OverdueReviewSheet(
            overdueTasks = overdueTasks,
            currentMinuteOfDay = currentMinuteOfDay,
            onMoveToToday = { task, startMins, endMins ->
                viewModel.moveTaskToDate(
                    task = task,
                    epochDay = todayEpochDay,
                    startTimeMinutes = startMins,
                    endTimeMinutes = endMins
                )
            },
            onMoveToTomorrow = { task -> viewModel.moveTaskToDate(task, todayEpochDay + 1L) },
            onMoveToSomeday = { task -> viewModel.moveTaskToSomeday(task) },
            onMarkDone = { task -> viewModel.toggleComplete(task) },
            onDismiss = { showOverdueReviewSheet = false }
        )
    }
}

@Composable
private fun TodayModeSwitchPill(
    mode: TodayViewMode,
    onSelect: (TodayViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        shape = CircleShape,
        modifier = modifier.padding(end = 2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(2.dp)
        ) {
            TodayViewMode.entries.forEach { option ->
                val selected = option == mode
                Surface(
                    color = if (selected) PratinityaBlue else Color.Transparent,
                    shape = CircleShape,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onSelect(option) }
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayZeroCelebrationBanner(
    completedCount: Int,
    modifier: Modifier = Modifier
) {
    val isEInk = LocalIsEInkTheme.current
    val accent = if (isEInk) MaterialTheme.colorScheme.primary else PratinityaLogbookGreen

    Surface(
        color = if (isEInk) MaterialTheme.colorScheme.surface else accent.copy(alpha = 0.11f),
        shape = RoundedCornerShape(16.dp),
        border = if (isEInk) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (isEInk) 0.10f else 0.18f))
            ) {
                Icon(
                    imageVector = PratinityaIcons.Sparkles,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "All done for today",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$completedCount ${if (completedCount == 1) "task" else "tasks"} completed · enjoy the rest of your day",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
