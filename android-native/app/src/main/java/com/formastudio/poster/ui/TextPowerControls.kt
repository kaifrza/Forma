package com.formastudio.poster.ui

import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.data.PosterTemplates
import com.formastudio.poster.engine.PaintShaderFactory
import com.formastudio.poster.model.*
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.StudioColors
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Reusable Fill Editor supporting Solid, Multi-stop Gradient (Linear/Radial/Conic, up to 10 stops),
 * Texture Image (Gallery or Studio Stock), and 6 Procedural Patterns.
 */
@Composable
fun FillSpecEditor(
    spec: FillSpec,
    allowTexture: Boolean = true,
    onPickTextureFromGallery: (() -> Unit)? = null,
    onChange: (FillSpec) -> Unit
) {
    val modes = if (allowTexture) {
        listOf(FillMode.SOLID, FillMode.GRADIENT, FillMode.TEXTURE, FillMode.PATTERN)
    } else {
        listOf(FillMode.SOLID, FillMode.GRADIENT, FillMode.PATTERN)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(StudioColors.Card)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        modes.forEach { m ->
            val active = spec.mode == m
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) StudioColors.Accent else Color.Transparent)
                    .clickable { onChange(spec.copy(mode = m)) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = m.label,
                    color = if (active) Color.White else StudioColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    when (spec.mode) {
        FillMode.SOLID -> {
            StudioColorPaletteRow(
                selected = spec.solidColor,
                onSelect = { c -> onChange(spec.copy(mode = FillMode.SOLID, solidColor = c)) }
            )
        }
        FillMode.GRADIENT -> {
            Text(
                text = "GRADIENT PRESETS (${PosterTemplates.gradientPresets.size})",
                color = StudioColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PosterTemplates.gradientPresets.forEach { preset ->
                    val presetStops = buildList {
                        add(GradientStop(preset.start, 0f))
                        if (preset.mid != null) add(GradientStop(preset.mid, 0.5f))
                        add(GradientStop(preset.end, 1f))
                    }
                    val swatchColors = presetStops.map { Color(it.color) }
                    val swatchBrush = if (preset.type == GradientType.RADIAL) {
                        Brush.radialGradient(swatchColors)
                    } else {
                        Brush.linearGradient(swatchColors)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .width(58.dp)
                            .clickable {
                                onChange(
                                    spec.copy(
                                        mode = FillMode.GRADIENT,
                                        gradientType = preset.type,
                                        gradientAngle = preset.angle,
                                        gradientStops = presetStops
                                    )
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 56.dp, height = 34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(swatchBrush)
                                .border(1.dp, StudioColors.Border, RoundedCornerShape(9.dp))
                        )
                        Text(
                            text = preset.name,
                            color = StudioColors.TextSecondary,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            MultiStopGradientEditor(
                gradientType = spec.gradientType,
                angle = spec.gradientAngle,
                stops = spec.gradientStops,
                onChange = { nextType, nextAngle, nextStops ->
                    onChange(
                        spec.copy(
                            mode = FillMode.GRADIENT,
                            gradientType = nextType,
                            gradientAngle = nextAngle,
                            gradientStops = nextStops
                        )
                    )
                }
            )
        }
        FillMode.TEXTURE -> {
            if (onPickTextureFromGallery != null) {
                OutlinedButton(
                    onClick = onPickTextureFromGallery,
                    shape = RoundedCornerShape(11.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick Texture Image from Gallery", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Text("STUDIO TEXTURES", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PosterTemplates.stockPhotos.forEach { item ->
                    val active = spec.textureUri == null && spec.textureResName == item.resName
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) StudioColors.Accent else StudioColors.Card)
                            .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(10.dp))
                            .clickable {
                                onChange(spec.copy(mode = FillMode.TEXTURE, textureResName = item.resName, textureUri = null))
                            }
                            .padding(horizontal = 11.dp, vertical = 8.dp)
                    ) {
                        Text(item.title, color = if (active) Color.White else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            StudioSliderRow(
                label = "Texture Scale",
                valueText = "${(spec.textureScale * 100f).roundToInt()}%",
                value = spec.textureScale,
                range = 0.25f..3.0f,
                onChange = { v -> onChange(spec.copy(textureScale = v)) }
            )
        }
        FillMode.PATTERN -> {
            PatternControlsEditor(
                kind = spec.patternKind,
                color1 = spec.patternColor1,
                color2 = spec.patternColor2,
                scale = spec.patternScale,
                onChange = { k, c1, c2, sc ->
                    onChange(
                        spec.copy(
                            mode = FillMode.PATTERN,
                            patternKind = k,
                            patternColor1 = c1,
                            patternColor2 = c2,
                            patternScale = sc
                        )
                    )
                }
            )
        }
    }
}

@Composable
fun MultiStopGradientEditor(
    gradientType: GradientType,
    angle: Float,
    stops: List<GradientStop>,
    onChange: (GradientType, Float, List<GradientStop>) -> Unit
) {
    val safeStops = remember(stops) {
        if (stops.size >= 2) stops else listOf(GradientStop(0xFFFDE047, 0f), GradientStop(0xFFEA580C, 1f))
    }
    var selectedIdx by remember(safeStops.size) { mutableIntStateOf(0) }
    val clampedIdx = selectedIdx.coerceIn(0, safeStops.lastIndex)
    val currentStop = safeStops[clampedIdx]

    // Type selector: Linear / Radial / Conic
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        GradientType.entries.forEach { gt ->
            val active = gradientType == gt
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) StudioColors.AccentSoft else StudioColors.Card)
                    .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(9.dp))
                    .clickable { onChange(gt, angle, safeStops) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = gt.label,
                    color = if (active) StudioColors.Accent else StudioColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    // Live gradient preview bar
    val sortedColors = remember(safeStops) {
        safeStops.sortedBy { it.position }.map { Color(it.color) }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(Brush.horizontalGradient(sortedColors))
            .border(1.dp, StudioColors.Border, RoundedCornerShape(99.dp))
    )

    // Color stops chips (up to 10 stops)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        safeStops.forEachIndexed { idx, stop ->
            val isSel = idx == clampedIdx
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (isSel) StudioColors.AccentSoft else StudioColors.Card)
                    .border(1.dp, if (isSel) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(99.dp))
                    .clickable { selectedIdx = idx }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(stop.color))
                        .border(1.dp, Color.White, CircleShape)
                )
                Text(
                    text = "${(stop.position * 100f).roundToInt()}%",
                    color = if (isSel) StudioColors.Accent else StudioColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (safeStops.size < 10) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(StudioColors.Accent)
                    .clickable {
                        val nextPos = ((safeStops.size - 1).toFloat() / safeStops.size.toFloat()).coerceIn(0.1f, 0.9f)
                        val added = safeStops + GradientStop(0xFF38BDF8, nextPos)
                        selectedIdx = added.lastIndex
                        onChange(gradientType, angle, added)
                    }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text("+ Stop (${safeStops.size}/10)", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (safeStops.size > 2) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(StudioColors.Card)
                    .border(1.dp, StudioColors.Danger.copy(alpha = 0.6f), RoundedCornerShape(99.dp))
                    .clickable {
                        val removed = safeStops.filterIndexed { i, _ -> i != clampedIdx }
                        selectedIdx = (clampedIdx - 1).coerceAtLeast(0)
                        onChange(gradientType, angle, removed)
                    }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text("Remove", color = StudioColors.Danger, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    Text("STOP #${clampedIdx + 1} COLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    StudioColorPaletteRow(
        selected = currentStop.color,
        onSelect = { c ->
            val updated = safeStops.mapIndexed { i, s -> if (i == clampedIdx) s.copy(color = c) else s }
            onChange(gradientType, angle, updated)
        }
    )

    StudioSliderRow(
        label = "Stop #${clampedIdx + 1} Position",
        valueText = "${(currentStop.position * 100f).roundToInt()}%",
        value = currentStop.position,
        range = 0f..1f,
        onChange = { p ->
            val updated = safeStops.mapIndexed { i, s -> if (i == clampedIdx) s.copy(position = p) else s }
            onChange(gradientType, angle, updated)
        }
    )

    if (gradientType != GradientType.RADIAL) {
        StudioSliderRow(
            label = "Gradient Angle",
            valueText = "${angle.roundToInt()}°",
            value = angle,
            range = 0f..360f,
            onChange = { a -> onChange(gradientType, a, safeStops) }
        )
    }
}

@Composable
fun PatternControlsEditor(
    kind: PatternKind,
    color1: Long,
    color2: Long,
    scale: Float,
    onChange: (PatternKind, Long, Long, Float) -> Unit
) {
    Text(
        text = "READY-MADE PATTERNS (${PosterTemplates.patternPresets.size})",
        color = StudioColors.TextMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PosterTemplates.patternPresets.forEach { preset ->
            val active = kind == preset.kind && color1 == preset.color1 && color2 == preset.color2
            val previewBmp = remember(preset.kind, preset.color1, preset.color2) {
                PaintShaderFactory.getPatternTileBitmap(preset.kind, preset.color1, preset.color2, 72)?.asImageBitmap()
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .width(66.dp)
                    .clickable {
                        onChange(preset.kind, preset.color1, preset.color2, preset.scale)
                    }
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(preset.color2))
                        .border(
                            width = if (active) 2.dp else 1.dp,
                            color = if (active) StudioColors.Accent else StudioColors.Border,
                            shape = RoundedCornerShape(10.dp)
                        )
                ) {
                    if (previewBmp != null) {
                        Image(
                            bitmap = previewBmp,
                            contentDescription = preset.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Text(
                    text = preset.name,
                    color = if (active) StudioColors.Accent else StudioColors.TextSecondary,
                    fontSize = 9.5.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    Text(
        text = "PATTERN STYLE (${PatternKind.entries.size})",
        color = StudioColors.TextMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PatternKind.entries.forEach { pk ->
            val active = kind == pk
            val tileBmp = remember(pk, color1, color2) {
                PaintShaderFactory.getPatternTileBitmap(pk, color1, color2, 64)?.asImageBitmap()
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (active) StudioColors.Accent else StudioColors.Card)
                    .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(11.dp))
                    .clickable { onChange(pk, color1, color2, scale) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                val isTransparentTileBg = ((color2 ushr 24) and 0xFFL) == 0L
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isTransparentTileBg) Color(0xFF0E1422) else Color(color2))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(7.dp))
                ) {
                    if (tileBmp != null) {
                        Image(
                            bitmap = tileBmp,
                            contentDescription = pk.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Text(
                    text = pk.label,
                    color = if (active) Color.White else StudioColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }

    Text("PATTERN COLOR 1 (JAALI)", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    StudioColorPaletteRow(selected = color1, onSelect = { c -> onChange(kind, c, color2, scale) })

    val isTransparentBg = ((color2 ushr 24) and 0xFFL) == 0L
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("PATTERN BACKGROUND", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (isTransparentBg) StudioColors.Accent else StudioColors.Card)
                .border(1.dp, if (isTransparentBg) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(8.dp))
                .clickable {
                    val nextC2 = if (isTransparentBg) 0xFF0F172A else 0x00000000L
                    onChange(kind, color1, nextC2, scale)
                }
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (isTransparentBg) "Jaali: Transparent BG ✓" else "Make Transparent (Jaali)",
                color = if (isTransparentBg) Color.White else StudioColors.TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
    if (!isTransparentBg) {
        StudioColorPaletteRow(selected = color2, onSelect = { c -> onChange(kind, color1, c, scale) })
    }

    StudioSliderRow(
        label = "Pattern Scale",
        valueText = "${(scale * 100f).roundToInt()}%",
        value = scale,
        range = 0.35f..2.6f,
        onChange = { s -> onChange(kind, color1, color2, s) }
    )
}

@Composable
fun TextStyleAndAlignControl(layer: TextLayer, state: PosterStudioState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(
            TextAlignOption.LEFT to Icons.Rounded.FormatAlignLeft,
            TextAlignOption.CENTER to Icons.Rounded.FormatAlignCenter,
            TextAlignOption.RIGHT to Icons.Rounded.FormatAlignRight,
            TextAlignOption.JUSTIFY to Icons.Rounded.FormatAlignJustify
        ).forEach { (alignOpt, icon) ->
            val active = layer.alignment == alignOpt
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) StudioColors.Accent else StudioColors.Card)
                    .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(10.dp))
                    .clickable { state.updateLayer(layer.id) { (it as TextLayer).copy(alignment = alignOpt) } },
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = alignOpt.label, tint = if (active) Color.White else StudioColors.TextPrimary, modifier = Modifier.size(19.dp))
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StyleChip("B", layer.bold) { state.updateLayer(layer.id) { (it as TextLayer).copy(bold = !it.bold) } }
        StyleChip("I", layer.italic) { state.updateLayer(layer.id) { (it as TextLayer).copy(italic = !it.italic) } }
        StyleChip("U", layer.underline) { state.updateLayer(layer.id) { (it as TextLayer).copy(underline = !it.underline) } }
        StyleChip("S̶", layer.strikethrough) { state.updateLayer(layer.id) { (it as TextLayer).copy(strikethrough = !it.strikethrough) } }
        StyleChip("CAPS", layer.uppercase) { state.updateLayer(layer.id) { (it as TextLayer).copy(uppercase = !it.uppercase) } }
        StyleChip("RTL", layer.isRtl) { state.updateLayer(layer.id) { (it as TextLayer).copy(isRtl = !it.isRtl) } }
    }

    StudioSliderRow(
        label = "Wrap Width (0 = Auto)",
        valueText = if (layer.wrapWidth < 20f) "Auto" else "${layer.wrapWidth.roundToInt()} px",
        value = layer.wrapWidth,
        range = 0f..2000f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(wrapWidth = if (v < 24f) 0f else v) } }
    )
}

@Composable
fun TextCurveControl(layer: TextLayer, state: PosterStudioState) {
    StudioSliderRow(
        label = "Curve Arc",
        valueText = "${layer.curveAmount.roundToInt()}%",
        value = layer.curveAmount,
        range = -100f..100f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(curveAmount = v) } }
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(-60f to "Smile", -25f to "Dip", 0f to "Straight", 25f to "Arch", 60f to "Rainbow").forEach { (deg, lbl) ->
            val active = layer.curveAmount.roundToInt() == deg.toInt()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) StudioColors.Accent else StudioColors.Card)
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(9.dp))
                    .clickable { state.updateLayer(layer.id) { (it as TextLayer).copy(curveAmount = deg) } }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(lbl, color = if (active) Color.White else StudioColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

@Composable
fun TextBordersControl(layer: TextLayer, state: PosterStudioState) {
    val borders = layer.resolvedBorders()
    var activeBorderIdx by remember(borders.size) { mutableIntStateOf(0) }

    fun saveBorders(next: List<TextBorder>, recordHistory: Boolean = true) {
        val first = next.firstOrNull()
        state.updateLayer(layer.id, recordHistory = recordHistory) {
            (it as TextLayer).copy(
                borders = next,
                strokeWidth = first?.width ?: 0f,
                strokeColor = first?.color ?: 0xFF000000
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        borders.forEachIndexed { idx, b ->
            val active = idx == activeBorderIdx.coerceIn(0, borders.lastIndex)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (active) StudioColors.AccentSoft else StudioColors.Card)
                    .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(99.dp))
                    .clickable { activeBorderIdx = idx }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color(b.color))
                        .border(1.dp, Color.White, CircleShape)
                )
                Text("Border ${idx + 1}", color = if (active) StudioColors.Accent else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(StudioColors.Accent)
                .clickable {
                    val palette = listOf(0xFF000000L, 0xFFFFFFFFL, 0xFFF59E0BL, 0xFF2563EBL, 0xFFE11D48L)
                    val newColor = palette[borders.size % palette.size]
                    val next = borders + TextBorder(color = newColor, width = 8f)
                    activeBorderIdx = next.lastIndex
                    saveBorders(next, recordHistory = true)
                }
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text("+ Add Border (${borders.size})", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }

    if (borders.isEmpty()) {
        Text(
            text = "Add outward stacked borders (Border 1, 2, 3...) for bold poster typography.",
            color = StudioColors.TextSecondary,
            fontSize = 12.sp
        )
    } else {
        val idx = activeBorderIdx.coerceIn(0, borders.lastIndex)
        val cur = borders[idx]

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("BORDER ${idx + 1} SETTINGS", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "Remove",
                color = StudioColors.Danger,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        val next = borders.filterIndexed { i, _ -> i != idx }
                        activeBorderIdx = (idx - 1).coerceAtLeast(0)
                        saveBorders(next, recordHistory = true)
                    }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }

        StudioSliderRow(
            label = "Border Width",
            valueText = "${cur.width.roundToInt()} px",
            value = cur.width,
            range = 1f..60f,
            onChange = { w ->
                val next = borders.mapIndexed { i, b -> if (i == idx) b.copy(width = w) else b }
                saveBorders(next, recordHistory = false)
            }
        )

        StudioColorPaletteRow(
            selected = cur.color,
            onSelect = { c ->
                val next = borders.mapIndexed { i, b -> if (i == idx) b.copy(color = c) else b }
                saveBorders(next, recordHistory = true)
            }
        )
    }
}

@Composable
fun TextBoxControl(
    layer: TextLayer,
    state: PosterStudioState,
    onPickBoxTexture: () -> Unit
) {
    val active = layer.isBoxActive()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Box Behind Text", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Switch(
            checked = active,
            onCheckedChange = { on ->
                state.updateLayer(layer.id) {
                    val t = it as TextLayer
                    t.copy(
                        boxEnabled = on,
                        badgeBgColor = if (on) t.resolvedBoxFill().solidColor else null
                    )
                }
            }
        )
    }

    if (active) {
        FillSpecEditor(
            spec = layer.resolvedBoxFill(),
            allowTexture = true,
            onPickTextureFromGallery = onPickBoxTexture,
            onChange = { nextSpec ->
                state.updateLayer(layer.id) {
                    (it as TextLayer).copy(
                        boxEnabled = true,
                        boxFill = nextSpec,
                        badgeBgColor = nextSpec.solidColor
                    )
                }
            }
        )
        StudioSliderRow(
            label = "Box Opacity",
            valueText = "${(layer.boxOpacity * 100f).roundToInt()}%",
            value = layer.boxOpacity,
            range = 0.05f..1f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(boxOpacity = v) } }
        )
        StudioSliderRow(
            label = "Padding",
            valueText = "${layer.badgePadding.roundToInt()} px",
            value = layer.badgePadding,
            range = 0f..200f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(badgePadding = v) } }
        )
        StudioSliderRow(
            label = "Corner Radius",
            valueText = "${layer.badgeCornerRadius.roundToInt()} px",
            value = layer.badgeCornerRadius,
            range = 0f..200f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(badgeCornerRadius = v) } }
        )
    }
}

@Composable
fun TextShadowAndInnerControl(layer: TextLayer, state: PosterStudioState) {
    var innerTab by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioColors.Card)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        listOf(false to "Outer Shadow / Glow", true to "Inner Shadow").forEach { (isInner, lbl) ->
            val sel = innerTab == isInner
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (sel) StudioColors.Accent else Color.Transparent)
                    .clickable { innerTab = isInner }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(lbl, color = if (sel) Color.White else StudioColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (!innerTab) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enable Outer Shadow / Glow", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Switch(
                checked = layer.shadowEnabled,
                onCheckedChange = { on -> state.updateLayer(layer.id) { (it as TextLayer).copy(shadowEnabled = on) } }
            )
        }
        if (layer.shadowEnabled) {
            StudioColorPaletteRow(
                selected = layer.shadowColor,
                onSelect = { c -> state.updateLayer(layer.id) { (it as TextLayer).copy(shadowColor = c) } }
            )
            StudioSliderRow(
                label = "Opacity",
                valueText = "${(layer.shadowOpacity * 100f).roundToInt()}%",
                value = layer.shadowOpacity,
                range = 0.05f..1f,
                onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(shadowOpacity = v) } }
            )
            StudioSliderRow(
                label = "Blur / Glow Radius",
                valueText = "${layer.shadowBlur.roundToInt()} px",
                value = layer.shadowBlur,
                range = 0f..80f,
                onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(shadowBlur = v) } }
            )
            StudioSliderRow(
                label = "Offset X",
                valueText = "${layer.shadowOffsetX.roundToInt()} px",
                value = layer.shadowOffsetX,
                range = -80f..80f,
                onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(shadowOffsetX = v) } }
            )
            StudioSliderRow(
                label = "Offset Y",
                valueText = "${layer.shadowOffsetY.roundToInt()} px",
                value = layer.shadowOffsetY,
                range = -80f..80f,
                onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(shadowOffsetY = v) } }
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enable Inner Shadow", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Switch(
                checked = layer.innerShadowEnabled,
                onCheckedChange = { on -> state.updateLayer(layer.id) { (it as TextLayer).copy(innerShadowEnabled = on) } }
            )
        }
        if (layer.innerShadowEnabled) {
            StudioColorPaletteRow(
                selected = layer.innerShadowColor,
                onSelect = { c -> state.updateLayer(layer.id) { (it as TextLayer).copy(innerShadowColor = c) } }
            )
            StudioSliderRow(
                label = "Opacity",
                valueText = "${(layer.innerShadowOpacity * 100f).roundToInt()}%",
                value = layer.innerShadowOpacity,
                range = 0.05f..1f,
                onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(innerShadowOpacity = v) } }
            )
            StudioSliderRow(
                label = "Blur",
                valueText = "${layer.innerShadowBlur.roundToInt()} px",
                value = layer.innerShadowBlur,
                range = 0f..48f,
                onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(innerShadowBlur = v) } }
            )
            StudioSliderRow(
                label = "Offset X",
                valueText = "${layer.innerShadowOffsetX.roundToInt()} px",
                value = layer.innerShadowOffsetX,
                range = -40f..40f,
                onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(innerShadowOffsetX = v) } }
            )
            StudioSliderRow(
                label = "Offset Y",
                valueText = "${layer.innerShadowOffsetY.roundToInt()} px",
                value = layer.innerShadowOffsetY,
                range = -40f..40f,
                onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(innerShadowOffsetY = v) } }
            )
        }
    }
}

@Composable
fun TextExtrudeControl(layer: TextLayer, state: PosterStudioState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("3D Extrude Depth", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Switch(
            checked = layer.extrudeEnabled,
            onCheckedChange = { on -> state.updateLayer(layer.id) { (it as TextLayer).copy(extrudeEnabled = on) } }
        )
    }

    if (layer.extrudeEnabled) {
        StudioSliderRow(
            label = "Depth",
            valueText = "${layer.extrudeDepth} px",
            value = layer.extrudeDepth.toFloat(),
            range = 1f..120f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(extrudeDepth = v.roundToInt()) } }
        )
        StudioSliderRow(
            label = "Direction Angle",
            valueText = "${layer.extrudeAngle.roundToInt()}°",
            value = layer.extrudeAngle,
            range = 0f..360f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(extrudeAngle = v) } }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ExtrudeColorMode.entries.forEach { m ->
                val active = layer.extrudeColorMode == m
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) StudioColors.Accent else StudioColors.Card)
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(9.dp))
                        .clickable { state.updateLayer(layer.id) { (it as TextLayer).copy(extrudeColorMode = m) } }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(m.label, color = if (active) Color.White else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (layer.extrudeColorMode != ExtrudeColorMode.GRADIENT) {
            StudioSliderRow(
                label = "Darken %",
                valueText = "${layer.extrudeDarken.roundToInt()}%",
                value = layer.extrudeDarken,
                range = 0f..95f,
                onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(extrudeDarken = v) } }
            )
        }
        if (layer.extrudeColorMode == ExtrudeColorMode.SOLID || layer.extrudeColorMode == ExtrudeColorMode.GRADIENT) {
            Text("EXTRUDE COLOR 1", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            StudioColorPaletteRow(
                selected = layer.extrudeColor1,
                onSelect = { c -> state.updateLayer(layer.id) { (it as TextLayer).copy(extrudeColor1 = c) } }
            )
        }
        if (layer.extrudeColorMode == ExtrudeColorMode.GRADIENT) {
            Text("EXTRUDE COLOR 2", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            StudioColorPaletteRow(
                selected = layer.extrudeColor2,
                onSelect = { c -> state.updateLayer(layer.id) { (it as TextLayer).copy(extrudeColor2 = c) } }
            )
        }
    }
}

@Composable
fun TextEmbossControl(layer: TextLayer, state: PosterStudioState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Emboss / Bevel", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Switch(
            checked = layer.embossEnabled,
            onCheckedChange = { on -> state.updateLayer(layer.id) { (it as TextLayer).copy(embossEnabled = on) } }
        )
    }

    if (layer.embossEnabled) {
        StudioSliderRow(
            label = "Intensity",
            valueText = "${(layer.embossIntensity * 100f).roundToInt()}%",
            value = layer.embossIntensity,
            range = 0.05f..1f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(embossIntensity = v) } }
        )
        StudioSliderRow(
            label = "Bevel Depth",
            valueText = "${layer.embossBevel.roundToInt()} px",
            value = layer.embossBevel,
            range = 1f..20f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(embossBevel = v) } }
        )
        StudioSliderRow(
            label = "Hardness",
            valueText = "${(layer.embossHardness * 100f).roundToInt()}%",
            value = layer.embossHardness,
            range = 0f..1f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(embossHardness = v) } }
        )
        StudioSliderRow(
            label = "Light Angle",
            valueText = "${layer.embossLightAngle.roundToInt()}°",
            value = layer.embossLightAngle,
            range = 0f..360f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(embossLightAngle = v) } }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Include Outline", color = StudioColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Switch(
                checked = layer.embossIncludeOutline,
                onCheckedChange = { on -> state.updateLayer(layer.id) { (it as TextLayer).copy(embossIncludeOutline = on) } }
            )
        }
    }
}

@Composable
fun TextReflectAndFadeControl(layer: TextLayer, state: PosterStudioState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Reflection", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Switch(
            checked = layer.reflectionEnabled,
            onCheckedChange = { on -> state.updateLayer(layer.id) { (it as TextLayer).copy(reflectionEnabled = on) } }
        )
    }
    if (layer.reflectionEnabled) {
        StudioSliderRow(
            label = "Gap",
            valueText = "${layer.reflectionGap.roundToInt()} px",
            value = layer.reflectionGap,
            range = -40f..120f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(reflectionGap = v) } }
        )
        StudioSliderRow(
            label = "Length",
            valueText = "${(layer.reflectionLength * 100f).roundToInt()}%",
            value = layer.reflectionLength,
            range = 0.1f..1f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(reflectionLength = v) } }
        )
        StudioSliderRow(
            label = "Strength",
            valueText = "${(layer.reflectionStrength * 100f).roundToInt()}%",
            value = layer.reflectionStrength,
            range = 0.05f..1f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(reflectionStrength = v) } }
        )
    }

    HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.6f))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Fade Mask (Top → Bottom)", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Switch(
            checked = layer.fadeEnabled,
            onCheckedChange = { on -> state.updateLayer(layer.id) { (it as TextLayer).copy(fadeEnabled = on) } }
        )
    }
    if (layer.fadeEnabled) {
        StudioSliderRow(
            label = "Fade Start",
            valueText = "${(layer.fadeFrom * 100f).roundToInt()}%",
            value = layer.fadeFrom,
            range = 0f..0.95f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(fadeFrom = v) } }
        )
        StudioSliderRow(
            label = "Fade End",
            valueText = "${(layer.fadeTo * 100f).roundToInt()}%",
            value = layer.fadeTo,
            range = 0.05f..1f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(fadeTo = v) } }
        )
    }
}

@Composable
fun UniversalTilt3DControl(layer: PosterLayer, state: PosterStudioState) {
    StudioSliderRow(
        label = "Tilt X (Vertical Perspective)",
        valueText = "${layer.rotX.roundToInt()}°",
        value = layer.rotX,
        range = -75f..75f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { it.copyTransform(rotX = v) } }
    )
    StudioSliderRow(
        label = "Tilt Y (Horizontal Perspective)",
        valueText = "${layer.rotY.roundToInt()}°",
        value = layer.rotY,
        range = -75f..75f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { it.copyTransform(rotY = v) } }
    )
    OutlinedButton(
        onClick = { state.updateLayer(layer.id) { it.copyTransform(rotX = 0f, rotY = 0f) } },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Reset 3D Tilt", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun UniversalBlendControl(layer: PosterLayer, state: PosterStudioState) {
    StudioSliderRow(
        label = "Opacity",
        valueText = "${(layer.opacity * 100f).roundToInt()}%",
        value = layer.opacity,
        range = 0f..1f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { it.copyTransform(opacity = v) } }
    )

    Text("BLEND MODE (16)", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LayerBlendMode.entries.forEach { mode ->
            val active = layer.blendMode == mode
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) StudioColors.Accent else StudioColors.Card)
                    .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(9.dp))
                    .clickable { state.updateLayer(layer.id) { it.copyTransform(blendMode = mode) } }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text(mode.label, color = if (active) Color.White else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    val otherLayers = state.document.layers.filter { it.id != layer.id }
    if (otherLayers.isNotEmpty()) {
        Text("BLEND KAHAN DIKHE (TARGET LAYER)", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val allActive = layer.blendInLayerId == null
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (allActive) StudioColors.AccentSoft else StudioColors.Card)
                    .border(1.dp, if (allActive) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(9.dp))
                    .clickable { state.updateLayer(layer.id) { it.copyTransform(blendInLayerId = null) } }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text("Whole Canvas", color = if (allActive) StudioColors.Accent else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            otherLayers.forEach { target ->
                val active = layer.blendInLayerId == target.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) StudioColors.AccentSoft else StudioColors.Card)
                        .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(9.dp))
                        .clickable { state.updateLayer(layer.id) { it.copyTransform(blendInLayerId = target.id) } }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(target.name, color = if (active) StudioColors.Accent else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun StyleChip(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) StudioColors.Accent else StudioColors.Card)
            .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (active) Color.White else StudioColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
