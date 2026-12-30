package com.suhaas.pratinitya.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.suhaas.pratinitya.audio.LocalFeedbackManager
import com.suhaas.pratinitya.audio.SoundCue
import com.suhaas.pratinitya.domain.model.Area
import com.suhaas.pratinitya.domain.model.Attachment
import com.suhaas.pratinitya.domain.model.AttachmentType
import com.suhaas.pratinitya.domain.model.FocusPhase
import com.suhaas.pratinitya.domain.model.Priority
import com.suhaas.pratinitya.domain.model.Project
import com.suhaas.pratinitya.domain.model.ProjectHeading
import com.suhaas.pratinitya.domain.model.RecurrenceFrequency
import com.suhaas.pratinitya.domain.model.RecurrenceMode
import com.suhaas.pratinitya.domain.model.RecurrenceRule
import com.suhaas.pratinitya.domain.model.ScheduleBucket
import com.suhaas.pratinitya.domain.model.Subtask
import com.suhaas.pratinitya.domain.model.Tag
import com.suhaas.pratinitya.domain.model.Task
import com.suhaas.pratinitya.domain.model.TaskStatus
import com.suhaas.pratinitya.domain.model.TimeTrackingMode
import com.suhaas.pratinitya.ui.icons.PratinityaIcons
import com.suhaas.pratinitya.ui.screens.formatCompactDuration
import com.suhaas.pratinitya.ui.screens.formatEpochDay
import com.suhaas.pratinitya.ui.screens.formatMillisDateTime
import com.suhaas.pratinitya.ui.screens.formatTimeMinutes
import com.suhaas.pratinitya.ui.screens.use24HourClockGlobal
import com.suhaas.pratinitya.ui.theme.LocalAppPreferences
import com.suhaas.pratinitya.ui.theme.PriorityHighColor
import com.suhaas.pratinitya.ui.theme.PratinityaMotion
import com.suhaas.pratinitya.ui.theme.PratinityaAnytimeTeal
import com.suhaas.pratinitya.ui.theme.PratinityaBlue
import com.suhaas.pratinitya.ui.theme.PratinityaDeadlineRed
import com.suhaas.pratinitya.ui.theme.PratinityaEveningIndigo
import com.suhaas.pratinitya.ui.theme.FocusTimerCoral
import com.suhaas.pratinitya.ui.theme.PratinityaSomedayAmber
import com.suhaas.pratinitya.ui.theme.PratinityaTodayYellow
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

private enum class EditDetailRow {
    WHEN,
    DEADLINE,
    REPEAT,
    PRIORITY,
    BELONGS_TO,
    TAGS,
    REMINDER,
    SUBTASKS,
    ATTACHMENTS,
    FOCUS
}

/**
 * Full-screen Task Details page for viewing and editing an existing task — visually unified
 * with Stage 2 of [AddTaskComposerOverlay] via shared [TaskDetailsControls].
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskDetailSheet(
    task: Task,
    areas: List<Area>,
    projects: List<Project>,
    availableTags: List<Tag> = emptyList(),
    headingsForSelectedProject: List<ProjectHeading>,
    onDismiss: () -> Unit,
    onUpdateTask: (Task) -> Unit,
    onToggleComplete: (Task) -> Unit,
    onCancelTask: (Task) -> Unit,
    onDeleteTask: () -> Unit,
    onAddSubtask: (String) -> Unit,
    onToggleSubtask: (Subtask) -> Unit,
    onDeleteSubtask: (Subtask) -> Unit,
    onReorderSubtasks: (List<Subtask>) -> Unit = {},
    onAddTag: (String) -> Unit = {},
    onRemoveTag: (Long) -> Unit = {},
    onAddReminder: (Task, Long, Int?) -> Unit,
    onDeleteReminder: (com.suhaas.pratinitya.domain.model.Reminder) -> Unit,
    onAddAttachment: (AttachmentType, String, String, String?, Long?) -> Unit,
    onDeleteAttachment: (Attachment) -> Unit,
    onCreateArea: (String, (Long) -> Unit) -> Unit = { _, _ -> },
    onCreateProject: (String, Long?, (Long) -> Unit) -> Unit = { _, _, _ -> },
    onStartTimer: (TimeTrackingMode, FocusPhase, Int?) -> Unit
) {
    val appPrefs = LocalAppPreferences.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val feedbackManager = LocalFeedbackManager.current

    var titleText by remember(task.id) { mutableStateOf(task.title) }
    var notesText by remember(task.id) { mutableStateOf(task.notes) }
    var newSubtaskTitle by remember(task.id) { mutableStateOf("") }
    var newTagInput by remember(task.id) { mutableStateOf("") }

    val draftHolder = remember(task.id) {
        TaskDetailDraftHolder(
            task = task,
            title = task.title,
            notes = task.notes,
            lastFlushedTitle = task.title,
            lastFlushedNotes = task.notes
        )
    }
    draftHolder.task = task
    draftHolder.title = titleText
    draftHolder.notes = notesText
    draftHolder.pendingSubtask = newSubtaskTitle
    draftHolder.pendingTag = newTagInput

    val latestOnUpdateTask by rememberUpdatedState(onUpdateTask)
    val latestOnAddSubtask by rememberUpdatedState(onAddSubtask)
    val latestOnAddTag by rememberUpdatedState(onAddTag)
    var isDeleted by remember(task.id) { mutableStateOf(false) }
    draftHolder.isDeleted = isDeleted

    fun withDraftText(base: Task = draftHolder.task): Task {
        val resolvedTitle = draftHolder.title.trim().ifBlank { base.title }
        return base.copy(title = resolvedTitle, notes = draftHolder.notes)
    }

    fun flushHolder(
        holder: TaskDetailDraftHolder,
        includePendingExtras: Boolean,
        updateTaskFn: (Task) -> Unit = latestOnUpdateTask,
        addSubtaskFn: (String) -> Unit = latestOnAddSubtask,
        addTagFn: (String) -> Unit = latestOnAddTag
    ) {
        if (holder.isDeleted) return
        val resolvedTitle = holder.title.trim().ifBlank { holder.task.title }
        if (resolvedTitle != holder.lastFlushedTitle || holder.notes != holder.lastFlushedNotes) {
            holder.lastFlushedTitle = resolvedTitle
            holder.lastFlushedNotes = holder.notes
            updateTaskFn(holder.task.copy(title = resolvedTitle, notes = holder.notes))
        }
        if (includePendingExtras) {
            val pendingSub = holder.pendingSubtask.trim()
            if (pendingSub.isNotEmpty()) {
                holder.pendingSubtask = ""
                if (holder === draftHolder) newSubtaskTitle = ""
                addSubtaskFn(pendingSub)
            }
            val pendingTagName = Tag.normalizeName(holder.pendingTag)
            if (pendingTagName.isNotEmpty()) {
                holder.pendingTag = ""
                if (holder === draftHolder) newTagInput = ""
                if (holder.task.tags.none { it.name.equals(pendingTagName, ignoreCase = true) }) {
                    addTagFn(pendingTagName)
                }
            }
        }
    }

    fun flushDraftIfNeeded(includePendingExtras: Boolean = false) {
        flushHolder(draftHolder, includePendingExtras = includePendingExtras)
    }

    val commitTaskUpdate: (Task) -> Unit = { updated ->
        val merged = withDraftText(updated)
        draftHolder.lastFlushedTitle = merged.title
        draftHolder.lastFlushedNotes = merged.notes
        latestOnUpdateTask(merged)
    }

    fun closePage() {
        focusManager.clearFocus()
        keyboardController?.hide()
        flushDraftIfNeeded(includePendingExtras = true)
        onDismiss()
    }

    LaunchedEffect(task.id, titleText, notesText) {
        val resolvedTitle = titleText.trim().ifBlank { draftHolder.task.title }
        if (resolvedTitle == draftHolder.lastFlushedTitle && notesText == draftHolder.lastFlushedNotes) {
            return@LaunchedEffect
        }
        delay(400L)
        flushDraftIfNeeded(includePendingExtras = false)
    }

    DisposableEffect(task.id) {
        val holderForThisTask = draftHolder
        val updateForThisTask = onUpdateTask
        val addSubtaskForThisTask = onAddSubtask
        val addTagForThisTask = onAddTag
        onDispose {
            flushHolder(
                holder = holderForThisTask,
                includePendingExtras = true,
                updateTaskFn = updateForThisTask,
                addSubtaskFn = addSubtaskForThisTask,
                addTagFn = addTagForThisTask
            )
        }
    }

    BackHandler(enabled = true) {
        closePage()
    }

    var expandedRow by remember(task.id) { mutableStateOf<EditDetailRow?>(null) }
    var showScheduleDatePicker by remember(task.id) { mutableStateOf(false) }
    var showTimePicker by remember(task.id) { mutableStateOf(false) }
    var showEndDatePicker by remember(task.id) { mutableStateOf(false) }
    var showEndTimePicker by remember(task.id) { mutableStateOf(false) }
    var showDeadlinePicker by remember(task.id) { mutableStateOf(false) }
    var showDeadlineTimePicker by remember(task.id) { mutableStateOf(false) }
    var showRecurrenceEndPicker by remember(task.id) { mutableStateOf(false) }
    var showLinkDialog by remember(task.id) { mutableStateOf(false) }
    var showCustomReminderTimePicker by remember(task.id) { mutableStateOf(false) }
    var showAreaProjectPicker by remember(task.id) { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember(task.id) { mutableStateOf(false) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Provider did not grant persistable permission; keep URI anyway.
            }
            val meta = queryAttachmentMetadata(context, uri)
            onAddAttachment(meta.type, uri.toString(), meta.name, meta.mimeType, meta.sizeBytes)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar (true-centered title, crisp balanced controls — matches New Task Details)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { closePage() }
                ) {
                    Icon(
                        imageVector = PratinityaIcons.ChevronLeft,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Text(
                    text = "Task Details",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.align(Alignment.Center)
                )

                val doneInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = { closePage() },
                    shape = CircleShape,
                    interactionSource = doneInteraction,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .heightIn(min = 34.dp)
                        .pressScale(doneInteraction, pressedScale = 0.94f)
                ) {
                    Text("Done", fontWeight = FontWeight.SemiBold)
                }
            }

            // Elevated Title + Notes Card (identical visual treatment to New Task Details)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(top = 2.dp)) {
                            CircularCheckbox(
                                checked = task.isCompleted,
                                onCheckedChange = {
                                    val merged = withDraftText()
                                    draftHolder.lastFlushedTitle = merged.title
                                    draftHolder.lastFlushedNotes = merged.notes
                                    onToggleComplete(merged)
                                },
                                uncheckedBorderColor = if (task.priority == Priority.NONE) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    task.priority.displayColor()
                                }
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        val titleStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 18.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (titleText.isEmpty()) {
                                Text(
                                    text = "Task title",
                                    style = titleStyle,
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f)
                                )
                            }
                            BasicTextField(
                                value = titleText,
                                onValueChange = { titleText = it },
                                textStyle = titleStyle.copy(
                                    color = if (task.isCompleted) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                singleLine = false,
                                maxLines = 3,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Notes input aligned cleanly under title
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 34.dp)
                    ) {
                        if (notesText.isEmpty()) {
                            Text(
                                text = "Add notes...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.68f)
                            )
                        }
                        BasicTextField(
                            value = notesText,
                            onValueChange = { notesText = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 8,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Scrollable Heading-Free Grouped Details Cards
            var isDraggingSubtask by remember { mutableStateOf(false) }
            val detailScrollState = rememberScrollState()
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScrollbar(detailScrollState, alwaysVisibleWhenScrollable = true)
                    .verticalScroll(detailScrollState, enabled = !isDraggingSubtask)
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 28.dp)
            ) {
                // Group 1: When · Deadline · Repeat
                GroupedDetailsCard {
                    val whenValue = formatScheduleRangeSummary(
                        scheduleBucket = task.scheduleBucket,
                        startEpochDay = task.scheduledDateEpochDay,
                        startTimeMinutes = task.scheduledTimeMinutes,
                        endEpochDay = task.endDateEpochDay,
                        endTimeMinutes = task.endTimeMinutes
                    )
                    val whenConfigured = task.scheduledDateEpochDay != null || task.scheduledTimeMinutes != null ||
                        task.endDateEpochDay != null || task.endTimeMinutes != null ||
                        task.scheduleBucket == ScheduleBucket.TODAY ||
                        task.scheduleBucket == ScheduleBucket.EVENING ||
                        task.scheduleBucket == ScheduleBucket.SOMEDAY
                    AccordionDetailRow(
                        icon = bucketIcon(task.scheduleBucket),
                        iconTint = task.scheduleBucket.accentColor(),
                        label = "When",
                        value = whenValue,
                        valueTint = task.scheduleBucket.accentColor(),
                        isConfigured = whenConfigured,
                        expanded = expandedRow == EditDetailRow.WHEN,
                        onToggle = {
                            expandedRow = if (expandedRow == EditDetailRow.WHEN) null else EditDetailRow.WHEN
                        }
                    ) {
                        WhenStartEndSection(
                            startEpochDay = task.scheduledDateEpochDay,
                            startTimeMinutes = task.scheduledTimeMinutes,
                            endEpochDay = task.endDateEpochDay,
                            endTimeMinutes = task.endTimeMinutes,
                            onPickStartDate = { showScheduleDatePicker = true },
                            onPickStartTime = { showTimePicker = true },
                            onPickEndDate = { showEndDatePicker = true },
                            onPickEndTime = { showEndTimePicker = true },
                            onClearAll = {
                                val fallbackBucket = if (task.areaId != null || task.projectId != null) {
                                    ScheduleBucket.ANYTIME
                                } else {
                                    ScheduleBucket.INBOX
                                }
                                commitTaskUpdate(
                                    task.copy(
                                        scheduleBucket = fallbackBucket,
                                        scheduledDateEpochDay = null,
                                        scheduledTimeMinutes = null,
                                        endDateEpochDay = null,
                                        endTimeMinutes = null
                                    )
                                )
                            }
                        )
                    }

                    InsetRowDivider()

                    val deadlineValue = buildString {
                        when {
                            task.deadlineEpochDay != null -> {
                                append(formatEpochDay(task.deadlineEpochDay))
                                task.deadlineTimeMinutes?.let { append(" · ${formatTimeMinutes(it)}") }
                            }
                            task.deadlineTimeMinutes != null -> append("Today · ${formatTimeMinutes(task.deadlineTimeMinutes)}")
                            else -> append("None")
                        }
                    }
                    AccordionDetailRow(
                        icon = PratinityaIcons.Event,
                        iconTint = PratinityaDeadlineRed,
                        label = "Deadline",
                        value = deadlineValue,
                        valueTint = PratinityaDeadlineRed,
                        isConfigured = task.deadlineEpochDay != null || task.deadlineTimeMinutes != null,
                        expanded = expandedRow == EditDetailRow.DEADLINE,
                        onToggle = {
                            expandedRow = if (expandedRow == EditDetailRow.DEADLINE) null else EditDetailRow.DEADLINE
                        }
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ComposerActionPill(
                                label = task.deadlineEpochDay?.let { "Date: ${formatEpochDay(it)}" } ?: "Pick Date",
                                icon = PratinityaIcons.DateRange,
                                tint = PratinityaDeadlineRed,
                                highlighted = task.deadlineEpochDay != null,
                                onClick = { showDeadlinePicker = true }
                            )
                            ComposerActionPill(
                                label = task.deadlineTimeMinutes?.let { formatTimeMinutes(it) } ?: "Set Time",
                                icon = PratinityaIcons.Schedule,
                                tint = PratinityaDeadlineRed,
                                highlighted = task.deadlineTimeMinutes != null,
                                onClick = { showDeadlineTimePicker = true }
                            )
                            if (task.deadlineEpochDay != null || task.deadlineTimeMinutes != null) {
                                ComposerActionPill(
                                    label = "Clear",
                                    icon = PratinityaIcons.Close,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    onClick = {
                                        commitTaskUpdate(
                                            task.copy(
                                                deadlineEpochDay = null,
                                                deadlineTimeMinutes = null
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }

                    InsetRowDivider()

                    val rule = task.recurrenceRule
                    val repeatSummary = if (!rule.isRecurring) {
                        "Off"
                    } else {
                        val freq = rule.frequency?.name?.lowercase()
                            ?.replaceFirstChar { it.uppercase() } ?: "Daily"
                        if (rule.interval == 1) freq else "Every ${rule.interval} ${intervalUnit(rule.frequency, rule.interval)}"
                    }
                    AccordionDetailRow(
                        icon = PratinityaIcons.Repeat,
                        iconTint = PratinityaEveningIndigo,
                        label = "Repeat",
                        value = repeatSummary,
                        valueTint = PratinityaEveningIndigo,
                        isConfigured = rule.isRecurring,
                        expanded = expandedRow == EditDetailRow.REPEAT,
                        onToggle = {
                            expandedRow = if (expandedRow == EditDetailRow.REPEAT) null else EditDetailRow.REPEAT
                        }
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                RecurrenceMode.NONE to "Off",
                                RecurrenceMode.FIXED_SCHEDULE to "Fixed",
                                RecurrenceMode.AFTER_COMPLETION to "After Completion"
                            ).forEach { (mode, label) ->
                                ComposerPillChip(
                                    label = label,
                                    selected = rule.mode == mode,
                                    accentColor = PratinityaEveningIndigo,
                                    onClick = {
                                        val nextRule = if (mode == RecurrenceMode.NONE) {
                                            RecurrenceRule()
                                        } else {
                                            rule.copy(
                                                mode = mode,
                                                frequency = rule.frequency ?: RecurrenceFrequency.DAILY,
                                                interval = rule.interval.coerceAtLeast(1)
                                            )
                                        }
                                        commitTaskUpdate(task.copy(recurrenceRule = nextRule))
                                    }
                                )
                            }
                        }
                        AnimatedVisibility(visible = rule.mode != RecurrenceMode.NONE) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 10.dp)
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RecurrenceFrequency.entries.forEach { freq ->
                                        ComposerPillChip(
                                            label = freq.name.lowercase().replaceFirstChar { it.uppercase() },
                                            selected = rule.frequency == freq,
                                            accentColor = PratinityaEveningIndigo,
                                            onClick = {
                                                commitTaskUpdate(task.copy(recurrenceRule = rule.copy(frequency = freq)))
                                            }
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Every ${rule.interval} ${intervalUnit(rule.frequency, rule.interval)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ComposerStepperButton(
                                        symbol = "−",
                                        enabled = rule.interval > 1,
                                        onClick = {
                                            val next = (rule.interval - 1).coerceAtLeast(1)
                                            commitTaskUpdate(task.copy(recurrenceRule = rule.copy(interval = next)))
                                        }
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    ComposerStepperButton(
                                        symbol = "+",
                                        enabled = rule.interval < 365,
                                        onClick = {
                                            val next = (rule.interval + 1).coerceAtMost(365)
                                            commitTaskUpdate(task.copy(recurrenceRule = rule.copy(interval = next)))
                                        }
                                    )
                                }
                                if (rule.mode == RecurrenceMode.FIXED_SCHEDULE &&
                                    rule.frequency == RecurrenceFrequency.WEEKLY
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        appPrefs.startOfWeek.orderedDaysOfWeek().forEach { day ->
                                            val picked = day in rule.daysOfWeek
                                            WeekdayCircleBubble(
                                                letter = day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                                selected = picked,
                                                accentColor = PratinityaEveningIndigo,
                                                onClick = {
                                                    val updatedDays = if (picked) rule.daysOfWeek - day else rule.daysOfWeek + day
                                                    commitTaskUpdate(
                                                        task.copy(recurrenceRule = rule.copy(daysOfWeek = updatedDays))
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ComposerActionPill(
                                        label = rule.endDateEpochDay?.let { "Ends ${formatEpochDay(it)}" } ?: "Set end date",
                                        icon = PratinityaIcons.DateRange,
                                        tint = PratinityaEveningIndigo,
                                        highlighted = rule.endDateEpochDay != null,
                                        onClick = { showRecurrenceEndPicker = true }
                                    )
                                    if (rule.endDateEpochDay != null) {
                                        ComposerActionPill(
                                            label = "Clear end",
                                            icon = PratinityaIcons.Close,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            onClick = {
                                                commitTaskUpdate(task.copy(recurrenceRule = rule.copy(endDateEpochDay = null)))
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Group 2: Priority · Belongs To
                GroupedDetailsCard {
                    AccordionDetailRow(
                        icon = task.priority.flagIcon(),
                        iconTint = task.priority.displayColor(),
                        label = "Priority",
                        value = task.priority.label,
                        valueTint = task.priority.displayColor(),
                        isConfigured = task.priority != Priority.NONE,
                        expanded = expandedRow == EditDetailRow.PRIORITY,
                        onToggle = {
                            expandedRow = if (expandedRow == EditDetailRow.PRIORITY) null else EditDetailRow.PRIORITY
                        }
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Priority.entries.forEach { priority ->
                                ComposerPillChip(
                                    label = priority.label,
                                    selected = task.priority == priority,
                                    accentColor = if (priority == Priority.NONE) MaterialTheme.colorScheme.primary else priority.displayColor(),
                                    leadingIcon = priority.flagIcon(),
                                    leadingIconTint = priority.displayColor(),
                                    onClick = { commitTaskUpdate(task.copy(priority = priority)) }
                                )
                            }
                        }
                    }

                    InsetRowDivider()

                    val todayDay = LocalDate.now().toEpochDay()
                    val isInToday = task.scheduleBucket == ScheduleBucket.TODAY ||
                        (task.scheduledDateEpochDay != null && task.scheduledDateEpochDay == todayDay)
                    val selectedProject = projects.find { it.id == task.projectId }
                    val selectedArea = areas.find { it.id == (selectedProject?.areaId ?: task.areaId) }
                    val hasAreaOrProject = selectedProject != null || selectedArea != null
                    val belongsLabel = remember(task.areaId, task.projectId, task.headingId, isInToday, areas, projects, headingsForSelectedProject) {
                        val proj = projects.find { it.id == task.projectId }
                        val area = areas.find { it.id == (proj?.areaId ?: task.areaId) }
                        val heading = headingsForSelectedProject.find { it.id == task.headingId }
                        when {
                            proj != null && heading != null -> "${proj.iconName?.let { "$it " } ?: ""}${proj.title} · ${heading.title}"
                            proj != null -> "${proj.iconName?.let { "$it " } ?: ""}${proj.title}"
                            area != null -> "${area.iconName?.let { "$it " } ?: ""}${area.title}"
                            isInToday -> "Today"
                            else -> "Inbox"
                        }
                    }
                    val belongsAccent = when {
                        selectedProject != null -> selectedProject.resolvedColor()
                        selectedArea != null -> selectedArea.resolvedColor()
                        isInToday -> PratinityaTodayYellow
                        else -> PratinityaBlue
                    }
                    val belongsIcon = when {
                        selectedProject != null -> PratinityaIcons.ViewAgenda
                        selectedArea != null -> PratinityaIcons.Folder
                        isInToday -> PratinityaIcons.Star
                        else -> PratinityaIcons.Inbox
                    }
                    AccordionDetailRow(
                        icon = belongsIcon,
                        iconTint = belongsAccent,
                        label = "Belongs To",
                        value = belongsLabel,
                        valueTint = belongsAccent,
                        isConfigured = hasAreaOrProject || isInToday,
                        expanded = expandedRow == EditDetailRow.BELONGS_TO,
                        onToggle = {
                            expandedRow = if (expandedRow == EditDetailRow.BELONGS_TO) null else EditDetailRow.BELONGS_TO
                        }
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ComposerPillChip(
                                label = "Inbox",
                                selected = !hasAreaOrProject && !isInToday,
                                accentColor = PratinityaBlue,
                                leadingIcon = PratinityaIcons.Inbox,
                                leadingIconTint = PratinityaBlue,
                                onClick = {
                                    commitTaskUpdate(
                                        task.copy(
                                            areaId = null,
                                            projectId = null,
                                            headingId = null,
                                            scheduledDateEpochDay = null,
                                            scheduledTimeMinutes = null,
                                            endDateEpochDay = null,
                                            endTimeMinutes = null,
                                            scheduleBucket = ScheduleBucket.INBOX
                                        )
                                    )
                                }
                            )
                            ComposerPillChip(
                                label = "Today",
                                selected = isInToday,
                                accentColor = PratinityaTodayYellow,
                                leadingIcon = PratinityaIcons.Star,
                                leadingIconTint = PratinityaTodayYellow,
                                onClick = {
                                    commitTaskUpdate(
                                        task.copy(
                                            scheduleBucket = ScheduleBucket.TODAY,
                                            scheduledDateEpochDay = todayDay,
                                            endDateEpochDay = task.endDateEpochDay?.let { maxOf(it, todayDay) }
                                        )
                                    )
                                }
                            )
                            val areaProjectLabel = selectedProject?.let { "${it.iconName?.let { e -> "$e " } ?: ""}${it.title}" }
                                ?: selectedArea?.let { "${it.iconName?.let { e -> "$e " } ?: ""}${it.title}" }
                                ?: "Area / Project"
                            val areaProjectTint = selectedProject?.resolvedColor()
                                ?: selectedArea?.resolvedColor()
                                ?: PratinityaAnytimeTeal
                            val areaProjectIcon = if (selectedProject != null) PratinityaIcons.ViewAgenda else PratinityaIcons.Folder
                            ComposerPillChip(
                                label = areaProjectLabel,
                                selected = hasAreaOrProject,
                                accentColor = areaProjectTint,
                                leadingIcon = if (selectedProject?.iconName != null || (selectedProject == null && selectedArea?.iconName != null)) null else areaProjectIcon,
                                leadingIconTint = areaProjectTint,
                                onClick = { showAreaProjectPicker = true }
                            )
                        }
                        if (task.projectId != null && headingsForSelectedProject.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Heading",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ComposerPillChip(
                                    label = "No Heading",
                                    selected = task.headingId == null,
                                    accentColor = PratinityaBlue,
                                    onClick = { commitTaskUpdate(task.copy(headingId = null)) }
                                )
                                headingsForSelectedProject.forEach { heading ->
                                    ComposerPillChip(
                                        label = heading.title,
                                        selected = task.headingId == heading.id,
                                        accentColor = PratinityaBlue,
                                        onClick = { commitTaskUpdate(task.copy(headingId = heading.id)) }
                                    )
                                }
                            }
                        }
                    }

                    InsetRowDivider()

                    val tagSummary = if (task.tags.isEmpty()) {
                        "Add"
                    } else {
                        task.tags.joinToString(" ") { "#${it.name}" }
                    }
                    AccordionDetailRow(
                        icon = PratinityaIcons.Tag,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        label = "Tags",
                        value = tagSummary,
                        valueTint = MaterialTheme.colorScheme.secondary,
                        isConfigured = task.tags.isNotEmpty(),
                        expanded = expandedRow == EditDetailRow.TAGS,
                        onToggle = {
                            expandedRow = if (expandedRow == EditDetailRow.TAGS) null else EditDetailRow.TAGS
                        }
                    ) {
                        TagSelectorSection(
                            availableTagNames = availableTags.map { it.name },
                            selectedTagNames = task.tags.map { it.name },
                            onToggleTagName = { tagName ->
                                val existing = task.tags.find { it.name.equals(tagName, ignoreCase = true) }
                                if (existing != null) {
                                    onRemoveTag(existing.id)
                                } else {
                                    onAddTag(tagName)
                                }
                            },
                            onCreateTagName = { tagName ->
                                if (task.tags.none { it.name.equals(tagName, ignoreCase = true) }) {
                                    onAddTag(tagName)
                                }
                            },
                            inputText = newTagInput,
                            onInputTextChange = { newTagInput = it }
                        )
                    }
                }

                // Group 3: Reminder · Subtasks · Attachments
                GroupedDetailsCard {
                    val reminderSummary = when (task.reminders.size) {
                        0 -> "None"
                        1 -> formatMillisDateTime(task.reminders.first().triggerAtMillis)
                        else -> "${task.reminders.size} reminders"
                    }
                    AccordionDetailRow(
                        icon = PratinityaIcons.NotificationsActive,
                        iconTint = PratinityaSomedayAmber,
                        label = "Reminder",
                        value = reminderSummary,
                        valueTint = PratinityaSomedayAmber,
                        isConfigured = task.reminders.isNotEmpty(),
                        expanded = expandedRow == EditDetailRow.REMINDER,
                        onToggle = {
                            expandedRow = if (expandedRow == EditDetailRow.REMINDER) null else EditDetailRow.REMINDER
                        }
                    ) {
                        fun addReminderUnique(triggerMillis: Long, offsetBefore: Int?) {
                            if (task.reminders.none { kotlin.math.abs(it.triggerAtMillis - triggerMillis) < 30_000L }) {
                                flushDraftIfNeeded()
                                onAddReminder(withDraftText(), triggerMillis, offsetBefore)
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val timeMins = task.scheduledTimeMinutes
                            if (timeMins != null) {
                                val baseDate = task.scheduledDateEpochDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()
                                val baseDateTime = LocalDateTime.of(
                                    baseDate,
                                    LocalTime.of((timeMins / 60).coerceIn(0, 23), (timeMins % 60).coerceIn(0, 59))
                                )
                                ComposerActionPill(
                                    label = "At time",
                                    tint = PratinityaSomedayAmber,
                                    onClick = {
                                        val ms = baseDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                        addReminderUnique(ms, 0)
                                    }
                                )
                                ComposerActionPill(
                                    label = "15m before",
                                    tint = PratinityaSomedayAmber,
                                    onClick = {
                                        val ms = baseDateTime.minusMinutes(15).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                        addReminderUnique(ms, 15)
                                    }
                                )
                                ComposerActionPill(
                                    label = "1h before",
                                    tint = PratinityaSomedayAmber,
                                    onClick = {
                                        val ms = baseDateTime.minusHours(1).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                        addReminderUnique(ms, 60)
                                    }
                                )
                            } else {
                                ComposerActionPill(
                                    label = "In 15m",
                                    tint = PratinityaSomedayAmber,
                                    onClick = {
                                        addReminderUnique(System.currentTimeMillis() + 15 * 60_000L, null)
                                    }
                                )
                                ComposerActionPill(
                                    label = "In 1h",
                                    tint = PratinityaSomedayAmber,
                                    onClick = {
                                        addReminderUnique(System.currentTimeMillis() + 60 * 60_000L, null)
                                    }
                                )
                                ComposerActionPill(
                                    label = "Tomorrow 9 AM",
                                    tint = PratinityaSomedayAmber,
                                    onClick = {
                                        val tomorrow9Am = LocalDateTime.of(
                                            LocalDate.now().plusDays(1),
                                            LocalTime.of(9, 0)
                                        ).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                        addReminderUnique(tomorrow9Am, null)
                                    }
                                )
                            }
                            ComposerActionPill(
                                label = "Pick Date & Time",
                                icon = PratinityaIcons.DateRange,
                                tint = PratinityaSomedayAmber,
                                onClick = { showCustomReminderTimePicker = true }
                            )
                        }
                        if (task.reminders.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                task.reminders.forEach { reminder ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = PratinityaIcons.NotificationsActive,
                                                contentDescription = null,
                                                tint = PratinityaSomedayAmber,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = formatMillisDateTime(reminder.triggerAtMillis),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            AnimatedIconButton(
                                                onClick = { onDeleteReminder(reminder) },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    PratinityaIcons.Close,
                                                    contentDescription = "Remove reminder",
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        ExactAlarmPermissionBanner()
                    }

                    InsetRowDivider()

                    val completedSubs = task.subtasks.count { it.isCompleted }
                    val subtaskSummary = when {
                        task.subtasks.isEmpty() -> "Add"
                        completedSubs > 0 -> "$completedSubs/${task.subtasks.size} done"
                        else -> "${task.subtasks.size} items"
                    }
                    AccordionDetailRow(
                        icon = PratinityaIcons.Checklist,
                        iconTint = PratinityaBlue,
                        label = "Subtasks",
                        value = subtaskSummary,
                        valueTint = PratinityaBlue,
                        isConfigured = task.subtasks.isNotEmpty(),
                        expanded = expandedRow == EditDetailRow.SUBTASKS,
                        onToggle = {
                            expandedRow = if (expandedRow == EditDetailRow.SUBTASKS) null else EditDetailRow.SUBTASKS
                        }
                    ) {
                        if (task.subtasks.isNotEmpty()) {
                            var localSubtasks by remember { mutableStateOf(task.subtasks) }
                            var draggedSubId by remember { mutableStateOf<Long?>(null) }
                            var subDragOffsetY by remember { mutableFloatStateOf(0f) }
                            val subRowRects = remember { mutableStateMapOf<Long, Rect>() }
                            val subHandleRects = remember { mutableStateMapOf<Long, Rect>() }
                            var subContainerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                            val subHaptic = LocalHapticFeedback.current

                            LaunchedEffect(task.subtasks) {
                                if (draggedSubId == null) {
                                    localSubtasks = task.subtasks
                                }
                            }

                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .onGloballyPositioned { subContainerCoords = it }
                                    .containerVerticalDragToReorder(
                                        enabled = localSubtasks.size > 1,
                                        findItemAt = { pos ->
                                            val directHandleHit = localSubtasks.firstOrNull { sub ->
                                                subHandleRects[sub.id]?.containsPoint(pos, paddingPx = 12f) == true
                                            }
                                            if (directHandleHit != null) {
                                                DragHit(id = directHandleHit.id, isDirectHandle = true)
                                            } else {
                                                val rowHit = localSubtasks.firstOrNull { sub ->
                                                    subRowRects[sub.id]?.containsPoint(pos) == true
                                                }
                                                rowHit?.let { DragHit(id = it.id, isDirectHandle = false) }
                                            }
                                        },
                                        onDragStart = { id, _ ->
                                            feedbackManager.playCue(SoundCue.DRAG_PICKUP)
                                            draggedSubId = id
                                            isDraggingSubtask = true
                                            subDragOffsetY = 0f
                                        },
                                        onDrag = { deltaY, _ ->
                                            val activeId = draggedSubId ?: return@containerVerticalDragToReorder
                                            subDragOffsetY += deltaY
                                            val idx = localSubtasks.indexOfFirst { it.id == activeId }
                                            val activeRect = subRowRects[activeId] ?: return@containerVerticalDragToReorder
                                            val centerY = activeRect.center.y + subDragOffsetY
                                            if (subDragOffsetY > 0f && idx in 0 until localSubtasks.lastIndex) {
                                                val nextId = localSubtasks[idx + 1].id
                                                val nextRect = subRowRects[nextId]
                                                if (nextRect != null && centerY > nextRect.center.y) {
                                                    val spacing = (nextRect.top - activeRect.bottom).coerceAtLeast(0f)
                                                    val mutable = localSubtasks.toMutableList()
                                                    val item = mutable.removeAt(idx)
                                                    mutable.add(idx + 1, item)
                                                    localSubtasks = mutable
                                                    subDragOffsetY -= (nextRect.height + spacing)
                                                    subHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            } else if (subDragOffsetY < 0f && idx > 0) {
                                                val prevId = localSubtasks[idx - 1].id
                                                val prevRect = subRowRects[prevId]
                                                if (prevRect != null && centerY < prevRect.center.y) {
                                                    val shift = (activeRect.top - prevRect.top).coerceAtLeast(prevRect.height)
                                                    val mutable = localSubtasks.toMutableList()
                                                    val item = mutable.removeAt(idx)
                                                    mutable.add(idx - 1, item)
                                                    localSubtasks = mutable
                                                    subDragOffsetY += shift
                                                    subHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            val finalOrder = localSubtasks
                                            draggedSubId = null
                                            isDraggingSubtask = false
                                            subDragOffsetY = 0f
                                            if (finalOrder.map { it.id } != task.subtasks.map { it.id }) {
                                                onReorderSubtasks(finalOrder)
                                            }
                                        },
                                        onDragCancel = {
                                            draggedSubId = null
                                            isDraggingSubtask = false
                                            subDragOffsetY = 0f
                                            localSubtasks = task.subtasks
                                        }
                                    )
                            ) {
                                localSubtasks.forEach { subtask ->
                                    val isDraggingSub = draggedSubId == subtask.id
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .zIndex(if (isDraggingSub) 20f else 0f)
                                            .onGloballyPositioned { coords ->
                                                subRowRects[subtask.id] = coords.boundsInParent()
                                            }
                                    ) {
                                        Surface(
                                            color = if (isDraggingSub) {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            border = if (isDraggingSub) {
                                                null
                                            } else {
                                                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    translationY = if (isDraggingSub) subDragOffsetY else 0f
                                                    scaleX = if (isDraggingSub) 1.015f else 1f
                                                    scaleY = if (isDraggingSub) 1.015f else 1f
                                                }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                CircularCheckbox(
                                                    checked = subtask.isCompleted,
                                                    onCheckedChange = { onToggleSubtask(subtask) }
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Text(
                                                    text = subtask.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    textDecoration = if (subtask.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                                    color = if (subtask.isCompleted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (localSubtasks.size > 1) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .size(32.dp)
                                                            .onGloballyPositioned { coords ->
                                                                val container = subContainerCoords
                                                                if (container != null && container.isAttached && coords.isAttached && !isDraggingSub) {
                                                                    subHandleRects[subtask.id] = container.localBoundingBoxOf(coords, clipBounds = false)
                                                                }
                                                            }
                                                    ) {
                                                        Icon(
                                                            imageVector = PratinityaIcons.DragHandle,
                                                            contentDescription = "Reorder subtask",
                                                            tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f),
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                                AnimatedIconButton(
                                                    onClick = { onDeleteSubtask(subtask) },
                                                    modifier = Modifier.size(26.dp)
                                                ) {
                                                    Icon(
                                                        PratinityaIcons.Close,
                                                        contentDescription = "Remove subtask",
                                                        tint = MaterialTheme.colorScheme.secondary,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (newSubtaskTitle.isEmpty()) {
                                        Text(
                                            text = "Add a subtask...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                                        )
                                    }
                                    BasicTextField(
                                        value = newSubtaskTitle,
                                        onValueChange = { newSubtaskTitle = it },
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = {
                                                if (newSubtaskTitle.isNotBlank()) {
                                                    onAddSubtask(newSubtaskTitle.trim())
                                                    newSubtaskTitle = ""
                                                }
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                val canAdd = newSubtaskTitle.isNotBlank()
                                val addBg by animateColorAsState(
                                    targetValue = if (canAdd) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    animationSpec = PratinityaMotion.emphasizedTween(160),
                                    label = "editSubtaskAddBg"
                                )
                                val addTint by animateColorAsState(
                                    targetValue = if (canAdd) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary,
                                    animationSpec = PratinityaMotion.emphasizedTween(160),
                                    label = "editSubtaskAddTint"
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(addBg)
                                        .clickable(enabled = canAdd) {
                                            onAddSubtask(newSubtaskTitle.trim())
                                            newSubtaskTitle = ""
                                        }
                                ) {
                                    Icon(
                                        imageVector = PratinityaIcons.Add,
                                        contentDescription = "Add subtask",
                                        tint = addTint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    InsetRowDivider()

                    AccordionDetailRow(
                        icon = PratinityaIcons.AttachFile,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        label = "Attachments",
                        value = if (task.attachments.isEmpty()) "File / Link" else "${task.attachments.size} added",
                        valueTint = MaterialTheme.colorScheme.primary,
                        isConfigured = task.attachments.isNotEmpty(),
                        expanded = expandedRow == EditDetailRow.ATTACHMENTS,
                        onToggle = {
                            expandedRow = if (expandedRow == EditDetailRow.ATTACHMENTS) null else EditDetailRow.ATTACHMENTS
                        }
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ComposerActionPill(
                                label = "Add File",
                                icon = PratinityaIcons.AttachFile,
                                onClick = { openDocumentLauncher.launch(arrayOf("*/*")) }
                            )
                            ComposerActionPill(
                                label = "Add Link",
                                icon = PratinityaIcons.Link,
                                onClick = { showLinkDialog = true }
                            )
                        }
                        if (task.attachments.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                task.attachments.forEach { attachment ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                openAttachmentUri(context, attachment.uri, attachment.mimeType)
                                            }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = when (attachment.type) {
                                                    AttachmentType.IMAGE -> PratinityaIcons.Image
                                                    AttachmentType.AUDIO -> PratinityaIcons.AudioFile
                                                    AttachmentType.LINK -> PratinityaIcons.Link
                                                    AttachmentType.FILE -> PratinityaIcons.AttachFile
                                                },
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = attachment.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            AnimatedIconButton(
                                                onClick = { onDeleteAttachment(attachment) },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    PratinityaIcons.Close,
                                                    contentDescription = "Delete attachment",
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Group 4: Focus Timer
                GroupedDetailsCard {
                    val focusValue = if (task.totalTrackedSeconds > 0) {
                        "${formatCompactDuration(task.totalTrackedSeconds)} tracked"
                    } else {
                        "Start"
                    }
                    AccordionDetailRow(
                        icon = PratinityaIcons.Timer,
                        iconTint = FocusTimerCoral,
                        label = "Focus Timer",
                        value = focusValue,
                        valueTint = if (task.totalTrackedSeconds > 0) PratinityaAnytimeTeal else FocusTimerCoral,
                        isConfigured = task.totalTrackedSeconds > 0,
                        expanded = expandedRow == EditDetailRow.FOCUS,
                        onToggle = {
                            expandedRow = if (expandedRow == EditDetailRow.FOCUS) null else EditDetailRow.FOCUS
                        }
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val pomoMins = appPrefs.defaultFocusMinutes
                            ComposerActionPill(
                                label = "Focus ${pomoMins}m",
                                icon = PratinityaIcons.PlayArrow,
                                tint = FocusTimerCoral,
                                highlighted = true,
                                onClick = {
                                    flushDraftIfNeeded()
                                    onStartTimer(TimeTrackingMode.FOCUS_TIMER, FocusPhase.FOCUS, pomoMins * 60)
                                }
                            )
                            ComposerActionPill(
                                label = "Stopwatch",
                                icon = PratinityaIcons.Timer,
                                tint = PratinityaBlue,
                                onClick = {
                                    flushDraftIfNeeded()
                                    onStartTimer(TimeTrackingMode.STOPWATCH, FocusPhase.FREE_TRACK, null)
                                }
                            )
                        }
                    }
                }

                // Group 5: Task Lifecycle Actions (Cancel / Reopen & Delete)
                GroupedDetailsCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val merged = withDraftText()
                                draftHolder.lastFlushedTitle = merged.title
                                draftHolder.lastFlushedNotes = merged.notes
                                onCancelTask(merged)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f))
                        ) {
                            Icon(
                                imageVector = PratinityaIcons.Block,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (task.status == TaskStatus.CANCELED) "Reopen To-Do" else "Cancel To-Do",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    InsetRowDivider()

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (appPrefs.confirmBeforeDelete) {
                                    showDeleteConfirmDialog = true
                                } else {
                                    isDeleted = true
                                    onDeleteTask()
                                    onDismiss()
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(PriorityHighColor.copy(alpha = 0.12f))
                        ) {
                            Icon(
                                imageVector = PratinityaIcons.Delete,
                                contentDescription = null,
                                tint = PriorityHighColor,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Delete To-Do",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = PriorityHighColor
                        )
                    }
                }
            }
        }
    }

    if (showScheduleDatePicker) {
        TaskDatePickerDialog(
            initialSelectedEpochDay = task.scheduledDateEpochDay,
            onDismiss = { showScheduleDatePicker = false },
            onConfirm = { pickedEpochDay ->
                val today = LocalDate.now().toEpochDay()
                val nextBucket = when {
                    pickedEpochDay == null ->
                        if (task.areaId != null || task.projectId != null) ScheduleBucket.ANYTIME else ScheduleBucket.INBOX
                    pickedEpochDay <= today -> ScheduleBucket.TODAY
                    else -> ScheduleBucket.SCHEDULED
                }
                val nextEndDay = when {
                    pickedEpochDay == null -> null
                    task.endDateEpochDay != null && task.scheduledDateEpochDay != null -> {
                        val spanDays = (task.endDateEpochDay - task.scheduledDateEpochDay).coerceAtLeast(0L)
                        pickedEpochDay + spanDays
                    }
                    task.endDateEpochDay != null && task.endDateEpochDay < pickedEpochDay -> pickedEpochDay
                    else -> task.endDateEpochDay
                }
                val nextRecurrenceRule = if (
                    pickedEpochDay != null &&
                    task.recurrenceRule.dayOfMonth != null &&
                    (task.recurrenceRule.frequency == RecurrenceFrequency.MONTHLY ||
                        task.recurrenceRule.frequency == RecurrenceFrequency.YEARLY)
                ) {
                    task.recurrenceRule.copy(dayOfMonth = LocalDate.ofEpochDay(pickedEpochDay).dayOfMonth)
                } else {
                    task.recurrenceRule
                }
                commitTaskUpdate(
                    task.copy(
                        scheduledDateEpochDay = pickedEpochDay,
                        scheduledTimeMinutes = if (pickedEpochDay == null) null else task.scheduledTimeMinutes,
                        endDateEpochDay = nextEndDay,
                        endTimeMinutes = if (pickedEpochDay == null) null else task.endTimeMinutes,
                        recurrenceRule = nextRecurrenceRule,
                        scheduleBucket = nextBucket
                    )
                )
                showScheduleDatePicker = false
            }
        )
    }

    if (showEndDatePicker) {
        TaskDatePickerDialog(
            initialSelectedEpochDay = task.endDateEpochDay ?: task.scheduledDateEpochDay,
            onDismiss = { showEndDatePicker = false },
            onConfirm = { pickedEpochDay ->
                if (pickedEpochDay == null) {
                    commitTaskUpdate(task.copy(endDateEpochDay = null, endTimeMinutes = null))
                } else {
                    val today = LocalDate.now().toEpochDay()
                    val startDay = task.scheduledDateEpochDay ?: minOf(today, pickedEpochDay)
                    val nextBucket = if (task.scheduledDateEpochDay == null) {
                        if (startDay <= today) ScheduleBucket.TODAY else ScheduleBucket.SCHEDULED
                    } else {
                        task.scheduleBucket
                    }
                    commitTaskUpdate(
                        task.copy(
                            scheduledDateEpochDay = startDay,
                            scheduleBucket = nextBucket,
                            endDateEpochDay = maxOf(pickedEpochDay, startDay)
                        )
                    )
                }
                showEndDatePicker = false
            }
        )
    }

    if (showEndTimePicker) {
        val defaultEnd = task.scheduledTimeMinutes?.let { (it + 60) % (24 * 60) } ?: (17 * 60)
        val initialMinutes = task.endTimeMinutes ?: defaultEnd
        SimpleTimePickerDialog(
            initialHour = initialMinutes / 60,
            initialMinute = initialMinutes % 60,
            onDismiss = { showEndTimePicker = false },
            onConfirm = { hour, minute ->
                val today = LocalDate.now().toEpochDay()
                val endMins = hour * 60 + minute
                val startDay = task.scheduledDateEpochDay ?: today
                val nextBucket = if (task.scheduledDateEpochDay == null) ScheduleBucket.TODAY else task.scheduleBucket
                val baseEndDay = task.endDateEpochDay ?: startDay
                val startMins = task.scheduledTimeMinutes
                val resolvedEndDay = if (startMins != null && baseEndDay == startDay && endMins < startMins) {
                    startDay + 1
                } else {
                    baseEndDay
                }
                commitTaskUpdate(
                    task.copy(
                        scheduledDateEpochDay = startDay,
                        scheduleBucket = nextBucket,
                        endDateEpochDay = resolvedEndDay,
                        endTimeMinutes = endMins
                    )
                )
                showEndTimePicker = false
            }
        )
    }

    if (showDeadlinePicker) {
        TaskDatePickerDialog(
            initialSelectedEpochDay = task.deadlineEpochDay,
            onDismiss = { showDeadlinePicker = false },
            onConfirm = { pickedEpochDay ->
                commitTaskUpdate(
                    task.copy(
                        deadlineEpochDay = pickedEpochDay,
                        deadlineTimeMinutes = if (pickedEpochDay == null) null else task.deadlineTimeMinutes
                    )
                )
                showDeadlinePicker = false
            }
        )
    }

    if (showDeadlineTimePicker) {
        val initialMinutes = task.deadlineTimeMinutes ?: (17 * 60)
        SimpleTimePickerDialog(
            initialHour = initialMinutes / 60,
            initialMinute = initialMinutes % 60,
            onDismiss = { showDeadlineTimePicker = false },
            onConfirm = { hour, minute ->
                val todayDay = LocalDate.now().toEpochDay()
                val needsTodayDeadline = task.deadlineEpochDay == null
                val nextDeadlineDay = task.deadlineEpochDay ?: todayDay
                val nextScheduledDay = if (needsTodayDeadline && task.scheduledDateEpochDay == null) {
                    todayDay
                } else {
                    task.scheduledDateEpochDay
                }
                val nextBucket = if (needsTodayDeadline && task.scheduledDateEpochDay == null) {
                    ScheduleBucket.TODAY
                } else {
                    task.scheduleBucket
                }
                commitTaskUpdate(
                    task.copy(
                        deadlineEpochDay = nextDeadlineDay,
                        deadlineTimeMinutes = hour * 60 + minute,
                        scheduledDateEpochDay = nextScheduledDay,
                        scheduleBucket = nextBucket
                    )
                )
                showDeadlineTimePicker = false
            }
        )
    }

    if (showRecurrenceEndPicker) {
        TaskDatePickerDialog(
            initialSelectedEpochDay = task.recurrenceRule.endDateEpochDay,
            onDismiss = { showRecurrenceEndPicker = false },
            onConfirm = { pickedEpochDay ->
                commitTaskUpdate(
                    task.copy(
                        recurrenceRule = task.recurrenceRule.copy(
                            endDateEpochDay = pickedEpochDay
                        )
                    )
                )
                showRecurrenceEndPicker = false
            }
        )
    }

    if (showTimePicker) {
        val initialMinutes = task.scheduledTimeMinutes ?: (9 * 60)
        SimpleTimePickerDialog(
            initialHour = initialMinutes / 60,
            initialMinute = initialMinutes % 60,
            onDismiss = { showTimePicker = false },
            onConfirm = { hour, minute ->
                val todayDay = LocalDate.now().toEpochDay()
                val startMins = hour * 60 + minute
                val nowTime = LocalTime.now()
                val nowMins = nowTime.hour * 60 + nowTime.minute
                val nextScheduledDay = task.scheduledDateEpochDay ?: if (startMins <= nowMins) todayDay + 1L else todayDay
                val nextBucket = if (task.scheduledDateEpochDay == null) {
                    if (nextScheduledDay > todayDay) ScheduleBucket.SCHEDULED else ScheduleBucket.TODAY
                } else {
                    task.scheduleBucket
                }
                val nextEndDay = if (task.endTimeMinutes != null &&
                    (task.endDateEpochDay == null || task.endDateEpochDay == nextScheduledDay) &&
                    task.endTimeMinutes < startMins
                ) {
                    nextScheduledDay + 1
                } else {
                    task.endDateEpochDay
                }
                commitTaskUpdate(
                    task.copy(
                        scheduledDateEpochDay = nextScheduledDay,
                        scheduledTimeMinutes = startMins,
                        endDateEpochDay = nextEndDay,
                        scheduleBucket = nextBucket
                    )
                )
                showTimePicker = false
            }
        )
    }

    if (showCustomReminderTimePicker) {
        CustomReminderDateTimePicker(
            initialEpochDay = task.scheduledDateEpochDay ?: task.deadlineEpochDay,
            onDismiss = { showCustomReminderTimePicker = false },
            onConfirm = { triggerMillis ->
                if (task.reminders.none { kotlin.math.abs(it.triggerAtMillis - triggerMillis) < 30_000L }) {
                    flushDraftIfNeeded()
                    onAddReminder(withDraftText(), triggerMillis, null)
                }
                showCustomReminderTimePicker = false
            }
        )
    }

    if (showAreaProjectPicker) {
        AreaProjectPickerSheet(
            areas = areas,
            projects = projects,
            selectedAreaId = task.areaId,
            selectedProjectId = task.projectId,
            onSelectNone = {
                val nextBucket = if (task.scheduleBucket == ScheduleBucket.ANYTIME) ScheduleBucket.INBOX else task.scheduleBucket
                commitTaskUpdate(
                    task.copy(
                        areaId = null,
                        projectId = null,
                        headingId = null,
                        scheduleBucket = nextBucket
                    )
                )
            },
            onSelectArea = { areaId ->
                commitTaskUpdate(
                    task.copy(
                        areaId = areaId,
                        projectId = null,
                        headingId = null,
                        scheduleBucket = if (task.scheduleBucket == ScheduleBucket.INBOX) ScheduleBucket.ANYTIME else task.scheduleBucket
                    )
                )
            },
            onSelectProject = { projectId, areaId ->
                commitTaskUpdate(
                    task.copy(
                        areaId = areaId,
                        projectId = projectId,
                        headingId = null,
                        scheduleBucket = if (task.scheduleBucket == ScheduleBucket.INBOX) ScheduleBucket.ANYTIME else task.scheduleBucket
                    )
                )
            },
            onCreateArea = onCreateArea,
            onCreateProject = onCreateProject,
            onDismiss = { showAreaProjectPicker = false }
        )
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Delete To-Do?") },
            text = { Text("Are you sure you want to delete \"${task.title}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        isDeleted = true
                        onDeleteTask()
                        onDismiss()
                    }
                ) { Text("Delete", color = PriorityHighColor) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showLinkDialog) {
        var urlText by remember { mutableStateOf("") }
        var labelText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            title = { Text("Add Link Attachment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        label = { Text("URL (https://...)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = labelText,
                        onValueChange = { labelText = it },
                        label = { Text("Display name (optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (urlText.isNotBlank()) {
                            val normalizedUrl = normalizeAttachmentUrl(urlText)
                            onAddAttachment(
                                AttachmentType.LINK,
                                normalizedUrl,
                                labelText.trim().ifBlank { urlText.trim() },
                                null,
                                null
                            )
                            showLinkDialog = false
                        }
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showLinkDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SimpleTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    title: String = "Pick Time",
    confirmLabel: String = "OK",
    dismissLabel: String = "Cancel",
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val safeTotalMinutes = (initialHour * 60 + initialMinute).let { total ->
        if (total == 24 * 60) 0 else total.coerceIn(0, 23 * 60 + 59)
    }
    val state = rememberTimePickerState(
        initialHour = safeTotalMinutes / 60,
        initialMinute = safeTotalMinutes % 60,
        is24Hour = use24HourClockGlobal
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour, state.minute) }) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismissLabel)
            }
        }
    )
}

internal fun intervalUnit(frequency: RecurrenceFrequency?, interval: Int): String {
    val base = when (frequency) {
        RecurrenceFrequency.DAILY, null -> "day"
        RecurrenceFrequency.WEEKLY -> "week"
        RecurrenceFrequency.MONTHLY -> "month"
        RecurrenceFrequency.YEARLY -> "year"
    }
    return if (interval == 1) base else "${base}s"
}

internal data class AttachmentMetadata(
    val type: AttachmentType,
    val name: String,
    val mimeType: String?,
    val sizeBytes: Long?
)

private class TaskDetailDraftHolder(
    var task: Task,
    var title: String,
    var notes: String,
    var lastFlushedTitle: String,
    var lastFlushedNotes: String,
    var pendingSubtask: String = "",
    var pendingTag: String = "",
    var isDeleted: Boolean = false
)

internal fun queryAttachmentMetadata(context: Context, uri: Uri): AttachmentMetadata {
    val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
    var name = uri.lastPathSegment
        ?.substringAfterLast('/')
        ?.takeIf { it.isNotBlank() }
        ?: "Attachment"
    var size: Long? = null
    runCatching {
        val projection = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                    runCatching { cursor.getString(nameIdx) }.getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { name = it }
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = runCatching { cursor.getLong(sizeIdx) }.getOrNull()
                        ?: runCatching { cursor.getString(sizeIdx)?.toLongOrNull() }.getOrNull()
                }
            }
        }
    }
    val type = when {
        mimeType?.startsWith("image/") == true -> AttachmentType.IMAGE
        mimeType?.startsWith("audio/") == true -> AttachmentType.AUDIO
        else -> AttachmentType.FILE
    }
    return AttachmentMetadata(type = type, name = name, mimeType = mimeType, sizeBytes = size)
}

internal fun normalizeAttachmentUrl(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return ""
    return if (SCHEME_REGEX.containsMatchIn(trimmed)) {
        trimmed
    } else {
        "https://$trimmed"
    }
}

private val SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")

private fun openAttachmentUri(context: Context, uriString: String, mimeType: String?) {
    val resolvedUriString = if (mimeType == null && !uriString.startsWith("content:") && !uriString.startsWith("file:")) {
        normalizeAttachmentUrl(uriString)
    } else {
        uriString
    }
    val parsedUri = Uri.parse(resolvedUriString)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        if (mimeType != null) {
            setDataAndType(parsedUri, mimeType)
        } else {
            data = parsedUri
        }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Unable to open attachment", Toast.LENGTH_SHORT).show()
    }
}
