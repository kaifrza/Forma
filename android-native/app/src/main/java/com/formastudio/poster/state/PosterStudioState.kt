package com.formastudio.poster.state

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.formastudio.poster.data.PosterTemplates
import com.formastudio.poster.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.abs

class PosterStudioState(private val appContext: Context) {

    var document by mutableStateOf(loadSavedDocument() ?: PosterTemplates.defaultDocument())
        private set

    var selectedLayerId by mutableStateOf<String?>(null)
        private set

    var snapGuides by mutableStateOf(SnapGuides())
        private set

    var showGrid by mutableStateOf(false)

    private val undoStack = ArrayDeque<PosterDocument>()
    private val redoStack = ArrayDeque<PosterDocument>()
    private val maxHistory = 40

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    val selectedLayer: PosterLayer?
        get() = document.layers.firstOrNull { it.id == selectedLayerId }

    private fun pushHistory(previous: PosterDocument) {
        undoStack.addLast(previous)
        if (undoStack.size > maxHistory) {
            undoStack.removeFirst()
        }
        redoStack.clear()
    }

    private fun commit(newDoc: PosterDocument, recordHistory: Boolean = true) {
        if (recordHistory) {
            pushHistory(document)
        }
        document = newDoc
        saveDocumentAsync(newDoc)
    }

    fun selectLayer(id: String?) {
        selectedLayerId = id
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.addLast(document)
        document = undoStack.removeLast()
        if (document.layers.none { it.id == selectedLayerId }) {
            selectedLayerId = null
        }
        saveDocumentAsync(document)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.addLast(document)
        document = redoStack.removeLast()
        if (document.layers.none { it.id == selectedLayerId }) {
            selectedLayerId = null
        }
        saveDocumentAsync(document)
    }

    fun applyTemplate(spec: TemplateSpec) {
        selectedLayerId = null
        commit(spec.builder())
    }

    fun resizeCanvas(preset: PosterSizePreset) {
        if (document.width == preset.width && document.height == preset.height) return
        val scaleX = preset.width.toFloat() / document.width.toFloat()
        val scaleY = preset.height.toFloat() / document.height.toFloat()
        val avgScale = (scaleX + scaleY) * 0.5f

        val resizedLayers = document.layers.map { layer ->
            when (layer) {
                is TextLayer -> layer.copy(
                    x = layer.x * scaleX,
                    y = layer.y * scaleY,
                    width = (layer.width * scaleX).coerceAtLeast(140f),
                    height = (layer.height * scaleY).coerceAtLeast(60f),
                    fontSize = (layer.fontSize * avgScale).coerceIn(18f, 220f)
                )
                is ShapeLayer -> layer.copy(
                    x = layer.x * scaleX,
                    y = layer.y * scaleY,
                    width = (layer.width * scaleX).coerceAtLeast(24f),
                    height = (layer.height * scaleY).coerceAtLeast(6f)
                )
                is ImageLayer -> layer.copy(
                    x = layer.x * scaleX,
                    y = layer.y * scaleY,
                    width = (layer.width * scaleX).coerceAtLeast(100f),
                    height = (layer.height * scaleY).coerceAtLeast(100f)
                )
            }
        }
        commit(document.copy(width = preset.width, height = preset.height, layers = resizedLayers))
    }

    fun updateBackground(transform: (PosterBackground) -> PosterBackground) {
        commit(document.copy(background = transform(document.background)))
    }

    fun addTextPreset(kind: String) {
        val w = document.width.toFloat()
        val h = document.height.toFloat()
        val layer = when (kind) {
            "subhead" -> TextLayer(
                name = "Subheading",
                x = w * 0.1f,
                y = h * 0.45f,
                width = w * 0.8f,
                height = 120f,
                text = "LIMITED EDITION SHOWCASE",
                fontStyle = FontStylePreset.GEOMETRIC_SANS,
                fontSize = 44f,
                textColor = 0xFFE2E8F0,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.12f
            )
            "badge" -> TextLayer(
                name = "Pill Badge",
                x = w * 0.28f,
                y = h * 0.14f,
                width = w * 0.44f,
                height = 78f,
                text = "NEW RELEASE",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 28f,
                textColor = 0xFFFFFFFF,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.14f,
                badgeBgColor = 0xFF2563EB,
                badgeCornerRadius = 99f,
                badgePadding = 16f
            )
            "caption" -> TextLayer(
                name = "Editorial Caption",
                x = w * 0.1f,
                y = h * 0.78f,
                width = w * 0.8f,
                height = 130f,
                text = "DESIGNED WITH PRECISION  •  EST. 2026",
                fontStyle = FontStylePreset.MINIMAL_LIGHT,
                fontSize = 30f,
                textColor = 0xFFCBD5E1,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.12f
            )
            else -> TextLayer(
                name = "Headline",
                x = w * 0.08f,
                y = h * 0.34f,
                width = w * 0.84f,
                height = 220f,
                text = "BOLD NEW\nVISION",
                fontStyle = FontStylePreset.DISPLAY_BOLD,
                fontSize = 108f,
                textColor = 0xFFFFFFFF,
                alignment = TextAlignOption.CENTER,
                lineHeightMultiplier = 0.96f,
                shadowEnabled = true
            )
        }
        commit(document.copy(layers = document.layers + layer))
        selectedLayerId = layer.id
    }

    fun addShape(kind: ShapeKind) {
        val w = document.width.toFloat()
        val h = document.height.toFloat()
        val isLine = kind == ShapeKind.DIVIDER_LINE
        val boxW = if (isLine) w * 0.55f else 300f
        val boxH = if (isLine) 10f else if (kind == ShapeKind.PILL) 110f else 300f
        val layer = ShapeLayer(
            name = kind.label,
            x = (w - boxW) * 0.5f,
            y = (h - boxH) * 0.5f,
            width = boxW,
            height = boxH,
            shapeKind = kind,
            fillColor = if (isLine) 0xFFFFFFFF else 0xFF2563EB,
            cornerRadius = if (kind == ShapeKind.PILL) 99f else 28f
        )
        commit(document.copy(layers = document.layers + layer))
        selectedLayerId = layer.id
    }

    fun addStockPhoto(resName: String, title: String) {
        val w = document.width.toFloat()
        val h = document.height.toFloat()
        val imgW = w * 0.68f
        val imgH = imgW * 1.25f
        val layer = ImageLayer(
            name = title,
            x = (w - imgW) * 0.5f,
            y = (h - imgH) * 0.45f,
            width = imgW,
            height = imgH,
            imageResName = resName,
            cornerRadius = 24f
        )
        commit(document.copy(layers = document.layers + layer))
        selectedLayerId = layer.id
    }

    fun addCustomPhoto(uriString: String) {
        val w = document.width.toFloat()
        val h = document.height.toFloat()
        val imgW = w * 0.72f
        val imgH = imgW * 1.2f
        val layer = ImageLayer(
            name = "Gallery Photo",
            x = (w - imgW) * 0.5f,
            y = (h - imgH) * 0.44f,
            width = imgW,
            height = imgH,
            customImageUri = uriString,
            cornerRadius = 20f
        )
        commit(document.copy(layers = document.layers + layer))
        selectedLayerId = layer.id
    }

    fun updateLayer(id: String, recordHistory: Boolean = true, transform: (PosterLayer) -> PosterLayer) {
        val updated = document.layers.map { if (it.id == id) transform(it) else it }
        commit(document.copy(layers = updated), recordHistory = recordHistory)
    }

    private var dragSnapshot: PosterDocument? = null

    fun beginGestureMutation() {
        if (dragSnapshot == null) {
            dragSnapshot = document
        }
    }

    fun endGestureMutation() {
        val snap = dragSnapshot
        if (snap != null && snap != document) {
            pushHistory(snap)
            saveDocumentAsync(document)
        }
        dragSnapshot = null
        snapGuides = SnapGuides()
    }

    /**
     * Smooth drag with magnetic snapping to canvas center and rule-of-thirds lines.
     * Returns true if a magnetic snap occurred (for subtle native haptics).
     */
    fun dragLayerBy(id: String, dx: Float, dy: Float): Boolean {
        val target = document.layers.firstOrNull { it.id == id } ?: return false
        if (target.locked) return false

        var nx = target.x + dx
        var ny = target.y + dy
        val snapThreshold = 14f

        val centerX = document.width * 0.5f
        val centerY = document.height * 0.5f
        val layerCenterX = nx + target.width * 0.5f
        val layerCenterY = ny + target.height * 0.5f

        var guideX: Float? = null
        var guideY: Float? = null
        var snapped = false

        val xTargets = listOf(centerX, document.width / 3f, document.width * 2f / 3f)
        for (tx in xTargets) {
            if (abs(layerCenterX - tx) < snapThreshold) {
                nx = tx - target.width * 0.5f
                guideX = tx
                snapped = true
                break
            }
        }

        val yTargets = listOf(centerY, document.height / 3f, document.height * 2f / 3f)
        for (ty in yTargets) {
            if (abs(layerCenterY - ty) < snapThreshold) {
                ny = ty - target.height * 0.5f
                guideY = ty
                snapped = true
                break
            }
        }

        val prevGuides = snapGuides
        snapGuides = SnapGuides(guideX, guideY)
        val newlySnapped = snapped && (guideX != prevGuides.verticalX || guideY != prevGuides.horizontalY)

        document = document.copy(
            layers = document.layers.map {
                if (it.id == id) it.copyTransform(x = nx, y = ny) else it
            }
        )
        return newlySnapped
    }

    fun resizeLayerBy(id: String, dw: Float, dh: Float) {
        val target = document.layers.firstOrNull { it.id == id } ?: return
        if (target.locked) return
        val newW = (target.width + dw).coerceIn(48f, document.width * 1.6f)
        val newH = (target.height + dh).coerceIn(10f, document.height * 1.6f)
        document = document.copy(
            layers = document.layers.map {
                if (it.id == id) {
                    if (it is TextLayer && target.width > 0f) {
                        val ratio = newW / target.width
                        it.copy(
                            width = newW,
                            height = newH,
                            fontSize = (it.fontSize * ratio).coerceIn(16f, 240f)
                        )
                    } else {
                        it.copyTransform(width = newW, height = newH)
                    }
                } else it
            }
        )
    }

    fun duplicateSelected() {
        val layer = selectedLayer ?: return
        val copy = layer.duplicate(34f)
        commit(document.copy(layers = document.layers + copy))
        selectedLayerId = copy.id
    }

    fun deleteLayer(id: String) {
        val next = document.layers.filterNot { it.id == id }
        if (selectedLayerId == id) selectedLayerId = null
        commit(document.copy(layers = next))
    }

    fun moveLayerOrder(id: String, delta: Int) {
        val idx = document.layers.indexOfFirst { it.id == id }
        if (idx == -1) return
        val newIdx = (idx + delta).coerceIn(0, document.layers.lastIndex)
        if (newIdx == idx) return
        val mutable = document.layers.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(newIdx, item)
        commit(document.copy(layers = mutable))
    }

    fun toggleLock(id: String) {
        updateLayer(id) { it.copyTransform(locked = !it.locked) }
    }

    fun toggleVisibility(id: String) {
        updateLayer(id) { it.copyTransform(visible = !it.visible) }
    }

    // ---- Lightweight JSON Persistence ----

    private fun saveFile(): File = File(appContext.filesDir, "forma_studio_last_doc.json")

    private fun saveDocumentAsync(doc: PosterDocument) {
        runCatching {
            saveFile().writeText(serializeDocument(doc).toString())
        }
    }

    private fun loadSavedDocument(): PosterDocument? {
        return runCatching {
            val file = saveFile()
            if (!file.exists()) return null
            deserializeDocument(JSONObject(file.readText()))
        }.getOrNull()
    }

    private fun serializeDocument(doc: PosterDocument): JSONObject {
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
            }
            arr.put(obj)
        }
        root.put("layers", arr)
        return root
    }

    private fun deserializeDocument(root: JSONObject): PosterDocument {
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
            val kind = obj.optString("kind")
            when (kind) {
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
                        cornerRadius = obj.optDouble("cornerRadius", 28.0).toFloat()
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
            }
        }

        return PosterDocument(
            id = root.optString("id", "saved"),
            title = root.optString("title", "Forma Poster"),
            width = root.optInt("width", 1080),
            height = root.optInt("height", 1440),
            background = bg,
            layers = layers
        )
    }
}
