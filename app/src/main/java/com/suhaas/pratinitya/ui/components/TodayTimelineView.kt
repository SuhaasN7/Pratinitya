package com.suhaas.pratinitya.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhaas.pratinitya.domain.model.Priority
import com.suhaas.pratinitya.domain.model.Task
import com.suhaas.pratinitya.domain.timeline.DayTimelineSnapshot
import com.suhaas.pratinitya.domain.timeline.TimelineBlock
import com.suhaas.pratinitya.domain.timeline.TimelineEntry
import com.suhaas.pratinitya.domain.timeline.TimelineGap
import com.suhaas.pratinitya.domain.timeline.TodayTimelineEngine
import com.suhaas.pratinitya.ui.icons.PratinityaIcons
import com.suhaas.pratinitya.ui.screens.formatTimeMinutes
import com.suhaas.pratinitya.ui.theme.GoogleSansFontFamily
import com.suhaas.pratinitya.ui.theme.LocalIsEInkTheme
import com.suhaas.pratinitya.ui.theme.PratinityaMotion
import com.suhaas.pratinitya.ui.theme.PratinityaBlue
import com.suhaas.pratinitya.ui.theme.PratinityaDarkBlue
import com.suhaas.pratinitya.ui.theme.PratinityaTodayYellow
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timelineDateHeaderFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)

private val TIMELINE_TIME_GUTTER_WIDTH = 54.dp
private val TIMELINE_CONNECTOR_WIDTH = 34.dp
private val TIMELINE_RAIL_X = 9.dp
private val TIMELINE_FORK_X = 20.dp
private val TIMELINE_STAGGER_INDENT = 14.dp
private val TIMELINE_ANCHOR_Y_OFFSET = 22.dp

internal sealed interface TimelineRenderItem {
    data class SlotGroup(val startMinutes: Int, val blocks: List<TimelineBlock>) : TimelineRenderItem
    data class Gap(val gap: TimelineGap) : TimelineRenderItem
    data class NowMarker(val minuteOfDay: Int) : TimelineRenderItem
}

internal fun groupTimelineEntriesForSpine(
    entries: List<TimelineEntry>,
    isToday: Boolean = false,
    currentMinuteOfDay: Int = 0
): List<TimelineRenderItem> {
    val result = mutableListOf<TimelineRenderItem>()
    var idx = 0
    while (idx < entries.size) {
        when (val entry = entries[idx]) {
            is TimelineEntry.Gap -> {
                result.add(TimelineRenderItem.Gap(entry.gap))
                idx++
            }
            is TimelineEntry.Block -> {
                val startMins = entry.block.startMinutes
                val grouped = mutableListOf(entry.block)
                idx++
                while (idx < entries.size) {
                    val next = entries[idx]
                    if (next is TimelineEntry.Block && next.block.startMinutes == startMins) {
                        grouped.add(next.block)
                        idx++
                    } else {
                        break
                    }
                }
                result.add(TimelineRenderItem.SlotGroup(startMinutes = startMins, blocks = grouped))
            }
        }
    }

    // Insert the horizontal "Now" marker on Today when there are timed tasks and no active Up Now card
    val hasActiveUpNow = entries.any { it is TimelineEntry.Block && it.block.isNow && !it.block.task.isCompleted }
    if (isToday && result.isNotEmpty() && !hasActiveUpNow) {
        val insertIdx = result.indexOfFirst { item ->
            when (item) {
                is TimelineRenderItem.SlotGroup -> item.startMinutes >= currentMinuteOfDay
                is TimelineRenderItem.Gap -> item.gap.endMinutes > currentMinuteOfDay
                is TimelineRenderItem.NowMarker -> false
            }
        }
        val marker = TimelineRenderItem.NowMarker(currentMinuteOfDay)
        if (insertIdx < 0) {
            result.add(marker)
        } else {
            result.add(insertIdx, marker)
        }
    }

    return result
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayTimelineContent(
    snapshot: DayTimelineSnapshot,
    todayEpochDay: Long,
    overdueCount: Int,
    onOpenOverdueReview: () -> Unit,
    onSelectEpochDay: (Long) -> Unit,
    onTaskClick: (Task) -> Unit,
    onToggleComplete: (Task) -> Unit,
    onSetPriority: (Task, Priority) -> Unit,
    onOpenFocusTimerForBlock: (Task, Int?) -> Unit,
    onPlanInGap: (startMinutes: Int, endMinutes: Int) -> Unit,
    onQuickAddForDay: () -> Unit,
    onScheduleUntimedTask: (Task, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isToday = snapshot.epochDay == todayEpochDay
    val isTomorrow = snapshot.epochDay == todayEpochDay + 1L
    val isYesterday = snapshot.epochDay == todayEpochDay - 1L

    var unscheduledExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var schedulingTask by remember { mutableStateOf<Task?>(null) }

    val dateObj = remember(snapshot.epochDay) { LocalDate.ofEpochDay(snapshot.epochDay) }
    val dateLabel = remember(snapshot.epochDay, todayEpochDay) {
        val formatted = dateObj.format(timelineDateHeaderFormatter)
        when {
            isToday -> "Today · $formatted"
            isTomorrow -> "Tomorrow · $formatted"
            isYesterday -> "Yesterday · $formatted"
            else -> formatted
        }
    }

    val loadSummary = remember(snapshot.totalPlannedMinutes, snapshot.unscheduledTasks.size) {
        buildList {
            if (snapshot.totalPlannedMinutes > 0) {
                add("${TodayTimelineEngine.formatDurationShort(snapshot.totalPlannedMinutes)} planned")
            }
            val openUntimed = snapshot.unscheduledTasks.count { !it.isCompleted }
            if (openUntimed > 0) {
                add("$openUntimed untimed")
            }
        }.joinToString(" · ")
    }

    val renderItems = remember(snapshot.entries, isToday, snapshot.currentMinuteOfDay) {
        groupTimelineEntriesForSpine(
            entries = snapshot.entries,
            isToday = isToday,
            currentMinuteOfDay = snapshot.currentMinuteOfDay
        )
    }

    val timelineListState = rememberLazyListState()
    LazyColumn(
        state = timelineListState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
        modifier = modifier
            .fillMaxSize()
            .lazyColumnScrollbar(timelineListState, alwaysVisibleWhenScrollable = false)
    ) {
        // 1. Compact Day Switcher + Load pill
        item(key = "timeline_day_bar") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = CircleShape
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { onSelectEpochDay(snapshot.epochDay - 1L) }
                        ) {
                            Icon(
                                imageVector = PratinityaIcons.ChevronLeft,
                                contentDescription = "Previous day",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showDatePicker = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { onSelectEpochDay(snapshot.epochDay + 1L) }
                        ) {
                            Icon(
                                imageVector = PratinityaIcons.ChevronLeft,
                                contentDescription = "Next day",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer { rotationZ = 180f }
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                if (!isToday) {
                    Surface(
                        color = PratinityaBlue.copy(alpha = 0.13f),
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onSelectEpochDay(todayEpochDay) }
                    ) {
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = PratinityaBlue,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                } else if (loadSummary.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = loadSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // 2. Quiet Overdue Review Banner (only visible on Today when overdue tasks exist)
        if (isToday && overdueCount > 0) {
            item(key = "timeline_overdue_banner") {
                OverdueReviewBanner(
                    overdueCount = overdueCount,
                    onClick = onOpenOverdueReview,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
        }

        // 3. Collapsible Unscheduled Tray (untimed tasks for this day)
        if (snapshot.unscheduledTasks.isNotEmpty()) {
            item(key = "timeline_unscheduled_tray") {
                Box(modifier = Modifier.padding(bottom = 8.dp)) {
                    UnscheduledDayTray(
                        tasks = snapshot.unscheduledTasks,
                        expanded = unscheduledExpanded,
                        onToggleExpanded = { unscheduledExpanded = !unscheduledExpanded },
                        onTaskClick = onTaskClick,
                        onToggleComplete = onToggleComplete,
                        onSetPriority = onSetPriority,
                        onPickTimeForTask = { task -> schedulingTask = task }
                    )
                }
            }
        }

        // 4. Minimal Pulse Spine entries (Grouped Time Slots + Free-Time Gap Pills + Live Now Line)
        if (renderItems.isNotEmpty()) {
            itemsIndexed(
                items = renderItems,
                key = { idx, item ->
                    when (item) {
                        is TimelineRenderItem.SlotGroup ->
                            "slot_${item.startMinutes}_${item.blocks.first().task.id}"
                        is TimelineRenderItem.Gap ->
                            "gap_${item.gap.startMinutes}_${item.gap.endMinutes}_$idx"
                        is TimelineRenderItem.NowMarker ->
                            "now_marker"
                    }
                }
            ) { index, item ->
                val isFirst = index == 0
                val isLast = index == renderItems.lastIndex
                when (item) {
                    is TimelineRenderItem.NowMarker -> {
                        TimelineNowRow(
                            minuteOfDay = item.minuteOfDay,
                            isFirst = isFirst,
                            isLast = isLast
                        )
                    }

                    is TimelineRenderItem.Gap -> {
                        TimelineGapRow(
                            gap = item.gap,
                            onPlanClick = {
                                val endSuggested = (item.gap.startMinutes + 45)
                                    .coerceAtMost(item.gap.endMinutes)
                                onPlanInGap(item.gap.startMinutes, endSuggested)
                            }
                        )
                    }

                    is TimelineRenderItem.SlotGroup -> {
                        TimelineSlotGroupRow(
                            startMinutes = item.startMinutes,
                            blocks = item.blocks,
                            isFirst = isFirst,
                            isLast = isLast,
                            onTaskClick = onTaskClick,
                            onToggleComplete = onToggleComplete,
                            onSelectPriority = onSetPriority,
                            onOpenFocus = onOpenFocusTimerForBlock
                        )
                    }
                }
            }
        } else if (snapshot.unscheduledTasks.isEmpty()) {
            // Calm empty day prompt
            item(key = "timeline_empty_day") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp)
                    ) {
                        Icon(
                            imageVector = PratinityaIcons.Schedule,
                            contentDescription = null,
                            tint = PratinityaBlue.copy(alpha = 0.7f),
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = when {
                                isToday -> "Your timeline for today is clear"
                                isTomorrow -> "Nothing planned for tomorrow yet"
                                else -> "No tasks planned for ${dateObj.format(timelineDateHeaderFormatter)}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Add a task with a time (e.g. \"Gym 7am\") to place it on your timeline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Button(
                            onClick = onQuickAddForDay,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PratinityaBlue,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = PratinityaIcons.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isTomorrow) "Plan Tomorrow" else "Add Task",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        } else {
            // Only untimed tasks exist for this day — subtle hint to place them on the timeline
            item(key = "timeline_only_untimed_hint") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = PratinityaIcons.Schedule,
                            contentDescription = null,
                            tint = PratinityaBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Expand Unscheduled above and tap + Time to block tasks on your timeline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = Task.epochDayToUtcMillis(snapshot.epochDay)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onSelectEpochDay(Task.utcMillisToEpochDay(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Go", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    val pendingTask = schedulingTask
    if (pendingTask != null) {
        val defaultMinutes = pendingTask.scheduledTimeMinutes ?: (9 * 60)
        SimpleTimePickerDialog(
            initialHour = (defaultMinutes / 60).coerceIn(0, 23),
            initialMinute = (defaultMinutes % 60).coerceIn(0, 59),
            title = "Schedule Time",
            confirmLabel = "Schedule",
            onDismiss = { schedulingTask = null },
            onConfirm = { hour, minute ->
                onScheduleUntimedTask(pendingTask, hour * 60 + minute)
                schedulingTask = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnscheduledDayTray(
    tasks: List<Task>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onTaskClick: (Task) -> Unit,
    onToggleComplete: (Task) -> Unit,
    onSetPriority: (Task, Priority) -> Unit,
    onPickTimeForTask: (Task) -> Unit
) {
    val openCount = remember(tasks) { tasks.count { !it.isCompleted } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            onClick = onToggleExpanded,
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            shadowElevation = if (LocalIsEInkTheme.current) 0.dp else 1.5.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(PratinityaTodayYellow)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Unscheduled",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = CircleShape
                ) {
                    Text(
                        text = openCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (expanded) "Hide" else "Show",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(PratinityaMotion.emphasizedTween(220)) + fadeIn(),
            exit = shrinkVertically(PratinityaMotion.emphasizedTween(180)) + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                tasks.forEach { task ->
                    val accent = task.resolveTimelineAccentColor()
                    var showPriorityMenu by remember(task.id) { mutableStateOf(false) }
                    Surface(
                        onClick = { onTaskClick(task) },
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        shadowElevation = if (LocalIsEInkTheme.current) 0.dp else 1.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            CircularCheckbox(
                                checked = task.isCompleted,
                                onCheckedChange = { onToggleComplete(task) },
                                uncheckedBorderColor = accent,
                                checkedFillColor = accent
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                AnimatedStrikeTitle(
                                    text = task.title,
                                    completed = task.isCompleted
                                )
                                val origin = task.project?.title ?: task.area?.title
                                if (task.priority != Priority.NONE || task.tags.isNotEmpty() || origin != null) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        if (task.priority != Priority.NONE) {
                                            Box {
                                                PriorityPill(
                                                    priority = task.priority,
                                                    onClick = { showPriorityMenu = true }
                                                )
                                                PriorityMenu(
                                                    expanded = showPriorityMenu,
                                                    selectedPriority = task.priority,
                                                    onSelectPriority = { p ->
                                                        onSetPriority(task, p)
                                                        showPriorityMenu = false
                                                    },
                                                    onDismiss = { showPriorityMenu = false }
                                                )
                                            }
                                        }
                                        task.tags.forEach { tag ->
                                            TagPill(name = tag.name)
                                        }
                                        if (origin != null) {
                                            Text(
                                                text = origin,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (task.project != null) accent else MaterialTheme.colorScheme.secondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            if (!task.isCompleted) {
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = PratinityaBlue.copy(alpha = 0.12f),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { onPickTimeForTask(task) }
                                ) {
                                    Text(
                                        text = "+ Time",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PratinityaBlue,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun resolveMainSpineBlue(): Color {
    if (LocalIsEInkTheme.current) return MaterialTheme.colorScheme.outline
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) PratinityaDarkBlue else PratinityaBlue
}

@Composable
private fun TimelineNowRow(
    minuteOfDay: Int,
    isFirst: Boolean,
    isLast: Boolean
) {
    val isEInk = LocalIsEInkTheme.current
    val spineBlue = resolveMainSpineBlue()

    val topPad = if (isFirst) 0.dp else 2.dp
    val bottomPad = if (isLast) 0.dp else 10.dp

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val railX = (TIMELINE_TIME_GUTTER_WIDTH + TIMELINE_RAIL_X).toPx()
                val topPadPx = topPad.toPx()
                val bottomPadPx = bottomPad.toPx()
                val centerY = topPadPx + ((size.height - topPadPx - bottomPadPx) / 2f)
                val railTopY = if (isFirst) centerY else 0f
                val railBottomY = if (isLast) centerY else size.height
                if (railBottomY > railTopY) {
                    drawLine(
                        color = spineBlue.copy(alpha = 0.44f),
                        start = Offset(railX, railTopY),
                        end = Offset(railX, railBottomY),
                        strokeWidth = 2.dp.toPx()
                    )
                }
                // Crisp horizontal "Now" hairline from spine dot across the card column
                drawLine(
                    color = spineBlue.copy(alpha = if (isEInk) 0.9f else 0.72f),
                    start = Offset(railX, centerY),
                    end = Offset(size.width, centerY),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Soft halo + dead-centered blue needle dot
                if (!isEInk) {
                    drawCircle(
                        color = spineBlue.copy(alpha = 0.20f),
                        radius = 7.dp.toPx(),
                        center = Offset(railX, centerY)
                    )
                }
                drawCircle(
                    color = spineBlue,
                    radius = 3.75.dp.toPx(),
                    center = Offset(railX, centerY)
                )
            }
            .padding(top = topPad, bottom = bottomPad)
    ) {
        Box(
            contentAlignment = Alignment.CenterEnd,
            modifier = Modifier
                .width(TIMELINE_TIME_GUTTER_WIDTH)
                .padding(end = 4.dp)
        ) {
            Surface(
                color = if (isEInk) MaterialTheme.colorScheme.surface else spineBlue.copy(alpha = 0.14f),
                shape = CircleShape,
                border = if (isEInk) BorderStroke(1.dp, spineBlue) else null
            ) {
                Text(
                    text = formatTimeMinutes(minuteOfDay),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = GoogleSansFontFamily,
                        fontFeatureSettings = "tnum",
                        fontSize = 10.sp
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = spineBlue,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun TimelineGapRow(
    gap: TimelineGap,
    onPlanClick: () -> Unit
) {
    val spineBlue = resolveMainSpineBlue()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val railX = (TIMELINE_TIME_GUTTER_WIDTH + TIMELINE_RAIL_X).toPx()
                drawLine(
                    color = spineBlue.copy(alpha = 0.44f),
                    start = Offset(railX, 0f),
                    end = Offset(railX, size.height),
                    strokeWidth = 2.dp.toPx()
                )
            }
            .padding(top = 2.dp, bottom = 10.dp)
    ) {
        // Align gap pill cleanly with cards' left edge
        Spacer(Modifier.width(TIMELINE_TIME_GUTTER_WIDTH + TIMELINE_CONNECTOR_WIDTH))
        Surface(
            color = Color.Transparent,
            shape = CircleShape,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
            ),
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onPlanClick)
        ) {
            Text(
                text = "${TodayTimelineEngine.formatDurationShort(gap.durationMinutes)} free · + Plan",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineSlotGroupRow(
    startMinutes: Int,
    blocks: List<TimelineBlock>,
    isFirst: Boolean,
    isLast: Boolean,
    onTaskClick: (Task) -> Unit,
    onToggleComplete: (Task) -> Unit,
    onSelectPriority: (Task, Priority) -> Unit,
    onOpenFocus: (Task, Int?) -> Unit
) {
    val isEInk = LocalIsEInkTheme.current
    val spineBlue = resolveMainSpineBlue()
    val activeBlock = blocks.firstOrNull { it.isNow && !it.task.isCompleted }
    val isSingle = blocks.size == 1
    val isIndented = isSingle && blocks.first().isStaggeredOverlap

    // Spine dot color: single task -> task's project accent; multi-task -> active task accent,
    // shared project accent if all share one project, otherwise calm Pratinitya Blue.
    val activeAccent = activeBlock?.task?.resolveTimelineAccentColor()
    val firstAccent = blocks.first().task.resolveTimelineAccentColor()
    val sharedProjectId = blocks.first().task.projectId
    val allShareProject = sharedProjectId != null && blocks.all { it.task.projectId == sharedProjectId }
    val dotColor = when {
        isSingle -> firstAccent
        activeAccent != null -> activeAccent
        allShareProject -> firstAccent
        else -> spineBlue
    }
    val timeLabelColor = activeAccent ?: MaterialTheme.colorScheme.secondary

    val pulseScale = if (activeBlock != null && !isEInk) {
        val infinite = rememberInfiniteTransition(label = "nowDotPulse")
        infinite.animateFloat(
            initialValue = 1f,
            targetValue = 1.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500),
                repeatMode = RepeatMode.Restart
            ),
            label = "nowDotScale"
        ).value
    } else {
        1f
    }
    val pulseAlpha = if (activeBlock != null && !isEInk) {
        ((1.85f - pulseScale) / 0.85f * 0.45f).coerceIn(0f, 0.45f)
    } else {
        0f
    }

    var rowTopInRoot by remember { mutableFloatStateOf(0f) }
    val cardTopsInRoot = remember(blocks.size) {
        mutableStateListOf<Float>().apply { repeat(blocks.size) { add(Float.NaN) } }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                rowTopInRoot = coords.positionInRoot().y
            }
            .drawBehind {
                val railX = (TIMELINE_TIME_GUTTER_WIDTH + TIMELINE_RAIL_X).toPx()
                val forkX = (TIMELINE_TIME_GUTTER_WIDTH + TIMELINE_FORK_X).toPx()
                val cardLeftX = (
                    TIMELINE_TIME_GUTTER_WIDTH + TIMELINE_CONNECTOR_WIDTH +
                        if (isIndented) TIMELINE_STAGGER_INDENT else 0.dp
                    ).toPx()
                val anchorOffsetPx = TIMELINE_ANCHOR_Y_OFFSET.toPx()
                val railColor = spineBlue.copy(alpha = 0.44f)
                val connectorColor = spineBlue.copy(alpha = 0.46f)
                val railStroke = 2.dp.toPx()
                val branchStroke = 1.75.dp.toPx()
                val cornerRadius = 7.dp.toPx()

                val anchors = List(blocks.size) { idx ->
                    val top = cardTopsInRoot.getOrNull(idx) ?: Float.NaN
                    if (!top.isNaN()) {
                        (top - rowTopInRoot + anchorOffsetPx).coerceIn(0f, size.height)
                    } else {
                        anchorOffsetPx
                    }
                }
                val firstY = anchors.first()

                // 1. Straight unbroken blue main spine rail
                val railTopY = if (isFirst) firstY else 0f
                val railBottomY = if (isLast) firstY else size.height
                if (railBottomY > railTopY) {
                    drawLine(
                        color = railColor,
                        start = Offset(railX, railTopY),
                        end = Offset(railX, railBottomY),
                        strokeWidth = railStroke
                    )
                }

                // 2. Direct horizontal connector from spine dot to first card
                drawLine(
                    color = connectorColor,
                    start = Offset(railX, firstY),
                    end = Offset(cardLeftX, firstY),
                    strokeWidth = branchStroke,
                    cap = StrokeCap.Round
                )

                // 3. Smooth rounded branch elbows to additional cards sharing this start time
                if (anchors.size > 1 && cardTopsInRoot.none { it.isNaN() }) {
                    val lastY = anchors.last()
                    val safeR = cornerRadius.coerceAtMost(((lastY - firstY) / 2f).coerceAtLeast(1f))
                    val trunkPath = Path().apply {
                        moveTo(forkX, firstY)
                        lineTo(forkX, (lastY - safeR).coerceAtLeast(firstY))
                        quadraticTo(forkX, lastY, forkX + safeR, lastY)
                        lineTo(cardLeftX, lastY)
                    }
                    drawPath(
                        path = trunkPath,
                        color = connectorColor,
                        style = Stroke(width = branchStroke, cap = StrokeCap.Round)
                    )
                    for (k in 1 until anchors.lastIndex) {
                        val midY = anchors[k]
                        val midR = cornerRadius.coerceAtMost(((midY - firstY) / 2f).coerceAtLeast(1f))
                        val branchPath = Path().apply {
                            moveTo(forkX, (midY - midR).coerceAtLeast(firstY))
                            quadraticTo(forkX, midY, forkX + midR, midY)
                            lineTo(cardLeftX, midY)
                        }
                        drawPath(
                            path = branchPath,
                            color = connectorColor,
                            style = Stroke(width = branchStroke, cap = StrokeCap.Round)
                        )
                    }
                }

                // 4. Dead-centered spine dot (with live breathing pulse when Up Now)
                if (activeBlock != null && !isEInk) {
                    drawCircle(
                        color = dotColor.copy(alpha = pulseAlpha),
                        radius = 4.75.dp.toPx() * pulseScale,
                        center = Offset(railX, firstY)
                    )
                }
                drawCircle(
                    color = dotColor,
                    radius = 4.75.dp.toPx(),
                    center = Offset(railX, firstY)
                )
            }
            .padding(bottom = if (isLast) 0.dp else 10.dp)
    ) {
        // Left: single crisp tabular start time (+ duration if single block)
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier
                .width(TIMELINE_TIME_GUTTER_WIDTH)
                .padding(top = 12.dp, end = 4.dp)
        ) {
            Text(
                text = formatTimeMinutes(startMinutes),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = GoogleSansFontFamily,
                    fontFeatureSettings = "tnum",
                    fontSize = 11.sp
                ),
                fontWeight = FontWeight.SemiBold,
                color = timeLabelColor,
                maxLines = 1
            )
            if (isSingle) {
                blocks.first().durationMinutes?.let { duration ->
                    Text(
                        text = TodayTimelineEngine.formatDurationShort(duration),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = GoogleSansFontFamily,
                            fontFeatureSettings = "tnum",
                            fontSize = 10.sp
                        ),
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                }
            }
        }

        // Reserved connector gutter (+ subtle indent for staggered overlap blocks)
        Spacer(
            Modifier.width(
                TIMELINE_CONNECTOR_WIDTH + if (isIndented) TIMELINE_STAGGER_INDENT else 0.dp
            )
        )

        // Right: full-width borderless floating card(s) (only Up Now card carries its Project-colored border)
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            blocks.forEachIndexed { idx, block ->
                TimelineTaskCard(
                    block = block,
                    showDurationInSubtitle = !isSingle,
                    onTaskClick = { onTaskClick(block.task) },
                    onToggleComplete = { onToggleComplete(block.task) },
                    onSelectPriority = { priority -> onSelectPriority(block.task, priority) },
                    onOpenFocus = { suggestedMinutes -> onOpenFocus(block.task, suggestedMinutes) },
                    modifier = Modifier.onGloballyPositioned { coords ->
                        val topY = coords.positionInRoot().y
                        if (idx < cardTopsInRoot.size && cardTopsInRoot[idx] != topY) {
                            cardTopsInRoot[idx] = topY
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineTaskCard(
    block: TimelineBlock,
    showDurationInSubtitle: Boolean,
    onTaskClick: () -> Unit,
    onToggleComplete: () -> Unit,
    onSelectPriority: (Priority) -> Unit,
    onOpenFocus: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val task = block.task
    val isEInk = LocalIsEInkTheme.current
    val taskAccent = task.resolveTimelineAccentColor()
    var showPriorityMenu by remember(task.id) { mutableStateOf(false) }

    val cardAlpha by animateFloatAsState(
        targetValue = if (task.isCompleted) 0.65f else 1f,
        animationSpec = PratinityaMotion.emphasizedTween(220),
        label = "timelineCardAlpha"
    )

    Surface(
        onClick = onTaskClick,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        shadowElevation = if (isEInk) 0.dp else 1.5.dp,
        border = when {
            block.isNow && !task.isCompleted -> BorderStroke(1.25.dp, taskAccent.copy(alpha = 0.55f))
            isEInk -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            else -> null
        },
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = cardAlpha }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Check circle keeps its OWN accent color on completion (never turns forced green)
                CircularCheckbox(
                    checked = task.isCompleted,
                    onCheckedChange = onToggleComplete,
                    uncheckedBorderColor = taskAccent,
                    checkedFillColor = taskAccent
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    AnimatedStrikeTitle(
                        text = task.title,
                        completed = task.isCompleted
                    )
                    val rangeLabel = if (block.endMinutes != null) {
                        "${formatTimeMinutes(block.startMinutes)} – ${formatTimeMinutes(block.endMinutes)}"
                    } else {
                        formatTimeMinutes(block.startMinutes)
                    }
                    val metaParts = buildList {
                        add(rangeLabel)
                        if (showDurationInSubtitle && block.durationMinutes != null) {
                            add(TodayTimelineEngine.formatDurationShort(block.durationMinutes))
                        }
                        if (block.overlapMinutes > 0) {
                            add("${TodayTimelineEngine.formatDurationShort(block.overlapMinutes)} overlap")
                        }
                    }.joinToString(" · ")
                    val origin = task.project?.title ?: task.area?.title
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(top = 3.dp)
                    ) {
                        if (task.priority != Priority.NONE) {
                            Box {
                                PriorityPill(
                                    priority = task.priority,
                                    onClick = { showPriorityMenu = true }
                                )
                                PriorityMenu(
                                    expanded = showPriorityMenu,
                                    selectedPriority = task.priority,
                                    onSelectPriority = { p ->
                                        onSelectPriority(p)
                                        showPriorityMenu = false
                                    },
                                    onDismiss = { showPriorityMenu = false }
                                )
                            }
                        }
                        task.tags.forEach { tag ->
                            TagPill(name = tag.name)
                        }
                        Text(
                            text = if (origin != null) "$metaParts · " else metaParts,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (origin != null) {
                            Text(
                                text = origin,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (task.project != null) FontWeight.Medium else FontWeight.Normal,
                                color = if (task.project != null) taskAccent else MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Hide redundant clock icon on the active "Up Now" card (which already shows Focus Xm)
                if (!task.isCompleted && !block.isNow) {
                    AnimatedIconButton(
                        onClick = { onOpenFocus(block.durationMinutes) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = PratinityaIcons.Schedule,
                            contentDescription = "Open focus timer",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Active "Up Now" footer unified in the task's own Project accent color
            val remainingMinutes = block.remainingMinutes
            AnimatedVisibility(
                visible = block.isNow && !task.isCompleted && remainingMinutes != null,
                enter = expandVertically(PratinityaMotion.emphasizedTween(220)) + fadeIn(),
                exit = shrinkVertically(PratinityaMotion.emphasizedTween(180)) + fadeOut()
            ) {
                val safeRemaining = remainingMinutes ?: 0
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 9.dp)
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(block.elapsedFraction.coerceIn(0.04f, 1f))
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(taskAccent)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "● Up Now · ${TodayTimelineEngine.formatDurationShort(safeRemaining)} left",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = taskAccent,
                            modifier = Modifier.weight(1f)
                        )
                        val pillTextColor = if (taskAccent.luminance() > 0.55f) Color(0xFF1A1A1A) else Color.White
                        Surface(
                            color = taskAccent,
                            shape = CircleShape,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onOpenFocus(safeRemaining) }
                        ) {
                            Text(
                                text = "Focus ${TodayTimelineEngine.formatDurationShort(safeRemaining)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = pillTextColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Smooth left-to-right animated strike-through on task completion with zero page blink.
 */
@Composable
fun AnimatedStrikeTitle(
    text: String,
    completed: Boolean,
    modifier: Modifier = Modifier
) {
    val strikeProgress by animateFloatAsState(
        targetValue = if (completed) 1f else 0f,
        animationSpec = PratinityaMotion.emphasizedTween(240),
        label = "strikeProgress"
    )
    val textColor = if (completed) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = textColor,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.drawWithContent {
            drawContent()
            if (strikeProgress > 0.01f) {
                val y = size.height * 0.52f
                drawLine(
                    color = textColor.copy(alpha = 0.72f),
                    start = Offset(0f, y),
                    end = Offset(size.width * strikeProgress, y),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    )
}

@Composable
private fun Task.resolveTimelineAccentColor(): Color {
    if (LocalIsEInkTheme.current) return MaterialTheme.colorScheme.primary
    // Only Projects carry accent color — Areas and standalone tasks stay calm Pratinitya Blue.
    project?.resolvedColor()?.let { return it }
    return resolveMainSpineBlue()
}
