package com.formastudio.poster.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import com.formastudio.poster.engine.BitmapCache
import com.formastudio.poster.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

data class ForgeIOResult(
    val success: Boolean,
    val message: String,
    val document: PosterDocument? = null,
    val restoredBackupCount: Int = 0
)

object ForgeProjectIO {

    private const val FORMAT_SINGLE = "forma-project-v1"
    private const val FORMAT_BUNDLE = "forma-backup-bundle-v1"

    fun suggestedFileName(doc: PosterDocument, isBundle: Boolean = false): String {
        val slug = doc.title.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "forma-design" }
        return if (isBundle) "${slug}-all-backups.forma" else "$slug.forma"
    }

    suspend fun exportSingleProject(
        context: Context,
        repository: ProjectRepository,
        doc: PosterDocument,
        destUri: Uri
    ): ForgeIOResult = withContext(Dispatchers.IO) {
        runCatching {
            val assetsObj = JSONObject()
            collectEmbeddedAssets(context, doc, assetsObj)

            val root = JSONObject().apply {
                put("format", FORMAT_SINGLE)
                put("exportedAt", System.currentTimeMillis())
                put("document", repository.serializeDocument(doc))
                put("embeddedAssets", assetsObj)
            }

            context.contentResolver.openOutputStream(destUri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                writer.write(root.toString())
            } ?: error("Could not open file for writing")

            ForgeIOResult(true, "Saved project file (.forma)")
        }.getOrElse { err ->
            ForgeIOResult(false, err.localizedMessage ?: "Failed to save .forma file")
        }
    }

    suspend fun exportAllBackupsBundle(
        context: Context,
        repository: ProjectRepository,
        backupManager: BackupManager,
        currentDoc: PosterDocument,
        destUri: Uri
    ): ForgeIOResult = withContext(Dispatchers.IO) {
        runCatching {
            val assetsObj = JSONObject()
            collectEmbeddedAssets(context, currentDoc, assetsObj)

            val entries = backupManager.listBackups(currentDoc.id)
            val backupsArr = JSONArray()
            entries.forEach { entry ->
                val bkDoc = backupManager.loadBackupDocument(entry) ?: return@forEach
                collectEmbeddedAssets(context, bkDoc, assetsObj)
                backupsArr.put(JSONObject().apply {
                    put("kind", entry.kind.name)
                    put("createdAt", entry.createdAt)
                    put("document", repository.serializeDocument(bkDoc))
                })
            }

            val root = JSONObject().apply {
                put("format", FORMAT_BUNDLE)
                put("exportedAt", System.currentTimeMillis())
                put("document", repository.serializeDocument(currentDoc))
                put("backups", backupsArr)
                put("embeddedAssets", assetsObj)
            }

            context.contentResolver.openOutputStream(destUri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                writer.write(root.toString())
            } ?: error("Could not open bundle file for writing")

            ForgeIOResult(true, "Exported ${backupsArr.length()} restore points (.forma)")
        }.getOrElse { err ->
            ForgeIOResult(false, err.localizedMessage ?: "Failed to export backup bundle")
        }
    }

    suspend fun importForgeFile(
        context: Context,
        repository: ProjectRepository,
        backupManager: BackupManager,
        sourceUri: Uri,
        currentDocForSafety: PosterDocument?
    ): ForgeIOResult = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(sourceUri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: error("Could not read file")

            val root = JSONObject(raw)
            if (currentDocForSafety != null) {
                backupManager.createBackup(currentDocForSafety, BackupKind.BEFORE_CHANGE)
            }

            val uriMap = extractEmbeddedAssets(context, root.optJSONObject("embeddedAssets"))

            val docJson = when {
                root.has("document") -> root.getJSONObject("document")
                root.has("layers") && root.has("background") -> root
                else -> error("Invalid .forma project file")
            }

            var importedDoc = rewireAssetUris(repository.deserializeDocument(docJson), uriMap)
            if (importedDoc.id.isBlank()) {
                importedDoc = importedDoc.copy(id = "proj_${UUID.randomUUID().toString().take(8)}")
            }
            repository.saveProject(importedDoc, updateThumbnail = true)

            var restoredBackups = 0
            val backupsArr = root.optJSONArray("backups")
            if (backupsArr != null) {
                for (i in 0 until backupsArr.length()) {
                    val bObj = backupsArr.optJSONObject(i) ?: continue
                    val bDocJson = bObj.optJSONObject("document") ?: continue
                    val bDoc = rewireAssetUris(repository.deserializeDocument(bDocJson), uriMap)
                        .copy(id = importedDoc.id)
                    val kind = runCatching {
                        BackupKind.valueOf(bObj.optString("kind", BackupKind.MANUAL.name))
                    }.getOrDefault(BackupKind.MANUAL)
                    val createdAt = bObj.optLong("createdAt", System.currentTimeMillis())
                    backupManager.importBackupSnapshot(bDoc, kind, createdAt)
                    restoredBackups++
                }
            }

            val msg = if (restoredBackups > 0) {
                "Opened \"${importedDoc.title}\" + $restoredBackups restore points"
            } else {
                "Opened \"${importedDoc.title}\""
            }
            ForgeIOResult(true, msg, importedDoc, restoredBackups)
        }.getOrElse { err ->
            ForgeIOResult(false, err.localizedMessage ?: "Invalid or unreadable .forma file")
        }
    }

    private fun collectLayerUris(layers: List<PosterLayer>, uris: MutableSet<String>) {
        layers.forEach { layer ->
            when (layer) {
                is ImageLayer -> {
                    layer.customImageUri?.takeIf { it.isNotBlank() }?.let { uris.add(it) }
                    layer.originalImageUri?.takeIf { it.isNotBlank() }?.let { uris.add(it) }
                    if (layer.mergedChildren.isNotEmpty()) collectLayerUris(layer.mergedChildren, uris)
                }
                is TextLayer -> {
                    layer.fillSpec?.textureUri?.takeIf { it.isNotBlank() }?.let { uris.add(it) }
                    layer.boxFill.textureUri?.takeIf { it.isNotBlank() }?.let { uris.add(it) }
                }
                is ShapeLayer -> {
                    layer.fillSpec?.textureUri?.takeIf { it.isNotBlank() }?.let { uris.add(it) }
                }
                is GroupLayer -> collectLayerUris(layer.children, uris)
                is SvgLayer, is PaintLayer -> Unit
            }
        }
    }

    private fun collectEmbeddedAssets(context: Context, doc: PosterDocument, out: JSONObject) {
        val uris = linkedSetOf<String>()
        doc.background.customImageUri?.takeIf { it.isNotBlank() }?.let { uris.add(it) }
        collectLayerUris(doc.layers, uris)
        doc.pages.forEach { pg ->
            pg.background.customImageUri?.takeIf { it.isNotBlank() }?.let { uris.add(it) }
            collectLayerUris(pg.layers, uris)
        }
        for (uriStr in uris) {
            if (out.has(uriStr)) continue
            val bmp = BitmapCache.getUriBitmap(context, uriStr, 1440) ?: continue
            val baos = ByteArrayOutputStream()
            val hasAlpha = bmp.hasAlpha()
            if (hasAlpha) {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
            } else {
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, baos)
            }
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            out.put(uriStr, (if (hasAlpha) "png:" else "jpg:") + b64)
        }
    }

    private fun extractEmbeddedAssets(context: Context, assetsObj: JSONObject?): Map<String, String> {
        if (assetsObj == null || assetsObj.length() == 0) return emptyMap()
        val assetsDir = File(context.filesDir, "forma_assets").apply { if (!exists()) mkdirs() }
        val result = mutableMapOf<String, String>()
        val keys = assetsObj.keys()
        while (keys.hasNext()) {
            val origUri = keys.next()
            val encoded = assetsObj.optString(origUri)
            if (encoded.isBlank()) continue
            runCatching {
                val isPng = encoded.startsWith("png:")
                val payload = encoded.substringAfter(':')
                val bytes = Base64.decode(payload, Base64.DEFAULT)
                val ext = if (isPng) "png" else "jpg"
                val outFile = File(assetsDir, "asset_${Math.abs(origUri.hashCode())}_${UUID.randomUUID().toString().take(6)}.$ext")
                FileOutputStream(outFile).use { it.write(bytes) }
                result[origUri] = "file://${outFile.absolutePath}"
            }
        }
        return result
    }

    private fun rewireLayers(layers: List<PosterLayer>, map: Map<String, String>): List<PosterLayer> =
        layers.map { layer ->
            when (layer) {
                is ImageLayer -> layer.copy(
                    customImageUri = layer.customImageUri?.let { map[it] ?: it },
                    originalImageUri = layer.originalImageUri?.let { map[it] ?: it },
                    mergedChildren = if (layer.mergedChildren.isNotEmpty()) rewireLayers(layer.mergedChildren, map) else emptyList()
                )
                is TextLayer -> layer.copy(
                    fillSpec = layer.fillSpec?.let { fs ->
                        fs.copy(textureUri = fs.textureUri?.let { map[it] ?: it })
                    },
                    boxFill = layer.boxFill.copy(
                        textureUri = layer.boxFill.textureUri?.let { map[it] ?: it }
                    )
                )
                is ShapeLayer -> layer.copy(
                    fillSpec = layer.fillSpec?.let { fs ->
                        fs.copy(textureUri = fs.textureUri?.let { map[it] ?: it })
                    }
                )
                is GroupLayer -> layer.copy(children = rewireLayers(layer.children, map))
                is SvgLayer, is PaintLayer -> layer
            }
        }

    private fun rewireAssetUris(doc: PosterDocument, map: Map<String, String>): PosterDocument {
        if (map.isEmpty()) return doc
        val newBg = doc.background.copy(
            customImageUri = doc.background.customImageUri?.let { map[it] ?: it }
        )
        val newLayers = rewireLayers(doc.layers, map)
        val newPages = doc.pages.map { pg ->
            pg.copy(
                background = pg.background.copy(customImageUri = pg.background.customImageUri?.let { map[it] ?: it }),
                layers = rewireLayers(pg.layers, map)
            )
        }
        return doc.copy(background = newBg, layers = newLayers, pages = newPages)
    }
}
