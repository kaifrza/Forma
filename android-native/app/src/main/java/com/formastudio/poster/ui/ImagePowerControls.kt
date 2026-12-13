package com.formastudio.poster.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.formastudio.poster.engine.BitmapCache
import com.formastudio.poster.engine.ImageEffectsEngine
import com.formastudio.poster.engine.PosterRenderer
import com.formastudio.poster.engine.TextEffectsRenderer
import com.formastudio.poster.model.*
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.StudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class CropDragMode {
    NONE, MOVE, TL, TR, BL, BR, LEFT, RIGHT, TOP, BOTTOM
}

private enum class CropAspectOption(val label: String, val ratio: Float?, val isCircle: Boolean = false) {
    FREE("Free", null),
    SQUARE("1:1", 1f),
    CIRCLE("Circle", 1f, isCircle = true),
    PORTRAIT_4_5("4:5", 4f / 5f),
    PORTRAIT_3_4("3:4", 3f / 4f),
    LANDSCAPE_4_3("4:3", 4f / 3f),
    WIDE_16_9("16:9", 16f / 9f),
    STORY_9_16("9:16", 9f / 16f)
}

/** Full-Screen Interactive Visual Photo Crop Editor (draggable corners, edges, pan, aspect locks, Circle crop). */
@Composable
fun ImageCropStudioDialog(
    layer: ImageLayer,
    onDismiss: () -> Unit,
    onApply: (cropL: Float, cropT: Float, cropR: Float, cropB: Float, croppedAspect: Float, makeCircle: Boolean) -> Unit
) {
    val context = LocalContext.current
    var sourceBmp by remember(layer.id, layer.customImageUri, layer.imageResName) { mutableStateOf<Bitmap?>(null) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }

    var left by remember(layer.id) { mutableFloatStateOf(layer.cropLeft.coerceIn(0f, 0.8f)) }
    var top by remember(layer.id) { mutableFloatStateOf(layer.cropTop.coerceIn(0f, 0.8f)) }
    var right by remember(layer.id) { mutableFloatStateOf((1f - layer.cropRight).coerceIn(left + 0.12f, 1f)) }
    var bottom by remember(layer.id) { mutableFloatStateOf((1f - layer.cropBottom).coerceIn(top + 0.12f, 1f)) }
    var selectedAspect by remember { mutableStateOf(CropAspectOption.FREE) }

    LaunchedEffect(layer.id, layer.customImageUri, layer.imageResName) {
        sourceBmp = withContext(Dispatchers.IO) {
            BitmapCache.resolveLayerBitmap(context, layer.imageResName, layer.customImageUri, 1600)
        }
    }

    val bmp = sourceBmp
    val bmpW = (bmp?.width ?: 1000).coerceAtLeast(1)
    val bmpH = (bmp?.height ?: 1000).coerceAtLeast(1)
    val bmpAspect = bmpW.toFloat() / bmpH.toFloat()

    // Compute exact displayed image rect inside stageSize (matching 21.dp padding pixel-for-pixel)
    val density = LocalDensity.current
    val padPx = with(density) { 21.dp.toPx() }
    val availW = (stageSize.width - padPx * 2f).coerceAtLeast(1f)
    val availH = (stageSize.height - padPx * 2f).coerceAtLeast(1f)
    val fitScale = min(availW / bmpW.toFloat(), availH / bmpH.toFloat())
    val imgDrawW = bmpW * fitScale
    val imgDrawH = bmpH * fitScale
    val imgLeft = (stageSize.width - imgDrawW) * 0.5f
    val imgTop = (stageSize.height - imgDrawH) * 0.5f

    fun applyAspectLock(opt: CropAspectOption) {
        selectedAspect = opt
        val targetRatio = opt.ratio ?: return
        val cx = (left + right) * 0.5f
        val cy = (top + bottom) * 0.5f
        // Normalize ratio into image-normalized coordinates: (normW * bmpW) / (normH * bmpH) = targetRatio
        // => normW / normH = targetRatio / bmpAspect
        val normRatio = targetRatio / bmpAspect
        var nw = (right - left).coerceAtLeast(0.18f)
        var nh = nw / normRatio
        if (nh > 0.96f) {
            nh = 0.96f
            nw = nh * normRatio
        }
        if (nw > 0.96f) {
            nw = 0.96f
            nh = nw / normRatio
        }
        var nl = (cx - nw * 0.5f).coerceIn(0f, 1f - nw)
        var nt = (cy - nh * 0.5f).coerceIn(0f, 1f - nh)
        left = nl
        top = nt
        right = (nl + nw).coerceAtMost(1f)
        bottom = (nt + nh).coerceAtMost(1f)
    }

    val latestImgRect by rememberUpdatedState(floatArrayOf(imgLeft, imgTop, imgDrawW, imgDrawH))
    val latestAspect by rememberUpdatedState(selectedAspect)
    val latestBmpAspect by rememberUpdatedState(bmpAspect)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF0A0D14),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = Color(0xFF94A3B8), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Crop Photo", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        val outW = ((right - left) * bmpW).roundToInt().coerceAtLeast(1)
                        val outH = ((bottom - top) * bmpH).roundToInt().coerceAtLeast(1)
                        Text("$outW × $outH px", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            left = 0f; top = 0f; right = 1f; bottom = 1f
                            selectedAspect = CropAspectOption.FREE
                        }) {
                            Text("Reset", color = Color(0xFF94A3B8), fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                val cropW = (right - left).coerceIn(0.08f, 1f)
                                val cropH = (bottom - top).coerceIn(0.08f, 1f)
                                val croppedAspect = ((cropW * bmpW) / (cropH * bmpH)).coerceIn(0.15f, 6.5f)
                                onApply(
                                    left.coerceIn(0f, 0.85f),
                                    top.coerceIn(0f, 0.85f),
                                    (1f - right).coerceIn(0f, 0.85f),
                                    (1f - bottom).coerceIn(0f, 0.85f),
                                    croppedAspect,
                                    selectedAspect.isCircle
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Apply", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Interactive Crop Canvas Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .onSizeChanged { stageSize = it }
                        .pointerInput(layer.id) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val rInfo = latestImgRect
                                val ix = rInfo[0]; val iy = rInfo[1]; val iw = rInfo[2]; val ih = rInfo[3]
                                if (iw <= 4f || ih <= 4f) return@awaitEachGesture

                                val clPx = ix + left * iw
                                val ctPx = iy + top * ih
                                val crPx = ix + right * iw
                                val cbPx = iy + bottom * ih
                                val midX = (clPx + crPx) * 0.5f
                                val midY = (ctPx + cbPx) * 0.5f
                                val p = down.position
                                val cornerR = 46f
                                val edgeR = 36f

                                fun dist(ax: Float, ay: Float): Float =
                                    hypot((p.x - ax).toDouble(), (p.y - ay).toDouble()).toFloat()

                                val mode = when {
                                    dist(clPx, ctPx) <= cornerR -> CropDragMode.TL
                                    dist(crPx, ctPx) <= cornerR -> CropDragMode.TR
                                    dist(clPx, cbPx) <= cornerR -> CropDragMode.BL
                                    dist(crPx, cbPx) <= cornerR -> CropDragMode.BR
                                    dist(clPx, midY) <= edgeR || (p.y in ctPx..cbPx && kotlin.math.abs(p.x - clPx) <= edgeR) -> CropDragMode.LEFT
                                    dist(crPx, midY) <= edgeR || (p.y in ctPx..cbPx && kotlin.math.abs(p.x - crPx) <= edgeR) -> CropDragMode.RIGHT
                                    dist(midX, ctPx) <= edgeR || (p.x in clPx..crPx && kotlin.math.abs(p.y - ctPx) <= edgeR) -> CropDragMode.TOP
                                    dist(midX, cbPx) <= edgeR || (p.x in clPx..crPx && kotlin.math.abs(p.y - cbPx) <= edgeR) -> CropDragMode.BOTTOM
                                    p.x in clPx..crPx && p.y in ctPx..cbPx -> CropDragMode.MOVE
                                    else -> CropDragMode.NONE
                                }
                                if (mode == CropDragMode.NONE) return@awaitEachGesture

                                val startL = left; val startT = top; val startR = right; val startB = bottom
                                val startPos = p
                                val minSpan = 0.12f

                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val active = ev.changes.firstOrNull { it.pressed } ?: break
                                    if (active.positionChanged()) {
                                        val dx = (active.position.x - startPos.x) / iw
                                        val dy = (active.position.y - startPos.y) / ih
                                        val lockedRatio = latestAspect.ratio?.let { it / latestBmpAspect }

                                        when (mode) {
                                            CropDragMode.MOVE -> {
                                                val wSpan = startR - startL
                                                val hSpan = startB - startT
                                                val nl = (startL + dx).coerceIn(0f, 1f - wSpan)
                                                val nt = (startT + dy).coerceIn(0f, 1f - hSpan)
                                                left = nl; top = nt; right = nl + wSpan; bottom = nt + hSpan
                                            }
                                            CropDragMode.LEFT -> {
                                                val nl = (startL + dx).coerceIn(0f, startR - minSpan)
                                                if (lockedRatio != null) {
                                                    val maxW = startR.coerceAtLeast(minSpan)
                                                    val maxH = minOf(1f, maxW / lockedRatio).coerceAtLeast(minSpan)
                                                    val nh = ((startR - nl) / lockedRatio).coerceIn(minSpan, maxH)
                                                    val nw = (nh * lockedRatio).coerceAtMost(maxW)
                                                    val cy = (startT + startB) * 0.5f
                                                    val nt = (cy - nh * 0.5f).coerceIn(0f, (1f - nh).coerceAtLeast(0f))
                                                    left = (startR - nw).coerceAtLeast(0f); right = startR
                                                    top = nt; bottom = (nt + nh).coerceAtMost(1f)
                                                } else {
                                                    left = nl
                                                }
                                            }
                                            CropDragMode.RIGHT -> {
                                                val nr = (startR + dx).coerceIn(startL + minSpan, 1f)
                                                if (lockedRatio != null) {
                                                    val maxW = (1f - startL).coerceAtLeast(minSpan)
                                                    val maxH = minOf(1f, maxW / lockedRatio).coerceAtLeast(minSpan)
                                                    val nh = ((nr - startL) / lockedRatio).coerceIn(minSpan, maxH)
                                                    val nw = (nh * lockedRatio).coerceAtMost(maxW)
                                                    val cy = (startT + startB) * 0.5f
                                                    val nt = (cy - nh * 0.5f).coerceIn(0f, (1f - nh).coerceAtLeast(0f))
                                                    left = startL; right = (startL + nw).coerceAtMost(1f)
                                                    top = nt; bottom = (nt + nh).coerceAtMost(1f)
                                                } else {
                                                    right = nr
                                                }
                                            }
                                            CropDragMode.TOP -> {
                                                val nt = (startT + dy).coerceIn(0f, startB - minSpan)
                                                if (lockedRatio != null) {
                                                    val maxH = startB.coerceAtLeast(minSpan)
                                                    val maxW = minOf(1f, maxH * lockedRatio).coerceAtLeast(minSpan)
                                                    val nw = ((startB - nt) * lockedRatio).coerceIn(minSpan, maxW)
                                                    val nh = (nw / lockedRatio).coerceAtMost(maxH)
                                                    val cx = (startL + startR) * 0.5f
                                                    val nl = (cx - nw * 0.5f).coerceIn(0f, (1f - nw).coerceAtLeast(0f))
                                                    top = (startB - nh).coerceAtLeast(0f); bottom = startB
                                                    left = nl; right = (nl + nw).coerceAtMost(1f)
                                                } else {
                                                    top = nt
                                                }
                                            }
                                            CropDragMode.BOTTOM -> {
                                                val nb = (startB + dy).coerceIn(startT + minSpan, 1f)
                                                if (lockedRatio != null) {
                                                    val maxH = (1f - startT).coerceAtLeast(minSpan)
                                                    val maxW = minOf(1f, maxH * lockedRatio).coerceAtLeast(minSpan)
                                                    val nw = ((nb - startT) * lockedRatio).coerceIn(minSpan, maxW)
                                                    val nh = (nw / lockedRatio).coerceAtMost(maxH)
                                                    val cx = (startL + startR) * 0.5f
                                                    val nl = (cx - nw * 0.5f).coerceIn(0f, (1f - nw).coerceAtLeast(0f))
                                                    top = startT; bottom = (startT + nh).coerceAtMost(1f)
                                                    left = nl; right = (nl + nw).coerceAtMost(1f)
                                                } else {
                                                    bottom = nb
                                                }
                                            }
                                            CropDragMode.TL -> {
                                                var nl = (startL + dx).coerceIn(0f, startR - minSpan)
                                                var nt = (startT + dy).coerceIn(0f, startB - minSpan)
                                                if (lockedRatio != null) {
                                                    var nw = startR - nl
                                                    var nh = nw / lockedRatio
                                                    if (startB - nh < 0f) { nh = startB; nw = nh * lockedRatio }
                                                    if (nh < minSpan) { nh = minSpan; nw = nh * lockedRatio }
                                                    nl = (startR - nw).coerceAtLeast(0f)
                                                    nt = (startB - nh).coerceAtLeast(0f)
                                                }
                                                left = nl; top = nt
                                            }
                                            CropDragMode.TR -> {
                                                var nr = (startR + dx).coerceIn(startL + minSpan, 1f)
                                                var nt = (startT + dy).coerceIn(0f, startB - minSpan)
                                                if (lockedRatio != null) {
                                                    var nw = nr - startL
                                                    var nh = nw / lockedRatio
                                                    if (startB - nh < 0f) { nh = startB; nw = nh * lockedRatio }
                                                    if (nh < minSpan) { nh = minSpan; nw = nh * lockedRatio }
                                                    nr = (startL + nw).coerceAtMost(1f)
                                                    nt = (startB - nh).coerceAtLeast(0f)
                                                }
                                                right = nr; top = nt
                                            }
                                            CropDragMode.BL -> {
                                                var nl = (startL + dx).coerceIn(0f, startR - minSpan)
                                                var nb = (startB + dy).coerceIn(startT + minSpan, 1f)
                                                if (lockedRatio != null) {
                                                    var nw = startR - nl
                                                    var nh = nw / lockedRatio
                                                    if (startT + nh > 1f) { nh = 1f - startT; nw = nh * lockedRatio }
                                                    if (nh < minSpan) { nh = minSpan; nw = nh * lockedRatio }
                                                    nl = (startR - nw).coerceAtLeast(0f)
                                                    nb = (startT + nh).coerceAtMost(1f)
                                                }
                                                left = nl; bottom = nb
                                            }
                                            CropDragMode.BR -> {
                                                var nr = (startR + dx).coerceIn(startL + minSpan, 1f)
                                                var nb = (startB + dy).coerceIn(startT + minSpan, 1f)
                                                if (lockedRatio != null) {
                                                    var nw = nr - startL
                                                    var nh = nw / lockedRatio
                                                    if (startT + nh > 1f) { nh = 1f - startT; nw = nh * lockedRatio }
                                                    if (nh < minSpan) { nh = minSpan; nw = nh * lockedRatio }
                                                    nr = (startL + nw).coerceAtMost(1f)
                                                    nb = (startT + nh).coerceAtMost(1f)
                                                }
                                                right = nr; bottom = nb
                                            }
                                            CropDragMode.NONE -> Unit
                                        }
                                        active.consume()
                                    }
                                }
                            }
                        }
                ) {
                    if (bmp != null && !bmp.isRecycled && stageSize.width > 0 && stageSize.height > 0) {
                        val imgBitmap = remember(bmp) { bmp.asImageBitmap() }
                        Image(
                            bitmap = imgBitmap,
                            contentDescription = "Crop preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 21.dp, vertical = 21.dp)
                        )

                        // Dim scrim + Rule-of-Thirds + Thick White Corner L-Brackets & Edge Bars
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cl = imgLeft + left * imgDrawW
                            val ct = imgTop + top * imgDrawH
                            val cr = imgLeft + right * imgDrawW
                            val cb = imgTop + bottom * imgDrawH
                            val cw = (cr - cl).coerceAtLeast(4f)
                            val ch = (cb - ct).coerceAtLeast(4f)

                            // Dimmed region outside the crop rect
                            val scrim = Color(0xAA000000)
                            if (selectedAspect.isCircle) {
                                val maskPath = Path().apply {
                                    fillType = PathFillType.EvenOdd
                                    addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                                    addOval(androidx.compose.ui.geometry.Rect(cl, ct, cr, cb))
                                }
                                drawPath(maskPath, scrim)
                                drawOval(
                                    color = Color.White,
                                    topLeft = Offset(cl, ct),
                                    size = Size(cw, ch),
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            } else {
                                drawRect(scrim, Offset(0f, 0f), Size(size.width, ct.coerceAtLeast(0f)))
                                drawRect(scrim, Offset(0f, cb), Size(size.width, (size.height - cb).coerceAtLeast(0f)))
                                drawRect(scrim, Offset(0f, ct), Size(cl.coerceAtLeast(0f), ch))
                                drawRect(scrim, Offset(cr, ct), Size((size.width - cr).coerceAtLeast(0f), ch))
                            }

                            // Rule of thirds 3x3 grid
                            val gridColor = Color(0x66FFFFFF)
                            for (i in 1..2) {
                                val gx = cl + cw * i / 3f
                                val gy = ct + ch * i / 3f
                                drawLine(gridColor, Offset(gx, ct), Offset(gx, cb), strokeWidth = 1.dp.toPx())
                                drawLine(gridColor, Offset(cl, gy), Offset(cr, gy), strokeWidth = 1.dp.toPx())
                            }

                            // Crisp white border
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(cl, ct),
                                size = Size(cw, ch),
                                style = Stroke(width = 1.8.dp.toPx())
                            )

                            // Thick white L-shaped corner brackets
                            val arm = min(26.dp.toPx(), min(cw, ch) * 0.34f)
                            val thick = 4.dp.toPx()
                            // TL
                            drawLine(Color.White, Offset(cl - 1f, ct), Offset(cl + arm, ct), strokeWidth = thick)
                            drawLine(Color.White, Offset(cl, ct - 1f), Offset(cl, ct + arm), strokeWidth = thick)
                            // TR
                            drawLine(Color.White, Offset(cr + 1f, ct), Offset(cr - arm, ct), strokeWidth = thick)
                            drawLine(Color.White, Offset(cr, ct - 1f), Offset(cr, ct + arm), strokeWidth = thick)
                            // BL
                            drawLine(Color.White, Offset(cl - 1f, cb), Offset(cl + arm, cb), strokeWidth = thick)
                            drawLine(Color.White, Offset(cl, cb + 1f), Offset(cl, cb - arm), strokeWidth = thick)
                            // BR
                            drawLine(Color.White, Offset(cr + 1f, cb), Offset(cr - arm, cb), strokeWidth = thick)
                            drawLine(Color.White, Offset(cr, cb + 1f), Offset(cr, cb - arm), strokeWidth = thick)

                            // Mid-edge pill handles
                            val edgeHalf = min(14.dp.toPx(), min(cw, ch) * 0.2f)
                            val mx = (cl + cr) * 0.5f
                            val my = (ct + cb) * 0.5f
                            drawLine(Color.White, Offset(mx - edgeHalf, ct), Offset(mx + edgeHalf, ct), strokeWidth = thick)
                            drawLine(Color.White, Offset(mx - edgeHalf, cb), Offset(mx + edgeHalf, cb), strokeWidth = thick)
                            drawLine(Color.White, Offset(cl, my - edgeHalf), Offset(cl, my + edgeHalf), strokeWidth = thick)
                            drawLine(Color.White, Offset(cr, my - edgeHalf), Offset(cr, my + edgeHalf), strokeWidth = thick)
                        }
                    } else {
                        CircularProgressIndicator(
                            color = StudioColors.Accent,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                // Bottom Aspect Ratio Selector Bar
                Surface(
                    color = Color(0xFF121622),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Drag corners or edges to crop • Drag inside to reposition",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CropAspectOption.entries.forEach { opt ->
                                val active = selectedAspect == opt
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) StudioColors.Accent else Color(0xFF1E2434))
                                        .border(1.dp, if (active) StudioColors.Accent else Color(0xFF2D3548), RoundedCornerShape(10.dp))
                                        .clickable { applyAspectLock(opt) }
                                        .padding(horizontal = 13.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = opt.label,
                                        color = if (active) Color.White else Color(0xFFE2E8F0),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Quick panel fallback for Image Crop (primary action opens full-screen ImageCropStudioDialog). */
@Composable
fun ImageCropControl(
    layer: ImageLayer,
    state: PosterStudioState,
    onOpenVisualCrop: () -> Unit = {}
) {
    Button(
        onClick = onOpenVisualCrop,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
    ) {
        Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Open Visual Crop Editor", fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
    if (layer.cropLeft > 0f || layer.cropTop > 0f || layer.cropRight > 0f || layer.cropBottom > 0f) {
        OutlinedButton(
            onClick = {
                state.updateLayer(layer.id) {
                    (it as ImageLayer).copy(cropLeft = 0f, cropTop = 0f, cropRight = 0f, cropBottom = 0f)
                }
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Reset Crop", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** F-46: Non-AI edge flood-fill Remove Background + Feather + Restore Original. */
@Composable
fun ImageRemoveBgControl(
    layer: ImageLayer,
    state: PosterStudioState,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var strength by remember { mutableFloatStateOf(26f) }
    var feather by remember { mutableFloatStateOf(8f) }
    var isWorking by remember { mutableStateOf(false) }

    Text(
        text = "Works best on photos with plain or solid backgrounds. For complex photos, try Drop Color.",
        color = StudioColors.TextSecondary,
        fontSize = 11.sp
    )

    StudioSliderRow(
        label = "Strength (Tolerance)",
        valueText = "${strength.roundToInt()}",
        value = strength,
        range = 5f..80f,
        onChange = { strength = it }
    )
    StudioSliderRow(
        label = "Edge Feather",
        valueText = "${feather.roundToInt()}",
        value = feather,
        range = 0f..30f,
        onChange = { feather = it }
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            enabled = !isWorking,
            onClick = {
                scope.launch {
                    isWorking = true
                    val res = withContext(Dispatchers.IO) {
                        val bmp = BitmapCache.resolveLayerBitmap(
                            context = context,
                            resName = layer.imageResName,
                            uriString = layer.customImageUri,
                            maxSize = 2200
                        ) ?: return@withContext null
                        ImageEffectsEngine.removeBackgroundFloodFill(context, bmp, strength, feather)
                    }
                    isWorking = false
                    if (res == null) {
                        onToast("Could not load photo")
                    } else {
                        if (res.success && res.fileUri != null) {
                            state.updateLayer(layer.id) {
                                val img = it as ImageLayer
                                img.copy(
                                    originalImageUri = img.originalImageUri ?: img.customImageUri,
                                    customImageUri = res.fileUri
                                )
                            }
                        }
                        onToast(res.message)
                    }
                }
            },
            shape = RoundedCornerShape(11.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
            modifier = Modifier
                .weight(1.2f)
                .height(42.dp)
        ) {
            if (isWorking) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Working...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Remove BG", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (layer.originalImageUri != null && layer.originalImageUri != layer.customImageUri) {
            OutlinedButton(
                enabled = !isWorking,
                onClick = {
                    state.updateLayer(layer.id) {
                        val img = it as ImageLayer
                        img.copy(customImageUri = img.originalImageUri)
                    }
                    onToast("Original photo restored")
                },
                shape = RoundedCornerShape(11.dp),
                modifier = Modifier
                    .weight(0.9f)
                    .height(42.dp)
            ) {
                Text("Restore", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** F-47: Full 7-parameter Image Adjust (Brightness, Contrast, Saturation, Warmth, Hue, Grayscale, Sepia) + Reset. */
@Composable
fun ImageAdjustControl(layer: ImageLayer, state: PosterStudioState) {
    StudioSliderRow(
        label = "Brightness",
        valueText = "${(layer.brightness * 100).roundToInt()}",
        value = layer.brightness,
        range = -0.5f..0.5f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(brightness = v) } }
    )
    StudioSliderRow(
        label = "Contrast",
        valueText = "${(layer.contrast * 100).roundToInt()}%",
        value = layer.contrast,
        range = 0.25f..2.2f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(contrast = v) } }
    )
    StudioSliderRow(
        label = "Saturation",
        valueText = "${(layer.saturation * 100).roundToInt()}%",
        value = layer.saturation,
        range = 0f..2.5f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(saturation = v) } }
    )
    StudioSliderRow(
        label = "Warmth",
        valueText = "${(layer.warmth * 100).roundToInt()}",
        value = layer.warmth,
        range = -0.5f..0.5f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(warmth = v) } }
    )
    StudioSliderRow(
        label = "Hue Shift",
        valueText = "${layer.hue.roundToInt()}°",
        value = layer.hue,
        range = -180f..180f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(hue = v) } }
    )
    StudioSliderRow(
        label = "Grayscale",
        valueText = "${(layer.grayscale * 100).roundToInt()}%",
        value = layer.grayscale,
        range = 0f..1f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(grayscale = v) } }
    )
    StudioSliderRow(
        label = "Sepia",
        valueText = "${(layer.sepia * 100).roundToInt()}%",
        value = layer.sepia,
        range = 0f..1f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(sepia = v) } }
    )
    OutlinedButton(
        onClick = {
            state.updateLayer(layer.id) {
                (it as ImageLayer).copy(
                    brightness = 0f,
                    contrast = 1f,
                    saturation = 1f,
                    warmth = 0f,
                    hue = 0f,
                    grayscale = 0f,
                    sepia = 0f
                )
            }
        },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Reset Adjustments", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** F-53: Color Tint + Strength slider. */
@Composable
fun ImageTintControl(layer: ImageLayer, state: PosterStudioState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("TINT COLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        if (layer.tintColor != null && layer.tintStrength > 0.01f) {
            Text(
                text = "Clear Tint",
                color = StudioColors.Danger,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        state.updateLayer(layer.id) { (it as ImageLayer).copy(tintColor = null, tintStrength = 0f) }
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
    StudioColorPaletteRow(
        selected = layer.tintColor,
        onSelect = { c ->
            state.updateLayer(layer.id) {
                val img = it as ImageLayer
                img.copy(
                    tintColor = c,
                    tintStrength = if (img.tintStrength < 0.05f) 0.45f else img.tintStrength
                )
            }
        }
    )
    StudioSliderRow(
        label = "Tint Strength",
        valueText = "${(layer.tintStrength * 100f).roundToInt()}%",
        value = layer.tintStrength,
        range = 0f..1f,
        onChange = { v ->
            state.updateLayer(layer.id, recordHistory = false) {
                val img = it as ImageLayer
                img.copy(
                    tintColor = img.tintColor ?: 0xFF2563EB,
                    tintStrength = v
                )
            }
        }
    )
}

/** F-54 / F-42: Reusable Blur control (Off / Gaussian / Motion / Radial Zoom / Spin) for Image, Shape & Group. */
@Composable
fun LayerBlurControl(
    blurKind: BlurKind,
    blurAmount: Float,
    blurAngle: Float,
    onUpdate: (BlurKind, Float, Float, Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BlurKind.entries.forEach { kind ->
            val active = blurKind == kind
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) StudioColors.Accent else StudioColors.Card)
                    .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(9.dp))
                    .clickable {
                        val nextAmt = if (kind == BlurKind.NONE) 0f else if (blurAmount < 5f) 32f else blurAmount
                        onUpdate(kind, nextAmt, blurAngle, true)
                    }
                    .padding(horizontal = 11.dp, vertical = 8.dp)
            ) {
                Text(kind.label, color = if (active) Color.White else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (blurKind != BlurKind.NONE) {
        StudioSliderRow(
            label = "Blur Amount",
            valueText = "${blurAmount.roundToInt()}%",
            value = blurAmount,
            range = 1f..100f,
            onChange = { v -> onUpdate(blurKind, v, blurAngle, false) }
        )
        if (blurKind == BlurKind.MOTION) {
            StudioSliderRow(
                label = "Motion Angle",
                valueText = "${blurAngle.roundToInt()}°",
                value = blurAngle,
                range = 0f..360f,
                onChange = { a -> onUpdate(blurKind, blurAmount, a, false) }
            )
        }
    }
}

/** F-49 / F-41: Reusable Unlimited Outlines + Dash Styles + Photo-Shape vs Box mode editor. */
@Composable
fun MultiOutlineEditor(
    outlines: List<ShapeOutline>,
    showOutlineMode: Boolean,
    outlineMode: ImageOutlineMode = ImageOutlineMode.AUTO,
    onUpdateOutlines: (List<ShapeOutline>, Boolean) -> Unit,
    onUpdateMode: (ImageOutlineMode) -> Unit = {}
) {
    var activeIdx by remember(outlines.size) { mutableIntStateOf(0) }

    if (showOutlineMode) {
        Text("OUTLINE MODE", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ImageOutlineMode.entries.forEach { m ->
                val active = outlineMode == m
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) StudioColors.AccentSoft else StudioColors.Card)
                        .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(9.dp))
                        .clickable { onUpdateMode(m) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(m.label, color = if (active) StudioColors.Accent else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        outlines.forEachIndexed { idx, o ->
            val sel = idx == activeIdx.coerceIn(0, outlines.lastIndex)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (sel) StudioColors.AccentSoft else StudioColors.Card)
                    .border(1.dp, if (sel) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(99.dp))
                    .clickable { activeIdx = idx }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color(o.color))
                        .border(1.dp, Color.White, CircleShape)
                )
                Text("Outline ${idx + 1}", color = if (sel) StudioColors.Accent else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(StudioColors.Accent)
                .clickable {
                    val palette = listOf(0xFFFFFFFFL, 0xFF000000L, 0xFFF59E0BL, 0xFF2563EBL, 0xFFE11D48L)
                    val next = outlines + ShapeOutline(color = palette[outlines.size % palette.size], width = 8f)
                    activeIdx = next.lastIndex
                    onUpdateOutlines(next, true)
                }
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text("+ Add Outline (${outlines.size})", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }

    if (outlines.isEmpty()) {
        Text(
            text = "Add stacked outlines (sticker border, dashed line, neon ring) around this layer.",
            color = StudioColors.TextSecondary,
            fontSize = 12.sp
        )
    } else {
        val idx = activeIdx.coerceIn(0, outlines.lastIndex)
        val cur = outlines[idx]
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("OUTLINE ${idx + 1}", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "Remove",
                color = StudioColors.Danger,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        val next = outlines.filterIndexed { i, _ -> i != idx }
                        activeIdx = (idx - 1).coerceAtLeast(0)
                        onUpdateOutlines(next, true)
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        StudioSliderRow(
            label = "Width",
            valueText = "${cur.width.roundToInt()} px",
            value = cur.width,
            range = 1f..60f,
            onChange = { w ->
                val next = outlines.mapIndexed { i, o -> if (i == idx) o.copy(width = w) else o }
                onUpdateOutlines(next, false)
            }
        )

        StudioColorPaletteRow(
            selected = cur.color,
            onSelect = { c ->
                val next = outlines.mapIndexed { i, o -> if (i == idx) o.copy(color = c) else o }
                onUpdateOutlines(next, true)
            }
        )

        Text("DASH STYLE", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlineDashStyle.entries.forEach { st ->
                val active = cur.style == st
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) StudioColors.Accent else StudioColors.Card)
                        .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(9.dp))
                        .clickable {
                            val next = outlines.mapIndexed { i, o -> if (i == idx) o.copy(style = st) else o }
                            onUpdateOutlines(next, true)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(st.label, color = if (active) Color.White else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (cur.style != OutlineDashStyle.SOLID) {
            StudioSliderRow(
                label = "Dash Gap",
                valueText = String.format(Locale.US, "%.1f×", cur.gap),
                value = cur.gap,
                range = 0.5f..8f,
                onChange = { g ->
                    val next = outlines.mapIndexed { i, o -> if (i == idx) o.copy(gap = g) else o }
                    onUpdateOutlines(next, false)
                }
            )
        }
    }
}

/** F-50: Repeat Image, SVG, or Text as Decorative Border Frame (auto-snaps to design edges + Edge Distance control). */
@Composable
fun RepeatBorderFrameControl(layer: PosterLayer, state: PosterStudioState) {
    val context = LocalContext.current
    val frame = when (layer) {
        is ImageLayer -> layer.repeatFrame
        is SvgLayer -> layer.repeatFrame
        is TextLayer -> layer.repeatFrame
        else -> return
    }
    val docW = state.document.width.toFloat().coerceAtLeast(100f)
    val docH = state.document.height.toFloat().coerceAtLeast(100f)
    val maxDist = (min(docW, docH) * 0.40f).coerceAtLeast(40f)

    fun updateFrame(
        recordHistory: Boolean = false,
        snapToCanvasEdges: Boolean = false,
        transform: (ImageRepeatFrame) -> ImageRepeatFrame
    ) {
        state.updateLayer(layer.id, recordHistory = recordHistory) { current ->
            when (current) {
                is ImageLayer -> {
                    val nextFrame = transform(current.repeatFrame)
                    if (snapToCanvasEdges && nextFrame.enabled) {
                        val d = nextFrame.edgeDistance.coerceIn(0f, maxDist)
                        current.copy(
                            x = d,
                            y = d,
                            width = (docW - d * 2f).coerceAtLeast(64f),
                            height = (docH - d * 2f).coerceAtLeast(64f),
                            rotation = 0f,
                            repeatFrame = nextFrame
                        )
                    } else {
                        current.copy(repeatFrame = nextFrame)
                    }
                }
                is SvgLayer -> {
                    val nextFrame = transform(current.repeatFrame)
                    if (snapToCanvasEdges && nextFrame.enabled) {
                        val d = nextFrame.edgeDistance.coerceIn(0f, maxDist)
                        current.copy(
                            x = d,
                            y = d,
                            width = (docW - d * 2f).coerceAtLeast(64f),
                            height = (docH - d * 2f).coerceAtLeast(64f),
                            rotation = 0f,
                            repeatFrame = nextFrame
                        )
                    } else {
                        current.copy(repeatFrame = nextFrame)
                    }
                }
                is TextLayer -> {
                    val rawNext = transform(current.repeatFrame)
                    val turningOn = !current.repeatFrame.enabled && rawNext.enabled
                    val turningOff = current.repeatFrame.enabled && !rawNext.enabled
                    val nextFrame = if (turningOn && rawNext.thickness == 90f) {
                        rawNext.copy(thickness = 64f, gap = if (rawNext.gap == 0f) 14f else rawNext.gap)
                    } else {
                        rawNext
                    }
                    when {
                        snapToCanvasEdges && nextFrame.enabled -> {
                            val d = nextFrame.edgeDistance.coerceIn(0f, maxDist)
                            current.copy(
                                x = d,
                                y = d,
                                width = (docW - d * 2f).coerceAtLeast(64f),
                                height = (docH - d * 2f).coerceAtLeast(64f),
                                rotation = 0f,
                                repeatFrame = nextFrame
                            )
                        }
                        turningOff -> {
                            TextEffectsRenderer.fitTextLayerBox(
                                context = context,
                                layer = current.copy(repeatFrame = nextFrame),
                                docWidth = docW,
                                docHeight = docH
                            )
                        }
                        else -> current.copy(repeatFrame = nextFrame)
                    }
                }
                else -> current
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(StudioColors.Card)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (layer is TextLayer) "Text Border Frame" else "Border Frame Mode",
            color = StudioColors.TextPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Switch(
            checked = frame.enabled,
            onCheckedChange = { on ->
                updateFrame(recordHistory = true, snapToCanvasEdges = on) { it.copy(enabled = on) }
            }
        )
    }

    if (frame.enabled) {
        if (layer is TextLayer) {
            Text(
                text = "Edit text, font, color, stroke, or shadow — the 4-sided border updates live.",
                color = StudioColors.TextMuted,
                fontSize = 11.sp
            )
        }
        StudioSliderRow(
            label = "Edge Distance",
            valueText = "${frame.edgeDistance.roundToInt()} px",
            value = frame.edgeDistance.coerceIn(0f, maxDist),
            range = 0f..maxDist,
            onChange = { d ->
                updateFrame(recordHistory = false, snapToCanvasEdges = true) { it.copy(edgeDistance = d) }
            }
        )
        StudioSliderRow(
            label = "Border Thickness",
            valueText = "${frame.thickness.roundToInt()} px",
            value = frame.thickness,
            range = 10f..260f,
            onChange = { v -> updateFrame { it.copy(thickness = v) } }
        )
        StudioSliderRow(
            label = "Tile Gap",
            valueText = "${frame.gap.roundToInt()} px",
            value = frame.gap,
            range = 0f..180f,
            onChange = { v -> updateFrame { it.copy(gap = v) } }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Flip Inside", color = StudioColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Switch(
                checked = frame.flipInside,
                onCheckedChange = { on -> updateFrame(recordHistory = true) { it.copy(flipInside = on) } }
            )
        }
        StudioSliderRow(
            label = "Outer Corner Radius",
            valueText = "${frame.cornerRadius.roundToInt()} px",
            value = frame.cornerRadius,
            range = 0f..180f,
            onChange = { v -> updateFrame { it.copy(cornerRadius = v) } }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Triple("TL", frame.roundTL, { f: ImageRepeatFrame -> f.copy(roundTL = !f.roundTL) }),
                Triple("TR", frame.roundTR, { f: ImageRepeatFrame -> f.copy(roundTR = !f.roundTR) }),
                Triple("BR", frame.roundBR, { f: ImageRepeatFrame -> f.copy(roundBR = !f.roundBR) }),
                Triple("BL", frame.roundBL, { f: ImageRepeatFrame -> f.copy(roundBL = !f.roundBL) })
            ).forEach { (lbl, active, toggle) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) StudioColors.Accent else StudioColors.Card)
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(9.dp))
                        .clickable { updateFrame(recordHistory = true, transform = toggle) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lbl, color = if (active) Color.White else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        OutlinedButton(
            onClick = { updateFrame(recordHistory = true, snapToCanvasEdges = true) { it } },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.CropFree, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Snap to Canvas Edges", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** F-51: Remove Color(s) — auto dominant color chips + custom color + per-rule tolerance & softness + Restore All. */
@Composable
fun LayerRemoveColorsControl(
    layer: PosterLayer,
    rules: List<ColorRemovalRule>,
    onUpdateRules: (List<ColorRemovalRule>, Boolean) -> Unit
) {
    val context = LocalContext.current
    var dominantColors by remember(layer.id) { mutableStateOf<List<Long>>(emptyList()) }
    var activeRuleIdx by remember(rules.size) { mutableIntStateOf(0) }
    var showPicker by remember { mutableStateOf(false) }

    LaunchedEffect(layer.id) {
        dominantColors = withContext(Dispatchers.IO) {
            val bmp = when (layer) {
                is ImageLayer -> BitmapCache.resolveLayerBitmap(context, layer.imageResName, layer.customImageUri, 256)
                else -> {
                    val tmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
                    val c = AndroidCanvas(tmp)
                    PosterRenderer.drawLayerThumbnail(context, c, layer, 128f)
                    tmp
                }
            }
            if (bmp != null) ImageEffectsEngine.extractDominantColors(bmp, 8) else emptyList()
        }
    }

    if (showPicker) {
        CustomColorPickerDialog(
            initialColor = 0xFFFFFFFFL,
            onDismiss = { showPicker = false },
            onConfirm = { picked ->
                showPicker = false
                val next = rules + ColorRemovalRule(color = picked)
                activeRuleIdx = next.lastIndex
                onUpdateRules(next, true)
            }
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("TAP COLOR TO REMOVE", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        if (rules.isNotEmpty()) {
            Text(
                text = "Restore All",
                color = StudioColors.Danger,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onUpdateRules(emptyList(), true) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(StudioColors.Accent)
                .clickable { showPicker = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Colorize, contentDescription = "Pick color to remove", tint = Color.White, modifier = Modifier.size(17.dp))
        }
        dominantColors.forEach { argb ->
            val alreadyRemoved = rules.any { it.color == argb }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (alreadyRemoved) 2.5.dp else 1.dp,
                        color = if (alreadyRemoved) StudioColors.Danger else StudioColors.Border,
                        shape = CircleShape
                    )
                    .clickable {
                        if (!alreadyRemoved) {
                            val next = rules + ColorRemovalRule(color = argb)
                            activeRuleIdx = next.lastIndex
                            onUpdateRules(next, true)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (alreadyRemoved) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
    }

    if (rules.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            rules.forEachIndexed { idx, rule ->
                val sel = idx == activeRuleIdx.coerceIn(0, rules.lastIndex)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (sel) StudioColors.AccentSoft else StudioColors.Card)
                        .border(1.dp, if (sel) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(99.dp))
                        .clickable { activeRuleIdx = idx }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(rule.color))
                            .border(1.dp, Color.White, CircleShape)
                    )
                    Text("Color ${idx + 1}", color = if (sel) StudioColors.Accent else StudioColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Undo remove",
                        tint = StudioColors.Danger,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable {
                                val next = rules.filterIndexed { i, _ -> i != idx }
                                activeRuleIdx = (idx - 1).coerceAtLeast(0)
                                onUpdateRules(next, true)
                            }
                    )
                }
            }
        }

        val idx = activeRuleIdx.coerceIn(0, rules.lastIndex)
        val cur = rules[idx]
        StudioSliderRow(
            label = "Tolerance",
            valueText = "${cur.tolerance.roundToInt()}",
            value = cur.tolerance,
            range = 1f..100f,
            onChange = { tol ->
                val next = rules.mapIndexed { i, r -> if (i == idx) r.copy(tolerance = tol) else r }
                onUpdateRules(next, false)
            }
        )
        StudioSliderRow(
            label = "Edge Softness",
            valueText = "${cur.softness.roundToInt()}",
            value = cur.softness,
            range = 0f..60f,
            onChange = { soft ->
                val next = rules.mapIndexed { i, r -> if (i == idx) r.copy(softness = soft) else r }
                onUpdateRules(next, false)
            }
        )
    }
}

/** F-52: Enhance Quality (Upscale 1x/2x/3x/4x cap 3600px, Sharpen, Denoise, Strong Deblur, Clean Edges, Restore Original). */
@Composable
fun ImageEnhanceControl(
    layer: ImageLayer,
    state: PosterStudioState,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var upscale by remember { mutableIntStateOf(2) }
    var sharpen by remember { mutableFloatStateOf(0.45f) }
    var denoise by remember { mutableFloatStateOf(0.2f) }
    var strongDeblur by remember { mutableStateOf(false) }
    var cleanEdges by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }

    Text("UPSCALE (CAP 3600 PX)", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(1 to "Off", 2 to "2× HD", 3 to "3×", 4 to "4× Max").forEach { (factor, lbl) ->
            val active = upscale == factor
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) StudioColors.Accent else StudioColors.Card)
                    .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(9.dp))
                    .clickable { upscale = factor }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(lbl, color = if (active) Color.White else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    StudioSliderRow(
        label = "Sharpen Detail",
        valueText = "${(sharpen * 100f).roundToInt()}%",
        value = sharpen,
        range = 0f..1f,
        onChange = { sharpen = it }
    )
    StudioSliderRow(
        label = "Noise Reduction",
        valueText = "${(denoise * 100f).roundToInt()}%",
        value = denoise,
        range = 0f..1f,
        onChange = { denoise = it }
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Strong Deblur", color = StudioColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Switch(checked = strongDeblur, onCheckedChange = { strongDeblur = it })
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Clean Cut-out Edges", color = StudioColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Switch(checked = cleanEdges, onCheckedChange = { cleanEdges = it })
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            enabled = !isWorking,
            onClick = {
                scope.launch {
                    isWorking = true
                    val res = withContext(Dispatchers.IO) {
                        val bmp = BitmapCache.resolveLayerBitmap(
                            context = context,
                            resName = layer.imageResName,
                            uriString = layer.customImageUri,
                            maxSize = 2400
                        ) ?: return@withContext null
                        ImageEffectsEngine.enhanceImageBitmap(
                            context = context,
                            sourceBmp = bmp,
                            upscaleFactor = upscale,
                            sharpenAmount = sharpen,
                            denoiseAmount = denoise,
                            strongDeblur = strongDeblur,
                            cleanCutoutEdges = cleanEdges
                        )
                    }
                    isWorking = false
                    if (res == null) {
                        onToast("Could not load photo")
                    } else {
                        if (res.success && res.fileUri != null) {
                            state.updateLayer(layer.id) {
                                val img = it as ImageLayer
                                img.copy(
                                    originalImageUri = img.originalImageUri ?: img.customImageUri,
                                    customImageUri = res.fileUri
                                )
                            }
                        }
                        onToast(res.message)
                    }
                }
            },
            shape = RoundedCornerShape(11.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
            modifier = Modifier
                .weight(1.2f)
                .height(42.dp)
        ) {
            if (isWorking) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Enhancing...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Rounded.HighQuality, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apply Enhance", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (layer.originalImageUri != null && layer.originalImageUri != layer.customImageUri) {
            OutlinedButton(
                enabled = !isWorking,
                onClick = {
                    state.updateLayer(layer.id) {
                        val img = it as ImageLayer
                        img.copy(customImageUri = img.originalImageUri)
                    }
                    onToast("Original photo restored")
                },
                shape = RoundedCornerShape(11.dp),
                modifier = Modifier
                    .weight(0.9f)
                    .height(42.dp)
            ) {
                Text("Restore", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** F-55: Image & Group Outer Shadow Controls. */
@Composable
fun ImageOrGroupShadowControl(
    enabled: Boolean,
    color: Long,
    opacity: Float,
    blur: Float,
    offsetX: Float,
    offsetY: Float,
    showOpacity: Boolean = true,
    onUpdate: (Boolean, Long, Float, Float, Float, Float, Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Drop Shadow / Glow", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Switch(
            checked = enabled,
            onCheckedChange = { on -> onUpdate(on, color, opacity, blur, offsetX, offsetY, true) }
        )
    }
    if (enabled) {
        StudioColorPaletteRow(
            selected = color,
            onSelect = { c -> onUpdate(enabled, c, opacity, blur, offsetX, offsetY, true) }
        )
        if (showOpacity) {
            StudioSliderRow(
                label = "Opacity",
                valueText = "${(opacity * 100f).roundToInt()}%",
                value = opacity,
                range = 0.05f..1f,
                onChange = { v -> onUpdate(enabled, color, v, blur, offsetX, offsetY, false) }
            )
        }
        StudioSliderRow(
            label = "Blur Radius",
            valueText = "${blur.roundToInt()} px",
            value = blur,
            range = 0f..80f,
            onChange = { v -> onUpdate(enabled, color, opacity, v, offsetX, offsetY, false) }
        )
        StudioSliderRow(
            label = "Offset X",
            valueText = "${offsetX.roundToInt()} px",
            value = offsetX,
            range = -80f..80f,
            onChange = { v -> onUpdate(enabled, color, opacity, blur, v, offsetY, false) }
        )
        StudioSliderRow(
            label = "Offset Y",
            valueText = "${offsetY.roundToInt()} px",
            value = offsetY,
            range = -80f..80f,
            onChange = { v -> onUpdate(enabled, color, opacity, blur, offsetX, v, false) }
        )
    }
}
