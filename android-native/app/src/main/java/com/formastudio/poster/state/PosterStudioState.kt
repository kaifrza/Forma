package com.formastudio.poster.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.formastudio.poster.data.PosterTemplates
import com.formastudio.poster.data.ProjectRepository
import com.formastudio.poster.model.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ResizeAxis {
    LEFT,
    RIGHT,
    TOP,
    BOTTOM
}

class PosterStudioState(private val repository: ProjectRepository) {

    var document by mutableStateOf(PosterTemplates.defaultDocument())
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

    fun openDocument(doc: PosterDocument) {
        undoStack.clear()
        redoStack.clear()
        selectedLayerId = null
        snapGuides = SnapGuides()
        document = doc
    }

    fun persistWithThumbnail() {
        repository.saveProject(document, updateThumbnail = true)
    }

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
        repository.saveProject(newDoc, updateThumbnail = false)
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
        repository.saveProject(document, updateThumbnail = false)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.addLast(document)
        document = redoStack.removeLast()
        if (document.layers.none { it.id == selectedLayerId }) {
            selectedLayerId = null
        }
        repository.saveProject(document, updateThumbnail = false)
    }

    fun applyTemplate(spec: TemplateSpec) {
        selectedLayerId = null
        val tplDoc = spec.builder().copy(id = document.id)
        commit(tplDoc)
    }

    fun resizeCanvas(preset: PosterSizePreset) {
        resizeCanvasCustom(preset.width, preset.height)
    }

    fun resizeCanvasCustom(rawWidth: Int, rawHeight: Int) {
        val targetW = rawWidth.coerceIn(200, 4096)
        val targetH = rawHeight.coerceIn(200, 4096)
        if (document.width == targetW && document.height == targetH) return

        val scaleX = targetW.toFloat() / document.width.toFloat()
        val scaleY = targetH.toFloat() / document.height.toFloat()
        val avgScale = (scaleX + scaleY) * 0.5f

        val resizedLayers = document.layers.map { layer ->
            when (layer) {
                is TextLayer -> layer.copy(
                    x = layer.x * scaleX,
                    y = layer.y * scaleY,
                    width = (layer.width * scaleX).coerceAtLeast(100f),
                    height = (layer.height * scaleY).coerceAtLeast(48f),
                    fontSize = (layer.fontSize * avgScale).coerceIn(16f, 240f)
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
                    width = (layer.width * scaleX).coerceAtLeast(80f),
                    height = (layer.height * scaleY).coerceAtLeast(80f)
                )
                is SvgLayer -> layer.copy(
                    x = layer.x * scaleX,
                    y = layer.y * scaleY,
                    width = (layer.width * scaleX).coerceAtLeast(48f),
                    height = (layer.height * scaleY).coerceAtLeast(48f)
                )
            }
        }
        commit(document.copy(width = targetW, height = targetH, layers = resizedLayers))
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

    fun addSvgAsset(assetPath: String, title: String, aspectRatio: Float = 1f) {
        val w = document.width.toFloat()
        val h = document.height.toFloat()
        val baseSize = minOf(w, h) * 0.36f
        val svgW = if (aspectRatio >= 1f) baseSize else baseSize * aspectRatio
        val svgH = if (aspectRatio >= 1f) baseSize / aspectRatio else baseSize
        val layer = SvgLayer(
            name = title,
            x = (w - svgW) * 0.5f,
            y = (h - svgH) * 0.46f,
            width = svgW.coerceAtLeast(64f),
            height = svgH.coerceAtLeast(64f),
            assetPath = assetPath
        )
        commit(document.copy(layers = document.layers + layer))
        selectedLayerId = layer.id
    }

    fun addCustomSvg(svgXml: String, title: String, aspectRatio: Float = 1f) {
        val w = document.width.toFloat()
        val h = document.height.toFloat()
        val baseSize = minOf(w, h) * 0.40f
        val svgW = if (aspectRatio >= 1f) baseSize else baseSize * aspectRatio
        val svgH = if (aspectRatio >= 1f) baseSize / aspectRatio else baseSize
        val layer = SvgLayer(
            name = title,
            x = (w - svgW) * 0.5f,
            y = (h - svgH) * 0.46f,
            width = svgW.coerceAtLeast(64f),
            height = svgH.coerceAtLeast(64f),
            customSvgContent = svgXml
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
            repository.saveProject(document, updateThumbnail = false)
        }
        dragSnapshot = null
        snapGuides = SnapGuides()
    }

    /**
     * Smooth drag with magnetic snapping to canvas center and rule-of-thirds lines.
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

    /**
     * Corner Handle: Uniform proportional scaling from ALL 4 sides (centered) without cropping.
     */
    fun scaleLayerUniformFromCenter(id: String, startLayer: PosterLayer, rawScale: Float) {
        if (startLayer.locked) return
        val minW = 40f
        val minH = if (startLayer is ShapeLayer && startLayer.shapeKind == ShapeKind.DIVIDER_LINE) 4f else 24f
        val minScale = maxOf(minW / startLayer.width.coerceAtLeast(1f), minH / startLayer.height.coerceAtLeast(1f))
        val maxScale = minOf(
            (document.width * 2.2f) / startLayer.width.coerceAtLeast(1f),
            (document.height * 2.2f) / startLayer.height.coerceAtLeast(1f)
        ).coerceAtLeast(minScale)

        val scale = rawScale.coerceIn(minScale, maxScale)
        val newW = startLayer.width * scale
        val newH = startLayer.height * scale
        val cx = startLayer.x + startLayer.width * 0.5f
        val cy = startLayer.y + startLayer.height * 0.5f
        val newX = cx - newW * 0.5f
        val newY = cy - newH * 0.5f

        document = document.copy(
            layers = document.layers.map {
                if (it.id == id) {
                    if (startLayer is TextLayer && it is TextLayer) {
                        it.copy(
                            x = newX,
                            y = newY,
                            width = newW,
                            height = newH,
                            fontSize = (startLayer.fontSize * scale).coerceIn(14f, 320f)
                        )
                    } else {
                        it.copyTransform(x = newX, y = newY, width = newW, height = newH)
                    }
                } else it
            }
        )
    }

    /**
     * Edge Midpoint Handles: Strict horizontal-only (LEFT/RIGHT) or vertical-only (TOP/BOTTOM)
     * resizing in the layer's rotated coordinate system while keeping the opposite edge anchored.
     */
    fun resizeLayerAxis(id: String, startLayer: PosterLayer, axis: ResizeAxis, worldDx: Float, worldDy: Float) {
        if (startLayer.locked) return
        val rad = Math.toRadians(startLayer.rotation.toDouble())
        val uxX = cos(rad).toFloat()
        val uxY = sin(rad).toFloat()
        val uyX = -sin(rad).toFloat()
        val uyY = cos(rad).toFloat()

        val startCx = startLayer.x + startLayer.width * 0.5f
        val startCy = startLayer.y + startLayer.height * 0.5f

        var newW = startLayer.width
        var newH = startLayer.height
        var newCx = startCx
        var newCy = startCy

        when (axis) {
            ResizeAxis.RIGHT -> {
                val proj = worldDx * uxX + worldDy * uxY
                newW = (startLayer.width + proj).coerceIn(48f, document.width * 2.2f)
                val deltaW = newW - startLayer.width
                newCx = startCx + uxX * (deltaW * 0.5f)
                newCy = startCy + uxY * (deltaW * 0.5f)
            }
            ResizeAxis.LEFT -> {
                val proj = worldDx * uxX + worldDy * uxY
                newW = (startLayer.width - proj).coerceIn(48f, document.width * 2.2f)
                val deltaW = newW - startLayer.width
                newCx = startCx - uxX * (deltaW * 0.5f)
                newCy = startCy - uxY * (deltaW * 0.5f)
            }
            ResizeAxis.BOTTOM -> {
                val proj = worldDx * uyX + worldDy * uyY
                val minH = if (startLayer is ShapeLayer && startLayer.shapeKind == ShapeKind.DIVIDER_LINE) 4f else 28f
                newH = (startLayer.height + proj).coerceIn(minH, document.height * 2.2f)
                val deltaH = newH - startLayer.height
                newCx = startCx + uyX * (deltaH * 0.5f)
                newCy = startCy + uyY * (deltaH * 0.5f)
            }
            ResizeAxis.TOP -> {
                val proj = worldDx * uyX + worldDy * uyY
                val minH = if (startLayer is ShapeLayer && startLayer.shapeKind == ShapeKind.DIVIDER_LINE) 4f else 28f
                newH = (startLayer.height - proj).coerceIn(minH, document.height * 2.2f)
                val deltaH = newH - startLayer.height
                newCx = startCx - uyX * (deltaH * 0.5f)
                newCy = startCy - uyY * (deltaH * 0.5f)
            }
        }

        val newX = newCx - newW * 0.5f
        val newY = newCy - newH * 0.5f

        document = document.copy(
            layers = document.layers.map {
                if (it.id == id) it.copyTransform(x = newX, y = newY, width = newW, height = newH) else it
            }
        )
    }

    /**
     * Rotation Handle: Smooth rotation around center with ±3.5° snap to 0°/45°/90°/135°/180°.
     */
    fun rotateLayerTo(id: String, rawDeg: Float): Pair<Float, Boolean> {
        val target = document.layers.firstOrNull { it.id == id } ?: return 0f to false
        if (target.locked) return target.rotation to false

        var normalized = ((rawDeg + 180f) % 360f + 360f) % 360f - 180f
        val snapAngles = floatArrayOf(-180f, -135f, -90f, -45f, 0f, 45f, 90f, 135f, 180f)
        var snapped = false
        for (sa in snapAngles) {
            if (abs(normalized - sa) <= 3.5f) {
                normalized = if (sa == -180f) 180f else sa
                snapped = true
                break
            }
        }
        val didNewlySnap = snapped && abs(target.rotation - normalized) > 0.1f

        document = document.copy(
            layers = document.layers.map {
                if (it.id == id) it.copyTransform(rotation = normalized.roundToInt().toFloat()) else it
            }
        )
        return normalized to didNewlySnap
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

    fun nudgeLayer(id: String, dx: Float, dy: Float) {
        val target = document.layers.firstOrNull { it.id == id } ?: return
        if (target.locked) return
        updateLayer(id) { it.copyTransform(x = it.x + dx, y = it.y + dy) }
    }

    fun alignLayer(id: String, align: CanvasAlign) {
        val target = document.layers.firstOrNull { it.id == id } ?: return
        if (target.locked) return
        val margin = 48f
        updateLayer(id) {
            when (align) {
                CanvasAlign.LEFT -> it.copyTransform(x = margin)
                CanvasAlign.CENTER_H -> it.copyTransform(x = (document.width - it.width) * 0.5f)
                CanvasAlign.RIGHT -> it.copyTransform(x = document.width - it.width - margin)
                CanvasAlign.TOP -> it.copyTransform(y = margin)
                CanvasAlign.CENTER_V -> it.copyTransform(y = (document.height - it.height) * 0.5f)
                CanvasAlign.BOTTOM -> it.copyTransform(y = document.height - it.height - margin)
            }
        }
    }
}

enum class CanvasAlign {
    LEFT,
    CENTER_H,
    RIGHT,
    TOP,
    CENTER_V,
    BOTTOM
}
