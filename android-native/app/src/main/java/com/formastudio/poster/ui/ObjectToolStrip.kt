package com.formastudio.poster.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.data.PosterTemplates
import com.formastudio.poster.engine.FontLibrary
import com.formastudio.poster.engine.StudioFontItem
import com.formastudio.poster.model.*
import com.formastudio.poster.state.CanvasAlign
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.StudioColors
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

enum class ObjectTool(val label: String, val icon: ImageVector) {
    // Text tools (F-38 font picker intentionally deferred per user request; keeping existing FONT intact)
    EDIT_TEXT("Edit", Icons.Rounded.Edit),
    TEXT_SIZE("Size", Icons.Rounded.FormatSize),
    FONT("Font", Icons.Rounded.FontDownload),
    COLOR("Fill", Icons.Rounded.Palette),
    ALIGN("Style", Icons.Rounded.FormatAlignCenter),
    SPACING("Spacing", Icons.Rounded.FormatLineSpacing),
    CURVE("Curve", Icons.Rounded.Looks),
    STROKE("Outlines", Icons.Rounded.BorderColor),
    BADGE("Box", Icons.Rounded.CheckBoxOutlineBlank),
    SHADOW("Shadow", Icons.Rounded.BlurOn),
    EXTRUDE("3D Depth", Icons.Rounded.ViewInAr),
    EMBOSS("Emboss", Icons.Rounded.Layers),
    REFLECT_FADE("Reflect", Icons.Rounded.Gradient),
    CONVERT_TO_OBJECT("To Object", Icons.Rounded.Widgets),

    // Shape tools (Phase 6)
    SHAPE_KIND("Shape", Icons.Rounded.Category),
    FILL("Fill", Icons.Rounded.FormatColorFill),
    RADIUS("Corners", Icons.Rounded.RoundedCorner),
    EDIT_POINTS("Points", Icons.Rounded.Timeline),

    // Image tools (Phase 4)
    CROP("Crop", Icons.Rounded.Crop),
    BG_REMOVE("Remove BG", Icons.Rounded.ContentCut),
    FILTERS("Filters", Icons.Rounded.AutoFixHigh),
    ADJUST("Adjust", Icons.Rounded.Tune),
    BORDER("Outlines", Icons.Rounded.BorderOuter),
    REPEAT_FRAME("Frame", Icons.Rounded.CropFree),
    REMOVE_COLOR("Drop Color", Icons.Rounded.Colorize),
    ENHANCE("Enhance", Icons.Rounded.HighQuality),
    TINT("Tint", Icons.Rounded.InvertColors),
    BLUR("Blur", Icons.Rounded.BlurCircular),

    // SVG Vector tools
    SVG_COLOR("Recolor", Icons.Rounded.Palette),

    // Group & Paint & Merge actions (Phase 5 & 6)
    GROUP_OPEN("Open", Icons.Rounded.FolderOpen),
    UNGROUP("Ungroup", Icons.Rounded.UnfoldMore),
    UNMERGE("Unmerge", Icons.Rounded.CallSplit),
    EXTRACT_GROUP("Extract", Icons.Rounded.ExitToApp),
    PAINT_CONTINUE("Draw", Icons.Rounded.Brush),
    PAINT_CLEAR("Clear", Icons.Rounded.CleaningServices),

    // Universal precision, style & arrange tools
    FLIP("Flip", Icons.Rounded.Flip),
    TILT_3D("3D Tilt", Icons.Rounded.Transform),
    BLEND("Blend", Icons.Rounded.Opacity),
    POSITION("Position", Icons.Rounded.OpenWith),
    ROTATE("Rotate", Icons.Rounded.RotateRight),

    // Instant actions
    COPY_STYLE("Copy Style", Icons.Rounded.FormatPaint),
    PASTE_STYLE("Paste Style", Icons.Rounded.ContentPaste),
    SEND_PAGE("To Page", Icons.Rounded.DriveFileMove),
    COPY("Copy", Icons.Rounded.ContentCopy),
    TO_FRONT("Front", Icons.Rounded.FlipToFront),
    TO_BACK("Back", Icons.Rounded.FlipToBack),
    LOCK("Lock", Icons.Rounded.Lock),
    DELETE("Delete", Icons.Rounded.Delete)
}

fun toolsForLayer(
    layer: PosterLayer,
    isInsideGroup: Boolean = false,
    hasCopiedStyle: Boolean = false
): List<ObjectTool> {
    val tail = buildList {
        add(ObjectTool.COPY_STYLE)
        if (hasCopiedStyle) add(ObjectTool.PASTE_STYLE)
        if (isInsideGroup) add(ObjectTool.EXTRACT_GROUP)
        add(ObjectTool.SEND_PAGE)
        add(ObjectTool.COPY)
        add(ObjectTool.TO_FRONT)
        add(ObjectTool.TO_BACK)
        add(ObjectTool.LOCK)
        add(ObjectTool.DELETE)
    }

    return when (layer) {
        is TextLayer -> listOf(
            ObjectTool.EDIT_TEXT,
            ObjectTool.TEXT_SIZE,
            ObjectTool.FONT,
            ObjectTool.COLOR,
            ObjectTool.ALIGN,
            ObjectTool.SPACING,
            ObjectTool.CURVE,
            ObjectTool.REPEAT_FRAME,
            ObjectTool.STROKE,
            ObjectTool.BADGE,
            ObjectTool.SHADOW,
            ObjectTool.EXTRUDE,
            ObjectTool.EMBOSS,
            ObjectTool.REFLECT_FADE,
            ObjectTool.CONVERT_TO_OBJECT,
            ObjectTool.TILT_3D,
            ObjectTool.FLIP,
            ObjectTool.BLEND,
            ObjectTool.POSITION,
            ObjectTool.ROTATE
        ) + tail

        is ShapeLayer -> buildList {
            add(ObjectTool.SHAPE_KIND)
            if (layer.shapeKind == ShapeKind.CUSTOM_PATH) add(ObjectTool.EDIT_POINTS)
            add(ObjectTool.FILL)
            add(ObjectTool.STROKE)
            add(ObjectTool.RADIUS)
            add(ObjectTool.SHADOW)
            add(ObjectTool.BLUR)
            add(ObjectTool.REMOVE_COLOR)
            add(ObjectTool.FLIP)
            add(ObjectTool.TILT_3D)
            add(ObjectTool.BLEND)
            add(ObjectTool.POSITION)
            add(ObjectTool.ROTATE)
            addAll(tail)
        }

        is ImageLayer -> buildList {
            if (layer.mergedChildren.isNotEmpty()) add(ObjectTool.UNMERGE)
            add(ObjectTool.CROP)
            add(ObjectTool.BG_REMOVE)
            add(ObjectTool.ENHANCE)
            add(ObjectTool.FILTERS)
            add(ObjectTool.ADJUST)
            add(ObjectTool.TINT)
            add(ObjectTool.REMOVE_COLOR)
            add(ObjectTool.BORDER)
            add(ObjectTool.REPEAT_FRAME)
            add(ObjectTool.RADIUS)
            add(ObjectTool.BLUR)
            add(ObjectTool.SHADOW)
            add(ObjectTool.FLIP)
            add(ObjectTool.TILT_3D)
            add(ObjectTool.BLEND)
            add(ObjectTool.POSITION)
            add(ObjectTool.ROTATE)
            addAll(tail)
        }

        is SvgLayer -> listOf(
            ObjectTool.SVG_COLOR,
            ObjectTool.REPEAT_FRAME,
            ObjectTool.SHADOW,
            ObjectTool.FLIP,
            ObjectTool.TILT_3D,
            ObjectTool.BLEND,
            ObjectTool.POSITION,
            ObjectTool.ROTATE
        ) + tail

        is GroupLayer -> listOf(
            ObjectTool.GROUP_OPEN,
            ObjectTool.UNGROUP,
            ObjectTool.BORDER,
            ObjectTool.SHADOW,
            ObjectTool.BLUR,
            ObjectTool.REMOVE_COLOR,
            ObjectTool.FLIP,
            ObjectTool.TILT_3D,
            ObjectTool.BLEND,
            ObjectTool.POSITION,
            ObjectTool.ROTATE
        ) + tail

        is PaintLayer -> listOf(
            ObjectTool.PAINT_CONTINUE,
            ObjectTool.PAINT_CLEAR,
            ObjectTool.BLEND,
            ObjectTool.FLIP,
            ObjectTool.POSITION,
            ObjectTool.ROTATE
        ) + tail
    }
}

@Composable
fun SelectedObjectHorizontalToolBar(
    layer: PosterLayer,
    isInsideGroup: Boolean,
    hasCopiedStyle: Boolean,
    activeTool: ObjectTool?,
    includeNavBarPadding: Boolean = false,
    onSelectTool: (ObjectTool) -> Unit,
    onInstantAction: (ObjectTool) -> Unit,
    onDeselect: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val stripScroll = rememberScrollState()
    LaunchedEffect(layer.id) {
        stripScroll.scrollTo(0)
    }
    val tools = remember(layer.id, layer::class, isInsideGroup, hasCopiedStyle) {
        toolsForLayer(layer, isInsideGroup = isInsideGroup, hasCopiedStyle = hasCopiedStyle)
    }

    Surface(
        color = StudioColors.Surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = if (includeNavBarPadding) Modifier.navigationBarsPadding() else Modifier) {
            HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.55f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .horizontalScroll(stripScroll)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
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

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(StudioColors.Border.copy(alpha = 0.75f))
                )

                tools.forEach { tool ->
                    val isInstant = tool == ObjectTool.COPY ||
                        tool == ObjectTool.TO_FRONT ||
                        tool == ObjectTool.TO_BACK ||
                        tool == ObjectTool.LOCK ||
                        tool == ObjectTool.DELETE ||
                        tool == ObjectTool.COPY_STYLE ||
                        tool == ObjectTool.PASTE_STYLE ||
                        tool == ObjectTool.SEND_PAGE ||
                        tool == ObjectTool.GROUP_OPEN ||
                        tool == ObjectTool.UNGROUP ||
                        tool == ObjectTool.UNMERGE ||
                        tool == ObjectTool.EXTRACT_GROUP ||
                        tool == ObjectTool.EDIT_POINTS ||
                        tool == ObjectTool.CROP ||
                        tool == ObjectTool.CONVERT_TO_OBJECT ||
                        tool == ObjectTool.PAINT_CONTINUE ||
                        tool == ObjectTool.PAINT_CLEAR

                    val iconToUse = if (tool == ObjectTool.LOCK && !layer.locked) {
                        Icons.Rounded.LockOpen
                    } else tool.icon

                    val labelToUse = if (tool == ObjectTool.LOCK) {
                        if (layer.locked) "Unlock" else "Lock"
                    } else tool.label

                    val tintColor = when {
                        tool == ObjectTool.DELETE -> StudioColors.Danger
                        tool == ObjectTool.LOCK && layer.locked -> StudioColors.Gold
                        tool == ObjectTool.GROUP_OPEN || tool == ObjectTool.PAINT_CONTINUE || tool == ObjectTool.CONVERT_TO_OBJECT -> StudioColors.Accent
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
                            if (isInstant) onInstantAction(tool) else onSelectTool(tool)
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
            .widthIn(min = 52.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (active) StudioColors.Accent else StudioColors.Card.copy(alpha = 0.85f))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color.White else tint,
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = label,
            color = if (active) Color.White else StudioColors.TextSecondary,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun ObjectToolControlContent(
    tool: ObjectTool,
    layer: PosterLayer,
    state: PosterStudioState,
    fontLibraryVersion: Int = 0,
    onImportFonts: () -> Unit = {},
    onFontLibraryChanged: () -> Unit = {},
    onPickTextTexture: () -> Unit = {},
    onPickBoxTexture: () -> Unit = {},
    onPickShapeTexture: () -> Unit = {},
    onToast: (String) -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        when (tool) {
            ObjectTool.EDIT_TEXT -> if (layer is TextLayer) {
                OutlinedTextField(
                    value = layer.text,
                    onValueChange = { txt -> state.updateLayer(layer.id) { (it as TextLayer).copy(text = txt) } },
                    label = { Text("Edit Text") },
                    minLines = 2,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            ObjectTool.TEXT_SIZE -> if (layer is TextLayer) {
                StudioSliderRow(
                    label = "Font Size (10 – 700 px)",
                    valueText = "${layer.fontSize.roundToInt()} px",
                    value = layer.fontSize,
                    range = 10f..700f,
                    onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(fontSize = v) } }
                )
            }

            ObjectTool.FONT -> if (layer is TextLayer) {
                TextFontStudioControl(
                    layer = layer,
                    state = state,
                    fontLibraryVersion = fontLibraryVersion,
                    onImportFonts = onImportFonts,
                    onFontLibraryChanged = onFontLibraryChanged,
                    onToast = onToast
                )
            }

            ObjectTool.COLOR -> if (layer is TextLayer) {
                Text(
                    text = "1-TAP DESIGNER STYLES (${PosterTemplates.textStylePresets.size})",
                    color = StudioColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosterTemplates.textStylePresets.forEach { preset ->
                        val chipBg = if (preset.boxEnabled) {
                            Brush.linearGradient(listOf(Color(preset.previewAccent), Color(preset.previewAccent).copy(alpha = 0.85f)))
                        } else {
                            Brush.linearGradient(listOf(Color(0xFF0E1322), Color(preset.previewAccent).copy(alpha = 0.42f)))
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .width(72.dp)
                                .clickable {
                                    state.applyTextStylePreset(layer.id, preset)
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 70.dp, height = 38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(chipBg)
                                    .border(1.dp, Color(preset.previewColor).copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Aa",
                                    color = Color(preset.previewColor),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Text(
                                text = preset.name,
                                color = StudioColors.TextSecondary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.6f))
                FillSpecEditor(
                    spec = layer.resolvedFill(),
                    allowTexture = true,
                    onPickTextureFromGallery = onPickTextTexture,
                    onChange = { nextSpec ->
                        state.updateLayer(layer.id) {
                            (it as TextLayer).copy(
                                fillSpec = nextSpec,
                                textColor = nextSpec.solidColor,
                                textGradientEnd = if (nextSpec.mode == FillMode.GRADIENT) {
                                    nextSpec.gradientStops.lastOrNull()?.color
                                } else null
                            )
                        }
                    }
                )
            }

            ObjectTool.ALIGN -> if (layer is TextLayer) {
                TextStyleAndAlignControl(layer, state)
            }

            ObjectTool.SPACING -> if (layer is TextLayer) {
                StudioSliderRow(
                    label = "Letter Spacing",
                    valueText = "${(layer.letterSpacing * 100f).roundToInt()}",
                    value = layer.letterSpacing,
                    range = -0.15f..0.85f,
                    onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(letterSpacing = v) } }
                )
                StudioSliderRow(
                    label = "Line Height",
                    valueText = String.format(Locale.US, "%.2f×", layer.lineHeightMultiplier),
                    value = layer.lineHeightMultiplier,
                    range = 0.6f..2.5f,
                    onChange = { v -> state.updateLayer(layer.id, recordHistory = false) { (it as TextLayer).copy(lineHeightMultiplier = v) } }
                )
            }

            ObjectTool.CURVE -> if (layer is TextLayer) {
                TextCurveControl(layer, state)
            }

            ObjectTool.STROKE -> when (layer) {
                is TextLayer -> TextBordersControl(layer, state)
                is ShapeLayer -> MultiOutlineEditor(
                    outlines = layer.resolvedOutlines(),
                    showOutlineMode = false,
                    onUpdateOutlines = { next, rec ->
                        val first = next.firstOrNull()
                        state.updateLayer(layer.id, recordHistory = rec) {
                            (it as ShapeLayer).copy(
                                outlines = next,
                                strokeWidth = first?.width ?: 0f,
                                strokeColor = first?.color ?: 0xFFFFFFFF
                            )
                        }
                    }
                )
                else -> Unit
            }

            ObjectTool.BADGE -> if (layer is TextLayer) {
                TextBoxControl(layer, state, onPickBoxTexture = onPickBoxTexture)
            }

            ObjectTool.SHADOW -> when (layer) {
                is TextLayer -> TextShadowAndInnerControl(layer, state)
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
                        StudioColorPaletteRow(
                            selected = layer.shadowColor,
                            onSelect = { c -> state.updateLayer(layer.id) { (it as ShapeLayer).copy(shadowColor = (0xBB000000L) or (c and 0x00FFFFFFL)) } }
                        )
                    }
                }
                is ImageLayer -> ImageOrGroupShadowControl(
                    enabled = layer.shadowEnabled,
                    color = layer.shadowColor,
                    opacity = layer.shadowOpacity,
                    blur = layer.shadowBlur,
                    offsetX = layer.shadowOffsetX,
                    offsetY = layer.shadowOffsetY,
                    showOpacity = true,
                    onUpdate = { en, c, op, bl, ox, oy, rec ->
                        state.updateLayer(layer.id, recordHistory = rec) {
                            (it as ImageLayer).copy(
                                shadowEnabled = en,
                                shadowColor = c,
                                shadowOpacity = op,
                                shadowBlur = bl,
                                shadowOffsetX = ox,
                                shadowOffsetY = oy
                            )
                        }
                    }
                )
                is GroupLayer -> ImageOrGroupShadowControl(
                    enabled = layer.shadowEnabled,
                    color = layer.shadowColor,
                    opacity = 0.75f,
                    blur = layer.shadowBlur,
                    offsetX = layer.shadowOffsetX,
                    offsetY = layer.shadowOffsetY,
                    showOpacity = false,
                    onUpdate = { en, c, _, bl, ox, oy, rec ->
                        state.updateLayer(layer.id, recordHistory = rec) {
                            (it as GroupLayer).copy(
                                shadowEnabled = en,
                                shadowColor = (0xBB000000L) or (c and 0x00FFFFFFL),
                                shadowBlur = bl,
                                shadowOffsetX = ox,
                                shadowOffsetY = oy
                            )
                        }
                    }
                )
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
                                val withAlpha = (0xBB000000L) or (c and 0x00FFFFFFL)
                                state.updateLayer(layer.id) { (it as SvgLayer).copy(shadowColor = withAlpha) }
                            }
                        )
                    }
                }
                else -> Unit
            }

            ObjectTool.EXTRUDE -> if (layer is TextLayer) TextExtrudeControl(layer, state)
            ObjectTool.EMBOSS -> if (layer is TextLayer) TextEmbossControl(layer, state)
            ObjectTool.REFLECT_FADE -> if (layer is TextLayer) TextReflectAndFadeControl(layer, state)

            ObjectTool.SHAPE_KIND -> if (layer is ShapeLayer) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShapeKind.entries.filter { it != ShapeKind.CUSTOM_PATH }.forEach { kind ->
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
                ShapeFillAndModeControl(layer, state, onPickShapeTexture = onPickShapeTexture)
            }

            ObjectTool.RADIUS -> when (layer) {
                is ShapeLayer -> ShapeCornersAndStarControl(layer, state)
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

            // Phase 4 Image & SVG Border Tools
            ObjectTool.CROP -> if (layer is ImageLayer) ImageCropControl(layer, state)
            ObjectTool.BG_REMOVE -> if (layer is ImageLayer) ImageRemoveBgControl(layer, state, onToast)
            ObjectTool.ENHANCE -> if (layer is ImageLayer) ImageEnhanceControl(layer, state, onToast)
            ObjectTool.REPEAT_FRAME -> if (layer is ImageLayer || layer is SvgLayer || layer is TextLayer) RepeatBorderFrameControl(layer, state)
            ObjectTool.TINT -> if (layer is ImageLayer) ImageTintControl(layer, state)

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

            ObjectTool.ADJUST -> if (layer is ImageLayer) ImageAdjustControl(layer, state)

            ObjectTool.BORDER -> when (layer) {
                is ImageLayer -> MultiOutlineEditor(
                    outlines = layer.resolvedOutlines(),
                    showOutlineMode = true,
                    outlineMode = layer.outlineMode,
                    onUpdateOutlines = { next, rec ->
                        val first = next.firstOrNull()
                        state.updateLayer(layer.id, recordHistory = rec) {
                            (it as ImageLayer).copy(
                                outlines = next,
                                borderWidth = first?.width ?: 0f,
                                borderColor = first?.color ?: 0xFFFFFFFF
                            )
                        }
                    },
                    onUpdateMode = { m ->
                        state.updateLayer(layer.id) { (it as ImageLayer).copy(outlineMode = m) }
                    }
                )
                is GroupLayer -> MultiOutlineEditor(
                    outlines = layer.outlines,
                    showOutlineMode = true,
                    outlineMode = layer.outlineMode,
                    onUpdateOutlines = { next, rec ->
                        state.updateLayer(layer.id, recordHistory = rec) { (it as GroupLayer).copy(outlines = next) }
                    },
                    onUpdateMode = { m ->
                        state.updateLayer(layer.id) { (it as GroupLayer).copy(outlineMode = m) }
                    }
                )
                else -> Unit
            }

            ObjectTool.BLUR -> when (layer) {
                is ImageLayer -> LayerBlurControl(layer.blurKind, layer.blurAmount, layer.blurAngle) { k, a, ang, rec ->
                    state.updateLayer(layer.id, recordHistory = rec) {
                        (it as ImageLayer).copy(blurKind = k, blurAmount = a, blurAngle = ang)
                    }
                }
                is ShapeLayer -> LayerBlurControl(layer.blurKind, layer.blurAmount, layer.blurAngle) { k, a, ang, rec ->
                    state.updateLayer(layer.id, recordHistory = rec) {
                        (it as ShapeLayer).copy(blurKind = k, blurAmount = a, blurAngle = ang)
                    }
                }
                is GroupLayer -> LayerBlurControl(layer.blurKind, layer.blurAmount, layer.blurAngle) { k, a, ang, rec ->
                    state.updateLayer(layer.id, recordHistory = rec) {
                        (it as GroupLayer).copy(blurKind = k, blurAmount = a, blurAngle = ang)
                    }
                }
                else -> Unit
            }

            ObjectTool.REMOVE_COLOR -> when (layer) {
                is ImageLayer -> LayerRemoveColorsControl(layer, layer.colorRemovals) { next, rec ->
                    state.updateLayer(layer.id, recordHistory = rec) { (it as ImageLayer).copy(colorRemovals = next) }
                }
                is ShapeLayer -> LayerRemoveColorsControl(layer, layer.colorRemovals) { next, rec ->
                    state.updateLayer(layer.id, recordHistory = rec) { (it as ShapeLayer).copy(colorRemovals = next) }
                }
                is GroupLayer -> LayerRemoveColorsControl(layer, layer.colorRemovals) { next, rec ->
                    state.updateLayer(layer.id, recordHistory = rec) { (it as GroupLayer).copy(colorRemovals = next) }
                }
                else -> Unit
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
                                        s.copy(tintColor = s.tintColor ?: 0xFFFDE047, gradientEndColor = 0xFFB45309)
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
                                state.updateLayer(layer.id) { (it as SvgLayer).copy(tintColor = null, gradientEndColor = null) }
                            }
                        )
                    }
                }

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
                                    state.updateLayer(layer.id) { (it as SvgLayer).copy(tintColor = c1, gradientEndColor = c2) }
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(name, color = if (active) StudioColors.Accent else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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

            ObjectTool.FLIP -> {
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
                            .clickable { state.updateLayer(layer.id) { it.copyTransform(flipH = !it.flipH) } }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Flip Horizontal", color = if (layer.flipH) Color.White else StudioColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (layer.flipV) StudioColors.Accent else StudioColors.Card)
                            .border(1.dp, if (layer.flipV) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(12.dp))
                            .clickable { state.updateLayer(layer.id) { it.copyTransform(flipV = !it.flipV) } }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Flip Vertical", color = if (layer.flipV) Color.White else StudioColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            ObjectTool.TILT_3D -> UniversalTilt3DControl(layer, state)
            ObjectTool.BLEND -> UniversalBlendControl(layer, state)

            ObjectTool.POSITION -> {
                var stepPx by remember { mutableFloatStateOf(8f) }
                val baseRef = minOf(state.document.width, state.document.height).toFloat().coerceAtLeast(100f)
                val currentScalePct = ((layer.width / (baseRef * 0.5f)) * 100f).coerceIn(5f, 600f)

                var xField by remember(layer.id, layer.x.roundToInt()) { mutableStateOf(layer.x.roundToInt().toString()) }
                var yField by remember(layer.id, layer.y.roundToInt()) { mutableStateOf(layer.y.roundToInt().toString()) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = xField,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '-' }.take(5)
                            xField = clean
                            clean.toFloatOrNull()?.let { nx ->
                                state.updateLayer(layer.id, recordHistory = false) { it.copyTransform(x = nx) }
                            }
                        },
                        label = { Text("X px", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = yField,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '-' }.take(5)
                            yField = clean
                            clean.toFloatOrNull()?.let { ny ->
                                state.updateLayer(layer.id, recordHistory = false) { it.copyTransform(y = ny) }
                            }
                        },
                        label = { Text("Y px", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                StudioSliderRow(
                    label = "Scale (5% – 600%)",
                    valueText = "${currentScalePct.roundToInt()}%",
                    value = currentScalePct,
                    range = 5f..600f,
                    onChange = { pct -> state.scaleLayerByFactor(layer.id, pct / 100f, recordHistory = false) }
                )

                StudioSliderRow(
                    label = "Nudge Step",
                    valueText = "${stepPx.roundToInt()} px",
                    value = stepPx,
                    range = 1f..100f,
                    step = 1f,
                    onChange = { v -> stepPx = v.roundToInt().toFloat().coerceIn(1f, 100f) }
                )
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
                        Triple(CanvasAlign.LEFT, Icons.Rounded.AlignHorizontalLeft, "Align Left"),
                        Triple(CanvasAlign.CENTER_H, Icons.Rounded.AlignHorizontalCenter, "Center Horizontal"),
                        Triple(CanvasAlign.RIGHT, Icons.Rounded.AlignHorizontalRight, "Align Right"),
                        Triple(CanvasAlign.TOP, Icons.Rounded.AlignVerticalTop, "Align Top"),
                        Triple(CanvasAlign.CENTER_V, Icons.Rounded.AlignVerticalCenter, "Center Vertical"),
                        Triple(CanvasAlign.BOTTOM, Icons.Rounded.AlignVerticalBottom, "Align Bottom")
                    ).forEach { (align, icon, desc) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(StudioColors.Card)
                                .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
                                .clickable { state.alignLayer(layer.id, align) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = desc,
                                tint = StudioColors.TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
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

@Composable
private fun TextFontStudioControl(
    layer: TextLayer,
    state: PosterStudioState,
    fontLibraryVersion: Int,
    onImportFonts: () -> Unit,
    onFontLibraryChanged: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val hasUrduScript = remember(layer.text) { FontLibrary.isUrduOrArabicText(layer.text) }

    // Tabs: 0 = All, 1 = Urdu, 2 = English, 3 = Saved (Downloaded + Imported), 4 = System
    var selectedTab by remember(layer.id) { mutableIntStateOf(if (hasUrduScript) 1 else 0) }
    var searchQuery by remember { mutableStateOf("") }
    var downloadingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var localCatalogVersion by remember { mutableIntStateOf(0) }

    val catalogKey = fontLibraryVersion + localCatalogVersion * 1000
    val customFonts = remember(catalogKey) { FontLibrary.listCustomFonts(context) }
    val onlineFonts = remember(catalogKey) { FontLibrary.listOnlineCatalogFonts(context) }
    val assetFonts = remember(catalogKey) { FontLibrary.listAssetFonts(context) }

    val urduFonts = remember(onlineFonts, assetFonts) {
        val merged = LinkedHashMap<String, StudioFontItem>()
        onlineFonts.filter { it.category == "Urdu" }.forEach { merged[it.id] = it }
        assetFonts.filter { it.category == "Urdu" }.forEach { if (!merged.containsKey(it.id)) merged[it.id] = it }
        merged.values.toList()
    }
    val englishFonts = remember(onlineFonts, assetFonts) {
        val merged = LinkedHashMap<String, StudioFontItem>()
        onlineFonts.filter { it.category == "English" }.forEach { merged[it.id] = it }
        assetFonts.filter { it.category != "Urdu" }.forEach { if (!merged.containsKey(it.id)) merged[it.id] = it }
        merged.values.toList()
    }
    val savedOfflineFonts = remember(customFonts, onlineFonts) {
        customFonts + onlineFonts.filter { it.isDownloaded }
    }
    val allPresets = FontStylePreset.entries

    val samplePreview = remember(layer.text, layer.uppercase) {
        val raw = if (layer.uppercase) layer.text.uppercase() else layer.text
        raw.trim().replace('\n', ' ').take(22).ifBlank { "Forma Studio Aa" }
    }
    val urduSamplePreview = remember(layer.text, hasUrduScript) {
        if (hasUrduScript) layer.text.trim().replace('\n', ' ').take(24)
        else "خوش آمدید  •  بسم اللہ"
    }

    val query = searchQuery.trim().lowercase()
    val filteredSaved = remember(savedOfflineFonts, query) {
        if (query.isEmpty()) savedOfflineFonts else savedOfflineFonts.filter {
            it.displayName.lowercase().contains(query) || it.styleTag.lowercase().contains(query)
        }
    }
    val filteredUrdu = remember(urduFonts, query) {
        if (query.isEmpty()) urduFonts else urduFonts.filter {
            it.displayName.lowercase().contains(query) || it.styleTag.lowercase().contains(query)
        }
    }
    val filteredEnglish = remember(englishFonts, query) {
        if (query.isEmpty()) englishFonts else englishFonts.filter {
            it.displayName.lowercase().contains(query) || it.styleTag.lowercase().contains(query)
        }
    }
    val filteredPresets = remember(allPresets, query) {
        if (query.isEmpty()) allPresets else allPresets.filter { it.displayName.lowercase().contains(query) }
    }

    fun applyFontItem(item: StudioFontItem, autoRtl: Boolean) {
        state.updateLayer(layer.id) {
            val t = it as TextLayer
            t.copy(
                customFontName = item.id,
                isRtl = if (autoRtl && FontLibrary.isUrduOrArabicText(t.text)) true else t.isRtl
            )
        }
    }

    fun handleOnlineOrLocalTap(item: StudioFontItem, autoRtl: Boolean) {
        if (!item.isOnline || item.isDownloaded) {
            applyFontItem(item, autoRtl)
            return
        }
        if (item.id in downloadingIds) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        downloadingIds = downloadingIds + item.id
        scope.launch {
            val res = FontLibrary.downloadOnlineFont(context, item.id)
            downloadingIds = downloadingIds - item.id
            if (res.success) {
                localCatalogVersion++
                onFontLibraryChanged()
                state.notifyFontLoaded()
                applyFontItem(item.copy(isDownloaded = true), autoRtl)
            }
            onToast(res.message)
        }
    }

    fun handleDeleteFont(item: StudioFontItem) {
        val removed = if (item.isCustom) {
            FontLibrary.deleteCustomFont(context, item.id)
        } else {
            FontLibrary.deleteDownloadedFont(context, item.id)
        }
        if (removed) {
            if (layer.customFontName == item.id) {
                state.updateLayer(layer.id) {
                    val t = it as TextLayer
                    t.copy(customFontName = null)
                }
            }
            localCatalogVersion++
            onFontLibraryChanged()
            state.notifyFontLoaded()
            onToast("\"${item.displayName}\" removed")
        }
    }

    // Top row: Clean compact category tabs + sleek Icon-Only Import Font button (no redundant text)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            listOf(
                0 to "All",
                1 to "Urdu",
                2 to "English",
                3 to "Saved (${savedOfflineFonts.size})",
                4 to "System"
            ).forEach { (tabIdx, title) ->
                val active = selectedTab == tabIdx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) StudioColors.Accent else StudioColors.Card)
                        .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(9.dp))
                        .clickable { selectedTab = tabIdx }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (active) Color.White else StudioColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        // Sleek Icon-Only Import Font Button (.ttf / .otf / .zip)
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(StudioColors.Accent)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onImportFonts()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.FileUpload,
                contentDescription = "Import font file",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }

    // Compact Search bar
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(StudioColors.Card)
            .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = StudioColors.TextMuted,
            modifier = Modifier.size(15.dp)
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (searchQuery.isEmpty()) {
                Text(
                    text = "Search Urdu, Nastaliq, English fonts...",
                    color = StudioColors.TextMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1
                )
            }
            BasicTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                textStyle = TextStyle(
                    color = StudioColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(StudioColors.Accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (searchQuery.isNotEmpty()) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Clear",
                tint = StudioColors.TextMuted,
                modifier = Modifier
                    .size(15.dp)
                    .clickable { searchQuery = "" }
            )
        }
    }

    val showSavedOnly = selectedTab == 3
    val showCustomInAll = selectedTab == 0 && customFonts.isNotEmpty()
    val showUrdu = selectedTab == 0 || selectedTab == 1
    val showEnglish = selectedTab == 0 || selectedTab == 2
    val showSystem = selectedTab == 0 || selectedTab == 4

    // Saved Tab (Offline Downloaded + Device Imported Fonts)
    if (showSavedOnly) {
        if (filteredSaved.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.Card)
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
                    .clickable { onImportFonts() }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(StudioColors.AccentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        tint = StudioColors.Accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "No Saved Fonts Yet",
                        color = StudioColors.TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Download any online font or tap upload to add .ttf / .otf / .zip",
                        color = StudioColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                filteredSaved.forEach { item ->
                    val active = layer.customFontName == item.id
                    val previewFamily = remember(item.id, catalogKey) {
                        FontLibrary.loadComposeFontFamily(context, item)
                    }
                    val isUrduItem = item.category == "Urdu"
                    StudioFontRowCard(
                        previewText = if (isUrduItem) urduSamplePreview else samplePreview,
                        fontName = item.displayName,
                        subtitle = if (item.styleTag.isNotBlank()) "${item.styleTag} • Offline" else "Offline",
                        fontFamily = previewFamily,
                        active = active,
                        isOnlinePending = false,
                        isDownloading = false,
                        canDelete = true,
                        onClick = { applyFontItem(item, autoRtl = isUrduItem) },
                        onDelete = { handleDeleteFont(item) }
                    )
                }
            }
        }
    }

    // Imported Custom Fonts inside All tab
    if (showCustomInAll) {
        val matchedCustom = if (query.isEmpty()) customFonts else customFonts.filter { it.displayName.lowercase().contains(query) }
        if (matchedCustom.isNotEmpty()) {
            Text(
                text = "IMPORTED",
                color = StudioColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                matchedCustom.forEach { item ->
                    val active = layer.customFontName == item.id
                    val previewFamily = remember(item.id, catalogKey) {
                        FontLibrary.loadComposeFontFamily(context, item)
                    }
                    StudioFontRowCard(
                        previewText = samplePreview,
                        fontName = item.displayName,
                        subtitle = "Imported • Offline",
                        fontFamily = previewFamily,
                        active = active,
                        isOnlinePending = false,
                        isDownloading = false,
                        canDelete = true,
                        onClick = { applyFontItem(item, autoRtl = false) },
                        onDelete = { handleDeleteFont(item) }
                    )
                }
            }
        }
    }

    // Online Urdu & Calligraphy Fonts (On-demand Download + Permanent Offline Cache)
    if (showUrdu && filteredUrdu.isNotEmpty()) {
        if (selectedTab == 0) {
            Text(
                text = "URDU & CALLIGRAPHY (${filteredUrdu.size})",
                color = StudioColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            filteredUrdu.forEach { item ->
                val active = layer.customFontName == item.id
                val isPending = item.isOnline && !item.isDownloaded
                val isBusy = item.id in downloadingIds
                val previewFamily = remember(item.id, item.isDownloaded, catalogKey) {
                    if (isPending) null else FontLibrary.loadComposeFontFamily(context, item)
                }
                StudioFontRowCard(
                    previewText = if (isPending) item.displayName else urduSamplePreview,
                    fontName = if (isPending) "${item.styleTag} • ${item.sizeKb} KB" else item.displayName,
                    subtitle = if (isPending) "" else item.styleTag,
                    fontFamily = previewFamily,
                    active = active,
                    isOnlinePending = isPending,
                    isDownloading = isBusy,
                    canDelete = item.isOnline && item.isDownloaded,
                    onClick = { handleOnlineOrLocalTap(item, autoRtl = true) },
                    onDelete = { handleDeleteFont(item) }
                )
            }
        }
    }

    // Online English Designer Fonts (On-demand Download + Permanent Offline Cache)
    if (showEnglish && filteredEnglish.isNotEmpty()) {
        if (selectedTab == 0) {
            Text(
                text = "ENGLISH DESIGNER (${filteredEnglish.size})",
                color = StudioColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            filteredEnglish.forEach { item ->
                val active = layer.customFontName == item.id
                val isPending = item.isOnline && !item.isDownloaded
                val isBusy = item.id in downloadingIds
                val previewFamily = remember(item.id, item.isDownloaded, catalogKey) {
                    if (isPending) null else FontLibrary.loadComposeFontFamily(context, item)
                }
                StudioFontRowCard(
                    previewText = if (isPending) item.displayName else samplePreview,
                    fontName = if (isPending) "${item.styleTag} • ${item.sizeKb} KB" else item.displayName,
                    subtitle = if (isPending) "" else item.styleTag,
                    fontFamily = previewFamily,
                    active = active,
                    isOnlinePending = isPending,
                    isDownloading = isBusy,
                    canDelete = item.isOnline && item.isDownloaded,
                    onClick = { handleOnlineOrLocalTap(item, autoRtl = false) },
                    onDelete = { handleDeleteFont(item) }
                )
            }
        }
    }

    // Built-in System Presets
    if (showSystem && filteredPresets.isNotEmpty()) {
        if (selectedTab == 0) {
            Text(
                text = "SYSTEM",
                color = StudioColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            filteredPresets.forEach { preset ->
                val active = layer.customFontName == null && layer.fontStyle == preset
                val previewFamily = remember(preset) {
                    FontLibrary.loadPresetComposeFontFamily(preset)
                }
                StudioFontRowCard(
                    previewText = samplePreview,
                    fontName = preset.displayName,
                    subtitle = "",
                    fontFamily = previewFamily,
                    active = active,
                    isOnlinePending = false,
                    isDownloading = false,
                    canDelete = false,
                    onClick = {
                        state.updateLayer(layer.id) {
                            val t = it as TextLayer
                            t.copy(fontStyle = preset, customFontName = null)
                        }
                    },
                    onDelete = {}
                )
            }
        }
    }
}

@Composable
private fun StudioFontRowCard(
    previewText: String,
    fontName: String,
    subtitle: String = "",
    fontFamily: androidx.compose.ui.text.font.FontFamily?,
    active: Boolean,
    isOnlinePending: Boolean,
    isDownloading: Boolean,
    canDelete: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) StudioColors.AccentSoft else StudioColors.Card)
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) StudioColors.Accent else StudioColors.Border,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = previewText,
                color = StudioColors.TextPrimary,
                fontFamily = fontFamily,
                fontSize = if (isOnlinePending) 13.5.sp else 15.sp,
                fontWeight = if (isOnlinePending) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = if (subtitle.isNotBlank()) "$fontName  •  $subtitle" else fontName
            Text(
                text = meta,
                color = if (active) StudioColors.Accent else StudioColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        when {
            isDownloading -> {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(StudioColors.AccentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = StudioColors.Accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            isOnlinePending -> {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(StudioColors.AccentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDownload,
                        contentDescription = "Download font",
                        tint = StudioColors.Accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            else -> {
                if (active) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = StudioColors.Accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (canDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete Font",
                        tint = StudioColors.TextMuted,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDelete)
                            .padding(3.dp)
                    )
                }
            }
        }
    }
}


