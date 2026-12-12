package com.formastudio.poster.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.engine.BitmapCache
import com.formastudio.poster.engine.ImageEffectsEngine
import com.formastudio.poster.engine.PosterRenderer
import com.formastudio.poster.model.*
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.StudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

/** F-45: Crop Left / Top / Right / Bottom (0..45%) + Reset. */
@Composable
fun ImageCropControl(layer: ImageLayer, state: PosterStudioState) {
    StudioSliderRow(
        label = "Crop Left",
        valueText = "${(layer.cropLeft * 100f).roundToInt()}%",
        value = layer.cropLeft,
        range = 0f..0.45f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(cropLeft = v) } }
    )
    StudioSliderRow(
        label = "Crop Top",
        valueText = "${(layer.cropTop * 100f).roundToInt()}%",
        value = layer.cropTop,
        range = 0f..0.45f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(cropTop = v) } }
    )
    StudioSliderRow(
        label = "Crop Right",
        valueText = "${(layer.cropRight * 100f).roundToInt()}%",
        value = layer.cropRight,
        range = 0f..0.45f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(cropRight = v) } }
    )
    StudioSliderRow(
        label = "Crop Bottom",
        valueText = "${(layer.cropBottom * 100f).roundToInt()}%",
        value = layer.cropBottom,
        range = 0f..0.45f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(cropBottom = v) } }
    )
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
        text = "Plain / solid background wali photos ke liye best kaam karta hai. Complex photos par Remove Color try karo.",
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
                        onToast("Photo load nahi ho saki")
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

/** F-50: Repeat Image as Decorative Border Frame. */
@Composable
fun ImageRepeatFrameControl(layer: ImageLayer, state: PosterStudioState) {
    val frame = layer.repeatFrame
    fun updateFrame(recordHistory: Boolean = false, transform: (ImageRepeatFrame) -> ImageRepeatFrame) {
        state.updateLayer(layer.id, recordHistory = recordHistory) {
            val img = it as ImageLayer
            img.copy(repeatFrame = transform(img.repeatFrame))
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text("Repeat as Border Frame", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("Tiles image along all 4 edges with mitred corners", color = StudioColors.TextSecondary, fontSize = 11.sp)
        }
        Switch(
            checked = frame.enabled,
            onCheckedChange = { on -> updateFrame(recordHistory = true) { it.copy(enabled = on) } }
        )
    }

    if (frame.enabled) {
        StudioSliderRow(
            label = "Frame Thickness",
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
                    val c = Canvas(tmp)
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
                        onToast("Photo load nahi ho saki")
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
