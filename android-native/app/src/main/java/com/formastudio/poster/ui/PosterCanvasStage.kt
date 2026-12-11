package com.formastudio.poster.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.engine.PosterRenderer
import com.formastudio.poster.model.PosterLayer
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.StudioColors
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun PosterCanvasStage(
    state: PosterStudioState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    var userZoom by remember { mutableFloatStateOf(1f) }
    var userPan by remember { mutableStateOf(Offset.Zero) }

    val doc = state.document
    val selectedId = state.selectedLayerId
    val guides = state.snapGuides

    val padPx = with(density) { 18.dp.toPx() }
    val availW = (stageSize.width - padPx * 2f).coerceAtLeast(1f)
    val availH = (stageSize.height - padPx * 2f).coerceAtLeast(1f)
    val fitScale = min(availW / doc.width.toFloat(), availH / doc.height.toFloat())
    val effectiveScale = fitScale * userZoom

    val posterPxW = doc.width * effectiveScale
    val posterPxH = doc.height * effectiveScale
    val posterOriginX = (stageSize.width - posterPxW) * 0.5f + userPan.x
    val posterOriginY = (stageSize.height - posterPxH) * 0.5f + userPan.y

    val latestState by rememberUpdatedState(state)
    val latestScale by rememberUpdatedState(effectiveScale)
    val latestOrigin by rememberUpdatedState(Offset(posterOriginX, posterOriginY))

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioColors.Bg)
            .onSizeChanged { stageSize = it }
            .pointerInput(doc.id, doc.width, doc.height) {
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    val downScreenPos = firstDown.position
                    val scaleNow = latestScale
                    val originNow = latestOrigin
                    val docNow = latestState.document

                    fun screenToDoc(p: Offset): Offset = Offset(
                        (p.x - originNow.x) / scaleNow,
                        (p.y - originNow.y) / scaleNow
                    )

                    val downDocPos = screenToDoc(downScreenPos)
                    val currentSelected = latestState.selectedLayer

                    // Check if touch landed on the bottom-right resize handle of selected layer
                    var resizingLayerId: String? = null
                    if (currentSelected != null && !currentSelected.locked && currentSelected.visible) {
                        val handleDocPos = layerBottomRightCorner(currentSelected)
                        val handleScreenPos = Offset(
                            originNow.x + handleDocPos.x * scaleNow,
                            originNow.y + handleDocPos.y * scaleNow
                        )
                        val hitRadiusPx = 30.dp.toPx()
                        if (hypot(
                                (downScreenPos.x - handleScreenPos.x).toDouble(),
                                (downScreenPos.y - handleScreenPos.y).toDouble()
                            ) <= hitRadiusPx
                        ) {
                            resizingLayerId = currentSelected.id
                        }
                    }

                    val hitLayer = if (resizingLayerId != null) {
                        currentSelected
                    } else {
                        hitTestLayer(docNow.layers, downDocPos)
                    }

                    var isMultiTouch = false
                    var dragStarted = false
                    var totalMovePx = 0f
                    var activeDragId: String? = null

                    if (resizingLayerId != null) {
                        latestState.beginGestureMutation()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size >= 2) {
                            if (!isMultiTouch) {
                                isMultiTouch = true
                                if (dragStarted || resizingLayerId != null) {
                                    latestState.endGestureMutation()
                                    dragStarted = false
                                    resizingLayerId = null
                                    activeDragId = null
                                }
                            }
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                userZoom = (userZoom * zoomChange).coerceIn(0.6f, 3.2f)
                                userPan = Offset(
                                    (userPan.x + panChange.x).coerceIn(-600f, 600f),
                                    (userPan.y + panChange.y).coerceIn(-600f, 600f)
                                )
                                pressed.forEach { it.consume() }
                            }
                        } else if (!isMultiTouch) {
                            val change = pressed.first()
                            if (change.positionChanged()) {
                                val delta = change.position - change.previousPosition
                                totalMovePx += hypot(delta.x.toDouble(), delta.y.toDouble()).toFloat()

                                if (resizingLayerId != null) {
                                    val dw = delta.x / latestScale
                                    val dh = delta.y / latestScale
                                    latestState.resizeLayerBy(resizingLayerId, dw, dh)
                                    change.consume()
                                } else if (hitLayer != null && !hitLayer.locked && totalMovePx > 6f) {
                                    if (!dragStarted) {
                                        dragStarted = true
                                        activeDragId = hitLayer.id
                                        if (latestState.selectedLayerId != hitLayer.id) {
                                            latestState.selectLayer(hitLayer.id)
                                        }
                                        latestState.beginGestureMutation()
                                    }
                                    val snapped = latestState.dragLayerBy(
                                        activeDragId!!,
                                        delta.x / latestScale,
                                        delta.y / latestScale
                                    )
                                    if (snapped) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    change.consume()
                                } else if (hitLayer == null && userZoom > 1.02f && totalMovePx > 6f) {
                                    userPan = Offset(
                                        (userPan.x + delta.x).coerceIn(-600f, 600f),
                                        (userPan.y + delta.y).coerceIn(-600f, 600f)
                                    )
                                    change.consume()
                                }
                            }
                        }
                    }

                    if (dragStarted || resizingLayerId != null) {
                        latestState.endGestureMutation()
                    } else if (!isMultiTouch && totalMovePx <= 10f) {
                        // Clean tap to select or deselect
                        val nextId = hitLayer?.id
                        if (nextId != latestState.selectedLayerId) {
                            latestState.selectLayer(nextId)
                            if (nextId != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                }
            }
    ) {
        if (stageSize.width > 0 && stageSize.height > 0) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Soft poster elevation shadow
                drawRect(
                    color = Color(0x66000000),
                    topLeft = Offset(posterOriginX + 4f, posterOriginY + 12f),
                    size = Size(posterPxW, posterPxH)
                )

                // Hardware-accelerated native poster document
                drawIntoCanvas { canvas ->
                    val nc = canvas.nativeCanvas
                    nc.save()
                    nc.translate(posterOriginX, posterOriginY)
                    nc.scale(effectiveScale, effectiveScale)
                    PosterRenderer.drawDocument(context, nc, doc, forExport = false)
                    nc.restore()
                }

                // Subtle hairline frame around poster
                drawRect(
                    color = Color(0x33FFFFFF),
                    topLeft = Offset(posterOriginX, posterOriginY),
                    size = Size(posterPxW, posterPxH),
                    style = Stroke(width = 1.dp.toPx())
                )

                // Optional rule-of-thirds composition grid
                if (state.showGrid) {
                    val gridColor = Color(0x55FFFFFF)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    for (i in 1..2) {
                        val gx = posterOriginX + posterPxW * (i / 3f)
                        drawLine(
                            color = gridColor,
                            start = Offset(gx, posterOriginY),
                            end = Offset(gx, posterOriginY + posterPxH),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dash
                        )
                        val gy = posterOriginY + posterPxH * (i / 3f)
                        drawLine(
                            color = gridColor,
                            start = Offset(posterOriginX, gy),
                            end = Offset(posterOriginX + posterPxW, gy),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dash
                        )
                    }
                }

                // Magnetic snap guides while dragging
                guides.verticalX?.let { vx ->
                    val sx = posterOriginX + vx * effectiveScale
                    drawLine(
                        color = StudioColors.Accent,
                        start = Offset(sx, posterOriginY),
                        end = Offset(sx, posterOriginY + posterPxH),
                        strokeWidth = 1.6.dp.toPx()
                    )
                }
                guides.horizontalY?.let { hy ->
                    val sy = posterOriginY + hy * effectiveScale
                    drawLine(
                        color = StudioColors.Accent,
                        start = Offset(posterOriginX, sy),
                        end = Offset(posterOriginX + posterPxW, sy),
                        strokeWidth = 1.6.dp.toPx()
                    )
                }

                // Selection bounding box & corner scale handle
                val sel = doc.layers.firstOrNull { it.id == selectedId && it.visible }
                if (sel != null) {
                    val left = posterOriginX + sel.x * effectiveScale
                    val top = posterOriginY + sel.y * effectiveScale
                    val w = sel.width * effectiveScale
                    val h = sel.height * effectiveScale
                    val pivot = Offset(left + w * 0.5f, top + h * 0.5f)
                    val accent = if (sel.locked) StudioColors.Gold else StudioColors.Accent

                    rotate(degrees = sel.rotation, pivot = pivot) {
                        drawRect(
                            color = accent,
                            topLeft = Offset(left, top),
                            size = Size(w, h),
                            style = Stroke(width = 2.dp.toPx())
                        )

                        if (!sel.locked) {
                            // Subtle corner dots
                            val smallR = 4.dp.toPx()
                            listOf(
                                Offset(left, top),
                                Offset(left + w, top),
                                Offset(left, top + h)
                            ).forEach { corner ->
                                drawCircle(color = Color.White, radius = smallR, center = corner)
                                drawCircle(
                                    color = accent,
                                    radius = smallR,
                                    center = corner,
                                    style = Stroke(width = 1.5.dp.toPx())
                                )
                            }

                            // Prominent bottom-right resize handle
                            val handleCenter = Offset(left + w, top + h)
                            val handleR = 11.dp.toPx()
                            drawCircle(color = accent, radius = handleR, center = handleCenter)
                            drawCircle(
                                color = Color.White,
                                radius = handleR,
                                center = handleCenter,
                                style = Stroke(width = 2.dp.toPx())
                            )
                            drawCircle(color = Color.White, radius = 3.dp.toPx(), center = handleCenter)
                        }
                    }
                }
            }
        }

        // Floating top-right native utility pill (Grid + Zoom Reset)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 12.dp)
                .shadow(8.dp, RoundedCornerShape(99.dp))
                .clip(RoundedCornerShape(99.dp))
                .background(StudioColors.Surface.copy(alpha = 0.92f))
                .border(1.dp, StudioColors.Border, RoundedCornerShape(99.dp))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (state.showGrid) StudioColors.AccentSoft else Color.Transparent)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        state.showGrid = !state.showGrid
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (state.showGrid) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
                    contentDescription = "Toggle Grid",
                    tint = if (state.showGrid) StudioColors.Accent else StudioColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        userZoom = 1f
                        userPan = Offset.Zero
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${(userZoom * 100f).roundToInt()}%",
                    color = StudioColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (userZoom != 1f || userPan != Offset.Zero) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset View",
                        tint = StudioColors.Accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

private fun hitTestLayer(layers: List<PosterLayer>, point: Offset): PosterLayer? {
    for (i in layers.lastIndex downTo 0) {
        val layer = layers[i]
        if (!layer.visible) continue
        val cx = layer.x + layer.width * 0.5f
        val cy = layer.y + layer.height * 0.5f
        val dx = point.x - cx
        val dy = point.y - cy
        val rad = Math.toRadians(-layer.rotation.toDouble())
        val localX = (dx * cos(rad) - dy * sin(rad)).toFloat() + layer.width * 0.5f
        val localY = (dx * sin(rad) + dy * cos(rad)).toFloat() + layer.height * 0.5f

        val pad = 16f
        if (localX >= -pad && localX <= layer.width + pad &&
            localY >= -pad && localY <= layer.height + pad
        ) {
            return layer
        }
    }
    return null
}

private fun layerBottomRightCorner(layer: PosterLayer): Offset {
    val cx = layer.x + layer.width * 0.5f
    val cy = layer.y + layer.height * 0.5f
    val rx = layer.width * 0.5f
    val ry = layer.height * 0.5f
    val rad = Math.toRadians(layer.rotation.toDouble())
    val wx = cx + (rx * cos(rad) - ry * sin(rad)).toFloat()
    val wy = cy + (rx * sin(rad) + ry * cos(rad)).toFloat()
    return Offset(wx, wy)
}
