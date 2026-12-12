package com.formastudio.poster.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formastudio.poster.data.BackupEntry
import com.formastudio.poster.data.BackupKind
import com.formastudio.poster.data.BackupManager
import com.formastudio.poster.data.ProjectRepository
import com.formastudio.poster.data.formatRelativeTime
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.theme.StudioColors
import java.util.Locale

@Composable
fun ProjectMenuSheetContent(
    state: PosterStudioState,
    onNewDesign: () -> Unit,
    onMyDesigns: () -> Unit,
    onRenameDesign: () -> Unit,
    onCanvasSize: () -> Unit,
    onSaveForgeFile: () -> Unit,
    onOpenForgeFile: () -> Unit,
    onOpenBackups: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        // Active project summary badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(StudioColors.Card)
                .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.document.title,
                    color = StudioColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${state.document.width}×${state.document.height} px · ${state.document.layers.size} layers",
                    color = StudioColors.TextMuted,
                    fontSize = 11.sp
                )
            }
            TextButton(onClick = onRenameDesign) {
                Text("Rename", fontWeight = FontWeight.Bold)
            }
        }

        ProjectMenuRow(Icons.Rounded.AddBox, "New Design", "Create a fresh custom canvas", onNewDesign)
        ProjectMenuRow(Icons.Rounded.GridView, "My Designs", "Save & return to your home gallery", onMyDesigns)
        ProjectMenuRow(Icons.Rounded.AspectRatio, "Canvas Size", "Presets or custom 64–4000 px", onCanvasSize)
        ProjectMenuRow(Icons.Rounded.SaveAs, "Save Project File (.forma)", "Export editable project with assets", onSaveForgeFile)
        ProjectMenuRow(Icons.Rounded.FolderOpen, "Open Project (.forma)", "Import a saved .forma file", onOpenForgeFile)
        ProjectMenuRow(Icons.Rounded.History, "Backups & Restore", "Auto/manual snapshots & restore points", onOpenBackups)

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun ProjectMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioColors.Card)
            .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(StudioColors.AccentSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = StudioColors.Accent, modifier = Modifier.size(19.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = StudioColors.TextMuted, fontSize = 11.sp)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = StudioColors.TextMuted, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun BackupsSheetContent(
    state: PosterStudioState,
    repository: ProjectRepository,
    backupManager: BackupManager,
    onBackupNow: () -> Unit,
    onExportSingleForge: () -> Unit,
    onRestoreFromFile: () -> Unit,
    onExportAllBackups: () -> Unit,
    onExportEntryAsForge: (BackupEntry) -> Unit,
    onRestoredDocument: (String) -> Unit
) {
    var refreshTick by remember { mutableIntStateOf(0) }
    var restoreTarget by remember { mutableStateOf<BackupEntry?>(null) }

    val entries = remember(state.document.id, refreshTick, state.lastBackupVersion) {
        backupManager.listBackups(state.document.id)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    onBackupNow()
                    refreshTick++
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
            ) {
                Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Backup Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onRestoreFromFile,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
            ) {
                Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Restore File", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onExportSingleForge,
                shape = RoundedCornerShape(11.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Text("Backup (.forma)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            OutlinedButton(
                onClick = onExportAllBackups,
                shape = RoundedCornerShape(11.dp),
                modifier = Modifier
                    .weight(1.25f)
                    .height(38.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Text("Backup ALL Points", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }

        Text(
            text = "RESTORE POINTS (${entries.size}) · Auto ~90s (max 12) + Manual (max 30)",
            color = StudioColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.Card)
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No restore points yet. Tap \"Backup Now\" or keep designing — auto backups run every 90s.",
                    color = StudioColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        } else {
            entries.forEach { entry ->
                val thumb = remember(entry.thumbPath) {
                    repository.loadThumbnailBitmap(entry.thumbPath)?.asImageBitmap()
                }
                val kbText = String.format(Locale.US, "%.1f KB", entry.sizeBytes / 1024.0)
                val badgeColor = when (entry.kind) {
                    BackupKind.MANUAL -> StudioColors.Accent
                    BackupKind.BEFORE_CHANGE -> StudioColors.Gold
                    BackupKind.AUTO -> StudioColors.Success
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioColors.Card)
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioColors.CardElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumb != null) {
                            Image(
                                bitmap = thumb,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = StudioColors.TextMuted, modifier = Modifier.size(20.dp))
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(badgeColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(entry.kind.label, color = badgeColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = formatRelativeTime(entry.createdAt),
                                color = StudioColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "${entry.layerCount} layers · $kbText",
                            color = StudioColors.TextMuted,
                            fontSize = 10.sp
                        )
                    }

                    Text(
                        text = "Restore",
                        color = StudioColors.Accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioColors.AccentSoft)
                            .clickable { restoreTarget = entry }
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                    )

                    IconButton(
                        onClick = { onExportEntryAsForge(entry) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Save .forma", tint = StudioColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }

                    IconButton(
                        onClick = {
                            backupManager.deleteBackup(entry)
                            refreshTick++
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete backup", tint = StudioColors.Danger, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }

    restoreTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { restoreTarget = null },
            containerColor = StudioColors.Surface,
            title = { Text("Restore Backup?", color = StudioColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "A safety \"Before change\" backup of your current work will be saved automatically before restoring.",
                    color = StudioColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val restored = backupManager.restoreBackup(entry, state.document)
                        restoreTarget = null
                        if (restored != null) {
                            state.replaceDocumentFromRestore(restored)
                            refreshTick++
                            onRestoredDocument("Restored ${entry.kind.label} backup (${formatRelativeTime(entry.createdAt)})")
                        }
                    }
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { restoreTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
