package com.formastudio.poster.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.util.LruCache
import com.formastudio.poster.R
import java.io.File
import java.io.FileOutputStream
import java.util.Random
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object BitmapCache {

    private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
    private val cacheSizeKb = (maxMemoryKb / 6).coerceIn(16 * 1024, 96 * 1024)

    private val memoryCache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private val persistedUriCache = ConcurrentHashMap<String, String>()

    @Volatile
    private var cachedGrain: Bitmap? = null

    fun isAppPrivateAssetUri(context: Context, uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        if (!uriString.startsWith("file://") && !uriString.startsWith("/")) return false
        return runCatching {
            val path = if (uriString.startsWith("file://")) Uri.parse(uriString).path else uriString
            if (path.isNullOrBlank()) return@runCatching false
            val file = File(path)
            if (!file.exists() || file.length() <= 0L) return@runCatching false
            val appRoot = context.filesDir.canonicalPath
            file.canonicalPath.startsWith(appRoot)
        }.getOrDefault(false)
    }

    /**
     * Copies a gallery/picker content:// (or external file) URI into app-private permanent storage
     * (filesDir/forma_assets) and returns a permanent file:// URI string.
     * Prevents gallery images from disappearing once temporary Android URI permissions expire.
     */
    fun persistUriToAppStorage(context: Context, uri: Uri): String? =
        persistUriStringToAppStorage(context, uri.toString())

    fun persistUriStringToAppStorage(context: Context, uriString: String?): String? {
        if (uriString.isNullOrBlank()) return null

        // Return cached persisted file URI if still present on disk
        persistedUriCache[uriString]?.let { cached ->
            val cachedPath = Uri.parse(cached).path
            if (!cachedPath.isNullOrBlank()) {
                val f = File(cachedPath)
                if (f.exists() && f.length() > 0L) return cached
            }
            persistedUriCache.remove(uriString)
        }

        // Already stored permanently inside app-private filesDir
        if (isAppPrivateAssetUri(context, uriString)) {
            val path = if (uriString.startsWith("file://")) Uri.parse(uriString).path else uriString
            if (!path.isNullOrBlank()) {
                return "file://${File(path).absolutePath}"
            }
        }

        val assetsDir = File(context.filesDir, "forma_assets").apply { if (!exists()) mkdirs() }
        val parsedUri = Uri.parse(uriString)
        val mime = runCatching { context.contentResolver.getType(parsedUri) }.getOrNull().orEmpty().lowercase()
        val ext = when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("gif") -> "gif"
            else -> "jpg"
        }

        val outFile = File(
            assetsDir,
            "gallery_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext"
        )

        // 1. Fast stream copy preserving full resolution, alpha transparency, and original encoding
        var copiedValid = false
        runCatching {
            val input = if (uriString.startsWith("file://") || uriString.startsWith("/")) {
                val p = if (uriString.startsWith("file://")) parsedUri.path else uriString
                p?.let { File(it).takeIf { f -> f.exists() }?.inputStream() }
            } else {
                context.contentResolver.openInputStream(parsedUri)
            }
            if (input != null) {
                input.use { src ->
                    FileOutputStream(outFile).use { dst ->
                        src.copyTo(dst)
                        dst.flush()
                    }
                }
                if (outFile.exists() && outFile.length() > 0L) {
                    val checkBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(outFile.absolutePath, checkBounds)
                    if (checkBounds.outWidth > 0 && checkBounds.outHeight > 0) {
                        copiedValid = true
                    } else {
                        outFile.delete()
                    }
                }
            }
        }.onFailure {
            if (outFile.exists()) outFile.delete()
        }

        if (copiedValid) {
            val permanentUri = "file://${outFile.absolutePath}"
            persistedUriCache[uriString] = permanentUri
            return permanentUri
        }

        // 2. Fallback: decode via ContentResolver and save as PNG/JPEG into app-private storage
        val bmp = getUriBitmap(context, uriString, maxDim = 2400) ?: return null
        val hasAlpha = bmp.hasAlpha()
        val fallbackExt = if (hasAlpha) "png" else "jpg"
        val fallbackFile = File(
            assetsDir,
            "gallery_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$fallbackExt"
        )
        val saved = runCatching {
            FileOutputStream(fallbackFile).use { dst ->
                if (hasAlpha) {
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, dst)
                } else {
                    bmp.compress(Bitmap.CompressFormat.JPEG, 92, dst)
                }
                dst.flush()
            }
            fallbackFile.exists() && fallbackFile.length() > 0L
        }.getOrDefault(false)

        if (!saved) {
            if (fallbackFile.exists()) fallbackFile.delete()
            return null
        }

        val permanentUri = "file://${fallbackFile.absolutePath}"
        persistedUriCache[uriString] = permanentUri
        return permanentUri
    }

    fun drawableIdForName(name: String?): Int? = when (name) {
        "poster_jazz" -> R.drawable.poster_jazz
        "poster_perfume" -> R.drawable.poster_perfume
        "poster_architecture" -> R.drawable.poster_architecture
        "poster_sneaker" -> R.drawable.poster_sneaker
        "poster_coffee" -> R.drawable.poster_coffee
        "poster_bauhaus" -> R.drawable.poster_bauhaus
        else -> null
    }

    fun getDrawableBitmap(context: Context, resName: String?, maxDim: Int = 1440): Bitmap? {
        if (resName.isNullOrBlank()) return null
        val key = "res_${resName}_$maxDim"
        memoryCache.get(key)?.let { if (!it.isRecycled) return it }

        val resId = drawableIdForName(resName) ?: return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, opts)

        val sample = computeSampleSize(opts.outWidth, opts.outHeight, maxDim)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeResource(context.resources, resId, decodeOpts) ?: return null
        memoryCache.put(key, bmp)
        return bmp
    }

    fun getUriBitmap(context: Context, uriString: String?, maxDim: Int = 1440): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        val key = "uri_${uriString.hashCode()}_$maxDim"
        memoryCache.get(key)?.let { if (!it.isRecycled) return it }

        return runCatching {
            val bmp = if (uriString.startsWith("file://") || uriString.startsWith("/")) {
                val path = if (uriString.startsWith("file://")) Uri.parse(uriString).path else uriString
                val file = path?.let { File(it) }
                if (file != null && file.exists()) {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    val sample = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
                    val decodeOpts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
                } else null
            } else {
                val uri = Uri.parse(uriString)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val sample = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
            }
            if (bmp != null) {
                memoryCache.put(key, bmp)
            }
            bmp
        }.getOrNull()
    }

    fun resolveLayerBitmap(
        context: Context,
        resName: String?,
        uriString: String?,
        maxSize: Int = 1440
    ): Bitmap? {
        if (!uriString.isNullOrBlank()) {
            getUriBitmap(context, uriString, maxSize)?.let { return it }
        }
        if (!resName.isNullOrBlank()) {
            getDrawableBitmap(context, resName, maxSize)?.let { return it }
        }
        return null
    }

    fun getBitmapAspectRatio(
        context: Context,
        resName: String?,
        uriString: String?
    ): Float? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (!uriString.isNullOrBlank()) {
                if (uriString.startsWith("file://") || uriString.startsWith("/")) {
                    val path = if (uriString.startsWith("file://")) Uri.parse(uriString).path else uriString
                    if (path != null) BitmapFactory.decodeFile(path, bounds)
                } else {
                    context.contentResolver.openInputStream(Uri.parse(uriString))?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, bounds)
                    }
                }
            } else if (!resName.isNullOrBlank()) {
                val resId = drawableIdForName(resName)
                if (resId != null) BitmapFactory.decodeResource(context.resources, resId, bounds)
            }
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                (bounds.outWidth.toFloat() / bounds.outHeight.toFloat()).coerceIn(0.2f, 5.0f)
            } else null
        }.getOrNull()
    }

    fun getOrCreateCachedBitmap(key: String, creator: () -> Bitmap?): Bitmap? {
        memoryCache.get(key)?.let { if (!it.isRecycled) return it }
        val created = runCatching { creator() }.getOrNull() ?: return null
        memoryCache.put(key, created)
        return created
    }

    fun getGrainTile(): Bitmap {
        cachedGrain?.let { if (!it.isRecycled) return it }
        val size = 192
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        val rng = Random(42L)
        for (i in pixels.indices) {
            val v = rng.nextInt(256)
            val alpha = 28 + rng.nextInt(38)
            pixels[i] = Color.argb(alpha, v, v, v)
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        cachedGrain = bmp
        return bmp
    }

    private fun computeSampleSize(width: Int, height: Int, maxDim: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        var w = width
        var h = height
        while (w > maxDim * 1.4f || h > maxDim * 1.4f) {
            sample *= 2
            w /= 2
            h /= 2
        }
        return sample.coerceAtLeast(1)
    }
}
