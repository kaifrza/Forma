package com.formastudio.poster.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.ui.theme.StudioColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Instagram-style 3-detent Draggable Bottom Sheet:
 * - Opens cleanly at its compact default height (keeping the canvas visible).
 * - Dragging the handle / top bar UP smoothly stretches the sheet all the way up to the header.
 * - Dragging DOWN from full height snaps back to default height first (or dismisses on fast/deep swipe).
 * - Tapping the handle or expand chevron toggles smoothly between default and full header height.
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

    // Unified vertical delta in pixels:
    //  0f               -> Default resting height
    //  > 0f             -> Expanded UPWARD toward top header (0 .. actualExpandSpanPx)
    //  < 0f             -> Dragged DOWNWARD below default height (dismiss slide)
    val sheetDeltaPx = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val sheetDefaultMaxHeight = maxHeight

    LaunchedEffect(visible) {
        if (visible) {
            isDragging = false
            sheetDeltaPx.snapTo(0f)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val availableHeightDp = this.maxHeight
        val fullHeightDp = (availableHeightDp - expandedTopPadding - 2.dp).coerceAtLeast(120.dp)
        val effectiveMinHeight = minHeight.coerceAtMost(fullHeightDp)
        val defaultHeightDp = sheetDefaultMaxHeight.coerceIn(effectiveMinHeight, fullHeightDp)

        val minHeightPx = with(density) { effectiveMinHeight.toPx() }
        val defaultHeightPx = with(density) { defaultHeightDp.toPx() }
        val fullHeightPx = with(density) { fullHeightDp.toPx() }.coerceAtLeast(defaultHeightPx)
        val dismissThresholdPx = with(density) { 82.dp.toPx() }
        val maxOverPullPx = with(density) { 16.dp.toPx() }

        var restingHeightPx by remember(title, defaultHeightDp) {
            mutableFloatStateOf(defaultHeightPx)
        }

        // Re-clamp cleanly if the active sheet tab changes while open
        LaunchedEffect(title, defaultHeightDp) {
            if (visible && !isDragging && sheetDeltaPx.value > 0f) {
                sheetDeltaPx.animateTo(
                    0f,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 440f)
                )
            }
        }

        val actualExpandSpanPx = (fullHeightPx - restingHeightPx).coerceAtLeast(0f)
        val canExpand = actualExpandSpanPx > with(density) { 28.dp.toPx() }
        val expandFraction = if (actualExpandSpanPx > 1f) {
            (sheetDeltaPx.value / actualExpandSpanPx).coerceIn(0f, 1f)
        } else 0f

        val latestExpandSpanPx by rememberUpdatedState(actualExpandSpanPx)
        val latestCanExpand by rememberUpdatedState(canExpand)
        val latestDismissThresholdPx by rememberUpdatedState(dismissThresholdPx)
        val latestMaxOverPullPx by rememberUpdatedState(maxOverPullPx)
        val latestOnDismiss by rememberUpdatedState(onDismiss)

        var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

        fun toggleExpand() {
            if (!latestCanExpand) return
            val target = if (sheetDeltaPx.value > latestExpandSpanPx * 0.5f) 0f else latestExpandSpanPx
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch {
                sheetDeltaPx.animateTo(
                    targetValue = target,
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f)
                )
            }
        }

        // Optional modal dim scrim (when explicitly enabled) OR subtle non-blocking depth tint while expanding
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
                    .background(Color.Black.copy(alpha = expandFraction * 0.24f))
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

            val isStretchedUp = sheetDeltaPx.value > 0.5f
            val stretchedHeightDp = with(density) {
                (restingHeightPx + sheetDeltaPx.value.coerceAtLeast(0f))
                    .coerceIn(restingHeightPx, fullHeightPx + maxOverPullPx)
                    .toDp()
            }
            val heightModifier = if (isStretchedUp) {
                Modifier.height(stretchedHeightDp)
            } else {
                Modifier.heightIn(min = effectiveMinHeight, max = defaultHeightDp)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset {
                        IntOffset(0, (-sheetDeltaPx.value).roundToInt().coerceAtLeast(0))
                    }
                    .then(heightModifier)
                    .onSizeChanged { sz ->
                        if (!isDragging && sheetDeltaPx.value <= 0.5f && sz.height > 0) {
                            restingHeightPx = sz.height.toFloat().coerceIn(minHeightPx, defaultHeightPx)
                        }
                    }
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
                // Instagram-Style Drag Handle & Header Zone (tracks root coordinates for 1:1 zero-jitter dragging!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { handleCoords = it }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startCoords = handleCoords ?: return@awaitEachGesture
                                if (!startCoords.isAttached) return@awaitEachGesture

                                val slop = viewConfiguration.touchSlop
                                val startRootY = startCoords.localToRoot(down.position).y
                                val startDeltaPx = sheetDeltaPx.value
                                val expandSpan = latestExpandSpanPx
                                val wasExpandedAtStart = expandSpan > 1f && startDeltaPx > expandSpan * 0.5f
                                val velocityTracker = VelocityTracker()
                                velocityTracker.addPosition(down.uptimeMillis, Offset(0f, startRootY))

                                var dragLocked = false
                                var cancelled = false

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        if (dragLocked) {
                                            isDragging = false
                                            val velocityY = velocityTracker.calculateVelocity().y
                                            val cur = sheetDeltaPx.value
                                            val span = latestExpandSpanPx
                                            val dismissPx = latestDismissThresholdPx

                                            val shouldExpandFull = latestCanExpand && (
                                                (velocityY < -520f && cur > -24f) ||
                                                    (!wasExpandedAtStart && cur >= span * 0.26f) ||
                                                    (wasExpandedAtStart && cur >= span * 0.72f && velocityY < 480f)
                                                )
                                            val shouldDismiss =
                                                cur <= -dismissPx ||
                                                    (!wasExpandedAtStart && velocityY > 680f && cur < 24f) ||
                                                    (wasExpandedAtStart && velocityY > 1550f && cur <= 0f)

                                            scope.launch {
                                                when {
                                                    shouldExpandFull -> {
                                                        if (!wasExpandedAtStart) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                        sheetDeltaPx.animateTo(
                                                            targetValue = span,
                                                            animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f)
                                                        )
                                                    }
                                                    shouldDismiss -> {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        latestOnDismiss()
                                                        sheetDeltaPx.snapTo(0f)
                                                    }
                                                    else -> {
                                                        if (wasExpandedAtStart) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                        sheetDeltaPx.animateTo(
                                                            targetValue = 0f,
                                                            animationSpec = spring(dampingRatio = 0.84f, stiffness = 440f)
                                                        )
                                                    }
                                                }
                                            }
                                        } else if (!cancelled && !change.isConsumed && latestCanExpand) {
                                            // Clean tap on the drag handle / header toggles default <-> full height
                                            toggleExpand()
                                        }
                                        break
                                    }

                                    val curCoords = handleCoords
                                    val curRootY = if (curCoords != null && curCoords.isAttached) {
                                        curCoords.localToRoot(change.position).y
                                    } else {
                                        startRootY
                                    }
                                    val totalMoveY = curRootY - startRootY

                                    if (!dragLocked) {
                                        if (change.isConsumed) {
                                            cancelled = true
                                            break
                                        }
                                        if (abs(totalMoveY) > slop) {
                                            dragLocked = true
                                            isDragging = true
                                        }
                                    }

                                    if (dragLocked) {
                                        change.consume()
                                        velocityTracker.addPosition(change.uptimeMillis, Offset(0f, curRootY))
                                        val desired = startDeltaPx - totalMoveY
                                        val span = latestExpandSpanPx
                                        val clamped = when {
                                            !latestCanExpand && desired > 0f -> (desired * 0.14f).coerceAtMost(latestMaxOverPullPx)
                                            desired > span -> {
                                                val over = desired - span
                                                span + (over * 0.16f).coerceAtMost(latestMaxOverPullPx)
                                            }
                                            else -> desired
                                        }
                                        scope.launch { sheetDeltaPx.snapTo(clamped) }
                                    }
                                }
                                isDragging = false
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 7.dp, bottom = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 38.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isDragging) StudioColors.Accent.copy(alpha = 0.75f)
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

                content()
            }
        }
    }
}
