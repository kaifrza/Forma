package com.formastudio.poster.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.engine.PosterExporter
import com.formastudio.poster.model.BackgroundType
import com.formastudio.poster.model.ExportOptions
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.StudioColors
import kotlinx.coroutines.launch

@Composable
fun FormaStudioScreen(state: PosterStudioState) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeSheet by remember { mutableStateOf<StudioSheetTab?>(null) }
    var exportOptions by remember { mutableStateOf(ExportOptions()) }
    var isExporting by remember { mutableStateOf(false) }
    var pickingForBackdrop by remember { mutableStateOf(false) }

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

    // Close inspector sheet automatically if selection is cleared
    LaunchedEffect(state.selectedLayerId) {
        if (state.selectedLayerId == null && activeSheet == StudioSheetTab.INSPECTOR) {
            activeSheet = null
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
                title = state.document.title,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                onUndo = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    state.undo()
                },
                onRedo = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    state.redo()
                },
                onCanvasSize = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeSheet = if (activeSheet == StudioSheetTab.CANVAS_SIZE) null else StudioSheetTab.CANVAS_SIZE
                },
                onExport = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    activeSheet = StudioSheetTab.EXPORT
                }
            )
        },
        bottomBar = {
            val selected = state.selectedLayer
            if (selected != null && activeSheet != StudioSheetTab.EXPORT) {
                ContextualLayerDock(
                    layerName = selected.name,
                    isLocked = selected.locked,
                    isEditing = activeSheet == StudioSheetTab.INSPECTOR,
                    onEdit = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeSheet = if (activeSheet == StudioSheetTab.INSPECTOR) null else StudioSheetTab.INSPECTOR
                    },
                    onDuplicate = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        state.duplicateSelected()
                    },
                    onFront = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        state.moveLayerOrder(selected.id, +1)
                    },
                    onBack = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        state.moveLayerOrder(selected.id, -1)
                    },
                    onLock = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        state.toggleLock(selected.id)
                    },
                    onDelete = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        state.deleteLayer(selected.id)
                    },
                    onDone = {
                        state.selectLayer(null)
                        activeSheet = null
                    }
                )
            } else {
                PrimaryStudioDock(
                    activeSheet = activeSheet,
                    onSelectTab = { tab ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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

            // Smooth spring-animated half-height bottom sheet keeping live poster visible above
            AnimatedVisibility(
                visible = activeSheet != null,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
                ) + fadeIn(),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 480f)
                ) + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                val sheet = activeSheet ?: return@AnimatedVisibility
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 210.dp, max = 380.dp)
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(StudioColors.Surface)
                        .border(
                            width = 1.dp,
                            color = StudioColors.Border,
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                        )
                ) {
                    // Sheet Handle & Title Header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(StudioColors.Border)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (sheet == StudioSheetTab.INSPECTOR) {
                                state.selectedLayer?.name ?: sheet.title
                            } else {
                                sheet.title
                            },
                            color = StudioColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(StudioColors.Card)
                                .clickable { activeSheet = null },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Panel",
                                tint = StudioColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.6f))

                    when (sheet) {
                        StudioSheetTab.TEMPLATES -> TemplatesSheetContent(
                            state = state,
                            onApplied = { activeSheet = null }
                        )
                        StudioSheetTab.TEXT -> TextAddSheetContent(
                            state = state,
                            onAdded = { activeSheet = StudioSheetTab.INSPECTOR }
                        )
                        StudioSheetTab.ELEMENTS -> ElementsSheetContent(
                            state = state,
                            onAdded = { activeSheet = StudioSheetTab.INSPECTOR }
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
                        StudioSheetTab.LAYERS -> LayersSheetContent(
                            state = state,
                            onEditSelected = { activeSheet = StudioSheetTab.INSPECTOR }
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
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioTopAppBar(
    title: String,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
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
                    .height(54.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Brand Mark + Title
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioColors.Accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("F", color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp)
                    }
                    Column {
                        Text(
                            text = "Forma Studio",
                            color = StudioColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = title,
                            color = StudioColors.TextMuted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                TopIconAction(Icons.Rounded.Undo, "Undo", enabled = canUndo, onClick = onUndo)
                TopIconAction(Icons.Rounded.Redo, "Redo", enabled = canRedo, onClick = onRedo)
                TopIconAction(Icons.Rounded.AspectRatio, "Canvas Size", enabled = true, onClick = onCanvasSize)

                Button(
                    onClick = onExport,
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 0.dp),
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
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(StudioColors.Card)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = if (enabled) StudioColors.TextPrimary else StudioColors.TextMuted.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun PrimaryStudioDock(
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
                    .height(64.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val tabs = listOf(
                    Triple(StudioSheetTab.TEMPLATES, Icons.Rounded.Dashboard, "Templates"),
                    Triple(StudioSheetTab.TEXT, Icons.Rounded.Title, "Text"),
                    Triple(StudioSheetTab.ELEMENTS, Icons.Rounded.Category, "Shapes"),
                    Triple(StudioSheetTab.PHOTOS, Icons.Rounded.PhotoLibrary, "Photos"),
                    Triple(StudioSheetTab.BACKDROP, Icons.Rounded.Gradient, "Backdrop"),
                    Triple(StudioSheetTab.LAYERS, Icons.Rounded.Layers, "Layers")
                )
                tabs.forEach { (tab, icon, label) ->
                    val active = activeSheet == tab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (active) StudioColors.Accent else StudioColors.TextSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = label,
                            color = if (active) StudioColors.Accent else StudioColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextualLayerDock(
    layerName: String,
    isLocked: Boolean,
    isEditing: Boolean,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onFront: () -> Unit,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onDelete: () -> Unit,
    onDone: () -> Unit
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
                    .height(64.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ContextActionBtn(
                    icon = Icons.Rounded.Edit,
                    label = "Edit",
                    highlighted = isEditing,
                    onClick = onEdit
                )
                ContextActionBtn(Icons.Rounded.ContentCopy, "Copy", onClick = onDuplicate)
                ContextActionBtn(Icons.Rounded.ArrowUpward, "Front", onClick = onFront)
                ContextActionBtn(Icons.Rounded.ArrowDownward, "Back", onClick = onBack)
                ContextActionBtn(
                    icon = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    label = if (isLocked) "Unlock" else "Lock",
                    tint = if (isLocked) StudioColors.Gold else StudioColors.TextPrimary,
                    onClick = onLock
                )
                ContextActionBtn(
                    icon = Icons.Rounded.Delete,
                    label = "Delete",
                    tint = StudioColors.Danger,
                    onClick = onDelete
                )
                ContextActionBtn(
                    icon = Icons.Rounded.Check,
                    label = "Done",
                    tint = StudioColors.Success,
                    onClick = onDone
                )
            }
        }
    }
}

@Composable
private fun ContextActionBtn(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    tint: Color = StudioColors.TextPrimary,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlighted) StudioColors.Accent else StudioColors.Card)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlighted) Color.White else tint,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            color = if (highlighted) Color.White else StudioColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
