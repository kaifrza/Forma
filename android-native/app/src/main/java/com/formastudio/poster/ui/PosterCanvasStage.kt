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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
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
import com.formastudio.poster.model.TextLayer
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.state.ResizeAxis
import com.formastudio.poster.ui.theme.LocalStudioColors
import com.formastudio.poster.ui.theme.StudioColors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ActiveHandle {
    NONE,
    ROTATE,
    CORNER_SCALE,
    EDGE_LEFT,
    EDGE_RIGHT,
    EDGE_TOP,
    EDGE_BOTTOM
}

@Composable
fun PosterCanvasStage(
    state: PosterStudioState,
    modifier: Modifier = Modifier,
    onDoubleTapTextLayer: (TextLayer) -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val palette = LocalStudioColors.current

    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    var userZoom by remember { mutableFloatStateOf(1f) }
    var userPan by remember { mutableStateOf(Offset.Zero) }
    var isZoomModeActive by remember { mutableStateOf(false) }
    var liveRotateBadgeDeg by remember { mutableStateOf<Int?>(null) }

    // Double-tap tracker for TextLayer quick edit
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapLayerId by remember { mutableStateOf<String?>(null) }

    val doc = state.document
    val selectedId = state.selectedLayerId
    val guides = state.snapGuides

    val padPx = with(density) { 24.dp.toPx() }
    val availW = (stageSize.width - padPx * 2f).coerceAtLeast(1f)
    val availH = (stageSize.height - padPx * 2f).coerceAtLeast(1f)
    val fitScale = min(availW / doc.width.toFloat(), availH / doc.height.toFloat())
    val effectiveScale = fitScale * userZoom

    val posterPxW = doc.width * effectiveScale
    val posterPxH = doc.height * effectiveScale
    val posterOriginX = (stageSize.width - posterPxW) * 0.5f + userPan.x
    val posterOriginY = (stageSize.height - posterPxH) * 0.5f + userPan.y
    val rotateOffsetPx = with(density) { 28.dp.toPx() }

    val latestState by rememberUpdatedState(state)
    val latestScale by rememberUpdatedState(effectiveScale)
    val latestOrigin by rememberUpdatedState(Offset(posterOriginX, posterOriginY))
    val latestZoomActive by rememberUpdatedState(isZoomModeActive)
    val latestDoubleTapText by rememberUpdatedState(onDoubleTapTextLayer)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .onSizeChanged { stageSize = it }
            .pointerInput(doc.id, doc.width, doc.height) {
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    val downScreenPos = firstDown.position

                    // ---- PIXELLAB ZOOM & PAN MODE (when Zoom button is toggled ON) ----
                    if (latestZoomActive) {
                        var movedDistance = 0f
                        var hadMultiTouch = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            if (pressed.size >= 2) {
                                hadMultiTouch = true
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (zoomChange != 1f || panChange != Offset.Zero) {
                                    userZoom = (userZoom * zoomChange).coerceIn(0.5f, 8.0f)
                                    userPan = Offset(
                                        (userPan.x + panChange.x).coerceIn(-2200f, 2200f),
                                        (userPan.y + panChange.y).coerceIn(-2200f, 2200f)
                                    )
                                    movedDistance += hypot(panChange.x.toDouble(), panChange.y.toDouble()).toFloat() + 12f
                                    pressed.forEach { it.consume() }
                                }
                            } else {
                                val change = pressed.first()
                                if (change.positionChanged()) {
                                    val delta = change.position - change.previousPosition
                                    val stepDist = hypot(delta.x.toDouble(), delta.y.toDouble()).toFloat()
                                    movedDistance += stepDist
                                    if (movedDistance > 6f) {
                                        userPan = Offset(
                                            (userPan.x + delta.x).coerceIn(-2200f, 2200f),
                                            (userPan.y + delta.y).coerceIn(-2200f, 2200f)
                                        )
                                        change.consume()
                                    }
                                }
                            }
                        }

                        if (!hadMultiTouch && movedDistance <= 10f) {
                            isZoomModeActive = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        return@awaitEachGesture
                    }

                    // ---- NORMAL EDIT MODE (Zoom is locked; 2-finger pinch scales+rotates selected object!) ----
                    val scaleNow = latestScale
                    val originNow = latestOrigin
                    val docNow = latestState.document

                    fun screenToDoc(p: Offset): Offset = Offset(
                        (p.x - originNow.x) / scaleNow,
                        (p.y - originNow.y) / scaleNow
                    )

                    fun docToScreen(p: Offset): Offset = Offset(
                        originNow.x + p.x * scaleNow,
                        originNow.y + p.y * scaleNow
                    )

                    val downDocPos = screenToDoc(downScreenPos)
                    val currentSelected = latestState.selectedLayer

                    var activeHandle = ActiveHandle.NONE
                    var startLayerSnapshot: PosterLayer? = null
                    var startDistFromCenter = 1f
                    var startAngleDeg = 0f

                    if (currentSelected != null && !currentSelected.locked && currentSelected.visible) {
                        val hitR = 24.dp.toPx()
                        val rotateHitR = 26.dp.toPx()

                        val rotateScreen = layerRotateKnobScreen(
                            layer = currentSelected,
                            origin = originNow,
                            scale = scaleNow,
                            offsetPx = rotateOffsetPx
                        )

                        fun dist(a: Offset, b: Offset): Float =
                            hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()

                        val tl = docToScreen(layerPoint(currentSelected, -0.5f, -0.5f))
                        val tr = docToScreen(layerPoint(currentSelected, 0.5f, -0.5f))
                        val bl = docToScreen(layerPoint(currentSelected, -0.5f, 0.5f))
                        val br = docToScreen(layerPoint(currentSelected, 0.5f, 0.5f))

                        val midL = docToScreen(layerPoint(currentSelected, -0.5f, 0f))
                        val midR = docToScreen(layerPoint(currentSelected, 0.5f, 0f))
                        val midT = docToScreen(layerPoint(currentSelected, 0f, -0.5f))
                        val midB = docToScreen(layerPoint(currentSelected, 0f, 0.5f))

                        activeHandle = when {
                            dist(downScreenPos, rotateScreen) <= rotateHitR -> ActiveHandle.ROTATE
                            dist(downScreenPos, tl) <= hitR ||
                                dist(downScreenPos, tr) <= hitR ||
                                dist(downScreenPos, bl) <= hitR ||
                                dist(downScreenPos, br) <= hitR -> ActiveHandle.CORNER_SCALE
                            dist(downScreenPos, midL) <= hitR -> ActiveHandle.EDGE_LEFT
                            dist(downScreenPos, midR) <= hitR -> ActiveHandle.EDGE_RIGHT
                            dist(downScreenPos, midT) <= hitR -> ActiveHandle.EDGE_TOP
                            dist(downScreenPos, midB) <= hitR -> ActiveHandle.EDGE_BOTTOM
                            else -> ActiveHandle.NONE
                        }

                        if (activeHandle != ActiveHandle.NONE) {
                            startLayerSnapshot = currentSelected
                            val centerDoc = Offset(
                                currentSelected.x + currentSelected.width * 0.5f,
                                currentSelected.y + currentSelected.height * 0.5f
                            )
                            startDistFromCenter = dist(downDocPos, centerDoc).coerceAtLeast(16f)
                            startAngleDeg = (atan2(
                                (downDocPos.y - centerDoc.y).toDouble(),
                                (downDocPos.x - centerDoc.x).toDouble()
                            ) * 180.0 / PI).toFloat()
                            latestState.beginGestureMutation()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }

                    val hitLayer = if (activeHandle != ActiveHandle.NONE) {
                        currentSelected
                    } else {
                        hitTestLayer(docNow.layers, downDocPos)
                    }

                    var isMultiTouch = false
                    var pinchStartLayer: PosterLayer? = null
                    var pinchStartSpan = 1f
                    var pinchStartAngleDeg = 0f

                    var dragStarted = false
                    var totalMovePx = 0f
                    var activeDragId: String? = null

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size >= 2) {
                            val p0 = pressed[0].position
                            val p1 = pressed[1].position
                            val span = hypot((p1.x - p0.x).toDouble(), (p1.y - p0.y).toDouble()).toFloat().coerceAtLeast(16f)
                            val angleDeg = (atan2((p1.y - p0.y).toDouble(), (p1.x - p0.x).toDouble()) * 180.0 / PI).toFloat()

                            if (!isMultiTouch) {
                                isMultiTouch = true
                                if (dragStarted || activeHandle != ActiveHandle.NONE) {
                                    latestState.endGestureMutation()
                                    dragStarted = false
                                    activeHandle = ActiveHandle.NONE
                                    activeDragId = null
                                }
                                val selNow = latestState.selectedLayer
                                if (selNow != null && !selNow.locked && selNow.visible) {
                                    pinchStartLayer = selNow
                                    pinchStartSpan = span
                                    pinchStartAngleDeg = angleDeg
                                    latestState.beginGestureMutation()
                                }
                            } else {
                                val pSnap = pinchStartLayer
                                if (pSnap != null) {
                                    val scaleRatio = span / pinchStartSpan
                                    val newRot = pSnap.rotation + (angleDeg - pinchStartAngleDeg)
                                    val (finalDeg, didSnap) = latestState.pinchTransformLayer(
                                        id = pSnap.id,
                                        startLayer = pSnap,
                                        rawScale = scaleRatio,
                                        rawRotDeg = newRot
                                    )
                                    liveRotateBadgeDeg = finalDeg.roundToInt()
                                    if (didSnap) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }
                            pressed.forEach { it.consume() }
                        } else if (!isMultiTouch) {
                            val change = pressed.first()
                            if (change.positionChanged()) {
                                val delta = change.position - change.previousPosition
                                totalMovePx += hypot(delta.x.toDouble(), delta.y.toDouble()).toFloat()

                                val snapStart = startLayerSnapshot
                                if (activeHandle != ActiveHandle.NONE && snapStart != null) {
                                    val curDoc = screenToDoc(change.position)
                                    val totalWorldDx = curDoc.x - downDocPos.x
                                    val totalWorldDy = curDoc.y - downDocPos.y
                                    val centerDoc = Offset(
                                        snapStart.x + snapStart.width * 0.5f,
                                        snapStart.y + snapStart.height * 0.5f
                                    )

                                    when (activeHandle) {
                                        ActiveHandle.CORNER_SCALE -> {
                                            val curDist = hypot(
                                                (curDoc.x - centerDoc.x).toDouble(),
                                                (curDoc.y - centerDoc.y).toDouble()
                                            ).toFloat()
                                            val scaleFactor = curDist / startDistFromCenter
                                            latestState.scaleLayerUniformFromCenter(
                                                id = snapStart.id,
                                                startLayer = snapStart,
                                                rawScale = scaleFactor
                                            )
                                        }
                                        ActiveHandle.EDGE_LEFT -> {
                                            latestState.resizeLayerAxis(
                                                snapStart.id, snapStart, ResizeAxis.LEFT, totalWorldDx, totalWorldDy
                                            )
                                        }
                                        ActiveHandle.EDGE_RIGHT -> {
                                            latestState.resizeLayerAxis(
                                                snapStart.id, snapStart, ResizeAxis.RIGHT, totalWorldDx, totalWorldDy
                                            )
                                        }
                                        ActiveHandle.EDGE_TOP -> {
                                            latestState.resizeLayerAxis(
                                                snapStart.id, snapStart, ResizeAxis.TOP, totalWorldDx, totalWorldDy
                                            )
                                        }
                                        ActiveHandle.EDGE_BOTTOM -> {
                                            latestState.resizeLayerAxis(
                                                snapStart.id, snapStart, ResizeAxis.BOTTOM, totalWorldDx, totalWorldDy
                                            )
                                        }
                                        ActiveHandle.ROTATE -> {
                                            val curAngleDeg = (atan2(
                                                (curDoc.y - centerDoc.y).toDouble(),
                                                (curDoc.x - centerDoc.x).toDouble()
                                            ) * 180.0 / PI).toFloat()
                                            val newAngle = snapStart.rotation + (curAngleDeg - startAngleDeg)
                                            val (finalDeg, didSnap) = latestState.rotateLayerTo(snapStart.id, newAngle)
                                            liveRotateBadgeDeg = finalDeg.roundToInt()
                                            if (didSnap) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                        ActiveHandle.NONE -> Unit
                                    }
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
                                }
                            }
                        }
                    }

                    liveRotateBadgeDeg = null
                    if (dragStarted || activeHandle != ActiveHandle.NONE || pinchStartLayer != null) {
                        latestState.endGestureMutation()
                    } else if (!isMultiTouch && totalMovePx <= 10f) {
                        val now = System.currentTimeMillis()
                        val nextId = hitLayer?.id
                        val isDoubleTapOnSame = nextId != null && nextId == lastTapLayerId && (now - lastTapTimeMs) <= 340L
                        lastTapTimeMs = now
                        lastTapLayerId = nextId

                        if (nextId != latestState.selectedLayerId) {
                            latestState.selectLayer(nextId)
                            if (nextId != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        if (isDoubleTapOnSame && hitLayer is TextLayer && !hitLayer.locked) {
                            latestDoubleTapText(hitLayer)
                        }
                    }
                }
            }
    ) {
        if (stageSize.width > 0 && stageSize.height > 0) {
            val accentColor = palette.accent
            val goldColor = palette.gold
            val frameColor = if (palette.isDark) Color(0x33FFFFFF) else Color(0x280F172A)

            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    color = if (palette.isDark) Color(0x66000000) else Color(0x260F172A),
                    topLeft = Offset(posterOriginX + 4f, posterOriginY + 12f),
                    size = Size(posterPxW, posterPxH)
                )

                drawIntoCanvas { canvas ->
                    val nc = canvas.nativeCanvas
                    nc.save()
                    nc.translate(posterOriginX, posterOriginY)
                    nc.scale(effectiveScale, effectiveScale)
                    PosterRenderer.drawDocument(context, nc, doc, forExport = false)
                    nc.restore()
                }

                drawRect(
                    color = if (isZoomModeActive) accentColor else frameColor,
                    topLeft = Offset(posterOriginX, posterOriginY),
                    size = Size(posterPxW, posterPxH),
                    style = Stroke(width = if (isZoomModeActive) 2.dp.toPx() else 1.dp.toPx())
                )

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

                guides.verticalX?.let { vx ->
                    val sx = posterOriginX + vx * effectiveScale
                    drawLine(
                        color = accentColor,
                        start = Offset(sx, posterOriginY),
                        end = Offset(sx, posterOriginY + posterPxH),
                        strokeWidth = 1.6.dp.toPx()
                    )
                }
                guides.horizontalY?.let { hy ->
                    val sy = posterOriginY + hy * effectiveScale
                    drawLine(
                        color = accentColor,
                        start = Offset(posterOriginX, sy),
                        end = Offset(posterOriginX + posterPxW, sy),
                        strokeWidth = 1.6.dp.toPx()
                    )
                }

                val sel = if (!isZoomModeActive) {
                    doc.layers.firstOrNull { it.id == selectedId && it.visible }
                } else null
                if (sel != null) {
                    val left = posterOriginX + sel.x * effectiveScale
                    val top = posterOriginY + sel.y * effectiveScale
                    val w = sel.width * effectiveScale
                    val h = sel.height * effectiveScale
                    val pivot = Offset(left + w * 0.5f, top + h * 0.5f)
                    val handleAccent = if (sel.locked) goldColor else accentColor

                    rotate(degrees = sel.rotation, pivot = pivot) {
                        drawRect(
                            color = handleAccent,
                            topLeft = Offset(left, top),
                            size = Size(w, h),
                            style = Stroke(width = 1.8.dp.toPx())
                        )

                        if (!sel.locked) {
                            val strokeW = 2.dp.toPx()

                            val pillThick = 5.dp.toPx()
                            val pillLen = 18.dp.toPx().coerceAtMost(h * 0.55f).coerceAtLeast(10.dp.toPx())
                            listOf(
                                Offset(left, top + h * 0.5f),
                                Offset(left + w, top + h * 0.5f)
                            ).forEach { edgeCenter ->
                                val tlPill = Offset(edgeCenter.x - pillThick * 0.5f, edgeCenter.y - pillLen * 0.5f)
                                drawRoundRect(
                                    color = Color.White,
                                    topLeft = tlPill,
                                    size = Size(pillThick, pillLen),
                                    cornerRadius = CornerRadius(pillThick, pillThick)
                                )
                                drawRoundRect(
                                    color = handleAccent,
                                    topLeft = tlPill,
                                    size = Size(pillThick, pillLen),
                                    cornerRadius = CornerRadius(pillThick, pillThick),
                                    style = Stroke(width = 1.6.dp.toPx())
                                )
                            }

                            val hPillLen = 18.dp.toPx().coerceAtMost(w * 0.55f).coerceAtLeast(10.dp.toPx())
                            listOf(
                                Offset(left + w * 0.5f, top),
                                Offset(left + w * 0.5f, top + h)
                            ).forEach { edgeCenter ->
                                val tlPill = Offset(edgeCenter.x - hPillLen * 0.5f, edgeCenter.y - pillThick * 0.5f)
                                drawRoundRect(
                                    color = Color.White,
                                    topLeft = tlPill,
                                    size = Size(hPillLen, pillThick),
                                    cornerRadius = CornerRadius(pillThick, pillThick)
                                )
                                drawRoundRect(
                                    color = handleAccent,
                                    topLeft = tlPill,
                                    size = Size(hPillLen, pillThick),
                                    cornerRadius = CornerRadius(pillThick, pillThick),
                                    style = Stroke(width = 1.6.dp.toPx())
                                )
                            }

                            val cornerR = 7.dp.toPx()
                            listOf(
                                Offset(left, top),
                                Offset(left + w, top),
                                Offset(left, top + h),
                                Offset(left + w, top + h)
                            ).forEach { corner ->
                                drawCircle(color = Color.White, radius = cornerR, center = corner)
                                drawCircle(
                                    color = handleAccent,
                                    radius = cornerR,
                                    center = corner,
                                    style = Stroke(width = strokeW)
                                )
                            }

                            val trCorner = Offset(left + w, top)
                            val diagUnit = 0.7071f
                            val rotCenter = Offset(
                                trCorner.x + rotateOffsetPx * diagUnit,
                                trCorner.y - rotateOffsetPx * diagUnit
                            )
                            drawLine(
                                color = handleAccent,
                                start = trCorner,
                                end = rotCenter,
                                strokeWidth = 1.5.dp.toPx()
                            )
                            val rotR = 11.5.dp.toPx()
                            drawCircle(color = handleAccent, radius = rotR, center = rotCenter)
                            drawCircle(
                                color = Color.White,
                                radius = rotR,
                                center = rotCenter,
                                style = Stroke(width = 1.8.dp.toPx())
                            )
                            val arcR = 5.2.dp.toPx()
                            drawArc(
                                color = Color.White,
                                startAngle = -55f,
                                sweepAngle = 250f,
                                useCenter = false,
                                topLeft = Offset(rotCenter.x - arcR, rotCenter.y - arcR),
                                size = Size(arcR * 2f, arcR * 2f),
                                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                }
            }
        }

        if (isZoomModeActive) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 12.dp, start = 12.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(StudioColors.Accent)
                    .clickable {
                        isZoomModeActive = false
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                Text(
                    text = "Pinch / Drag • Tap to Lock",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else if (liveRotateBadgeDeg != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(StudioColors.Accent)
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "${liveRotateBadgeDeg}°",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 12.dp)
                .shadow(6.dp, RoundedCornerShape(99.dp))
                .clip(RoundedCornerShape(99.dp))
                .background(StudioColors.Surface.copy(alpha = 0.95f))
                .border(
                    width = 1.dp,
                    color = if (isZoomModeActive) StudioColors.Accent else StudioColors.Border,
                    shape = RoundedCornerShape(99.dp)
                )
                .padding(horizontal = 5.dp, vertical = 4.dp),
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
                    .background(if (isZoomModeActive) StudioColors.Accent else StudioColors.Card)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isZoomModeActive = !isZoomModeActive
                    }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isZoomModeActive) Icons.Rounded.ZoomIn else if (userZoom != 1f) Icons.Rounded.Lock else Icons.Rounded.ZoomIn,
                    contentDescription = "Toggle Zoom Mode",
                    tint = if (isZoomModeActive) Color.White else if (userZoom != 1f) StudioColors.Accent else StudioColors.TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${(userZoom * 100f).roundToInt()}%",
                    color = if (isZoomModeActive) Color.White else StudioColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (userZoom != 1f || userPan != Offset.Zero) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(StudioColors.AccentSoft)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            userZoom = 1f
                            userPan = Offset.Zero
                            isZoomModeActive = false
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset Zoom to 100%",
                        tint = StudioColors.Accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

private fun layerPoint(layer: PosterLayer, normX: Float, normY: Float): Offset {
    val cx = layer.x + layer.width * 0.5f
    val cy = layer.y + layer.height * 0.5f
    val lx = layer.width * normX
    val ly = layer.height * normY
    val rad = Math.toRadians(layer.rotation.toDouble())
    val wx = cx + (lx * cos(rad) - ly * sin(rad)).toFloat()
    val wy = cy + (lx * sin(rad) + ly * cos(rad)).toFloat()
    return Offset(wx, wy)
}

private fun layerRotateKnobScreen(
    layer: PosterLayer,
    origin: Offset,
    scale: Float,
    offsetPx: Float
): Offset {
    val cx = origin.x + (layer.x + layer.width * 0.5f) * scale
    val cy = origin.y + (layer.y + layer.height * 0.5f) * scale
    val diagUnit = 0.7071f
    val lx = layer.width * 0.5f * scale + offsetPx * diagUnit
    val ly = -layer.height * 0.5f * scale - offsetPx * diagUnit
    val rad = Math.toRadians(layer.rotation.toDouble())
    val sx = cx + (lx * cos(rad) - ly * sin(rad)).toFloat()
    val sy = cy + (lx * sin(rad) + ly * cos(rad)).toFloat()
    return Offset(sx, sy)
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
