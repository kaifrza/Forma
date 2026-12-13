package com.formastudio.poster.data

import com.formastudio.poster.model.PosterDocument
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class BackupKind(val label: String) {
    AUTO("Auto"),
    MANUAL("Manual"),
    BEFORE_CHANGE("Before change")
}

data class BackupEntry(
    val id: String,
    val projectId: String,
    val kind: BackupKind,
    val createdAt: Long,
    val layerCount: Int,
    val sizeBytes: Long,
    val thumbPath: String?,
    val filePath: String
)

class BackupManager(private val repository: ProjectRepository) {

    private val backupsRoot: File
        get() = File(repository.appContext.filesDir, "forma_backups").apply { if (!exists()) mkdirs() }

    private fun projectBackupDir(projectId: String): File {
        val safe = projectId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(backupsRoot, safe).apply { if (!exists()) mkdirs() }
    }

    fun createBackup(doc: PosterDocument, kind: BackupKind): BackupEntry? {
        return runCatching {
            val safeDoc = runCatching { repository.ensurePersistedAssets(doc) }.getOrDefault(doc)
            val dir = projectBackupDir(safeDoc.id)
            val now = System.currentTimeMillis()
            val id = "bk_${now}_${UUID.randomUUID().toString().take(6)}"
            val jsonFile = File(dir, "$id.json")
            val thumbFile = File(dir, "$id.jpg")

            val wrapper = JSONObject().apply {
                put("backupId", id)
                put("projectId", safeDoc.id)
                put("kind", kind.name)
                put("createdAt", now)
                put("layerCount", safeDoc.layers.size)
                put("document", repository.serializeDocument(safeDoc))
            }
            val payload = wrapper.toString()
            jsonFile.writeText(payload)
            repository.renderThumbnailToFile(safeDoc, thumbFile)

            rotateBackups(safeDoc.id)

            BackupEntry(
                id = id,
                projectId = doc.id,
                kind = kind,
                createdAt = now,
                layerCount = doc.layers.size,
                sizeBytes = jsonFile.length(),
                thumbPath = if (thumbFile.exists()) thumbFile.absolutePath else null,
                filePath = jsonFile.absolutePath
            )
        }.getOrNull()
    }

    fun listBackups(projectId: String): List<BackupEntry> {
        val dir = projectBackupDir(projectId)
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") } ?: return emptyList()
        return files.mapNotNull { file ->
            runCatching {
                val obj = JSONObject(file.readText())
                val id = obj.optString("backupId", file.nameWithoutExtension)
                val kind = runCatching { BackupKind.valueOf(obj.optString("kind", BackupKind.AUTO.name)) }
                    .getOrDefault(BackupKind.AUTO)
                val thumbFile = File(dir, "$id.jpg")
                BackupEntry(
                    id = id,
                    projectId = obj.optString("projectId", projectId),
                    kind = kind,
                    createdAt = obj.optLong("createdAt", file.lastModified()),
                    layerCount = obj.optInt("layerCount", 0),
                    sizeBytes = file.length(),
                    thumbPath = if (thumbFile.exists()) thumbFile.absolutePath else null,
                    filePath = file.absolutePath
                )
            }.getOrNull()
        }.sortedByDescending { it.createdAt }
    }

    fun loadBackupDocument(entry: BackupEntry): PosterDocument? {
        return runCatching {
            val obj = JSONObject(File(entry.filePath).readText())
            repository.deserializeDocument(obj.getJSONObject("document"))
        }.getOrNull()
    }

    fun restoreBackup(entry: BackupEntry, currentDoc: PosterDocument?): PosterDocument? {
        if (currentDoc != null) {
            createBackup(currentDoc, BackupKind.BEFORE_CHANGE)
        }
        val restored = loadBackupDocument(entry) ?: return null
        repository.saveProject(restored, updateThumbnail = true)
        return restored
    }

    fun deleteBackup(entry: BackupEntry) {
        runCatching {
            File(entry.filePath).delete()
            entry.thumbPath?.let { File(it).delete() }
        }
    }

    fun importBackupSnapshot(doc: PosterDocument, kind: BackupKind, createdAt: Long) {
        runCatching {
            val dir = projectBackupDir(doc.id)
            val id = "bk_${createdAt}_${UUID.randomUUID().toString().take(6)}"
            val jsonFile = File(dir, "$id.json")
            val thumbFile = File(dir, "$id.jpg")
            val wrapper = JSONObject().apply {
                put("backupId", id)
                put("projectId", doc.id)
                put("kind", kind.name)
                put("createdAt", createdAt)
                put("layerCount", doc.layers.size)
                put("document", repository.serializeDocument(doc))
            }
            jsonFile.writeText(wrapper.toString())
            repository.renderThumbnailToFile(doc, thumbFile)
            rotateBackups(doc.id)
        }
    }

    private fun rotateBackups(projectId: String) {
        val all = listBackups(projectId)
        val autos = all.filter { it.kind == BackupKind.AUTO }
        if (autos.size > 12) {
            autos.drop(12).forEach { deleteBackup(it) }
        }
        val manuals = all.filter { it.kind == BackupKind.MANUAL }
        if (manuals.size > 30) {
            manuals.drop(30).forEach { deleteBackup(it) }
        }
        val safety = all.filter { it.kind == BackupKind.BEFORE_CHANGE }
        if (safety.size > 10) {
            safety.drop(10).forEach { deleteBackup(it) }
        }
    }
}
