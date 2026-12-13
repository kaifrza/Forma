package com.formastudio.poster.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.ui.theme.StudioColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Instagram-style 3-detent Draggable Bottom Sheet (fixed-height offset architecture):
 * - Opens smoothly at its compact default height (keeping the canvas visible).
 * - Dragging the handle / header UP slides smoothly all the way to the top header with zero flicker or disappearance.
 * - Dragging DOWN from full height stops at default height first, or dismisses cleanly when pulled below default.
 * - Tapping the drag handle or chevron toggles between default and full header height.
 */
@Composable
fun DraggableStudioSheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 180.dp,
    maxHeight: Dp = 400.dp,
    expandedTopPadding: Dp = 0.dp,
    showDimScrim: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val sheetDefaultMaxHeight = maxHeight

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val availableHeightDp = this.maxHeight
        val fullHeightDp = (availableHeightDp - expandedTopPadding - 2.dp).coerceAtLeast(120.dp)
        val effectiveMinHeight = minHeight.coerceAtMost(fullHeightDp)
        val defaultHeightDp = sheetDefaultMaxHeight.coerceIn(effectiveMinHeight, fullHeightDp)

        val fullHeightPx = with(density) { fullHeightDp.toPx() }.coerceAtLeast(1f)
        val defaultHeightPx = with(density) { defaultHeightDp.toPx() }.coerceIn(1f, fullHeightPx)
        val defaultOffsetPx = (fullHeightPx - defaultHeightPx).coerceAtLeast(0f)
        val dismissThresholdPx = with(density) { 82.dp.toPx() }
        val canExpand = defaultOffsetPx > with(density) { 28.dp.toPx() }

        // Offset from the top of the full-height sheet:
        //   0f              -> fully expanded up to header
        //   defaultOffsetPx -> compact default height
        //   > defaultOffset -> sliding downward to dismiss
        var offsetYPx by remember { mutableFloatStateOf(defaultOffsetPx) }
        var isExpanded by remember { mutableStateOf(false) }
        var isDragging by remember { mutableStateOf(false) }
        var snapJob by remember { mutableStateOf<Job?>(null) }

        LaunchedEffect(visible) {
            snapJob?.cancel()
            isDragging = false
            isExpanded = false
            offsetYPx = defaultOffsetPx
        }

        LaunchedEffect(defaultOffsetPx, title) {
            if (!isDragging) {
                snapJob?.cancel()
                offsetYPx = if (isExpanded && canExpand) 0f else defaultOffsetPx
            }
        }

        val expandFraction = if (defaultOffsetPx > 1f) {
            (1f - (offsetYPx / defaultOffsetPx)).coerceIn(0f, 1f)
        } else 0f

        val latestDefaultOffsetPx by rememberUpdatedState(defaultOffsetPx)
        val latestCanExpand by rememberUpdatedState(canExpand)
        val latestDismissThresholdPx by rememberUpdatedState(dismissThresholdPx)
        val latestOnDismiss by rememberUpdatedState(onDismiss)

        fun animateOffsetTo(target: Float, expandedState: Boolean) {
            snapJob?.cancel()
            isExpanded = expandedState
            val startVal = offsetYPx
            snapJob = scope.launch {
                animate(
                    initialValue = startVal,
                    targetValue = target,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 430f)
                ) { value, _ ->
                    offsetYPx = value
                }
            }
        }

        fun toggleExpand() {
            if (!latestCanExpand) return
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val expandNow = offsetYPx > latestDefaultOffsetPx * 0.5f
            animateOffsetTo(
                target = if (expandNow) 0f else latestDefaultOffsetPx,
                expandedState = expandNow
            )
        }

        // Optional modal dim scrim OR subtle depth tint as sheet expands toward header
        if (showDimScrim) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x88000000))
                        .clickable { onDismiss() }
                )
            }
        } else if (visible && expandFraction > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = expandFraction * 0.22f))
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 480f)
            ) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val topCornerRadius = (22f - expandFraction * 8f).dp
            val sheetShape = RoundedCornerShape(topStart = topCornerRadius, topEnd = topCornerRadius)
            val safeOffsetPx = offsetYPx.coerceAtLeast(0f)
            val bottomInsetDp = with(density) { safeOffsetPx.toDp() }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(fullHeightDp)
                    .offset { IntOffset(0, safeOffsetPx.roundToInt()) }
                    .shadow(18.dp, sheetShape)
                    .clip(sheetShape)
                    .background(StudioColors.Surface)
                    .border(
                        width = 1.dp,
                        color = StudioColors.Border,
                        shape = sheetShape
                    )
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {}
            ) {
                // Drag Handle + Header Bar (zero-lag synchronous offset tracking)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            var lastDragDelta = 0f
                            var startedExpanded = false
                            detectVerticalDragGestures(
                                onDragStart = {
                                    snapJob?.cancel()
                                    isDragging = true
                                    lastDragDelta = 0f
                                    startedExpanded = offsetYPx < latestDefaultOffsetPx * 0.5f
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    lastDragDelta = dragAmount
                                    offsetYPx = (offsetYPx + dragAmount).coerceAtLeast(0f)
                                },
                                onDragEnd = {
                                    isDragging = false
                                    val defOff = latestDefaultOffsetPx
                                    val dismissOff = defOff + latestDismissThresholdPx
                                    val cur = offsetYPx

                                    val shouldExpandFull = latestCanExpand && (
                                        (lastDragDelta < -8f && cur < defOff) ||
                                            (!startedExpanded && cur <= defOff * 0.74f) ||
                                            (startedExpanded && cur <= defOff * 0.28f && lastDragDelta < 8f)
                                        )
                                    val shouldDismiss =
                                        cur >= dismissOff ||
                                            (!startedExpanded && lastDragDelta > 14f && cur > defOff + 14f) ||
                                            (startedExpanded && lastDragDelta > 28f && cur > defOff + 36f)

                                    when {
                                        shouldExpandFull -> {
                                            if (!startedExpanded) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            animateOffsetTo(0f, expandedState = true)
                                        }
                                        shouldDismiss -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            snapJob?.cancel()
                                            isExpanded = false
                                            latestOnDismiss()
                                        }
                                        else -> {
                                            if (startedExpanded) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            animateOffsetTo(defOff, expandedState = false)
                                        }
                                    }
                                },
                                onDragCancel = {
                                    isDragging = false
                                    val target = if (isExpanded && latestCanExpand) 0f else latestDefaultOffsetPx
                                    animateOffsetTo(target, expandedState = target == 0f)
                                }
                            )
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { toggleExpand() }
                            .padding(top = 8.dp, bottom = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 38.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isDragging) StudioColors.Accent.copy(alpha = 0.8f)
                                    else StudioColors.TextMuted.copy(alpha = 0.42f)
                                )
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = title,
                            color = StudioColors.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (canExpand) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(StudioColors.Card)
                                        .clickable { toggleExpand() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = if (expandFraction > 0.5f) "Collapse" else "Expand",
                                        tint = StudioColors.TextSecondary,
                                        modifier = Modifier
                                            .size(17.dp)
                                            .graphicsLayer { rotationZ = expandFraction * 180f }
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(StudioColors.Card)
                                    .clickable { onDismiss() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = StudioColors.TextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.5f))

                // Content viewport dynamically matches visible sheet height above the bottom bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = bottomInsetDp)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        content()
                    }
                }
            }
        }
    }
}
