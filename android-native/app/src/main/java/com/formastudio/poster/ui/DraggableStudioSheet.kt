package com.formastudio.poster.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.formastudio.poster.ui.theme.StudioColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val SheetTopShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

/**
 * Rock-solid Instagram-style 3-detent Draggable Bottom Sheet.
 *
 * Uses pure 2D layout height + gradient shadow with ZERO hardware RenderNode elevation
 * (Modifier.shadow), ZERO AnimatedVisibility graphicsLayer nesting, and ZERO dynamic shape
 * reallocations — completely eliminating HWUI/MIUI/HyperOS disappearing-sheet glitches when
 * dragging up to the top header or back to default height.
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
    if (!visible) return

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val sheetDefaultMaxHeight = maxHeight

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(10f)
    ) {
        val shadowStripDp = 12.dp
        val availableHeightDp = this.maxHeight
        val fullHeightDp = (availableHeightDp - expandedTopPadding - shadowStripDp - 2.dp).coerceAtLeast(120.dp)
        val effectiveMinHeight = minHeight.coerceAtMost(fullHeightDp)
        val defaultHeightDp = sheetDefaultMaxHeight.coerceIn(effectiveMinHeight, fullHeightDp)

        val fullHeightPx = with(density) { fullHeightDp.toPx() }.coerceAtLeast(1f)
        val defaultHeightPx = with(density) { defaultHeightDp.toPx() }.coerceIn(1f, fullHeightPx)
        val dismissThresholdPx = with(density) { 80.dp.toPx() }
        val canExpand = (fullHeightPx - defaultHeightPx) > with(density) { 28.dp.toPx() }

        var sheetHeightPx by remember { mutableFloatStateOf(defaultHeightPx) }
        var isExpanded by remember { mutableStateOf(false) }
        var isDragging by remember { mutableStateOf(false) }
        var startedExpanded by remember { mutableStateOf(false) }
        var snapJob by remember { mutableStateOf<Job?>(null) }

        val latestFullHeightPx by rememberUpdatedState(fullHeightPx)
        val latestDefaultHeightPx by rememberUpdatedState(defaultHeightPx)
        val latestCanExpand by rememberUpdatedState(canExpand)
        val latestDismissThresholdPx by rememberUpdatedState(dismissThresholdPx)
        val latestOnDismiss by rememberUpdatedState(onDismiss)

        fun animateHeightTo(target: Float, expandedState: Boolean) {
            snapJob?.cancel()
            isExpanded = expandedState
            val clampedTarget = target.coerceIn(1f, latestFullHeightPx)
            val startVal = sheetHeightPx.coerceIn(0f, latestFullHeightPx)
            snapJob = scope.launch {
                animate(
                    initialValue = startVal,
                    targetValue = clampedTarget,
                    animationSpec = spring(dampingRatio = 1.0f, stiffness = 460f)
                ) { value, _ ->
                    sheetHeightPx = value.coerceIn(0f, latestFullHeightPx)
                }
            }
        }

        fun toggleExpand() {
            if (!latestCanExpand) return
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val mid = (latestDefaultHeightPx + latestFullHeightPx) * 0.5f
            val expandNow = sheetHeightPx < mid
            animateHeightTo(
                target = if (expandNow) latestFullHeightPx else latestDefaultHeightPx,
                expandedState = expandNow
            )
        }

        // Smoothly adjust height when switching sheet tabs or when soft keyboard resizes viewport
        LaunchedEffect(defaultHeightPx, fullHeightPx, title) {
            if (!isDragging) {
                snapJob?.cancel()
                sheetHeightPx = if (isExpanded && canExpand) fullHeightPx else defaultHeightPx
            }
        }

        val expandRange = (fullHeightPx - defaultHeightPx).coerceAtLeast(1f)
        val expandFraction = if (canExpand) {
            ((sheetHeightPx - defaultHeightPx) / expandRange).coerceIn(0f, 1f)
        } else 0f

        // Modal dim scrim only when explicitly requested (e.g. Home "New Design Canvas" modal)
        if (showDimScrim) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x88000000))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { onDismiss() }
            )
        }

        val currentHeightDp = with(density) {
            sheetHeightPx.coerceIn(48f, fullHeightPx).toDp()
        }

        val draggableState = rememberDraggableState { deltaPx ->
            // Dragging UP gives negative deltaPx -> increases sheet height; DOWN decreases height
            sheetHeightPx = (sheetHeightPx - deltaPx).coerceIn(0f, latestFullHeightPx)
        }

        // Bottom-anchored wrapper: soft 2D gradient top shadow + solid sheet surface (0 hardware shadow layers)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            // Pure 2D soft drop shadow above the top edge of the sheet (zero RenderNode elevation bugs)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(shadowStripDp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.12f + expandFraction * 0.06f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(currentHeightDp)
                    .background(StudioColors.Surface, SheetTopShape)
                    .border(
                        width = 1.dp,
                        color = StudioColors.Border,
                        shape = SheetTopShape
                    )
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {}
            ) {
                // Drag Handle + Header Bar (uses official Compose Foundation vertical draggable)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = draggableState,
                            onDragStarted = {
                                snapJob?.cancel()
                                isDragging = true
                                val mid = (latestDefaultHeightPx + latestFullHeightPx) * 0.5f
                                startedExpanded = sheetHeightPx > mid
                            },
                            onDragStopped = { velocityPxPerSec ->
                                isDragging = false
                                val defH = latestDefaultHeightPx
                                val fullH = latestFullHeightPx
                                val cur = sheetHeightPx
                                val span = (fullH - defH).coerceAtLeast(1f)

                                val shouldExpandFull = latestCanExpand && (
                                    (velocityPxPerSec < -650f && cur > defH - 24f) ||
                                        (!startedExpanded && cur >= defH + span * 0.24f && velocityPxPerSec < 450f) ||
                                        (startedExpanded && cur >= defH + span * 0.68f && velocityPxPerSec < 450f)
                                    )

                                val shouldDismiss =
                                    cur <= (defH - latestDismissThresholdPx).coerceAtLeast(48f) ||
                                        (!startedExpanded && velocityPxPerSec > 900f && cur < defH - 12f) ||
                                        (startedExpanded && velocityPxPerSec > 1600f && cur < defH - 24f)

                                when {
                                    shouldExpandFull -> {
                                        if (!startedExpanded) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        animateHeightTo(fullH, expandedState = true)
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
                                        animateHeightTo(defH, expandedState = false)
                                    }
                                }
                            }
                        )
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
                                    if (isDragging) StudioColors.Accent.copy(alpha = 0.85f)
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
                                        imageVector = if (expandFraction > 0.5f) {
                                            Icons.Rounded.KeyboardArrowDown
                                        } else {
                                            Icons.Rounded.KeyboardArrowUp
                                        },
                                        contentDescription = if (expandFraction > 0.5f) "Collapse" else "Expand",
                                        tint = StudioColors.TextSecondary,
                                        modifier = Modifier.size(17.dp)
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

                // Content viewport dynamically fills exact remaining visible height
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clipToBounds()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        content()
                    }
                }
            }
        }
    }
}
