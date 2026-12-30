package com.suhaas.pratinitya.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Draws a thin, rounded vertical scrollbar on the trailing edge of a [ScrollState] viewport.
 *
 * Place this modifier **before** `Modifier.verticalScroll(state)` so it renders in viewport
 * coordinates instead of scrolling with the inner content.
 *
 * Reads animated alpha and scroll value exclusively inside the draw phase (`drawWithContent`)
 * so scrolling never triggers recomposition of the caller's screen.
 */
@Composable
fun Modifier.verticalScrollbar(
    state: ScrollState,
    alwaysVisibleWhenScrollable: Boolean = false,
    width: Dp = 3.5.dp,
    endPadding: Dp = 3.dp,
    verticalPadding: Dp = 8.dp,
    minThumbHeight: Dp = 28.dp,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
): Modifier {
    val canScroll by remember(state) {
        derivedStateOf { state.maxValue > 0 }
    }
    var isRecentlyActive by remember { mutableStateOf(false) }

    LaunchedEffect(state.isScrollInProgress, canScroll) {
        if (!canScroll) {
            isRecentlyActive = false
            return@LaunchedEffect
        }
        if (state.isScrollInProgress) {
            isRecentlyActive = true
        } else if (isRecentlyActive) {
            delay(850L)
            isRecentlyActive = false
        }
    }

    val targetAlpha = when {
        !canScroll -> 0f
        isRecentlyActive -> 0.58f
        alwaysVisibleWhenScrollable -> 0.34f
        else -> 0f
    }
    val thumbAlphaState = animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = if (isRecentlyActive) 120 else 360),
        label = "verticalScrollbarAlpha"
    )

    return this.drawWithContent {
        drawContent()
        val thumbAlpha = thumbAlphaState.value
        val maxScrollInt = state.maxValue
        if (thumbAlpha <= 0.01f || maxScrollInt <= 0 || size.height <= 0f) return@drawWithContent

        val widthPx = width.toPx()
        val endPadPx = endPadding.toPx()
        val vPadPx = verticalPadding.toPx().coerceAtMost(size.height * 0.2f)
        val trackHeight = (size.height - vPadPx * 2f).coerceAtLeast(0f)
        if (trackHeight <= 4f) return@drawWithContent

        val minThumbPx = minThumbHeight.toPx().coerceAtMost(trackHeight)
        val totalContentHeight = trackHeight + maxScrollInt.toFloat()
        if (totalContentHeight <= 0f) return@drawWithContent

        val thumbHeight = ((trackHeight / totalContentHeight) * trackHeight)
            .coerceIn(minThumbPx, trackHeight)
        val scrollFraction = (state.value.toFloat() / maxScrollInt.toFloat()).coerceIn(0f, 1f)
        val thumbTop = vPadPx + scrollFraction * (trackHeight - thumbHeight)

        drawRoundRect(
            color = color.copy(alpha = thumbAlpha),
            topLeft = Offset(x = size.width - widthPx - endPadPx, y = thumbTop),
            size = Size(width = widthPx, height = thumbHeight),
            cornerRadius = CornerRadius(widthPx / 2f, widthPx / 2f)
        )
    }
}

/**
 * Draws a thin, rounded vertical scrollbar on the trailing edge of a [LazyListState] viewport.
 *
 * Automatically stays hidden whenever all items fit inside the viewport, and reads animated
 * alpha inside `drawWithContent` to avoid recomposing the host screen during scroll.
 */
@Composable
fun Modifier.lazyColumnScrollbar(
    state: LazyListState,
    alwaysVisibleWhenScrollable: Boolean = false,
    width: Dp = 3.5.dp,
    endPadding: Dp = 3.dp,
    verticalPadding: Dp = 8.dp,
    minThumbHeight: Dp = 28.dp,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
): Modifier {
    val canScroll by remember(state) {
        derivedStateOf { state.canScrollForward || state.canScrollBackward }
    }
    var isRecentlyActive by remember { mutableStateOf(false) }

    LaunchedEffect(state.isScrollInProgress, canScroll) {
        if (!canScroll) {
            isRecentlyActive = false
            return@LaunchedEffect
        }
        if (state.isScrollInProgress) {
            isRecentlyActive = true
        } else if (isRecentlyActive) {
            delay(850L)
            isRecentlyActive = false
        }
    }

    val targetAlpha = when {
        !canScroll -> 0f
        isRecentlyActive -> 0.58f
        alwaysVisibleWhenScrollable -> 0.34f
        else -> 0f
    }
    val thumbAlphaState = animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = if (isRecentlyActive) 120 else 360),
        label = "lazyColumnScrollbarAlpha"
    )

    return this.drawWithContent {
        drawContent()
        val thumbAlpha = thumbAlphaState.value
        if (thumbAlpha <= 0.01f || !canScroll || size.height <= 0f) return@drawWithContent

        val layoutInfo = state.layoutInfo
        val visibleItems = layoutInfo.visibleItemsInfo
        val totalItems = layoutInfo.totalItemsCount
        if (visibleItems.isEmpty() || totalItems <= 0) return@drawWithContent

        val widthPx = width.toPx()
        val endPadPx = endPadding.toPx()
        val vPadPx = verticalPadding.toPx().coerceAtMost(size.height * 0.2f)
        val trackHeight = (size.height - vPadPx * 2f).coerceAtLeast(0f)
        if (trackHeight <= 4f) return@drawWithContent

        val minThumbPx = minThumbHeight.toPx().coerceAtMost(trackHeight)
        val avgItemSize = visibleItems.sumOf { it.size }.toFloat() / visibleItems.size.toFloat()
        if (avgItemSize <= 0f) return@drawWithContent

        val estimatedTotalHeight = (avgItemSize * totalItems +
            layoutInfo.beforeContentPadding +
            layoutInfo.afterContentPadding).coerceAtLeast(trackHeight + 1f)

        val thumbHeight = ((trackHeight / estimatedTotalHeight) * trackHeight)
            .coerceIn(minThumbPx, trackHeight)

        val scrollFraction = when {
            !state.canScrollBackward -> 0f
            !state.canScrollForward -> 1f
            else -> {
                val first = visibleItems.first()
                val estimatedOffset = (first.index * avgItemSize - first.offset).coerceAtLeast(0f)
                val maxEstimatedScroll = (estimatedTotalHeight - trackHeight).coerceAtLeast(1f)
                (estimatedOffset / maxEstimatedScroll).coerceIn(0f, 1f)
            }
        }
        val thumbTop = vPadPx + scrollFraction * (trackHeight - thumbHeight)

        drawRoundRect(
            color = color.copy(alpha = thumbAlpha),
            topLeft = Offset(x = size.width - widthPx - endPadPx, y = thumbTop),
            size = Size(width = widthPx, height = thumbHeight),
            cornerRadius = CornerRadius(widthPx / 2f, widthPx / 2f)
        )
    }
}
