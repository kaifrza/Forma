package com.formastudio.poster.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignJustify
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.FormatAlignRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.model.*
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.StudioColors
import kotlin.math.roundToInt

@Composable
fun LayerInspectorSheetContent(state: PosterStudioState) {
    val layer = state.selectedLayer
    if (layer == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Tap any element on the poster to edit it.", color = StudioColors.TextSecondary, fontSize = 13.sp)
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (layer) {
            is TextLayer -> TextLayerControls(layer, state)
            is ShapeLayer -> ShapeLayerControls(layer, state)
            is ImageLayer -> ImageLayerControls(layer, state)
            is SvgLayer -> {
                Text("VECTOR RECOLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                StudioColorPaletteRow(
                    selected = layer.tintColor,
                    onSelect = { c -> state.updateLayer(layer.id) { (it as SvgLayer).copy(tintColor = c) } }
                )
            }
            is GroupLayer -> {
                Text(
                    text = "Group with ${layer.children.size} layers. Use the horizontal bar to Open, Ungroup, Outline, Shadow, or Blur.",
                    color = StudioColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
            is PaintLayer -> {
                Text(
                    text = "Paint layer with ${layer.strokes.size} brush strokes. Tap Paint to draw more or clear.",
                    color = StudioColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        HorizontalDivider(color = StudioColors.Border)

        Text(
            text = "TRANSFORM & BLEND",
            color = StudioColors.TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        StudioSliderRow(
            label = "Opacity",
            valueText = "${(layer.opacity * 100).roundToInt()}%",
            value = layer.opacity,
            range = 0.08f..1f,
            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { it.copyTransform(opacity = v) } }
        )

        StudioSliderRow(
            label = "Rotation",
            valueText = "${layer.rotation.roundToInt()}°",
            value = layer.rotation,
            range = -180f..180f,
            onChange = { deg -> state.updateLayer(layer.id, recordHistory = false) { it.copyTransform(rotation = deg) } }
        )

        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun TextLayerControls(layer: TextLayer, state: PosterStudioState) {
    OutlinedTextField(
        value = layer.text,
        onValueChange = { txt ->
            state.updateLayer(layer.id) { (it as TextLayer).copy(text = txt) }
        },
        label = { Text("Poster Copy") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 2,
        maxLines = 4,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = StudioColors.Accent,
            unfocusedBorderColor = StudioColors.Border,
            focusedTextColor = StudioColors.TextPrimary,
            unfocusedTextColor = StudioColors.TextPrimary
        )
    )

    // Font Style Horizontal Chips
    Text("TYPOGRAPHY", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FontStylePreset.entries.forEach { preset ->
            val active = layer.fontStyle == preset
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) StudioColors.Accent else StudioColors.Card)
                    .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(10.dp))
                    .clickable {
                        state.updateLayer(layer.id) { (it as TextLayer).copy(fontStyle = preset) }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = preset.displayName,
                    color = if (active) Color.White else StudioColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    // Alignment + Uppercase + Shadow quick toggles
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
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
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) StudioColors.Accent else StudioColors.Card)
                    .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(10.dp))
                    .clickable {
                        state.updateLayer(layer.id) { (it as TextLayer).copy(alignment = alignOpt) }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = alignOpt.label, tint = if (active) Color.White else StudioColors.TextSecondary, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        ToggleChipButton(
            label = "AA",
            active = layer.uppercase,
            onClick = { state.updateLayer(layer.id) { (it as TextLayer).copy(uppercase = !it.uppercase) } }
        )
        ToggleChipButton(
            label = "Shadow",
            active = layer.shadowEnabled,
            onClick = { state.updateLayer(layer.id) { (it as TextLayer).copy(shadowEnabled = !it.shadowEnabled) } }
        )
        ToggleChipButton(
            label = "Badge",
            active = layer.badgeBgColor != null,
            onClick = {
                state.updateLayer(layer.id) {
                    val t = it as TextLayer
                    t.copy(badgeBgColor = if (t.badgeBgColor == null) 0xFF2563EB else null)
                }
            }
        )
    }

    Text("TEXT COLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    StudioColorPaletteRow(
        selected = layer.textColor,
        onSelect = { c -> state.updateLayer(layer.id) { (it as TextLayer).copy(textColor = c) } }
    )

    if (layer.badgeBgColor != null) {
        Text("BADGE FILL", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        StudioColorPaletteRow(
            selected = layer.badgeBgColor,
            onSelect = { c -> state.updateLayer(layer.id) { (it as TextLayer).copy(badgeBgColor = c) } }
        )
    }

    StudioSliderRow(
        label = "Font Size",
        valueText = "${layer.fontSize.roundToInt()} px",
        value = layer.fontSize,
        range = 18f..210f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(fontSize = v) } }
    )

    StudioSliderRow(
        label = "Letter Spacing",
        valueText = String.format("%.2f", layer.letterSpacing),
        value = layer.letterSpacing,
        range = -0.05f..0.4f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(letterSpacing = v) } }
    )

    StudioSliderRow(
        label = "Line Height",
        valueText = String.format("%.2f×", layer.lineHeightMultiplier),
        value = layer.lineHeightMultiplier,
        range = 0.8f..1.9f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(lineHeightMultiplier = v) } }
    )

    StudioSliderRow(
        label = "Text Outline Stroke",
        valueText = "${layer.strokeWidth.roundToInt()} px",
        value = layer.strokeWidth,
        range = 0f..14f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(strokeWidth = v) } }
    )
}

@Composable
private fun ShapeLayerControls(layer: ShapeLayer, state: PosterStudioState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("FILL COLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        ToggleChipButton(
            label = if (layer.fillEnabled) "Fill On" else "Fill Off",
            active = layer.fillEnabled,
            onClick = { state.updateLayer(layer.id) { (it as ShapeLayer).copy(fillEnabled = !it.fillEnabled) } }
        )
    }

    if (layer.fillEnabled) {
        StudioColorPaletteRow(
            selected = layer.fillColor,
            onSelect = { c -> state.updateLayer(layer.id) { (it as ShapeLayer).copy(fillColor = c) } }
        )
    }

    StudioSliderRow(
        label = "Stroke Width",
        valueText = "${layer.strokeWidth.roundToInt()} px",
        value = layer.strokeWidth,
        range = 0f..32f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ShapeLayer).copy(strokeWidth = v) } }
    )

    if (layer.strokeWidth > 0.5f) {
        Text("STROKE COLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        StudioColorPaletteRow(
            selected = layer.strokeColor,
            onSelect = { c -> state.updateLayer(layer.id) { (it as ShapeLayer).copy(strokeColor = c) } }
        )
    }

    if (layer.shapeKind == ShapeKind.ROUNDED_RECT || layer.shapeKind == ShapeKind.RECTANGLE) {
        StudioSliderRow(
            label = "Corner Radius",
            valueText = "${layer.cornerRadius.roundToInt()} px",
            value = layer.cornerRadius,
            range = 0f..160f,
            onChange = { v ->
                state.updateLayer(layer.id, recordHistory = false) {
                    (it as ShapeLayer).copy(shapeKind = ShapeKind.ROUNDED_RECT, cornerRadius = v)
                }
            }
        )
    }
}

@Composable
private fun ImageLayerControls(layer: ImageLayer, state: PosterStudioState) {
    Text("COLOR GRADE PRESETS", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PhotoFilterPreset.entries.forEach { preset ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioColors.Card)
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
                    .clickable {
                        state.updateLayer(layer.id) {
                            (it as ImageLayer).copy(
                                brightness = preset.brightness,
                                contrast = preset.contrast,
                                saturation = preset.saturation,
                                warmth = preset.warmth
                            )
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(preset.label, color = StudioColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    StudioSliderRow(
        label = "Brightness",
        valueText = "${(layer.brightness * 100).roundToInt()}",
        value = layer.brightness,
        range = -0.35f..0.35f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(brightness = v) } }
    )

    StudioSliderRow(
        label = "Contrast",
        valueText = "${(layer.contrast * 100).roundToInt()}%",
        value = layer.contrast,
        range = 0.5f..1.8f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(contrast = v) } }
    )

    StudioSliderRow(
        label = "Saturation",
        valueText = "${(layer.saturation * 100).roundToInt()}%",
        value = layer.saturation,
        range = 0f..2f,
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
        label = "Corner Radius",
        valueText = "${layer.cornerRadius.roundToInt()} px",
        value = layer.cornerRadius,
        range = 0f..200f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(cornerRadius = v) } }
    )

    StudioSliderRow(
        label = "Frame Border",
        valueText = "${layer.borderWidth.roundToInt()} px",
        value = layer.borderWidth,
        range = 0f..24f,
        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(borderWidth = v) } }
    )
}

@Composable
private fun ToggleChipButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) StudioColors.Accent else StudioColors.Card)
            .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (active) Color.White else StudioColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
