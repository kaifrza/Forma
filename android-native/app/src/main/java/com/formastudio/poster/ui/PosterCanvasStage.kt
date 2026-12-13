package com.formastudio.poster.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.engine.ImageEffectsEngine
import com.formastudio.poster.engine.LiveStrokeStabilizer
import com.formastudio.poster.engine.PosterRenderer
import com.formastudio.poster.model.*
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.state.ResizeAxis
import com.formastudio.poster.ui.theme.LocalStudioColors
import com.formastudio.poster.ui.theme.StudioColors
import java.util.Locale
import kotlin.math.*

private enum class ActiveHandle {
    NONE,
    ROTATE,
    CORNER_SCALE,
    EDGE_LEFT,
    EDGE_RIGHT,
    EDGE_TOP,
    EDGE_BOTTOM
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PosterCanvasStage(
    state: PosterStudioState,
    modifier: Modifier = Modifier,
    isEyedropperActive: Boolean = false,
    onEyedropperPicked: (Long) -> Unit = {},
    onCancelEyedropper: () -> Unit = {},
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
    var liveHudText by remember { mutableStateOf<String?>(null) }

    // Live Paint stroke preview while finger is down (F-44)
    var livePaintPoints by remember { mutableStateOf<List<CustomPoint>>(emptyList()) }

    // Live Eyedropper snapshot & 11x11 loupe state (F-58)
    var eyedropperBmp by remember { mutableStateOf<Bitmap?>(null) }
    var eyedropperScreenPos by remember { mutableStateOf<Offset?>(null) }
    var eyedropperDocPos by remember { mutableStateOf<Offset?>(null) }
    var eyedropperSampledColor by remember { mutableStateOf(0xFFFFFFFFL) }

    LaunchedEffect(isEyedropperActive, state.documentVersion) {
        if (isEyedropperActive) {
            val doc = state.document
            val maxDim = 960
            val s = min(1f, maxDim.toFloat() / max(doc.width, doc.height).coerceAtLeast(1))
            val bw = (doc.width * s).roundToInt().coerceAtLeast(32)
            val bh = (doc.height * s).roundToInt().coerceAtLeast(32)
            val snap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(snap)
            c.scale(s, s)
            PosterRenderer.drawDocument(context, c, doc, forExport = true)
            eyedropperBmp?.recycle()
            eyedropperBmp = snap
        } else {
            eyedropperBmp?.recycle()
            eyedropperBmp = null
            eyedropperScreenPos = null
            eyedropperDocPos = null
        }
    }
    DisposableEffect(Unit) {
        onDispose { eyedropperBmp?.recycle() }
    }

    // Double-tap tracker for TextLayer quick edit & GroupLayer quick open
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapLayerId by remember { mutableStateOf<String?>(null) }

    val doc = state.document
    val selectedId = state.selectedLayerId
    val guides = state.snapGuides
    val groupOrigin = state.openGroupOrigin
    val activeLayers = state.activeLayers

    val padPx = with(density) { (if (state.showRulers) 44.dp else 24.dp).toPx() }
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
    val latestEyedropperActive by rememberUpdatedState(isEyedropperActive)
    val latestEyedropperBmp by rememberUpdatedState(eyedropperBmp)
    val latestEyedropperPicked by rememberUpdatedState(onEyedropperPicked)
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

                    // ---- 1. LIVE CANVAS EYEDROPPER MODE (11x11 magnifier loupe, F-58) ----
                    if (latestEyedropperActive) {
                        val bmp = latestEyedropperBmp
                        val docNow = latestState.document
                        fun sampleAt(screenP: Offset) {
                            eyedropperScreenPos = screenP
                            val dx = (screenP.x - latestOrigin.x) / latestScale
                            val dy = (screenP.y - latestOrigin.y) / latestScale
                            eyedropperDocPos = Offset(dx, dy)
                            if (bmp != null && !bmp.isRecycled) {
                                val bx = ((dx / docNow.width.coerceAtLeast(1)) * bmp.width).roundToInt().coerceIn(0, bmp.width - 1)
                                val by = ((dy / docNow.height.coerceAtLeast(1)) * bmp.height).roundToInt().coerceIn(0, bmp.height - 1)
                                val px = bmp.getPixel(bx, by)
                                eyedropperSampledColor = (0xFF000000L) or (px.toLong() and 0x00FFFFFFL)
                            }
                        }
                        sampleAt(downScreenPos)
                        firstDown.consume()
                        while (true) {
                            val ev = awaitPointerEvent()
                            val active = ev.changes.firstOrNull { it.pressed } ?: break
                            if (active.positionChanged()) {
                                sampleAt(active.position)
                                active.consume()
                            }
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestEyedropperPicked(eyedropperSampledColor)
                        eyedropperScreenPos = null
                        return@awaitEachGesture
                    }

                    // ---- 2. PIXELLAB ZOOM & PAN MODE ----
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

                    // ---- 3. LIVE PAINT BRUSH / ERASER MODE (F-44: Real-time 120Hz Stabilized Curves) ----
                    if (latestState.isPaintMode) {
                        fun toDocPt(screenP: Offset): CustomPoint = CustomPoint(
                            (screenP.x - latestOrigin.x) / latestScale,
                            (screenP.y - latestOrigin.y) / latestScale
                        )
                        val minSpacingDoc = (2.0f / latestScale.coerceAtLeast(0.15f)).coerceIn(0.8f, 4.0f)
                        val stabilizer = LiveStrokeStabilizer(
                            smoothness = latestState.paintSmoothness,
                            minSpacing = minSpacingDoc
                        )
                        val startPt = toDocPt(downScreenPos)
                        val pts = mutableListOf(stabilizer.start(startPt))
                        var lastRawPt = startPt
                        livePaintPoints = pts.toList()
                        firstDown.consume()

                        while (true) {
                            val ev = awaitPointerEvent()
                            val active = ev.changes.firstOrNull { it.pressed } ?: break
                            var appended = false
                            // Process high-frequency batched hardware motion samples for silky-smooth curves
                            val hist = active.historical
                            for (h in hist) {
                                val hp = toDocPt(h.position)
                                lastRawPt = hp
                                val smoothed = stabilizer.push(hp)
                                if (smoothed != null) {
                                    pts.add(smoothed)
                                    appended = true
                                }
                            }
                            if (active.positionChanged()) {
                                val pt = toDocPt(active.position)
                                lastRawPt = pt
                                val smoothed = stabilizer.push(pt)
                                if (smoothed != null) {
                                    pts.add(smoothed)
                                    appended = true
                                }
                                active.consume()
                            }
                            if (appended) {
                                livePaintPoints = pts.toList()
                            }
                        }

                        // Gently finish tail to finger lift position so stroke ends smoothly with zero pop
                        val tail = stabilizer.finish(lastRawPt)
                        if (tail.isNotEmpty()) {
                            pts.addAll(tail)
                        }
                        if (pts.size == 1) {
                            // Single tap dot
                            pts.add(CustomPoint(pts[0].x + 0.5f, pts[0].y + 0.5f))
                        }
                        latestState.commitPaintStroke(
                            PaintStroke(
                                points = pts.toList(),
                                color = latestState.paintColor,
                                size = latestState.paintSize,
                                opacity = latestState.paintOpacity,
                                isEraser = latestState.paintIsEraser
                            )
                        )
                        livePaintPoints = emptyList()
                        return@awaitEachGesture
                    }

                    // ---- 4. NORMAL EDIT & MULTI-SELECT MODE ----
                    val scaleNow = latestScale
                    val originNow = latestOrigin
                    val (grpOx, grpOy) = latestState.openGroupOrigin
                    val currentActiveLayers = latestState.activeLayers

                    fun screenToLocalDoc(p: Offset): Offset = Offset(
                        (p.x - originNow.x) / scaleNow - grpOx,
                        (p.y - originNow.y) / scaleNow - grpOy
                    )

                    fun localDocToScreen(p: Offset): Offset = Offset(
                        originNow.x + (p.x + grpOx) * scaleNow,
                        originNow.y + (p.y + grpOy) * scaleNow
                    )

                    val downDocPos = screenToLocalDoc(downScreenPos)
                    val currentSelected = if (!latestState.isMultiSelectMode) latestState.selectedLayer else null

                    var activeHandle = ActiveHandle.NONE
                    var startLayerSnapshot: PosterLayer? = null
                    var startDistFromCenter = 1f
                    var startAngleDeg = 0f

                    if (currentSelected != null && !currentSelected.locked && currentSelected.visible) {
                        val hitR = 24.dp.toPx()
                        val rotateHitR = 28.dp.toPx()

                        val rotateScreen = layerRotateKnobScreen(
                            layer = currentSelected,
                            origin = Offset(originNow.x + grpOx * scaleNow, originNow.y + grpOy * scaleNow),
                            scale = scaleNow,
                            offsetPx = rotateOffsetPx
                        )

                        fun dist(a: Offset, b: Offset): Float =
                            hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()

                        val tl = localDocToScreen(layerPoint(currentSelected, -0.5f, -0.5f))
                        val tr = localDocToScreen(layerPoint(currentSelected, 0.5f, -0.5f))
                        val bl = localDocToScreen(layerPoint(currentSelected, -0.5f, 0.5f))
                        val br = localDocToScreen(layerPoint(currentSelected, 0.5f, 0.5f))

                        val midL = localDocToScreen(layerPoint(currentSelected, -0.5f, 0f))
                        val midR = localDocToScreen(layerPoint(currentSelected, 0.5f, 0f))
                        val midT = localDocToScreen(layerPoint(currentSelected, 0f, -0.5f))
                        val midB = localDocToScreen(layerPoint(currentSelected, 0f, 0.5f))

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
                        hitTestLayer(currentActiveLayers, downDocPos)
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

                        if (pressed.size >= 2 && !latestState.isMultiSelectMode) {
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
                                    liveHudText = "${finalDeg.roundToInt()}°"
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
                                    val curDoc = screenToLocalDoc(change.position)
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
                                            latestState.scaleLayerUniformFromCenter(
                                                id = snapStart.id,
                                                startLayer = snapStart,
                                                rawScale = curDist / startDistFromCenter
                                            )
                                            latestState.selectedLayer?.let { curL ->
                                                liveHudText = "${curL.width.roundToInt()} × ${curL.height.roundToInt()} px"
                                            }
                                        }
                                        ActiveHandle.EDGE_LEFT -> {
                                            latestState.resizeLayerAxis(snapStart.id, snapStart, ResizeAxis.LEFT, totalWorldDx, totalWorldDy)
                                            latestState.selectedLayer?.let { curL ->
                                                liveHudText = "${curL.width.roundToInt()} × ${curL.height.roundToInt()} px"
                                            }
                                        }
                                        ActiveHandle.EDGE_RIGHT -> {
                                            latestState.resizeLayerAxis(snapStart.id, snapStart, ResizeAxis.RIGHT, totalWorldDx, totalWorldDy)
                                            latestState.selectedLayer?.let { curL ->
                                                liveHudText = "${curL.width.roundToInt()} × ${curL.height.roundToInt()} px"
                                            }
                                        }
                                        ActiveHandle.EDGE_TOP -> {
                                            latestState.resizeLayerAxis(snapStart.id, snapStart, ResizeAxis.TOP, totalWorldDx, totalWorldDy)
                                            latestState.selectedLayer?.let { curL ->
                                                liveHudText = "${curL.width.roundToInt()} × ${curL.height.roundToInt()} px"
                                            }
                                        }
                                        ActiveHandle.EDGE_BOTTOM -> {
                                            latestState.resizeLayerAxis(snapStart.id, snapStart, ResizeAxis.BOTTOM, totalWorldDx, totalWorldDy)
                                            latestState.selectedLayer?.let { curL ->
                                                liveHudText = "${curL.width.roundToInt()} × ${curL.height.roundToInt()} px"
                                            }
                                        }
                                        ActiveHandle.ROTATE -> {
                                            val curAngleDeg = (atan2(
                                                (curDoc.y - centerDoc.y).toDouble(),
                                                (curDoc.x - centerDoc.x).toDouble()
                                            ) * 180.0 / PI).toFloat()
                                            val newAngle = snapStart.rotation + (curAngleDeg - startAngleDeg)
                                            val (finalDeg, didSnap) = latestState.rotateLayerTo(snapStart.id, newAngle)
                                            liveHudText = "${finalDeg.roundToInt()}°"
                                            if (didSnap) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        ActiveHandle.NONE -> Unit
                                    }
                                    change.consume()
                                } else if (latestState.isMultiSelectMode && latestState.selectedLayerIds.isNotEmpty() && totalMovePx > 8f) {
                                    if (!dragStarted) {
                                        dragStarted = true
                                        latestState.beginGestureMutation()
                                    }
                                    latestState.dragSelectedLayersBy(delta.x / latestScale, delta.y / latestScale)
                                    change.consume()
                                } else if (!latestState.isMultiSelectMode && hitLayer != null && !hitLayer.locked && totalMovePx > 6f) {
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
                                    latestState.selectedLayer?.let { curL ->
                                        liveHudText = "X ${curL.x.roundToInt()} · Y ${curL.y.roundToInt()}"
                                    }
                                    if (snapped) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    change.consume()
                                }
                            }
                        }
                    }

                    liveHudText = null
                    if (dragStarted || activeHandle != ActiveHandle.NONE || pinchStartLayer != null) {
                        latestState.endGestureMutation()
                    } else if (!isMultiTouch && totalMovePx <= 10f) {
                        if (latestState.isMultiSelectMode) {
                            if (hitLayer != null) {
                                latestState.toggleMultiSelectLayer(hitLayer.id)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        } else {
                            val now = System.currentTimeMillis()
                            val nextId = hitLayer?.id
                            val isDoubleTapOnSame = nextId != null && nextId == lastTapLayerId && (now - lastTapTimeMs) <= 340L
                            lastTapTimeMs = now
                            lastTapLayerId = nextId

                            if (nextId != latestState.selectedLayerId) {
                                latestState.selectLayer(nextId)
                                if (nextId != null) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            if (isDoubleTapOnSame && hitLayer != null && !hitLayer.locked) {
                                when (hitLayer) {
                                    is TextLayer -> latestDoubleTapText(hitLayer)
                                    is GroupLayer -> latestState.openGroup(hitLayer.id)
                                    else -> Unit
                                }
                            }
                        }
                    }
                }
            }
    ) {
        if (stageSize.width > 0 && stageSize.height > 0) {
            val accentColor = palette.accent
            val goldColor = palette.gold
            val frameColor = if (palette.isDark) Color(0x33FFFFFF) else Color(0x280F172A)
            val rulerBg = if (palette.isDark) Color(0xCC11141E) else Color(0xCCF1F5F9)
            val rulerTickColor = if (palette.isDark) 0xAA94A3B8.toInt() else 0xAA475569.toInt()

            Canvas(modifier = Modifier.fillMaxSize()) {
                val _fontTick = state.fontRenderTick
                if (_fontTick < 0) return@Canvas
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

                // Live Paint Preview Stroke — exact same quadratic Bezier path as PosterRenderer.drawPaintLayer
                if (livePaintPoints.isNotEmpty()) {
                    val strokePx = (state.paintSize * effectiveScale).coerceAtLeast(2f)
                    if (livePaintPoints.size == 1) {
                        val previewColor = if (state.paintIsEraser) {
                            Color(0x88FF3B30)
                        } else {
                            Color(state.paintColor).copy(alpha = state.paintOpacity)
                        }
                        val p0 = livePaintPoints.first()
                        drawCircle(
                            color = previewColor,
                            radius = strokePx * 0.5f,
                            center = Offset(posterOriginX + p0.x * effectiveScale, posterOriginY + p0.y * effectiveScale)
                        )
                    } else {
                        drawIntoCanvas { canvas ->
                            val smoothPath = ImageEffectsEngine.buildSmoothStrokePath(
                                points = livePaintPoints,
                                scaleX = effectiveScale,
                                scaleY = effectiveScale,
                                offsetX = posterOriginX,
                                offsetY = posterOriginY
                            )
                            val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                style = AndroidPaint.Style.STROKE
                                strokeWidth = strokePx
                                strokeCap = AndroidPaint.Cap.ROUND
                                strokeJoin = AndroidPaint.Join.ROUND
                                if (state.paintIsEraser) {
                                    color = 0x88FF3B30.toInt()
                                } else {
                                    color = state.paintColor.toInt()
                                    alpha = (state.paintOpacity.coerceIn(0.05f, 1f) * 255f).roundToInt().coerceIn(1, 255)
                                }
                            }
                            canvas.nativeCanvas.drawPath(smoothPath, paint)
                        }
                    }
                }

                drawRect(
                    color = if (isZoomModeActive) accentColor else frameColor,
                    topLeft = Offset(posterOriginX, posterOriginY),
                    size = Size(posterPxW, posterPxH),
                    style = Stroke(width = if (isZoomModeActive) 2.dp.toPx() else 1.dp.toPx())
                )

                // Custom-step Grid Overlay (F-13)
                if (state.showGrid) {
                    val stepDoc = state.gridSize.coerceIn(10, 200).toFloat()
                    val gridColor = Color(0x44FFFFFF)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    var gxDoc = stepDoc
                    while (gxDoc < doc.width) {
                        val gx = posterOriginX + gxDoc * effectiveScale
                        drawLine(gridColor, Offset(gx, posterOriginY), Offset(gx, posterOriginY + posterPxH), strokeWidth = 1f, pathEffect = dash)
                        gxDoc += stepDoc
                    }
                    var gyDoc = stepDoc
                    while (gyDoc < doc.height) {
                        val gy = posterOriginY + gyDoc * effectiveScale
                        drawLine(gridColor, Offset(posterOriginX, gy), Offset(posterOriginX + posterPxW, gy), strokeWidth = 1f, pathEffect = dash)
                        gyDoc += stepDoc
                    }
                }

                // Open-Group outline cue
                val openGrp = state.openGroupLayer
                if (openGrp != null) {
                    val gx = posterOriginX + groupOrigin.first * effectiveScale
                    val gy = posterOriginY + groupOrigin.second * effectiveScale
                    val gw = openGrp.width * effectiveScale
                    val gh = openGrp.height * effectiveScale
                    drawRect(
                        color = Color(0xFF06B6D4),
                        topLeft = Offset(gx, gy),
                        size = Size(gw, gh),
                        style = Stroke(
                            width = 1.6.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                    )
                }

                // Center/Grid Snap Guides
                guides.verticalX?.let { vx ->
                    val sx = posterOriginX + (vx + groupOrigin.first) * effectiveScale
                    drawLine(accentColor, Offset(sx, posterOriginY), Offset(sx, posterOriginY + posterPxH), strokeWidth = 1.6.dp.toPx())
                }
                guides.horizontalY?.let { hy ->
                    val sy = posterOriginY + (hy + groupOrigin.second) * effectiveScale
                    drawLine(accentColor, Offset(posterOriginX, sy), Offset(posterOriginX + posterPxW, sy), strokeWidth = 1.6.dp.toPx())
                }

                // Multi-Select Bounding Boxes (F-23)
                if (!isZoomModeActive && !state.isPaintMode && state.isMultiSelectMode) {
                    val selList = state.selectedLayersList.filter { it.visible }
                    val dashFx = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                    selList.forEach { layer ->
                        val l = posterOriginX + (layer.x + groupOrigin.first) * effectiveScale
                        val t = posterOriginY + (layer.y + groupOrigin.second) * effectiveScale
                        val w = layer.width * effectiveScale
                        val h = layer.height * effectiveScale
                        rotate(layer.rotation, pivot = Offset(l + w * 0.5f, t + h * 0.5f)) {
                            drawRect(
                                color = accentColor,
                                topLeft = Offset(l, t),
                                size = Size(w, h),
                                style = Stroke(width = 1.6.dp.toPx(), pathEffect = dashFx)
                            )
                        }
                    }
                    if (selList.size >= 2) {
                        val minX = selList.minOf { it.x }
                        val minY = selList.minOf { it.y }
                        val maxX = selList.maxOf { it.x + it.width }
                        val maxY = selList.maxOf { it.y + it.height }
                        drawRect(
                            color = goldColor,
                            topLeft = Offset(
                                posterOriginX + (minX + groupOrigin.first) * effectiveScale,
                                posterOriginY + (minY + groupOrigin.second) * effectiveScale
                            ),
                            size = Size((maxX - minX) * effectiveScale, (maxY - minY) * effectiveScale),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                // Single-Selection Transform Handles
                val sel = if (!isZoomModeActive && !state.isPaintMode && !state.isMultiSelectMode && !isEyedropperActive) {
                    activeLayers.firstOrNull { it.id == selectedId && it.visible }
                } else null
                if (sel != null) {
                    val left = posterOriginX + (sel.x + groupOrigin.first) * effectiveScale
                    val top = posterOriginY + (sel.y + groupOrigin.second) * effectiveScale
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
                            val minEdgeForPill = 44.dp.toPx()
                            if (h >= minEdgeForPill) {
                                val pillLen = 18.dp.toPx().coerceAtMost(h * 0.45f).coerceAtLeast(10.dp.toPx())
                                listOf(Offset(left, top + h * 0.5f), Offset(left + w, top + h * 0.5f)).forEach { edgeCenter ->
                                    val tlPill = Offset(edgeCenter.x - pillThick * 0.5f, edgeCenter.y - pillLen * 0.5f)
                                    drawRoundRect(Color.White, tlPill, Size(pillThick, pillLen), CornerRadius(pillThick, pillThick))
                                    drawRoundRect(handleAccent, tlPill, Size(pillThick, pillLen), CornerRadius(pillThick, pillThick), style = Stroke(width = 1.6.dp.toPx()))
                                }
                            }

                            if (w >= minEdgeForPill) {
                                val hPillLen = 18.dp.toPx().coerceAtMost(w * 0.45f).coerceAtLeast(10.dp.toPx())
                                listOf(Offset(left + w * 0.5f, top), Offset(left + w * 0.5f, top + h)).forEach { edgeCenter ->
                                    val tlPill = Offset(edgeCenter.x - hPillLen * 0.5f, edgeCenter.y - pillThick * 0.5f)
                                    drawRoundRect(Color.White, tlPill, Size(hPillLen, pillThick), CornerRadius(pillThick, pillThick))
                                    drawRoundRect(handleAccent, tlPill, Size(hPillLen, pillThick), CornerRadius(pillThick, pillThick), style = Stroke(width = 1.6.dp.toPx()))
                                }
                            }

                            val cornerR = 7.dp.toPx()
                            listOf(Offset(left, top), Offset(left + w, top), Offset(left, top + h), Offset(left + w, top + h)).forEach { corner ->
                                drawCircle(Color.White, cornerR, corner)
                                drawCircle(handleAccent, cornerR, corner, style = Stroke(width = strokeW))
                            }

                            val trCorner = Offset(left + w, top)
                            val diagUnit = 0.7071f
                            val rotCenter = Offset(trCorner.x + rotateOffsetPx * diagUnit, trCorner.y - rotateOffsetPx * diagUnit)
                            drawLine(handleAccent, trCorner, rotCenter, strokeWidth = 1.5.dp.toPx())
                            val rotR = 11.5.dp.toPx()
                            drawCircle(handleAccent, rotR, rotCenter)
                            drawCircle(Color.White, rotR, rotCenter, style = Stroke(width = 1.8.dp.toPx()))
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

                // Pixel Rulers Overlay docked tightly to the Design Canvas edges (F-13)
                if (state.showRulers) {
                    val rulerThick = 20.dp.toPx()
                    val topRulerY = (posterOriginY - rulerThick).coerceIn(0f, (size.height - rulerThick).coerceAtLeast(0f))
                    val leftRulerX = (posterOriginX - rulerThick).coerceIn(0f, (size.width - rulerThick).coerceAtLeast(0f))

                    val hStart = maxOf(leftRulerX + rulerThick, posterOriginX).coerceIn(0f, size.width)
                    val hEnd = minOf(size.width, posterOriginX + posterPxW).coerceAtLeast(hStart)
                    val vStart = maxOf(topRulerY + rulerThick, posterOriginY).coerceIn(0f, size.height)
                    val vEnd = minOf(size.height, posterOriginY + posterPxH).coerceAtLeast(vStart)
                    val rulerBorderColor = if (palette.isDark) Color(0x44FFFFFF) else Color(0x330F172A)

                    // Corner unit badge + horizontal & vertical canvas-docked ruler bars
                    drawRect(rulerBg, Offset(leftRulerX, topRulerY), Size(rulerThick, rulerThick))
                    if (hEnd > hStart) {
                        drawRect(rulerBg, Offset(hStart, topRulerY), Size(hEnd - hStart, rulerThick))
                    }
                    if (vEnd > vStart) {
                        drawRect(rulerBg, Offset(leftRulerX, vStart), Size(rulerThick, vEnd - vStart))
                    }

                    // Active selection span highlight on both rulers
                    if (sel != null) {
                        val selLeftScreen = posterOriginX + (sel.x + groupOrigin.first) * effectiveScale
                        val selRightScreen = selLeftScreen + sel.width * effectiveScale
                        val selTopScreen = posterOriginY + (sel.y + groupOrigin.second) * effectiveScale
                        val selBottomScreen = selTopScreen + sel.height * effectiveScale

                        val hlLeft = maxOf(hStart, selLeftScreen)
                        val hlRight = minOf(hEnd, selRightScreen)
                        if (hlRight > hlLeft) {
                            drawRect(
                                color = accentColor.copy(alpha = 0.24f),
                                topLeft = Offset(hlLeft, topRulerY),
                                size = Size(hlRight - hlLeft, rulerThick)
                            )
                        }
                        val hlTop = maxOf(vStart, selTopScreen)
                        val hlBottom = minOf(vEnd, selBottomScreen)
                        if (hlBottom > hlTop) {
                            drawRect(
                                color = accentColor.copy(alpha = 0.24f),
                                topLeft = Offset(leftRulerX, hlTop),
                                size = Size(rulerThick, hlBottom - hlTop)
                            )
                        }
                    }

                    // Crisp hairline edges separating rulers from canvas
                    if (hEnd > hStart) {
                        drawLine(
                            color = rulerBorderColor,
                            start = Offset(leftRulerX, topRulerY + rulerThick),
                            end = Offset(hEnd, topRulerY + rulerThick),
                            strokeWidth = 1f
                        )
                    }
                    if (vEnd > vStart) {
                        drawLine(
                            color = rulerBorderColor,
                            start = Offset(leftRulerX + rulerThick, topRulerY),
                            end = Offset(leftRulerX + rulerThick, vEnd),
                            strokeWidth = 1f
                        )
                    }

                    val tickStep = when {
                        effectiveScale < 0.25f -> 400
                        effectiveScale < 0.5f -> 200
                        effectiveScale < 1.2f -> 100
                        else -> 50
                    }
                    val minorStep = (tickStep / 2).coerceAtLeast(25)
                    val majorTickLen = 7.dp.toPx()
                    val minorTickLen = 4.dp.toPx()

                    drawIntoCanvas { canvas ->
                        val nc = canvas.nativeCanvas
                        val tp = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                            color = rulerTickColor
                            textSize = 8.5.dp.toPx()
                        }
                        val unitPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                            color = rulerTickColor
                            textSize = 7.5.dp.toPx()
                            textAlign = AndroidPaint.Align.CENTER
                        }
                        nc.drawText("px", leftRulerX + rulerThick * 0.5f, topRulerY + rulerThick * 0.66f, unitPaint)

                        // Horizontal ticks clipped to horizontal ruler strip
                        if (hEnd > hStart) {
                            nc.save()
                            nc.clipRect(hStart, topRulerY, hEnd, topRulerY + rulerThick)
                            var px = 0
                            while (px <= doc.width) {
                                val sx = posterOriginX + px * effectiveScale
                                if (sx >= hStart - 1f && sx <= hEnd + 1f) {
                                    val isMajor = px % tickStep == 0
                                    val tLen = if (isMajor) majorTickLen else minorTickLen
                                    nc.drawLine(sx, topRulerY + rulerThick - tLen, sx, topRulerY + rulerThick, tp)
                                    if (isMajor) {
                                        nc.drawText("$px", sx + 2.5f, topRulerY + rulerThick - majorTickLen - 1.5f, tp)
                                    }
                                }
                                px += minorStep
                            }
                            nc.restore()
                        }

                        // Vertical ticks clipped to vertical ruler strip
                        if (vEnd > vStart) {
                            nc.save()
                            nc.clipRect(leftRulerX, vStart, leftRulerX + rulerThick, vEnd)
                            var py = 0
                            while (py <= doc.height) {
                                val sy = posterOriginY + py * effectiveScale
                                if (sy >= vStart - 1f && sy <= vEnd + 1f) {
                                    val isMajor = py % tickStep == 0
                                    val tLen = if (isMajor) majorTickLen else minorTickLen
                                    nc.drawLine(leftRulerX + rulerThick - tLen, sy, leftRulerX + rulerThick, sy, tp)
                                    if (isMajor) {
                                        nc.save()
                                        nc.rotate(-90f, leftRulerX + rulerThick - majorTickLen - 1.5f, sy - 2.5f)
                                        nc.drawText("$py", leftRulerX + rulerThick - majorTickLen - 1.5f, sy - 2.5f, tp)
                                        nc.restore()
                                    }
                                }
                                py += minorStep
                            }
                            nc.restore()
                        }
                    }
                }

                // Eyedropper 11x11 Pixel-Grid Magnifier Loupe (F-58)
                val eyeScreen = eyedropperScreenPos
                val eyeDoc = eyedropperDocPos
                val snapBmp = eyedropperBmp
                if (isEyedropperActive && eyeScreen != null && eyeDoc != null && snapBmp != null && !snapBmp.isRecycled) {
                    val cellPx = 8.dp.toPx()
                    val gridN = 11
                    val loupeSize = cellPx * gridN
                    val loupeRadius = loupeSize * 0.5f
                    val centerX = eyeScreen.x.coerceIn(loupeRadius + 12f, size.width - loupeRadius - 12f)
                    val centerY = (eyeScreen.y - loupeRadius - 56.dp.toPx()).coerceAtLeast(loupeRadius + 16f)
                    val bxCenter = ((eyeDoc.x / doc.width.coerceAtLeast(1)) * snapBmp.width).roundToInt()
                    val byCenter = ((eyeDoc.y / doc.height.coerceAtLeast(1)) * snapBmp.height).roundToInt()

                    drawCircle(Color(0xDD0F172A), radius = loupeRadius + 6f, center = Offset(centerX, centerY))
                    val startX = centerX - loupeRadius
                    val startY = centerY - loupeRadius
                    for (gy in 0 until gridN) {
                        for (gx in 0 until gridN) {
                            val sx = (bxCenter + gx - 5).coerceIn(0, snapBmp.width - 1)
                            val sy = (byCenter + gy - 5).coerceIn(0, snapBmp.height - 1)
                            val c = snapBmp.getPixel(sx, sy)
                            drawRect(
                                color = Color((0xFF000000L) or (c.toLong() and 0x00FFFFFFL)),
                                topLeft = Offset(startX + gx * cellPx, startY + gy * cellPx),
                                size = Size(cellPx, cellPx)
                            )
                        }
                    }
                    // Center target pixel crosshair
                    drawRect(
                        color = Color.White,
                        topLeft = Offset(startX + 5 * cellPx, startY + 5 * cellPx),
                        size = Size(cellPx, cellPx),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawRect(
                        color = Color(eyedropperSampledColor),
                        topLeft = Offset(startX, startY),
                        size = Size(loupeSize, loupeSize),
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
            }
        }

        // Top-Left Active Mode Pill (Eyedropper / Paint / Zoom / Rotate)
        if (isEyedropperActive) {
            val hexStr = String.format(Locale.US, "#%06X", eyedropperSampledColor.toInt() and 0xFFFFFF)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 12.dp, start = 12.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(StudioColors.Surface.copy(alpha = 0.96f))
                    .border(1.5.dp, StudioColors.Accent, RoundedCornerShape(99.dp))
                    .clickable { onCancelEyedropper() }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(eyedropperSampledColor))
                        .border(1.dp, Color.White, CircleShape)
                )
                Text("Eyedropper $hexStr • Drag & lift", color = StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = StudioColors.TextSecondary, modifier = Modifier.size(14.dp))
            }
        } else if (state.isPaintMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 12.dp, start = 12.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(StudioColors.Accent)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.Rounded.Brush, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                Text(
                    text = if (state.paintIsEraser) "Eraser Active" else "Brush Mode",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else if (isZoomModeActive) {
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
                Text("Pinch / Drag • Tap to Lock", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        } else if (liveHudText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .shadow(6.dp, RoundedCornerShape(99.dp))
                    .clip(RoundedCornerShape(99.dp))
                    .background(StudioColors.Accent)
                    .padding(horizontal = 13.dp, vertical = 5.dp)
            ) {
                Text(liveHudText ?: "", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        } else if (!state.isMultiSelectMode && state.openGroupLayer == null) {
            val quickSel = activeLayers.firstOrNull { it.id == selectedId && it.visible }
            if (quickSel != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 10.dp, start = 12.dp)
                        .shadow(6.dp, RoundedCornerShape(99.dp))
                        .clip(RoundedCornerShape(99.dp))
                        .background(StudioColors.Surface.copy(alpha = 0.96f))
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(99.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = quickSel.name,
                        color = StudioColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .widthIn(max = 88.dp)
                            .padding(start = 5.dp, end = 2.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(StudioColors.Card)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                state.duplicateSelected()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", tint = StudioColors.TextPrimary, modifier = Modifier.size(13.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(if (quickSel.locked) StudioColors.Gold.copy(alpha = 0.18f) else StudioColors.Card)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                state.toggleLock(quickSel.id)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (quickSel.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = "Lock",
                            tint = if (quickSel.locked) StudioColors.Gold else StudioColors.TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(StudioColors.Danger.copy(alpha = 0.14f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                state.deleteLayer(quickSel.id)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = StudioColors.Danger, modifier = Modifier.size(14.dp))
                    }
                }
            } else if (activeLayers.isEmpty()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(StudioColors.Surface.copy(alpha = 0.92f))
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(99.dp))
                        .padding(horizontal = 13.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = StudioColors.Accent, modifier = Modifier.size(14.dp))
                    Text(
                        text = "Add Text, Shapes, SVGs or Photos below",
                        color = StudioColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Top-Right Compact Grid + Zoom Controls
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
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset Zoom", tint = StudioColors.Accent, modifier = Modifier.size(15.dp))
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
            // Hollow hit-test for Repeat Border Frames so tapping inside the poster still selects objects underneath
            val rf = when (layer) {
                is ImageLayer -> layer.repeatFrame
                is SvgLayer -> layer.repeatFrame
                is TextLayer -> layer.repeatFrame
                else -> null
            }
            if (rf != null && rf.enabled) {
                val band = (rf.thickness + 24f).coerceAtLeast(56f)
                val onBorderBand = localX <= band || localX >= layer.width - band ||
                    localY <= band || localY >= layer.height - band
                if (!onBorderBand) continue
            }
            return layer
        }
    }
    return null
}
