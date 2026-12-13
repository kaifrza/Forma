package com.formastudio.poster.engine

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import com.formastudio.poster.model.FontStylePreset
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream

data class StudioFontItem(
    val id: String,
    val displayName: String,
    val sourcePath: String,
    val isCustom: Boolean,
    val isAsset: Boolean,
    val category: String = if (isCustom) "Custom" else "Studio"
)

data class FontImportResult(
    val imported: List<StudioFontItem>,
    val skippedCount: Int,
    val message: String
)

/**
 * Custom & Bundled Font Manager for Forma Studio.
 * - Imports .ttf, .otf, and .zip font bundles from phone storage into internal storage.
 * - Auto-discovers any bundled fonts inside assets/fonts/.
 * - Validates TrueType / OpenType signatures before saving so corrupt files never crash rendering.
 * - Fast thread-safe in-memory Typeface + Compose FontFamily caching.
 */
object FontLibrary {
    private const val CUSTOM_DIR_NAME = "custom_fonts"
    private const val INDEX_FILE_NAME = "custom_fonts_index.json"
    private const val ASSET_FONTS_ROOT = "fonts"
    private const val MAX_ZIP_FONTS = 50
    private const val MAX_FONT_BYTES = 25L * 1024L * 1024L

    private val typefaceCache = ConcurrentHashMap<String, Typeface>()
    private val composeFontCache = ConcurrentHashMap<String, FontFamily>()
    @Volatile
    private var cachedAssetFonts: List<StudioFontItem>? = null

    private fun customFontsDir(context: Context): File =
        File(context.filesDir, CUSTOM_DIR_NAME).apply { if (!exists()) mkdirs() }

    private fun indexFile(context: Context): File =
        File(customFontsDir(context), INDEX_FILE_NAME)

    fun listCustomFonts(context: Context): List<StudioFontItem> {
        val dir = customFontsDir(context)
        val indexed = readIndex(context)
        val byFileName = LinkedHashMap<String, StudioFontItem>()

        // Keep valid indexed entries in order (newest first)
        for (item in indexed) {
            val f = File(item.sourcePath)
            if (f.exists() && f.isFile && f.length() > 16L) {
                byFileName[f.name] = item
            }
        }

        // Also pick up any unindexed .ttf / .otf files inside custom_fonts/
        dir.listFiles()
            ?.filter { it.isFile && isFontExtension(it.name) && it.length() > 16L }
            ?.sortedByDescending { it.lastModified() }
            ?.forEach { file ->
                if (!byFileName.containsKey(file.name)) {
                    byFileName[file.name] = StudioFontItem(
                        id = "custom:${file.name}",
                        displayName = prettyFontName(file.name),
                        sourcePath = file.absolutePath,
                        isCustom = true,
                        isAsset = false
                    )
                }
            }

        return byFileName.values.toList()
    }

    fun listAssetFonts(context: Context): List<StudioFontItem> {
        cachedAssetFonts?.let { return it }
        val found = mutableListOf<StudioFontItem>()
        fun walk(path: String) {
            val entries = runCatching { context.assets.list(path) }.getOrNull() ?: return
            for (name in entries) {
                val child = if (path.isEmpty()) name else "$path/$name"
                if (isFontExtension(name)) {
                    val lowerPath = child.lowercase()
                    val cat = when {
                        lowerPath.contains("/urdu/") || lowerPath.contains("/arabic/") -> "Urdu"
                        lowerPath.contains("/english/") || lowerPath.contains("/latin/") -> "English"
                        else -> "Studio"
                    }
                    found.add(
                        StudioFontItem(
                            id = "asset:$child",
                            displayName = prettyFontName(name),
                            sourcePath = child,
                            isCustom = false,
                            isAsset = true,
                            category = cat
                        )
                    )
                } else {
                    val sub = runCatching { context.assets.list(child) }.getOrNull()
                    if (!sub.isNullOrEmpty()) {
                        walk(child)
                    }
                }
            }
        }
        walk(ASSET_FONTS_ROOT)
        val sorted = found.sortedBy { it.displayName.lowercase() }
        cachedAssetFonts = sorted
        return sorted
    }

    fun importFontsFromUris(context: Context, uris: List<Uri>): FontImportResult {
        if (uris.isEmpty()) {
            return FontImportResult(emptyList(), 0, "No font file selected")
        }
        val dir = customFontsDir(context)
        val imported = mutableListOf<StudioFontItem>()
        var skipped = 0

        for (uri in uris) {
            val rawName = queryDisplayName(context, uri)
                ?: uri.lastPathSegment?.substringAfterLast('/')
                ?: "custom_font_${System.currentTimeMillis()}.ttf"
            val lower = rawName.lowercase()

            if (lower.endsWith(".zip")) {
                var zipCount = 0
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        ZipInputStream(stream).use { zis ->
                            var entry = zis.nextEntry
                            while (entry != null && zipCount < MAX_ZIP_FONTS) {
                                val entryName = entry.name.replace('\\', '/')
                                val baseName = entryName.substringAfterLast('/')
                                val isSafe = !entry.isDirectory &&
                                    !entryName.contains("..") &&
                                    !entryName.startsWith("__MACOSX") &&
                                    !baseName.startsWith("._") &&
                                    isFontExtension(baseName)
                                if (isSafe) {
                                    val saved = validateAndSaveFontStream(dir, baseName, zis, closeStream = false)
                                    if (saved != null) {
                                        imported.add(saved)
                                        zipCount++
                                    } else {
                                        skipped++
                                    }
                                }
                                zis.closeEntry()
                                entry = zis.nextEntry
                            }
                        }
                    }
                }.onFailure { skipped++ }
            } else {
                val saved = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val nameWithExt = if (isFontExtension(rawName)) rawName else "$rawName.ttf"
                        validateAndSaveFontStream(dir, nameWithExt, stream, closeStream = false)
                    }
                }.getOrNull()
                if (saved != null) {
                    imported.add(saved)
                } else {
                    skipped++
                }
            }
        }

        if (imported.isNotEmpty()) {
            val existing = listCustomFonts(context)
            val merged = LinkedHashMap<String, StudioFontItem>()
            // Newly imported fonts appear at the top for instant access
            imported.forEach { merged[it.id] = it }
            existing.forEach { if (!merged.containsKey(it.id)) merged[it.id] = it }
            writeIndex(context, merged.values.toList())

            // Warm typeface cache immediately
            imported.forEach { item ->
                runCatching {
                    val tf = Typeface.createFromFile(File(item.sourcePath))
                    typefaceCache[item.id] = tf
                    composeFontCache.remove(item.id)
                }
            }
        }

        val msg = when {
            imported.size == 1 -> "Added \"${imported.first().displayName}\" font"
            imported.size > 1 -> "Added ${imported.size} custom fonts"
            skipped > 0 -> "No valid .ttf or .otf font file found"
            else -> "No font was added"
        }
        return FontImportResult(imported, skipped, msg)
    }

    fun deleteCustomFont(context: Context, fontId: String): Boolean {
        val current = listCustomFonts(context)
        val target = current.firstOrNull { it.id == fontId && it.isCustom } ?: return false
        runCatching { File(target.sourcePath).delete() }
        typefaceCache.remove(fontId)
        composeFontCache.remove(fontId)
        writeIndex(context, current.filterNot { it.id == fontId })
        return true
    }

    fun resolveBaseTypefaceById(context: Context, fontId: String?): Typeface? {
        if (fontId.isNullOrBlank()) return null
        typefaceCache[fontId]?.let { return it }

        val loaded: Typeface? = when {
            fontId.startsWith("custom:") -> {
                val fileName = fontId.removePrefix("custom:")
                val f = File(customFontsDir(context), fileName)
                if (f.exists() && f.isFile) runCatching { Typeface.createFromFile(f) }.getOrNull() else null
            }
            fontId.startsWith("asset:") -> {
                val assetPath = fontId.removePrefix("asset:")
                runCatching { Typeface.createFromAsset(context.assets, assetPath) }.getOrNull()
            }
            else -> {
                val f = File(customFontsDir(context), fontId)
                if (f.exists() && f.isFile) runCatching { Typeface.createFromFile(f) }.getOrNull() else null
            }
        }
        if (loaded != null) {
            typefaceCache[fontId] = loaded
        }
        return loaded
    }

    fun resolveTypeface(
        context: Context,
        customFontId: String?,
        preset: FontStylePreset,
        bold: Boolean,
        italic: Boolean
    ): Typeface {
        val customBase = resolveBaseTypefaceById(context, customFontId)
        val base = customBase ?: PosterRenderer.resolveTypeface(preset)
        val wantBold = bold || (customBase == null && base.isBold)
        val wantItalic = italic || (customBase == null && base.isItalic)
        val style = when {
            wantBold && wantItalic -> Typeface.BOLD_ITALIC
            wantBold -> Typeface.BOLD
            wantItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return if (style == base.style) base else Typeface.create(base, style)
    }

    fun loadComposeFontFamily(context: Context, item: StudioFontItem): FontFamily? {
        return loadComposeFontFamilyById(context, item.id)
    }

    fun loadComposeFontFamilyById(context: Context, fontId: String?): FontFamily? {
        if (fontId.isNullOrBlank()) return null
        composeFontCache[fontId]?.let { return it }
        val nativeTf = resolveBaseTypefaceById(context, fontId) ?: return null
        val family = runCatching {
            FontFamily(androidx.compose.ui.text.font.Typeface(nativeTf))
        }.getOrNull()
        if (family != null) {
            composeFontCache[fontId] = family
        }
        return family
    }

    fun isUrduOrArabicText(text: String): Boolean {
        for (ch in text) {
            val code = ch.code
            if (code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0x08A0..0x08FF ||
                code in 0xFB50..0xFDFF || code in 0xFE70..0xFEFF
            ) {
                return true
            }
        }
        return false
    }

    fun loadPresetComposeFontFamily(preset: FontStylePreset): FontFamily? {
        val key = "preset:${preset.name}"
        composeFontCache[key]?.let { return it }
        val nativeTf = PosterRenderer.resolveTypeface(preset)
        val family = runCatching {
            FontFamily(androidx.compose.ui.text.font.Typeface(nativeTf))
        }.getOrNull()
        if (family != null) {
            composeFontCache[key] = family
        }
        return family
    }

    private fun validateAndSaveFontStream(
        dir: File,
        originalName: String,
        input: InputStream,
        closeStream: Boolean
    ): StudioFontItem? {
        val ext = originalName.substringAfterLast('.', "ttf").lowercase().let {
            if (it == "otf" || it == "ttf") it else "ttf"
        }
        val rawBase = originalName.substringBeforeLast('.')
        val safeBase = rawBase.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(64)
            .ifBlank { "font_${System.currentTimeMillis()}" }
        val targetName = "${safeBase}.$ext"
        val tmpFile = File(dir, ".tmp_${System.nanoTime()}.$ext")

        try {
            var totalBytes = 0L
            FileOutputStream(tmpFile).use { fos ->
                val buf = ByteArray(8192)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    totalBytes += read
                    if (totalBytes > MAX_FONT_BYTES) {
                        tmpFile.delete()
                        return null
                    }
                    fos.write(buf, 0, read)
                }
            }
            if (closeStream) runCatching { input.close() }

            if (totalBytes < 64L || !hasValidFontHeader(tmpFile)) {
                tmpFile.delete()
                return null
            }

            // Confirm Android's Skia font parser loads this font cleanly without crashing
            val parsed = runCatching { Typeface.createFromFile(tmpFile) }.getOrNull()
            if (parsed == null) {
                tmpFile.delete()
                return null
            }

            val finalFile = File(dir, targetName)
            if (finalFile.exists()) finalFile.delete()
            if (!tmpFile.renameTo(finalFile)) {
                tmpFile.copyTo(finalFile, overwrite = true)
                tmpFile.delete()
            }

            return StudioFontItem(
                id = "custom:${finalFile.name}",
                displayName = prettyFontName(rawBase),
                sourcePath = finalFile.absolutePath,
                isCustom = true,
                isAsset = false
            )
        } catch (_: Exception) {
            tmpFile.delete()
            return null
        }
    }

    private fun hasValidFontHeader(file: File): Boolean {
        val header = ByteArray(4)
        val count = runCatching { file.inputStream().use { it.read(header) } }.getOrDefault(0)
        if (count < 4) return false
        val b0 = header[0].toInt() and 0xFF
        val b1 = header[1].toInt() and 0xFF
        val b2 = header[2].toInt() and 0xFF
        val b3 = header[3].toInt() and 0xFF
        val tag = String(header, Charsets.US_ASCII)
        val isTrueType = (b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00)
        return isTrueType || tag == "OTTO" || tag == "true" || tag == "typ1" || tag == "ttcf"
    }

    private fun isFontExtension(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".ttf") || lower.endsWith(".otf")
    }

    private fun prettyFontName(raw: String): String {
        val base = raw.substringAfterLast('/').substringBeforeLast('.')
        return base
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Custom Font" }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun readIndex(context: Context): List<StudioFontItem> {
        val file = indexFile(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            val out = mutableListOf<StudioFontItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                if (id.isBlank()) continue
                val name = obj.optString("displayName").ifBlank { prettyFontName(id) }
                val path = obj.optString("sourcePath")
                if (path.isBlank()) continue
                out.add(StudioFontItem(id = id, displayName = name, sourcePath = path, isCustom = true, isAsset = false))
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun writeIndex(context: Context, items: List<StudioFontItem>) {
        runCatching {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("displayName", item.displayName)
                        put("sourcePath", item.sourcePath)
                    }
                )
            }
            indexFile(context).writeText(arr.toString(), Charsets.UTF_8)
        }
    }
}
