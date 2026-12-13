package com.formastudio.poster.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import com.formastudio.poster.ui.theme.LocalStudioColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.data.PosterTemplates
import com.formastudio.poster.data.StudioPrefsStore
import com.formastudio.poster.engine.BitmapCache
import com.formastudio.poster.engine.FontLibrary
import com.formastudio.poster.engine.ImageEffectsEngine
import com.formastudio.poster.engine.PaintShaderFactory
import com.formastudio.poster.engine.PosterRenderer
import com.formastudio.poster.engine.SvgAssetItem
import com.formastudio.poster.engine.SvgFolderNode
import com.formastudio.poster.engine.SvgLibrary
import com.formastudio.poster.model.*
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.StudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class StudioSheetTab(val title: String) {
    TEMPLATES("Templates"),
    TEXT("Add Text"),
    ELEMENTS("Shapes & Vectors"),
    PHOTOS("Photos"),
    BACKDROP("Canvas & Backdrop"),
    EFFECTS("Page FX & Grid"),
    LAYERS("Layers"),
    PAGES("Pages"),
    INSPECTOR("Edit Layer"),
    CANVAS_SIZE("Canvas Size"),
    PROJECT_MENU("Project Menu"),
    BACKUPS("Backups & Restore"),
    EXPORT("Export Poster")
}

@Composable
fun rememberTemplatePreviewBitmap(spec: TemplateSpec): ImageBitmap? {
    val context = LocalContext.current
    val staticThumb = remember(spec.previewResName) {
        if (!spec.previewResName.isNullOrBlank()) {
            BitmapCache.getDrawableBitmap(context, spec.previewResName, 420)?.asImageBitmap()
        } else null
    }
    if (staticThumb != null) return staticThumb

    val rendered by produceState<ImageBitmap?>(initialValue = null, key1 = spec.id) {
        value = withContext(Dispatchers.IO) {
            val bmp = BitmapCache.getOrCreateCachedBitmap("tpl_live_prev_${spec.id}") {
                runCatching {
                    val doc = spec.builder()
                    val aspect = doc.width.toFloat() / doc.height.coerceAtLeast(1).toFloat()
                    val maxSide = 360f
                    val bw: Int
                    val bh: Int
                    if (aspect >= 1f) {
                        bw = maxSide.roundToInt()
                        bh = (maxSide / aspect).roundToInt().coerceAtLeast(120)
                    } else {
                        bh = maxSide.roundToInt()
                        bw = (maxSide * aspect).roundToInt().coerceAtLeast(120)
                    }
                    val out = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888)
                    val c = android.graphics.Canvas(out)
                    val sx = bw.toFloat() / doc.width.coerceAtLeast(1).toFloat()
                    val sy = bh.toFloat() / doc.height.coerceAtLeast(1).toFloat()
                    c.scale(sx, sy)
                    PosterRenderer.drawDocument(context, c, doc, forExport = false, maxExportDim = 480)
                    out
                }.getOrNull()
            }
            bmp?.asImageBitmap()
        }
    }
    return rendered
}

@Composable
fun TemplatesSheetContent(
    state: PosterStudioState,
    onApplied: () -> Unit
) {
    val categories = remember {
        listOf("All") + PosterTemplates.templates.map { it.category }.distinct()
    }
    var selectedCategory by remember { mutableStateOf("All") }
    val filteredTemplates = remember(selectedCategory) {
        if (selectedCategory == "All") PosterTemplates.templates
        else PosterTemplates.templates.filter { it.category == selectedCategory }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            categories.forEach { cat ->
                val active = selectedCategory == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) StudioColors.Accent else StudioColors.Card)
                        .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(10.dp))
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = cat,
                        color = if (active) Color.White else StudioColors.TextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        filteredTemplates.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { tpl ->
                    val isCurrent = state.document.title == tpl.title
                    val thumb = rememberTemplatePreviewBitmap(tpl)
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
                                .height(152.dp)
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
                                                0.45f to Color.Transparent,
                                                1.0f to Color(0xD90A0C12)
                                            )
                                        )
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFF0B1120), Color(tpl.accentColor).copy(alpha = 0.45f))
                                            )
                                        )
                                )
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
            Triple("caption", "Minimal Footer Caption", "Event venue, time, or credit details"),
            Triple("text_border", "Text Border Frame", "Repeat any text or calligraphy around all 4 edges")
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
                    imageVector = if (key == "text_border") Icons.Rounded.CropFree else Icons.Rounded.Title,
                    contentDescription = null,
                    tint = StudioColors.Accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        HorizontalDivider(
            color = StudioColors.Border.copy(alpha = 0.7f),
            modifier = Modifier.padding(vertical = 4.dp)
        )

        Text(
            text = "URDU & ISLAMIC CALLIGRAPHY (1-TAP)",
            color = StudioColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        val context = LocalContext.current
        PosterTemplates.urduSnippets.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { snippet ->
                    val previewFamily = remember(snippet.fontAssetId) {
                        FontLibrary.loadComposeFontFamilyById(context, snippet.fontAssetId)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(13.dp))
                            .background(StudioColors.Card)
                            .border(1.dp, StudioColors.Border, RoundedCornerShape(13.dp))
                            .clickable {
                                state.addQuickTextSnippet(snippet)
                                onAdded()
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = snippet.text,
                            color = StudioColors.TextPrimary,
                            fontFamily = previewFamily,
                            fontSize = if (snippet.isRtl) 19.sp else 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = snippet.label,
                            color = StudioColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
fun ElementsSheetContent(
    state: PosterStudioState,
    currentFolderPath: String,
    onFolderPathChange: (String) -> Unit,
    onImportSvgFromPhone: () -> Unit,
    onOpenCustomShapeEditor: () -> Unit = {},
    onToast: (String) -> Unit = {},
    onAdded: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val isDark = LocalStudioColors.current.isDark
    val previewShapeColor = if (isDark) "#E2E8F0" else "#1E293B"

    // Async non-blocking folder tree load (instant 0ms if pre-warmed on app launch!)
    var rootNode by remember { mutableStateOf(SvgLibrary.getCachedRoot()) }
    var isLoadingCatalog by remember { mutableStateOf(rootNode == null) }

    LaunchedEffect(Unit) {
        if (rootNode == null) {
            isLoadingCatalog = true
            rootNode = SvgLibrary.loadFolderTree(context)
            isLoadingCatalog = false
        }
    }

    var showSvgMode by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedSvgs by remember { mutableStateOf<List<SvgAssetItem>>(emptyList()) }
    var isAddingBatch by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()

    fun toggleSvgSelection(item: SvgAssetItem) {
        val exists = selectedSvgs.any { it.assetPath == item.assetPath }
        selectedSvgs = if (exists) {
            selectedSvgs.filterNot { it.assetPath == item.assetPath }
        } else {
            selectedSvgs + item
        }
    }

    fun addSingleSvg(item: SvgAssetItem) {
        scope.launch {
            val ratio = withContext(Dispatchers.Default) {
                val svg = SvgLibrary.getSvgFromAsset(context, item.assetPath)
                if (svg != null) SvgLibrary.aspectRatioOf(svg) else 1f
            }
            state.addSvgAsset(item.assetPath, item.title, ratio)
            onAdded()
        }
    }

    fun commitSelectedSvgsBatch() {
        val chosen = selectedSvgs
        if (chosen.isEmpty() || isAddingBatch) return
        scope.launch {
            isAddingBatch = true
            val resolved = withContext(Dispatchers.Default) {
                chosen.map { item ->
                    val svg = SvgLibrary.getSvgFromAsset(context, item.assetPath)
                    val ratio = if (svg != null) SvgLibrary.aspectRatioOf(svg) else 1f
                    Triple(item.assetPath, item.title, ratio)
                }
            }
            state.addSvgAssetsBatch(resolved)
            isAddingBatch = false
            selectedSvgs = emptyList()
            isMultiSelectMode = false
            onToast("Added ${resolved.size} SVGs to canvas")
            onAdded()
        }
    }

    LaunchedEffect(currentFolderPath, searchQuery, showSvgMode) {
        gridState.scrollToItem(0)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top compact row: Vector SVGs | Basic Shapes + Multi-Select + Import .SVG button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(StudioColors.Card)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf(true to "Vector SVGs", false to "Shapes").forEach { (isSvg, label) ->
                    val active = showSvgMode == isSvg
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) StudioColors.Accent else Color.Transparent)
                            .clickable {
                                showSvgMode = isSvg
                                if (!isSvg) {
                                    isMultiSelectMode = false
                                    selectedSvgs = emptyList()
                                }
                            }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (active) Color.White else StudioColors.TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            if (showSvgMode) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (isMultiSelectMode) StudioColors.Accent else StudioColors.Card)
                        .border(
                            1.dp,
                            if (isMultiSelectMode) StudioColors.Accent else StudioColors.Border,
                            RoundedCornerShape(11.dp)
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (isMultiSelectMode) {
                                isMultiSelectMode = false
                                selectedSvgs = emptyList()
                            } else {
                                isMultiSelectMode = true
                            }
                        }
                        .padding(horizontal = 9.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isMultiSelectMode) Icons.Rounded.Checklist else Icons.Rounded.CheckCircleOutline,
                        contentDescription = "Multi-select SVGs",
                        tint = if (isMultiSelectMode) Color.White else StudioColors.Accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isMultiSelectMode) "Cancel" else "Multi",
                        color = if (isMultiSelectMode) Color.White else StudioColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(11.dp))
                        .background(StudioColors.Card)
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(11.dp))
                        .clickable { onImportSvgFromPhone() }
                        .padding(horizontal = 9.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileOpen,
                        contentDescription = "Import SVG",
                        tint = StudioColors.Accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Import",
                        color = StudioColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        if (showSvgMode) {
            val loadedRoot = rootNode
            val totalCount = loadedRoot?.totalCount ?: 0

            // Compact Search Field (searches across all folders & filenames instantaneously)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(StudioColors.Card)
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(11.dp))
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = StudioColors.TextMuted,
                    modifier = Modifier.size(17.dp)
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = if (totalCount > 0) "Search $totalCount vectors or folders..." else "Search vectors...",
                            color = StudioColors.TextMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = StudioColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(StudioColors.Accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = StudioColors.TextSecondary,
                        modifier = Modifier
                            .size(17.dp)
                            .clickable { searchQuery = "" }
                    )
                }
            }

            if (isLoadingCatalog || loadedRoot == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = StudioColors.Accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "Loading vector library...",
                            color = StudioColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                val activeNode = remember(loadedRoot, currentFolderPath) {
                    loadedRoot.findNodeByPath(currentFolderPath) ?: loadedRoot
                }
                val breadcrumbs = remember(loadedRoot, activeNode.path) {
                    loadedRoot.breadcrumbTrail(activeNode.path)
                }
                val trimmedQuery = searchQuery.trim().lowercase(Locale.US)
                val searchResults = remember(trimmedQuery, loadedRoot) {
                    if (trimmedQuery.isBlank()) {
                        emptyList()
                    } else {
                        SvgLibrary.getFlatSearchIndex().filter { item ->
                            item.title.lowercase(Locale.US).contains(trimmedQuery) ||
                                item.categoryPath.lowercase(Locale.US).contains(trimmedQuery) ||
                                item.categoryName.lowercase(Locale.US).contains(trimmedQuery)
                        }
                    }
                }

                // Multi-level Breadcrumb Navigation (e.g. All Folders › Specialtext › Bisamallah)
                if (trimmedQuery.isBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (breadcrumbs.size > 1) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(StudioColors.Card)
                                    .border(1.dp, StudioColors.Border, RoundedCornerShape(8.dp))
                                    .clickable {
                                        val parent = breadcrumbs[breadcrumbs.lastIndex - 1]
                                        onFolderPathChange(parent.path)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back folder",
                                    tint = StudioColors.TextPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(2.dp))
                        }

                        breadcrumbs.forEachIndexed { idx, crumb ->
                            val isCurrent = idx == breadcrumbs.lastIndex
                            if (idx > 0) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = StudioColors.TextMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isCurrent) StudioColors.AccentSoft else StudioColors.Card)
                                    .border(
                                        1.dp,
                                        if (isCurrent) StudioColors.Accent else StudioColors.Border,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onFolderPathChange(crumb.path) }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (idx == 0) "Folders" else crumb.name,
                                    color = if (isCurrent) StudioColors.Accent else StudioColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "(${crumb.totalCount})",
                                    color = StudioColors.TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }

                // Multi-Select Controls Bar (shows selected count, Select All in view, and Clear)
                val visibleSvgItems = if (trimmedQuery.isNotBlank()) searchResults else activeNode.directItems
                if (isMultiSelectMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioColors.AccentSoft)
                            .border(1.dp, StudioColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (selectedSvgs.isEmpty()) "Tap SVGs across folders to pick" else "${selectedSvgs.size} SVG${if (selectedSvgs.size > 1) "s" else ""} selected",
                            color = StudioColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (visibleSvgItems.isNotEmpty()) {
                                val capBatch = visibleSvgItems.take(24)
                                val allVisibleSelected = capBatch.all { v -> selectedSvgs.any { it.assetPath == v.assetPath } }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(StudioColors.Surface)
                                        .border(1.dp, StudioColors.Border, RoundedCornerShape(7.dp))
                                        .clickable {
                                            if (allVisibleSelected) {
                                                val dropSet = capBatch.map { it.assetPath }.toSet()
                                                selectedSvgs = selectedSvgs.filterNot { it.assetPath in dropSet }
                                            } else {
                                                val existing = selectedSvgs.map { it.assetPath }.toSet()
                                                selectedSvgs = selectedSvgs + capBatch.filterNot { it.assetPath in existing }
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (allVisibleSelected) "Deselect" else "Select All",
                                        color = StudioColors.Accent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (selectedSvgs.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(StudioColors.Surface)
                                        .border(1.dp, StudioColors.Border, RoundedCornerShape(7.dp))
                                        .clickable { selectedSvgs = emptyList() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "Clear",
                                        color = StudioColors.Danger,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Virtualized LazyVerticalGrid — renders ONLY visible items on screen at 60-120 FPS!
                val selectedIndexMap = remember(selectedSvgs) {
                    selectedSvgs.mapIndexed { idx, it -> it.assetPath to (idx + 1) }.toMap()
                }
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    if (trimmedQuery.isNotBlank()) {
                        if (searchResults.isEmpty()) {
                            item(span = { GridItemSpan(3) }) {
                                Text(
                                    text = "No vectors matched \"$searchQuery\".",
                                    color = StudioColors.TextSecondary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(vertical = 20.dp)
                                )
                            }
                        } else {
                            items(
                                items = searchResults,
                                key = { "search:${it.assetPath}" }
                            ) { item ->
                                AsyncSvgGridTile(
                                    item = item,
                                    isDark = isDark,
                                    showCategorySubtitle = true,
                                    isMultiSelectMode = isMultiSelectMode,
                                    selectionOrder = selectedIndexMap[item.assetPath],
                                    onClick = {
                                        if (isMultiSelectMode) {
                                            toggleSvgSelection(item)
                                        } else {
                                            addSingleSvg(item)
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (!isMultiSelectMode) isMultiSelectMode = true
                                        if (selectedIndexMap[item.assetPath] == null) {
                                            toggleSvgSelection(item)
                                        }
                                    }
                                )
                            }
                        }
                    } else {
                        // 1. Subfolders inside current folder (preserves exact nested ZIP hierarchy!)
                        if (activeNode.subfolders.isNotEmpty()) {
                            items(
                                items = activeNode.subfolders,
                                key = { "dir:${it.path}" }
                            ) { folder ->
                                SvgFolderGridTile(
                                    folder = folder,
                                    onClick = { onFolderPathChange(folder.path) }
                                )
                            }
                        }

                        // 2. Direct SVG items inside current folder
                        if (activeNode.directItems.isNotEmpty()) {
                            if (activeNode.subfolders.isNotEmpty()) {
                                item(span = { GridItemSpan(3) }) {
                                    Text(
                                        text = "VECTORS IN ${activeNode.name.uppercase(Locale.US)}",
                                        color = StudioColors.TextMuted,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                            items(
                                items = activeNode.directItems,
                                key = { "svg:${it.assetPath}" }
                            ) { item ->
                                AsyncSvgGridTile(
                                    item = item,
                                    isDark = isDark,
                                    showCategorySubtitle = false,
                                    isMultiSelectMode = isMultiSelectMode,
                                    selectionOrder = selectedIndexMap[item.assetPath],
                                    onClick = {
                                        if (isMultiSelectMode) {
                                            toggleSvgSelection(item)
                                        } else {
                                            addSingleSvg(item)
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (!isMultiSelectMode) isMultiSelectMode = true
                                        if (selectedIndexMap[item.assetPath] == null) {
                                            toggleSvgSelection(item)
                                        }
                                    }
                                )
                            }
                        }

                        if (activeNode.subfolders.isEmpty() && activeNode.directItems.isEmpty()) {
                            item(span = { GridItemSpan(3) }) {
                                Text(
                                    text = "No SVGs in this folder yet. Import a .svg from phone or upload a ZIP to GitHub.",
                                    color = StudioColors.TextSecondary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(vertical = 18.dp)
                                )
                            }
                        }
                    }
                }

                // Sticky Batch-Add Primary Action Bar when 1+ SVGs are selected
                if (isMultiSelectMode && selectedSvgs.isNotEmpty()) {
                    Button(
                        onClick = { commitSelectedSvgsBatch() },
                        enabled = !isAddingBatch,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        if (isAddingBatch) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Adding ${selectedSvgs.size} SVGs...", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        } else {
                            Icon(Icons.Rounded.LibraryAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = "Add ${selectedSvgs.size} SVG${if (selectedSvgs.size > 1) "s" else ""} to Canvas",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        } else {
            // Shapes Tab: Custom Shape button + Saved My Shapes + 16 Geometric Shapes
            var savedShapes by remember { mutableStateOf(StudioPrefsStore.loadCustomShapes(context)) }
            val standardShapes = remember { ShapeKind.entries.filter { it != ShapeKind.CUSTOM_PATH } }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpenCustomShapeEditor,
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Icon(Icons.Rounded.Timeline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Custom Shape", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        state.addJaaliLayer()
                        onAdded()
                    },
                    shape = RoundedCornerShape(11.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Icon(Icons.Rounded.GridOn, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Add Jaali Layer", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            if (savedShapes.isNotEmpty()) {
                Text(
                    text = "MY SAVED SHAPES (${savedShapes.size}/40)",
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
                    savedShapes.forEach { saved ->
                        Column(
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(StudioColors.Card)
                                .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
                                .clickable {
                                    state.addCustomShapeLayer(saved.points, saved.smooth, saved.closed, saved.name)
                                    onAdded()
                                }
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Canvas(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .align(Alignment.Center)
                                ) {
                                    drawIntoCanvas { canvas ->
                                        val path = ImageEffectsEngine.buildCustomShapePath(
                                            saved.points, size.width, size.height, saved.smooth, saved.closed
                                        )
                                        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                            color = android.graphics.Color.parseColor(previewShapeColor)
                                            style = if (saved.closed) android.graphics.Paint.Style.FILL else android.graphics.Paint.Style.STROKE
                                            strokeWidth = 3f
                                        }
                                        canvas.nativeCanvas.drawPath(path, paint)
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Delete shape",
                                    tint = StudioColors.Danger,
                                    modifier = Modifier
                                        .size(13.dp)
                                        .align(Alignment.TopEnd)
                                        .clickable {
                                            savedShapes = StudioPrefsStore.deleteCustomShape(context, saved.id)
                                        }
                                )
                            }
                            Text(
                                text = saved.name,
                                color = StudioColors.TextSecondary,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(
                    items = standardShapes,
                    key = { it.name }
                ) { kind ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(StudioColors.Card)
                            .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                            .clickable {
                                state.addShape(kind)
                                onAdded()
                            }
                            .padding(vertical = 12.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp)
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
            }
        }
    }
}

@Composable
private fun SvgFolderGridTile(
    folder: SvgFolderNode,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioColors.Card)
            .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(StudioColors.AccentSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (folder.subfolders.isNotEmpty()) Icons.Rounded.FolderCopy else Icons.Rounded.Folder,
                contentDescription = folder.name,
                tint = StudioColors.Accent,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = folder.name,
            color = StudioColors.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (folder.subfolders.isNotEmpty()) {
                "${folder.subfolders.size} folders • ${folder.totalCount}"
            } else {
                "${folder.totalCount} SVGs"
            },
            color = StudioColors.TextMuted,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AsyncSvgGridTile(
    item: SvgAssetItem,
    isDark: Boolean,
    showCategorySubtitle: Boolean,
    isMultiSelectMode: Boolean = false,
    selectionOrder: Int? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val isSelected = selectionOrder != null
    var previewBmp by remember(item.assetPath) {
        mutableStateOf<ImageBitmap?>(
            SvgLibrary.getCachedPreviewBitmap(item.assetPath, 112)?.asImageBitmap()
        )
    }

    LaunchedEffect(item.assetPath) {
        if (previewBmp == null) {
            val loaded = SvgLibrary.loadPreviewBitmapAsync(context, item.assetPath, 112)
            if (loaded != null) {
                previewBmp = loaded.asImageBitmap()
            }
        }
    }

    val tileBackdrop = if (isDark) Color(0xFF282E3D) else Color(0xFFF1F5F9)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) StudioColors.AccentSoft else StudioColors.Card)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) StudioColors.Accent else StudioColors.Border,
                shape = RoundedCornerShape(14.dp)
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 7.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tileBackdrop)
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = previewBmp
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = item.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(StudioColors.Border.copy(alpha = 0.5f))
                )
            }

            if (isMultiSelectMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) StudioColors.Accent else Color(0x660F172A))
                        .border(
                            width = 1.5.dp,
                            color = if (isSelected) Color.White else Color(0xCCFFFFFF),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selectionOrder != null) {
                        Text(
                            text = selectionOrder.toString(),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
        Text(
            text = item.title,
            color = if (isSelected) StudioColors.Accent else StudioColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (showCategorySubtitle) {
            Text(
                text = item.categoryName,
                color = StudioColors.TextMuted,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
                                    val ratio = BitmapCache.getBitmapAspectRatio(context, photo.resName, null)
                                    state.addStockPhoto(photo.resName, photo.title, ratio)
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
        // 5-mode Backdrop Selector (Solid / Gradient / Pattern / Photo / PNG)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioColors.Card)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            listOf(
                BackgroundType.SOLID to "Solid",
                BackgroundType.GRADIENT to "Grad",
                BackgroundType.PATTERN to "Pattern",
                BackgroundType.IMAGE to "Photo",
                BackgroundType.TRANSPARENT to "PNG"
            ).forEach { (type, label) ->
                val active = bg.type == type
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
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
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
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
                Text(
                    text = "STUDIO GRADIENTS (${PosterTemplates.gradientPresets.size})",
                    color = StudioColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PosterTemplates.gradientPresets.chunked(2).forEach { colPresets ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            colPresets.forEach { preset ->
                                val presetStops = buildList {
                                    add(GradientStop(preset.start, 0f))
                                    if (preset.mid != null) add(GradientStop(preset.mid, 0.5f))
                                    add(GradientStop(preset.end, 1f))
                                }
                                val colors = presetStops.map { Color(it.color) }
                                val swatchBrush = if (preset.type == GradientType.RADIAL) {
                                    Brush.radialGradient(colors)
                                } else {
                                    Brush.linearGradient(colors)
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .width(72.dp)
                                        .clickable {
                                            state.updateBackground {
                                                it.copy(
                                                    type = BackgroundType.GRADIENT,
                                                    gradientType = preset.type,
                                                    gradientStart = preset.start,
                                                    gradientMid = preset.mid,
                                                    gradientEnd = preset.end,
                                                    gradientAngle = preset.angle,
                                                    gradientStops = presetStops
                                                )
                                            }
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 70.dp, height = 44.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(swatchBrush)
                                            .border(1.dp, StudioColors.Border, RoundedCornerShape(11.dp))
                                    )
                                    Text(
                                        text = preset.name,
                                        color = StudioColors.TextSecondary,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                MultiStopGradientEditor(
                    gradientType = bg.gradientType,
                    angle = bg.gradientAngle,
                    stops = bg.resolvedGradientStops(),
                    onChange = { nextType, nextAngle, nextStops ->
                        val sorted = nextStops.sortedBy { it.position }
                        state.updateBackground {
                            it.copy(
                                type = BackgroundType.GRADIENT,
                                gradientType = nextType,
                                gradientAngle = nextAngle,
                                gradientStops = nextStops,
                                gradientStart = sorted.firstOrNull()?.color ?: it.gradientStart,
                                gradientMid = if (sorted.size >= 3) sorted[sorted.size / 2].color else null,
                                gradientEnd = sorted.lastOrNull()?.color ?: it.gradientEnd
                            )
                        }
                    }
                )
            }
            BackgroundType.PATTERN -> {
                PatternControlsEditor(
                    kind = bg.patternKind,
                    color1 = bg.patternColor1,
                    color2 = bg.patternColor2,
                    scale = bg.patternScale,
                    onChange = { k, c1, c2, sc ->
                        state.updateBackground {
                            it.copy(
                                type = BackgroundType.PATTERN,
                                patternKind = k,
                                patternColor1 = c1,
                                patternColor2 = c2,
                                patternScale = sc
                            )
                        }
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

                // Cover vs Contain fit mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(StudioColors.Card)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PhotoFitMode.entries.forEach { mode ->
                        val active = bg.photoFitMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) StudioColors.Accent else Color.Transparent)
                                .clickable {
                                    state.updateBackground { it.copy(photoFitMode = mode) }
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                color = if (active) Color.White else StudioColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (bg.photoFitMode == PhotoFitMode.CONTAIN) {
                    Text(
                        text = "FILL-BEHIND COLOR",
                        color = StudioColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    StudioColorPaletteRow(
                        selected = bg.solidColor,
                        onSelect = { color ->
                            state.updateBackground { it.copy(solidColor = color) }
                        }
                    )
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

        // Jaali / Lattice Overlay System — works on top of Solid, Gradient, Pattern, or Photo!
        if (bg.type != BackgroundType.TRANSPARENT) {
            HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.7f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.Card)
                    .border(
                        width = if (bg.jaaliEnabled) 1.5.dp else 1.dp,
                        color = if (bg.jaaliEnabled) StudioColors.Accent.copy(alpha = 0.75f) else StudioColors.Border,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(StudioColors.AccentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridOn,
                                contentDescription = null,
                                tint = StudioColors.Accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Jaali Overlay (Lattice)",
                                color = StudioColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Overlay pattern over any BG with opacity & fade",
                                color = StudioColors.TextSecondary,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                    Switch(
                        checked = bg.jaaliEnabled,
                        onCheckedChange = { on ->
                            state.updateBackground { it.copy(jaaliEnabled = on) }
                        }
                    )
                }

                // 1-Tap Jaali Presets always accessible (tapping enables Jaali immediately!)
                Text(
                    text = "JAALI PRESETS (${PosterTemplates.jaaliPresets.size})",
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
                    PosterTemplates.jaaliPresets.forEach { preset ->
                        val active = bg.jaaliEnabled &&
                            bg.jaaliKind == preset.kind &&
                            bg.jaaliColor == preset.color &&
                            bg.jaaliFadeMode == preset.fadeMode
                        val tileBmp = remember(preset.kind, preset.color) {
                            PaintShaderFactory.getPatternTileBitmap(preset.kind, preset.color, 0x00000000L, 64)?.asImageBitmap()
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .width(66.dp)
                                .clickable {
                                    state.updateBackground {
                                        it.copy(
                                            jaaliEnabled = true,
                                            jaaliKind = preset.kind,
                                            jaaliColor = preset.color,
                                            jaaliOpacity = preset.opacity,
                                            jaaliScale = preset.scale,
                                            jaaliFadeMode = preset.fadeMode,
                                            jaaliBlendMode = preset.blendMode
                                        )
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 64.dp, height = 40.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF0A2A22), Color(0xFF0F172A))
                                        )
                                    )
                                    .border(
                                        width = if (active) 2.dp else 1.dp,
                                        color = if (active) StudioColors.Accent else StudioColors.Border,
                                        shape = RoundedCornerShape(9.dp)
                                    )
                            ) {
                                if (tileBmp != null) {
                                    Image(
                                        bitmap = tileBmp,
                                        contentDescription = preset.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Text(
                                text = preset.name,
                                color = if (active) StudioColors.Accent else StudioColors.TextSecondary,
                                fontSize = 9.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (bg.jaaliEnabled) {
                    Text(
                        text = "JAALI PATTERN (${PatternKind.entries.size})",
                        color = StudioColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        PatternKind.entries.forEach { pk ->
                            val active = bg.jaaliKind == pk
                            val tileBmp = remember(pk, bg.jaaliColor) {
                                PaintShaderFactory.getPatternTileBitmap(pk, bg.jaaliColor, 0x00000000L, 64)?.asImageBitmap()
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) StudioColors.Accent else StudioColors.Surface)
                                    .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(10.dp))
                                    .clickable {
                                        state.updateBackground { it.copy(jaaliKind = pk) }
                                    }
                                    .padding(horizontal = 7.dp, vertical = 5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color(0xFF0E1422))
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
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    StudioSliderRow(
                        label = "Jaali Opacity",
                        valueText = "${(bg.jaaliOpacity * 100f).roundToInt()}%",
                        value = bg.jaaliOpacity,
                        range = 0.02f..1.0f,
                        onChange = { v -> state.updateBackground { it.copy(jaaliOpacity = v) } }
                    )

                    StudioSliderRow(
                        label = "Jaali Scale",
                        valueText = "${(bg.jaaliScale * 100f).roundToInt()}%",
                        value = bg.jaaliScale,
                        range = 0.35f..2.8f,
                        onChange = { v -> state.updateBackground { it.copy(jaaliScale = v) } }
                    )

                    Text(
                        text = "JAALI FADE MASK",
                        color = StudioColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        JaaliFadeMode.entries.forEach { fm ->
                            val active = bg.jaaliFadeMode == fm
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) StudioColors.Accent else StudioColors.Surface)
                                    .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(8.dp))
                                    .clickable { state.updateBackground { it.copy(jaaliFadeMode = fm) } }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = fm.label,
                                    color = if (active) Color.White else StudioColors.TextPrimary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Text(
                        text = "JAALI BLEND MODE",
                        color = StudioColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            LayerBlendMode.NORMAL,
                            LayerBlendMode.OVERLAY,
                            LayerBlendMode.SOFT_LIGHT,
                            LayerBlendMode.SCREEN,
                            LayerBlendMode.MULTIPLY,
                            LayerBlendMode.LIGHTEN
                        ).forEach { bm ->
                            val active = bg.jaaliBlendMode == bm
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) StudioColors.Accent else StudioColors.Surface)
                                    .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(8.dp))
                                    .clickable { state.updateBackground { it.copy(jaaliBlendMode = bm) } }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = bm.label,
                                    color = if (active) Color.White else StudioColors.TextPrimary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Text(
                        text = "JAALI COLOR",
                        color = StudioColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    StudioColorPaletteRow(
                        selected = bg.jaaliColor,
                        onSelect = { c -> state.updateBackground { it.copy(jaaliColor = c) } }
                    )

                    OutlinedButton(
                        onClick = {
                            state.addJaaliLayer(
                                kind = bg.jaaliKind,
                                color = bg.jaaliColor,
                                opacity = bg.jaaliOpacity,
                                scale = bg.jaaliScale
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Current Jaali as Movable Layer", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
fun EffectsSheetContent(state: PosterStudioState) {
    val context = LocalContext.current
    val bg = state.document.background
    val fx = state.document.pageFx

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section 1: Grid, Rulers & Snap-to-Grid (F-13)
        Text(
            text = "GRID, RULERS & SNAP",
            color = StudioColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Triple("Grid", state.showGrid) { state.showGrid = !state.showGrid },
                Triple("Rulers", state.showRulers) { state.updateShowRulers(context, !state.showRulers) },
                Triple("Snap Grid", state.snapToGrid) { state.updateSnapToGrid(context, !state.snapToGrid) }
            ).forEach { (lbl, active, onClick) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) StudioColors.Accent else StudioColors.Card)
                        .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(10.dp))
                        .clickable(onClick = onClick)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lbl, color = if (active) Color.White else StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        StudioSliderRow(
            label = "Grid Step Size",
            valueText = "${state.gridSize} px",
            value = state.gridSize.toFloat(),
            range = 10f..200f,
            onChange = { v -> state.updateGridSize(context, v.roundToInt()) }
        )

        HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.7f))

        // Section 2: Page FX (F-12)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PAGE FX & COLOR FINISH",
                color = StudioColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Text(
                text = "Reset FX",
                color = StudioColors.Danger,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { state.resetPageFx() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(StudioColors.Card)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Apply to Everything", color = StudioColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("Grades all layers + backdrop together", color = StudioColors.TextSecondary, fontSize = 10.sp)
            }
            Switch(
                checked = fx.applyToEverything,
                onCheckedChange = { on -> state.updatePageFx { it.copy(applyToEverything = on) } }
            )
        }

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
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(label, color = StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        StudioSliderRow(
            label = "Page Brightness",
            valueText = "${(fx.brightness * 100f).roundToInt()}",
            value = fx.brightness,
            range = -0.5f..0.5f,
            onChange = { v -> state.updatePageFx { it.copy(brightness = v) } }
        )
        StudioSliderRow(
            label = "Page Contrast",
            valueText = "${(fx.contrast * 100f).roundToInt()}%",
            value = fx.contrast,
            range = 0.25f..2.2f,
            onChange = { v -> state.updatePageFx { it.copy(contrast = v) } }
        )
        StudioSliderRow(
            label = "Page Saturation",
            valueText = "${(fx.saturation * 100f).roundToInt()}%",
            value = fx.saturation,
            range = 0f..2.5f,
            onChange = { v -> state.updatePageFx { it.copy(saturation = v) } }
        )
        StudioSliderRow(
            label = "Page Hue Shift",
            valueText = "${fx.hue.roundToInt()}°",
            value = fx.hue,
            range = -180f..180f,
            onChange = { v -> state.updatePageFx { it.copy(hue = v) } }
        )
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
        if (bg.vignetteAmount > 0.01f) {
            Text("VIGNETTE COLOR", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            StudioColorPaletteRow(
                selected = fx.vignetteColor,
                onSelect = { c -> state.updatePageFx { it.copy(vignetteColor = c) } }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
fun LayersSheetContent(
    state: PosterStudioState,
    onEditSelected: () -> Unit,
    showHeaderBar: Boolean = true,
    compactForDrawer: Boolean = false
) {
    val context = LocalContext.current
    val layersReversed = state.activeLayers.reversed()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (compactForDrawer) 12.dp else 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showHeaderBar) {
            // Multi-Select Mode Toggle & Open-Group indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.isInsideGroup) "GROUP: ${state.openGroupLayer?.name ?: "Group"}" else "${layersReversed.size} LAYERS",
                    color = StudioColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.isInsideGroup) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioColors.AccentSoft)
                                .border(1.dp, StudioColors.Accent, RoundedCornerShape(8.dp))
                                .clickable { state.exitGroup() }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text("Exit Group", color = StudioColors.Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (state.isMultiSelectMode) StudioColors.Accent else StudioColors.Card)
                            .border(1.dp, if (state.isMultiSelectMode) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(8.dp))
                            .clickable { state.toggleMultiSelectMode() }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (state.isMultiSelectMode) "Multi (${state.selectedLayerIds.size})" else "Multi-Select",
                            color = if (state.isMultiSelectMode) Color.White else StudioColors.TextPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (layersReversed.isEmpty()) {
            Text(
                text = "No layers yet. Add text, shapes, or photos from the dock below.",
                color = StudioColors.TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 20.dp)
            )
        } else {
            layersReversed.forEach { layer ->
                val isSelected = if (state.isMultiSelectMode) layer.id in state.selectedLayerIds else layer.id == state.selectedLayerId
                val typeTag = buildString {
                    append(
                        when (layer) {
                            is TextLayer -> "TEXT"
                            is ShapeLayer -> "SHAPE"
                            is ImageLayer -> if (layer.mergedChildren.isNotEmpty()) "MERGED (${layer.mergedChildren.size})" else "PHOTO"
                            is SvgLayer -> "SVG"
                            is GroupLayer -> "GROUP (${layer.children.size})"
                            is PaintLayer -> "PAINT (${layer.strokes.size})"
                        }
                    )
                    if (layer.blendMode != LayerBlendMode.NORMAL) append(" · ${layer.blendMode.label}")
                    if (layer.blendInLayerId != null) append(" · Masked")
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) StudioColors.AccentSoft else StudioColors.Card)
                        .border(
                            1.dp,
                            if (isSelected) StudioColors.Accent else StudioColors.Border,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            if (state.isMultiSelectMode) {
                                state.toggleMultiSelectLayer(layer.id)
                            } else {
                                state.selectLayer(layer.id)
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Row 1: Roomy Thumbnail + Layer Name + 3 Primary Controls (Visibility, Lock, Delete)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.isMultiSelectMode) {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = "Select",
                                tint = if (isSelected) StudioColors.Accent else StudioColors.TextMuted,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Miniature Layer Thumbnail Preview (F-18)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(StudioColors.Surface)
                                .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawIntoCanvas { canvas ->
                                    PosterRenderer.drawLayerThumbnail(
                                        context = context,
                                        canvas = canvas.nativeCanvas,
                                        layer = layer,
                                        sizePx = size.width
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = layer.name,
                                color = if (layer.visible) StudioColors.TextPrimary else StudioColors.TextMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = typeTag,
                                color = StudioColors.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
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
                            SmallLayerIconBtn(
                                icon = Icons.Rounded.DeleteOutline,
                                desc = "Delete",
                                tint = StudioColors.Danger
                            ) {
                                state.deleteLayer(layer.id)
                            }
                        }
                    }

                    // Row 2: Clean Reorder & Layer Actions Tray (expanded on selected layer)
                    if (isSelected && !state.isMultiSelectMode) {
                        HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.55f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (layer is GroupLayer) {
                                LayerQuickActionChip(Icons.Rounded.FolderOpen, "Open", StudioColors.Accent) {
                                    state.openGroup(layer.id)
                                }
                            } else if (layer is ImageLayer && layer.mergedChildren.isNotEmpty()) {
                                LayerQuickActionChip(Icons.Rounded.CallSplit, "Unmerge", StudioColors.Gold) {
                                    state.unmergeImageLayer(layer.id)
                                }
                            }
                            LayerQuickActionChip(Icons.Rounded.ArrowUpward, "Up") {
                                state.moveLayerOrder(layer.id, +1)
                            }
                            LayerQuickActionChip(Icons.Rounded.ArrowDownward, "Down") {
                                state.moveLayerOrder(layer.id, -1)
                            }
                            LayerQuickActionChip(Icons.Rounded.VerticalAlignTop, "Top") {
                                state.moveLayerToTop(layer.id)
                            }
                            LayerQuickActionChip(Icons.Rounded.VerticalAlignBottom, "Bottom") {
                                state.moveLayerToBottom(layer.id)
                            }
                            LayerQuickActionChip(Icons.Rounded.ContentCopy, "Copy") {
                                state.duplicateSelected()
                            }
                        }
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
    val canApplyCustom = parsedW != null && parsedH != null && parsedW in 64..4000 && parsedH in 64..4000

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Manual Custom Pixel Size Editor (64 – 4000 px)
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
                text = "CUSTOM PIXEL SIZE (64 – 4000 PX)",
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
            val ratio = preset.width.toFloat() / preset.height.toFloat()
            val previewW = if (ratio >= 1f) 34.dp else (34f * ratio).coerceAtLeast(14f).dp
            val previewH = if (ratio >= 1f) (34f / ratio).coerceAtLeast(14f).dp else 34.dp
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
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(38.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = previewW, height = previewH)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (active) StudioColors.Accent.copy(alpha = 0.25f) else StudioColors.Surface)
                            .border(
                                1.5.dp,
                                if (active) StudioColors.Accent else StudioColors.TextMuted,
                                RoundedCornerShape(4.dp)
                            )
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${preset.label} (${preset.ratioLabel})",
                        color = StudioColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${preset.width} × ${preset.height} px",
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
    val docAspect = (doc.width.toFloat() / doc.height.toFloat().coerceAtLeast(1f)).coerceIn(0.1f, 10f)

    var widthText by remember(options.useCustomResolution, options.customWidth) {
        mutableStateOf(options.customWidth.toString())
    }
    var heightText by remember(options.useCustomResolution, options.customHeight) {
        mutableStateOf(options.customHeight.toString())
    }

    val outW = options.resolvedWidth(doc)
    val outH = options.resolvedHeight(doc)
    val megapixels = (outW.toLong() * outH.toLong()) / 1_000_000.0
    val exceedsLimit = outW.toLong() * outH.toLong() > 64_000_000L
    val customValid = !options.useCustomResolution || (
        (widthText.toIntOrNull() ?: 0) in 64..8000 &&
            (heightText.toIntOrNull() ?: 0) in 64..8000 &&
            !exceedsLimit
        )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Output resolution summary card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(StudioColors.Card)
                .border(1.dp, if (exceedsLimit) StudioColors.Danger else StudioColors.Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = if (options.format == ExportFormat.PDF) "PDF OUTPUT SIZE" else "OUTPUT RESOLUTION",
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
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = when {
                        options.format == ExportFormat.PDF -> "PRINT PDF"
                        options.useCustomResolution -> "CUSTOM PX"
                        options.scale >= 3 -> "4K • 300 DPI"
                        options.scale == 2 -> "ULTRA HD"
                        else -> "STANDARD"
                    },
                    color = StudioColors.Gold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = String.format(Locale.US, "%.1f MP", megapixels),
                    color = if (exceedsLimit) StudioColors.Danger else StudioColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Custom Export File Name
        OutlinedTextField(
            value = options.customFileName,
            onValueChange = { onOptionsChange(options.copy(customFileName = it.take(48))) },
            label = { Text("File Name (optional)", fontSize = 11.sp) },
            placeholder = { Text(doc.title, fontSize = 12.sp) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Format Picker (PNG / JPG / WEBP / PDF)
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

        // Resolution Scale / Custom Mode Picker
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Triple(false, 1, "1× Fast"),
                Triple(false, 2, "2× HD"),
                Triple(false, 3, "3× 4K"),
                Triple(true, options.scale, "Custom px")
            ).forEach { (isCustom, sc, label) ->
                val active = if (isCustom) options.useCustomResolution else (!options.useCustomResolution && options.scale == sc)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (active) StudioColors.AccentSoft else StudioColors.Card)
                        .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(11.dp))
                        .clickable {
                            if (isCustom) {
                                val initW = (doc.width * options.scale).coerceIn(64, 8000)
                                val initH = (doc.height * options.scale).coerceIn(64, 8000)
                                widthText = initW.toString()
                                heightText = initH.toString()
                                onOptionsChange(
                                    options.copy(
                                        useCustomResolution = true,
                                        customWidth = initW,
                                        customHeight = initH
                                    )
                                )
                            } else {
                                onOptionsChange(options.copy(useCustomResolution = false, scale = sc))
                            }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) StudioColors.Accent else StudioColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        // Custom Pixel Resolution Editor (up to 8000 px, F-59)
        if (options.useCustomResolution) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.Card)
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CUSTOM EXPORT PIXELS (64 – 8000)",
                        color = StudioColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = if (options.lockAspectRatio) "Ratio Locked" else "Free Ratio",
                        color = if (options.lockAspectRatio) StudioColors.Accent else StudioColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(4)
                            widthText = clean
                            val wVal = clean.toIntOrNull()
                            if (wVal != null && wVal in 64..8000) {
                                if (options.lockAspectRatio) {
                                    val linkedH = (wVal / docAspect).roundToInt().coerceIn(64, 8000)
                                    heightText = linkedH.toString()
                                    onOptionsChange(options.copy(customWidth = wVal, customHeight = linkedH))
                                } else {
                                    onOptionsChange(options.copy(customWidth = wVal))
                                }
                            }
                        },
                        label = { Text("Width px", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = {
                            val nextLock = !options.lockAspectRatio
                            if (nextLock) {
                                val wVal = options.customWidth.coerceIn(64, 8000)
                                val linkedH = (wVal / docAspect).roundToInt().coerceIn(64, 8000)
                                heightText = linkedH.toString()
                                onOptionsChange(options.copy(lockAspectRatio = true, customHeight = linkedH))
                            } else {
                                onOptionsChange(options.copy(lockAspectRatio = false))
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (options.lockAspectRatio) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = "Lock Aspect Ratio",
                            tint = if (options.lockAspectRatio) StudioColors.Accent else StudioColors.TextMuted
                        )
                    }

                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(4)
                            heightText = clean
                            val hVal = clean.toIntOrNull()
                            if (hVal != null && hVal in 64..8000) {
                                if (options.lockAspectRatio) {
                                    val linkedW = (hVal * docAspect).roundToInt().coerceIn(64, 8000)
                                    widthText = linkedW.toString()
                                    onOptionsChange(options.copy(customWidth = linkedW, customHeight = hVal))
                                } else {
                                    onOptionsChange(options.copy(customHeight = hVal))
                                }
                            }
                        },
                        label = { Text("Height px", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Quick long-side presets: 1080, 2160, 4096, 5325, 8000
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    listOf(
                        1080 to "1080",
                        2160 to "2K",
                        4096 to "4K",
                        5325 to "5325",
                        8000 to "8K"
                    ).forEach { (longEdge, lbl) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioColors.CardElevated)
                                .border(1.dp, StudioColors.Border, RoundedCornerShape(8.dp))
                                .clickable {
                                    val newW: Int
                                    val newH: Int
                                    if (docAspect >= 1f) {
                                        newW = longEdge
                                        newH = (longEdge / docAspect).roundToInt().coerceIn(64, 8000)
                                    } else {
                                        newH = longEdge
                                        newW = (longEdge * docAspect).roundToInt().coerceIn(64, 8000)
                                    }
                                    widthText = newW.toString()
                                    heightText = newH.toString()
                                    onOptionsChange(options.copy(customWidth = newW, customHeight = newH))
                                }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = StudioColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (exceedsLimit) {
                    Text(
                        text = "Maximum supported export is 64 MP (8000 × 8000 px) to protect phone memory.",
                        color = StudioColors.Danger,
                        fontSize = 11.sp
                    )
                }
            }
        }

        if (options.format == ExportFormat.JPEG || options.format == ExportFormat.WEBP) {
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
                enabled = !isExporting && customValid,
                modifier = Modifier
                    .weight(1.3f)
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
                    Text(
                        text = if (options.format == ExportFormat.PDF) "Save PDF" else "Save Gallery",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            OutlinedButton(
                onClick = onShare,
                enabled = !isExporting && customValid,
                modifier = Modifier
                    .weight(0.9f)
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
    var showCustomPicker by remember { mutableStateOf(false) }

    if (showCustomPicker) {
        CustomColorPickerDialog(
            initialColor = selected ?: 0xFF2563EB,
            onDismiss = { showCustomPicker = false },
            onConfirm = { picked ->
                showCustomPicker = false
                onSelect(picked)
            }
        )
    }

    val allSwatches = remember(RecentColorsStore.recentColors.toList()) {
        (RecentColorsStore.recentColors.toList() + PosterTemplates.studioSwatches).distinct()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Custom HEX & HSV Color Picker Wheel Trigger
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    Brush.sweepGradient(
                        listOf(
                            Color(0xFFFF3B30),
                            Color(0xFFFFCC00),
                            Color(0xFF34C759),
                            Color(0xFF00C7BE),
                            Color(0xFF007AFF),
                            Color(0xFFAF52DE),
                            Color(0xFFFF3B30)
                        )
                    )
                )
                .border(1.5.dp, Color.White, CircleShape)
                .clickable { showCustomPicker = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Custom HEX Color",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }

        allSwatches.forEach { argb ->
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
    step: Float? = null,
    onChange: (Float) -> Unit
) {
    val clamped = value.coerceIn(range.start, range.endInclusive)
    val span = (range.endInclusive - range.start).coerceAtLeast(0.001f)
    val fineStep = step ?: when {
        span <= 1.2f -> 0.01f
        span <= 3.5f -> 0.05f
        span <= 20f -> 0.5f
        span <= 420f -> 1f
        else -> 2f
    }
    val latestValue by rememberUpdatedState(clamped)
    val latestOnChange by rememberUpdatedState(onChange)

    fun nudgeBy(delta: Float) {
        val raw = (latestValue + delta).coerceIn(range.start, range.endInclusive)
        val snapped = if (fineStep >= 1f) {
            raw.roundToInt().toFloat().coerceIn(range.start, range.endInclusive)
        } else {
            ((raw / fineStep).roundToInt() * fineStep).coerceIn(range.start, range.endInclusive)
        }
        latestOnChange(snapped)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = StudioColors.TextSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueText,
                color = StudioColors.TextPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SliderStepButton(
                icon = Icons.Rounded.Remove,
                contentDescription = "Decrease $label",
                enabled = clamped > range.start + 0.0001f,
                onStep = { nudgeBy(-fineStep) }
            )
            SleekDesignerSlider(
                value = clamped,
                range = range,
                onChange = onChange,
                modifier = Modifier.weight(1f)
            )
            SliderStepButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Increase $label",
                enabled = clamped < range.endInclusive - 0.0001f,
                onStep = { nudgeBy(fineStep) }
            )
        }
    }
}

@Composable
private fun SleekDesignerSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = StudioColors.Accent
    val inactiveTrack = StudioColors.CardElevated
    val surfaceColor = StudioColors.Surface
    val latestRange by rememberUpdatedState(range)
    val latestOnChange by rememberUpdatedState(onChange)
    val span = (range.endInclusive - range.start).coerceAtLeast(0.0001f)
    val fraction = ((value - range.start) / span).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(28.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    val r = latestRange
                    val s = (r.endInclusive - r.start).coerceAtLeast(0.0001f)
                    val pad = 9.dp.toPx()
                    val usableW = (size.width - pad * 2f).coerceAtLeast(1f)

                    fun emitAt(x: Float) {
                        val f = ((x - pad) / usableW).coerceIn(0f, 1f)
                        latestOnChange((r.start + f * s).coerceIn(r.start, r.endInclusive))
                    }

                    // Scroll-safe disambiguation: do NOT consume or emit on initial down.
                    // Vertical scrolling hands off cleanly to parent scrollable containers.
                    var lockedHorizontal = false
                    var cancelledByScroll = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (!lockedHorizontal && !cancelledByScroll && !change.isConsumed) {
                                val dx = change.position.x - down.position.x
                                val dy = change.position.y - down.position.y
                                if (hypot(dx.toDouble(), dy.toDouble()) <= slop * 0.85) {
                                    change.consume()
                                    emitAt(down.position.x)
                                }
                            }
                            break
                        }
                        if (!lockedHorizontal) {
                            if (change.isConsumed) {
                                cancelledByScroll = true
                                break
                            }
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            val absX = abs(dx)
                            val absY = abs(dy)
                            if (absY > slop * 0.65f && absY > absX * 1.05f) {
                                cancelledByScroll = true
                                break
                            }
                            if (absX > slop && absX > absY * 1.2f) {
                                lockedHorizontal = true
                                change.consume()
                                emitAt(change.position.x)
                            }
                        } else {
                            change.consume()
                            emitAt(change.position.x)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 9.dp.toPx()
            val trackH = 4.dp.toPx()
            val cy = size.height * 0.5f
            val trackY = cy - trackH * 0.5f
            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
            val thumbX = pad + fraction * usableW
            val rad = trackH * 0.5f

            // Clean slim inactive track
            drawRoundRect(
                color = inactiveTrack,
                topLeft = Offset(pad, trackY),
                size = Size(usableW, trackH),
                cornerRadius = CornerRadius(rad, rad)
            )
            // Crisp active fill track
            val activeW = (thumbX - pad).coerceAtLeast(0f)
            if (activeW > 0.5f) {
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(pad, trackY),
                    size = Size(activeW, trackH),
                    cornerRadius = CornerRadius(rad, rad)
                )
            }
            // Crisp designer thumb (visible in both Light & Dark themes)
            val thumbR = 7.5.dp.toPx()
            drawCircle(
                color = Color.Black.copy(alpha = 0.14f),
                radius = thumbR + 1.5.dp.toPx(),
                center = Offset(thumbX, cy + 0.8.dp.toPx())
            )
            drawCircle(
                color = surfaceColor,
                radius = thumbR,
                center = Offset(thumbX, cy)
            )
            drawCircle(
                color = accent,
                radius = thumbR,
                center = Offset(thumbX, cy),
                style = Stroke(width = 2.4.dp.toPx())
            )
        }
    }
}

@Composable
private fun SliderStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onStep: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val latestOnStep by rememberUpdatedState(onStep)
    val latestEnabled by rememberUpdatedState(enabled)

    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) StudioColors.CardElevated else StudioColors.Card.copy(alpha = 0.5f))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!latestEnabled) return@awaitEachGesture
                    val slop = viewConfiguration.touchSlop
                    var movedOut = false
                    var holdFired = false

                    val repeatJob = scope.launch {
                        delay(280L)
                        if (!movedOut && latestEnabled) {
                            holdFired = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            while (latestEnabled && !movedOut) {
                                latestOnStep()
                                delay(65L)
                            }
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (!movedOut && !holdFired && !change.isConsumed && latestEnabled) {
                                    change.consume()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnStep()
                                }
                                break
                            }
                            val dist = hypot(
                                (change.position.x - down.position.x).toDouble(),
                                (change.position.y - down.position.y).toDouble()
                            )
                            if (change.isConsumed || dist > slop * 0.8f) {
                                movedOut = true
                                repeatJob.cancel()
                                break
                            }
                            if (holdFired) {
                                change.consume()
                            }
                        }
                    } finally {
                        repeatJob.cancel()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) StudioColors.TextPrimary else StudioColors.TextMuted.copy(alpha = 0.45f),
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun LayerQuickActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = StudioColors.TextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(StudioColors.Surface)
            .border(0.8.dp, StudioColors.Border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(13.dp))
        Text(text = label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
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
            .size(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(StudioColors.CardElevated)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = desc, tint = tint, modifier = Modifier.size(16.dp))
    }
}
