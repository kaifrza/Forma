package com.formastudio.poster.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.data.BackupManager
import com.formastudio.poster.data.ForgeProjectIO
import com.formastudio.poster.data.PosterTemplates
import com.formastudio.poster.data.ProjectRepository
import com.formastudio.poster.data.SavedProjectMeta
import com.formastudio.poster.data.formatRelativeTime
import com.formastudio.poster.engine.BitmapCache
import com.formastudio.poster.model.PosterDocument
import com.formastudio.poster.model.PosterSizePreset
import com.formastudio.poster.model.TemplateSpec
import com.formastudio.poster.ui.theme.AppThemeMode
import com.formastudio.poster.ui.theme.StudioColors
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    repository: ProjectRepository,
    backupManager: BackupManager,
    themeMode: AppThemeMode,
    refreshKey: Int,
    onChangeTheme: (AppThemeMode) -> Unit,
    onOpenDocument: (PosterDocument) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var projects by remember { mutableStateOf(repository.listProjects()) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<SavedProjectMeta?>(null) }
    var deleteTarget by remember { mutableStateOf<SavedProjectMeta?>(null) }
    var pendingExportDoc by remember { mutableStateOf<PosterDocument?>(null) }

    val openForgeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = ForgeProjectIO.importForgeFile(context, repository, backupManager, uri, null)
                if (res.success && res.document != null) {
                    projects = repository.listProjects()
                    onOpenDocument(res.document)
                } else {
                    snackbarHostState.showSnackbar(res.message)
                }
            }
        }
    }

    val saveForgeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val doc = pendingExportDoc
        pendingExportDoc = null
        if (uri != null && doc != null) {
            scope.launch {
                val res = ForgeProjectIO.exportSingleProject(context, repository, doc, uri)
                snackbarHostState.showSnackbar(res.message)
            }
        }
    }

    LaunchedEffect(refreshKey) {
        projects = repository.listProjects()
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = StudioColors.Accent,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.navigationBarsPadding()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New Design", modifier = Modifier.size(26.dp))
                }
            },
            topBar = {
                Surface(color = StudioColors.Surface, modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(StudioColors.Accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("F", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                                }
                                Column {
                                    Text(
                                        text = "Forma Studio",
                                        color = StudioColors.TextPrimary,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "${projects.size} ${if (projects.size == 1) "design" else "designs"}",
                                        color = StudioColors.TextMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(StudioColors.Card)
                                        .border(1.dp, StudioColors.Border, CircleShape)
                                        .clickable { openForgeLauncher.launch(arrayOf("*/*")) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = "Open .forma project",
                                        tint = StudioColors.TextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                ThemeModePill(
                                    mode = themeMode,
                                    onSelect = onChangeTheme
                                )
                            }
                        }
                        HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.6f))
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                // Quick Action Duo: New Canvas + Open .forma
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1.15f)
                            .clip(RoundedCornerShape(15.dp))
                            .background(StudioColors.Accent)
                            .clickable { showCreateDialog = true }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(7.dp))
                        Text("New Canvas", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(15.dp))
                            .background(StudioColors.Surface)
                            .border(1.dp, StudioColors.Border, RoundedCornerShape(15.dp))
                            .clickable { openForgeLauncher.launch(arrayOf("*/*")) }
                            .padding(horizontal = 12.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = StudioColors.Accent, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open .forma", color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Saved Designs 2-Column Library
                val filteredProjects = remember(projects, searchQuery) {
                    val q = searchQuery.trim().lowercase()
                    if (q.isEmpty()) projects else projects.filter { it.title.lowercase().contains(q) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "My Designs",
                            color = StudioColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (projects.isNotEmpty()) {
                            Text(
                                text = "${filteredProjects.size} saved",
                                color = StudioColors.TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (projects.size >= 4) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search your designs...", fontSize = 13.sp) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = StudioColors.TextMuted, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = StudioColors.TextMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (projects.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(StudioColors.Surface)
                                .border(1.dp, StudioColors.Border, RoundedCornerShape(22.dp))
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(StudioColors.AccentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesomeMosaic,
                                    contentDescription = null,
                                    tint = StudioColors.Accent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = "Abhi koi design nahi",
                                color = StudioColors.TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Naya custom canvas banayein ya neeche se template chunein. Har edit auto-save hoga.",
                                color = StudioColors.TextSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { showCreateDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Design", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else if (filteredProjects.isEmpty()) {
                        Text(
                            text = "No designs matching \"$searchQuery\"",
                            color = StudioColors.TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        filteredProjects.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowItems.forEach { proj ->
                                    SavedDesignCard(
                                        meta = proj,
                                        repository = repository,
                                        modifier = Modifier.weight(1f),
                                        onOpen = {
                                            repository.loadProject(proj.id)?.let(onOpenDocument)
                                        },
                                        onRename = { renameTarget = proj },
                                        onDuplicate = {
                                            repository.duplicateProject(proj.id)
                                            projects = repository.listProjects()
                                            scope.launch { snackbarHostState.showSnackbar("Duplicated \"${proj.title}\"") }
                                        },
                                        onExportForge = {
                                            val doc = repository.loadProject(proj.id)
                                            if (doc != null) {
                                                pendingExportDoc = doc
                                                saveForgeLauncher.launch(ForgeProjectIO.suggestedFileName(doc))
                                            }
                                        },
                                        onDelete = { deleteTarget = proj }
                                    )
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Studio Templates Grid
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Start from Templates",
                        color = StudioColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )

                    PosterTemplates.templates.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { tpl ->
                                HomeTemplateCard(
                                    spec = tpl,
                                    context = context,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val doc = repository.createFromTemplate(tpl)
                                        onOpenDocument(doc)
                                    }
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(72.dp))
            }
        }

        DraggableStudioSheet(
            visible = showCreateDialog,
            title = "New Design Canvas",
            onDismiss = { showCreateDialog = false },
            modifier = Modifier.statusBarsPadding(),
            minHeight = 360.dp,
            maxHeight = 560.dp,
            expandedTopPadding = 56.dp,
            showDimScrim = true
        ) {
            CreatePosterSheetContent(
                isDark = StudioColors.Bg.red < 0.5f,
                onCreate = { title, width, height, darkCanvas ->
                    showCreateDialog = false
                    val doc = repository.createBlankProject(title, width, height, darkCanvas)
                    onOpenDocument(doc)
                }
            )
        }

        renameTarget?.let { target ->
            var textVal by remember(target.id) { mutableStateOf(target.title) }
            AlertDialog(
                onDismissRequest = { renameTarget = null },
                containerColor = StudioColors.Surface,
                title = { Text("Rename Design", color = StudioColors.TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = textVal,
                        onValueChange = { textVal = it },
                        singleLine = true,
                        label = { Text("Design Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            repository.renameProject(target.id, textVal)
                            projects = repository.listProjects()
                            renameTarget = null
                        }
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { renameTarget = null }) {
                        Text("Cancel")
                    }
                }
            )
        }

        deleteTarget?.let { target ->
            AlertDialog(
                onDismissRequest = { deleteTarget = null },
                containerColor = StudioColors.Surface,
                title = { Text("Delete Design?", color = StudioColors.TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        text = "\"${target.title}\" will be permanently removed from My Designs.",
                        color = StudioColors.TextSecondary,
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Danger),
                        onClick = {
                            repository.deleteProject(target.id)
                            projects = repository.listProjects()
                            deleteTarget = null
                            scope.launch { snackbarHostState.showSnackbar("Deleted \"${target.title}\"") }
                        }
                    ) {
                        Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTarget = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
private fun ThemeModePill(
    mode: AppThemeMode,
    onSelect: (AppThemeMode) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(StudioColors.Card)
            .border(1.dp, StudioColors.Border, RoundedCornerShape(99.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val options = listOf(
            AppThemeMode.SYSTEM to Icons.Rounded.BrightnessAuto,
            AppThemeMode.LIGHT to Icons.Rounded.LightMode,
            AppThemeMode.DARK to Icons.Rounded.DarkMode
        )
        options.forEach { (m, icon) ->
            val active = mode == m
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (active) StudioColors.Accent else Color.Transparent)
                    .clickable { onSelect(m) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = m.label,
                    tint = if (active) Color.White else StudioColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SavedDesignCard(
    meta: SavedProjectMeta,
    repository: ProjectRepository,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onExportForge: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val thumb = remember(meta.thumbPath, meta.updatedAt) {
        repository.loadThumbnailBitmap(meta.thumbPath)?.asImageBitmap()
    }
    val timeAgo = remember(meta.updatedAt) { formatRelativeTime(meta.updatedAt) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(StudioColors.Surface)
            .border(1.dp, StudioColors.Border, RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .background(StudioColors.Card),
            contentAlignment = Alignment.Center
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb,
                    contentDescription = meta.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Dashboard,
                    contentDescription = null,
                    tint = StudioColors.TextMuted,
                    modifier = Modifier.size(32.dp)
                )
            }

            // Size badge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC0D0E12))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "${meta.width}×${meta.height}",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xBB0D0E12))
                        .clickable { menuExpanded = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Options",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Open") },
                        leadingIcon = { Icon(Icons.Rounded.OpenInNew, null) },
                        onClick = { menuExpanded = false; onOpen() }
                    )
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                        onClick = { menuExpanded = false; onDuplicate() }
                    )
                    DropdownMenuItem(
                        text = { Text("Save .forma") },
                        leadingIcon = { Icon(Icons.Rounded.SaveAs, null) },
                        onClick = { menuExpanded = false; onExportForge() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = StudioColors.Danger) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = StudioColors.Danger) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }

        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = meta.title,
                color = StudioColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$timeAgo · ${meta.layerCount} ${if (meta.layerCount == 1) "layer" else "layers"}",
                color = StudioColors.TextMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeTemplateCard(
    spec: TemplateSpec,
    context: android.content.Context,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val thumb = remember(spec.previewResName) {
        BitmapCache.getDrawableBitmap(context, spec.previewResName, 420)?.asImageBitmap()
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(StudioColors.Surface)
            .border(1.dp, StudioColors.Border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .background(Color(0xFF0E1322))
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb,
                    contentDescription = spec.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0A0C12)))
                        )
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(Color(0xFF0B1120), Color(0xFF1D4ED8))))
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = (-14).dp, y = 14.dp)
                            .clip(CircleShape)
                            .background(Color(spec.accentColor))
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .align(Alignment.CenterStart)
                            .offset(x = 16.dp, y = (-6).dp)
                            .border(3.dp, Color(0xFFF59E0B), CircleShape)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = spec.category.uppercase(),
                    color = Color(spec.accentColor),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = spec.title,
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

@Composable
fun CreatePosterSheetContent(
    isDark: Boolean,
    onCreate: (title: String, width: Int, height: Int, darkCanvas: Boolean) -> Unit
) {
    var title by remember { mutableStateOf("My Design") }
    var widthText by remember { mutableStateOf("1080") }
    var heightText by remember { mutableStateOf("1080") }
    var darkCanvas by remember { mutableStateOf(isDark) }

    val parsedW = widthText.toIntOrNull()
    val parsedH = heightText.toIntOrNull()
    val isValid = parsedW != null && parsedH != null && parsedW in 64..4000 && parsedH in 64..4000

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Design Name (Optional)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "PRESET SIZES",
            color = StudioColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        PosterSizePreset.entries.chunked(3).forEach { rowPresets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowPresets.forEach { preset ->
                    val active = parsedW == preset.width && parsedH == preset.height
                    val aspect = (preset.width.toFloat() / preset.height.toFloat()).coerceIn(0.45f, 2.4f)
                    val boxW = if (aspect >= 1f) 32.dp else (32f * aspect).dp
                    val boxH = if (aspect >= 1f) (32f / aspect).dp else 32.dp
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) StudioColors.AccentSoft else StudioColors.Card)
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) StudioColors.Accent else StudioColors.Border,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                widthText = preset.width.toString()
                                heightText = preset.height.toString()
                            }
                            .padding(vertical = 9.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier.height(34.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = boxW, height = boxH)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) StudioColors.Accent else StudioColors.CardElevated)
                                    .border(
                                        1.dp,
                                        if (active) StudioColors.Accent else StudioColors.TextMuted.copy(alpha = 0.5f),
                                        RoundedCornerShape(4.dp)
                                    )
                            )
                        }
                        Text(
                            text = preset.label,
                            color = if (active) StudioColors.Accent else StudioColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "${preset.width}×${preset.height}",
                            color = StudioColors.TextMuted,
                            fontSize = 9.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Text(
            text = "CUSTOM PIXELS (64 – 4000 PX)",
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
                value = widthText,
                onValueChange = { s -> widthText = s.filter { it.isDigit() }.take(4) },
                label = { Text("Width px") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    val tmp = widthText
                    widthText = heightText
                    heightText = tmp
                }
            ) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap Width & Height", tint = StudioColors.Accent)
            }
            OutlinedTextField(
                value = heightText,
                onValueChange = { s -> heightText = s.filter { it.isDigit() }.take(4) },
                label = { Text("Height px") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(true to "Dark Canvas", false to "Light Canvas").forEach { (darkOpt, label) ->
                val active = darkCanvas == darkOpt
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) StudioColors.AccentSoft else StudioColors.Card)
                        .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(10.dp))
                        .clickable { darkCanvas = darkOpt }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) StudioColors.Accent else StudioColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Button(
            enabled = isValid,
            onClick = {
                if (isValid) {
                    onCreate(title, parsedW!!, parsedH!!, darkCanvas)
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("Create Design (${widthText.ifBlank { "0" }} × ${heightText.ifBlank { "0" }} px)", fontWeight = FontWeight.Bold)
        }
    }
}
