package com.formastudio.poster.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import com.formastudio.poster.engine.PosterRenderer
import com.formastudio.poster.model.*
import com.formastudio.poster.ui.theme.AppThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class SavedProjectMeta(
    val id: String,
    val title: String,
    val width: Int,
    val height: Int,
    val updatedAt: Long,
    val thumbPath: String?
)

class ProjectRepository(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences("forma_studio_prefs", Context.MODE_PRIVATE)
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
                SavedProjectMeta(
                    id = id,
                    title = obj.optString("title", "Untitled Poster"),
                    width = obj.optInt("width", 1080),
                    height = obj.optInt("height", 1440),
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

    fun saveProject(doc: PosterDocument, updateThumbnail: Boolean = true) {
        runCatching {
            val json = serializeDocument(doc).apply {
                put("updatedAt", System.currentTimeMillis())
            }
            projectFileFor(doc.id).writeText(json.toString())
            if (updateThumbnail) {
                renderAndSaveThumbnail(doc)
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
        val cleaned = newTitle.trim().ifBlank { "Untitled Poster" }
        saveProject(doc.copy(title = cleaned), updateThumbnail = false)
    }

    fun createBlankProject(title: String, width: Int, height: Int, darkCanvas: Boolean = true): PosterDocument {
        val doc = PosterDocument(
            id = "proj_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifBlank { "Untitled Poster" },
            width = width.coerceIn(200, 4096),
            height = height.coerceIn(200, 4096),
            background = if (darkCanvas) {
                PosterBackground(
                    type = BackgroundType.GRADIENT,
                    gradientStart = 0xFF0F172A,
                    gradientMid = 0xFF1E293B,
                    gradientEnd = 0xFF090B10,
                    gradientAngle = 135f,
                    grainAmount = 0.1f,
                    vignetteAmount = 0.18f
                )
            } else {
                PosterBackground(
                    type = BackgroundType.SOLID,
                    solidColor = 0xFFF8F6F1,
                    grainAmount = 0.08f,
                    vignetteAmount = 0.06f
                )
            },
            layers = listOf(
                TextLayer(
                    name = "Headline",
                    x = width * 0.1f,
                    y = height * 0.38f,
                    width = width * 0.8f,
                    height = (height * 0.18f).coerceAtLeast(100f),
                    text = "YOUR POSTER\nTITLE",
                    fontStyle = FontStylePreset.DISPLAY_BOLD,
                    fontSize = (minOf(width, height) * 0.095f).coerceIn(28f, 160f),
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

    private fun renderAndSaveThumbnail(doc: PosterDocument) {
        runCatching {
            val targetW = 360
            val ratio = doc.height.toFloat() / doc.width.toFloat().coerceAtLeast(1f)
            val targetH = (targetW * ratio).toInt().coerceIn(180, 640)
            val scaleX = targetW.toFloat() / doc.width.toFloat()
            val scaleY = targetH.toFloat() / doc.height.toFloat()

            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.scale(scaleX, scaleY)
            PosterRenderer.drawDocument(appContext, canvas, doc, forExport = false)

            FileOutputStream(thumbFileFor(doc.id)).use { out ->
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

    fun serializeDocument(doc: PosterDocument): JSONObject {
        val root = JSONObject()
        root.put("id", doc.id)
        root.put("title", doc.title)
        root.put("width", doc.width)
        root.put("height", doc.height)

        val bg = JSONObject().apply {
            put("type", doc.background.type.name)
            put("solidColor", doc.background.solidColor)
            put("gradientStart", doc.background.gradientStart)
            doc.background.gradientMid?.let { put("gradientMid", it) }
            put("gradientEnd", doc.background.gradientEnd)
            put("gradientAngle", doc.background.gradientAngle.toDouble())
            doc.background.imageResName?.let { put("imageResName", it) }
            doc.background.customImageUri?.let { put("customImageUri", it) }
            put("scrimColor", doc.background.scrimColor)
            put("scrimOpacity", doc.background.scrimOpacity.toDouble())
            put("grainAmount", doc.background.grainAmount.toDouble())
            put("vignetteAmount", doc.background.vignetteAmount.toDouble())
        }
        root.put("background", bg)

        val arr = JSONArray()
        doc.layers.forEach { layer ->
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
            }
            when (layer) {
                is TextLayer -> {
                    obj.put("kind", "text")
                    obj.put("text", layer.text)
                    obj.put("fontStyle", layer.fontStyle.name)
                    obj.put("fontSize", layer.fontSize.toDouble())
                    obj.put("textColor", layer.textColor)
                    layer.textGradientEnd?.let { obj.put("textGradientEnd", it) }
                    obj.put("alignment", layer.alignment.name)
                    obj.put("letterSpacing", layer.letterSpacing.toDouble())
                    obj.put("lineHeightMultiplier", layer.lineHeightMultiplier.toDouble())
                    obj.put("uppercase", layer.uppercase)
                    obj.put("shadowEnabled", layer.shadowEnabled)
                    obj.put("shadowColor", layer.shadowColor)
                    obj.put("shadowBlur", layer.shadowBlur.toDouble())
                    obj.put("strokeWidth", layer.strokeWidth.toDouble())
                    obj.put("strokeColor", layer.strokeColor)
                    layer.badgeBgColor?.let { obj.put("badgeBgColor", it) }
                    obj.put("badgeCornerRadius", layer.badgeCornerRadius.toDouble())
                    obj.put("badgePadding", layer.badgePadding.toDouble())
                }
                is ShapeLayer -> {
                    obj.put("kind", "shape")
                    obj.put("shapeKind", layer.shapeKind.name)
                    obj.put("fillColor", layer.fillColor)
                    obj.put("fillEnabled", layer.fillEnabled)
                    obj.put("strokeColor", layer.strokeColor)
                    obj.put("strokeWidth", layer.strokeWidth.toDouble())
                    obj.put("cornerRadius", layer.cornerRadius.toDouble())
                    obj.put("shadowEnabled", layer.shadowEnabled)
                    obj.put("shadowColor", layer.shadowColor)
                    obj.put("shadowBlur", layer.shadowBlur.toDouble())
                }
                is ImageLayer -> {
                    obj.put("kind", "image")
                    layer.imageResName?.let { obj.put("imageResName", it) }
                    layer.customImageUri?.let { obj.put("customImageUri", it) }
                    obj.put("cornerRadius", layer.cornerRadius.toDouble())
                    obj.put("brightness", layer.brightness.toDouble())
                    obj.put("contrast", layer.contrast.toDouble())
                    obj.put("saturation", layer.saturation.toDouble())
                    obj.put("warmth", layer.warmth.toDouble())
                    obj.put("borderWidth", layer.borderWidth.toDouble())
                    obj.put("borderColor", layer.borderColor)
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
                    obj.put("flipH", layer.flipH)
                    obj.put("flipV", layer.flipV)
                }
            }
            arr.put(obj)
        }
        root.put("layers", arr)
        return root
    }

    fun deserializeDocument(root: JSONObject): PosterDocument {
        val bgObj = root.getJSONObject("background")
        val bg = PosterBackground(
            type = runCatching { BackgroundType.valueOf(bgObj.getString("type")) }.getOrDefault(BackgroundType.GRADIENT),
            solidColor = bgObj.optLong("solidColor", 0xFF12141C),
            gradientStart = bgObj.optLong("gradientStart", 0xFF0F172A),
            gradientMid = if (bgObj.has("gradientMid")) bgObj.optLong("gradientMid") else null,
            gradientEnd = bgObj.optLong("gradientEnd", 0xFF090B10),
            gradientAngle = bgObj.optDouble("gradientAngle", 135.0).toFloat(),
            imageResName = bgObj.optString("imageResName").ifBlank { null },
            customImageUri = bgObj.optString("customImageUri").ifBlank { null },
            scrimColor = bgObj.optLong("scrimColor", 0xFF080A0F),
            scrimOpacity = bgObj.optDouble("scrimOpacity", 0.35).toFloat(),
            grainAmount = bgObj.optDouble("grainAmount", 0.14).toFloat(),
            vignetteAmount = bgObj.optDouble("vignetteAmount", 0.25).toFloat()
        )

        val layersArr = root.getJSONArray("layers")
        val layers = mutableListOf<PosterLayer>()
        for (i in 0 until layersArr.length()) {
            val obj = layersArr.getJSONObject(i)
            when (obj.optString("kind")) {
                "text" -> layers.add(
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
                        text = obj.optString("text", ""),
                        fontStyle = runCatching { FontStylePreset.valueOf(obj.getString("fontStyle")) }.getOrDefault(FontStylePreset.DISPLAY_BOLD),
                        fontSize = obj.optDouble("fontSize", 64.0).toFloat(),
                        textColor = obj.optLong("textColor", 0xFFFFFFFF),
                        textGradientEnd = if (obj.has("textGradientEnd")) obj.optLong("textGradientEnd") else null,
                        alignment = runCatching { TextAlignOption.valueOf(obj.getString("alignment")) }.getOrDefault(TextAlignOption.LEFT),
                        letterSpacing = obj.optDouble("letterSpacing", 0.0).toFloat(),
                        lineHeightMultiplier = obj.optDouble("lineHeightMultiplier", 1.1).toFloat(),
                        uppercase = obj.optBoolean("uppercase", false),
                        shadowEnabled = obj.optBoolean("shadowEnabled", false),
                        shadowColor = obj.optLong("shadowColor", 0xAA000000),
                        shadowBlur = obj.optDouble("shadowBlur", 18.0).toFloat(),
                        strokeWidth = obj.optDouble("strokeWidth", 0.0).toFloat(),
                        strokeColor = obj.optLong("strokeColor", 0xFF000000),
                        badgeBgColor = if (obj.has("badgeBgColor")) obj.optLong("badgeBgColor") else null,
                        badgeCornerRadius = obj.optDouble("badgeCornerRadius", 18.0).toFloat(),
                        badgePadding = obj.optDouble("badgePadding", 20.0).toFloat()
                    )
                )
                "shape" -> layers.add(
                    ShapeLayer(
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
                        shapeKind = runCatching { ShapeKind.valueOf(obj.getString("shapeKind")) }.getOrDefault(ShapeKind.ROUNDED_RECT),
                        fillColor = obj.optLong("fillColor", 0xFF2563EB),
                        fillEnabled = obj.optBoolean("fillEnabled", true),
                        strokeColor = obj.optLong("strokeColor", 0xFFFFFFFF),
                        strokeWidth = obj.optDouble("strokeWidth", 0.0).toFloat(),
                        cornerRadius = obj.optDouble("cornerRadius", 28.0).toFloat(),
                        shadowEnabled = obj.optBoolean("shadowEnabled", false),
                        shadowColor = obj.optLong("shadowColor", 0x88000000),
                        shadowBlur = obj.optDouble("shadowBlur", 22.0).toFloat()
                    )
                )
                "image" -> layers.add(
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
                        imageResName = obj.optString("imageResName").ifBlank { null },
                        customImageUri = obj.optString("customImageUri").ifBlank { null },
                        cornerRadius = obj.optDouble("cornerRadius", 0.0).toFloat(),
                        brightness = obj.optDouble("brightness", 0.0).toFloat(),
                        contrast = obj.optDouble("contrast", 1.0).toFloat(),
                        saturation = obj.optDouble("saturation", 1.0).toFloat(),
                        warmth = obj.optDouble("warmth", 0.0).toFloat(),
                        borderWidth = obj.optDouble("borderWidth", 0.0).toFloat(),
                        borderColor = obj.optLong("borderColor", 0xFFFFFFFF)
                    )
                )
                "svg" -> layers.add(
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
                        assetPath = obj.optString("assetPath").ifBlank { null },
                        customSvgContent = obj.optString("customSvgContent").ifBlank { null },
                        tintColor = if (obj.has("tintColor")) obj.optLong("tintColor") else null,
                        gradientEndColor = if (obj.has("gradientEndColor")) obj.optLong("gradientEndColor") else null,
                        shadowEnabled = obj.optBoolean("shadowEnabled", false),
                        shadowColor = obj.optLong("shadowColor", 0xAA000000),
                        shadowBlur = obj.optDouble("shadowBlur", 18.0).toFloat(),
                        flipH = obj.optBoolean("flipH", false),
                        flipV = obj.optBoolean("flipV", false)
                    )
                )
            }
        }

        return PosterDocument(
            id = root.optString("id", "proj_${UUID.randomUUID().toString().take(8)}"),
            title = root.optString("title", "Forma Poster"),
            width = root.optInt("width", 1080),
            height = root.optInt("height", 1440),
            background = bg,
            layers = layers
        )
    }
}
