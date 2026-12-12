package com.formastudio.poster.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.formastudio.poster.data.BackupEntry
import com.formastudio.poster.data.BackupKind
import com.formastudio.poster.data.BackupManager
import com.formastudio.poster.data.ForgeProjectIO
import com.formastudio.poster.engine.PosterExporter
import com.formastudio.poster.engine.SvgLibrary
import com.formastudio.poster.model.*
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.AppThemeMode
import com.formastudio.poster.ui.theme.StudioColors
import com.formastudio.poster.ui.theme.resolveDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ForgeExportMode {
    SINGLE_CURRENT,
    SINGLE_BACKUP_ENTRY,
    ALL_BACKUPS_BUNDLE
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
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = resolveDarkTheme(themeMode)

    var activeSheet by remember { mutableStateOf<StudioSheetTab?>(null) }
    var activeObjectTool by remember { mutableStateOf<ObjectTool?>(null) }
    var svgFolderPath by remember { mutableStateOf(SvgLibrary.ROOT_DIR) }
    var exportOptions by remember { mutableStateOf(ExportOptions()) }
    var isExporting by remember { mutableStateOf(false) }
    var pickingForBackdrop by remember { mutableStateOf(false) }
    var pickingBoxTexture by remember { mutableStateOf(false) }

    // Project Menu dialogs & .forge export pending target
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf("") }
    var showNewDesignSheet by remember { mutableStateOf(false) }
    var pendingForgeMode by remember { mutableStateOf(ForgeExportMode.SINGLE_CURRENT) }
    var pendingBackupEntry by remember { mutableStateOf<BackupEntry?>(null) }

    // Debounced ~1.2s autosave whenever documentVersion increments (F-61)
    LaunchedEffect(state.documentVersion) {
        if (state.documentVersion > 0) {
            delay(1200L)
            withContext(Dispatchers.IO) {
                state.persistNow(updateThumbnail = false)
            }
        }
    }

    // 90s Auto-Backup Loop when document has unsaved backup changes (F-63)
    LaunchedEffect(state.document.id) {
        while (isActive) {
            delay(90_000L)
            if (state.hasChangesSinceLastBackup()) {
                val snapDoc = state.document
                withContext(Dispatchers.IO) {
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
                val docSnap = state.document
                val dirtyForBackup = state.hasChangesSinceLastBackup()
                scope.launch(Dispatchers.IO) {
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
        val docSnap = state.document
        val dirtyForBackup = state.hasChangesSinceLastBackup()
        state.persistWithThumbnail()
        if (dirtyForBackup) {
            scope.launch(Dispatchers.IO) {
                backupManager.createBackup(docSnap, BackupKind.AUTO)
            }
            state.markBackedUp()
        }
        onBackToHome()
    }

    BackHandler {
        when {
            showNewDesignSheet -> showNewDesignSheet = false
            showRenameDialog -> showRenameDialog = false
            activeSheet == StudioSheetTab.ELEMENTS && svgFolderPath != SvgLibrary.ROOT_DIR -> {
                svgFolderPath = svgFolderPath.substringBeforeLast('/', SvgLibrary.ROOT_DIR)
            }
            activeObjectTool != null -> activeObjectTool = null
            activeSheet != null -> activeSheet = null
            state.selectedLayerId != null -> state.selectLayer(null)
            else -> handleExitToHome()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            if (pickingForBackdrop) {
                state.updateBackground {
                    it.copy(
                        type = BackgroundType.IMAGE,
                        customImageUri = uri.toString(),
                        imageResName = null
                    )
                }
            } else {
                state.addCustomPhoto(uri.toString())
            }
            activeSheet = null
        }
    }

    val texturePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val selected = state.selectedLayer
            if (selected is TextLayer) {
                if (pickingBoxTexture) {
                    val curBox = selected.resolvedBoxFill()
                    state.updateLayer(selected.id) { layer ->
                        if (layer is TextLayer) {
                            layer.copy(
                                boxEnabled = true,
                                boxFill = curBox.copy(
                                    mode = FillMode.TEXTURE,
                                    textureUri = uri.toString(),
                                    textureResName = null
                                )
                            )
                        } else layer
                    }
                } else {
                    val curFill = selected.resolvedFill()
                    state.updateLayer(selected.id) { layer ->
                        if (layer is TextLayer) {
                            layer.copy(
                                fillSpec = curFill.copy(
                                    mode = FillMode.TEXTURE,
                                    textureUri = uri.toString(),
                                    textureResName = null
                                )
                            )
                        } else layer
                    }
                }
            }
        }
    }

    val svgPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val xml = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            val parsed = SvgLibrary.getSvgFromXml(xml)
            if (xml != null && parsed != null) {
                val ratio = SvgLibrary.aspectRatioOf(parsed)
                val cleanName = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.ifBlank { "Custom SVG" } ?: "Custom SVG"
                state.addCustomSvg(xml, cleanName, ratio)
                activeSheet = null
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar("Could not read SVG file. Please select a valid .svg file.")
                }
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
                snackbarHostState.showSnackbar(res.message)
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
                snackbarHostState.showSnackbar(res.message)
            }
        }
    }

    // Keep object tool state synchronized when selection changes
    LaunchedEffect(state.selectedLayerId) {
        if (state.selectedLayerId == null) {
            activeObjectTool = null
        } else {
            if (activeSheet != StudioSheetTab.LAYERS) {
                activeSheet = null
            }
            val layer = state.selectedLayer
            if (layer != null && activeObjectTool != null && activeObjectTool !in toolsForLayer(layer)) {
                activeObjectTool = null
            }
        }
    }

    Scaffold(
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
                layersActive = activeSheet == StudioSheetTab.LAYERS,
                projectMenuActive = activeSheet == StudioSheetTab.PROJECT_MENU || activeSheet == StudioSheetTab.BACKUPS,
                themeMode = themeMode,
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
                onLayers = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeObjectTool = null
                    activeSheet = if (activeSheet == StudioSheetTab.LAYERS) null else StudioSheetTab.LAYERS
                },
                onCycleTheme = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val next = when (themeMode) {
                        AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
                        AppThemeMode.LIGHT -> AppThemeMode.DARK
                        AppThemeMode.DARK -> AppThemeMode.SYSTEM
                    }
                    onChangeTheme(next)
                },
                onProjectMenu = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeObjectTool = null
                    activeSheet = if (activeSheet == StudioSheetTab.PROJECT_MENU) null else StudioSheetTab.PROJECT_MENU
                },
                onExport = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    activeObjectTool = null
                    activeSheet = StudioSheetTab.EXPORT
                }
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 1. PixelLab / CorelDRAW Horizontal Object Tool Row whenever ANY object is selected
                val selected = state.selectedLayer
                if (selected != null && activeSheet != StudioSheetTab.EXPORT) {
                    SelectedObjectHorizontalToolBar(
                        layer = selected,
                        activeTool = activeObjectTool,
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
                                else -> Unit
                            }
                        },
                        onDeselect = {
                            activeObjectTool = null
                            state.selectLayer(null)
                        }
                    )
                }

                // 2. PixelLab-Style Icon-Only Bottom Navigation Bar (NO text labels)
                PixelLabIconOnlyBottomNav(
                    activeSheet = activeSheet,
                    onSelectTab = { tab ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeObjectTool = null
                        activeSheet = if (activeSheet == tab) null else tab
                    }
                )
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
                onDoubleTapTextLayer = {
                    activeSheet = null
                    activeObjectTool = ObjectTool.EDIT_TEXT
                }
            )

            // Draggable Swipe-Down-to-Close Sheet for Main Studio Tabs & Header Modals
            val sheetTab = activeSheet
            DraggableStudioSheet(
                visible = sheetTab != null,
                title = sheetTab?.title ?: "",
                onDismiss = { activeSheet = null },
                minHeight = 200.dp,
                maxHeight = when (sheetTab) {
                    StudioSheetTab.ELEMENTS, StudioSheetTab.EXPORT, StudioSheetTab.BACKUPS -> 460.dp
                    else -> 415.dp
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
                    StudioSheetTab.LAYERS -> LayersSheetContent(
                        state = state,
                        onEditSelected = {
                            activeSheet = null
                            activeObjectTool = null
                        }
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
                                snackbarHostState.showSnackbar("Manual backup created")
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
                            scope.launch { snackbarHostState.showSnackbar(msg) }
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
                                snackbarHostState.showSnackbar(result.message)
                            }
                        },
                        onShare = {
                            scope.launch {
                                isExporting = true
                                val result = PosterExporter.sharePoster(context, state.document, exportOptions)
                                isExporting = false
                                if (!result.success) {
                                    snackbarHostState.showSnackbar(result.message)
                                }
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
                visible = selectedLayer != null && currentTool != null && activeSheet == null,
                title = currentTool?.label ?: "",
                onDismiss = { activeObjectTool = null },
                minHeight = 150.dp,
                maxHeight = 330.dp
            ) {
                if (selectedLayer != null && currentTool != null) {
                    ObjectToolControlContent(
                        tool = currentTool,
                        layer = selectedLayer,
                        state = state,
                        onPickTextTexture = {
                            pickingBoxTexture = false
                            texturePickerLauncher.launch("image/*")
                        },
                        onPickBoxTexture = {
                            pickingBoxTexture = true
                            texturePickerLauncher.launch("image/*")
                        }
                    )
                }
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
                                scope.launch { snackbarHostState.showSnackbar("Renamed to \"${state.document.title}\"") }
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
}

@Composable
private fun StudioTopAppBar(
    canUndo: Boolean,
    canRedo: Boolean,
    layersActive: Boolean,
    projectMenuActive: Boolean,
    themeMode: AppThemeMode,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onLayers: () -> Unit,
    onCycleTheme: () -> Unit,
    onProjectMenu: () -> Unit,
    onExport: () -> Unit
) {
    val themeIcon = when (themeMode) {
        AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
        AppThemeMode.LIGHT -> Icons.Rounded.LightMode
        AppThemeMode.DARK -> Icons.Rounded.DarkMode
    }
    Surface(
        color = StudioColors.Surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(52.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TopIconAction(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    desc = "Home",
                    enabled = true,
                    active = false,
                    onClick = onBack
                )

                TopIconAction(Icons.Rounded.Undo, "Undo", enabled = canUndo, active = false, onClick = onUndo)
                TopIconAction(Icons.Rounded.Redo, "Redo", enabled = canRedo, active = false, onClick = onRedo)

                Spacer(modifier = Modifier.weight(1f))

                TopIconAction(Icons.Rounded.Layers, "Layers", enabled = true, active = layersActive, onClick = onLayers)
                TopIconAction(themeIcon, "Theme (${themeMode.label})", enabled = true, active = false, onClick = onCycleTheme)
                TopIconAction(Icons.Rounded.MoreVert, "Project Menu", enabled = true, active = projectMenuActive, onClick = onProjectMenu)

                Button(
                    onClick = onExport,
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.7f))
        }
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
                    .height(54.dp)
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
                            .padding(vertical = 7.dp, horizontal = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) StudioColors.AccentSoft else Color.Transparent)
                            .clickable { onSelectTab(tab) },
                        contentAlignment = Alignment.Center
                    ) {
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
