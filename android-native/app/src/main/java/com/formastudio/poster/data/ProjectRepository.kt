package com.formastudio.poster.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import com.formastudio.poster.engine.BitmapCache
import com.formastudio.poster.engine.PosterRenderer
import com.formastudio.poster.model.*
import com.formastudio.poster.ui.theme.AppThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class SavedProjectMeta(
    val id: String,
    val title: String,
    val width: Int,
    val height: Int,
    val layerCount: Int,
    val updatedAt: Long,
    val thumbPath: String?
)

fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diffSec = ((nowMs - timestampMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L} min"
        diffSec < 86400L -> "${diffSec / 3600L} hr"
        diffSec < 86400L * 14L -> "${diffSec / 86400L} d"
        else -> SimpleDateFormat("MMM d", Locale.US).format(Date(timestampMs))
    }
}

class ProjectRepository(val appContext: Context) {

    private val prefs = appContext.getSharedPreferences("forma_studio_prefs", Context.MODE_PRIVATE)
    private val saveLock = Any()
    private val projectsDir: File
        get() = File(appContext.filesDir, "forma_projects").apply { if (!exists()) mkdirs() }
    private val thumbsDir: File
        get() = File(appContext.filesDir, "forma_thumbs").apply { if (!exists()) mkdirs() }

    fun loadThemeMode(): AppThemeMode {
        val raw = prefs.getString("theme_mode", AppThemeMode.SYSTEM.name)
        return runCatching { AppThemeMode.valueOf(raw ?: AppThemeMode.SYSTEM.name) }
            .getOrDefault(AppThemeMode.SYSTEM)
    }

    fun saveThemeMode(mode: AppThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
    }

    fun listProjects(): List<SavedProjectMeta> {
        migrateLegacyIfNeeded()
        val files = projectsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?: return emptyList()

        return files.mapNotNull { file ->
            runCatching {
                val obj = JSONObject(file.readText())
                val id = obj.optString("id", file.nameWithoutExtension)
                val thumbFile = thumbFileFor(id)
                val layersArr = obj.optJSONArray("layers")
                SavedProjectMeta(
                    id = id,
                    title = obj.optString("title", "Untitled Design"),
                    width = obj.optInt("width", 1080),
                    height = obj.optInt("height", 1440),
                    layerCount = layersArr?.length() ?: 0,
                    updatedAt = obj.optLong("updatedAt", file.lastModified()),
                    thumbPath = if (thumbFile.exists()) thumbFile.absolutePath else null
                )
            }.getOrNull()
        }.sortedByDescending { it.updatedAt }
    }

    fun loadProject(id: String): PosterDocument? {
        val file = projectFileFor(id)
        if (!file.exists()) return null
        return runCatching {
            deserializeDocument(JSONObject(file.readText()))
        }.getOrNull()
    }

    fun ensurePersistedAssets(doc: PosterDocument): PosterDocument {
        val cache = mutableMapOf<String, String>()

        fun persistUri(uri: String?): String? {
            if (uri.isNullOrBlank()) return uri
            if (BitmapCache.isAppPrivateAssetUri(appContext, uri)) return uri
            cache[uri]?.let { return it }
            val persisted = BitmapCache.persistUriStringToAppStorage(appContext, uri)
            return if (persisted != null) {
                cache[uri] = persisted
                persisted
            } else {
                uri
            }
        }

        fun persistFill(spec: FillSpec?): FillSpec? {
            if (spec == null || spec.textureUri.isNullOrBlank()) return spec
            val next = persistUri(spec.textureUri)
            return if (next == spec.textureUri) spec else spec.copy(textureUri = next)
        }

        fun persistBg(bg: PosterBackground): PosterBackground {
            if (bg.customImageUri.isNullOrBlank()) return bg
            val next = persistUri(bg.customImageUri)
            return if (next == bg.customImageUri) bg else bg.copy(customImageUri = next)
        }

        fun persistLayers(layers: List<PosterLayer>): List<PosterLayer> = layers.map { layer ->
            when (layer) {
                is ImageLayer -> {
                    val nextCustom = persistUri(layer.customImageUri)
                    val nextOrig = persistUri(layer.originalImageUri)
                    val nextMerged = if (layer.mergedChildren.isNotEmpty()) persistLayers(layer.mergedChildren) else layer.mergedChildren
                    if (nextCustom == layer.customImageUri && nextOrig == layer.originalImageUri && nextMerged === layer.mergedChildren) {
                        layer
                    } else {
                        layer.copy(
                            customImageUri = nextCustom,
                            originalImageUri = nextOrig,
                            mergedChildren = nextMerged
                        )
                    }
                }
                is TextLayer -> {
                    val nextFill = persistFill(layer.fillSpec)
                    val nextBox = persistFill(layer.boxFill) ?: layer.boxFill
                    if (nextFill == layer.fillSpec && nextBox == layer.boxFill) layer
                    else layer.copy(fillSpec = nextFill, boxFill = nextBox)
                }
                is ShapeLayer -> {
                    val nextFill = persistFill(layer.fillSpec)
                    if (nextFill == layer.fillSpec) layer else layer.copy(fillSpec = nextFill)
                }
                is GroupLayer -> layer.copy(children = persistLayers(layer.children))
                is SvgLayer, is PaintLayer -> layer
            }
        }

        val nextBg = persistBg(doc.background)
        val nextLayers = persistLayers(doc.layers)
        val nextPages = if (doc.pages.isEmpty()) {
            doc.pages
        } else {
            doc.pages.map { pg ->
                pg.copy(
                    background = persistBg(pg.background),
                    layers = persistLayers(pg.layers)
                )
            }
        }
        return doc.copy(background = nextBg, layers = nextLayers, pages = nextPages)
    }

    fun saveProject(doc: PosterDocument, updateThumbnail: Boolean = true) {
        synchronized(saveLock) {
            runCatching {
                val safeDoc = runCatching { ensurePersistedAssets(doc) }.getOrDefault(doc)
                val json = serializeDocument(safeDoc).apply {
                    put("updatedAt", System.currentTimeMillis())
                }
                val payload = json.toString()
                val targetFile = projectFileFor(safeDoc.id)
                val tmpFile = File(projectsDir, "${safeDoc.id}_${UUID.randomUUID().toString().take(6)}.json.tmp")
                tmpFile.writeText(payload)
                if (!tmpFile.renameTo(targetFile)) {
                    targetFile.writeText(payload)
                    tmpFile.delete()
                }
                if (updateThumbnail) {
                    renderThumbnailToFile(safeDoc, thumbFileFor(safeDoc.id))
                }
            }
        }
    }

    fun deleteProject(id: String) {
        runCatching {
            projectFileFor(id).delete()
            thumbFileFor(id).delete()
        }
    }

    fun duplicateProject(id: String): PosterDocument? {
        val original = loadProject(id) ?: return null
        val copy = original.copy(
            id = "proj_${UUID.randomUUID().toString().take(8)}",
            title = "${original.title} Copy"
        )
        saveProject(copy, updateThumbnail = true)
        return copy
    }

    fun renameProject(id: String, newTitle: String) {
        val doc = loadProject(id) ?: return
        val cleaned = newTitle.trim().ifBlank { "Untitled Design" }
        saveProject(doc.copy(title = cleaned), updateThumbnail = false)
    }

    fun createBlankProject(title: String, width: Int, height: Int, darkCanvas: Boolean = true): PosterDocument {
        val safeW = width.coerceIn(64, 4000)
        val safeH = height.coerceIn(64, 4000)
        val doc = PosterDocument(
            id = "proj_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifBlank { "Untitled Design" },
            width = safeW,
            height = safeH,
            background = if (darkCanvas) {
                PosterBackground(
                    type = BackgroundType.GRADIENT,
                    gradientStart = 0xFF0F172A,
                    gradientMid = 0xFF1E293B,
                    gradientEnd = 0xFF090B10,
                    gradientAngle = 135f,
                    grainAmount = 0.08f,
                    vignetteAmount = 0.14f
                )
            } else {
                PosterBackground(
                    type = BackgroundType.SOLID,
                    solidColor = 0xFFF8F6F1,
                    grainAmount = 0.04f,
                    vignetteAmount = 0.04f
                )
            },
            layers = listOf(
                TextLayer(
                    name = "Headline",
                    x = safeW * 0.1f,
                    y = safeH * 0.38f,
                    width = safeW * 0.8f,
                    height = (safeH * 0.18f).coerceAtLeast(60f),
                    text = "YOUR DESIGN\nTITLE",
                    fontStyle = FontStylePreset.DISPLAY_BOLD,
                    fontSize = (minOf(safeW, safeH) * 0.095f).coerceIn(18f, 160f),
                    textColor = if (darkCanvas) 0xFFFFFFFF else 0xFF0F172A,
                    alignment = TextAlignOption.CENTER,
                    lineHeightMultiplier = 0.98f
                )
            )
        )
        saveProject(doc, updateThumbnail = true)
        return doc
    }

    fun createFromTemplate(spec: TemplateSpec): PosterDocument {
        val base = spec.builder()
        val copy = base.copy(id = "proj_${UUID.randomUUID().toString().take(8)}")
        saveProject(copy, updateThumbnail = true)
        return copy
    }

    fun loadThumbnailBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        return runCatching {
            val file = File(path)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        }.getOrNull()
    }

    fun renderThumbnailToFile(doc: PosterDocument, outFile: File) {
        runCatching {
            val targetW = 360
            val ratio = doc.height.toFloat() / doc.width.toFloat().coerceAtLeast(1f)
            val targetH = (targetW * ratio).toInt().coerceIn(140, 640)
            val scaleX = targetW.toFloat() / doc.width.toFloat().coerceAtLeast(1f)
            val scaleY = targetH.toFloat() / doc.height.toFloat().coerceAtLeast(1f)

            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.scale(scaleX, scaleY)
            PosterRenderer.drawDocument(appContext, canvas, doc, forExport = false, maxExportDim = 720)

            outFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            FileOutputStream(outFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            bmp.recycle()
        }
    }

    private fun migrateLegacyIfNeeded() {
        val legacy = File(appContext.filesDir, "forma_studio_last_doc.json")
        if (legacy.exists()) {
            runCatching {
                val doc = deserializeDocument(JSONObject(legacy.readText()))
                val migrated = doc.copy(id = "proj_${UUID.randomUUID().toString().take(8)}")
                saveProject(migrated, updateThumbnail = true)
                legacy.delete()
            }
        }
    }

    private fun projectFileFor(id: String): File = File(projectsDir, "$id.json")
    private fun thumbFileFor(id: String): File = File(thumbsDir, "$id.jpg")

    private fun serializeStops(stops: List<GradientStop>): JSONArray = JSONArray().apply {
        stops.forEach { stop ->
            put(JSONObject().apply {
                put("color", stop.color)
                put("position", stop.position.toDouble())
            })
        }
    }

    private fun deserializeStops(arr: JSONArray?): List<GradientStop> {
        if (arr == null || arr.length() == 0) return emptyList()
        val list = mutableListOf<GradientStop>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(GradientStop(o.optLong("color", 0xFFFFFFFF), o.optDouble("position", 0.0).toFloat()))
        }
        return list
    }

    private fun serializeFillSpec(spec: FillSpec): JSONObject = JSONObject().apply {
        put("mode", spec.mode.name)
        put("solidColor", spec.solidColor)
        put("gradientType", spec.gradientType.name)
        put("gradientAngle", spec.gradientAngle.toDouble())
        put("gradientStops", serializeStops(spec.gradientStops))
        spec.textureUri?.let { put("textureUri", it) }
        spec.textureResName?.let { put("textureResName", it) }
        put("textureScale", spec.textureScale.toDouble())
        put("patternKind", spec.patternKind.name)
        put("patternColor1", spec.patternColor1)
        put("patternColor2", spec.patternColor2)
        put("patternScale", spec.patternScale.toDouble())
    }

    private fun deserializeFillSpec(obj: JSONObject): FillSpec {
        val stops = deserializeStops(obj.optJSONArray("gradientStops"))
        return FillSpec(
            mode = runCatching { FillMode.valueOf(obj.optString("mode", FillMode.SOLID.name)) }.getOrDefault(FillMode.SOLID),
            solidColor = obj.optLong("solidColor", 0xFFFFFFFF),
            gradientType = runCatching { GradientType.valueOf(obj.optString("gradientType", GradientType.LINEAR.name)) }.getOrDefault(GradientType.LINEAR),
            gradientAngle = obj.optDouble("gradientAngle", 135.0).toFloat(),
            gradientStops = if (stops.size >= 2) stops else listOf(GradientStop(0xFFFDE047, 0f), GradientStop(0xFFEA580C, 1f)),
            textureUri = obj.optString("textureUri").ifBlank { null },
            textureResName = obj.optString("textureResName").ifBlank { null },
            textureScale = obj.optDouble("textureScale", 1.0).toFloat(),
            patternKind = runCatching { PatternKind.valueOf(obj.optString("patternKind", PatternKind.DOTS.name)) }.getOrDefault(PatternKind.DOTS),
            patternColor1 = obj.optLong("patternColor1", 0xFF2563EB),
            patternColor2 = obj.optLong("patternColor2", 0xFFFFFFFF),
            patternScale = obj.optDouble("patternScale", 1.0).toFloat()
        )
    }

    private fun serializeOutlines(list: List<ShapeOutline>): JSONArray = JSONArray().apply {
        list.forEach { o ->
            put(JSONObject().apply {
                put("color", o.color)
                put("width", o.width.toDouble())
                put("style", o.style.name)
                put("gap", o.gap.toDouble())
            })
        }
    }

    private fun deserializeOutlines(arr: JSONArray?): List<ShapeOutline> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    ShapeOutline(
                        color = o.optLong("color", 0xFFFFFFFF),
                        width = o.optDouble("width", 6.0).toFloat(),
                        style = runCatching { OutlineDashStyle.valueOf(o.optString("style", OutlineDashStyle.SOLID.name)) }
                            .getOrDefault(OutlineDashStyle.SOLID),
                        gap = o.optDouble("gap", 1.5).toFloat()
                    )
                )
            }
        }
    }

    private fun serializeColorRemovals(list: List<ColorRemovalRule>): JSONArray = JSONArray().apply {
        list.forEach { r ->
            put(JSONObject().apply {
                put("id", r.id)
                put("color", r.color)
                put("tolerance", r.tolerance.toDouble())
                put("softness", r.softness.toDouble())
            })
        }
    }

    private fun deserializeColorRemovals(arr: JSONArray?): List<ColorRemovalRule> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    ColorRemovalRule(
                        id = o.optString("id", UUID.randomUUID().toString().take(8)),
                        color = o.optLong("color", 0xFFFFFFFF),
                        tolerance = o.optDouble("tolerance", 28.0).toFloat(),
                        softness = o.optDouble("softness", 14.0).toFloat()
                    )
                )
            }
        }
    }

    private fun serializePoints(list: List<CustomPoint>): JSONArray = JSONArray().apply {
        list.forEach { p ->
            put(JSONObject().apply {
                put("x", p.x.toDouble())
                put("y", p.y.toDouble())
            })
        }
    }

    private fun deserializePoints(arr: JSONArray?): List<CustomPoint> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(CustomPoint(o.optDouble("x", 0.0).toFloat(), o.optDouble("y", 0.0).toFloat()))
            }
        }
    }

    private fun serializePageFx(fx: PageFx): JSONObject = JSONObject().apply {
        put("brightness", fx.brightness.toDouble())
        put("contrast", fx.contrast.toDouble())
        put("saturation", fx.saturation.toDouble())
        put("hue", fx.hue.toDouble())
        put("vignetteColor", fx.vignetteColor)
        put("applyToEverything", fx.applyToEverything)
    }

    private fun deserializePageFx(obj: JSONObject?): PageFx {
        if (obj == null) return PageFx()
        return PageFx(
            brightness = obj.optDouble("brightness", 0.0).toFloat(),
            contrast = obj.optDouble("contrast", 1.0).toFloat(),
            saturation = obj.optDouble("saturation", 1.0).toFloat(),
            hue = obj.optDouble("hue", 0.0).toFloat(),
            vignetteColor = obj.optLong("vignetteColor", 0xFF000000),
            applyToEverything = obj.optBoolean("applyToEverything", false)
        )
    }

    private fun serializeBackground(bg: PosterBackground): JSONObject = JSONObject().apply {
        put("type", bg.type.name)
        put("solidColor", bg.solidColor)
        put("gradientStart", bg.gradientStart)
        bg.gradientMid?.let { put("gradientMid", it) }
        put("gradientEnd", bg.gradientEnd)
        put("gradientAngle", bg.gradientAngle.toDouble())
        put("gradientType", bg.gradientType.name)
        if (bg.gradientStops.isNotEmpty()) {
            put("gradientStops", serializeStops(bg.gradientStops))
        }
        put("patternKind", bg.patternKind.name)
        put("patternColor1", bg.patternColor1)
        put("patternColor2", bg.patternColor2)
        put("patternScale", bg.patternScale.toDouble())
        bg.imageResName?.let { put("imageResName", it) }
        bg.customImageUri?.let { put("customImageUri", it) }
        put("photoFitMode", bg.photoFitMode.name)
        put("scrimColor", bg.scrimColor)
        put("scrimOpacity", bg.scrimOpacity.toDouble())
        put("grainAmount", bg.grainAmount.toDouble())
        put("vignetteAmount", bg.vignetteAmount.toDouble())
        put("jaaliEnabled", bg.jaaliEnabled)
        put("jaaliKind", bg.jaaliKind.name)
        put("jaaliColor", bg.jaaliColor)
        put("jaaliOpacity", bg.jaaliOpacity.toDouble())
        put("jaaliScale", bg.jaaliScale.toDouble())
        put("jaaliFadeMode", bg.jaaliFadeMode.name)
        put("jaaliBlendMode", bg.jaaliBlendMode.name)
    }

    private fun deserializeBackground(bgObj: JSONObject): PosterBackground = PosterBackground(
        type = runCatching { BackgroundType.valueOf(bgObj.getString("type")) }.getOrDefault(BackgroundType.GRADIENT),
        solidColor = bgObj.optLong("solidColor", 0xFF12141C),
        gradientStart = bgObj.optLong("gradientStart", 0xFF0F172A),
        gradientMid = if (bgObj.has("gradientMid")) bgObj.optLong("gradientMid") else null,
        gradientEnd = bgObj.optLong("gradientEnd", 0xFF090B10),
        gradientAngle = bgObj.optDouble("gradientAngle", 135.0).toFloat(),
        gradientType = runCatching { GradientType.valueOf(bgObj.optString("gradientType", GradientType.LINEAR.name)) }.getOrDefault(GradientType.LINEAR),
        gradientStops = deserializeStops(bgObj.optJSONArray("gradientStops")),
        patternKind = runCatching { PatternKind.valueOf(bgObj.optString("patternKind", PatternKind.DOTS.name)) }.getOrDefault(PatternKind.DOTS),
        patternColor1 = bgObj.optLong("patternColor1", 0xFF1E293B),
        patternColor2 = bgObj.optLong("patternColor2", 0xFF0F172A),
        patternScale = bgObj.optDouble("patternScale", 1.0).toFloat(),
        imageResName = bgObj.optString("imageResName").ifBlank { null },
        customImageUri = bgObj.optString("customImageUri").ifBlank { null },
        photoFitMode = runCatching { PhotoFitMode.valueOf(bgObj.optString("photoFitMode", PhotoFitMode.COVER.name)) }.getOrDefault(PhotoFitMode.COVER),
        scrimColor = bgObj.optLong("scrimColor", 0xFF080A0F),
        scrimOpacity = bgObj.optDouble("scrimOpacity", 0.35).toFloat(),
        grainAmount = bgObj.optDouble("grainAmount", 0.14).toFloat(),
        vignetteAmount = bgObj.optDouble("vignetteAmount", 0.25).toFloat(),
        jaaliEnabled = bgObj.optBoolean("jaaliEnabled", false),
        jaaliKind = runCatching { PatternKind.valueOf(bgObj.optString("jaaliKind", PatternKind.ISLAMIC_STAR.name)) }.getOrDefault(PatternKind.ISLAMIC_STAR),
        jaaliColor = bgObj.optLong("jaaliColor", 0xFFD4AF37),
        jaaliOpacity = bgObj.optDouble("jaaliOpacity", 0.24).toFloat(),
        jaaliScale = bgObj.optDouble("jaaliScale", 1.35).toFloat(),
        jaaliFadeMode = runCatching { JaaliFadeMode.valueOf(bgObj.optString("jaaliFadeMode", JaaliFadeMode.FULL.name)) }.getOrDefault(JaaliFadeMode.FULL),
        jaaliBlendMode = runCatching { LayerBlendMode.valueOf(bgObj.optString("jaaliBlendMode", LayerBlendMode.NORMAL.name)) }.getOrDefault(LayerBlendMode.NORMAL)
    )

    private fun serializeLayers(layers: List<PosterLayer>): JSONArray = JSONArray().apply {
        layers.forEach { layer -> put(serializeLayer(layer)) }
    }

    private fun serializeLayer(layer: PosterLayer): JSONObject {
        val obj = JSONObject().apply {
            put("id", layer.id)
            put("name", layer.name)
            put("x", layer.x.toDouble())
            put("y", layer.y.toDouble())
            put("width", layer.width.toDouble())
            put("height", layer.height.toDouble())
            put("rotation", layer.rotation.toDouble())
            put("opacity", layer.opacity.toDouble())
            put("visible", layer.visible)
            put("locked", layer.locked)
            put("blendMode", layer.blendMode.name)
            layer.blendInLayerId?.let { put("blendInLayerId", it) }
            put("flipH", layer.flipH)
            put("flipV", layer.flipV)
            put("rotX", layer.rotX.toDouble())
            put("rotY", layer.rotY.toDouble())
        }
        when (layer) {
            is TextLayer -> {
                obj.put("kind", "text")
                obj.put("text", layer.text)
                obj.put("fontStyle", layer.fontStyle.name)
                layer.customFontName?.let { obj.put("customFontName", it) }
                obj.put("fontSize", layer.fontSize.toDouble())
                obj.put("textColor", layer.textColor)
                layer.textGradientEnd?.let { obj.put("textGradientEnd", it) }
                layer.fillSpec?.let { obj.put("fillSpec", serializeFillSpec(it)) }
                obj.put("alignment", layer.alignment.name)
                obj.put("letterSpacing", layer.letterSpacing.toDouble())
                obj.put("lineHeightMultiplier", layer.lineHeightMultiplier.toDouble())
                obj.put("uppercase", layer.uppercase)
                obj.put("bold", layer.bold)
                obj.put("italic", layer.italic)
                obj.put("underline", layer.underline)
                obj.put("strikethrough", layer.strikethrough)
                obj.put("isRtl", layer.isRtl)
                obj.put("wrapWidth", layer.wrapWidth.toDouble())
                obj.put("curveAmount", layer.curveAmount.toDouble())
                obj.put("shadowEnabled", layer.shadowEnabled)
                obj.put("shadowColor", layer.shadowColor)
                obj.put("shadowOpacity", layer.shadowOpacity.toDouble())
                obj.put("shadowOffsetX", layer.shadowOffsetX.toDouble())
                obj.put("shadowOffsetY", layer.shadowOffsetY.toDouble())
                obj.put("shadowBlur", layer.shadowBlur.toDouble())
                obj.put("innerShadowEnabled", layer.innerShadowEnabled)
                obj.put("innerShadowColor", layer.innerShadowColor)
                obj.put("innerShadowOpacity", layer.innerShadowOpacity.toDouble())
                obj.put("innerShadowOffsetX", layer.innerShadowOffsetX.toDouble())
                obj.put("innerShadowOffsetY", layer.innerShadowOffsetY.toDouble())
                obj.put("innerShadowBlur", layer.innerShadowBlur.toDouble())
                obj.put("strokeWidth", layer.strokeWidth.toDouble())
                obj.put("strokeColor", layer.strokeColor)
                if (layer.borders.isNotEmpty()) {
                    obj.put("borders", JSONArray().apply {
                        layer.borders.forEach { b ->
                            put(JSONObject().apply {
                                put("color", b.color)
                                put("width", b.width.toDouble())
                            })
                        }
                    })
                }
                layer.badgeBgColor?.let { obj.put("badgeBgColor", it) }
                obj.put("boxEnabled", layer.boxEnabled)
                obj.put("boxFill", serializeFillSpec(layer.boxFill))
                obj.put("boxOpacity", layer.boxOpacity.toDouble())
                obj.put("badgeCornerRadius", layer.badgeCornerRadius.toDouble())
                obj.put("badgePadding", layer.badgePadding.toDouble())
                obj.put("extrudeEnabled", layer.extrudeEnabled)
                obj.put("extrudeDepth", layer.extrudeDepth)
                obj.put("extrudeAngle", layer.extrudeAngle.toDouble())
                obj.put("extrudeColorMode", layer.extrudeColorMode.name)
                obj.put("extrudeColor1", layer.extrudeColor1)
                obj.put("extrudeColor2", layer.extrudeColor2)
                obj.put("extrudeDarken", layer.extrudeDarken.toDouble())
                obj.put("embossEnabled", layer.embossEnabled)
                obj.put("embossIntensity", layer.embossIntensity.toDouble())
                obj.put("embossBevel", layer.embossBevel.toDouble())
                obj.put("embossHardness", layer.embossHardness.toDouble())
                obj.put("embossLightAngle", layer.embossLightAngle.toDouble())
                obj.put("embossIncludeOutline", layer.embossIncludeOutline)
                obj.put("reflectionEnabled", layer.reflectionEnabled)
                obj.put("reflectionGap", layer.reflectionGap.toDouble())
                obj.put("reflectionLength", layer.reflectionLength.toDouble())
                obj.put("reflectionStrength", layer.reflectionStrength.toDouble())
                obj.put("fadeEnabled", layer.fadeEnabled)
                obj.put("fadeFrom", layer.fadeFrom.toDouble())
                obj.put("fadeTo", layer.fadeTo.toDouble())
                if (layer.repeatFrame.enabled || layer.repeatFrame.edgeDistance > 0f) {
                    obj.put("repeatFrame", JSONObject().apply {
                        put("enabled", layer.repeatFrame.enabled)
                        put("thickness", layer.repeatFrame.thickness.toDouble())
                        put("gap", layer.repeatFrame.gap.toDouble())
                        put("edgeDistance", layer.repeatFrame.edgeDistance.toDouble())
                        put("flipInside", layer.repeatFrame.flipInside)
                        put("cornerRadius", layer.repeatFrame.cornerRadius.toDouble())
                        put("roundTL", layer.repeatFrame.roundTL)
                        put("roundTR", layer.repeatFrame.roundTR)
                        put("roundBR", layer.repeatFrame.roundBR)
                        put("roundBL", layer.repeatFrame.roundBL)
                    })
                }
            }
            is ShapeLayer -> {
                obj.put("kind", "shape")
                obj.put("shapeKind", layer.shapeKind.name)
                obj.put("fillColor", layer.fillColor)
                obj.put("fillEnabled", layer.fillEnabled)
                layer.fillSpec?.let { obj.put("fillSpec", serializeFillSpec(it)) }
                obj.put("strokeColor", layer.strokeColor)
                obj.put("strokeWidth", layer.strokeWidth.toDouble())
                if (layer.outlines.isNotEmpty()) obj.put("outlines", serializeOutlines(layer.outlines))
                obj.put("cornerRadius", layer.cornerRadius.toDouble())
                layer.cornerTL?.let { obj.put("cornerTL", it.toDouble()) }
                layer.cornerTR?.let { obj.put("cornerTR", it.toDouble()) }
                layer.cornerBR?.let { obj.put("cornerBR", it.toDouble()) }
                layer.cornerBL?.let { obj.put("cornerBL", it.toDouble()) }
                obj.put("starPoints", layer.starPoints)
                obj.put("starInnerRatio", layer.starInnerRatio.toDouble())
                obj.put("shadowEnabled", layer.shadowEnabled)
                obj.put("shadowColor", layer.shadowColor)
                obj.put("shadowBlur", layer.shadowBlur.toDouble())
                obj.put("blurKind", layer.blurKind.name)
                obj.put("blurAmount", layer.blurAmount.toDouble())
                obj.put("blurAngle", layer.blurAngle.toDouble())
                if (layer.colorRemovals.isNotEmpty()) obj.put("colorRemovals", serializeColorRemovals(layer.colorRemovals))
                if (layer.customPoints.isNotEmpty()) obj.put("customPoints", serializePoints(layer.customPoints))
                obj.put("customSmooth", layer.customSmooth)
                obj.put("customClosed", layer.customClosed)
            }
            is ImageLayer -> {
                obj.put("kind", "image")
                layer.imageResName?.let { obj.put("imageResName", it) }
                layer.customImageUri?.let { obj.put("customImageUri", it) }
                layer.originalImageUri?.let { obj.put("originalImageUri", it) }
                obj.put("cornerRadius", layer.cornerRadius.toDouble())
                obj.put("cropLeft", layer.cropLeft.toDouble())
                obj.put("cropTop", layer.cropTop.toDouble())
                obj.put("cropRight", layer.cropRight.toDouble())
                obj.put("cropBottom", layer.cropBottom.toDouble())
                obj.put("brightness", layer.brightness.toDouble())
                obj.put("contrast", layer.contrast.toDouble())
                obj.put("saturation", layer.saturation.toDouble())
                obj.put("warmth", layer.warmth.toDouble())
                obj.put("hue", layer.hue.toDouble())
                obj.put("grayscale", layer.grayscale.toDouble())
                obj.put("sepia", layer.sepia.toDouble())
                layer.tintColor?.let { obj.put("tintColor", it) }
                obj.put("tintStrength", layer.tintStrength.toDouble())
                obj.put("blurKind", layer.blurKind.name)
                obj.put("blurAmount", layer.blurAmount.toDouble())
                obj.put("blurAngle", layer.blurAngle.toDouble())
                obj.put("borderWidth", layer.borderWidth.toDouble())
                obj.put("borderColor", layer.borderColor)
                if (layer.outlines.isNotEmpty()) obj.put("outlines", serializeOutlines(layer.outlines))
                obj.put("outlineMode", layer.outlineMode.name)
                obj.put("repeatFrame", JSONObject().apply {
                    put("enabled", layer.repeatFrame.enabled)
                    put("thickness", layer.repeatFrame.thickness.toDouble())
                    put("gap", layer.repeatFrame.gap.toDouble())
                    put("edgeDistance", layer.repeatFrame.edgeDistance.toDouble())
                    put("flipInside", layer.repeatFrame.flipInside)
                    put("cornerRadius", layer.repeatFrame.cornerRadius.toDouble())
                    put("roundTL", layer.repeatFrame.roundTL)
                    put("roundTR", layer.repeatFrame.roundTR)
                    put("roundBR", layer.repeatFrame.roundBR)
                    put("roundBL", layer.repeatFrame.roundBL)
                })
                if (layer.colorRemovals.isNotEmpty()) obj.put("colorRemovals", serializeColorRemovals(layer.colorRemovals))
                obj.put("shadowEnabled", layer.shadowEnabled)
                obj.put("shadowColor", layer.shadowColor)
                obj.put("shadowOpacity", layer.shadowOpacity.toDouble())
                obj.put("shadowOffsetX", layer.shadowOffsetX.toDouble())
                obj.put("shadowOffsetY", layer.shadowOffsetY.toDouble())
                obj.put("shadowBlur", layer.shadowBlur.toDouble())
                if (layer.mergedChildren.isNotEmpty()) obj.put("mergedChildren", serializeLayers(layer.mergedChildren))
            }
            is SvgLayer -> {
                obj.put("kind", "svg")
                layer.assetPath?.let { obj.put("assetPath", it) }
                layer.customSvgContent?.let { obj.put("customSvgContent", it) }
                layer.tintColor?.let { obj.put("tintColor", it) }
                layer.gradientEndColor?.let { obj.put("gradientEndColor", it) }
                obj.put("shadowEnabled", layer.shadowEnabled)
                obj.put("shadowColor", layer.shadowColor)
                obj.put("shadowBlur", layer.shadowBlur.toDouble())
                if (layer.repeatFrame.enabled || layer.repeatFrame.edgeDistance > 0f) {
                    obj.put("repeatFrame", JSONObject().apply {
                        put("enabled", layer.repeatFrame.enabled)
                        put("thickness", layer.repeatFrame.thickness.toDouble())
                        put("gap", layer.repeatFrame.gap.toDouble())
                        put("edgeDistance", layer.repeatFrame.edgeDistance.toDouble())
                        put("flipInside", layer.repeatFrame.flipInside)
                        put("cornerRadius", layer.repeatFrame.cornerRadius.toDouble())
                        put("roundTL", layer.repeatFrame.roundTL)
                        put("roundTR", layer.repeatFrame.roundTR)
                        put("roundBR", layer.repeatFrame.roundBR)
                        put("roundBL", layer.repeatFrame.roundBL)
                    })
                }
            }
            is GroupLayer -> {
                obj.put("kind", "group")
                obj.put("children", serializeLayers(layer.children))
                if (layer.outlines.isNotEmpty()) obj.put("outlines", serializeOutlines(layer.outlines))
                obj.put("outlineMode", layer.outlineMode.name)
                obj.put("shadowEnabled", layer.shadowEnabled)
                obj.put("shadowColor", layer.shadowColor)
                obj.put("shadowBlur", layer.shadowBlur.toDouble())
                obj.put("shadowOffsetX", layer.shadowOffsetX.toDouble())
                obj.put("shadowOffsetY", layer.shadowOffsetY.toDouble())
                obj.put("blurKind", layer.blurKind.name)
                obj.put("blurAmount", layer.blurAmount.toDouble())
                obj.put("blurAngle", layer.blurAngle.toDouble())
                if (layer.colorRemovals.isNotEmpty()) obj.put("colorRemovals", serializeColorRemovals(layer.colorRemovals))
            }
            is PaintLayer -> {
                obj.put("kind", "paint")
                obj.put("strokes", JSONArray().apply {
                    layer.strokes.forEach { st ->
                        put(JSONObject().apply {
                            put("color", st.color)
                            put("size", st.size.toDouble())
                            put("opacity", st.opacity.toDouble())
                            put("isEraser", st.isEraser)
                            put("points", serializePoints(st.points))
                        })
                    }
                })
            }
        }
        return obj
    }

    private fun deserializeLayers(layersArr: JSONArray?): List<PosterLayer> {
        if (layersArr == null) return emptyList()
        val layers = mutableListOf<PosterLayer>()
        for (i in 0 until layersArr.length()) {
            val obj = layersArr.optJSONObject(i) ?: continue
            deserializeLayer(obj)?.let { layers.add(it) }
        }
        return layers
    }

    private fun deserializeLayer(obj: JSONObject): PosterLayer? {
        val blendMode = runCatching {
            LayerBlendMode.valueOf(obj.optString("blendMode", LayerBlendMode.NORMAL.name))
        }.getOrDefault(LayerBlendMode.NORMAL)
        val blendInId = obj.optString("blendInLayerId").ifBlank { null }
        val flipH = obj.optBoolean("flipH", false)
        val flipV = obj.optBoolean("flipV", false)
        val rotX = obj.optDouble("rotX", 0.0).toFloat()
        val rotY = obj.optDouble("rotY", 0.0).toFloat()

        return when (obj.optString("kind")) {
            "text" -> {
                val bordersArr = obj.optJSONArray("borders")
                val borders = mutableListOf<TextBorder>()
                if (bordersArr != null) {
                    for (bIdx in 0 until bordersArr.length()) {
                        val bo = bordersArr.optJSONObject(bIdx) ?: continue
                        borders.add(
                            TextBorder(
                                color = bo.optLong("color", 0xFF000000),
                                width = bo.optDouble("width", 6.0).toFloat()
                            )
                        )
                    }
                }
                val parsedFill = obj.optJSONObject("fillSpec")?.let { deserializeFillSpec(it) }
                val parsedBoxFill = obj.optJSONObject("boxFill")?.let { deserializeFillSpec(it) }
                    ?: FillSpec(mode = FillMode.SOLID, solidColor = obj.optLong("badgeBgColor", 0xFF2563EB))
                val trf = obj.optJSONObject("repeatFrame")
                val textRepeatFrame = if (trf != null) {
                    ImageRepeatFrame(
                        enabled = trf.optBoolean("enabled", false),
                        thickness = trf.optDouble("thickness", 64.0).toFloat(),
                        gap = trf.optDouble("gap", 0.0).toFloat(),
                        edgeDistance = trf.optDouble("edgeDistance", 0.0).toFloat(),
                        flipInside = trf.optBoolean("flipInside", false),
                        cornerRadius = trf.optDouble("cornerRadius", 0.0).toFloat(),
                        roundTL = trf.optBoolean("roundTL", true),
                        roundTR = trf.optBoolean("roundTR", true),
                        roundBR = trf.optBoolean("roundBR", true),
                        roundBL = trf.optBoolean("roundBL", true)
                    )
                } else ImageRepeatFrame()
                TextLayer(
                    id = obj.getString("id"),
                    name = obj.optString("name", "Text"),
                    x = obj.getDouble("x").toFloat(),
                    y = obj.getDouble("y").toFloat(),
                    width = obj.getDouble("width").toFloat(),
                    height = obj.getDouble("height").toFloat(),
                    rotation = obj.optDouble("rotation", 0.0).toFloat(),
                    opacity = obj.optDouble("opacity", 1.0).toFloat(),
                    visible = obj.optBoolean("visible", true),
                    locked = obj.optBoolean("locked", false),
                    blendMode = blendMode,
                    blendInLayerId = blendInId,
                    flipH = flipH,
                    flipV = flipV,
                    rotX = rotX,
                    rotY = rotY,
                    text = obj.optString("text", ""),
                    fontStyle = runCatching { FontStylePreset.valueOf(obj.getString("fontStyle")) }.getOrDefault(FontStylePreset.DISPLAY_BOLD),
                    customFontName = obj.optString("customFontName").ifBlank { null },
                    fontSize = obj.optDouble("fontSize", 64.0).toFloat(),
                    textColor = obj.optLong("textColor", 0xFFFFFFFF),
                    textGradientEnd = if (obj.has("textGradientEnd")) obj.optLong("textGradientEnd") else null,
                    fillSpec = parsedFill,
                    alignment = runCatching { TextAlignOption.valueOf(obj.getString("alignment")) }.getOrDefault(TextAlignOption.LEFT),
                    letterSpacing = obj.optDouble("letterSpacing", 0.0).toFloat(),
                    lineHeightMultiplier = obj.optDouble("lineHeightMultiplier", 1.1).toFloat(),
                    uppercase = obj.optBoolean("uppercase", false),
                    bold = obj.optBoolean("bold", false),
                    italic = obj.optBoolean("italic", false),
                    underline = obj.optBoolean("underline", false),
                    strikethrough = obj.optBoolean("strikethrough", false),
                    isRtl = obj.optBoolean("isRtl", false),
                    wrapWidth = obj.optDouble("wrapWidth", 0.0).toFloat(),
                    curveAmount = obj.optDouble("curveAmount", 0.0).toFloat(),
                    shadowEnabled = obj.optBoolean("shadowEnabled", false),
                    shadowColor = obj.optLong("shadowColor", 0xAA000000),
                    shadowOpacity = obj.optDouble("shadowOpacity", 0.7).toFloat(),
                    shadowOffsetX = obj.optDouble("shadowOffsetX", 0.0).toFloat(),
                    shadowOffsetY = obj.optDouble("shadowOffsetY", 8.0).toFloat(),
                    shadowBlur = obj.optDouble("shadowBlur", 18.0).toFloat(),
                    innerShadowEnabled = obj.optBoolean("innerShadowEnabled", false),
                    innerShadowColor = obj.optLong("innerShadowColor", 0xFF000000),
                    innerShadowOpacity = obj.optDouble("innerShadowOpacity", 0.65).toFloat(),
                    innerShadowOffsetX = obj.optDouble("innerShadowOffsetX", 4.0).toFloat(),
                    innerShadowOffsetY = obj.optDouble("innerShadowOffsetY", 6.0).toFloat(),
                    innerShadowBlur = obj.optDouble("innerShadowBlur", 10.0).toFloat(),
                    strokeWidth = obj.optDouble("strokeWidth", 0.0).toFloat(),
                    strokeColor = obj.optLong("strokeColor", 0xFF000000),
                    borders = borders,
                    badgeBgColor = if (obj.has("badgeBgColor")) obj.optLong("badgeBgColor") else null,
                    boxEnabled = obj.optBoolean("boxEnabled", false),
                    boxFill = parsedBoxFill,
                    boxOpacity = obj.optDouble("boxOpacity", 1.0).toFloat(),
                    badgeCornerRadius = obj.optDouble("badgeCornerRadius", 18.0).toFloat(),
                    badgePadding = obj.optDouble("badgePadding", 20.0).toFloat(),
                    extrudeEnabled = obj.optBoolean("extrudeEnabled", false),
                    extrudeDepth = obj.optInt("extrudeDepth", 18),
                    extrudeAngle = obj.optDouble("extrudeAngle", 135.0).toFloat(),
                    extrudeColorMode = runCatching {
                        ExtrudeColorMode.valueOf(obj.optString("extrudeColorMode", ExtrudeColorMode.AUTO_SHADED.name))
                    }.getOrDefault(ExtrudeColorMode.AUTO_SHADED),
                    extrudeColor1 = obj.optLong("extrudeColor1", 0xFF1E293B),
                    extrudeColor2 = obj.optLong("extrudeColor2", 0xFF0F172A),
                    extrudeDarken = obj.optDouble("extrudeDarken", 45.0).toFloat(),
                    embossEnabled = obj.optBoolean("embossEnabled", false),
                    embossIntensity = obj.optDouble("embossIntensity", 0.65).toFloat(),
                    embossBevel = obj.optDouble("embossBevel", 5.0).toFloat(),
                    embossHardness = obj.optDouble("embossHardness", 0.55).toFloat(),
                    embossLightAngle = obj.optDouble("embossLightAngle", 315.0).toFloat(),
                    embossIncludeOutline = obj.optBoolean("embossIncludeOutline", false),
                    reflectionEnabled = obj.optBoolean("reflectionEnabled", false),
                    reflectionGap = obj.optDouble("reflectionGap", 8.0).toFloat(),
                    reflectionLength = obj.optDouble("reflectionLength", 0.55).toFloat(),
                    reflectionStrength = obj.optDouble("reflectionStrength", 0.45).toFloat(),
                    fadeEnabled = obj.optBoolean("fadeEnabled", false),
                    fadeFrom = obj.optDouble("fadeFrom", 0.45).toFloat(),
                    fadeTo = obj.optDouble("fadeTo", 1.0).toFloat(),
                    repeatFrame = textRepeatFrame
                )
            }
            "shape" -> ShapeLayer(
                id = obj.getString("id"),
                name = obj.optString("name", "Shape"),
                x = obj.getDouble("x").toFloat(),
                y = obj.getDouble("y").toFloat(),
                width = obj.getDouble("width").toFloat(),
                height = obj.getDouble("height").toFloat(),
                rotation = obj.optDouble("rotation", 0.0).toFloat(),
                opacity = obj.optDouble("opacity", 1.0).toFloat(),
                visible = obj.optBoolean("visible", true),
                locked = obj.optBoolean("locked", false),
                blendMode = blendMode,
                blendInLayerId = blendInId,
                flipH = flipH,
                flipV = flipV,
                rotX = rotX,
                rotY = rotY,
                shapeKind = runCatching { ShapeKind.valueOf(obj.getString("shapeKind")) }.getOrDefault(ShapeKind.ROUNDED_RECT),
                fillColor = obj.optLong("fillColor", 0xFF2563EB),
                fillEnabled = obj.optBoolean("fillEnabled", true),
                fillSpec = obj.optJSONObject("fillSpec")?.let { deserializeFillSpec(it) },
                strokeColor = obj.optLong("strokeColor", 0xFFFFFFFF),
                strokeWidth = obj.optDouble("strokeWidth", 0.0).toFloat(),
                outlines = deserializeOutlines(obj.optJSONArray("outlines")),
                cornerRadius = obj.optDouble("cornerRadius", 28.0).toFloat(),
                cornerTL = if (obj.has("cornerTL")) obj.optDouble("cornerTL").toFloat() else null,
                cornerTR = if (obj.has("cornerTR")) obj.optDouble("cornerTR").toFloat() else null,
                cornerBR = if (obj.has("cornerBR")) obj.optDouble("cornerBR").toFloat() else null,
                cornerBL = if (obj.has("cornerBL")) obj.optDouble("cornerBL").toFloat() else null,
                starPoints = obj.optInt("starPoints", 5),
                starInnerRatio = obj.optDouble("starInnerRatio", 0.45).toFloat(),
                shadowEnabled = obj.optBoolean("shadowEnabled", false),
                shadowColor = obj.optLong("shadowColor", 0x88000000),
                shadowBlur = obj.optDouble("shadowBlur", 22.0).toFloat(),
                blurKind = runCatching { BlurKind.valueOf(obj.optString("blurKind", BlurKind.NONE.name)) }.getOrDefault(BlurKind.NONE),
                blurAmount = obj.optDouble("blurAmount", 0.0).toFloat(),
                blurAngle = obj.optDouble("blurAngle", 0.0).toFloat(),
                colorRemovals = deserializeColorRemovals(obj.optJSONArray("colorRemovals")),
                customPoints = deserializePoints(obj.optJSONArray("customPoints")),
                customSmooth = obj.optBoolean("customSmooth", false),
                customClosed = obj.optBoolean("customClosed", true)
            )
            "image" -> {
                val rf = obj.optJSONObject("repeatFrame")
                val repeatFrame = if (rf != null) {
                    ImageRepeatFrame(
                        enabled = rf.optBoolean("enabled", false),
                        thickness = rf.optDouble("thickness", 90.0).toFloat(),
                        gap = rf.optDouble("gap", 0.0).toFloat(),
                        edgeDistance = rf.optDouble("edgeDistance", 0.0).toFloat(),
                        flipInside = rf.optBoolean("flipInside", false),
                        cornerRadius = rf.optDouble("cornerRadius", 0.0).toFloat(),
                        roundTL = rf.optBoolean("roundTL", true),
                        roundTR = rf.optBoolean("roundTR", true),
                        roundBR = rf.optBoolean("roundBR", true),
                        roundBL = rf.optBoolean("roundBL", true)
                    )
                } else ImageRepeatFrame()
                ImageLayer(
                    id = obj.getString("id"),
                    name = obj.optString("name", "Photo"),
                    x = obj.getDouble("x").toFloat(),
                    y = obj.getDouble("y").toFloat(),
                    width = obj.getDouble("width").toFloat(),
                    height = obj.getDouble("height").toFloat(),
                    rotation = obj.optDouble("rotation", 0.0).toFloat(),
                    opacity = obj.optDouble("opacity", 1.0).toFloat(),
                    visible = obj.optBoolean("visible", true),
                    locked = obj.optBoolean("locked", false),
                    blendMode = blendMode,
                    blendInLayerId = blendInId,
                    flipH = flipH,
                    flipV = flipV,
                    rotX = rotX,
                    rotY = rotY,
                    imageResName = obj.optString("imageResName").ifBlank { null },
                    customImageUri = obj.optString("customImageUri").ifBlank { null },
                    originalImageUri = obj.optString("originalImageUri").ifBlank { null },
                    cornerRadius = obj.optDouble("cornerRadius", 0.0).toFloat(),
                    cropLeft = obj.optDouble("cropLeft", 0.0).toFloat(),
                    cropTop = obj.optDouble("cropTop", 0.0).toFloat(),
                    cropRight = obj.optDouble("cropRight", 0.0).toFloat(),
                    cropBottom = obj.optDouble("cropBottom", 0.0).toFloat(),
                    brightness = obj.optDouble("brightness", 0.0).toFloat(),
                    contrast = obj.optDouble("contrast", 1.0).toFloat(),
                    saturation = obj.optDouble("saturation", 1.0).toFloat(),
                    warmth = obj.optDouble("warmth", 0.0).toFloat(),
                    hue = obj.optDouble("hue", 0.0).toFloat(),
                    grayscale = obj.optDouble("grayscale", 0.0).toFloat(),
                    sepia = obj.optDouble("sepia", 0.0).toFloat(),
                    tintColor = if (obj.has("tintColor")) obj.optLong("tintColor") else null,
                    tintStrength = obj.optDouble("tintStrength", 0.0).toFloat(),
                    blurKind = runCatching { BlurKind.valueOf(obj.optString("blurKind", BlurKind.NONE.name)) }.getOrDefault(BlurKind.NONE),
                    blurAmount = obj.optDouble("blurAmount", 0.0).toFloat(),
                    blurAngle = obj.optDouble("blurAngle", 0.0).toFloat(),
                    borderWidth = obj.optDouble("borderWidth", 0.0).toFloat(),
                    borderColor = obj.optLong("borderColor", 0xFFFFFFFF),
                    outlines = deserializeOutlines(obj.optJSONArray("outlines")),
                    outlineMode = runCatching { ImageOutlineMode.valueOf(obj.optString("outlineMode", ImageOutlineMode.AUTO.name)) }.getOrDefault(ImageOutlineMode.AUTO),
                    repeatFrame = repeatFrame,
                    colorRemovals = deserializeColorRemovals(obj.optJSONArray("colorRemovals")),
                    shadowEnabled = obj.optBoolean("shadowEnabled", false),
                    shadowColor = obj.optLong("shadowColor", 0xAA000000),
                    shadowOpacity = obj.optDouble("shadowOpacity", 0.65).toFloat(),
                    shadowOffsetX = obj.optDouble("shadowOffsetX", 0.0).toFloat(),
                    shadowOffsetY = obj.optDouble("shadowOffsetY", 10.0).toFloat(),
                    shadowBlur = obj.optDouble("shadowBlur", 20.0).toFloat(),
                    mergedChildren = deserializeLayers(obj.optJSONArray("mergedChildren"))
                )
            }
            "svg" -> {
                val srf = obj.optJSONObject("repeatFrame")
                val svgRepeatFrame = if (srf != null) {
                    ImageRepeatFrame(
                        enabled = srf.optBoolean("enabled", false),
                        thickness = srf.optDouble("thickness", 90.0).toFloat(),
                        gap = srf.optDouble("gap", 0.0).toFloat(),
                        edgeDistance = srf.optDouble("edgeDistance", 0.0).toFloat(),
                        flipInside = srf.optBoolean("flipInside", false),
                        cornerRadius = srf.optDouble("cornerRadius", 0.0).toFloat(),
                        roundTL = srf.optBoolean("roundTL", true),
                        roundTR = srf.optBoolean("roundTR", true),
                        roundBR = srf.optBoolean("roundBR", true),
                        roundBL = srf.optBoolean("roundBL", true)
                    )
                } else ImageRepeatFrame()
                SvgLayer(
                    id = obj.getString("id"),
                    name = obj.optString("name", "Vector SVG"),
                    x = obj.getDouble("x").toFloat(),
                    y = obj.getDouble("y").toFloat(),
                    width = obj.getDouble("width").toFloat(),
                    height = obj.getDouble("height").toFloat(),
                    rotation = obj.optDouble("rotation", 0.0).toFloat(),
                    opacity = obj.optDouble("opacity", 1.0).toFloat(),
                    visible = obj.optBoolean("visible", true),
                    locked = obj.optBoolean("locked", false),
                    blendMode = blendMode,
                    blendInLayerId = blendInId,
                    flipH = flipH,
                    flipV = flipV,
                    rotX = rotX,
                    rotY = rotY,
                    assetPath = obj.optString("assetPath").ifBlank { null },
                    customSvgContent = obj.optString("customSvgContent").ifBlank { null },
                    tintColor = if (obj.has("tintColor")) obj.optLong("tintColor") else null,
                    gradientEndColor = if (obj.has("gradientEndColor")) obj.optLong("gradientEndColor") else null,
                    shadowEnabled = obj.optBoolean("shadowEnabled", false),
                    shadowColor = obj.optLong("shadowColor", 0xAA000000),
                    shadowBlur = obj.optDouble("shadowBlur", 18.0).toFloat(),
                    repeatFrame = svgRepeatFrame
                )
            }
            "group" -> GroupLayer(
                id = obj.getString("id"),
                name = obj.optString("name", "Group"),
                x = obj.getDouble("x").toFloat(),
                y = obj.getDouble("y").toFloat(),
                width = obj.getDouble("width").toFloat(),
                height = obj.getDouble("height").toFloat(),
                rotation = obj.optDouble("rotation", 0.0).toFloat(),
                opacity = obj.optDouble("opacity", 1.0).toFloat(),
                visible = obj.optBoolean("visible", true),
                locked = obj.optBoolean("locked", false),
                blendMode = blendMode,
                blendInLayerId = blendInId,
                flipH = flipH,
                flipV = flipV,
                rotX = rotX,
                rotY = rotY,
                children = deserializeLayers(obj.optJSONArray("children")),
                outlines = deserializeOutlines(obj.optJSONArray("outlines")),
                outlineMode = runCatching { ImageOutlineMode.valueOf(obj.optString("outlineMode", ImageOutlineMode.AUTO.name)) }.getOrDefault(ImageOutlineMode.AUTO),
                shadowEnabled = obj.optBoolean("shadowEnabled", false),
                shadowColor = obj.optLong("shadowColor", 0xAA000000),
                shadowBlur = obj.optDouble("shadowBlur", 18.0).toFloat(),
                shadowOffsetX = obj.optDouble("shadowOffsetX", 0.0).toFloat(),
                shadowOffsetY = obj.optDouble("shadowOffsetY", 8.0).toFloat(),
                blurKind = runCatching { BlurKind.valueOf(obj.optString("blurKind", BlurKind.NONE.name)) }.getOrDefault(BlurKind.NONE),
                blurAmount = obj.optDouble("blurAmount", 0.0).toFloat(),
                blurAngle = obj.optDouble("blurAngle", 0.0).toFloat(),
                colorRemovals = deserializeColorRemovals(obj.optJSONArray("colorRemovals"))
            )
            "paint" -> {
                val stArr = obj.optJSONArray("strokes")
                val strokes = buildList {
                    if (stArr != null) {
                        for (sIdx in 0 until stArr.length()) {
                            val so = stArr.optJSONObject(sIdx) ?: continue
                            add(
                                PaintStroke(
                                    points = deserializePoints(so.optJSONArray("points")),
                                    color = so.optLong("color", 0xFFFFFFFF),
                                    size = so.optDouble("size", 18.0).toFloat(),
                                    opacity = so.optDouble("opacity", 1.0).toFloat(),
                                    isEraser = so.optBoolean("isEraser", false)
                                )
                            )
                        }
                    }
                }
                PaintLayer(
                    id = obj.getString("id"),
                    name = obj.optString("name", "Paint Layer"),
                    x = obj.optDouble("x", 0.0).toFloat(),
                    y = obj.optDouble("y", 0.0).toFloat(),
                    width = obj.getDouble("width").toFloat(),
                    height = obj.getDouble("height").toFloat(),
                    rotation = obj.optDouble("rotation", 0.0).toFloat(),
                    opacity = obj.optDouble("opacity", 1.0).toFloat(),
                    visible = obj.optBoolean("visible", true),
                    locked = obj.optBoolean("locked", false),
                    blendMode = blendMode,
                    blendInLayerId = blendInId,
                    flipH = flipH,
                    flipV = flipV,
                    rotX = rotX,
                    rotY = rotY,
                    strokes = strokes
                )
            }
            else -> null
        }
    }

    fun serializeDocument(doc: PosterDocument): JSONObject {
        val root = JSONObject()
        root.put("id", doc.id)
        root.put("title", doc.title)
        root.put("width", doc.width)
        root.put("height", doc.height)
        root.put("background", serializeBackground(doc.background))
        root.put("pageFx", serializePageFx(doc.pageFx))
        root.put("layers", serializeLayers(doc.layers))
        val syncedPages = doc.resolvedPages()
        if (syncedPages.size > 1) {
            root.put("activePageIndex", doc.activePageIndex.coerceIn(0, syncedPages.lastIndex))
            root.put("pages", JSONArray().apply {
                syncedPages.forEach { pg ->
                    put(JSONObject().apply {
                        put("id", pg.id)
                        put("name", pg.name)
                        put("width", pg.width)
                        put("height", pg.height)
                        put("background", serializeBackground(pg.background))
                        put("pageFx", serializePageFx(pg.pageFx))
                        put("layers", serializeLayers(pg.layers))
                    })
                }
            })
        }
        return root
    }

    fun deserializeDocument(root: JSONObject): PosterDocument {
        val bg = deserializeBackground(root.getJSONObject("background"))
        val pageFx = deserializePageFx(root.optJSONObject("pageFx"))
        val layers = deserializeLayers(root.optJSONArray("layers"))
        val pagesArr = root.optJSONArray("pages")
        val pages = buildList {
            if (pagesArr != null) {
                for (i in 0 until pagesArr.length()) {
                    val po = pagesArr.optJSONObject(i) ?: continue
                    val pBg = po.optJSONObject("background")?.let { deserializeBackground(it) } ?: bg
                    add(
                        PosterPage(
                            id = po.optString("id", "pg_${i + 1}"),
                            name = po.optString("name", "Page ${i + 1}"),
                            width = po.optInt("width", root.optInt("width", 1080)),
                            height = po.optInt("height", root.optInt("height", 1440)),
                            background = pBg,
                            pageFx = deserializePageFx(po.optJSONObject("pageFx")),
                            layers = deserializeLayers(po.optJSONArray("layers"))
                        )
                    )
                }
            }
        }
        val activeIdx = if (pages.isNotEmpty()) root.optInt("activePageIndex", 0).coerceIn(0, pages.lastIndex) else 0
        return PosterDocument(
            id = root.optString("id", "proj_${UUID.randomUUID().toString().take(8)}"),
            title = root.optString("title", "Forma Design"),
            width = root.optInt("width", 1080),
            height = root.optInt("height", 1440),
            background = bg,
            layers = layers,
            pageFx = pageFx,
            pages = pages,
            activePageIndex = activeIdx
        )
    }
}
