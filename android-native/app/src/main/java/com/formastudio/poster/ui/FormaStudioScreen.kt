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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.engine.PosterExporter
import com.formastudio.poster.engine.SvgLibrary
import com.formastudio.poster.model.BackgroundType
import com.formastudio.poster.model.ExportOptions
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.StudioColors
import kotlinx.coroutines.launch

@Composable
fun FormaStudioScreen(
    state: PosterStudioState,
    onBackToHome: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeSheet by remember { mutableStateOf<StudioSheetTab?>(null) }
    var activeObjectTool by remember { mutableStateOf<ObjectTool?>(null) }
    var svgFolderPath by remember { mutableStateOf(SvgLibrary.ROOT_DIR) }
    var exportOptions by remember { mutableStateOf(ExportOptions()) }
    var isExporting by remember { mutableStateOf(false) }
    var pickingForBackdrop by remember { mutableStateOf(false) }

    fun handleExitToHome() {
        state.persistWithThumbnail()
        onBackToHome()
    }

    BackHandler {
        when {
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

    // Keep object tool state synchronized when selection changes
    LaunchedEffect(state.selectedLayerId) {
        if (state.selectedLayerId == null) {
            activeObjectTool = null
        } else {
            // When user taps an object on canvas, close any main sheet so horizontal tool row is front & center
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
                sizeActive = activeSheet == StudioSheetTab.CANVAS_SIZE,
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
                onCanvasSize = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeObjectTool = null
                    activeSheet = if (activeSheet == StudioSheetTab.CANVAS_SIZE) null else StudioSheetTab.CANVAS_SIZE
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
                modifier = Modifier.fillMaxSize()
            )

            // Draggable Swipe-Down-to-Close Sheet for Main Studio Tabs & Header Modals
            val sheetTab = activeSheet
            DraggableStudioSheet(
                visible = sheetTab != null,
                title = sheetTab?.title ?: "",
                onDismiss = { activeSheet = null },
                minHeight = 200.dp,
                maxHeight = if (sheetTab == StudioSheetTab.ELEMENTS || sheetTab == StudioSheetTab.EXPORT) 450.dp else 410.dp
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
                minHeight = 140.dp,
                maxHeight = 290.dp
            ) {
                if (selectedLayer != null && currentTool != null) {
                    ObjectToolControlContent(
                        tool = currentTool,
                        layer = selectedLayer,
                        state = state
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioTopAppBar(
    canUndo: Boolean,
    canRedo: Boolean,
    layersActive: Boolean,
    sizeActive: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onLayers: () -> Unit,
    onCanvasSize: () -> Unit,
    onExport: () -> Unit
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
                    .height(52.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                TopIconAction(Icons.Rounded.AspectRatio, "Canvas Size", enabled = true, active = sizeActive, onClick = onCanvasSize)

                Button(
                    onClick = onExport,
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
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
            .size(38.dp)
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
            modifier = Modifier.size(19.dp)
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
