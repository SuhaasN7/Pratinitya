package com.suhaas.pratinitya.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.suhaas.pratinitya.ui.icons.PratinityaIcons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.suhaas.pratinitya.domain.model.Priority
import com.suhaas.pratinitya.domain.model.ScheduleBucket
import com.suhaas.pratinitya.domain.model.Task
import com.suhaas.pratinitya.domain.model.TaskStatus
import com.suhaas.pratinitya.ui.screens.formatCompactDuration
import com.suhaas.pratinitya.ui.screens.formatEpochDay
import com.suhaas.pratinitya.ui.screens.formatTimeMinutes
import com.suhaas.pratinitya.ui.theme.LocalAppPreferences
import com.suhaas.pratinitya.ui.theme.LocalIsEInkTheme
import com.suhaas.pratinitya.ui.theme.PriorityHighColor
import com.suhaas.pratinitya.ui.theme.PriorityLowColor
import com.suhaas.pratinitya.ui.theme.PriorityMediumColor
import com.suhaas.pratinitya.ui.theme.PratinityaMotion
import com.suhaas.pratinitya.ui.theme.PratinityaAnytimeTeal
import com.suhaas.pratinitya.ui.theme.PratinityaBlue
import com.suhaas.pratinitya.ui.theme.PratinityaDeadlineRed
import com.suhaas.pratinitya.ui.theme.PratinityaEveningIndigo
import com.suhaas.pratinitya.ui.theme.PratinityaSomedayAmber
import com.suhaas.pratinitya.ui.theme.PratinityaTodayYellow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

fun Priority.flagIcon(): ImageVector =
    if (this == Priority.NONE) PratinityaIcons.FlagOutlined else PratinityaIcons.Flag

@Composable
fun Priority.displayColor(): Color {
    if (LocalIsEInkTheme.current) {
        return when (this) {
            Priority.HIGH -> Color.Black
            Priority.MEDIUM -> Color(0xFF2B2B2B)
            Priority.LOW -> Color(0xFF555555)
            Priority.NONE -> MaterialTheme.colorScheme.secondary
        }
    }
    return when (this) {
        Priority.HIGH -> PriorityHighColor
        Priority.MEDIUM -> PriorityMediumColor
        Priority.LOW -> PriorityLowColor
        Priority.NONE -> MaterialTheme.colorScheme.secondary
    }
}

fun ScheduleBucket.displayLabel(): String = when (this) {
    ScheduleBucket.INBOX -> "Inbox"
    ScheduleBucket.TODAY -> "Today"
    ScheduleBucket.EVENING -> "This Evening"
    ScheduleBucket.SCHEDULED -> "Scheduled"
    ScheduleBucket.ANYTIME -> "No date"
    ScheduleBucket.SOMEDAY -> "Someday"
}

@Composable
fun ScheduleBucket.accentColor(): Color {
    if (LocalIsEInkTheme.current) {
        return MaterialTheme.colorScheme.primary
    }
    return when (this) {
        ScheduleBucket.INBOX -> PratinityaBlue
        ScheduleBucket.TODAY -> PratinityaTodayYellow
        ScheduleBucket.EVENING -> PratinityaEveningIndigo
        ScheduleBucket.SCHEDULED -> PriorityHighColor
        ScheduleBucket.ANYTIME -> PratinityaAnytimeTeal
        ScheduleBucket.SOMEDAY -> PratinityaSomedayAmber
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableTaskRow(
    task: Task,
    showBelongsToBadge: Boolean = true,
    isDragging: Boolean = false,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    confirmBeforeDelete: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onTaskClick: () -> Unit,
    onToggleComplete: () -> Unit,
    onSelectPriority: (Priority) -> Unit,
    onStartFocus: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnDelete by rememberUpdatedState(onDelete)
    val currentSelectionMode by rememberUpdatedState(selectionMode)
    val currentIsDragging by rememberUpdatedState(isDragging)
    val currentConfirmBeforeDelete by rememberUpdatedState(confirmBeforeDelete)
    val density = LocalDensity.current
    val swipeScope = rememberCoroutineScope()
    val minTriggerPx = with(density) { 96.dp.toPx() }
    var rowWidthPx by remember { mutableFloatStateOf(0f) }

    // Strictly left-only swipe-to-delete: never claims or consumes rightward drags so
    // ModalNavigationDrawer can open smoothly when swiping right starting on any task card.
    val swipeOffsetX = remember(task.id, task.updatedAt) { Animatable(0f) }
    var deleteDispatched by remember(task.id, task.updatedAt) { mutableStateOf(false) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val deleteDirSign = if (isRtl) 1f else -1f

    val triggerThresholdPx = maxOf(rowWidthPx * 0.28f, minTriggerPx)
    val signedSwipeProgress = swipeOffsetX.value * deleteDirSign
    val isSwipingToDelete = signedSwipeProgress > 2f
    val isTriggered = signedSwipeProgress >= triggerThresholdPx

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { rowWidthPx = it.width.toFloat() }
            .pointerInput(task.id, task.updatedAt, isRtl) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (currentSelectionMode || currentIsDragging || deleteDispatched) return@awaitEachGesture
                    val pointerId = down.id
                    var swipeActive = false
                    var lastX = down.position.x
                    var localOffsetPx = 0f
                    var committedDelete = false

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                val isCleanRelease = event.type == PointerEventType.Release && !change.isConsumed
                                if (swipeActive && isCleanRelease) {
                                    change.consume()
                                    val shouldTrigger = (localOffsetPx * deleteDirSign) >=
                                        maxOf(rowWidthPx * 0.28f, minTriggerPx)
                                    if (shouldTrigger) {
                                        if (currentConfirmBeforeDelete) {
                                            currentOnDelete()
                                        } else if (!deleteDispatched) {
                                            deleteDispatched = true
                                            committedDelete = true
                                            val targetX = deleteDirSign * rowWidthPx.coerceAtLeast(300f)
                                            swipeScope.launch {
                                                swipeOffsetX.animateTo(targetX, tween(160))
                                                currentOnDelete()
                                            }
                                        }
                                    }
                                }
                                break
                            }

                            if (!swipeActive) {
                                if (change.isConsumed || currentSelectionMode || currentIsDragging) break
                                val dx = change.position.x - down.position.x
                                val dy = change.position.y - down.position.y
                                val progressDx = dx * deleteDirSign
                                // Opposite horizontal direction (drawer open) or vertical scroll ->
                                // exit immediately without consuming so Drawer & LazyColumn handle natively.
                                if (progressDx < -touchSlop || abs(dy) > touchSlop) {
                                    break
                                }
                                if (progressDx > touchSlop && abs(dx) > abs(dy) * 1.15f) {
                                    swipeActive = true
                                    lastX = change.position.x
                                    change.consume()
                                }
                            } else {
                                val deltaX = change.position.x - lastX
                                lastX = change.position.x
                                change.consume()
                                val maxTravel = rowWidthPx.coerceAtLeast(300f)
                                localOffsetPx = if (isRtl) {
                                    (localOffsetPx + deltaX).coerceIn(0f, maxTravel)
                                } else {
                                    (localOffsetPx + deltaX).coerceIn(-maxTravel, 0f)
                                }
                                val targetSnap = localOffsetPx
                                swipeScope.launch { swipeOffsetX.snapTo(targetSnap) }
                            }
                        }
                    } finally {
                        if (!committedDelete && (swipeActive || swipeOffsetX.value != 0f)) {
                            swipeScope.launch {
                                swipeOffsetX.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 520f))
                            }
                        }
                    }
                }
            }
    ) {
        if (isSwipingToDelete) {
            val bgColor by animateColorAsState(
                targetValue = if (isTriggered)
                    PriorityHighColor.copy(alpha = 0.16f)
                else
                    Color.Transparent,
                animationSpec = PratinityaMotion.emphasizedTween(PratinityaMotion.DurationFast),
                label = "swipeBgColor"
            )
            val iconScale by animateFloatAsState(
                targetValue = if (isTriggered) 1.22f else 0.85f,
                animationSpec = PratinityaMotion.BouncySpringFloat,
                label = "swipeIconScale"
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = PratinityaIcons.Delete,
                    contentDescription = null,
                    tint = PriorityHighColor,
                    modifier = Modifier.graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
                )
            }
        }

        val isEInk = LocalIsEInkTheme.current
        val rowInteraction = remember { MutableInteractionSource() }
        val isPressed by rowInteraction.collectIsPressedAsState()
        var isTapPushing by remember { mutableStateOf(false) }
        val pushScope = rememberCoroutineScope()
        val currentOnTaskClick by rememberUpdatedState(onTaskClick)

        val cardScale by animateFloatAsState(
            targetValue = if (!isDragging && (isPressed || isTapPushing)) 0.965f else 1f,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 900f),
            label = "taskCardPushScale"
        )
        val cardColor by animateColorAsState(
            targetValue = when {
                isDragging -> MaterialTheme.colorScheme.surfaceContainerHigh
                selectionMode && isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.11f)
                else -> MaterialTheme.colorScheme.surface
            },
            animationSpec = PratinityaMotion.emphasizedTween(150),
            label = "dragCardColor"
        )
        Surface(
            color = cardColor,
            shape = RoundedCornerShape(14.dp),
            shadowElevation = if (isDragging || isEInk || (selectionMode && isSelected)) 0.dp else 1.5.dp,
            border = when {
                isEInk && selectionMode && isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                isEInk -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                else -> null
            },
            modifier = Modifier.graphicsLayer {
                translationX = swipeOffsetX.value
                scaleX = cardScale
                scaleY = cardScale
            }
        ) {
            TaskRowContent(
                task = task,
                showBelongsToBadge = showBelongsToBadge,
                selectionMode = selectionMode,
                isSelected = isSelected,
                onToggleSelect = onToggleSelect,
                rowInteraction = rowInteraction,
                onTaskClick = {
                    if (selectionMode) {
                        onToggleSelect()
                    } else if (!isTapPushing) {
                        pushScope.launch {
                            isTapPushing = true
                            delay(75L)
                            currentOnTaskClick()
                            delay(150L)
                            isTapPushing = false
                        }
                    }
                },
                onToggleComplete = onToggleComplete,
                onSelectPriority = onSelectPriority,
                onStartFocus = onStartFocus
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskRowContent(
    task: Task,
    showBelongsToBadge: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    rowInteraction: MutableInteractionSource,
    onTaskClick: () -> Unit,
    onToggleComplete: () -> Unit,
    onSelectPriority: (Priority) -> Unit,
    onStartFocus: () -> Unit
) {
    var showPriorityMenu by remember { mutableStateOf(false) }
    val isFinished = task.status != TaskStatus.OPEN

    val priorityTint by animateColorAsState(
        targetValue = if (isFinished) MaterialTheme.colorScheme.secondary else task.priority.displayColor(),
        animationSpec = PratinityaMotion.emphasizedTween(PratinityaMotion.DurationFast),
        label = "rowPriorityTint"
    )
    val titleColor by animateColorAsState(
        targetValue = if (isFinished) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
        animationSpec = PratinityaMotion.emphasizedTween(PratinityaMotion.DurationMedium),
        label = "rowTitleColor"
    )
    val rowAlpha by animateFloatAsState(
        targetValue = if (isFinished) 0.58f else 1f,
        animationSpec = PratinityaMotion.emphasizedTween(PratinityaMotion.DurationMedium),
        label = "rowAlpha"
    )
    val titlePopScale = rememberChangePopScale(
        triggerKey = task.status,
        peakScale = if (isFinished) 0.985f else 1.015f
    )
    val flagPopScale = rememberChangePopScale(triggerKey = task.priority, peakScale = 1.28f)

    val hasMetadata = remember(task, showBelongsToBadge) {
        task.priority != Priority.NONE ||
            task.tags.isNotEmpty() ||
            task.notes.isNotBlank() ||
            task.scheduledDateEpochDay != null ||
            task.scheduledTimeMinutes != null ||
            task.endDateEpochDay != null ||
            task.endTimeMinutes != null ||
            task.deadlineEpochDay != null ||
            task.recurrenceRule.isRecurring ||
            task.subtasks.isNotEmpty() ||
            task.reminders.isNotEmpty() ||
            task.attachments.isNotEmpty() ||
            task.totalTrackedSeconds > 0 ||
            (showBelongsToBadge && (task.project != null || task.area != null))
    }

    val compactRows = LocalAppPreferences.current.compactTaskRows
    val leadingCheckboxAlpha by animateFloatAsState(
        targetValue = if (selectionMode) 0.38f else 1f,
        animationSpec = PratinityaMotion.emphasizedTween(150),
        label = "leadingCheckboxAlpha"
    )
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(interactionSource = rowInteraction, indication = ripple(), onClick = onTaskClick)
            .padding(vertical = if (compactRows) 6.dp else 10.dp, horizontal = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .graphicsLayer { alpha = rowAlpha * leadingCheckboxAlpha }
        ) {
            val projectColor = task.project?.resolvedColor()
            CircularCheckbox(
                checked = task.isCompleted,
                onCheckedChange = if (selectionMode) onToggleSelect else onToggleComplete,
                uncheckedBorderColor = projectColor ?: MaterialTheme.colorScheme.secondary,
                checkedFillColor = projectColor
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    alpha = rowAlpha
                    scaleX = titlePopScale
                    scaleY = titlePopScale
                }
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (isFinished) TextDecoration.LineThrough else TextDecoration.None,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            AnimatedVisibility(
                visible = hasMetadata,
                enter = expandVertically(PratinityaMotion.emphasizedTween(180)) + fadeIn(),
                exit = shrinkVertically(PratinityaMotion.emphasizedTween(140)) + fadeOut()
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    if (task.priority != Priority.NONE) {
                        Box {
                            PriorityPill(
                                priority = task.priority,
                                onClick = if (!selectionMode) {
                                    { showPriorityMenu = true }
                                } else {
                                    null
                                }
                            )
                            PriorityMenu(
                                expanded = showPriorityMenu,
                                selectedPriority = task.priority,
                                onSelectPriority = { priority ->
                                    onSelectPriority(priority)
                                    showPriorityMenu = false
                                },
                                onDismiss = { showPriorityMenu = false }
                            )
                        }
                    }
                    task.tags.forEach { tag ->
                        TagPill(name = tag.name)
                    }
                    if (showBelongsToBadge) {
                        val originProj = task.project
                        val originArea = task.area
                        val originLabel = originProj?.title ?: originArea?.title
                        if (originLabel != null) {
                            val originEmoji = originProj?.iconName ?: originArea?.iconName
                            val originColor = originProj?.resolvedColor() ?: originArea?.resolvedColor() ?: MaterialTheme.colorScheme.primary
                            val badgeText = if (!originEmoji.isNullOrBlank()) "$originEmoji $originLabel" else originLabel
                            MetadataBadge(
                                icon = if (!originEmoji.isNullOrBlank()) null else if (originProj != null) PratinityaIcons.ViewAgenda else PratinityaIcons.Folder,
                                text = badgeText,
                                tint = originColor
                            )
                        }
                    }
                    if (task.scheduledDateEpochDay != null || task.scheduledTimeMinutes != null ||
                        task.endDateEpochDay != null || task.endTimeMinutes != null
                    ) {
                        val combined = formatScheduleRangeSummary(
                            scheduleBucket = task.scheduleBucket,
                            startEpochDay = task.scheduledDateEpochDay,
                            startTimeMinutes = task.scheduledTimeMinutes,
                            endEpochDay = task.endDateEpochDay,
                            endTimeMinutes = task.endTimeMinutes,
                            fallbackBucketLabel = false
                        )
                        if (combined.isNotEmpty()) {
                            MetadataBadge(
                                icon = PratinityaIcons.Schedule,
                                text = combined,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (task.deadlineEpochDay != null) {
                        val todayDay = LocalDate.now().toEpochDay()
                        val isOverdue = !isFinished && (
                            task.deadlineEpochDay < todayDay ||
                                (task.deadlineEpochDay == todayDay && task.deadlineTimeMinutes != null &&
                                    task.deadlineTimeMinutes < java.time.LocalTime.now().let { it.hour * 60 + it.minute })
                            )
                        val deadlineText = buildString {
                            append("Due ")
                            append(formatEpochDay(task.deadlineEpochDay))
                            task.deadlineTimeMinutes?.let { append(" · ${formatTimeMinutes(it)}") }
                        }
                        MetadataBadge(
                            icon = PratinityaIcons.Event,
                            text = deadlineText,
                            tint = if (isOverdue) PratinityaDeadlineRed else MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (task.subtasks.isNotEmpty()) {
                        val done = task.subtasks.count { it.isCompleted }
                        MetadataBadge(
                            icon = PratinityaIcons.Checklist,
                            text = "$done/${task.subtasks.size}",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (task.recurrenceRule.isRecurring) {
                        MetadataBadge(
                            icon = PratinityaIcons.Repeat,
                            text = "",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (task.notes.isNotBlank()) {
                        MetadataBadge(
                            icon = PratinityaIcons.Notes,
                            text = "",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (task.reminders.any { it.isEnabled && !it.isTriggered }) {
                        MetadataBadge(
                            icon = PratinityaIcons.NotificationsActive,
                            text = "",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (task.attachments.isNotEmpty()) {
                        MetadataBadge(
                            icon = PratinityaIcons.AttachFile,
                            text = "${task.attachments.size}",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (task.totalTrackedSeconds > 0) {
                        MetadataBadge(
                            icon = PratinityaIcons.Timer,
                            text = formatCompactDuration(task.totalTrackedSeconds),
                            tint = PratinityaAnytimeTeal
                        )
                    }
                }
            }
        }
        if (selectionMode) {
            SelectionCircleIndicator(
                selected = isSelected,
                onClick = onToggleSelect,
                modifier = Modifier.size(36.dp)
            )
        } else if (!isFinished) {
            AnimatedIconButton(
                onClick = onStartFocus,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = PratinityaIcons.Schedule,
                    contentDescription = "Open focus timer",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SelectionCircleIndicator(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fillScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "selectionFillScale"
    )
    val ringColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        },
        animationSpec = PratinityaMotion.emphasizedTween(150),
        label = "selectionRingColor"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(22.dp)
                .border(width = 2.dp, color = ringColor, shape = CircleShape)
        ) {
            if (fillScale > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = fillScale
                            scaleY = fillScale
                        }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
fun PriorityPill(
    priority: Priority,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (priority == Priority.NONE) return
    val isEInk = LocalIsEInkTheme.current
    val accent = priority.displayColor()
    val shortLabel = when (priority) {
        Priority.HIGH -> "High"
        Priority.MEDIUM -> "Med"
        Priority.LOW -> "Low"
        Priority.NONE -> return
    }

    Surface(
        color = if (isEInk) MaterialTheme.colorScheme.surface else accent.copy(alpha = 0.13f),
        shape = RoundedCornerShape(6.dp),
        border = if (isEInk) BorderStroke(1.dp, accent) else null,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
    ) {
        Text(
            text = shortLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

@Composable
fun TagPill(
    name: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isEInk = LocalIsEInkTheme.current
    Surface(
        color = if (isEInk) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        },
        shape = RoundedCornerShape(6.dp),
        border = if (isEInk) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Text(
            text = "#$name",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun MetadataBadge(
    icon: ImageVector?,
    text: String,
    tint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
        }
        if (text.isNotEmpty()) {
            if (icon != null) Spacer(Modifier.width(3.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PratinityaDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 4.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val isEInk = LocalIsEInkTheme.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val containerColor = when {
        isEInk -> MaterialTheme.colorScheme.surface
        isDark -> Color(0xFF232730)
        else -> Color.White
    }
    val borderStroke = when {
        isEInk -> BorderStroke(1.25.dp, MaterialTheme.colorScheme.outline)
        isDark -> BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f))
        else -> BorderStroke(0.75.dp, Color(0xFF0F172A).copy(alpha = 0.06f))
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
        shape = RoundedCornerShape(20.dp),
        containerColor = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = if (isEInk) 0.dp else 10.dp,
        border = borderStroke,
        modifier = modifier.widthIn(min = 196.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            content = content
        )
    }
}

@Composable
fun PratinityaMenuItem(
    text: String,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .pressScale(interactionSource, pressedScale = 0.97f)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailingContent != null) {
            Spacer(Modifier.width(10.dp))
            trailingContent()
        }
    }
}

@Composable
fun PriorityMenu(
    expanded: Boolean,
    selectedPriority: Priority,
    onSelectPriority: (Priority) -> Unit,
    onDismiss: () -> Unit
) {
    PratinityaDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        PriorityMenuItems(
            selectedPriority = selectedPriority,
            onSelectPriority = onSelectPriority
        )
    }
}

@Composable
fun PriorityFilterMenu(
    expanded: Boolean,
    selectedPriority: Priority?,
    onSelectPriority: (Priority?) -> Unit,
    onDismiss: () -> Unit
) {
    PratinityaDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        PratinityaMenuItem(
            text = "All priorities",
            trailingContent = { AnimatedSelectedCheckIcon(isSelected = selectedPriority == null) },
            onClick = { onSelectPriority(null) }
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
        PriorityMenuItems(
            selectedPriority = selectedPriority,
            onSelectPriority = onSelectPriority
        )
    }
}

@Composable
private fun PriorityMenuItems(
    selectedPriority: Priority?,
    onSelectPriority: (Priority) -> Unit
) {
    Priority.entries.reversed().forEach { priority ->
        PratinityaMenuItem(
            text = priority.label,
            icon = priority.flagIcon(),
            iconTint = priority.displayColor(),
            trailingContent = { AnimatedSelectedCheckIcon(isSelected = priority == selectedPriority) },
            onClick = { onSelectPriority(priority) }
        )
    }
}

@Composable
fun AnimatedSelectedCheckIcon(isSelected: Boolean) {
    AnimatedVisibility(
        visible = isSelected,
        enter = scaleIn(PratinityaMotion.BouncySpringFloat) + fadeIn(PratinityaMotion.emphasizedTween(150)),
        exit = scaleOut() + fadeOut(PratinityaMotion.emphasizedTween(100))
    ) {
        Icon(
            imageVector = PratinityaIcons.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDatePickerDialog(
    initialSelectedEpochDay: Long?,
    confirmLabel: String = "OK",
    onDismiss: () -> Unit,
    onConfirm: (Long?) -> Unit
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialSelectedEpochDay?.let { Task.epochDayToUtcMillis(it) }
    )
    val okInteraction = remember { MutableInteractionSource() }
    val cancelInteraction = remember { MutableInteractionSource() }

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(datePickerState.selectedDateMillis?.let { Task.utcMillisToEpochDay(it) })
                },
                interactionSource = okInteraction,
                modifier = Modifier.pressScale(okInteraction)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                interactionSource = cancelInteraction,
                modifier = Modifier.pressScale(cancelInteraction)
            ) {
                Text("Cancel")
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}
