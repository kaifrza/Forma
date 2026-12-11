package com.formastudio.poster.ui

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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.data.PosterTemplates
import com.formastudio.poster.data.ProjectRepository
import com.formastudio.poster.data.SavedProjectMeta
import com.formastudio.poster.engine.BitmapCache
import com.formastudio.poster.model.PosterDocument
import com.formastudio.poster.model.PosterSizePreset
import com.formastudio.poster.model.TemplateSpec
import com.formastudio.poster.ui.theme.AppThemeMode
import com.formastudio.poster.ui.theme.StudioColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    repository: ProjectRepository,
    themeMode: AppThemeMode,
    refreshKey: Int,
    onChangeTheme: (AppThemeMode) -> Unit,
    onOpenDocument: (PosterDocument) -> Unit
) {
    val context = LocalContext.current
    var projects by remember { mutableStateOf(repository.listProjects()) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<SavedProjectMeta?>(null) }

    LaunchedEffect(refreshKey) {
        projects = repository.listProjects()
    }

    Scaffold(
        containerColor = StudioColors.Bg,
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
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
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
                                    text = "Poster Design Workspace",
                                    color = StudioColors.TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        // Compact System / Light / Dark Theme Segmented Selector
                        ThemeModePill(
                            mode = themeMode,
                            onSelect = onChangeTheme
                        )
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
            // Hero Create Card with quick New Blank / Custom Pixel Size CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF1D4ED8), Color(0xFF1E3A8A), Color(0xFF0F172A))
                        )
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "CREATE STUDIO POSTER",
                    color = Color(0xFFBFDBFE),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
                Text(
                    text = "Design crisp 4K posters with custom pixel dimensions.",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 23.sp
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0F172A)
                        ),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Custom Size", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            // Saved Designs Library
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "My Saved Designs (${projects.size})",
                        color = StudioColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (projects.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(StudioColors.Surface)
                            .border(1.dp, StudioColors.Border, RoundedCornerShape(16.dp))
                            .padding(horizontal = 18.dp, vertical = 22.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "No saved designs yet",
                                color = StudioColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Start a custom poster above or pick any template below. Your edits save automatically here.",
                                color = StudioColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        projects.forEach { proj ->
                            SavedDesignCard(
                                meta = proj,
                                repository = repository,
                                onOpen = {
                                    repository.loadProject(proj.id)?.let(onOpenDocument)
                                },
                                onRename = { renameTarget = proj },
                                onDuplicate = {
                                    repository.duplicateProject(proj.id)
                                    projects = repository.listProjects()
                                },
                                onDelete = {
                                    repository.deleteProject(proj.id)
                                    projects = repository.listProjects()
                                }
                            )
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

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showCreateDialog) {
        CreatePosterDialog(
            isDark = StudioColors.Bg.red < 0.5f,
            onDismiss = { showCreateDialog = false },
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
                    label = { Text("Poster Title") },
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
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val thumb = remember(meta.thumbPath, meta.updatedAt) {
        repository.loadThumbnailBitmap(meta.thumbPath)?.asImageBitmap()
    }
    val dateLabel = remember(meta.updatedAt) {
        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(meta.updatedAt))
    }

    Column(
        modifier = Modifier
            .width(154.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(StudioColors.Surface)
            .border(1.dp, StudioColors.Border, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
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
                        text = { Text("Delete", color = StudioColors.Danger) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = StudioColors.Danger) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }

        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = meta.title,
                color = StudioColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${meta.width}×${meta.height} • $dateLabel",
                color = StudioColors.TextMuted,
                fontSize = 10.sp,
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
                .height(152.dp)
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
private fun CreatePosterDialog(
    isDark: Boolean,
    onDismiss: () -> Unit,
    onCreate: (title: String, width: Int, height: Int, darkCanvas: Boolean) -> Unit
) {
    var title by remember { mutableStateOf("My Poster") }
    var widthText by remember { mutableStateOf("1080") }
    var heightText by remember { mutableStateOf("1440") }
    var darkCanvas by remember { mutableStateOf(isDark) }

    val parsedW = widthText.toIntOrNull()
    val parsedH = heightText.toIntOrNull()
    val isValid = parsedW != null && parsedH != null && parsedW in 200..4096 && parsedH in 200..4096

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.Surface,
        title = {
            Text("New Poster Canvas", color = StudioColors.TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Design Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "QUICK PRESETS",
                    color = StudioColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PosterSizePreset.entries.forEach { preset ->
                        val active = parsedW == preset.width && parsedH == preset.height
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) StudioColors.Accent else StudioColors.Card)
                                .border(1.dp, if (active) StudioColors.Accent else StudioColors.Border, RoundedCornerShape(8.dp))
                                .clickable {
                                    widthText = preset.width.toString()
                                    heightText = preset.height.toString()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${preset.label} ${preset.ratioLabel}",
                                color = if (active) Color.White else StudioColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Text(
                    text = "MANUAL SIZE (200 – 4096 PX)",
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
                                .padding(vertical = 8.dp),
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
            }
        },
        confirmButton = {
            Button(
                enabled = isValid,
                onClick = {
                    if (isValid) {
                        onCreate(title, parsedW!!, parsedH!!, darkCanvas)
                    }
                }
            ) {
                Text("Create Poster")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
