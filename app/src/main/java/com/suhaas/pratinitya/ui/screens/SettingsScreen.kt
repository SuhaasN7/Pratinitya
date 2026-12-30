package com.suhaas.pratinitya.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhaas.pratinitya.notification.ExactAlarmPermissionHelper
import com.suhaas.pratinitya.domain.model.AppThemeMode
import com.suhaas.pratinitya.domain.model.CompletionSoundStyle
import com.suhaas.pratinitya.domain.model.DefaultStartScreen
import com.suhaas.pratinitya.domain.model.FocusTimerStyle
import com.suhaas.pratinitya.domain.model.StartOfWeekPreference
import com.suhaas.pratinitya.domain.model.TimeFormatPreference
import com.suhaas.pratinitya.ui.components.ComposerPillChip
import com.suhaas.pratinitya.ui.components.GroupedDetailsCard
import com.suhaas.pratinitya.ui.components.InsetRowDivider
import com.suhaas.pratinitya.ui.components.verticalScrollbar
import com.suhaas.pratinitya.ui.icons.PratinityaIcons
import com.suhaas.pratinitya.ui.theme.LocalIsEInkTheme
import com.suhaas.pratinitya.ui.theme.PriorityHighColor
import com.suhaas.pratinitya.ui.theme.PratinityaAnytimeTeal
import com.suhaas.pratinitya.ui.theme.PratinityaBlue
import com.suhaas.pratinitya.ui.theme.PratinityaEveningIndigo
import com.suhaas.pratinitya.ui.theme.PratinityaLogbookGreen
import com.suhaas.pratinitya.ui.theme.FocusTimerCoral
import com.suhaas.pratinitya.ui.theme.PratinityaSomedayAmber
import com.suhaas.pratinitya.ui.theme.PratinityaTodayYellow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenTutorial: () -> Unit = {},
    onOpenFeatureGuide: (FeatureGuideType) -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    val isEInk = LocalIsEInkTheme.current

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var showLicensesSheet by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportBackup { json ->
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open destination file")
                }
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    fun themedAccent(color: Color): Color = if (isEInk) primaryColor else color

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar (matches Task Details clean centered header)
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
                        .clickable(onClick = onBack)
                ) {
                    Icon(
                        imageVector = PratinityaIcons.ChevronLeft,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            val settingsScrollState = rememberScrollState()
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScrollbar(settingsScrollState, alwaysVisibleWhenScrollable = false)
                    .verticalScroll(settingsScrollState)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 32.dp)
            ) {
                // Live Backup / Restore feedback banner
                AnimatedVisibility(visible = backupState !is BackupUiState.Idle) {
                    when (val st = backupState) {
                        is BackupUiState.Working -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = "Processing backup...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        is BackupUiState.Success -> {
                            val accent = themedAccent(PratinityaLogbookGreen)
                            Surface(
                                color = accent.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = PratinityaIcons.CheckCircle,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = st.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { viewModel.clearBackupBanner() }
                                    ) {
                                        Icon(
                                            imageVector = PratinityaIcons.Close,
                                            contentDescription = "Dismiss",
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                        is BackupUiState.Error -> {
                            val accent = themedAccent(PriorityHighColor)
                            Surface(
                                color = accent.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = PratinityaIcons.Block,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = st.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { viewModel.clearBackupBanner() }
                                    ) {
                                        Icon(
                                            imageVector = PratinityaIcons.Close,
                                            contentDescription = "Dismiss",
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                        BackupUiState.Idle -> Unit
                    }
                }

                // Group 1: Appearance (Theme including E-Ink + Row Density)
                GroupedDetailsCard {
                    SettingsChoiceSection(
                        icon = PratinityaIcons.Palette,
                        iconTint = themedAccent(PratinityaEveningIndigo),
                        title = "Theme",
                        subtitle = "Choose your visual look"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                AppThemeMode.SYSTEM,
                                AppThemeMode.LIGHT,
                                AppThemeMode.DARK
                            ).forEach { mode ->
                                ComposerPillChip(
                                    label = mode.label,
                                    selected = prefs.themeMode == mode,
                                    accentColor = themedAccent(PratinityaEveningIndigo),
                                    onClick = { viewModel.setThemeMode(mode) }
                                )
                            }
                        }
                    }

                    InsetRowDivider()

                    SettingsToggleRow(
                        icon = PratinityaIcons.ViewAgenda,
                        iconTint = themedAccent(PratinityaBlue),
                        title = "Compact Task Rows",
                        subtitle = "Fit more tasks on screen at once",
                        checked = prefs.compactTaskRows,
                        onCheckedChange = viewModel::setCompactTaskRows
                    )
                }

                // Group 1.5: Sound & Haptics (Synthesized PCM Micro-Delights)
                GroupedDetailsCard {
                    SettingsChoiceSection(
                        icon = PratinityaIcons.VolumeUp,
                        iconTint = themedAccent(PratinityaLogbookGreen),
                        title = "Task Complete Sound",
                        subtitle = "Tap a sound to preview · Respects Silent mode"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CompletionSoundStyle.entries.forEach { style ->
                                ComposerPillChip(
                                    label = style.label,
                                    selected = prefs.completionSoundStyle == style,
                                    accentColor = themedAccent(PratinityaLogbookGreen),
                                    onClick = { viewModel.setCompletionSoundStyle(style) }
                                )
                            }
                        }
                    }

                    InsetRowDivider()

                    SettingsToggleRow(
                        icon = PratinityaIcons.Vibration,
                        iconTint = themedAccent(PratinityaAnytimeTeal),
                        title = "Haptic Feedback",
                        subtitle = "Subtle tactile vibrations on complete, delete & drag",
                        checked = prefs.hapticsEnabled,
                        onCheckedChange = viewModel::setHapticsEnabled
                    )

                    val lifecycleOwner = LocalLifecycleOwner.current
                    var notificationsAllowed by remember {
                        mutableStateOf(ExactAlarmPermissionHelper.areNotificationsEnabled(context))
                    }
                    var exactAlarmsAllowed by remember {
                        mutableStateOf(ExactAlarmPermissionHelper.canScheduleExactAlarms(context))
                    }

                    DisposableEffect(lifecycleOwner, context) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                notificationsAllowed = ExactAlarmPermissionHelper.areNotificationsEnabled(context)
                                exactAlarmsAllowed = ExactAlarmPermissionHelper.canScheduleExactAlarms(context)
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    InsetRowDivider()

                    SettingsActionRow(
                        icon = PratinityaIcons.NotificationsActive,
                        iconTint = themedAccent(if (notificationsAllowed) PratinityaLogbookGreen else PratinityaSomedayAmber),
                        title = "Notifications",
                        subtitle = if (notificationsAllowed) {
                            "Allowed · Reminder alerts can appear"
                        } else {
                            "Off · Tap to enable notifications in Android Settings"
                        },
                        onClick = { ExactAlarmPermissionHelper.openNotificationSettings(context) }
                    )

                    if (ExactAlarmPermissionHelper.requiresPermissionToggle()) {
                        InsetRowDivider()

                        SettingsActionRow(
                            icon = PratinityaIcons.Schedule,
                            iconTint = themedAccent(if (exactAlarmsAllowed) PratinityaLogbookGreen else PratinityaSomedayAmber),
                            title = "Exact Reminders",
                            subtitle = if (exactAlarmsAllowed) {
                                "Allowed · Reminders fire on the exact minute"
                            } else {
                                "Off · Tap to allow on-time alerts in Android Settings"
                            },
                            onClick = { ExactAlarmPermissionHelper.openExactAlarmSettings(context) }
                        )
                    }
                }

                // Group 2: Date & Time (Time Format + Start Day of Week)
                GroupedDetailsCard {
                    SettingsChoiceSection(
                        icon = PratinityaIcons.Schedule,
                        iconTint = themedAccent(PratinityaBlue),
                        title = "Time Format",
                        subtitle = "Preview: ${formatTimeMinutes(17 * 60 + 30)}"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TimeFormatPreference.entries.forEach { fmt ->
                                ComposerPillChip(
                                    label = fmt.label,
                                    selected = prefs.timeFormat == fmt,
                                    accentColor = themedAccent(PratinityaBlue),
                                    onClick = { viewModel.setTimeFormat(fmt) }
                                )
                            }
                        }
                    }

                    InsetRowDivider()

                    SettingsChoiceSection(
                        icon = PratinityaIcons.DateRange,
                        iconTint = themedAccent(PratinityaAnytimeTeal),
                        title = "Start of Week",
                        subtitle = "Sets weekly repeat & \"next week\" start"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StartOfWeekPreference.entries.forEach { day ->
                                ComposerPillChip(
                                    label = day.label,
                                    selected = prefs.startOfWeek == day,
                                    accentColor = themedAccent(PratinityaAnytimeTeal),
                                    onClick = { viewModel.setStartOfWeek(day) }
                                )
                            }
                        }
                    }
                }

                // Group 3: Workflow & Focus
                GroupedDetailsCard {
                    SettingsChoiceSection(
                        icon = PratinityaIcons.Star,
                        iconTint = themedAccent(PratinityaTodayYellow),
                        title = "Default Start Screen",
                        subtitle = "Screen shown when opening Pratinitya"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DefaultStartScreen.entries.forEach { start ->
                                ComposerPillChip(
                                    label = start.label,
                                    selected = prefs.defaultStartScreen == start,
                                    accentColor = themedAccent(PratinityaTodayYellow),
                                    leadingIcon = if (start == DefaultStartScreen.TODAY) PratinityaIcons.Star else PratinityaIcons.Inbox,
                                    leadingIconTint = themedAccent(if (start == DefaultStartScreen.TODAY) PratinityaTodayYellow else PratinityaBlue),
                                    onClick = { viewModel.setDefaultStartScreen(start) }
                                )
                            }
                        }
                    }

                    InsetRowDivider()

                    SettingsToggleRow(
                        icon = PratinityaIcons.Notes,
                        iconTint = themedAccent(PratinityaBlue),
                        title = "Smart Natural Language",
                        subtitle = "Auto-detect dates, times, priority & #tags",
                        checked = prefs.nlpEnabledByDefault,
                        onCheckedChange = viewModel::setNlpEnabledByDefault
                    )

                    InsetRowDivider()

                    SettingsToggleRow(
                        icon = PratinityaIcons.Delete,
                        iconTint = themedAccent(PriorityHighColor),
                        title = "Confirm Before Deleting",
                        subtitle = "Ask before deleting a task",
                        checked = prefs.confirmBeforeDelete,
                        onCheckedChange = viewModel::setConfirmBeforeDelete
                    )

                    InsetRowDivider()

                    SettingsChoiceSection(
                        icon = PratinityaIcons.Timer,
                        iconTint = themedAccent(FocusTimerCoral),
                        title = "Default Focus Length",
                        subtitle = "Focus session duration"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(15, 25, 45, 60).forEach { mins ->
                                ComposerPillChip(
                                    label = "${mins}m",
                                    selected = prefs.defaultFocusMinutes == mins,
                                    accentColor = themedAccent(FocusTimerCoral),
                                    onClick = { viewModel.setDefaultFocusMinutes(mins) }
                                )
                            }
                        }
                    }

                    InsetRowDivider()

                    SettingsChoiceSection(
                        icon = PratinityaIcons.Schedule,
                        iconTint = themedAccent(PratinityaBlue),
                        title = "Focus Timer Display",
                        subtitle = "Choose circular ring or vintage split-flap clock"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FocusTimerStyle.entries.forEach { style ->
                                ComposerPillChip(
                                    label = style.label,
                                    selected = prefs.focusTimerStyle == style,
                                    accentColor = themedAccent(PratinityaBlue),
                                    onClick = { viewModel.setFocusTimerStyle(style) }
                                )
                            }
                        }
                    }
                }

                // Group 4: Local Backup & Restore (100% Offline JSON)
                GroupedDetailsCard {
                    SettingsActionRow(
                        icon = PratinityaIcons.Upload,
                        iconTint = themedAccent(PratinityaLogbookGreen),
                        title = "Export Backup (.json)",
                        subtitle = "Save all tasks, areas, projects & settings offline",
                        onClick = {
                            val fileName = "pratinitya-backup-${LocalDate.now()}.json"
                            exportLauncher.launch(fileName)
                        }
                    )

                    InsetRowDivider()

                    SettingsActionRow(
                        icon = PratinityaIcons.Download,
                        iconTint = themedAccent(PratinityaSomedayAmber),
                        title = "Restore Backup (.json)",
                        subtitle = "Import a saved Pratinitya backup file",
                        onClick = {
                            restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        }
                    )
                }

                // Group 5: Help & Guides
                GroupedDetailsCard {
                    SettingsActionRow(
                        icon = PratinityaIcons.Sparkles,
                        iconTint = themedAccent(PratinityaBlue),
                        title = "Welcome Tour",
                        subtitle = "Replay the guided walkthrough anytime",
                        onClick = onOpenTutorial
                    )

                    InsetRowDivider()

                    SettingsActionRow(
                        icon = PratinityaIcons.Timer,
                        iconTint = themedAccent(FocusTimerCoral),
                        title = "Focus Timer Guide",
                        subtitle = "How timed focus sessions work",
                        onClick = { onOpenFeatureGuide(FeatureGuideType.FOCUS_TIMER) }
                    )

                    InsetRowDivider()

                    SettingsActionRow(
                        icon = PratinityaIcons.Edit,
                        iconTint = themedAccent(PratinityaSomedayAmber),
                        title = "Quick Smart Typing",
                        subtitle = "Optional date & time typing shortcuts",
                        onClick = { onOpenFeatureGuide(FeatureGuideType.SMART_TYPING) }
                    )

                    InsetRowDivider()

                    SettingsActionRow(
                        icon = PratinityaIcons.MenuBook,
                        iconTint = themedAccent(PratinityaAnytimeTeal),
                        title = "Open Source Licenses",
                        subtitle = "Fonts and third-party library notices",
                        onClick = { showLicensesSheet = true }
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Pratinitya · 100% Offline · Data stays on your device",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }

    if (showLicensesSheet) {
        OpenSourceLicensesSheet(onDismiss = { showLicensesSheet = false })
    }

    if (pendingRestoreUri != null) {
        val targetUri = pendingRestoreUri!!
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text("Restore Backup?") },
            text = {
                Text("This will replace your current tasks, areas, projects, and settings with the selected backup file.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestoreUri = null
                        viewModel.restoreBackup {
                            withContext(Dispatchers.IO) {
                                context.contentResolver.openInputStream(targetUri)?.bufferedReader(Charsets.UTF_8)?.use {
                                    it.readText()
                                } ?: error("Unable to read selected file")
                            }
                        }
                    }
                ) {
                    Text("Restore", color = themedAccent(PratinityaSomedayAmber), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsIconBadge(
    icon: ImageVector,
    tint: Color
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(tint.copy(alpha = 0.13f))
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun SettingsChoiceSection(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingsIconBadge(icon = icon, tint = iconTint)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        Box(modifier = Modifier.padding(start = 42.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        SettingsIconBadge(icon = icon, tint = iconTint)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        SettingsIconBadge(icon = icon, tint = iconTint)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

private data class OpenSourceNotice(
    val name: String,
    val copyright: String,
    val license: String,
    val details: String
)

private val openSourceNotices = listOf(
    OpenSourceNotice(
        name = "Google Sans",
        copyright = "Copyright 2025 The Google Sans Project Authors (github.com/googlefonts/googlesans)",
        license = "SIL Open Font License, Version 1.1",
        details = "Licensed under the SIL Open Font License 1.1 (https://openfontlicense.org). The font software is provided \"as is\", without warranty of any kind."
    ),
    OpenSourceNotice(
        name = "AndroidX & Jetpack Libraries",
        copyright = "Copyright The Android Open Source Project",
        license = "Apache License, Version 2.0",
        details = "Includes Jetpack Compose, Material 3, Navigation, Room, Lifecycle, Activity, Core KTX, and Glance AppWidget."
    ),
    OpenSourceNotice(
        name = "Dagger Hilt",
        copyright = "Copyright Google LLC",
        license = "Apache License, Version 2.0",
        details = "Dependency injection library for Android."
    ),
    OpenSourceNotice(
        name = "Kotlin & kotlinx.coroutines",
        copyright = "Copyright JetBrains s.r.o. and Kotlin Programming Language contributors",
        license = "Apache License, Version 2.0",
        details = "Kotlin standard library and coroutines runtime."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenSourceLicensesSheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        val licensesScrollState = rememberScrollState()
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScrollbar(licensesScrollState, alwaysVisibleWhenScrollable = true)
                .verticalScroll(licensesScrollState)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Open Source Licenses",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Pratinitya uses the following open-source font and software libraries. All UI icons and synthesized sound cues are original works.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            openSourceNotices.forEach { notice ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = notice.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = notice.license,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = notice.copyright,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = notice.details,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = "Apache License 2.0 full text: https://www.apache.org/licenses/LICENSE-2.0\nSIL Open Font License 1.1 full text: https://openfontlicense.org",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
