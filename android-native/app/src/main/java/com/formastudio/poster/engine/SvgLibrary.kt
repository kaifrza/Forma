package com.formastudio.poster.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.util.LruCache
import com.caverock.androidsvg.PreserveAspectRatio
import com.caverock.androidsvg.SVG

data class SvgAssetItem(
    val category: String,
    val title: String,
    val assetPath: String
)

data class SvgCategoryGroup(
    val name: String,
    val items: List<SvgAssetItem>
)

object SvgLibrary {

    private const val ROOT_DIR = "svgs"

    private val svgCache = LruCache<String, SVG>(180)
    private val previewCache = LruCache<String, Bitmap>(160)

    @Volatile
    private var cachedCatalog: List<SvgCategoryGroup>? = null

    /**
     * Dynamically scans assets/svgs/ and automatically creates a category tab
     * for every folder (e.g. Badges, Frames, Decor, Calligraphy, Islamic, etc.).
     * Dropping new .svg files or folders into assets/svgs/ requires ZERO code changes!
     */
    fun loadCatalog(context: Context): List<SvgCategoryGroup> {
        cachedCatalog?.let { return it }

        val assets = context.assets
        val topEntries = runCatching { assets.list(ROOT_DIR)?.sorted() ?: emptyList() }
            .getOrDefault(emptyList())

        val groups = mutableListOf<SvgCategoryGroup>()
        val rootLoose = mutableListOf<SvgAssetItem>()

        for (entry in topEntries) {
            val path = "$ROOT_DIR/$entry"
            if (entry.endsWith(".svg", ignoreCase = true)) {
                rootLoose.add(
                    SvgAssetItem(
                        category = "General",
                        title = prettifyName(entry),
                        assetPath = path
                    )
                )
            } else {
                val collected = mutableListOf<SvgAssetItem>()
                collectSvgsRecursive(assets, path, prettifyCategory(entry), collected)
                if (collected.isNotEmpty()) {
                    groups.add(SvgCategoryGroup(name = prettifyCategory(entry), items = collected))
                }
            }
        }

        if (rootLoose.isNotEmpty()) {
            groups.add(0, SvgCategoryGroup(name = "General", items = rootLoose))
        }

        cachedCatalog = groups
        return groups
    }

    private fun collectSvgsRecursive(
        assets: android.content.res.AssetManager,
        dirPath: String,
        categoryName: String,
        out: MutableList<SvgAssetItem>
    ) {
        val children = runCatching { assets.list(dirPath)?.sorted() ?: emptyList() }
            .getOrDefault(emptyList())
        for (child in children) {
            val childPath = "$dirPath/$child"
            if (child.endsWith(".svg", ignoreCase = true)) {
                out.add(
                    SvgAssetItem(
                        category = categoryName,
                        title = prettifyName(child),
                        assetPath = childPath
                    )
                )
            } else if (!child.contains('.')) {
                collectSvgsRecursive(assets, childPath, categoryName, out)
            }
        }
    }

    fun getSvgFromAsset(context: Context, assetPath: String?): SVG? {
        if (assetPath.isNullOrBlank()) return null
        val key = "asset:$assetPath"
        svgCache.get(key)?.let { return it }

        val parsed = runCatching {
            SVG.getFromAsset(context.assets, assetPath)
        }.getOrNull() ?: return null

        ensureViewBox(parsed)
        svgCache.put(key, parsed)
        return parsed
    }

    fun getSvgFromXml(svgXml: String?): SVG? {
        if (svgXml.isNullOrBlank()) return null
        val key = "xml:${svgXml.hashCode()}"
        svgCache.get(key)?.let { return it }

        val parsed = runCatching {
            SVG.getFromString(svgXml)
        }.getOrNull() ?: return null

        ensureViewBox(parsed)
        svgCache.put(key, parsed)
        return parsed
    }

    fun getPreviewBitmap(context: Context, assetPath: String, sizePx: Int = 144, isDark: Boolean = true): Bitmap? {
        val key = "$assetPath:$sizePx:$isDark"
        previewCache.get(key)?.let { if (!it.isRecycled) return it }

        val svg = getSvgFromAsset(context, assetPath) ?: return null
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pad = sizePx * 0.12f
        val drawW = sizePx - pad * 2f
        val drawH = sizePx - pad * 2f

        canvas.save()
        canvas.translate(pad, pad)
        renderSvgToRect(svg, canvas, drawW, drawH, tintColor = null, opacity = 1f)
        canvas.restore()

        previewCache.put(key, bmp)
        return bmp
    }

    fun aspectRatioOf(svg: SVG): Float {
        val vb = svg.documentViewBox
        if (vb != null && vb.width() > 0f && vb.height() > 0f) {
            return (vb.width() / vb.height()).coerceIn(0.25f, 4f)
        }
        val dw = svg.documentWidth
        val dh = svg.documentHeight
        if (dw > 0f && dh > 0f) {
            return (dw / dh).coerceIn(0.25f, 4f)
        }
        return 1f
    }

    fun renderSvgToRect(
        svg: SVG,
        canvas: Canvas,
        width: Float,
        height: Float,
        tintColor: Long?,
        opacity: Float
    ) {
        if (width <= 1f || height <= 1f) return
        val clampedAlpha = (opacity.coerceIn(0f, 1f) * 255f).toInt()
        val needsLayer = tintColor != null || clampedAlpha < 255

        val layerPaint = if (needsLayer) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                alpha = clampedAlpha
                if (tintColor != null) {
                    val solid = Color.rgb(
                        Color.red(tintColor.toInt()),
                        Color.green(tintColor.toInt()),
                        Color.blue(tintColor.toInt())
                    )
                    colorFilter = PorterDuffColorFilter(solid, PorterDuff.Mode.SRC_IN)
                }
            }
        } else null

        val saveId = if (layerPaint != null) {
            canvas.saveLayer(RectF(0f, 0f, width, height), layerPaint)
        } else {
            canvas.save()
        }

        synchronized(svg) {
            ensureViewBox(svg)
            svg.setDocumentWidth(width)
            svg.setDocumentHeight(height)
            svg.setDocumentPreserveAspectRatio(PreserveAspectRatio.STRETCH)
            svg.renderToCanvas(canvas)
        }

        canvas.restoreToCount(saveId)
    }

    private fun ensureViewBox(svg: SVG) {
        if (svg.documentViewBox == null) {
            val w = if (svg.documentWidth > 0f) svg.documentWidth else 256f
            val h = if (svg.documentHeight > 0f) svg.documentHeight else 256f
            svg.setDocumentViewBox(0f, 0f, w, h)
        }
    }

    private fun prettifyName(fileName: String): String =
        fileName.substringBeforeLast('.')
            .replace(Regex("[_-]+"), " ")
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
            .ifBlank { "Vector" }

    private fun prettifyCategory(folderName: String): String =
        folderName.replace(Regex("[_-]+"), " ")
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
            .ifBlank { "Vectors" }
}
