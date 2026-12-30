package com.suhaas.pratinitya.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhaas.pratinitya.domain.model.TodayViewMode
import com.suhaas.pratinitya.ui.components.AnimatedStrikeTitle
import com.suhaas.pratinitya.ui.components.CircularCheckbox
import com.suhaas.pratinitya.ui.components.verticalScrollbar
import com.suhaas.pratinitya.ui.icons.PratinityaIcons
import com.suhaas.pratinitya.ui.theme.PriorityHighColor
import com.suhaas.pratinitya.ui.theme.PratinityaMotion
import com.suhaas.pratinitya.ui.theme.PratinityaAnytimeTeal
import com.suhaas.pratinitya.ui.theme.PratinityaBlue
import com.suhaas.pratinitya.ui.theme.PratinityaLogbookGreen
import com.suhaas.pratinitya.ui.theme.FocusTimerCoral
import com.suhaas.pratinitya.ui.theme.PratinityaSomedayAmber
import com.suhaas.pratinitya.ui.theme.PratinityaTodayYellow
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class GuidedTourStep {
    WELCOME,
    DAILY_ACTIONS,
    TODAY_VIEWS,
    MENU_LISTS,
    MENU_AREAS_PROJECTS
}

enum class FeatureGuideType {
    FOCUS_TIMER,
    SMART_TYPING
}

/**
 * Full-screen intro slides (Step 1: Welcome, Step 2: Slow animated Add -> Tick -> Delete).
 * After Step 2, the tour transitions seamlessly to live in-app spotlights on Today and the Menu Drawer.
 */
@Composable
fun WelcomeSlidesOverlay(
    step: GuidedTourStep,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit
) {
    BackHandler {
        if (step == GuidedTourStep.DAILY_ACTIONS) onBack() else onSkip()
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            // Top bar: page count + Skip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (step == GuidedTourStep.WELCOME) "1 / 2" else "2 / 2",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onSkip) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Slide body
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    fadeIn(PratinityaMotion.emphasizedTween(220)) togetherWith
                        fadeOut(PratinityaMotion.emphasizedTween(160))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "welcomeSlideContent"
            ) { activeStep ->
                when (activeStep) {
                    GuidedTourStep.WELCOME -> WelcomeIntroSlide()
                    else -> DailyActionsAnimationSlide()
                }
            }

            // Bottom indicator dots + Back / Next buttons
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(GuidedTourStep.WELCOME, GuidedTourStep.DAILY_ACTIONS).forEach { dotStep ->
                        val active = dotStep == step
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 24.dp else 7.dp,
                            animationSpec = PratinityaMotion.emphasizedTween(220),
                            label = "welcomeDotWidth"
                        )
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (step == GuidedTourStep.DAILY_ACTIONS) {
                        TextButton(
                            onClick = onBack,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = "Back",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = onNext,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Next",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeIntroSlide() {
    val welcomeScrollState = rememberScrollState()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollbar(welcomeScrollState, alwaysVisibleWhenScrollable = true)
            .verticalScroll(welcomeScrollState)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 4.dp,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = PratinityaIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        Text(
            text = "Welcome to Pratinitya",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Your calm, simple daily planner for tasks, reminders, and everyday routines.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 24.sp
        )

        Spacer(Modifier.height(20.dp))

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = CircleShape
        ) {
            Text(
                text = "100% offline  ·  No sign-up needed",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
    }
}

/**
 * Calm, deliberate looping animation showing:
 *   Stage 0: Add a task (tapping + -> "Buy milk · 6:00 PM" appears)  [4.4s total]
 *   Stage 1: Tick it off (circle fills + strike-through)             [3.8s]
 *   Stage 2: Swipe left to delete (reveals Delete + Undo)            [4.0s]
 *
 * Users can also tap any of the 3 stage pills to jump/re-watch at their own pace.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyActionsAnimationSlide() {
    var stage by remember { mutableIntStateOf(0) } // 0 = Add, 1 = Tick off, 2 = Swipe delete
    var fabPressPulse by remember { mutableStateOf(false) }
    var cardVisibleInAddStage by remember { mutableStateOf(false) }
    var manualJumpNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(stage, manualJumpNonce) {
        when (stage) {
            0 -> {
                cardVisibleInAddStage = false
                fabPressPulse = true
                delay(650L)
                fabPressPulse = false
                cardVisibleInAddStage = true
                delay(3750L)
                stage = 1
            }
            1 -> {
                fabPressPulse = false
                cardVisibleInAddStage = true
                delay(3800L)
                stage = 2
            }
            else -> {
                fabPressPulse = false
                cardVisibleInAddStage = true
                delay(4000L)
                stage = 0
            }
        }
    }

    val isCardShown = stage > 0 || cardVisibleInAddStage
    val isTicked = stage == 1
    val isSwipedDelete = stage == 2

    val cardAlpha by animateFloatAsState(
        targetValue = when {
            !isCardShown -> 0f
            isSwipedDelete -> 0.25f
            else -> 1f
        },
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "demoCardAlpha"
    )
    val cardOffsetX by animateDpAsState(
        targetValue = if (isSwipedDelete) (-170).dp else 0.dp,
        animationSpec = tween(480, easing = FastOutSlowInEasing),
        label = "demoCardSwipeX"
    )
    val cardOffsetY by animateDpAsState(
        targetValue = if (!isCardShown) 18.dp else 0.dp,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "demoCardEnterY"
    )
    val fabScale by animateFloatAsState(
        targetValue = if (fabPressPulse) 0.86f else 1f,
        animationSpec = tween(220),
        label = "demoFabScale"
    )

    val stageTitles = listOf("1. Add", "2. Tick off", "3. Delete")
    val stageHeading = when (stage) {
        0 -> "Add a task anytime"
        1 -> "Tick it off when done"
        else -> "Swipe left to delete"
    }
    val stageDescription = when (stage) {
        0 -> "Tap the + button to write a task and optionally pick a time or reminder."
        1 -> "Tap the circle on the left to complete it and clear your list."
        else -> "Made a mistake? Swipe left on any task to move it to Trash — with quick Undo."
    }

    val dailyScrollState = rememberScrollState()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollbar(dailyScrollState, alwaysVisibleWhenScrollable = true)
            .verticalScroll(dailyScrollState)
    ) {
        // Clickable stage pills (wrap gracefully on large font/display sizes)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            stageTitles.forEachIndexed { idx, label ->
                val selected = stage == idx
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    shape = CircleShape,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            stage = idx
                            manualJumpNonce++
                        }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Live demo stage frame using real app theme surfaces
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 196.dp)
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = PratinityaIcons.Star,
                        contentDescription = null,
                        tint = PratinityaTodayYellow,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Today",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Task card + swipe delete reveal
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                ) {
                    // Delete reveal layer behind card
                    if (isSwipedDelete) {
                        Surface(
                            color = MaterialTheme.colorScheme.error,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.matchParentSize()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 18.dp)
                            ) {
                                Icon(
                                    imageVector = PratinityaIcons.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onError,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Moved to Trash · Undo",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onError
                                )
                            }
                        }
                    }

                    // Sample Task Card
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(x = cardOffsetX, y = cardOffsetY)
                            .graphicsLayer { alpha = cardAlpha }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            CircularCheckbox(
                                checked = isTicked,
                                onCheckedChange = {},
                                uncheckedBorderColor = MaterialTheme.colorScheme.primary,
                                checkedFillColor = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                AnimatedStrikeTitle(
                                    text = "Buy milk",
                                    completed = isTicked
                                )
                                Spacer(Modifier.height(2.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = PratinityaIcons.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isTicked) "Completed" else "6:00 PM · Reminder on",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom row with animated + FAB
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            stage == 0 && !isCardShown -> "Tapping + to add a task…"
                            stage == 0 -> "Added to Today"
                            stage == 1 -> "Checked off!"
                            else -> "Swiped left to delete"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(14.dp),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer {
                                scaleX = fabScale
                                scaleY = fabScale
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = PratinityaIcons.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                fadeIn(tween(240)) togetherWith fadeOut(tween(180))
            },
            label = "demoCaption"
        ) { _ ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Text(
                    text = stageHeading,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stageDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    lineHeight = 21.sp
                )
            }
        }
    }
}

/**
 * Live in-app spotlight coach-mark overlay drawn on top of the real Today screen (Step 3)
 * and the real open Menu Drawer (Steps 4 & 5).
 */
@Composable
fun LiveSpotlightTourOverlay(
    step: GuidedTourStep,
    targetBoundsInRoot: Rect?,
    todayViewMode: TodayViewMode,
    onSelectTodayView: (TodayViewMode) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit
) {
    BackHandler {
        onBack()
    }

    val density = LocalDensity.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val cutoutPadPx = with(density) { 8.dp.toPx() }
    val cutoutCornerPx = with(density) { 18.dp.toPx() }

    val pulseTransition = rememberInfiniteTransition(label = "spotlightPulse")
    val ringAlpha by pulseTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringAlpha"
    )

    val validRect = targetBoundsInRoot?.takeIf { it.width > 4f && it.height > 4f }
    val horizontalPadPx = with(density) {
        if (step == GuidedTourStep.TODAY_VIEWS) 8.dp.toPx() else (-6).dp.toPx()
    }
    val verticalPadPx = with(density) {
        if (step == GuidedTourStep.TODAY_VIEWS) 8.dp.toPx() else 4.dp.toPx()
    }
    val paddedRect = validRect?.let {
        val left = (it.left - horizontalPadPx).coerceAtLeast(0f)
        val top = (it.top - verticalPadPx).coerceAtLeast(0f)
        val right = (it.right + horizontalPadPx).coerceAtLeast(left + 8f)
        val bottom = (it.bottom + verticalPadPx).coerceAtLeast(top + 8f)
        Rect(left = left, top = top, right = right, bottom = bottom)
    }

    val latestSelectTodayView by rememberUpdatedState(onSelectTodayView)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(step, paddedRect, validRect) {
                detectTapGestures { offset ->
                    if (step == GuidedTourStep.TODAY_VIEWS && paddedRect != null && paddedRect.contains(offset)) {
                        val baseRect = validRect ?: paddedRect
                        val splitX = baseRect.left + baseRect.width * 0.40f
                        val targetMode = if (offset.x < splitX) {
                            TodayViewMode.LIST
                        } else {
                            TodayViewMode.TIMELINE
                        }
                        latestSelectTodayView(targetMode)
                    }
                }
            }
    ) {
        val rootHeightPx = constraints.maxHeight.toFloat()
        val statusBarTopPx = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
        val navBarBottomPx = with(density) { WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx() }
        val cardGapPx = with(density) { 14.dp.toPx() }

        // Scrim with true transparent cutout punching through to the live UI
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        ) {
            drawRect(color = Color.Black.copy(alpha = 0.62f))
            if (paddedRect != null) {
                val topLeft = Offset(paddedRect.left, paddedRect.top)
                val size = Size(paddedRect.width, paddedRect.height)
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = topLeft,
                    size = size,
                    cornerRadius = CornerRadius(cutoutCornerPx, cutoutCornerPx),
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = primaryColor.copy(alpha = ringAlpha),
                    topLeft = topLeft,
                    size = size,
                    cornerRadius = CornerRadius(cutoutCornerPx, cutoutCornerPx),
                    style = Stroke(width = 3.dp.toPx())
                )
            }
        }

        // Smart placement: always anchor on whichever vertical side of the cutout has more free space
        val placeBelow = when {
            paddedRect == null -> true
            step == GuidedTourStep.TODAY_VIEWS -> true
            step == GuidedTourStep.MENU_LISTS -> true
            else -> {
                val spaceBelow = rootHeightPx - navBarBottomPx - paddedRect.bottom
                val spaceAbove = paddedRect.top - statusBarTopPx
                spaceBelow >= spaceAbove
            }
        }

        val minCardHeightPx = with(density) { 210.dp.toPx() }
        val maxScreenCardHeightPx = (rootHeightPx - statusBarTopPx - navBarBottomPx - cardGapPx * 2f)
            .coerceAtLeast(180f)
        val effectiveMinCardHeightPx = minCardHeightPx.coerceAtMost(maxScreenCardHeightPx)
        val cardModifier = if (paddedRect != null && placeBelow) {
            val desiredTopPx = (paddedRect.bottom + cardGapPx).coerceAtLeast(statusBarTopPx + cardGapPx)
            val maxAllowedTopPx = (rootHeightPx - navBarBottomPx - cardGapPx - effectiveMinCardHeightPx)
                .coerceAtLeast(statusBarTopPx + cardGapPx)
            val clampedTopPx = desiredTopPx.coerceAtMost(maxAllowedTopPx)
            val maxAvailDp = with(density) {
                (rootHeightPx - navBarBottomPx - clampedTopPx - cardGapPx)
                    .coerceIn(effectiveMinCardHeightPx, maxScreenCardHeightPx)
                    .toDp()
            }
            Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, clampedTopPx.roundToInt()) }
                .heightIn(max = maxAvailDp)
                .padding(horizontal = 16.dp)
        } else if (paddedRect != null && !placeBelow) {
            val desiredBottomOffsetPx = (rootHeightPx - paddedRect.top + cardGapPx)
                .coerceAtLeast(navBarBottomPx + cardGapPx)
            val maxAllowedBottomOffsetPx = (rootHeightPx - statusBarTopPx - cardGapPx - effectiveMinCardHeightPx)
                .coerceAtLeast(navBarBottomPx + cardGapPx)
            val clampedBottomOffsetPx = desiredBottomOffsetPx.coerceAtMost(maxAllowedBottomOffsetPx)
            val maxAvailDp = with(density) {
                (rootHeightPx - clampedBottomOffsetPx - statusBarTopPx - cardGapPx)
                    .coerceIn(effectiveMinCardHeightPx, maxScreenCardHeightPx)
                    .toDp()
            }
            Modifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset(0, -clampedBottomOffsetPx.roundToInt()) }
                .heightIn(max = maxAvailDp)
                .padding(horizontal = 16.dp)
        } else {
            val maxAvailDp = with(density) { maxScreenCardHeightPx.toDp() }
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .heightIn(max = maxAvailDp)
                .padding(horizontal = 16.dp, vertical = 20.dp)
        }

        val spotlightScrollState = rememberScrollState()
        LaunchedEffect(step) {
            spotlightScrollState.scrollTo(0)
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = cardModifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScrollbar(
                            state = spotlightScrollState,
                            alwaysVisibleWhenScrollable = true,
                            endPadding = 5.dp,
                            verticalPadding = 12.dp
                        )
                        .verticalScroll(spotlightScrollState)
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 12.dp)
                ) {
                    when (step) {
                        GuidedTourStep.TODAY_VIEWS -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Two Ways to View Today",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Step 3 of 5",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SpotlightBulletRow(
                                    label = "List",
                                    description = "A clean checklist of everything planned for today."
                                )
                                SpotlightBulletRow(
                                    label = "Timeline",
                                    description = "Tasks with a time shown in order from morning to night."
                                )
                            }

                            // Let the user try toggling live right from the card too!
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val nextMode = if (todayViewMode == TodayViewMode.LIST) {
                                            TodayViewMode.TIMELINE
                                        } else {
                                            TodayViewMode.LIST
                                        }
                                        onSelectTodayView(nextMode)
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = if (todayViewMode == TodayViewMode.LIST) {
                                            "Tap here or above to preview Timeline"
                                        } else {
                                            "Tap here or above to switch back to List"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        GuidedTourStep.MENU_LISTS -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Your Everyday Lists",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Step 4 of 5",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DrawerLegendRow(
                                    icon = PratinityaIcons.Inbox,
                                    tint = PratinityaBlue,
                                    title = "Inbox",
                                    desc = "Quick place to drop new tasks"
                                )
                                DrawerLegendRow(
                                    icon = PratinityaIcons.Star,
                                    tint = PratinityaTodayYellow,
                                    title = "Today",
                                    desc = "What you plan to do today"
                                )
                                DrawerLegendRow(
                                    icon = PratinityaIcons.DateRange,
                                    tint = PriorityHighColor,
                                    title = "Upcoming",
                                    desc = "Tasks scheduled for future dates"
                                )
                                DrawerLegendRow(
                                    icon = PratinityaIcons.Archive,
                                    tint = PratinityaSomedayAmber,
                                    title = "Someday",
                                    desc = "Ideas for later, with no date yet"
                                )
                                DrawerLegendRow(
                                    icon = PratinityaIcons.MenuBook,
                                    tint = PratinityaLogbookGreen,
                                    title = "Logbook",
                                    desc = "All your completed tasks"
                                )
                            }
                        }

                        GuidedTourStep.MENU_AREAS_PROJECTS -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Areas & Projects",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Step 5 of 5",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Icon(
                                            imageVector = PratinityaIcons.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Areas (e.g. Home, Work)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Ongoing parts of everyday life.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(PratinityaAnytimeTeal.copy(alpha = 0.14f))
                                    ) {
                                        Icon(
                                            imageVector = PratinityaIcons.ViewAgenda,
                                            contentDescription = null,
                                            tint = PratinityaAnytimeTeal,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Projects (e.g. Goa Trip)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PratinityaAnytimeTeal
                                        )
                                        Text(
                                            text = "Goals with a finish line, marked by color.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        else -> Unit
                    }
                }

                if (spotlightScrollState.maxValue > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 14.dp)
                ) {
                    SpotlightFooter(
                        primaryLabel = if (step == GuidedTourStep.MENU_AREAS_PROJECTS) "Get Started" else "Next",
                        onBack = onBack,
                        onSkip = if (step == GuidedTourStep.MENU_AREAS_PROJECTS) null else onSkip,
                        onPrimary = onNext
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotlightBulletRow(
    label: String,
    description: String
) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)) {
                append("$label: ")
            }
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                append(description)
            }
        },
        style = MaterialTheme.typography.bodySmall,
        lineHeight = 19.sp
    )
}

@Composable
private fun DrawerLegendRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    desc: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)) {
                    append(title)
                }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                    append(" — $desc")
                }
            },
            style = MaterialTheme.typography.bodySmall,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun SpotlightFooter(
    primaryLabel: String,
    onBack: () -> Unit,
    onSkip: (() -> Unit)?,
    onPrimary: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(
                onClick = onBack,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Back",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onSkip != null) {
                TextButton(
                    onClick = onSkip,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Button(
            onClick = onPrimary,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Calm one-card bottom sheet used for just-in-time feature guides (e.g. Focus Timer on first tap)
 * and re-opening individual guides from Settings -> Help & Guides.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureGuideBottomSheet(
    guide: FeatureGuideType,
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
        val guideScrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScrollbar(
                        state = guideScrollState,
                        alwaysVisibleWhenScrollable = true,
                        endPadding = 5.dp
                    )
                    .verticalScroll(guideScrollState)
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 16.dp)
            ) {
                when (guide) {
                FeatureGuideType.FOCUS_TIMER -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(FocusTimerCoral.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = PratinityaIcons.Timer,
                                contentDescription = null,
                                tint = FocusTimerCoral,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = "Focus on One Task",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text(
                        text = "Pick any task and start a simple timer (like 25 minutes) without distractions. Pratinitya gently alerts you when it's time for a break.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 21.sp
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(3.dp, FocusTimerCoral, CircleShape)
                                ) {
                                    Text(
                                        text = "25:00",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Focus Session",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "5m · 15m · 25m · Custom",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                color = FocusTimerCoral,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "Start",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                FeatureGuideType.SMART_TYPING -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(
                                imageVector = PratinityaIcons.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = "Quick Smart Typing",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text(
                        text = "Optional shortcut: type a date or time right inside your task name and Pratinitya sets it automatically. You can always use the date & time buttons instead.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 21.sp
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = buildAnnotatedString {
                                        append("“Call doctor ")
                                        withStyle(
                                            SpanStyle(
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        ) {
                                            append("tomorrow 5pm")
                                        }
                                        append("”")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Sets:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "Tomorrow",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "5:00 PM",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }

            if (guideScrollState.maxValue > 0) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(top = 12.dp, bottom = 22.dp)
            ) {
                Text(
                    text = "Got it",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
