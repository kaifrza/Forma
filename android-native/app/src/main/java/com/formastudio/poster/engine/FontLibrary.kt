package com.formastudio.poster.engine

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import com.formastudio.poster.model.FontStylePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream

data class StudioFontItem(
    val id: String,
    val displayName: String,
    val sourcePath: String,
    val isCustom: Boolean,
    val isAsset: Boolean,
    val category: String = if (isCustom) "Custom" else "Studio",
    val styleTag: String = "",
    val sizeKb: Int = 0,
    val isOnline: Boolean = false,
    val isDownloaded: Boolean = true
)

data class OnlineFontSpec(
    val id: String,
    val displayName: String,
    val category: String,
    val styleTag: String,
    val fileName: String,
    val sizeKb: Int,
    val repoPath: String
) {
    val primaryUrl: String
        get() = "https://cdn.jsdelivr.net/gh/google/fonts@main/$repoPath"
    val fallbackUrl: String
        get() = "https://raw.githubusercontent.com/google/fonts/main/$repoPath"
}

data class FontImportResult(
    val imported: List<StudioFontItem>,
    val skippedCount: Int,
    val message: String
)

data class FontDownloadResult(
    val success: Boolean,
    val fontId: String,
    val message: String
)

/**
 * Online + Offline Cached & Custom Font Manager for Forma Studio.
 * - Keeps APK ultra-light by fetching 44 curated Urdu & English designer fonts on demand over HTTPS
 *   (with automatic jsDelivr CDN -> GitHub Raw mirror fallback).
 * - Permanently caches downloaded fonts in internal storage (filesDir/downloaded_fonts/) so once
 *   downloaded they work 100% offline forever and can be deleted anytime to free space.
 * - Imports .ttf, .otf, and .zip font bundles from phone storage.
 * - Validates TrueType / OpenType headers and Skia Typeface parsing before saving.
 */
object FontLibrary {
    private const val CUSTOM_DIR_NAME = "custom_fonts"
    private const val DOWNLOADED_DIR_NAME = "downloaded_fonts"
    private const val INDEX_FILE_NAME = "custom_fonts_index.json"
    private const val ASSET_FONTS_ROOT = "fonts"
    private const val MAX_ZIP_FONTS = 50
    private const val MAX_FONT_BYTES = 25L * 1024L * 1024L

    private val typefaceCache = ConcurrentHashMap<String, Typeface>()
    private val composeFontCache = ConcurrentHashMap<String, FontFamily>()
    @Volatile
    private var cachedAssetFonts: List<StudioFontItem>? = null

    /**
     * 44 Verified Online Designer Fonts (26 Urdu/Arabic + 18 English).
     * Canonical IDs retain "asset:fonts/..." format for 100% backward compatibility with
     * all existing templates, Urdu snippets, and saved projects.
     */
    val onlineCatalog: List<OnlineFontSpec> = listOf(
        // ---- 26 Urdu & Arabic Designer Calligraphy / Poster Fonts ----
        OnlineFontSpec("asset:fonts/urdu/Noto_Nastaliq_Urdu.ttf", "Noto Nastaliq Urdu", "Urdu", "Classic Nastaliq", "Noto_Nastaliq_Urdu.ttf", 674, "ofl/notonastaliqurdu/NotoNastaliqUrdu%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Gulzar_Nastaliq.ttf", "Gulzar Nastaliq", "Urdu", "Modern Nastaliq", "Gulzar_Nastaliq.ttf", 940, "ofl/gulzar/Gulzar-Regular.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Amiri_Bold.ttf", "Amiri Bold", "Urdu", "Classical Naskh", "Amiri_Bold.ttf", 403, "ofl/amiri/Amiri-Bold.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Amiri_Regular.ttf", "Amiri Regular", "Urdu", "Book Naskh", "Amiri_Regular.ttf", 421, "ofl/amiri/Amiri-Regular.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Amiri_Quran.ttf", "Amiri Quran", "Urdu", "Quranic Calligraphic", "Amiri_Quran.ttf", 133, "ofl/amiriquran/AmiriQuran-Regular.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Aref_Ruqaa_Bold.ttf", "Aref Ruqaa Bold", "Urdu", "Ruqaa Calligraphy", "Aref_Ruqaa_Bold.ttf", 120, "ofl/arefruqaa/ArefRuqaa-Bold.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Aref_Ruqaa_Regular.ttf", "Aref Ruqaa Regular", "Urdu", "Ruqaa Script", "Aref_Ruqaa_Regular.ttf", 108, "ofl/arefruqaa/ArefRuqaa-Regular.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Scheherazade_New_Bold.ttf", "Scheherazade New", "Urdu", "Traditional Naskh", "Scheherazade_New_Bold.ttf", 579, "ofl/scheherazadenew/ScheherazadeNew-Bold.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Lateef_Bold.ttf", "Lateef Bold", "Urdu", "Urdu Naskh", "Lateef_Bold.ttf", 237, "ofl/lateef/Lateef-Bold.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Reem_Kufi_Bold.ttf", "Reem Kufi", "Urdu", "Geometric Kufi", "Reem_Kufi_Bold.ttf", 124, "ofl/reemkufi/ReemKufi%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Rakkas_Display.ttf", "Rakkas Display", "Urdu", "Bold Ruqaa Display", "Rakkas_Display.ttf", 143, "ofl/rakkas/Rakkas-Regular.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Lalezar_Poster.ttf", "Lalezar Poster", "Urdu", "Heavy Poster", "Lalezar_Poster.ttf", 283, "ofl/lalezar/Lalezar-Regular.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Mirza_Bold.ttf", "Mirza Bold", "Urdu", "Naskh Headline", "Mirza_Bold.ttf", 172, "ofl/mirza/Mirza-Bold.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Cairo_ExtraBold.ttf", "Cairo ExtraBold", "Urdu", "Modern Poster Sans", "Cairo_ExtraBold.ttf", 585, "ofl/cairo/Cairo%5Bslnt%2Cwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Tajawal_Bold.ttf", "Tajawal Bold", "Urdu", "Clean Headline", "Tajawal_Bold.ttf", 58, "ofl/tajawal/Tajawal-Bold.ttf"),
        OnlineFontSpec("asset:fonts/urdu/El_Messiri_Display.ttf", "El Messiri", "Urdu", "Editorial Display", "El_Messiri_Display.ttf", 135, "ofl/elmessiri/ElMessiri%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Harmattan_Bold.ttf", "Harmattan Bold", "Urdu", "Soft Naskh", "Harmattan_Bold.ttf", 546, "ofl/harmattan/Harmattan-Bold.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Katibeh_Calligraphy.ttf", "Katibeh Calligraphy", "Urdu", "Ornate Diwani", "Katibeh_Calligraphy.ttf", 184, "ofl/katibeh/Katibeh-Regular.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Alkalami_Qalam.ttf", "Alkalami Qalam", "Urdu", "Reed Pen Qalam", "Alkalami_Qalam.ttf", 142, "ofl/alkalami/Alkalami-Regular.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Lemonada_Calligraphy.ttf", "Lemonada Brush", "Urdu", "Playful Brush", "Lemonada_Calligraphy.ttf", 184, "ofl/lemonada/Lemonada%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Marhey_Poster.ttf", "Marhey Poster", "Urdu", "Rounded Display", "Marhey_Poster.ttf", 194, "ofl/marhey/Marhey%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Almarai_ExtraBold.ttf", "Almarai ExtraBold", "Urdu", "Crisp Modern", "Almarai_ExtraBold.ttf", 164, "ofl/almarai/Almarai-ExtraBold.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Baloo_Bhaijaan_2.ttf", "Baloo Bhaijaan 2", "Urdu", "Friendly Bold", "Baloo_Bhaijaan_2.ttf", 278, "ofl/baloobhaijaan2/BalooBhaijaan2%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Vazirmatn_Bold.ttf", "Vazirmatn", "Urdu", "Clean UI / Poster", "Vazirmatn_Bold.ttf", 235, "ofl/vazirmatn/Vazirmatn%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Changa_Bold.ttf", "Changa Display", "Urdu", "Squared Poster", "Changa_Bold.ttf", 129, "ofl/changa/Changa%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/urdu/Readex_Pro.ttf", "Readex Pro", "Urdu", "Geometric Sans", "Readex_Pro.ttf", 272, "ofl/readexpro/ReadexPro%5BHEXP%2Cwght%5D.ttf"),

        // ---- 18 English Designer Display / Serif / Script Fonts ----
        OnlineFontSpec("asset:fonts/english/Playfair_Display_Bold.ttf", "Playfair Display", "English", "Editorial Serif", "Playfair_Display_Bold.ttf", 293, "ofl/playfairdisplay/PlayfairDisplay%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/english/Playfair_Display_Italic.ttf", "Playfair Italic", "English", "Luxury Italic", "Playfair_Display_Italic.ttf", 272, "ofl/playfairdisplay/PlayfairDisplay-Italic%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/english/Cinzel_Bold.ttf", "Cinzel Royal", "English", "Engraved Serif", "Cinzel_Bold.ttf", 122, "ofl/cinzel/Cinzel%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/english/Cormorant_Garamond.ttf", "Cormorant Garamond", "English", "Classic Editorial", "Cormorant_Garamond.ttf", 1167, "ofl/cormorantgaramond/CormorantGaramond%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/english/Abril_Fatface.ttf", "Abril Fatface", "English", "Magazine Display", "Abril_Fatface.ttf", 65, "ofl/abrilfatface/AbrilFatface-Regular.ttf"),
        OnlineFontSpec("asset:fonts/english/Bebas_Neue.ttf", "Bebas Neue", "English", "Condensed Headline", "Bebas_Neue.ttf", 59, "ofl/bebasneue/BebasNeue-Regular.ttf"),
        OnlineFontSpec("asset:fonts/english/Anton_Impact.ttf", "Anton Impact", "English", "Ultra Bold Poster", "Anton_Impact.ttf", 166, "ofl/anton/Anton-Regular.ttf"),
        OnlineFontSpec("asset:fonts/english/Oswald_Bold.ttf", "Oswald Bold", "English", "Tall Gothic", "Oswald_Bold.ttf", 168, "ofl/oswald/Oswald%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/english/Montserrat_ExtraBold.ttf", "Montserrat", "English", "Geometric Bold", "Montserrat_ExtraBold.ttf", 727, "ofl/montserrat/Montserrat%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/english/Poppins_Bold.ttf", "Poppins Bold", "English", "Modern Geometric", "Poppins_Bold.ttf", 152, "ofl/poppins/Poppins-Bold.ttf"),
        OnlineFontSpec("asset:fonts/english/Syne_Display.ttf", "Syne Display", "English", "Avant-Garde", "Syne_Display.ttf", 143, "ofl/syne/Syne%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/english/Unbounded_Display.ttf", "Unbounded", "English", "Wide Futuristic", "Unbounded_Display.ttf", 760, "ofl/unbounded/Unbounded%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/english/Righteous_Display.ttf", "Righteous", "English", "Retro Display", "Righteous_Display.ttf", 42, "ofl/righteous/Righteous-Regular.ttf"),
        OnlineFontSpec("asset:fonts/english/Great_Vibes_Script.ttf", "Great Vibes", "English", "Wedding Script", "Great_Vibes_Script.ttf", 446, "ofl/greatvibes/GreatVibes-Regular.ttf"),
        OnlineFontSpec("asset:fonts/english/Dancing_Script_Bold.ttf", "Dancing Script", "English", "Casual Script", "Dancing_Script_Bold.ttf", 130, "ofl/dancingscript/DancingScript%5Bwght%5D.ttf"),
        OnlineFontSpec("asset:fonts/english/Pacifico_Brush.ttf", "Pacifico Brush", "English", "Brush Script", "Pacifico_Brush.ttf", 321, "ofl/pacifico/Pacifico-Regular.ttf"),
        OnlineFontSpec("asset:fonts/english/Lobster_Script.ttf", "Lobster Script", "English", "Vintage Script", "Lobster_Script.ttf", 396, "ofl/lobster/Lobster-Regular.ttf"),
        OnlineFontSpec("asset:fonts/english/Permanent_Marker.ttf", "Permanent Marker", "English", "Handwritten Marker", "Permanent_Marker.ttf", 72, "apache/permanentmarker/PermanentMarker-Regular.ttf")
    )

    private val onlineCatalogById: Map<String, OnlineFontSpec> = onlineCatalog.associateBy { it.id }

    private fun customFontsDir(context: Context): File =
        File(context.filesDir, CUSTOM_DIR_NAME).apply { if (!exists()) mkdirs() }

    private fun downloadedFontsDir(context: Context): File =
        File(context.filesDir, DOWNLOADED_DIR_NAME).apply { if (!exists()) mkdirs() }

    private fun indexFile(context: Context): File =
        File(customFontsDir(context), INDEX_FILE_NAME)

    private fun downloadedFileForSpec(context: Context, spec: OnlineFontSpec): File =
        File(downloadedFontsDir(context), spec.fileName)

    fun isFontDownloaded(context: Context, fontId: String): Boolean {
        val spec = onlineCatalogById[fontId] ?: return false
        val f = downloadedFileForSpec(context, spec)
        return f.exists() && f.isFile && f.length() > 64L
    }

    fun isOnlineFontMissing(context: Context, fontId: String?): Boolean {
        if (fontId.isNullOrBlank()) return false
        val spec = onlineCatalogById[fontId] ?: return false
        val f = downloadedFileForSpec(context, spec)
        return !(f.exists() && f.isFile && f.length() > 64L)
    }

    fun listOnlineCatalogFonts(context: Context): List<StudioFontItem> {
        return onlineCatalog.map { spec ->
            val f = downloadedFileForSpec(context, spec)
            val downloaded = f.exists() && f.isFile && f.length() > 64L
            StudioFontItem(
                id = spec.id,
                displayName = spec.displayName,
                sourcePath = if (downloaded) f.absolutePath else spec.primaryUrl,
                isCustom = false,
                isAsset = false,
                category = spec.category,
                styleTag = spec.styleTag,
                sizeKb = spec.sizeKb,
                isOnline = true,
                isDownloaded = downloaded
            )
        }
    }

    fun listCustomFonts(context: Context): List<StudioFontItem> {
        val dir = customFontsDir(context)
        val indexed = readIndex(context)
        val byFileName = LinkedHashMap<String, StudioFontItem>()

        for (item in indexed) {
            val f = File(item.sourcePath)
            if (f.exists() && f.isFile && f.length() > 16L) {
                byFileName[f.name] = item
            }
        }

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
                        isAsset = false,
                        category = "Custom",
                        styleTag = "Imported",
                        sizeKb = (file.length() / 1024L).toInt().coerceAtLeast(1),
                        isOnline = false,
                        isDownloaded = true
                    )
                }
            }

        return byFileName.values.toList()
    }

    /** Discovers any optional offline fonts bundled in assets/fonts/ (empty when using online-only APK). */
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
                            category = cat,
                            styleTag = "Bundled",
                            isOnline = false,
                            isDownloaded = true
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

    /**
     * Downloads an online catalog font on demand over HTTPS (with automatic mirror fallback),
     * validates TrueType/OpenType binary integrity, caches permanently offline in filesDir,
     * and warms the native + Compose typeface caches.
     */
    suspend fun downloadOnlineFont(context: Context, fontId: String): FontDownloadResult =
        withContext(Dispatchers.IO) {
            val spec = onlineCatalogById[fontId]
                ?: return@withContext FontDownloadResult(false, fontId, "Font not found in catalog")

            val destFile = downloadedFileForSpec(context, spec)
            if (destFile.exists() && destFile.isFile && destFile.length() > 64L) {
                runCatching {
                    val tf = Typeface.createFromFile(destFile)
                    typefaceCache[spec.id] = tf
                    composeFontCache.remove(spec.id)
                }
                return@withContext FontDownloadResult(true, spec.id, "${spec.displayName} ready")
            }

            val dir = downloadedFontsDir(context)
            val urls = listOf(spec.primaryUrl, spec.fallbackUrl)
            var lastError = "Check internet connection"

            for (urlStr in urls) {
                val tmpFile = File(dir, ".dl_${System.nanoTime()}.ttf")
                var conn: HttpURLConnection? = null
                try {
                    val url = URL(urlStr)
                    conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 12_000
                        readTimeout = 20_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "FormaStudio-Android/1.0")
                    }
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        lastError = "Server returned HTTP $code"
                        tmpFile.delete()
                        continue
                    }

                    var totalBytes = 0L
                    conn.inputStream.use { input ->
                        FileOutputStream(tmpFile).use { fos ->
                            val buf = ByteArray(16_384)
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                totalBytes += read
                                if (totalBytes > MAX_FONT_BYTES) {
                                    throw IllegalStateException("Font file exceeded size limit")
                                }
                                fos.write(buf, 0, read)
                            }
                        }
                    }

                    if (totalBytes < 64L || !hasValidFontHeader(tmpFile)) {
                        lastError = "Invalid font binary received"
                        tmpFile.delete()
                        continue
                    }

                    val parsed = runCatching { Typeface.createFromFile(tmpFile) }.getOrNull()
                    if (parsed == null) {
                        lastError = "Font could not be parsed on device"
                        tmpFile.delete()
                        continue
                    }

                    if (destFile.exists()) destFile.delete()
                    if (!tmpFile.renameTo(destFile)) {
                        tmpFile.copyTo(destFile, overwrite = true)
                        tmpFile.delete()
                    }

                    // Reload from final file path and cache immediately
                    val finalTf = runCatching { Typeface.createFromFile(destFile) }.getOrDefault(parsed)
                    typefaceCache[spec.id] = finalTf
                    composeFontCache.remove(spec.id)

                    return@withContext FontDownloadResult(
                        success = true,
                        fontId = spec.id,
                        message = "${spec.displayName} downloaded"
                    )
                } catch (e: Exception) {
                    tmpFile.delete()
                    lastError = e.localizedMessage?.take(80) ?: "Network error"
                } finally {
                    runCatching { conn?.disconnect() }
                }
            }

            FontDownloadResult(false, spec.id, "Download failed: $lastError")
        }

    fun deleteDownloadedFont(context: Context, fontId: String): Boolean {
        val spec = onlineCatalogById[fontId] ?: return false
        val f = downloadedFileForSpec(context, spec)
        val deleted = if (f.exists()) runCatching { f.delete() }.getOrDefault(false) else false
        typefaceCache.remove(fontId)
        composeFontCache.remove(fontId)
        return deleted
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
            imported.forEach { merged[it.id] = it }
            existing.forEach { if (!merged.containsKey(it.id)) merged[it.id] = it }
            writeIndex(context, merged.values.toList())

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
            onlineCatalogById.containsKey(fontId) -> {
                val spec = onlineCatalogById[fontId]!!
                val dlFile = downloadedFileForSpec(context, spec)
                if (dlFile.exists() && dlFile.isFile && dlFile.length() > 64L) {
                    runCatching { Typeface.createFromFile(dlFile) }.getOrNull()
                } else if (fontId.startsWith("asset:")) {
                    val assetPath = fontId.removePrefix("asset:")
                    runCatching { Typeface.createFromAsset(context.assets, assetPath) }.getOrNull()
                } else {
                    null
                }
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
        if (item.isOnline && !item.isDownloaded) return null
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
                isAsset = false,
                category = "Custom",
                styleTag = "Imported",
                sizeKb = (finalFile.length() / 1024L).toInt().coerceAtLeast(1),
                isOnline = false,
                isDownloaded = true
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
                val f = File(path)
                out.add(
                    StudioFontItem(
                        id = id,
                        displayName = name,
                        sourcePath = path,
                        isCustom = true,
                        isAsset = false,
                        category = "Custom",
                        styleTag = "Imported",
                        sizeKb = if (f.exists()) (f.length() / 1024L).toInt().coerceAtLeast(1) else 0,
                        isOnline = false,
                        isDownloaded = true
                    )
                )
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
