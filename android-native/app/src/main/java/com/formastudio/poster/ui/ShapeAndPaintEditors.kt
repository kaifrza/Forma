package com.formastudio.poster.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.formastudio.poster.data.PosterTemplates
import com.formastudio.poster.engine.ImageEffectsEngine
import com.formastudio.poster.engine.LiveStrokeStabilizer
import com.formastudio.poster.model.*
import com.formastudio.poster.state.CanvasAlign
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.StudioColors
import kotlin.math.hypot
import kotlin.math.roundToInt

/** F-39 / F-40: Shape Fill Only / Line Only / Fill+Line + Full FillSpecEditor. */
@Composable
fun ShapeFillAndModeControl(
    layer: ShapeLayer,
    state: PosterStudioState,
    onPickShapeTexture: () -> Unit
) {
    val hasLine = layer.resolvedOutlines().isNotEmpty()
    val modeIdx = when {
        layer.fillEnabled && hasLine -> 2
        !layer.fillEnabled && hasLine -> 1
        else -> 0
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioColors.Card)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        listOf("Fill Only", "Line Only", "Fill + Line").forEachIndexed { idx, lbl ->
            val active = modeIdx == idx
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) StudioColors.Accent else Color.Transparent)
                    .clickable {
                        state.updateLayer(layer.id) {
                            val s = it as ShapeLayer
                            when (idx) {
                                0 -> s.copy(fillEnabled = true, outlines = emptyList(), strokeWidth = 0f)
                                1 -> {
                                    val existing = s.resolvedOutlines().ifEmpty {
                                        listOf(ShapeOutline(color = 0xFFFFFFFF, width = 8f))
                                    }
                                    s.copy(fillEnabled = false, outlines = existing, strokeWidth = existing.first().width)
                                }
                                else -> {
                                    val existing = s.resolvedOutlines().ifEmpty {
                                        listOf(ShapeOutline(color = 0xFFFFFFFF, width = 8f))
                                    }
                                    s.copy(fillEnabled = true, outlines = existing, strokeWidth = existing.first().width)
                                }
                            }
                        }
                    }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(lbl, color = if (active) Color.White else StudioColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (layer.fillEnabled) {
        FillSpecEditor(
            spec = layer.resolvedFill(),
            allowTexture = true,
            onPickTextureFromGallery = onPickShapeTexture,
            onChange = { nextSpec ->
                state.updateLayer(layer.id) {
                    (it as ShapeLayer).copy(
                        fillEnabled = true,
                        fillSpec = nextSpec,
                        fillColor = nextSpec.solidColor
                    )
                }
            }
        )
    }
}

/** F-40: Per-Corner Radius (TL/TR/BR/BL) + Star/Burst Points (3..32) & Inner Ratio. */
@Composable
fun ShapeCornersAndStarControl(layer: ShapeLayer, state: PosterStudioState) {
    if (layer.shapeKind == ShapeKind.STAR_5 || layer.shapeKind == ShapeKind.STARBURST_12) {
        StudioSliderRow(
            label = "Star Points (3 – 32)",
            valueText = "${layer.starPoints}",
            value = layer.starPoints.toFloat(),
            range = 3f..32f,
            onChange = { v ->
                state.updateLayer(layer.id, recordHistory = false) {
                    (it as ShapeLayer).copy(starPoints = v.roundToInt().coerceIn(3, 32))
                }
            }
        )
        StudioSliderRow(
            label = "Inner Radius Ratio",
            valueText = "${(layer.starInnerRatio * 100f).roundToInt()}%",
            value = layer.starInnerRatio,
            range = 0.12f..0.90f,
            onChange = { v ->
                state.updateLayer(layer.id, recordHistory = false) {
                    (it as ShapeLayer).copy(starInnerRatio = v)
                }
            }
        )
    } else {
        StudioSliderRow(
            label = "All Corners Radius",
            valueText = "${layer.cornerRadius.roundToInt()} px",
            value = layer.cornerRadius,
            range = 0f..200f,
            onChange = { v ->
                state.updateLayer(layer.id, recordHistory = false) {
                    val s = it as ShapeLayer
                    s.copy(
                        shapeKind = if (s.shapeKind == ShapeKind.RECTANGLE) ShapeKind.ROUNDED_RECT else s.shapeKind,
                        cornerRadius = v,
                        cornerTL = null,
                        cornerTR = null,
                        cornerBR = null,
                        cornerBL = null
                    )
                }
            }
        )
        Text("PER-CORNER RADIUS", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        StudioSliderRow(
            label = "Top-Left (TL)",
            valueText = "${(layer.cornerTL ?: layer.cornerRadius).roundToInt()} px",
            value = layer.cornerTL ?: layer.cornerRadius,
            range = 0f..200f,
            onChange = { v ->
                state.updateLayer(layer.id, recordHistory = false) {
                    val s = it as ShapeLayer
                    s.copy(
                        shapeKind = if (s.shapeKind == ShapeKind.RECTANGLE) ShapeKind.ROUNDED_RECT else s.shapeKind,
                        cornerTL = v
                    )
                }
            }
        )
        StudioSliderRow(
            label = "Top-Right (TR)",
            valueText = "${(layer.cornerTR ?: layer.cornerRadius).roundToInt()} px",
            value = layer.cornerTR ?: layer.cornerRadius,
            range = 0f..200f,
            onChange = { v ->
                state.updateLayer(layer.id, recordHistory = false) {
                    val s = it as ShapeLayer
                    s.copy(
                        shapeKind = if (s.shapeKind == ShapeKind.RECTANGLE) ShapeKind.ROUNDED_RECT else s.shapeKind,
                        cornerTR = v
                    )
                }
            }
        )
        StudioSliderRow(
            label = "Bottom-Right (BR)",
            valueText = "${(layer.cornerBR ?: layer.cornerRadius).roundToInt()} px",
            value = layer.cornerBR ?: layer.cornerRadius,
            range = 0f..200f,
            onChange = { v ->
                state.updateLayer(layer.id, recordHistory = false) {
                    val s = it as ShapeLayer
                    s.copy(
                        shapeKind = if (s.shapeKind == ShapeKind.RECTANGLE) ShapeKind.ROUNDED_RECT else s.shapeKind,
                        cornerBR = v
                    )
                }
            }
        )
        StudioSliderRow(
            label = "Bottom-Left (BL)",
            valueText = "${(layer.cornerBL ?: layer.cornerRadius).roundToInt()} px",
            value = layer.cornerBL ?: layer.cornerRadius,
            range = 0f..200f,
            onChange = { v ->
                state.updateLayer(layer.id, recordHistory = false) {
                    val s = it as ShapeLayer
                    s.copy(
                        shapeKind = if (s.shapeKind == ShapeKind.RECTANGLE) ShapeKind.ROUNDED_RECT else s.shapeKind,
                        cornerBL = v
                    )
                }
            }
        )
    }
}

/** F-43: Full-Screen Interactive Custom Shape Editor (Points / Freehand RDP / Smooth / Closed / 10x10 Snap / Save to My Shapes). */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CustomShapeEditorDialog(
    initialPoints: List<CustomPoint> = emptyList(),
    initialSmooth: Boolean = false,
    initialClosed: Boolean = true,
    initialName: String = "My Shape",
    onDismiss: () -> Unit,
    onApplyToCanvas: (points: List<CustomPoint>, smooth: Boolean, closed: Boolean, name: String) -> Unit,
    onSaveToMyShapes: (points: List<CustomPoint>, smooth: Boolean, closed: Boolean, name: String) -> Unit
) {
    var points by remember { mutableStateOf(initialPoints) }
    var freehandMode by remember { mutableStateOf(false) }
    var smooth by remember { mutableStateOf(initialSmooth) }
    var closed by remember { mutableStateOf(initialClosed) }
    var snapGrid by remember { mutableStateOf(true) }
    var freehandSmoothness by remember { mutableFloatStateOf(0.60f) }
    var shapeName by remember { mutableStateOf(initialName) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var liveFreehand by remember { mutableStateOf<List<CustomPoint>>(emptyList()) }

    val latestFreehand by rememberUpdatedState(freehandMode)
    val latestSnap by rememberUpdatedState(snapGrid)
    val latestSize by rememberUpdatedState(canvasSize)
    val latestFreehandSmoothness by rememberUpdatedState(freehandSmoothness)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = StudioColors.Bg,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Custom Shape Studio", color = StudioColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StudioColors.TextSecondary)
                    }
                }

                // Mode + Toggles (Sleek Icon-First Designer Toolbar)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DesignerIconToggle(Icons.Rounded.Timeline, "Tap Points", !freehandMode) { freehandMode = false }
                    DesignerIconToggle(Icons.Rounded.Gesture, "Freehand Draw", freehandMode) {
                        freehandMode = true
                        smooth = true
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    DesignerIconToggle(Icons.Rounded.AutoFixHigh, "Smooth Curve", smooth) { smooth = !smooth }
                    DesignerIconToggle(Icons.Rounded.Pentagon, "Closed Shape", closed) { closed = !closed }
                    DesignerIconToggle(Icons.Rounded.GridOn, "Snap Grid", snapGrid) { snapGrid = !snapGrid }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = if (freehandMode) "Freehand" else "Points",
                        color = StudioColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (freehandMode) {
                    StudioSliderRow(
                        label = "Live Smoothness",
                        valueText = "${(freehandSmoothness * 100f).roundToInt()}%",
                        value = freehandSmoothness,
                        range = 0f..1f,
                        onChange = { freehandSmoothness = it }
                    )
                }

                // Interactive Draw Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(StudioColors.Surface)
                        .border(1.5.dp, StudioColors.Border, RoundedCornerShape(18.dp))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val sz = latestSize
                                if (sz.width <= 0 || sz.height <= 0) return@awaitEachGesture

                                fun toNorm(p: Offset): CustomPoint {
                                    var nx = (p.x / sz.width.toFloat()).coerceIn(0.02f, 0.98f)
                                    var ny = (p.y / sz.height.toFloat()).coerceIn(0.02f, 0.98f)
                                    if (latestSnap && !latestFreehand) {
                                        nx = (nx * 10f).roundToInt() / 10f
                                        ny = (ny * 10f).roundToInt() / 10f
                                    }
                                    return CustomPoint(nx, ny)
                                }

                                if (latestFreehand) {
                                    val stabilizer = LiveStrokeStabilizer(
                                        smoothness = latestFreehandSmoothness,
                                        minSpacing = 0.008f
                                    )
                                    val startNorm = toNorm(down.position)
                                    val raw = mutableListOf(stabilizer.start(startNorm))
                                    var lastRawNorm = startNorm
                                    liveFreehand = raw.toList()
                                    down.consume()
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val active = ev.changes.firstOrNull { it.pressed } ?: break
                                        var appended = false
                                        for (h in active.historical) {
                                            val hp = toNorm(h.position)
                                            lastRawNorm = hp
                                            val sm = stabilizer.push(hp)
                                            if (sm != null) {
                                                raw.add(sm)
                                                appended = true
                                            }
                                        }
                                        if (active.positionChanged()) {
                                            val pt = toNorm(active.position)
                                            lastRawNorm = pt
                                            val sm = stabilizer.push(pt)
                                            if (sm != null) {
                                                raw.add(sm)
                                                appended = true
                                            }
                                            active.consume()
                                        }
                                        if (appended) {
                                            liveFreehand = raw.toList()
                                        }
                                    }
                                    val tail = stabilizer.finish(lastRawNorm)
                                    if (tail.isNotEmpty()) raw.addAll(tail)
                                    val simplified = ImageEffectsEngine.simplifyRdp(raw, 0.010f)
                                    if (simplified.size >= 2) {
                                        points = simplified
                                    }
                                    liveFreehand = emptyList()
                                } else {
                                    // Check if dragging an existing vertex handle
                                    val tapPos = down.position
                                    val dragIdx = points.indexOfFirst { pt ->
                                        val px = pt.x * sz.width
                                        val py = pt.y * sz.height
                                        hypot((tapPos.x - px).toDouble(), (tapPos.y - py).toDouble()) <= 36.0
                                    }
                                    if (dragIdx >= 0) {
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val active = ev.changes.firstOrNull { it.pressed } ?: break
                                            if (active.positionChanged()) {
                                                val moved = toNorm(active.position)
                                                points = points.mapIndexed { idx, p -> if (idx == dragIdx) moved else p }
                                                active.consume()
                                            }
                                        }
                                    } else {
                                        points = points + toNorm(tapPos)
                                        // wait for up
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            if (ev.changes.none { it.pressed }) break
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    val accentArgb = 0xFF3B82F6.toInt()
                    val gridColor = Color(0x28FFFFFF)
                    val displayPts = if (liveFreehand.size >= 2) liveFreehand else points

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        // 10x10 snap grid
                        for (i in 1..9) {
                            drawLine(gridColor, Offset(w * i / 10f, 0f), Offset(w * i / 10f, h), strokeWidth = 1f)
                            drawLine(gridColor, Offset(0f, h * i / 10f), Offset(w, h * i / 10f), strokeWidth = 1f)
                        }
                        if (displayPts.size >= 2) {
                            drawIntoCanvas { canvas ->
                                val isLiveStroke = liveFreehand.size >= 2
                                val path = if (isLiveStroke) {
                                    ImageEffectsEngine.buildSmoothStrokePath(displayPts, scaleX = w, scaleY = h).apply {
                                        if (closed && displayPts.size >= 3) close()
                                    }
                                } else {
                                    ImageEffectsEngine.buildCustomShapePath(displayPts, w, h, smooth, closed)
                                }
                                if (closed && displayPts.size >= 3) {
                                    val fillP = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                        color = 0x443B82F6
                                        style = android.graphics.Paint.Style.FILL
                                    }
                                    canvas.nativeCanvas.drawPath(path, fillP)
                                }
                                val strokeP = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                    color = accentArgb
                                    style = android.graphics.Paint.Style.STROKE
                                    strokeWidth = 5f
                                    strokeJoin = android.graphics.Paint.Join.ROUND
                                    strokeCap = android.graphics.Paint.Cap.ROUND
                                }
                                canvas.nativeCanvas.drawPath(path, strokeP)
                            }
                        }
                        if (liveFreehand.isEmpty()) {
                            points.forEach { pt ->
                                val c = Offset(pt.x * w, pt.y * h)
                                drawCircle(Color.White, radius = 10f, center = c)
                                drawCircle(Color(0xFF3B82F6), radius = 6f, center = c)
                            }
                        }
                    }

                    if (points.isEmpty() && liveFreehand.isEmpty()) {
                        Text(
                            text = if (freehandMode) "Draw freely with your finger" else "Tap to place points • Drag points to reshape",
                            color = StudioColors.TextMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                // Undo / Clear + Name
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = shapeName,
                        onValueChange = { shapeName = it },
                        label = { Text("Shape Name", fontSize = 11.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(StudioColors.Card)
                            .border(1.dp, StudioColors.Border, RoundedCornerShape(11.dp))
                            .clickable(enabled = points.isNotEmpty()) { points = points.dropLast(1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Undo,
                            contentDescription = "Undo point",
                            tint = if (points.isNotEmpty()) StudioColors.TextPrimary else StudioColors.TextMuted.copy(alpha = 0.4f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(StudioColors.Card)
                            .border(1.dp, StudioColors.Border, RoundedCornerShape(11.dp))
                            .clickable(enabled = points.isNotEmpty()) { points = emptyList() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear shape",
                            tint = if (points.isNotEmpty()) StudioColors.Danger else StudioColors.TextMuted.copy(alpha = 0.4f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Save to My Shapes + Apply to Canvas
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = points.size >= 2,
                        onClick = { onSaveToMyShapes(points, smooth, closed, shapeName) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Shape", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        enabled = points.size >= 2,
                        onClick = { onApplyToCanvas(points, smooth, closed, shapeName) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(46.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add to Canvas", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShapeEditorChip(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) StudioColors.Accent else StudioColors.Card)
            .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    ) {
        Text(label, color = if (active) Color.White else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DesignerIconToggle(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    iconTint: Color? = null,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) StudioColors.Accent else StudioColors.Card)
            .border(
                width = 1.dp,
                color = if (active) StudioColors.Accent else StudioColors.Border,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint ?: if (active) Color.White else StudioColors.TextPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** F-44: Freehand Paint Brush & Eraser Bottom Bar. */
@Composable
fun PaintModeBottomBar(
    state: PosterStudioState,
    onDone: () -> Unit
) {
    var showColorDialog by remember { mutableStateOf(false) }

    if (showColorDialog) {
        CustomColorPickerDialog(
            initialColor = state.paintColor,
            onDismiss = { showColorDialog = false },
            onConfirm = { picked ->
                showColorDialog = false
                state.paintColor = picked
                state.paintIsEraser = false
            }
        )
    }

    Surface(
        color = StudioColors.Surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.7f))

            // Top row: Sleek Icon-Only Designer Paint Toolbar (Brush / Eraser / +Layer / Clear / Done)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DesignerIconToggle(Icons.Rounded.Brush, "Brush", !state.paintIsEraser) { state.paintIsEraser = false }
                DesignerIconToggle(Icons.Rounded.CleaningServices, "Eraser", state.paintIsEraser) { state.paintIsEraser = true }
                DesignerIconToggle(Icons.Rounded.LibraryAdd, "New Paint Layer", false) { state.createNewPaintLayer() }
                DesignerIconToggle(Icons.Rounded.DeleteSweep, "Clear Paint Layer", false, iconTint = StudioColors.Danger) { state.clearActivePaintLayer() }
                Spacer(modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(StudioColors.Success)
                        .clickable(onClick = onDone),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Done painting",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Brush Color Quick Swatches
            if (!state.paintIsEraser) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(StudioColors.Accent)
                            .border(1.5.dp, Color.White, CircleShape)
                            .clickable { showColorDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Custom Color", tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                    PosterTemplates.studioSwatches.take(12).forEach { argb ->
                        val active = state.paintColor == argb
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(if (active) 2.5.dp else 1.dp, if (active) StudioColors.Accent else StudioColors.Border, CircleShape)
                                .clickable { state.paintColor = argb }
                        )
                    }
                }
            }

            // Full-width Precision Sliders (with − / + buttons)
            StudioSliderRow(
                label = if (state.paintIsEraser) "Eraser Size" else "Brush Size",
                valueText = "${state.paintSize.roundToInt()} px",
                value = state.paintSize,
                range = 1f..200f,
                onChange = { state.paintSize = it }
            )
            if (!state.paintIsEraser) {
                StudioSliderRow(
                    label = "Brush Opacity",
                    valueText = "${(state.paintOpacity * 100f).roundToInt()}%",
                    value = state.paintOpacity,
                    range = 0.05f..1f,
                    onChange = { state.paintOpacity = it }
                )
            }
            StudioSliderRow(
                label = "Live Smoothness",
                valueText = "${(state.paintSmoothness * 100f).roundToInt()}%",
                value = state.paintSmoothness,
                range = 0f..1f,
                onChange = { state.paintSmoothness = it }
            )
        }
    }
}

/** F-56: Multi-Page Document Manager Sheet. */
@Composable
fun PagesSheetContent(
    state: PosterStudioState,
    onDone: () -> Unit,
    onToast: (String) -> Unit
) {
    val pages = state.resolvedPages
    val activeIdx = state.activePageIndex
    var renamingIndex by remember { mutableStateOf<Int?>(null) }
    var renameText by remember { mutableStateOf("") }

    if (renamingIndex != null) {
        val idx = renamingIndex!!
        AlertDialog(
            onDismissRequest = { renamingIndex = null },
            containerColor = StudioColors.Surface,
            title = { Text("Rename Page", color = StudioColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Page Name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        state.renamePage(idx, renameText)
                        renamingIndex = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { renamingIndex = null }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = {
                state.addPage()
                onToast("Added Page ${state.pageCount}")
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add New Page", fontWeight = FontWeight.Bold)
        }

        pages.forEachIndexed { idx, page ->
            val isActive = idx == activeIdx
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isActive) StudioColors.AccentSoft else StudioColors.Card)
                    .border(1.dp, if (isActive) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(14.dp))
                    .clickable {
                        state.switchPage(idx)
                        onDone()
                    }
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${idx + 1}. ${page.name}" + if (isActive) " (Active)" else "",
                            color = StudioColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${page.width} × ${page.height} px • ${page.layers.size} layers",
                            color = StudioColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                renameText = page.name
                                renamingIndex = idx
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = StudioColors.TextSecondary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = {
                                state.duplicatePage(idx)
                                onToast("Page duplicated")
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", tint = StudioColors.TextSecondary, modifier = Modifier.size(16.dp))
                        }
                        if (pages.size > 1) {
                            IconButton(
                                onClick = { state.deletePage(idx) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = StudioColors.Danger, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                if (!isActive && page.layers.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (state.bringPageAsGroup(idx)) {
                                    onToast("Brought \"${page.name}\" as Group")
                                    onDone()
                                }
                            },
                            shape = RoundedCornerShape(9.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                        ) {
                            Text("Bring as Group", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = {
                                if (state.bringPageAsLayers(idx)) {
                                    onToast("Brought ${page.layers.size} layers")
                                    onDone()
                                }
                            },
                            shape = RoundedCornerShape(9.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                        ) {
                            Text("Bring as Layers", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

/** F-57: Send Selected Layer(s) to Another Page (Copy or Move). */
@Composable
fun SendToPageDialog(
    state: PosterStudioState,
    layerIds: Set<String>,
    onDismiss: () -> Unit,
    onDone: (String) -> Unit
) {
    val pages = state.resolvedPages
    val activeIdx = state.activePageIndex
    var moveInsteadOfCopy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.Surface,
        title = {
            Text(
                text = "Send ${layerIds.size} Layer${if (layerIds.size > 1) "s" else ""} to Page",
                color = StudioColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShapeEditorChip("Copy", !moveInsteadOfCopy) { moveInsteadOfCopy = false }
                    ShapeEditorChip("Move", moveInsteadOfCopy) { moveInsteadOfCopy = true }
                }
                if (pages.size <= 1) {
                    Text(
                        text = "Only 1 page exists. Tap below to add a new page and send layers there.",
                        color = StudioColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Button(
                        onClick = {
                            val currentIdx = state.activePageIndex
                            state.addPage()
                            val newPageIdx = state.activePageIndex
                            state.switchPage(currentIdx)
                            if (state.sendLayersToPage(layerIds, newPageIdx, moveInsteadOfCopy)) {
                                onDone(if (moveInsteadOfCopy) "Moved to Page ${newPageIdx + 1}" else "Copied to Page ${newPageIdx + 1}")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ Create Page 2 & Send", fontWeight = FontWeight.Bold)
                    }
                } else {
                    pages.forEachIndexed { idx, p ->
                        if (idx != activeIdx) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StudioColors.Card)
                                    .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (state.sendLayersToPage(layerIds, idx, moveInsteadOfCopy)) {
                                            onDone(
                                                if (moveInsteadOfCopy) "Moved to ${p.name}" else "Copied to ${p.name}"
                                            )
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${idx + 1}. ${p.name}", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudioColors.Accent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

/** F-23 / F-24 / F-26: Multi-Select Action Bar (Align 6, Distribute H/V, Group, Merge, Boolean Ops, Send to Page, Delete). */
@Composable
fun MultiSelectActionBar(
    state: PosterStudioState,
    isProcessing: Boolean,
    onRunBooleanOp: (BooleanOpKind) -> Unit,
    onSendToPage: () -> Unit,
    onToast: (String) -> Unit
) {
    val count = state.selectedLayerIds.size
    Surface(
        color = StudioColors.Surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.7f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(StudioColors.Accent.copy(alpha = 0.14f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "$count",
                            color = StudioColors.Accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "Selected",
                        color = StudioColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DesignerIconToggle(Icons.Rounded.SelectAll, "Select All", false) { state.selectAllLayers() }
                    if (count >= 2) {
                        DesignerIconToggle(Icons.Rounded.DeleteOutline, "Delete Selected", false, iconTint = StudioColors.Danger) {
                            state.deleteSelectedLayers()
                        }
                    }
                    DesignerIconToggle(Icons.Rounded.Check, "Done", true) { state.clearMultiSelect() }
                }
            }

            if (count >= 2) {
                // Row 1: Group, Merge, Boolean Ops, Send
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShapeEditorChip("Group", false) {
                        if (state.groupSelectedLayers()) onToast("Grouped $count layers")
                    }
                    ShapeEditorChip(if (isProcessing) "..." else "Merge", false) {
                        if (!isProcessing) onRunBooleanOp(BooleanOpKind.MERGE)
                    }
                    ShapeEditorChip("Union", false) {
                        if (!isProcessing) onRunBooleanOp(BooleanOpKind.UNION)
                    }
                    ShapeEditorChip("Cut", false) {
                        if (!isProcessing) onRunBooleanOp(BooleanOpKind.CUT)
                    }
                    ShapeEditorChip("Intersect", false) {
                        if (!isProcessing) onRunBooleanOp(BooleanOpKind.INTERSECT)
                    }
                    ShapeEditorChip("Exclude", false) {
                        if (!isProcessing) onRunBooleanOp(BooleanOpKind.EXCLUDE)
                    }
                    ShapeEditorChip("Photo in Shape", false) {
                        if (!isProcessing) onRunBooleanOp(BooleanOpKind.PHOTO_IN_SHAPE)
                    }
                    ShapeEditorChip("To Page", false) { onSendToPage() }
                }

                // Row 2: Icon-First Align 6 + Distribute H/V
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple(CanvasAlign.LEFT, Icons.Rounded.AlignHorizontalLeft, "Align Left"),
                        Triple(CanvasAlign.CENTER_H, Icons.Rounded.AlignHorizontalCenter, "Center Horizontal"),
                        Triple(CanvasAlign.RIGHT, Icons.Rounded.AlignHorizontalRight, "Align Right"),
                        Triple(CanvasAlign.TOP, Icons.Rounded.AlignVerticalTop, "Align Top"),
                        Triple(CanvasAlign.CENTER_V, Icons.Rounded.AlignVerticalCenter, "Center Vertical"),
                        Triple(CanvasAlign.BOTTOM, Icons.Rounded.AlignVerticalBottom, "Align Bottom")
                    ).forEach { (align, icon, desc) ->
                        DesignerIconToggle(icon, desc, false) { state.alignSelectedLayers(align) }
                    }
                    if (count >= 3) {
                        DesignerIconToggle(Icons.Rounded.HorizontalDistribute, "Distribute Horizontal", false) {
                            state.distributeSelectedLayers(true)
                        }
                        DesignerIconToggle(Icons.Rounded.VerticalDistribute, "Distribute Vertical", false) {
                            state.distributeSelectedLayers(false)
                        }
                    }
                }
            } else {
                Text(
                    text = "Tap 2 or more layers on the canvas to select (Group, Boolean, Align, Merge).",
                    color = StudioColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}
