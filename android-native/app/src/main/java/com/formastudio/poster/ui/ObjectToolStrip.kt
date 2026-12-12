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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.model.*
import com.formastudio.poster.state.CanvasAlign
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.StudioColors
import java.util.Locale
import kotlin.math.roundToInt

enum class ObjectTool(val label: String, val icon: ImageVector) {
    // Text tools
    EDIT_TEXT("Edit", Icons.Rounded.Edit),
    TEXT_SIZE("Size", Icons.Rounded.FormatSize),
    FONT("Font", Icons.Rounded.FontDownload),
    COLOR("Color", Icons.Rounded.Palette),
    ALIGN("Align", Icons.Rounded.FormatAlignCenter),
    SPACING("Spacing", Icons.Rounded.FormatLineSpacing),
    STROKE("Stroke", Icons.Rounded.BorderColor),
    SHADOW("Shadow", Icons.Rounded.BlurOn),
    BADGE("Badge", Icons.Rounded.Label),

    // Shape tools
    SHAPE_KIND("Shape", Icons.Rounded.Category),
    FILL("Fill", Icons.Rounded.FormatColorFill),
    RADIUS("Radius", Icons.Rounded.RoundedCorner),

    // Image tools
    FILTERS("Filters", Icons.Rounded.AutoFixHigh),
    ADJUST("Adjust", Icons.Rounded.Tune),
    BORDER("Border", Icons.Rounded.BorderOuter),

    // SVG Vector tools
    SVG_COLOR("Recolor", Icons.Rounded.Palette),
    FLIP("Flip", Icons.Rounded.Flip),

    // Universal precision tools
    POSITION("Position", Icons.Rounded.OpenWith),
    ROTATE("Rotate", Icons.Rounded.RotateRight),
    OPACITY("Opacity", Icons.Rounded.Opacity),

    // Instant actions
    COPY("Copy", Icons.Rounded.ContentCopy),
    TO_FRONT("Front", Icons.Rounded.FlipToFront),
    TO_BACK("Back", Icons.Rounded.FlipToBack),
    LOCK("Lock", Icons.Rounded.Lock),
    DELETE("Delete", Icons.Rounded.Delete)
}

fun toolsForLayer(layer: PosterLayer): List<ObjectTool> = when (layer) {
    is TextLayer -> listOf(
        ObjectTool.EDIT_TEXT,
        ObjectTool.TEXT_SIZE,
        ObjectTool.FONT,
        ObjectTool.COLOR,
        ObjectTool.ALIGN,
        ObjectTool.SPACING,
        ObjectTool.STROKE,
        ObjectTool.SHADOW,
        ObjectTool.BADGE,
        ObjectTool.POSITION,
        ObjectTool.ROTATE,
        ObjectTool.OPACITY,
        ObjectTool.COPY,
        ObjectTool.TO_FRONT,
        ObjectTool.TO_BACK,
        ObjectTool.LOCK,
        ObjectTool.DELETE
    )
    is ShapeLayer -> listOf(
        ObjectTool.SHAPE_KIND,
        ObjectTool.FILL,
        ObjectTool.STROKE,
        ObjectTool.RADIUS,
        ObjectTool.SHADOW,
        ObjectTool.POSITION,
        ObjectTool.ROTATE,
        ObjectTool.OPACITY,
        ObjectTool.COPY,
        ObjectTool.TO_FRONT,
        ObjectTool.TO_BACK,
        ObjectTool.LOCK,
        ObjectTool.DELETE
    )
    is ImageLayer -> listOf(
        ObjectTool.FILTERS,
        ObjectTool.ADJUST,
        ObjectTool.RADIUS,
        ObjectTool.BORDER,
        ObjectTool.POSITION,
        ObjectTool.ROTATE,
        ObjectTool.OPACITY,
        ObjectTool.COPY,
        ObjectTool.TO_FRONT,
        ObjectTool.TO_BACK,
        ObjectTool.LOCK,
        ObjectTool.DELETE
    )
    is SvgLayer -> listOf(
        ObjectTool.SVG_COLOR,
        ObjectTool.SHADOW,
        ObjectTool.FLIP,
        ObjectTool.POSITION,
        ObjectTool.ROTATE,
        ObjectTool.OPACITY,
        ObjectTool.COPY,
        ObjectTool.TO_FRONT,
        ObjectTool.TO_BACK,
        ObjectTool.LOCK,
        ObjectTool.DELETE
    )
}

/**
 * PixelLab / CorelDRAW Horizontal Object Tool Strip.
 * Appears directly in a scrollable horizontal Row whenever an object is selected.
 */
@Composable
fun SelectedObjectHorizontalToolBar(
    layer: PosterLayer,
    activeTool: ObjectTool?,
    onSelectTool: (ObjectTool) -> Unit,
    onInstantAction: (ObjectTool) -> Unit,
    onDeselect: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val tools = remember(layer.id, layer::class) { toolsForLayer(layer) }

    Surface(
        color = StudioColors.Surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.7f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Quick Done / Deselect chip
                ToolStripButton(
                    icon = Icons.Rounded.Check,
                    label = "Done",
                    active = false,
                    tint = StudioColors.Success,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDeselect()
                    }
                )

                tools.forEach { tool ->
                    val isInstant = tool == ObjectTool.COPY ||
                        tool == ObjectTool.TO_FRONT ||
                        tool == ObjectTool.TO_BACK ||
                        tool == ObjectTool.LOCK ||
                        tool == ObjectTool.DELETE

                    val iconToUse = if (tool == ObjectTool.LOCK && !layer.locked) {
                        Icons.Rounded.LockOpen
                    } else tool.icon

                    val labelToUse = if (tool == ObjectTool.LOCK) {
                        if (layer.locked) "Unlock" else "Lock"
                    } else tool.label

                    val tintColor = when {
                        tool == ObjectTool.DELETE -> StudioColors.Danger
                        tool == ObjectTool.LOCK && layer.locked -> StudioColors.Gold
                        else -> StudioColors.TextPrimary
                    }

                    ToolStripButton(
                        icon = iconToUse,
                        label = labelToUse,
                        active = activeTool == tool,
                        tint = tintColor,
                        onClick = {
                            haptic.performHapticFeedback(
                                if (tool == ObjectTool.DELETE) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
                            )
                            if (isInstant) {
                                onInstantAction(tool)
                            } else {
                                onSelectTool(tool)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolStripButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(min = 54.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) StudioColors.Accent else StudioColors.Card)
            .border(
                width = 1.dp,
                color = if (active) StudioColors.Accent else StudioColors.Border.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color.White else tint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            color = if (active) Color.White else StudioColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/**
 * Compact Focused Controls rendered inside DraggableStudioSheet when a specific tool
 * is tapped from the Horizontal Object Tool Row.
 */
@Composable
fun ObjectToolControlContent(
    tool: ObjectTool,
    layer: PosterLayer,
    state: PosterStudioState
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (tool) {
            ObjectTool.EDIT_TEXT -> if (layer is TextLayer) {
                OutlinedTextField(
                    value = layer.text,
                    onValueChange = { txt -> state.updateLayer(layer.id) { (it as TextLayer).copy(text = txt) } },
                    label = { Text("Edit Text") },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            ObjectTool.TEXT_SIZE -> if (layer is TextLayer) {
                StudioSliderRow(
                    label = "Font Size",
                    valueText = "${layer.fontSize.roundToInt()} px",
                    value = layer.fontSize,
                    range = 16f..240f,
                    onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(fontSize = v) } }
                )
            }

            ObjectTool.FONT -> if (layer is TextLayer) {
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
                                .clickable { state.updateLayer(layer.id) { (it as TextLayer).copy(fontStyle = preset) } }
                                .padding(horizontal = 13.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = preset.displayName,
                                color = if (active) Color.White else StudioColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            ObjectTool.COLOR -> if (layer is TextLayer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("PRIMARY COLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    CompactToggleChip(
                        label = if (layer.textGradientEnd != null) "Gradient On" else "+ Gradient",
                        active = layer.textGradientEnd != null,
                        onClick = {
                            state.updateLayer(layer.id) {
                                val t = it as TextLayer
                                t.copy(textGradientEnd = if (t.textGradientEnd == null) 0xFFF59E0B else null)
                            }
                        }
                    )
                }
                StudioColorPaletteRow(
                    selected = layer.textColor,
                    onSelect = { c -> state.updateLayer(layer.id) { (it as TextLayer).copy(textColor = c) } }
                )
                if (layer.textGradientEnd != null) {
                    Text("GRADIENT END COLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    StudioColorPaletteRow(
                        selected = layer.textGradientEnd,
                        onSelect = { c -> state.updateLayer(layer.id) { (it as TextLayer).copy(textGradientEnd = c) } }
                    )
                }
            }

            ObjectTool.ALIGN -> if (layer is TextLayer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        TextAlignOption.LEFT to Icons.Rounded.FormatAlignLeft,
                        TextAlignOption.CENTER to Icons.Rounded.FormatAlignCenter,
                        TextAlignOption.RIGHT to Icons.Rounded.FormatAlignRight
                    ).forEach { (alignOpt, icon) ->
                        val active = layer.alignment == alignOpt
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) StudioColors.Accent else StudioColors.Card)
                                .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(10.dp))
                                .clickable { state.updateLayer(layer.id) { (it as TextLayer).copy(alignment = alignOpt) } },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = alignOpt.label, tint = if (active) Color.White else StudioColors.TextPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                    CompactToggleChip(
                        label = "ALL CAPS",
                        active = layer.uppercase,
                        onClick = { state.updateLayer(layer.id) { (it as TextLayer).copy(uppercase = !it.uppercase) } }
                    )
                }
            }

            ObjectTool.SPACING -> if (layer is TextLayer) {
                StudioSliderRow(
                    label = "Letter Spacing",
                    valueText = String.format(Locale.US, "%.2f", layer.letterSpacing),
                    value = layer.letterSpacing,
                    range = -0.05f..0.45f,
                    onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(letterSpacing = v) } }
                )
                StudioSliderRow(
                    label = "Line Height",
                    valueText = String.format(Locale.US, "%.2f×", layer.lineHeightMultiplier),
                    value = layer.lineHeightMultiplier,
                    range = 0.78f..1.95f,
                    onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(lineHeightMultiplier = v) } }
                )
            }

            ObjectTool.STROKE -> when (layer) {
                is TextLayer -> {
                    StudioSliderRow(
                        label = "Outline Width",
                        valueText = "${layer.strokeWidth.roundToInt()} px",
                        value = layer.strokeWidth,
                        range = 0f..16f,
                        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(strokeWidth = v) } }
                    )
                    Text("OUTLINE COLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    StudioColorPaletteRow(
                        selected = layer.strokeColor,
                        onSelect = { c -> state.updateLayer(layer.id) { (it as TextLayer).copy(strokeColor = c) } }
                    )
                }
                is ShapeLayer -> {
                    StudioSliderRow(
                        label = "Stroke Width",
                        valueText = "${layer.strokeWidth.roundToInt()} px",
                        value = layer.strokeWidth,
                        range = 0f..36f,
                        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ShapeLayer).copy(strokeWidth = v) } }
                    )
                    Text("STROKE COLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    StudioColorPaletteRow(
                        selected = layer.strokeColor,
                        onSelect = { c -> state.updateLayer(layer.id) { (it as ShapeLayer).copy(strokeColor = c) } }
                    )
                }
                else -> Unit
            }

            ObjectTool.SHADOW -> when (layer) {
                is TextLayer -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Drop Shadow", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = layer.shadowEnabled,
                            onCheckedChange = { on -> state.updateLayer(layer.id) { (it as TextLayer).copy(shadowEnabled = on) } }
                        )
                    }
                    if (layer.shadowEnabled) {
                        StudioSliderRow(
                            label = "Shadow Blur",
                            valueText = "${layer.shadowBlur.roundToInt()} px",
                            value = layer.shadowBlur,
                            range = 2f..48f,
                            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(shadowBlur = v) } }
                        )
                    }
                }
                is ShapeLayer -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Shape Drop Shadow", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = layer.shadowEnabled,
                            onCheckedChange = { on -> state.updateLayer(layer.id) { (it as ShapeLayer).copy(shadowEnabled = on) } }
                        )
                    }
                    if (layer.shadowEnabled) {
                        StudioSliderRow(
                            label = "Shadow Blur",
                            valueText = "${layer.shadowBlur.roundToInt()} px",
                            value = layer.shadowBlur,
                            range = 2f..54f,
                            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ShapeLayer).copy(shadowBlur = v) } }
                        )
                    }
                }
                is SvgLayer -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Vector Drop Shadow", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = layer.shadowEnabled,
                            onCheckedChange = { on -> state.updateLayer(layer.id) { (it as SvgLayer).copy(shadowEnabled = on) } }
                        )
                    }
                    if (layer.shadowEnabled) {
                        StudioSliderRow(
                            label = "Shadow Depth",
                            valueText = "${layer.shadowBlur.roundToInt()} px",
                            value = layer.shadowBlur,
                            range = 4f..56f,
                            onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as SvgLayer).copy(shadowBlur = v) } }
                        )
                        Text("SHADOW COLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        StudioColorPaletteRow(
                            selected = layer.shadowColor,
                            onSelect = { c ->
                                // Preserve semi-transparent alpha for clean drop shadow
                                val withAlpha = (0xBB000000L) or (c and 0x00FFFFFFL)
                                state.updateLayer(layer.id) { (it as SvgLayer).copy(shadowColor = withAlpha) }
                            }
                        )
                    }
                }
                else -> Unit
            }

            ObjectTool.BADGE -> if (layer is TextLayer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Background Pill Badge", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Switch(
                        checked = layer.badgeBgColor != null,
                        onCheckedChange = { on ->
                            state.updateLayer(layer.id) { (it as TextLayer).copy(badgeBgColor = if (on) 0xFF2563EB else null) }
                        }
                    )
                }
                if (layer.badgeBgColor != null) {
                    StudioColorPaletteRow(
                        selected = layer.badgeBgColor,
                        onSelect = { c -> state.updateLayer(layer.id) { (it as TextLayer).copy(badgeBgColor = c) } }
                    )
                    StudioSliderRow(
                        label = "Pill Roundness",
                        valueText = "${layer.badgeCornerRadius.roundToInt()} px",
                        value = layer.badgeCornerRadius,
                        range = 0f..99f,
                        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(badgeCornerRadius = v) } }
                    )
                }
            }

            ObjectTool.SHAPE_KIND -> if (layer is ShapeLayer) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShapeKind.entries.forEach { kind ->
                        val active = layer.shapeKind == kind
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) StudioColors.Accent else StudioColors.Card)
                                .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(10.dp))
                                .clickable { state.updateLayer(layer.id) { (it as ShapeLayer).copy(shapeKind = kind) } }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Text(kind.label, color = if (active) Color.White else StudioColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            ObjectTool.FILL -> if (layer is ShapeLayer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Shape Fill", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Switch(
                        checked = layer.fillEnabled,
                        onCheckedChange = { on -> state.updateLayer(layer.id) { (it as ShapeLayer).copy(fillEnabled = on) } }
                    )
                }
                if (layer.fillEnabled) {
                    StudioColorPaletteRow(
                        selected = layer.fillColor,
                        onSelect = { c -> state.updateLayer(layer.id) { (it as ShapeLayer).copy(fillColor = c) } }
                    )
                }
            }

            ObjectTool.RADIUS -> when (layer) {
                is ShapeLayer -> {
                    StudioSliderRow(
                        label = "Corner Radius",
                        valueText = "${layer.cornerRadius.roundToInt()} px",
                        value = layer.cornerRadius,
                        range = 0f..180f,
                        onChange = { v ->
                            state.updateLayer(layer.id, recordHistory = false) {
                                (it as ShapeLayer).copy(shapeKind = ShapeKind.ROUNDED_RECT, cornerRadius = v)
                            }
                        }
                    )
                }
                is ImageLayer -> {
                    StudioSliderRow(
                        label = "Photo Roundness",
                        valueText = "${layer.cornerRadius.roundToInt()} px",
                        value = layer.cornerRadius,
                        range = 0f..220f,
                        onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(cornerRadius = v) } }
                    )
                }
                else -> Unit
            }

            ObjectTool.FILTERS -> if (layer is ImageLayer) {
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
                                .padding(horizontal = 13.dp, vertical = 10.dp)
                        ) {
                            Text(preset.label, color = StudioColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            ObjectTool.ADJUST -> if (layer is ImageLayer) {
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
            }

            ObjectTool.BORDER -> if (layer is ImageLayer) {
                StudioSliderRow(
                    label = "Frame Border Width",
                    valueText = "${layer.borderWidth.roundToInt()} px",
                    value = layer.borderWidth,
                    range = 0f..28f,
                    onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as ImageLayer).copy(borderWidth = v) } }
                )
                Text("BORDER COLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                StudioColorPaletteRow(
                    selected = layer.borderColor,
                    onSelect = { c -> state.updateLayer(layer.id) { (it as ImageLayer).copy(borderColor = c) } }
                )
            }

            ObjectTool.SVG_COLOR -> if (layer is SvgLayer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("VECTOR COLOR & GRADIENT", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CompactToggleChip(
                            label = if (layer.gradientEndColor != null) "Gradient On" else "+ Gradient",
                            active = layer.gradientEndColor != null,
                            onClick = {
                                state.updateLayer(layer.id) {
                                    val s = it as SvgLayer
                                    if (s.gradientEndColor == null) {
                                        s.copy(
                                            tintColor = s.tintColor ?: 0xFFFDE047,
                                            gradientEndColor = 0xFFB45309
                                        )
                                    } else {
                                        s.copy(gradientEndColor = null)
                                    }
                                }
                            }
                        )
                        CompactToggleChip(
                            label = "Original",
                            active = layer.tintColor == null,
                            onClick = {
                                state.updateLayer(layer.id) {
                                    (it as SvgLayer).copy(tintColor = null, gradientEndColor = null)
                                }
                            }
                        )
                    }
                }

                // Luxury 1-tap Metallic & Editorial Vector Gradient Presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple("Royal Gold", 0xFFFDE047L, 0xFFB45309L),
                        Triple("Rose Gold", 0xFFFBCFE8L, 0xFFBE185DL),
                        Triple("Emerald", 0xFF6EE7B7L, 0xFF047857L),
                        Triple("Silver", 0xFFF8FAFCL, 0xFF64748BL),
                        Triple("Cobalt", 0xFF60A5FAL, 0xFF1D4ED8L),
                        Triple("Sunset", 0xFFFDBA74L, 0xFFDC2626L)
                    ).forEach { (name, c1, c2) ->
                        val active = layer.tintColor == c1 && layer.gradientEndColor == c2
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) StudioColors.AccentSoft else StudioColors.Card)
                                .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(10.dp))
                                .clickable {
                                    state.updateLayer(layer.id) {
                                        (it as SvgLayer).copy(tintColor = c1, gradientEndColor = c2)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = name,
                                color = if (active) StudioColors.Accent else StudioColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Text(
                    text = if (layer.gradientEndColor != null) "GRADIENT START COLOR" else "SOLID RECOLOR",
                    color = StudioColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                StudioColorPaletteRow(
                    selected = layer.tintColor,
                    onSelect = { c -> state.updateLayer(layer.id) { (it as SvgLayer).copy(tintColor = c) } }
                )

                if (layer.gradientEndColor != null) {
                    Text("GRADIENT END COLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    StudioColorPaletteRow(
                        selected = layer.gradientEndColor,
                        onSelect = { c ->
                            state.updateLayer(layer.id) {
                                val s = it as SvgLayer
                                s.copy(tintColor = s.tintColor ?: 0xFFFDE047, gradientEndColor = c)
                            }
                        }
                    )
                }
            }

            ObjectTool.FLIP -> if (layer is SvgLayer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (layer.flipH) StudioColors.Accent else StudioColors.Card)
                            .border(1.dp, if (layer.flipH) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(12.dp))
                            .clickable { state.updateLayer(layer.id) { (it as SvgLayer).copy(flipH = !it.flipH) } }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Flip Horizontal",
                            color = if (layer.flipH) Color.White else StudioColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (layer.flipV) StudioColors.Accent else StudioColors.Card)
                            .border(1.dp, if (layer.flipV) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(12.dp))
                            .clickable { state.updateLayer(layer.id) { (it as SvgLayer).copy(flipV = !it.flipV) } }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Flip Vertical",
                            color = if (layer.flipV) Color.White else StudioColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            ObjectTool.POSITION -> {
                var stepPx by remember { mutableFloatStateOf(8f) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("PRECISION NUDGE", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1f to "1px", 8f to "8px", 24f to "24px").forEach { (px, lbl) ->
                            CompactToggleChip(label = lbl, active = stepPx == px, onClick = { stepPx = px })
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NudgeBtn(Icons.Rounded.ArrowBack, "Left", Modifier.weight(1f)) { state.nudgeLayer(layer.id, -stepPx, 0f) }
                    NudgeBtn(Icons.Rounded.ArrowUpward, "Up", Modifier.weight(1f)) { state.nudgeLayer(layer.id, 0f, -stepPx) }
                    NudgeBtn(Icons.Rounded.ArrowDownward, "Down", Modifier.weight(1f)) { state.nudgeLayer(layer.id, 0f, stepPx) }
                    NudgeBtn(Icons.Rounded.ArrowForward, "Right", Modifier.weight(1f)) { state.nudgeLayer(layer.id, stepPx, 0f) }
                }

                Text("CANVAS ALIGNMENT", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        CanvasAlign.LEFT to "Left",
                        CanvasAlign.CENTER_H to "Mid X",
                        CanvasAlign.RIGHT to "Right",
                        CanvasAlign.TOP to "Top",
                        CanvasAlign.CENTER_V to "Mid Y",
                        CanvasAlign.BOTTOM to "Bottom"
                    ).forEach { (align, lbl) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(StudioColors.Card)
                                .border(1.dp, StudioColors.Border, RoundedCornerShape(9.dp))
                                .clickable { state.alignLayer(layer.id, align) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = StudioColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }

            ObjectTool.ROTATE -> {
                StudioSliderRow(
                    label = "Rotation Angle",
                    valueText = "${layer.rotation.roundToInt()}°",
                    value = layer.rotation,
                    range = -180f..180f,
                    onChange = { deg -> state.updateLayer(layer.id, recordHistory = false) { it.copyTransform(rotation = deg) } }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(-90f, -45f, 0f, 45f, 90f).forEach { deg ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (layer.rotation.roundToInt() == deg.toInt()) StudioColors.Accent else StudioColors.Card)
                                .border(1.dp, StudioColors.Border, RoundedCornerShape(9.dp))
                                .clickable { state.updateLayer(layer.id) { it.copyTransform(rotation = deg) } }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${deg.toInt()}°",
                                color = if (layer.rotation.roundToInt() == deg.toInt()) Color.White else StudioColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            ObjectTool.OPACITY -> {
                StudioSliderRow(
                    label = "Layer Opacity",
                    valueText = "${(layer.opacity * 100).roundToInt()}%",
                    value = layer.opacity,
                    range = 0.05f..1f,
                    onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { it.copyTransform(opacity = v) } }
                )
            }

            else -> Unit
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun CompactToggleChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) StudioColors.Accent else StudioColors.Card)
            .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (active) Color.White else StudioColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun NudgeBtn(
    icon: ImageVector,
    desc: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(StudioColors.Card)
            .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = StudioColors.TextPrimary, modifier = Modifier.size(18.dp))
    }
}
