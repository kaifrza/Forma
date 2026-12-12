package com.formastudio.poster.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.util.LruCache
import com.formastudio.poster.R
import java.io.File
import java.util.Random

object BitmapCache {

    private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
    private val cacheSizeKb = (maxMemoryKb / 6).coerceIn(16 * 1024, 96 * 1024)

    private val memoryCache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    @Volatile
    private var cachedGrain: Bitmap? = null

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
