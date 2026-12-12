package com.formastudio.poster.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import com.formastudio.poster.ui.theme.LocalStudioColors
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.data.PosterTemplates
import com.formastudio.poster.engine.BitmapCache
import com.formastudio.poster.engine.PosterRenderer
import com.formastudio.poster.engine.SvgLibrary
import com.formastudio.poster.model.*
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.StudioColors
import kotlin.math.roundToInt

enum class StudioSheetTab(val title: String) {
    TEMPLATES("Templates"),
    TEXT("Add Text"),
    ELEMENTS("Shapes & Vectors"),
    PHOTOS("Photos"),
    BACKDROP("Canvas & Backdrop"),
    EFFECTS("Effects & Finish"),
    LAYERS("Layers"),
    INSPECTOR("Edit Layer"),
    CANVAS_SIZE("Canvas Size"),
    EXPORT("Export Poster")
}

@Composable
fun TemplatesSheetContent(
    state: PosterStudioState,
    onApplied: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PosterTemplates.templates.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { tpl ->
                    val isCurrent = state.document.title == tpl.title
                    val thumb = remember(tpl.previewResName) {
                        BitmapCache.getDrawableBitmap(context, tpl.previewResName, 420)?.asImageBitmap()
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(StudioColors.Card)
                            .border(
                                width = if (isCurrent) 2.dp else 1.dp,
                                color = if (isCurrent) StudioColors.Accent else StudioColors.Border,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                state.applyTemplate(tpl)
                                onApplied()
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(136.dp)
                                .background(Color(0xFF0E1322))
                        ) {
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb,
                                    contentDescription = tpl.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color(0xCC0A0C12))
                                            )
                                        )
                                )
                            } else {
                                // Clean Swiss Graphic preview motif
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFF0B1120), Color(0xFF1D4ED8))
                                            )
                                        )
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .align(Alignment.TopEnd)
                                            .offset(x = (-14).dp, y = 14.dp)
                                            .clip(CircleShape)
                                            .background(Color(tpl.accentColor))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .align(Alignment.CenterStart)
                                            .offset(x = 16.dp, y = (-6).dp)
                                            .border(3.dp, StudioColors.Gold, CircleShape)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = tpl.category.uppercase(),
                                    color = Color(tpl.accentColor),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = tpl.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
fun TextAddSheetContent(
    state: PosterStudioState,
    onAdded: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val presets = listOf(
            Triple("headline", "Bold Display Headline", "Large impactful poster title"),
            Triple("subhead", "Editorial Subheading", "Clean wide-tracked secondary line"),
            Triple("badge", "Accent Pill Badge", "High-contrast callout tag or date chip"),
            Triple("caption", "Minimal Footer Caption", "Event venue, time, or credit details")
        )
        presets.forEach { (key, title, desc) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.Card)
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                    .clickable {
                        state.addTextPreset(key)
                        onAdded()
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = StudioColors.TextPrimary,
                        fontSize = if (key == "headline") 18.sp else 15.sp,
                        fontWeight = if (key == "headline") FontWeight.ExtraBold else FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = desc,
                        color = StudioColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Title,
                    contentDescription = null,
                    tint = StudioColors.Accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
fun ElementsSheetContent(
    state: PosterStudioState,
    onImportSvgFromPhone: () -> Unit,
    onAdded: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalStudioColors.current.isDark
    val previewShapeColor = if (isDark) "#E2E8F0" else "#1E293B"
    val svgCatalog = remember { SvgLibrary.loadCatalog(context) }

    var showSvgMode by remember { mutableStateOf(true) }
    var selectedCategory by remember { mutableStateOf("All") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Switcher: Vector SVGs | Basic Shapes
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioColors.Card)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(true to "Vector SVGs", false to "Basic Shapes").forEach { (isSvg, label) ->
                val active = showSvgMode == isSvg
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) StudioColors.Accent else Color.Transparent)
                        .clickable { showSvgMode = isSvg }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else StudioColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (showSvgMode) {
            // Direct .SVG Import from Phone Storage
            OutlinedButton(
                onClick = onImportSvgFromPhone,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Import .SVG File from Phone", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }

            // Auto-discovered Category Tabs from assets/svgs/
            val categoryNames = remember(svgCatalog) { listOf("All") + svgCatalog.map { it.name } }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categoryNames.forEach { cat ->
                    val active = selectedCategory == cat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (active) StudioColors.Accent else StudioColors.Card)
                            .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(99.dp))
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 13.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = cat,
                            color = if (active) Color.White else StudioColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            val visibleItems = remember(svgCatalog, selectedCategory) {
                if (selectedCategory == "All") {
                    svgCatalog.flatMap { it.items }
                } else {
                    svgCatalog.firstOrNull { it.name == selectedCategory }?.items ?: emptyList()
                }
            }

            if (visibleItems.isEmpty()) {
                Text(
                    text = "Add .svg files inside assets/svgs/ via GitHub or import from your phone above.",
                    color = StudioColors.TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                visibleItems.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { item ->
                            val previewBmp = remember(item.assetPath, isDark) {
                                SvgLibrary.getPreviewBitmap(context, item.assetPath, 144, isDark)?.asImageBitmap()
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(StudioColors.Card)
                                    .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                                    .clickable {
                                        val svg = SvgLibrary.getSvgFromAsset(context, item.assetPath)
                                        val ratio = if (svg != null) SvgLibrary.aspectRatioOf(svg) else 1f
                                        state.addSvgAsset(item.assetPath, item.title, ratio)
                                        onAdded()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(56.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (previewBmp != null) {
                                        Image(
                                            bitmap = previewBmp,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Category,
                                            contentDescription = item.title,
                                            tint = StudioColors.TextMuted
                                        )
                                    }
                                }
                                Text(
                                    text = item.title,
                                    color = StudioColors.TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            ShapeKind.entries.chunked(4).forEach { rowShapes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowShapes.forEach { kind ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(StudioColors.Card)
                                .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                                .clickable {
                                    state.addShape(kind)
                                    onAdded()
                                }
                                .padding(vertical = 12.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Canvas(modifier = Modifier.size(34.dp)) {
                                val w = size.width
                                val h = if (kind == ShapeKind.DIVIDER_LINE) 6.dp.toPx() else size.height
                                val topOffset = (size.height - h) * 0.5f
                                drawIntoCanvas { canvas ->
                                    val nc = canvas.nativeCanvas
                                    nc.save()
                                    nc.translate(0f, topOffset)
                                    val path = PosterRenderer.buildShapePath(kind, w, h, 8.dp.toPx())
                                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                        color = android.graphics.Color.parseColor(previewShapeColor)
                                        style = android.graphics.Paint.Style.FILL
                                    }
                                    nc.drawPath(path, paint)
                                    nc.restore()
                                }
                            }
                            Text(
                                text = kind.label,
                                color = StudioColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                    repeat(4 - rowShapes.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
fun PhotosSheetContent(
    state: PosterStudioState,
    onPickFromGallery: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onPickFromGallery,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent)
        ) {
            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Import Photo from Phone Gallery", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }

        Text(
            text = "STUDIO EDITORIAL PHOTOS",
            color = StudioColors.TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        PosterTemplates.stockPhotos.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { photo ->
                    val bmp = remember(photo.resName) {
                        BitmapCache.getDrawableBitmap(context, photo.resName, 400)?.asImageBitmap()
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(StudioColors.Card)
                            .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clickable {
                                    state.addStockPhoto(photo.resName, photo.title)
                                    onDone()
                                }
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = photo.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = photo.title,
                                color = StudioColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Set BG",
                                color = StudioColors.Accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        state.updateBackground { bg ->
                                            bg.copy(
                                                type = BackgroundType.IMAGE,
                                                imageResName = photo.resName,
                                                customImageUri = null
                                            )
                                        }
                                        onDone()
                                    }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
fun BackdropSheetContent(
    state: PosterStudioState,
    onPickBackdropImage: () -> Unit
) {
    val bg = state.document.background
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Mode Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioColors.Card)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                BackgroundType.SOLID to "Solid",
                BackgroundType.GRADIENT to "Gradient",
                BackgroundType.IMAGE to "Photo",
                BackgroundType.TRANSPARENT to "PNG"
            ).forEach { (type, label) ->
                val active = bg.type == type
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) StudioColors.Accent else Color.Transparent)
                        .clickable {
                            state.updateBackground { it.copy(type = type) }
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else StudioColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        when (bg.type) {
            BackgroundType.SOLID -> {
                StudioColorPaletteRow(
                    selected = bg.solidColor,
                    onSelect = { color ->
                        state.updateBackground { it.copy(type = BackgroundType.SOLID, solidColor = color) }
                    }
                )
            }
            BackgroundType.GRADIENT -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PosterTemplates.gradientPresets.forEach { preset ->
                        val colors = buildList {
                            add(Color(preset.start))
                            preset.mid?.let { add(Color(it)) }
                            add(Color(preset.end))
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable {
                                state.updateBackground {
                                    it.copy(
                                        type = BackgroundType.GRADIENT,
                                        gradientStart = preset.start,
                                        gradientMid = preset.mid,
                                        gradientEnd = preset.end,
                                        gradientAngle = preset.angle
                                    )
                                }
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 68.dp, height = 46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Brush.linearGradient(colors))
                                    .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
                            )
                            Text(
                                text = preset.name,
                                color = StudioColors.TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
                StudioSliderRow(
                    label = "Gradient Angle",
                    valueText = "${bg.gradientAngle.roundToInt()}°",
                    value = bg.gradientAngle,
                    range = 0f..360f,
                    onChange = { angle ->
                        state.updateBackground { it.copy(gradientAngle = angle) }
                    }
                )
            }
            BackgroundType.IMAGE -> {
                OutlinedButton(
                    onClick = onPickBackdropImage,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Choose Backdrop Photo from Gallery")
                }
                StudioSliderRow(
                    label = "Dark Scrim Overlay",
                    valueText = "${(bg.scrimOpacity * 100).roundToInt()}%",
                    value = bg.scrimOpacity,
                    range = 0f..0.85f,
                    onChange = { v -> state.updateBackground { it.copy(scrimOpacity = v) } }
                )
            }
            BackgroundType.TRANSPARENT -> {
                Text(
                    text = "Transparent canvas enabled. Export as PNG for clean sticker, logo, and overlay cutouts.",
                    color = StudioColors.TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.Card)
                        .padding(12.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
fun EffectsSheetContent(state: PosterStudioState) {
    val bg = state.document.background
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "FINISH PRESETS",
            color = StudioColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple("Clean Digital", 0f, 0f),
                Triple("35mm Film", 0.28f, 0.30f),
                Triple("Editorial Noir", 0.22f, 0.58f),
                Triple("Warm Print", 0.16f, 0.20f)
            ).forEach { (label, grain, vig) ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioColors.Card)
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
                        .clickable {
                            state.updateBackground { it.copy(grainAmount = grain, vignetteAmount = vig) }
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(label, color = StudioColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        StudioSliderRow(
            label = "Film Grain Texture",
            valueText = "${(bg.grainAmount * 100).roundToInt()}%",
            value = bg.grainAmount,
            range = 0f..0.6f,
            onChange = { v -> state.updateBackground { it.copy(grainAmount = v) } }
        )

        StudioSliderRow(
            label = "Editorial Vignette",
            valueText = "${(bg.vignetteAmount * 100).roundToInt()}%",
            value = bg.vignetteAmount,
            range = 0f..0.8f,
            onChange = { v -> state.updateBackground { it.copy(vignetteAmount = v) } }
        )

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
fun LayersSheetContent(
    state: PosterStudioState,
    onEditSelected: () -> Unit
) {
    val layersReversed = state.document.layers.reversed()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (layersReversed.isEmpty()) {
            Text(
                text = "No layers yet. Add text, shapes, or photos from the dock below.",
                color = StudioColors.TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 20.dp)
            )
        } else {
            layersReversed.forEach { layer ->
                val isSelected = layer.id == state.selectedLayerId
                val typeTag = when (layer) {
                    is TextLayer -> "TEXT"
                    is ShapeLayer -> "SHAPE"
                    is ImageLayer -> "PHOTO"
                    is SvgLayer -> "SVG VECTOR"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) StudioColors.AccentSoft else StudioColors.Card)
                        .border(
                            1.dp,
                            if (isSelected) StudioColors.Accent else StudioColors.Border,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            state.selectLayer(layer.id)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = layer.name,
                            color = StudioColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = typeTag,
                            color = StudioColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    SmallLayerIconBtn(Icons.Rounded.ArrowUpward, "Move Up") {
                        state.moveLayerOrder(layer.id, +1)
                    }
                    SmallLayerIconBtn(Icons.Rounded.ArrowDownward, "Move Down") {
                        state.moveLayerOrder(layer.id, -1)
                    }
                    SmallLayerIconBtn(
                        icon = if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        desc = "Visibility",
                        tint = if (layer.visible) StudioColors.TextPrimary else StudioColors.TextMuted
                    ) {
                        state.toggleVisibility(layer.id)
                    }
                    SmallLayerIconBtn(
                        icon = if (layer.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        desc = "Lock",
                        tint = if (layer.locked) StudioColors.Gold else StudioColors.TextSecondary
                    ) {
                        state.toggleLock(layer.id)
                    }
                    SmallLayerIconBtn(Icons.Rounded.Edit, "Edit", tint = StudioColors.Accent) {
                        state.selectLayer(layer.id)
                        onEditSelected()
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
fun CanvasSizeSheetContent(
    state: PosterStudioState,
    onDone: () -> Unit
) {
    val doc = state.document
    var customW by remember(doc.width) { mutableStateOf(doc.width.toString()) }
    var customH by remember(doc.height) { mutableStateOf(doc.height.toString()) }
    val parsedW = customW.toIntOrNull()
    val parsedH = customH.toIntOrNull()
    val canApplyCustom = parsedW != null && parsedH != null && parsedW in 200..4096 && parsedH in 200..4096

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Manual Custom Pixel Size Editor
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(StudioColors.Card)
                .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "CUSTOM PIXEL SIZE (200 – 4096 PX)",
                color = StudioColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customW,
                    onValueChange = { s -> customW = s.filter { it.isDigit() }.take(4) },
                    label = { Text("Width px") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val tmp = customW
                        customW = customH
                        customH = tmp
                    }
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap", tint = StudioColors.Accent)
                }
                OutlinedTextField(
                    value = customH,
                    onValueChange = { s -> customH = s.filter { it.isDigit() }.take(4) },
                    label = { Text("Height px") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            Button(
                enabled = canApplyCustom,
                onClick = {
                    if (canApplyCustom) {
                        state.resizeCanvasCustom(parsedW!!, parsedH!!)
                        onDone()
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
            ) {
                Text("Apply Custom Size (${customW.ifBlank { "0" }} × ${customH.ifBlank { "0" }} px)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        Text(
            text = "STANDARD PRESETS",
            color = StudioColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        PosterSizePreset.entries.forEach { preset ->
            val active = doc.width == preset.width && doc.height == preset.height
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (active) StudioColors.AccentSoft else StudioColors.Card)
                    .border(
                        1.dp,
                        if (active) StudioColors.Accent else StudioColors.Border,
                        RoundedCornerShape(14.dp)
                    )
                    .clickable {
                        state.resizeCanvas(preset)
                        onDone()
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "${preset.label} (${preset.ratioLabel})",
                        color = StudioColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${preset.width} × ${preset.height} px base",
                        color = StudioColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                if (active) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = StudioColors.Accent
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
fun ExportSheetContent(
    state: PosterStudioState,
    options: ExportOptions,
    isExporting: Boolean,
    onOptionsChange: (ExportOptions) -> Unit,
    onSaveGallery: () -> Unit,
    onShare: () -> Unit
) {
    val doc = state.document
    val outW = doc.width * options.scale
    val outH = doc.height * options.scale

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Output resolution summary card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(StudioColors.Card)
                .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "OUTPUT RESOLUTION",
                    color = StudioColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "$outW × $outH px",
                    color = StudioColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = when (options.scale) {
                    3 -> "4K • 300 DPI"
                    2 -> "ULTRA HD"
                    else -> "STANDARD"
                },
                color = StudioColors.Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Format Picker
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExportFormat.entries.forEach { fmt ->
                val active = options.format == fmt
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) StudioColors.Accent else StudioColors.Card)
                        .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(12.dp))
                        .clickable { onOptionsChange(options.copy(format = fmt)) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = fmt.ext.uppercase(),
                        color = if (active) Color.White else StudioColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Scale Picker
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(1 to "1× Fast", 2 to "2× HD", 3 to "3× 4K Print").forEach { (sc, label) ->
                val active = options.scale == sc
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) StudioColors.AccentSoft else StudioColors.Card)
                        .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(12.dp))
                        .clickable { onOptionsChange(options.copy(scale = sc)) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) StudioColors.TextPrimary else StudioColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (options.format != ExportFormat.PNG) {
            StudioSliderRow(
                label = "Compression Quality",
                valueText = "${options.quality}%",
                value = options.quality.toFloat(),
                range = 65f..100f,
                onChange = { q -> onOptionsChange(options.copy(quality = q.roundToInt())) }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioColors.Card)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Print Crop Marks", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("Add white bleed margin & corner trim marks", color = StudioColors.TextSecondary, fontSize = 11.sp)
            }
            Switch(
                checked = options.includeCropMarks,
                onCheckedChange = { onOptionsChange(options.copy(includeCropMarks = it)) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onSaveGallery,
                enabled = !isExporting,
                modifier = Modifier
                    .weight(1.25f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent)
            ) {
                if (isExporting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save to Gallery", fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = onShare,
                enabled = !isExporting,
                modifier = Modifier
                    .weight(0.95f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share", fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
fun StudioColorPaletteRow(
    selected: Long?,
    onSelect: (Long) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PosterTemplates.studioSwatches.forEach { argb ->
            val active = selected == argb
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (active) 2.5.dp else 1.dp,
                        color = if (active) StudioColors.Accent else Color(0x55FFFFFF),
                        shape = CircleShape
                    )
                    .clickable { onSelect(argb) }
            )
        }
    }
}

@Composable
fun StudioSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, color = StudioColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(text = valueText, color = StudioColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = StudioColors.Accent,
                inactiveTrackColor = StudioColors.CardElevated
            ),
            modifier = Modifier.height(34.dp)
        )
    }
}

@Composable
private fun SmallLayerIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    tint: Color = StudioColors.TextSecondary,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(StudioColors.CardElevated)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = desc, tint = tint, modifier = Modifier.size(16.dp))
    }
}
