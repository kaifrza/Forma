package com.formastudio.poster.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.formastudio.poster.data.BackupEntry
import com.formastudio.poster.data.BackupKind
import com.formastudio.poster.data.BackupManager
import com.formastudio.poster.data.ForgeProjectIO
import com.formastudio.poster.data.StudioPrefsStore
import com.formastudio.poster.engine.BitmapCache
import com.formastudio.poster.engine.FontLibrary
import com.formastudio.poster.engine.ImageEffectsEngine
import com.formastudio.poster.engine.PosterExporter
import com.formastudio.poster.engine.SvgLibrary
import com.formastudio.poster.model.*
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.AppThemeMode
import com.formastudio.poster.ui.theme.StudioColors
import com.formastudio.poster.ui.theme.resolveDarkTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

private enum class ForgeExportMode {
    SINGLE_CURRENT,
    SINGLE_BACKUP_ENTRY,
    ALL_BACKUPS_BUNDLE
}

private enum class TexturePickTarget {
    TEXT_FILL,
    TEXT_BOX,
    SHAPE_FILL
}

@Composable
fun FormaStudioScreen(
    state: PosterStudioState,
    backupManager: BackupManager,
    themeMode: AppThemeMode,
    onChangeTheme: (AppThemeMode) -> Unit,
    onBackToHome: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val persistScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = resolveDarkTheme(themeMode)
    val isImeVisible = WindowInsets.ime.getBottom(density) > with(density) { 24.dp.roundToPx() }

    var activeSheet by remember { mutableStateOf<StudioSheetTab?>(null) }
    var activeObjectTool by remember { mutableStateOf<ObjectTool?>(null) }
    var svgFolderPath by remember { mutableStateOf(SvgLibrary.ROOT_DIR) }
    var exportOptions by remember { mutableStateOf(ExportOptions()) }
    var isExporting by remember { mutableStateOf(false) }
    var isRunningBoolean by remember { mutableStateOf(false) }
    var fontLibraryVersion by remember { mutableIntStateOf(0) }
    var pickingForBackdrop by rememberSaveable { mutableStateOf(false) }
    var texturePickTargetName by rememberSaveable { mutableStateOf(TexturePickTarget.TEXT_FILL.name) }

    // Phase 5 & 6 modal states
    var showCustomShapeEditor by remember { mutableStateOf(false) }
    var editingCustomShapeId by remember { mutableStateOf<String?>(null) }
    var cropLayerId by remember { mutableStateOf<String?>(null) }
    var sendToPageLayerIds by remember { mutableStateOf<Set<String>?>(null) }
    var eyedropperCallback by remember { mutableStateOf<((Long) -> Unit)?>(null) }
    var showSideDrawer by remember { mutableStateOf(false) }
    var showLayersDrawer by remember { mutableStateOf(false) }

    // Project Menu dialogs & .forma export pending target
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf("") }
    var showNewDesignSheet by remember { mutableStateOf(false) }
    var pendingForgeMode by remember { mutableStateOf(ForgeExportMode.SINGLE_CURRENT) }
    var pendingBackupEntry by remember { mutableStateOf<BackupEntry?>(null) }

    fun showToast(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    // Load persisted Grid/Ruler/Snap preferences on launch
    LaunchedEffect(Unit) {
        state.loadGridPrefs(context)
    }

    // Auto-fetch any online catalog fonts referenced by opened templates, snippets, or saved projects
    val attemptedOnlineFonts = remember { mutableSetOf<String>() }
    LaunchedEffect(state.document.id, state.documentVersion) {
        val neededIds = mutableListOf<String>()
        fun collectMissing(layers: List<PosterLayer>) {
            for (l in layers) {
                when (l) {
                    is TextLayer -> {
                        val fid = l.customFontName
                        if (fid != null && fid !in attemptedOnlineFonts && FontLibrary.isOnlineFontMissing(context, fid)) {
                            neededIds.add(fid)
                        }
                    }
                    is GroupLayer -> collectMissing(l.children)
                    else -> Unit
                }
            }
        }
        collectMissing(state.document.layers)
        if (neededIds.isNotEmpty()) {
            val distinct = neededIds.distinct()
            distinct.forEach { attemptedOnlineFonts.add(it) }
            var anyLoaded = false
            for (fid in distinct) {
                val res = FontLibrary.downloadOnlineFont(context, fid)
                if (res.success) anyLoaded = true
            }
            if (anyLoaded) {
                fontLibraryVersion++
                state.notifyFontLoaded()
            }
        }
    }

    // Debounced ~1.2s autosave whenever documentVersion increments (F-61)
    LaunchedEffect(state.documentVersion) {
        if (state.documentVersion > 0) {
            delay(1200L)
            val snapDoc = state.syncedDocumentSnapshot()
            persistScope.launch {
                state.repository.saveProject(snapDoc, updateThumbnail = false)
            }
        }
    }

    // 90s Auto-Backup Loop when document has unsaved backup changes (F-63)
    LaunchedEffect(state.document.id) {
        while (isActive) {
            delay(90_000L)
            if (state.hasChangesSinceLastBackup()) {
                val snapDoc = state.syncedDocumentSnapshot()
                persistScope.launch {
                    backupManager.createBackup(snapDoc, BackupKind.AUTO)
                }
                state.markBackedUp()
            }
        }
    }

    // Autosave + Auto-Backup on Lifecycle ON_PAUSE / ON_STOP (F-61, F-63)
    DisposableEffect(lifecycleOwner, state.document.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                val docSnap = state.syncedDocumentSnapshot()
                val dirtyForBackup = state.hasChangesSinceLastBackup()
                persistScope.launch {
                    state.repository.saveProject(docSnap, updateThumbnail = true)
                    if (dirtyForBackup) {
                        backupManager.createBackup(docSnap, BackupKind.AUTO)
                    }
                }
                if (dirtyForBackup) {
                    state.markBackedUp()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun handleExitToHome() {
        val docSnap = state.syncedDocumentSnapshot()
        val dirtyForBackup = state.hasChangesSinceLastBackup()
        state.persistWithThumbnail()
        if (dirtyForBackup) {
            persistScope.launch {
                backupManager.createBackup(docSnap, BackupKind.AUTO)
            }
            state.markBackedUp()
        }
        onBackToHome()
    }

    BackHandler {
        when {
            showSideDrawer -> showSideDrawer = false
            showLayersDrawer -> showLayersDrawer = false
            cropLayerId != null -> cropLayerId = null
            eyedropperCallback != null -> eyedropperCallback = null
            showCustomShapeEditor -> {
                showCustomShapeEditor = false
                editingCustomShapeId = null
            }
            sendToPageLayerIds != null -> sendToPageLayerIds = null
            showNewDesignSheet -> showNewDesignSheet = false
            showRenameDialog -> showRenameDialog = false
            state.isPaintMode -> state.exitPaintMode()
            state.isMultiSelectMode -> state.clearMultiSelect()
            activeSheet == StudioSheetTab.ELEMENTS && svgFolderPath != SvgLibrary.ROOT_DIR -> {
                svgFolderPath = svgFolderPath.substringBeforeLast('/', SvgLibrary.ROOT_DIR)
            }
            activeObjectTool != null -> {
                keyboardController?.hide()
                focusManager.clearFocus()
                activeObjectTool = null
            }
            activeSheet != null -> activeSheet = null
            state.selectedLayerId != null -> state.selectLayer(null)
            state.isInsideGroup -> state.exitGroup()
            else -> handleExitToHome()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val forBackdrop = pickingForBackdrop
            scope.launch {
                val persistedUri = withContext(Dispatchers.IO) {
                    BitmapCache.persistUriToAppStorage(context, uri)
                }
                if (persistedUri == null) {
                    showToast("Could not import image from gallery. Please try another photo.")
                    return@launch
                }
                val ratio = if (!forBackdrop) {
                    withContext(Dispatchers.IO) {
                        BitmapCache.getBitmapAspectRatio(context, null, persistedUri)
                    }
                } else null

                if (forBackdrop) {
                    state.updateBackground {
                        it.copy(
                            type = BackgroundType.IMAGE,
                            customImageUri = persistedUri,
                            imageResName = null
                        )
                    }
                } else {
                    state.addCustomPhoto(persistedUri, ratio)
                }
                activeSheet = null
                val docSnap = state.syncedDocumentSnapshot()
                persistScope.launch {
                    state.repository.saveProject(docSnap, updateThumbnail = true)
                }
            }
        }
    }

    val texturePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val target = runCatching { TexturePickTarget.valueOf(texturePickTargetName) }
                .getOrDefault(TexturePickTarget.TEXT_FILL)
            val selectedId = state.selectedLayer?.id
            if (selectedId != null) {
                scope.launch {
                    val persistedUri = withContext(Dispatchers.IO) {
                        BitmapCache.persistUriToAppStorage(context, uri)
                    }
                    if (persistedUri == null) {
                        showToast("Could not import texture image from gallery.")
                        return@launch
                    }
                    when (target) {
                        TexturePickTarget.TEXT_BOX -> state.updateLayer(selectedId) { layer ->
                            if (layer is TextLayer) {
                                val curBox = layer.resolvedBoxFill()
                                layer.copy(
                                    boxEnabled = true,
                                    boxFill = curBox.copy(mode = FillMode.TEXTURE, textureUri = persistedUri, textureResName = null)
                                )
                            } else layer
                        }
                        TexturePickTarget.TEXT_FILL -> state.updateLayer(selectedId) { layer ->
                            if (layer is TextLayer) {
                                val curFill = layer.resolvedFill()
                                layer.copy(
                                    fillSpec = curFill.copy(mode = FillMode.TEXTURE, textureUri = persistedUri, textureResName = null)
                                )
                            } else layer
                        }
                        TexturePickTarget.SHAPE_FILL -> state.updateLayer(selectedId) { layer ->
                            if (layer is ShapeLayer) {
                                val curFill = layer.resolvedFill()
                                layer.copy(
                                    fillEnabled = true,
                                    fillSpec = curFill.copy(mode = FillMode.TEXTURE, textureUri = persistedUri, textureResName = null)
                                )
                            } else layer
                        }
                    }
                    val docSnap = state.syncedDocumentSnapshot()
                    persistScope.launch {
                        state.repository.saveProject(docSnap, updateThumbnail = true)
                    }
                }
            }
        }
    }

    val svgPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val (validSvgs, skippedCount) = withContext(Dispatchers.IO) {
                    val valid = mutableListOf<Triple<String, String, Float>>()
                    var skipped = 0
                    for (uri in uris) {
                        val xml = runCatching {
                            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        }.getOrNull()
                        val parsed = SvgLibrary.getSvgFromXml(xml)
                        if (xml != null && parsed != null) {
                            val ratio = SvgLibrary.aspectRatioOf(parsed)
                            val cleanName = uri.lastPathSegment
                                ?.substringAfterLast('/')
                                ?.substringAfterLast(':')
                                ?.substringBeforeLast('.')
                                ?.ifBlank { "Custom SVG" }
                                ?: "Custom SVG"
                            valid.add(Triple(xml, cleanName, ratio))
                        } else {
                            skipped++
                        }
                    }
                    valid to skipped
                }
                if (validSvgs.isNotEmpty()) {
                    state.addCustomSvgsBatch(validSvgs)
                    activeSheet = null
                    val msg = when {
                        skippedCount > 0 -> "Added ${validSvgs.size} SVGs ($skippedCount skipped)"
                        validSvgs.size == 1 -> "Added ${validSvgs.first().second}"
                        else -> "Added ${validSvgs.size} SVGs to canvas"
                    }
                    showToast(msg)
                } else {
                    showToast("Could not read SVG file. Please select valid .svg file(s).")
                }
            }
        }
    }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    FontLibrary.importFontsFromUris(context, uris)
                }
                if (res.imported.isNotEmpty()) {
                    fontLibraryVersion++
                    val firstImported = res.imported.first()
                    val sel = state.selectedLayer
                    if (sel is TextLayer) {
                        state.updateLayer(sel.id) {
                            val t = it as TextLayer
                            t.copy(customFontName = firstImported.id)
                        }
                    }
                }
                showToast(res.message)
            }
        }
    }

    val saveForgeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destUri: Uri? ->
        if (destUri != null) {
            scope.launch {
                val res = when (pendingForgeMode) {
                    ForgeExportMode.SINGLE_CURRENT -> ForgeProjectIO.exportSingleProject(
                        context = context,
                        repository = state.repository,
                        doc = state.document,
                        destUri = destUri
                    )
                    ForgeExportMode.SINGLE_BACKUP_ENTRY -> {
                        val entry = pendingBackupEntry
                        val docToExport = entry?.let { withContext(Dispatchers.IO) { backupManager.loadBackupDocument(it) } }
                        if (docToExport != null) {
                            ForgeProjectIO.exportSingleProject(
                                context = context,
                                repository = state.repository,
                                doc = docToExport,
                                destUri = destUri
                            )
                        } else {
                            com.formastudio.poster.data.ForgeIOResult(false, "Backup snapshot could not be loaded")
                        }
                    }
                    ForgeExportMode.ALL_BACKUPS_BUNDLE -> ForgeProjectIO.exportAllBackupsBundle(
                        context = context,
                        repository = state.repository,
                        backupManager = backupManager,
                        currentDoc = state.document,
                        destUri = destUri
                    )
                }
                pendingBackupEntry = null
                showToast(res.message)
            }
        }
    }

    val openForgeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri: Uri? ->
        if (sourceUri != null) {
            scope.launch {
                val res = ForgeProjectIO.importForgeFile(
                    context = context,
                    repository = state.repository,
                    backupManager = backupManager,
                    sourceUri = sourceUri,
                    currentDocForSafety = state.document
                )
                if (res.success && res.document != null) {
                    state.replaceDocumentFromRestore(res.document)
                    activeSheet = null
                    activeObjectTool = null
                }
                showToast(res.message)
            }
        }
    }

    // Keep object tool state synchronized when selection changes
    LaunchedEffect(state.selectedLayerId) {
        if (state.selectedLayerId == null) {
            activeObjectTool = null
        } else {
            if (!showLayersDrawer) {
                activeSheet = null
            }
            val layer = state.selectedLayer
            if (layer != null && activeObjectTool != null && activeObjectTool !in toolsForLayer(layer, state.isInsideGroup, state.copiedStyleLayer != null)) {
                activeObjectTool = null
            }
        }
    }

    CompositionLocalProvider(
        LocalCanvasEyedropperTrigger provides { onPicked ->
            activeSheet = null
            activeObjectTool = null
            showLayersDrawer = false
            eyedropperCallback = onPicked
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            containerColor = StudioColors.Bg,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = StudioColors.CardElevated,
                        contentColor = StudioColors.TextPrimary,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            },
            topBar = {
                StudioTopAppBar(
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    layersActive = showLayersDrawer,
                    paintActive = state.isPaintMode,
                    pagesActive = activeSheet == StudioSheetTab.PAGES,
                    pageIndicator = "P${state.activePageIndex + 1}/${state.pageCount}",
                    projectMenuActive = showSideDrawer || activeSheet == StudioSheetTab.EXPORT || activeSheet == StudioSheetTab.BACKUPS,
                    onBack = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        handleExitToHome()
                    },
                    onUndo = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        state.undo()
                    },
                    onRedo = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        state.redo()
                    },
                    onPages = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeObjectTool = null
                        showLayersDrawer = false
                        showSideDrawer = false
                        if (state.isPaintMode) state.exitPaintMode()
                        activeSheet = if (activeSheet == StudioSheetTab.PAGES) null else StudioSheetTab.PAGES
                    },
                    onPaint = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeSheet = null
                        activeObjectTool = null
                        showLayersDrawer = false
                        showSideDrawer = false
                        if (state.isPaintMode) state.exitPaintMode() else state.enterPaintMode()
                    },
                    onLayers = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeObjectTool = null
                        activeSheet = null
                        showSideDrawer = false
                        if (state.isPaintMode) state.exitPaintMode()
                        showLayersDrawer = !showLayersDrawer
                    },
                    onOpenSideDrawer = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeObjectTool = null
                        showLayersDrawer = false
                        if (state.isPaintMode) state.exitPaintMode()
                        showSideDrawer = !showSideDrawer
                    }
                )
            },
            bottomBar = {
                if (state.isPaintMode) {
                    PaintModeBottomBar(
                        state = state,
                        onDone = { state.exitPaintMode() }
                    )
                } else if (!isImeVisible) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // 1. Multi-Select Floating Action Bar OR Single-Object Horizontal Tool Strip
                        val hideBottomNav = !state.isMultiSelectMode && state.selectedLayer != null && activeObjectTool != null && activeSheet == null
                        if (state.isMultiSelectMode) {
                            MultiSelectActionBar(
                                state = state,
                                isProcessing = isRunningBoolean,
                                onRunBooleanOp = { op ->
                                    val targets = state.selectedLayersList
                                    if (targets.size >= 2) {
                                        scope.launch {
                                            isRunningBoolean = true
                                            val res = withContext(Dispatchers.IO) {
                                                ImageEffectsEngine.performBooleanOp(context, state.document, targets, op)
                                            }
                                            isRunningBoolean = false
                                            if (res.success && res.layer != null) {
                                                state.replaceLayersWithBooleanResult(targets.map { it.id }.toSet(), res.layer)
                                            }
                                            showToast(res.message)
                                        }
                                    }
                                },
                                onSendToPage = {
                                    if (state.selectedLayerIds.isNotEmpty()) {
                                        sendToPageLayerIds = state.selectedLayerIds
                                    }
                                },
                                onToast = { showToast(it) }
                            )
                        } else {
                            val selected = state.selectedLayer
                            if (selected != null && activeSheet != StudioSheetTab.EXPORT) {
                                SelectedObjectHorizontalToolBar(
                                    layer = selected,
                                    isInsideGroup = state.isInsideGroup,
                                    hasCopiedStyle = state.copiedStyleLayer != null,
                                    activeTool = activeObjectTool,
                                    includeNavBarPadding = hideBottomNav,
                                    onSelectTool = { tool ->
                                        activeSheet = null
                                        activeObjectTool = if (activeObjectTool == tool) null else tool
                                    },
                                    onInstantAction = { tool ->
                                        when (tool) {
                                            ObjectTool.COPY -> state.duplicateSelected()
                                            ObjectTool.TO_FRONT -> state.moveLayerOrder(selected.id, +1)
                                            ObjectTool.TO_BACK -> state.moveLayerOrder(selected.id, -1)
                                            ObjectTool.LOCK -> state.toggleLock(selected.id)
                                            ObjectTool.DELETE -> {
                                                activeObjectTool = null
                                                state.deleteLayer(selected.id)
                                            }
                                            ObjectTool.COPY_STYLE -> {
                                                if (state.copyStyleFromSelected()) showToast("Style copied")
                                            }
                                            ObjectTool.PASTE_STYLE -> {
                                                if (state.pasteStyleToSelected()) showToast("Style pasted")
                                            }
                                            ObjectTool.SEND_PAGE -> {
                                                sendToPageLayerIds = setOf(selected.id)
                                            }
                                            ObjectTool.GROUP_OPEN -> {
                                                activeObjectTool = null
                                                state.openGroup(selected.id)
                                            }
                                            ObjectTool.UNGROUP -> {
                                                activeObjectTool = null
                                                if (state.ungroupLayer(selected.id)) showToast("Ungrouped")
                                            }
                                            ObjectTool.UNMERGE -> {
                                                activeObjectTool = null
                                                if (state.unmergeImageLayer(selected.id)) showToast("Layers restored (Unmerged)")
                                            }
                                            ObjectTool.EXTRACT_GROUP -> {
                                                activeObjectTool = null
                                                if (state.extractLayerFromOpenGroup(selected.id)) showToast("Layer extracted from group")
                                            }
                                            ObjectTool.EDIT_POINTS -> {
                                                if (selected is ShapeLayer) {
                                                    editingCustomShapeId = selected.id
                                                    showCustomShapeEditor = true
                                                }
                                            }
                                            ObjectTool.CROP -> {
                                                if (selected is ImageLayer) {
                                                    activeObjectTool = null
                                                    cropLayerId = selected.id
                                                }
                                            }
                                            ObjectTool.CONVERT_TO_OBJECT -> {
                                                if (selected is TextLayer) {
                                                    activeObjectTool = null
                                                    scope.launch {
                                                        isRunningBoolean = true
                                                        val res = withContext(Dispatchers.IO) {
                                                            ImageEffectsEngine.convertTextLayerToObject(context, selected)
                                                        }
                                                        isRunningBoolean = false
                                                        if (res.success && res.layer != null) {
                                                            state.replaceLayerWithObject(selected.id, res.layer)
                                                        }
                                                        showToast(res.message)
                                                    }
                                                }
                                            }
                                            ObjectTool.PAINT_CONTINUE -> {
                                                activeObjectTool = null
                                                state.enterPaintMode()
                                            }
                                            ObjectTool.PAINT_CLEAR -> {
                                                state.clearActivePaintLayer()
                                                showToast("Paint strokes cleared")
                                            }
                                            else -> Unit
                                        }
                                    },
                                    onDeselect = {
                                        activeObjectTool = null
                                        state.selectLayer(null)
                                    }
                                )
                            }
                        }

                        // 2. PixelLab-Style Icon-Only Bottom Navigation Bar (auto-hides while editing a tool so canvas stays wide open!)
                        if (!hideBottomNav) {
                            PixelLabIconOnlyBottomNav(
                                activeSheet = activeSheet,
                                onSelectTab = { tab ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeObjectTool = null
                                    showLayersDrawer = false
                                    activeSheet = if (activeSheet == tab) null else tab
                                }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Live hardware-accelerated Poster Canvas
                PosterCanvasStage(
                    state = state,
                    modifier = Modifier.fillMaxSize(),
                    isEyedropperActive = eyedropperCallback != null,
                    onEyedropperPicked = { pickedArgb ->
                        val cb = eyedropperCallback
                        eyedropperCallback = null
                        cb?.invoke(pickedArgb)
                    },
                    onCancelEyedropper = { eyedropperCallback = null },
                    onDoubleTapTextLayer = {
                        activeSheet = null
                        activeObjectTool = ObjectTool.EDIT_TEXT
                    }
                )

                // Open-Group Banner (when editing inside a GroupLayer, F-24)
                val openGrp = state.openGroupLayer
                if (openGrp != null && eyedropperCallback == null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(StudioColors.Surface.copy(alpha = 0.96f))
                            .border(1.5.dp, Color(0xFF06B6D4), RoundedCornerShape(99.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${openGrp.name} (${openGrp.children.size})",
                            color = StudioColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color(0xFF06B6D4))
                                .clickable {
                                    activeObjectTool = null
                                    state.exitGroup()
                                }
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text("Exit Group", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Draggable Swipe-Down-to-Close Sheet for Main Studio Tabs & Header Modals
                val sheetTab = activeSheet
                DraggableStudioSheet(
                    visible = sheetTab != null,
                    title = sheetTab?.title ?: "",
                    onDismiss = { activeSheet = null },
                    minHeight = 160.dp,
                    maxHeight = when (sheetTab) {
                        StudioSheetTab.ELEMENTS, StudioSheetTab.EXPORT, StudioSheetTab.BACKUPS, StudioSheetTab.PAGES -> 410.dp
                        else -> 340.dp
                    }
                ) {
                    when (sheetTab) {
                        StudioSheetTab.TEMPLATES -> TemplatesSheetContent(
                            state = state,
                            onApplied = { activeSheet = null }
                        )
                        StudioSheetTab.TEXT -> TextAddSheetContent(
                            state = state,
                            onAdded = {
                                activeSheet = null
                                activeObjectTool = ObjectTool.EDIT_TEXT
                            }
                        )
                        StudioSheetTab.ELEMENTS -> ElementsSheetContent(
                            state = state,
                            currentFolderPath = svgFolderPath,
                            onFolderPathChange = { svgFolderPath = it },
                            onImportSvgFromPhone = {
                                svgPickerLauncher.launch(arrayOf("image/svg+xml", "*/*"))
                            },
                            onOpenCustomShapeEditor = {
                                activeSheet = null
                                editingCustomShapeId = null
                                showCustomShapeEditor = true
                            },
                            onToast = { showToast(it) },
                            onAdded = {
                                activeSheet = null
                                activeObjectTool = null
                            }
                        )
                        StudioSheetTab.PHOTOS -> PhotosSheetContent(
                            state = state,
                            onPickFromGallery = {
                                pickingForBackdrop = false
                                photoPickerLauncher.launch("image/*")
                            },
                            onDone = { activeSheet = null }
                        )
                        StudioSheetTab.BACKDROP -> BackdropSheetContent(
                            state = state,
                            onPickBackdropImage = {
                                pickingForBackdrop = true
                                photoPickerLauncher.launch("image/*")
                            }
                        )
                        StudioSheetTab.EFFECTS -> EffectsSheetContent(state = state)
                        StudioSheetTab.LAYERS -> Unit
                        StudioSheetTab.PAGES -> PagesSheetContent(
                            state = state,
                            onDone = { activeSheet = null },
                            onToast = { showToast(it) }
                        )
                        StudioSheetTab.INSPECTOR -> LayerInspectorSheetContent(state = state)
                        StudioSheetTab.CANVAS_SIZE -> CanvasSizeSheetContent(
                            state = state,
                            onDone = { activeSheet = null }
                        )
                        StudioSheetTab.PROJECT_MENU -> ProjectMenuSheetContent(
                            state = state,
                            onNewDesign = {
                                activeSheet = null
                                showNewDesignSheet = true
                            },
                            onMyDesigns = {
                                activeSheet = null
                                handleExitToHome()
                            },
                            onRenameDesign = {
                                renameInput = state.document.title
                                activeSheet = null
                                showRenameDialog = true
                            },
                            onCanvasSize = {
                                activeSheet = StudioSheetTab.CANVAS_SIZE
                            },
                            onSaveForgeFile = {
                                pendingForgeMode = ForgeExportMode.SINGLE_CURRENT
                                saveForgeLauncher.launch(ForgeProjectIO.suggestedFileName(state.document))
                            },
                            onOpenForgeFile = {
                                openForgeLauncher.launch(arrayOf("*/*"))
                            },
                            onOpenBackups = {
                                activeSheet = StudioSheetTab.BACKUPS
                            }
                        )
                        StudioSheetTab.BACKUPS -> BackupsSheetContent(
                            state = state,
                            repository = state.repository,
                            backupManager = backupManager,
                            onBackupNow = {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        backupManager.createBackup(state.document, BackupKind.MANUAL)
                                    }
                                    state.markBackedUp()
                                    showToast("Manual backup created")
                                }
                            },
                            onExportSingleForge = {
                                pendingForgeMode = ForgeExportMode.SINGLE_CURRENT
                                saveForgeLauncher.launch(ForgeProjectIO.suggestedFileName(state.document))
                            },
                            onRestoreFromFile = {
                                openForgeLauncher.launch(arrayOf("*/*"))
                            },
                            onExportAllBackups = {
                                pendingForgeMode = ForgeExportMode.ALL_BACKUPS_BUNDLE
                                saveForgeLauncher.launch(ForgeProjectIO.suggestedFileName(state.document, isBundle = true))
                            },
                            onExportEntryAsForge = { entry ->
                                pendingBackupEntry = entry
                                pendingForgeMode = ForgeExportMode.SINGLE_BACKUP_ENTRY
                                saveForgeLauncher.launch(ForgeProjectIO.suggestedFileName(state.document))
                            },
                            onRestoredDocument = { msg ->
                                activeSheet = null
                                activeObjectTool = null
                                showToast(msg)
                            }
                        )
                        StudioSheetTab.EXPORT -> ExportSheetContent(
                            state = state,
                            options = exportOptions,
                            isExporting = isExporting,
                            onOptionsChange = { exportOptions = it },
                            onSaveGallery = {
                                scope.launch {
                                    isExporting = true
                                    val result = PosterExporter.saveToGallery(context, state.document, exportOptions)
                                    isExporting = false
                                    activeSheet = null
                                    showToast(result.message)
                                }
                            },
                            onShare = {
                                scope.launch {
                                    isExporting = true
                                    val result = PosterExporter.sharePoster(context, state.document, exportOptions)
                                    isExporting = false
                                    if (!result.success) showToast(result.message)
                                }
                            }
                        )
                        null -> Unit
                    }
                }

                // Draggable Swipe-Down-to-Close Compact Tool Tray for Selected Object's Active Horizontal Tool
                val selectedLayer = state.selectedLayer
                val currentTool = activeObjectTool
                DraggableStudioSheet(
                    visible = selectedLayer != null && currentTool != null && activeSheet == null && !state.isMultiSelectMode && !state.isPaintMode,
                    title = currentTool?.label ?: "",
                    onDismiss = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        activeObjectTool = null
                    },
                    minHeight = 100.dp,
                    maxHeight = when (currentTool) {
                        ObjectTool.EDIT_TEXT -> 188.dp
                        ObjectTool.TEXT_SIZE -> 156.dp
                        else -> 248.dp
                    }
                ) {
                    if (selectedLayer != null && currentTool != null) {
                        ObjectToolControlContent(
                            tool = currentTool,
                            layer = selectedLayer,
                            state = state,
                            fontLibraryVersion = fontLibraryVersion,
                            onImportFonts = {
                                fontPickerLauncher.launch(arrayOf("*/*"))
                            },
                            onFontLibraryChanged = {
                                fontLibraryVersion++
                            },
                            onPickTextTexture = {
                                texturePickTargetName = TexturePickTarget.TEXT_FILL.name
                                texturePickerLauncher.launch("image/*")
                            },
                            onPickBoxTexture = {
                                texturePickTargetName = TexturePickTarget.TEXT_BOX.name
                                texturePickerLauncher.launch("image/*")
                            },
                            onPickShapeTexture = {
                                texturePickTargetName = TexturePickTarget.SHAPE_FILL.name
                                texturePickerLauncher.launch("image/*")
                            },
                            onToast = { showToast(it) }
                        )
                    }
                }

                // Full-screen Custom Shape Studio (F-43)
                if (showCustomShapeEditor) {
                    val existing = editingCustomShapeId?.let { eid ->
                        state.activeLayers.firstOrNull { it.id == eid } as? ShapeLayer
                    }
                    CustomShapeEditorDialog(
                        initialPoints = existing?.customPoints ?: emptyList(),
                        initialSmooth = existing?.customSmooth ?: false,
                        initialClosed = existing?.customClosed ?: true,
                        initialName = existing?.name ?: "My Shape",
                        onDismiss = {
                            showCustomShapeEditor = false
                            editingCustomShapeId = null
                        },
                        onApplyToCanvas = { pts, smooth, closed, name ->
                            if (existing != null) {
                                state.updateLayer(existing.id) {
                                    val s = it as ShapeLayer
                                    s.copy(
                                        name = name.trim().ifBlank { s.name },
                                        shapeKind = ShapeKind.CUSTOM_PATH,
                                        customPoints = pts,
                                        customSmooth = smooth,
                                        customClosed = closed
                                    )
                                }
                            } else {
                                state.addCustomShapeLayer(pts, smooth, closed, name)
                            }
                            showCustomShapeEditor = false
                            editingCustomShapeId = null
                        },
                        onSaveToMyShapes = { pts, smooth, closed, name ->
                            StudioPrefsStore.saveCustomShape(
                                context,
                                SavedCustomShape(
                                    name = name.trim().ifBlank { "My Shape" },
                                    points = pts,
                                    smooth = smooth,
                                    closed = closed
                                )
                            )
                            showToast("Saved to My Shapes")
                        }
                    )
                }

                // Full-Screen Interactive Visual Photo Crop Editor
                val targetCropLayer = cropLayerId?.let { cid ->
                    state.activeLayers.firstOrNull { it.id == cid } as? ImageLayer
                }
                if (targetCropLayer != null) {
                    ImageCropStudioDialog(
                        layer = targetCropLayer,
                        onDismiss = { cropLayerId = null },
                        onApply = { cL, cT, cR, cB, croppedAspect, makeCircle ->
                            state.updateLayer(targetCropLayer.id) { cur ->
                                val img = cur as ImageLayer
                                val cx = img.x + img.width * 0.5f
                                val cy = img.y + img.height * 0.5f
                                val refDiag = maxOf(img.width, img.height).coerceAtLeast(120f)
                                val (newW, newH) = if (croppedAspect >= 1f) {
                                    refDiag to (refDiag / croppedAspect)
                                } else {
                                    (refDiag * croppedAspect) to refDiag
                                }
                                img.copy(
                                    x = cx - newW * 0.5f,
                                    y = cy - newH * 0.5f,
                                    width = newW.coerceAtLeast(48f),
                                    height = newH.coerceAtLeast(48f),
                                    cropLeft = cL,
                                    cropTop = cT,
                                    cropRight = cR,
                                    cropBottom = cB,
                                    cornerRadius = if (makeCircle) min(newW, newH) * 0.5f else img.cornerRadius
                                )
                            }
                            cropLayerId = null
                            showToast("Photo cropped")
                        }
                    )
                }

                // Send to Page Dialog (F-57)
                val pendingSendIds = sendToPageLayerIds
                if (pendingSendIds != null) {
                    SendToPageDialog(
                        state = state,
                        layerIds = pendingSendIds,
                        onDismiss = { sendToPageLayerIds = null },
                        onDone = { msg ->
                            sendToPageLayerIds = null
                            showToast(msg)
                        }
                    )
                }

                // New Design draggable sheet inside editor (from Project Menu)
                DraggableStudioSheet(
                    visible = showNewDesignSheet,
                    title = "Create New Design",
                    onDismiss = { showNewDesignSheet = false },
                    minHeight = 260.dp,
                    maxHeight = 540.dp
                ) {
                    CreatePosterSheetContent(
                        isDark = isDark,
                        onCreate = { title, width, height, darkCanvas ->
                            state.persistWithThumbnail()
                            val newDoc = state.repository.createBlankProject(title, width, height, darkCanvas)
                            state.openDocument(newDoc)
                            showNewDesignSheet = false
                            activeSheet = null
                            activeObjectTool = null
                        }
                    )
                }

                // Rename Design Dialog
                if (showRenameDialog) {
                    AlertDialog(
                        onDismissRequest = { showRenameDialog = false },
                        containerColor = StudioColors.Surface,
                        title = { Text("Rename Design", color = StudioColors.TextPrimary, fontWeight = FontWeight.Bold) },
                        text = {
                            OutlinedTextField(
                                value = renameInput,
                                onValueChange = { renameInput = it },
                                singleLine = true,
                                label = { Text("Design Name") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    state.renameDocument(renameInput)
                                    state.persistNow(updateThumbnail = false)
                                    showRenameDialog = false
                                    showToast("Renamed to \"${state.document.title}\"")
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent)
                            ) {
                                Text("Save", fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRenameDialog = false }) {
                                Text("Cancel")
                            }
                        }
                    )
                }
            }
        }

        // Right-Side Navigation Drawer opened from Header 3-Dot button (with Export + Project + Canvas actions)
        StudioSideNavDrawer(
            visible = showSideDrawer,
            docTitle = state.document.title,
            docResolution = "${state.document.width} × ${state.document.height} px",
            pageIndicator = "Page ${state.activePageIndex + 1} of ${state.pageCount}",
            showGrid = state.showGrid,
            showRulers = state.showRulers,
            themeMode = themeMode,
            onDismiss = { showSideDrawer = false },
            onExport = {
                showSideDrawer = false
                activeObjectTool = null
                activeSheet = StudioSheetTab.EXPORT
            },
            onNewDesign = {
                showSideDrawer = false
                showNewDesignSheet = true
            },
            onRename = {
                showSideDrawer = false
                renameInput = state.document.title
                showRenameDialog = true
            },
            onSaveSnapshot = {
                showSideDrawer = false
                val snap = state.syncedDocumentSnapshot()
                persistScope.launch {
                    state.repository.saveProject(snap, updateThumbnail = true)
                    backupManager.createBackup(snap, BackupKind.MANUAL)
                }
                state.markBackedUp()
                showToast("Saved & backup created")
            },
            onPages = {
                showSideDrawer = false
                activeSheet = StudioSheetTab.PAGES
            },
            onCanvasSize = {
                showSideDrawer = false
                activeSheet = StudioSheetTab.CANVAS_SIZE
            },
            onTemplates = {
                showSideDrawer = false
                activeSheet = StudioSheetTab.TEMPLATES
            },
            onExportForma = {
                showSideDrawer = false
                pendingForgeMode = ForgeExportMode.SINGLE_CURRENT
                val safeName = state.document.title.lowercase().replace(Regex("[^a-z0-9_-]+"), "-").trim('-').ifBlank { "forma-design" }
                saveForgeLauncher.launch("$safeName.forma")
            },
            onImportForma = {
                showSideDrawer = false
                openForgeLauncher.launch(arrayOf("*/*"))
            },
            onOpenBackups = {
                showSideDrawer = false
                activeSheet = StudioSheetTab.BACKUPS
            },
            onToggleGrid = {
                state.showGrid = !state.showGrid
            },
            onToggleRulers = {
                state.updateShowRulers(context, !state.showRulers)
            },
            onCycleTheme = {
                val next = when (themeMode) {
                    AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
                    AppThemeMode.LIGHT -> AppThemeMode.DARK
                    AppThemeMode.DARK -> AppThemeMode.SYSTEM
                }
                onChangeTheme(next)
            },
            onBackHome = {
                showSideDrawer = false
                handleExitToHome()
            }
        )

        // Right-Side Slide-Over Layers Drawer (swipe right or tap scrim to dismiss)
        StudioLayersSideDrawer(
            visible = showLayersDrawer,
            state = state,
            onDismiss = { showLayersDrawer = false },
            onToast = { showToast(it) }
        )
        }
    }
}

@Composable
private fun StudioTopAppBar(
    canUndo: Boolean,
    canRedo: Boolean,
    layersActive: Boolean,
    paintActive: Boolean,
    pagesActive: Boolean,
    pageIndicator: String,
    projectMenuActive: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPages: () -> Unit,
    onPaint: () -> Unit,
    onLayers: () -> Unit,
    onOpenSideDrawer: () -> Unit
) {
    Surface(
        color = StudioColors.Surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(48.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TopIconAction(Icons.AutoMirrored.Rounded.ArrowBack, "Home", enabled = true, active = false, onClick = onBack)
                TopIconAction(Icons.Rounded.Undo, "Undo", enabled = canUndo, active = false, onClick = onUndo)
                TopIconAction(Icons.Rounded.Redo, "Redo", enabled = canRedo, active = false, onClick = onRedo)

                // Compact Multi-Page pill (P1/N)
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (pagesActive) StudioColors.Accent else StudioColors.Card)
                        .clickable(onClick = onPages)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pageIndicator,
                        color = if (pagesActive) Color.White else StudioColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                TopIconAction(Icons.Rounded.Brush, "Paint Mode", enabled = true, active = paintActive, onClick = onPaint)
                TopIconAction(Icons.Rounded.Layers, "Layers", enabled = true, active = layersActive, onClick = onLayers)
                TopIconAction(Icons.Rounded.MoreVert, "Menu & Export", enabled = true, active = projectMenuActive, onClick = onOpenSideDrawer)
            }
            HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.7f))
        }
    }
}

/** Animated Right-Side Navigation Drawer triggered by the header 3-dot button. */
@Composable
private fun StudioSideNavDrawer(
    visible: Boolean,
    docTitle: String,
    docResolution: String,
    pageIndicator: String,
    showGrid: Boolean,
    showRulers: Boolean,
    themeMode: AppThemeMode,
    onDismiss: () -> Unit,
    onExport: () -> Unit,
    onNewDesign: () -> Unit,
    onRename: () -> Unit,
    onSaveSnapshot: () -> Unit,
    onPages: () -> Unit,
    onCanvasSize: () -> Unit,
    onTemplates: () -> Unit,
    onExportForma: () -> Unit,
    onImportForma: () -> Unit,
    onOpenBackups: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleRulers: () -> Unit,
    onCycleTheme: () -> Unit,
    onBackHome: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Surface(
                color = StudioColors.Surface,
                shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(min = 276.dp, max = 316.dp)
                    .border(
                        width = 1.dp,
                        color = StudioColors.Border,
                        shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)
                    )
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {}
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Drawer Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = docTitle,
                                color = StudioColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$docResolution  •  $pageIndicator",
                                color = StudioColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close menu", tint = StudioColors.TextSecondary)
                        }
                    }

                    // Primary Export Action Button
                    Button(
                        onClick = onExport,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Image / PDF", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }

                    HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 4.dp))

                    Text("DESIGN & PAGES", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    SideNavRow(Icons.Rounded.AddBox, "New Blank Design", onNewDesign)
                    SideNavRow(Icons.Rounded.Edit, "Rename Design", onRename)
                    SideNavRow(Icons.Rounded.SaveAs, "Save & Create Backup", onSaveSnapshot)
                    SideNavRow(Icons.Rounded.Layers, "Manage Pages ($pageIndicator)", onPages)
                    SideNavRow(Icons.Rounded.CropFree, "Canvas Size ($docResolution)", onCanvasSize)
                    SideNavRow(Icons.Rounded.Dashboard, "Templates", onTemplates)

                    HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 4.dp))

                    Text("PROJECT FILES (.forma)", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    SideNavRow(Icons.Rounded.Share, "Export .forma Project", onExportForma)
                    SideNavRow(Icons.Rounded.FileOpen, "Import .forma File", onImportForma)
                    SideNavRow(Icons.Rounded.Backup, "Backups & Restore", onOpenBackups)

                    HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 4.dp))

                    Text("WORKSPACE", color = StudioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    SideNavToggleRow(Icons.Rounded.GridOn, "Canvas Grid", showGrid, onToggleGrid)
                    SideNavToggleRow(Icons.Rounded.AspectRatio, "Pixel Rulers", showRulers, onToggleRulers)
                    val themeIcon = when (themeMode) {
                        AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                        AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                        AppThemeMode.DARK -> Icons.Rounded.DarkMode
                    }
                    SideNavRow(themeIcon, "Theme: ${themeMode.label}", onCycleTheme)

                    HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 4.dp))
                    SideNavRow(Icons.AutoMirrored.Rounded.ArrowBack, "All Projects (Home)", onBackHome)
                }
            }
        }
    }
}

/** Animated Right-Side Slide-Over Layers Drawer with swipe-right dismiss and live canvas peek. */
@Composable
private fun StudioLayersSideDrawer(
    visible: Boolean,
    state: PosterStudioState,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit
) {
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 72.dp.toPx() }
    var dragOffsetX by remember(visible) { mutableFloatStateOf(0f) }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x5A000000))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Surface(
                color = StudioColors.Surface,
                shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp),
                shadowElevation = 20.dp,
                modifier = Modifier
                    .offset { IntOffset(dragOffsetX.roundToInt().coerceAtLeast(0), 0) }
                    .fillMaxHeight()
                    .fillMaxWidth(0.82f)
                    .widthIn(min = 278.dp, max = 332.dp)
                    .border(
                        width = 1.dp,
                        color = StudioColors.Border,
                        shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)
                    )
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {}
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Sticky Drawer Header (also supports horizontal swipe-right to close)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        if (dragOffsetX >= dismissThresholdPx) {
                                            onDismiss()
                                        }
                                        dragOffsetX = 0f
                                    },
                                    onDragCancel = { dragOffsetX = 0f },
                                    onHorizontalDrag = { _, dragAmount ->
                                        dragOffsetX = (dragOffsetX + dragAmount).coerceAtLeast(0f)
                                    }
                                )
                            }
                            .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Subtle left edge grab pill
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(24.dp)
                                .clip(CircleShape)
                                .background(StudioColors.TextMuted.copy(alpha = 0.45f))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.isInsideGroup) {
                                    state.openGroupLayer?.name ?: "Group"
                                } else {
                                    "Layers"
                                },
                                color = StudioColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${state.activeLayers.size} ${if (state.activeLayers.size == 1) "layer" else "layers"} • swipe right to close",
                                color = StudioColors.TextMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (state.isInsideGroup) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StudioColors.AccentSoft)
                                    .border(1.dp, StudioColors.Accent, RoundedCornerShape(10.dp))
                                    .clickable { state.exitGroup() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                    contentDescription = "Exit group",
                                    tint = StudioColors.Accent,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .widthIn(min = 34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (state.isMultiSelectMode) StudioColors.Accent else StudioColors.Card)
                                .border(
                                    1.dp,
                                    if (state.isMultiSelectMode) StudioColors.Accent else StudioColors.Border,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { state.toggleMultiSelectMode() }
                                .padding(horizontal = if (state.isMultiSelectMode && state.selectedLayerIds.isNotEmpty()) 8.dp else 0.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Checklist,
                                    contentDescription = "Multi-select layers",
                                    tint = if (state.isMultiSelectMode) Color.White else StudioColors.TextPrimary,
                                    modifier = Modifier.size(17.dp)
                                )
                                if (state.isMultiSelectMode && state.selectedLayerIds.isNotEmpty()) {
                                    Text(
                                        text = state.selectedLayerIds.size.toString(),
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close layers",
                                tint = StudioColors.TextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.7f))

                    // Scrollable Layer Stack filling the full drawer height
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        LayersSheetContent(
                            state = state,
                            onEditSelected = onDismiss,
                            showHeaderBar = false,
                            compactForDrawer = true
                        )
                    }

                    // Quick Multi-Select Footer when selecting multiple layers in the drawer
                    if (state.isMultiSelectMode && state.selectedLayerIds.isNotEmpty()) {
                        HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.7f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StudioColors.Card)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.selectedLayerIds.size >= 2) {
                                Button(
                                    onClick = {
                                        if (state.groupSelectedLayers()) {
                                            onToast("Grouped layers")
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                ) {
                                    Icon(Icons.Rounded.FolderCopy, contentDescription = "Group layers", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("${state.selectedLayerIds.size}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StudioColors.Surface)
                                    .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
                                    .clickable {
                                        state.deleteSelectedLayers()
                                        onToast("Deleted selected layers")
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete selected", tint = StudioColors.Danger, modifier = Modifier.size(18.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StudioColors.Success)
                                    .clickable { state.clearMultiSelect() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = "Done multi-select", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SideNavRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioColors.Card)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = StudioColors.Accent, modifier = Modifier.size(18.dp))
        Text(label, color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = StudioColors.TextMuted, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun SideNavToggleRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioColors.Card)
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = StudioColors.Accent, modifier = Modifier.size(18.dp))
        Text(label, color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun TopIconAction(
    icon: ImageVector,
    desc: String,
    enabled: Boolean,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) StudioColors.Accent else StudioColors.Card)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = when {
                active -> Color.White
                enabled -> StudioColors.TextPrimary
                else -> StudioColors.TextMuted.copy(alpha = 0.4f)
            },
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * PixelLab-style Icon-Only Bottom Navigation Bar (ZERO text labels).
 */
@Composable
private fun PixelLabIconOnlyBottomNav(
    activeSheet: StudioSheetTab?,
    onSelectTab: (StudioSheetTab) -> Unit
) {
    Surface(
        color = StudioColors.Surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.7f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(48.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val tabs = listOf(
                    StudioSheetTab.TEMPLATES to Icons.Rounded.Dashboard,
                    StudioSheetTab.TEXT to Icons.Rounded.Title,
                    StudioSheetTab.ELEMENTS to Icons.Rounded.Category,
                    StudioSheetTab.PHOTOS to Icons.Rounded.PhotoLibrary,
                    StudioSheetTab.BACKDROP to Icons.Rounded.Wallpaper,
                    StudioSheetTab.EFFECTS to Icons.Rounded.AutoFixHigh
                )
                tabs.forEach { (tab, icon) ->
                    val active = activeSheet == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (active) StudioColors.AccentSoft else Color.Transparent)
                            .clickable { onSelectTab(tab) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (active) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 2.dp)
                                    .width(22.dp)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(StudioColors.Accent)
                            )
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.title,
                            tint = if (active) StudioColors.Accent else StudioColors.TextSecondary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }
        }
    }
}
