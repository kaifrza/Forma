package com.formastudio.poster.state

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.formastudio.poster.data.PosterTemplates
import com.formastudio.poster.data.ProjectRepository
import com.formastudio.poster.data.StudioPrefsStore
import com.formastudio.poster.engine.TextEffectsRenderer
import com.formastudio.poster.model.*
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ResizeAxis {
    LEFT,
    RIGHT,
    TOP,
    BOTTOM
}

class PosterStudioState(val repository: ProjectRepository) {

    var document by mutableStateOf(PosterTemplates.defaultDocument())
        private set

    var selectedLayerId by mutableStateOf<String?>(null)
        private set

    // Phase 5: Multi-Select state (F-23, F-24, F-26)
    var isMultiSelectMode by mutableStateOf(false)
        private set

    var selectedLayerIds by mutableStateOf<Set<String>>(emptySet())
        private set

    // Phase 5: Open-Group stack (F-24)
    var groupStack by mutableStateOf<List<String>>(emptyList())
        private set

    // Phase 5: Copy/Paste Style clipboard (F-22)
    var copiedStyleLayer by mutableStateOf<PosterLayer?>(null)
        private set

    // Phase 5: Grid, Rulers & Snap-to-Grid (F-13)
    var showGrid by mutableStateOf(false)
    var showRulers by mutableStateOf(false)
    var snapToGrid by mutableStateOf(false)
    var gridSize by mutableIntStateOf(60)

    // Phase 6: Paint Mode state (F-44)
    var isPaintMode by mutableStateOf(false)
        private set
    var paintColor by mutableStateOf(0xFFFFFFFFL)
    var paintSize by mutableFloatStateOf(20f)
    var paintOpacity by mutableFloatStateOf(1f)
    var paintSmoothness by mutableFloatStateOf(0.55f)
    var paintIsEraser by mutableStateOf(false)
    var activePaintLayerId by mutableStateOf<String?>(null)
        private set

    var snapGuides by mutableStateOf(SnapGuides())
        private set

    // Increments on every document edit for debounced ~1.2s autosave and 90s auto-backup
    var documentVersion by mutableIntStateOf(0)
        private set

    var lastBackupVersion by mutableIntStateOf(0)
        private set

    // Increments when an online font finishes downloading so the canvas redraws immediately
    var fontRenderTick by mutableIntStateOf(0)
        private set

    fun notifyFontLoaded() {
        fontRenderTick++
    }

    private val undoStack = ArrayDeque<PosterDocument>()
    private val redoStack = ArrayDeque<PosterDocument>()
    private val maxHistory = 70

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    val isInsideGroup: Boolean get() = groupStack.isNotEmpty()

    val openGroupLayer: GroupLayer?
        get() {
            if (groupStack.isEmpty()) return null
            var list = document.layers
            var found: GroupLayer? = null
            for (gid in groupStack) {
                found = list.firstOrNull { it.id == gid } as? GroupLayer ?: return null
                list = found.children
            }
            return found
        }

    /** World (x, y) offset of the currently opened group (0,0 at root). */
    val openGroupOrigin: Pair<Float, Float>
        get() {
            if (groupStack.isEmpty()) return 0f to 0f
            var ox = 0f
            var oy = 0f
            var list = document.layers
            for (gid in groupStack) {
                val grp = list.firstOrNull { it.id == gid } as? GroupLayer ?: break
                ox += grp.x
                oy += grp.y
                list = grp.children
            }
            return ox to oy
        }

    /** Layers currently editable on canvas (root layers, or children of currently opened group). */
    val activeLayers: List<PosterLayer>
        get() = openGroupLayer?.children ?: document.layers

    val selectedLayer: PosterLayer?
        get() = activeLayers.firstOrNull { it.id == selectedLayerId }

    val selectedLayersList: List<PosterLayer>
        get() = activeLayers.filter { it.id in selectedLayerIds }

    val resolvedPages: List<PosterPage>
        get() = document.resolvedPages()

    val pageCount: Int
        get() = resolvedPages.size

    val activePageIndex: Int
        get() = document.activePageIndex.coerceIn(0, (resolvedPages.size - 1).coerceAtLeast(0))

    fun loadGridPrefs(context: Context) {
        gridSize = StudioPrefsStore.loadGridSize(context)
        showRulers = StudioPrefsStore.loadShowRulers(context)
        snapToGrid = StudioPrefsStore.loadSnapToGrid(context)
    }

    fun updateGridSize(context: Context, size: Int) {
        gridSize = size.coerceIn(10, 200)
        StudioPrefsStore.saveGridSize(context, gridSize)
    }

    fun updateShowRulers(context: Context, show: Boolean) {
        showRulers = show
        StudioPrefsStore.saveShowRulers(context, show)
    }

    fun updateSnapToGrid(context: Context, snap: Boolean) {
        snapToGrid = snap
        StudioPrefsStore.saveSnapToGrid(context, snap)
    }

    fun openDocument(doc: PosterDocument) {
        undoStack.clear()
        redoStack.clear()
        selectedLayerId = null
        selectedLayerIds = emptySet()
        isMultiSelectMode = false
        groupStack = emptyList()
        isPaintMode = false
        activePaintLayerId = null
        snapGuides = SnapGuides()
        document = doc
        documentVersion = 0
        lastBackupVersion = 0
    }

    fun replaceDocumentFromRestore(doc: PosterDocument) {
        pushHistory(document)
        selectedLayerId = null
        selectedLayerIds = emptySet()
        isMultiSelectMode = false
        groupStack = emptyList()
        isPaintMode = false
        activePaintLayerId = null
        snapGuides = SnapGuides()
        document = doc
        documentVersion++
        lastBackupVersion = documentVersion
        repository.saveProject(doc, updateThumbnail = true)
    }

    fun markBackedUp() {
        lastBackupVersion = documentVersion
    }

    fun hasChangesSinceLastBackup(): Boolean = documentVersion > lastBackupVersion

    fun syncedDocumentSnapshot(): PosterDocument = syncActivePage(document)

    fun persistNow(updateThumbnail: Boolean = false) {
        repository.saveProject(syncActivePage(document), updateThumbnail = updateThumbnail)
    }

    fun persistWithThumbnail() {
        repository.saveProject(syncActivePage(document), updateThumbnail = true)
    }

    fun renameDocument(newTitle: String) {
        val cleaned = newTitle.trim().ifBlank { "Untitled Design" }
        if (cleaned == document.title) return
        commit(document.copy(title = cleaned))
    }

    private fun syncActivePage(doc: PosterDocument): PosterDocument {
        if (doc.pages.isEmpty()) return doc
        val idx = doc.activePageIndex.coerceIn(0, doc.pages.lastIndex)
        val updatedPages = doc.pages.mapIndexed { i, p ->
            if (i == idx) {
                p.copy(
                    width = doc.width,
                    height = doc.height,
                    background = doc.background,
                    pageFx = doc.pageFx,
                    layers = doc.layers
                )
            } else p
        }
        return doc.copy(pages = updatedPages, activePageIndex = idx)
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
        document = syncActivePage(newDoc)
        documentVersion++
    }

    /** Replace activeLayers (either root or currently opened group's children). */
    private fun withActiveLayers(
        doc: PosterDocument,
        transform: (List<PosterLayer>) -> List<PosterLayer>
    ): PosterDocument {
        if (groupStack.isEmpty()) {
            return doc.copy(layers = transform(doc.layers))
        }
        fun updateNested(layers: List<PosterLayer>, depth: Int): List<PosterLayer> {
            val targetId = groupStack[depth]
            return layers.map { layer ->
                if (layer.id == targetId && layer is GroupLayer) {
                    if (depth == groupStack.lastIndex) {
                        layer.copy(children = transform(layer.children))
                    } else {
                        layer.copy(children = updateNested(layer.children, depth + 1))
                    }
                } else layer
            }
        }
        return doc.copy(layers = updateNested(doc.layers, 0))
    }

    fun selectLayer(id: String?) {
        if (isMultiSelectMode && id != null) {
            toggleMultiSelectLayer(id)
            return
        }
        selectedLayerId = id
    }

    // =========================================================================
    // Multi-Select (F-23, F-24, F-26)
    // =========================================================================

    fun toggleMultiSelectMode(enabled: Boolean = !isMultiSelectMode) {
        isMultiSelectMode = enabled
        if (enabled) {
            val initial = selectedLayerId
            selectedLayerIds = if (initial != null) setOf(initial) else emptySet()
            if (isPaintMode) isPaintMode = false
        } else {
            selectedLayerIds = emptySet()
        }
    }

    fun toggleMultiSelectLayer(id: String) {
        if (!isMultiSelectMode) isMultiSelectMode = true
        selectedLayerIds = if (id in selectedLayerIds) {
            selectedLayerIds - id
        } else {
            selectedLayerIds + id
        }
        selectedLayerId = selectedLayerIds.lastOrNull()
    }

    fun selectAllLayers() {
        isMultiSelectMode = true
        selectedLayerIds = activeLayers.filter { it.visible && !it.locked }.map { it.id }.toSet()
        selectedLayerId = selectedLayerIds.lastOrNull()
    }

    fun clearMultiSelect() {
        selectedLayerIds = emptySet()
        isMultiSelectMode = false
    }

    fun deleteSelectedLayers() {
        val ids = selectedLayerIds
        if (ids.isEmpty()) return
        val next = withActiveLayers(document) { list -> list.filterNot { it.id in ids } }
        selectedLayerIds = emptySet()
        selectedLayerId = null
        isMultiSelectMode = false
        commit(next)
    }

    fun dragSelectedLayersBy(dx: Float, dy: Float): Boolean {
        val ids = selectedLayerIds
        if (ids.isEmpty()) return false
        val targets = activeLayers.filter { it.id in ids && !it.locked }
        if (targets.isEmpty()) return false

        var effDx = dx
        var effDy = dy
        if (snapToGrid && gridSize >= 10) {
            val minX = targets.minOf { it.x } + dx
            val minY = targets.minOf { it.y } + dy
            val snappedX = (minX / gridSize).roundToInt() * gridSize.toFloat()
            val snappedY = (minY / gridSize).roundToInt() * gridSize.toFloat()
            if (abs(snappedX - minX) < 8f) effDx += (snappedX - minX)
            if (abs(snappedY - minY) < 8f) effDy += (snappedY - minY)
        }

        document = syncActivePage(
            withActiveLayers(document) { list ->
                list.map { layer ->
                    if (layer.id in ids && !layer.locked) {
                        layer.copyTransform(x = layer.x + effDx, y = layer.y + effDy)
                    } else layer
                }
            }
        )
        return false
    }

    fun alignSelectedLayers(align: CanvasAlign) {
        val targets = selectedLayersList.filter { !it.locked }
        if (targets.isEmpty()) return
        if (targets.size == 1) {
            alignLayer(targets.first().id, align)
            return
        }
        val minX = targets.minOf { it.x }
        val maxX = targets.maxOf { it.x + it.width }
        val minY = targets.minOf { it.y }
        val maxY = targets.maxOf { it.y + it.height }
        val midX = (minX + maxX) * 0.5f
        val midY = (minY + maxY) * 0.5f
        val ids = targets.map { it.id }.toSet()

        val next = withActiveLayers(document) { list ->
            list.map { layer ->
                if (layer.id !in ids) layer else when (align) {
                    CanvasAlign.LEFT -> layer.copyTransform(x = minX)
                    CanvasAlign.CENTER_H -> layer.copyTransform(x = midX - layer.width * 0.5f)
                    CanvasAlign.RIGHT -> layer.copyTransform(x = maxX - layer.width)
                    CanvasAlign.TOP -> layer.copyTransform(y = minY)
                    CanvasAlign.CENTER_V -> layer.copyTransform(y = midY - layer.height * 0.5f)
                    CanvasAlign.BOTTOM -> layer.copyTransform(y = maxY - layer.height)
                }
            }
        }
        commit(next)
    }

    fun distributeSelectedLayers(horizontal: Boolean) {
        val targets = selectedLayersList.filter { !it.locked }
        if (targets.size < 3) return
        val sorted = if (horizontal) targets.sortedBy { it.x } else targets.sortedBy { it.y }
        val updates = HashMap<String, Pair<Float, Float>>()

        if (horizontal) {
            val firstStart = sorted.first().x
            val lastEnd = sorted.last().x + sorted.last().width
            val totalW = sorted.sumOf { it.width.toDouble() }.toFloat()
            val gap = (lastEnd - firstStart - totalW) / (sorted.size - 1)
            var cursor = firstStart
            sorted.forEach { layer ->
                updates[layer.id] = cursor to layer.y
                cursor += layer.width + gap
            }
        } else {
            val firstStart = sorted.first().y
            val lastEnd = sorted.last().y + sorted.last().height
            val totalH = sorted.sumOf { it.height.toDouble() }.toFloat()
            val gap = (lastEnd - firstStart - totalH) / (sorted.size - 1)
            var cursor = firstStart
            sorted.forEach { layer ->
                updates[layer.id] = layer.x to cursor
                cursor += layer.height + gap
            }
        }

        val next = withActiveLayers(document) { list ->
            list.map { layer ->
                val pos = updates[layer.id]
                if (pos != null) layer.copyTransform(x = pos.first, y = pos.second) else layer
            }
        }
        commit(next)
    }

    // =========================================================================
    // Group, Open Group, Ungroup, Extract, Merge/Unmerge (F-24, F-25, F-26)
    // =========================================================================

    fun groupSelectedLayers(): Boolean {
        val targets = selectedLayersList
        if (targets.size < 2) return false
        val ids = targets.map { it.id }.toSet()
        val minX = targets.minOf { it.x }
        val minY = targets.minOf { it.y }
        val maxX = targets.maxOf { it.x + it.width }
        val maxY = targets.maxOf { it.y + it.height }
        val gw = (maxX - minX).coerceAtLeast(32f)
        val gh = (maxY - minY).coerceAtLeast(32f)

        val localChildren = targets.map { child ->
            child.copyTransform(x = child.x - minX, y = child.y - minY)
        }
        val group = GroupLayer(
            name = "Group (${targets.size})",
            x = minX,
            y = minY,
            width = gw,
            height = gh,
            children = localChildren
        )

        val current = activeLayers
        val insertIndex = current.indexOfLast { it.id in ids }.coerceAtLeast(0)
        val remaining = current.filterNot { it.id in ids }.toMutableList()
        val safeIdx = (insertIndex - (targets.size - 1)).coerceIn(0, remaining.size)
        remaining.add(safeIdx, group)

        commit(withActiveLayers(document) { remaining })
        selectedLayerIds = emptySet()
        isMultiSelectMode = false
        selectedLayerId = group.id
        return true
    }

    fun ungroupLayer(id: String): Boolean {
        val current = activeLayers
        val idx = current.indexOfFirst { it.id == id }
        val grp = current.getOrNull(idx) as? GroupLayer ?: return false
        val worldChildren = grp.children.map { child ->
            child.copyTransform(
                x = grp.x + child.x,
                y = grp.y + child.y,
                opacity = (child.opacity * grp.opacity).coerceIn(0.05f, 1f)
            )
        }
        val next = current.toMutableList()
        next.removeAt(idx)
        next.addAll(idx, worldChildren)
        commit(withActiveLayers(document) { next })
        selectedLayerId = worldChildren.lastOrNull()?.id
        return true
    }

    fun openGroup(id: String): Boolean {
        val grp = activeLayers.firstOrNull { it.id == id } as? GroupLayer ?: return false
        groupStack = groupStack + grp.id
        selectedLayerId = grp.children.lastOrNull()?.id
        selectedLayerIds = emptySet()
        isMultiSelectMode = false
        return true
    }

    fun exitGroup() {
        if (groupStack.isEmpty()) return
        val exitingId = groupStack.last()
        val exitingGroup = openGroupLayer
        // Re-fit group bounds cleanly around children so nothing clips or shifts visually
        if (exitingGroup != null && exitingGroup.children.isNotEmpty()) {
            val minX = exitingGroup.children.minOf { it.x }
            val minY = exitingGroup.children.minOf { it.y }
            val maxX = exitingGroup.children.maxOf { it.x + it.width }
            val maxY = exitingGroup.children.maxOf { it.y + it.height }
            val newW = (maxX - minX).coerceAtLeast(32f)
            val newH = (maxY - minY).coerceAtLeast(32f)
            val shiftedChildren = exitingGroup.children.map { c ->
                c.copyTransform(x = c.x - minX, y = c.y - minY)
            }
            val updatedGrp = exitingGroup.copy(
                x = exitingGroup.x + minX,
                y = exitingGroup.y + minY,
                width = newW,
                height = newH,
                children = shiftedChildren
            )
            groupStack = groupStack.dropLast(1)
            val next = withActiveLayers(document) { list ->
                list.map { if (it.id == exitingId) updatedGrp else it }
            }
            commit(next, recordHistory = false)
        } else {
            groupStack = groupStack.dropLast(1)
        }
        selectedLayerId = exitingId
        selectedLayerIds = emptySet()
        isMultiSelectMode = false
    }

    /** "Bahar" — extract a child layer out of the currently opened group into its parent level. */
    fun extractLayerFromOpenGroup(childId: String): Boolean {
        if (groupStack.isEmpty()) return false
        val grp = openGroupLayer ?: return false
        val child = grp.children.firstOrNull { it.id == childId } ?: return false
        val remainingChildren = grp.children.filterNot { it.id == childId }
        val extracted = child.copyTransform(x = grp.x + child.x, y = grp.y + child.y)

        val parentStack = groupStack.dropLast(1)
        val prevStack = groupStack
        groupStack = parentStack
        val nextDoc = withActiveLayers(document) { parentList ->
            val out = mutableListOf<PosterLayer>()
            parentList.forEach { item ->
                if (item.id == grp.id) {
                    if (remainingChildren.isNotEmpty()) {
                        out.add(grp.copy(children = remainingChildren))
                    }
                    out.add(extracted)
                } else {
                    out.add(item)
                }
            }
            out
        }
        commit(nextDoc)
        if (remainingChildren.isEmpty()) {
            selectedLayerId = extracted.id
        } else {
            groupStack = prevStack
            selectedLayerId = remainingChildren.lastOrNull()?.id
        }
        return true
    }

    /** F-25: Unmerge a merged ImageLayer back into its original editable layers. */
    fun unmergeImageLayer(id: String): Boolean {
        val current = activeLayers
        val idx = current.indexOfFirst { it.id == id }
        val img = current.getOrNull(idx) as? ImageLayer ?: return false
        if (img.mergedChildren.isEmpty()) return false
        val next = current.toMutableList()
        next.removeAt(idx)
        next.addAll(idx, img.mergedChildren)
        commit(withActiveLayers(document) { next })
        selectedLayerId = img.mergedChildren.lastOrNull()?.id
        return true
    }

    fun replaceLayersWithBooleanResult(sourceIds: Set<String>, resultLayer: ImageLayer) {
        val current = activeLayers
        val lastIdx = current.indexOfLast { it.id in sourceIds }.coerceAtLeast(0)
        val remaining = current.filterNot { it.id in sourceIds }.toMutableList()
        val insertIdx = (lastIdx - (sourceIds.size - 1)).coerceIn(0, remaining.size)
        remaining.add(insertIdx, resultLayer)
        commit(withActiveLayers(document) { remaining })
        selectedLayerIds = emptySet()
        isMultiSelectMode = false
        selectedLayerId = resultLayer.id
    }

    /** CorelDRAW-style Convert Text to Object: replace a layer in-place with full undo history. */
    fun replaceLayerWithObject(oldLayerId: String, newLayer: PosterLayer) {
        val current = activeLayers
        val idx = current.indexOfFirst { it.id == oldLayerId }
        if (idx < 0) return
        val next = current.toMutableList()
        next[idx] = newLayer
        commit(withActiveLayers(document) { next })
        selectedLayerIds = emptySet()
        isMultiSelectMode = false
        selectedLayerId = newLayer.id
    }

    // =========================================================================
    // Copy Style / Paste Style (F-22)
    // =========================================================================

    fun copyStyleFromSelected(): Boolean {
        val layer = selectedLayer ?: return false
        copiedStyleLayer = layer
        return true
    }

    fun pasteStyleToSelected(): Boolean {
        val src = copiedStyleLayer ?: return false
        val dst = selectedLayer ?: return false
        if (dst.locked) return false
        updateLayer(dst.id) { target ->
            when {
                src is TextLayer && target is TextLayer -> target.copy(
                    opacity = src.opacity,
                    blendMode = src.blendMode,
                    fontStyle = src.fontStyle,
                    customFontName = src.customFontName,
                    textColor = src.textColor,
                    textGradientEnd = src.textGradientEnd,
                    fillSpec = src.fillSpec,
                    letterSpacing = src.letterSpacing,
                    lineHeightMultiplier = src.lineHeightMultiplier,
                    uppercase = src.uppercase,
                    bold = src.bold,
                    italic = src.italic,
                    underline = src.underline,
                    strikethrough = src.strikethrough,
                    shadowEnabled = src.shadowEnabled,
                    shadowColor = src.shadowColor,
                    shadowOpacity = src.shadowOpacity,
                    shadowOffsetX = src.shadowOffsetX,
                    shadowOffsetY = src.shadowOffsetY,
                    shadowBlur = src.shadowBlur,
                    innerShadowEnabled = src.innerShadowEnabled,
                    innerShadowColor = src.innerShadowColor,
                    innerShadowOpacity = src.innerShadowOpacity,
                    innerShadowOffsetX = src.innerShadowOffsetX,
                    innerShadowOffsetY = src.innerShadowOffsetY,
                    innerShadowBlur = src.innerShadowBlur,
                    strokeWidth = src.strokeWidth,
                    strokeColor = src.strokeColor,
                    borders = src.borders,
                    boxEnabled = src.boxEnabled,
                    boxFill = src.boxFill,
                    boxOpacity = src.boxOpacity,
                    badgeBgColor = src.badgeBgColor,
                    badgeCornerRadius = src.badgeCornerRadius,
                    badgePadding = src.badgePadding,
                    extrudeEnabled = src.extrudeEnabled,
                    extrudeDepth = src.extrudeDepth,
                    extrudeAngle = src.extrudeAngle,
                    extrudeColorMode = src.extrudeColorMode,
                    extrudeColor1 = src.extrudeColor1,
                    extrudeColor2 = src.extrudeColor2,
                    extrudeDarken = src.extrudeDarken,
                    embossEnabled = src.embossEnabled,
                    embossIntensity = src.embossIntensity,
                    embossBevel = src.embossBevel,
                    embossHardness = src.embossHardness,
                    embossLightAngle = src.embossLightAngle,
                    embossIncludeOutline = src.embossIncludeOutline,
                    reflectionEnabled = src.reflectionEnabled,
                    reflectionGap = src.reflectionGap,
                    reflectionLength = src.reflectionLength,
                    reflectionStrength = src.reflectionStrength,
                    fadeEnabled = src.fadeEnabled,
                    fadeFrom = src.fadeFrom,
                    fadeTo = src.fadeTo,
                    repeatFrame = src.repeatFrame
                )
                src is ShapeLayer && target is ShapeLayer -> target.copy(
                    opacity = src.opacity,
                    blendMode = src.blendMode,
                    fillColor = src.fillColor,
                    fillEnabled = src.fillEnabled,
                    fillSpec = src.fillSpec,
                    strokeColor = src.strokeColor,
                    strokeWidth = src.strokeWidth,
                    outlines = src.outlines,
                    cornerRadius = src.cornerRadius,
                    cornerTL = src.cornerTL,
                    cornerTR = src.cornerTR,
                    cornerBR = src.cornerBR,
                    cornerBL = src.cornerBL,
                    shadowEnabled = src.shadowEnabled,
                    shadowColor = src.shadowColor,
                    shadowBlur = src.shadowBlur,
                    blurKind = src.blurKind,
                    blurAmount = src.blurAmount,
                    blurAngle = src.blurAngle,
                    colorRemovals = src.colorRemovals
                )
                src is ImageLayer && target is ImageLayer -> target.copy(
                    opacity = src.opacity,
                    blendMode = src.blendMode,
                    cornerRadius = src.cornerRadius,
                    brightness = src.brightness,
                    contrast = src.contrast,
                    saturation = src.saturation,
                    warmth = src.warmth,
                    hue = src.hue,
                    grayscale = src.grayscale,
                    sepia = src.sepia,
                    tintColor = src.tintColor,
                    tintStrength = src.tintStrength,
                    blurKind = src.blurKind,
                    blurAmount = src.blurAmount,
                    blurAngle = src.blurAngle,
                    borderWidth = src.borderWidth,
                    borderColor = src.borderColor,
                    outlines = src.outlines,
                    outlineMode = src.outlineMode,
                    repeatFrame = src.repeatFrame,
                    colorRemovals = src.colorRemovals,
                    shadowEnabled = src.shadowEnabled,
                    shadowColor = src.shadowColor,
                    shadowOpacity = src.shadowOpacity,
                    shadowOffsetX = src.shadowOffsetX,
                    shadowOffsetY = src.shadowOffsetY,
                    shadowBlur = src.shadowBlur
                )
                src is SvgLayer && target is SvgLayer -> target.copy(
                    opacity = src.opacity,
                    blendMode = src.blendMode,
                    tintColor = src.tintColor,
                    gradientEndColor = src.gradientEndColor,
                    shadowEnabled = src.shadowEnabled,
                    shadowColor = src.shadowColor,
                    shadowBlur = src.shadowBlur,
                    repeatFrame = src.repeatFrame
                )
                src is GroupLayer && target is GroupLayer -> target.copy(
                    opacity = src.opacity,
                    blendMode = src.blendMode,
                    outlines = src.outlines,
                    outlineMode = src.outlineMode,
                    shadowEnabled = src.shadowEnabled,
                    shadowColor = src.shadowColor,
                    shadowBlur = src.shadowBlur,
                    shadowOffsetX = src.shadowOffsetX,
                    shadowOffsetY = src.shadowOffsetY,
                    blurKind = src.blurKind,
                    blurAmount = src.blurAmount,
                    blurAngle = src.blurAngle,
                    colorRemovals = src.colorRemovals
                )
                else -> target.copyTransform(opacity = src.opacity, blendMode = src.blendMode)
            }
        }
        return true
    }

    // =========================================================================
    // Paint Mode (F-44)
    // =========================================================================

    fun enterPaintMode() {
        isMultiSelectMode = false
        selectedLayerIds = emptySet()
        if (groupStack.isNotEmpty()) exitGroup()
        val existing = (selectedLayer as? PaintLayer)
            ?: document.layers.lastOrNull { it is PaintLayer && !it.locked } as? PaintLayer
        if (existing != null) {
            activePaintLayerId = existing.id
            selectedLayerId = existing.id
        } else {
            val fresh = PaintLayer(
                name = "Paint Layer",
                x = 0f,
                y = 0f,
                width = document.width.toFloat(),
                height = document.height.toFloat()
            )
            commit(document.copy(layers = document.layers + fresh))
            activePaintLayerId = fresh.id
            selectedLayerId = fresh.id
        }
        isPaintMode = true
    }

    fun exitPaintMode() {
        isPaintMode = false
    }

    fun createNewPaintLayer() {
        val count = document.layers.count { it is PaintLayer } + 1
        val fresh = PaintLayer(
            name = "Paint Layer $count",
            x = 0f,
            y = 0f,
            width = document.width.toFloat(),
            height = document.height.toFloat()
        )
        commit(document.copy(layers = document.layers + fresh))
        activePaintLayerId = fresh.id
        selectedLayerId = fresh.id
    }

    fun commitPaintStroke(stroke: PaintStroke) {
        if (stroke.points.isEmpty()) return
        val targetId = activePaintLayerId
        val target = document.layers.firstOrNull { it.id == targetId && it is PaintLayer } as? PaintLayer

        fun normalizeForLayer(layerX: Float, layerY: Float, layerW: Float, layerH: Float, rotDeg: Float): PaintStroke {
            val safeW = layerW.coerceAtLeast(1f)
            val safeH = layerH.coerceAtLeast(1f)
            val cx = layerX + safeW * 0.5f
            val cy = layerY + safeH * 0.5f
            val rad = Math.toRadians(-rotDeg.toDouble())
            val cosR = cos(rad).toFloat()
            val sinR = sin(rad).toFloat()
            val normPts = stroke.points.map { p ->
                val dx = p.x - cx
                val dy = p.y - cy
                val lx = dx * cosR - dy * sinR + safeW * 0.5f
                val ly = dx * sinR + dy * cosR + safeH * 0.5f
                CustomPoint(lx / safeW, ly / safeH)
            }
            return stroke.copy(points = normPts)
        }

        if (target == null) {
            val w = document.width.toFloat().coerceAtLeast(1f)
            val h = document.height.toFloat().coerceAtLeast(1f)
            val normStroke = normalizeForLayer(0f, 0f, w, h, 0f)
            val fresh = PaintLayer(
                name = "Paint Layer",
                x = 0f,
                y = 0f,
                width = w,
                height = h,
                strokes = listOf(normStroke)
            )
            commit(document.copy(layers = document.layers + fresh))
            activePaintLayerId = fresh.id
            selectedLayerId = fresh.id
        } else {
            val normStroke = normalizeForLayer(target.x, target.y, target.width, target.height, target.rotation)
            val updated = document.layers.map {
                if (it.id == target.id && it is PaintLayer) it.copy(strokes = it.strokes + normStroke) else it
            }
            commit(document.copy(layers = updated))
        }
    }

    fun clearActivePaintLayer() {
        val targetId = activePaintLayerId ?: (selectedLayer as? PaintLayer)?.id ?: return
        val updated = document.layers.map {
            if (it.id == targetId && it is PaintLayer) it.copy(strokes = emptyList()) else it
        }
        commit(document.copy(layers = updated))
    }

    // =========================================================================
    // Multi-Page Documents (F-56, F-57)
    // =========================================================================

    fun switchPage(targetIndex: Int) {
        val pages = document.resolvedPages()
        if (targetIndex !in pages.indices) return
        if (targetIndex == activePageIndex && document.pages.isNotEmpty()) return
        groupStack = emptyList()
        selectedLayerId = null
        selectedLayerIds = emptySet()
        isMultiSelectMode = false
        isPaintMode = false
        val target = pages[targetIndex]
        commit(
            document.copy(
                width = target.width,
                height = target.height,
                background = target.background,
                pageFx = target.pageFx,
                layers = target.layers,
                pages = pages,
                activePageIndex = targetIndex
            )
        )
    }

    fun addPage(customName: String? = null) {
        val pages = document.resolvedPages()
        val newPage = PosterPage(
            id = "pg_${UUID.randomUUID().toString().take(8)}",
            name = customName?.trim()?.ifBlank { null } ?: "Page ${pages.size + 1}",
            width = document.width,
            height = document.height,
            background = PosterBackground(type = BackgroundType.SOLID, solidColor = 0xFF12141C),
            pageFx = PageFx(),
            layers = emptyList()
        )
        val nextPages = pages + newPage
        groupStack = emptyList()
        selectedLayerId = null
        selectedLayerIds = emptySet()
        isMultiSelectMode = false
        isPaintMode = false
        commit(
            document.copy(
                width = newPage.width,
                height = newPage.height,
                background = newPage.background,
                pageFx = newPage.pageFx,
                layers = newPage.layers,
                pages = nextPages,
                activePageIndex = nextPages.lastIndex
            )
        )
    }

    fun renamePage(index: Int, newName: String) {
        val pages = document.resolvedPages()
        if (index !in pages.indices) return
        val cleaned = newName.trim().ifBlank { "Page ${index + 1}" }
        val updated = pages.mapIndexed { i, p -> if (i == index) p.copy(name = cleaned) else p }
        commit(document.copy(pages = updated))
    }

    fun duplicatePage(index: Int) {
        val pages = document.resolvedPages()
        if (index !in pages.indices) return
        val src = pages[index]
        val dup = src.copy(
            id = "pg_${UUID.randomUUID().toString().take(8)}",
            name = "${src.name} Copy",
            layers = src.layers.map { it.duplicate(0f) }
        )
        val next = pages.toMutableList().apply { add(index + 1, dup) }
        groupStack = emptyList()
        selectedLayerId = null
        commit(
            document.copy(
                width = dup.width,
                height = dup.height,
                background = dup.background,
                pageFx = dup.pageFx,
                layers = dup.layers,
                pages = next,
                activePageIndex = index + 1
            )
        )
    }

    fun deletePage(index: Int) {
        val pages = document.resolvedPages()
        if (pages.size <= 1 || index !in pages.indices) return
        val next = pages.filterIndexed { i, _ -> i != index }
        val newActive = if (index < activePageIndex) {
            (activePageIndex - 1).coerceIn(0, next.lastIndex)
        } else {
            activePageIndex.coerceIn(0, next.lastIndex)
        }
        val active = next[newActive]
        groupStack = emptyList()
        selectedLayerId = null
        commit(
            document.copy(
                width = active.width,
                height = active.height,
                background = active.background,
                pageFx = active.pageFx,
                layers = active.layers,
                pages = next,
                activePageIndex = newActive
            )
        )
    }

    fun bringPageAsGroup(sourceIndex: Int): Boolean {
        val pages = document.resolvedPages()
        if (sourceIndex !in pages.indices || sourceIndex == activePageIndex) return false
        val src = pages[sourceIndex]
        if (src.layers.isEmpty()) return false
        val cloned = src.layers.map { it.duplicate(0f) }
        val minX = cloned.minOf { it.x }
        val minY = cloned.minOf { it.y }
        val maxX = cloned.maxOf { it.x + it.width }
        val maxY = cloned.maxOf { it.y + it.height }
        val grp = GroupLayer(
            name = src.name,
            x = minX,
            y = minY,
            width = (maxX - minX).coerceAtLeast(32f),
            height = (maxY - minY).coerceAtLeast(32f),
            children = cloned.map { it.copyTransform(x = it.x - minX, y = it.y - minY) }
        )
        commit(withActiveLayers(document) { it + grp })
        selectedLayerId = grp.id
        return true
    }

    fun bringPageAsLayers(sourceIndex: Int): Boolean {
        val pages = document.resolvedPages()
        if (sourceIndex !in pages.indices || sourceIndex == activePageIndex) return false
        val src = pages[sourceIndex]
        if (src.layers.isEmpty()) return false
        val cloned = src.layers.map { it.duplicate(0f) }
        commit(withActiveLayers(document) { it + cloned })
        selectedLayerId = cloned.lastOrNull()?.id
        return true
    }

    fun sendLayersToPage(layerIds: Set<String>, targetIndex: Int, move: Boolean): Boolean {
        val pages = document.resolvedPages()
        if (targetIndex !in pages.indices || targetIndex == activePageIndex) return false
        val toSend = activeLayers.filter { it.id in layerIds }
        if (toSend.isEmpty()) return false
        val clones = toSend.map { it.duplicate(0f) }

        val updatedPages = pages.mapIndexed { i, p ->
            if (i == targetIndex) p.copy(layers = p.layers + clones) else p
        }
        val docWithTarget = document.copy(pages = updatedPages)
        val finalDoc = if (move) {
            withActiveLayers(docWithTarget) { list -> list.filterNot { it.id in layerIds } }
        } else {
            docWithTarget
        }
        if (move) {
            if (selectedLayerId in layerIds) selectedLayerId = null
            selectedLayerIds = emptySet()
            isMultiSelectMode = false
        }
        commit(finalDoc)
        return true
    }

    // =========================================================================
    // Page FX (F-12)
    // =========================================================================

    fun updatePageFx(transform: (PageFx) -> PageFx) {
        commit(document.copy(pageFx = transform(document.pageFx)))
    }

    fun resetPageFx() {
        commit(
            document.copy(
                pageFx = PageFx(),
                background = document.background.copy(grainAmount = 0f, vignetteAmount = 0f)
            )
        )
    }

    // =========================================================================
    // Undo / Redo / Templates / Canvas Resize
    // =========================================================================

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.addLast(document)
        document = undoStack.removeLast()
        if (groupStack.isNotEmpty() && openGroupLayer == null) {
            groupStack = emptyList()
        }
        if (activeLayers.none { it.id == selectedLayerId }) {
            selectedLayerId = null
        }
        selectedLayerIds = selectedLayerIds.filter { id -> activeLayers.any { it.id == id } }.toSet()
        documentVersion++
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.addLast(document)
        document = redoStack.removeLast()
        if (groupStack.isNotEmpty() && openGroupLayer == null) {
            groupStack = emptyList()
        }
        if (activeLayers.none { it.id == selectedLayerId }) {
            selectedLayerId = null
        }
        selectedLayerIds = selectedLayerIds.filter { id -> activeLayers.any { it.id == id } }.toSet()
        documentVersion++
    }

    fun applyTemplate(spec: TemplateSpec) {
        selectedLayerId = null
        selectedLayerIds = emptySet()
        isMultiSelectMode = false
        groupStack = emptyList()
        val tplDoc = spec.builder().copy(id = document.id)
        commit(tplDoc)
    }

    fun resizeCanvas(preset: PosterSizePreset) {
        resizeCanvasCustom(preset.width, preset.height)
    }

    private fun scaleLayerTree(layer: PosterLayer, scaleX: Float, scaleY: Float, avgScale: Float): PosterLayer {
        return when (layer) {
            is TextLayer -> layer.copy(
                x = layer.x * scaleX,
                y = layer.y * scaleY,
                width = (layer.width * scaleX).coerceAtLeast(48f),
                height = (layer.height * scaleY).coerceAtLeast(32f),
                fontSize = if (layer.repeatFrame.enabled) layer.fontSize else (layer.fontSize * avgScale).coerceIn(10f, 700f),
                repeatFrame = if (layer.repeatFrame.enabled) {
                    layer.repeatFrame.copy(
                        thickness = (layer.repeatFrame.thickness * avgScale).coerceIn(10f, 260f),
                        gap = (layer.repeatFrame.gap * avgScale).coerceIn(0f, 180f),
                        edgeDistance = (layer.repeatFrame.edgeDistance * avgScale).coerceAtLeast(0f),
                        cornerRadius = (layer.repeatFrame.cornerRadius * avgScale).coerceIn(0f, 180f)
                    )
                } else layer.repeatFrame
            )
            is ShapeLayer -> layer.copy(
                x = layer.x * scaleX,
                y = layer.y * scaleY,
                width = (layer.width * scaleX).coerceAtLeast(20f),
                height = (layer.height * scaleY).coerceAtLeast(4f)
            )
            is ImageLayer -> layer.copy(
                x = layer.x * scaleX,
                y = layer.y * scaleY,
                width = (layer.width * scaleX).coerceAtLeast(40f),
                height = (layer.height * scaleY).coerceAtLeast(40f)
            )
            is SvgLayer -> layer.copy(
                x = layer.x * scaleX,
                y = layer.y * scaleY,
                width = (layer.width * scaleX).coerceAtLeast(32f),
                height = (layer.height * scaleY).coerceAtLeast(32f)
            )
            is GroupLayer -> layer.copy(
                x = layer.x * scaleX,
                y = layer.y * scaleY,
                width = (layer.width * scaleX).coerceAtLeast(32f),
                height = (layer.height * scaleY).coerceAtLeast(32f),
                children = layer.children.map { scaleLayerTree(it, scaleX, scaleY, avgScale) }
            )
            is PaintLayer -> layer.copy(
                x = layer.x * scaleX,
                y = layer.y * scaleY,
                width = (layer.width * scaleX).coerceAtLeast(32f),
                height = (layer.height * scaleY).coerceAtLeast(32f),
                strokes = layer.strokes.map { st ->
                    st.copy(size = (st.size * avgScale).coerceIn(1f, 300f))
                }
            )
        }
    }

    fun resizeCanvasCustom(rawWidth: Int, rawHeight: Int) {
        val targetW = rawWidth.coerceIn(64, 4000)
        val targetH = rawHeight.coerceIn(64, 4000)
        if (document.width == targetW && document.height == targetH) return

        val scaleX = targetW.toFloat() / document.width.toFloat().coerceAtLeast(1f)
        val scaleY = targetH.toFloat() / document.height.toFloat().coerceAtLeast(1f)
        val avgScale = (scaleX + scaleY) * 0.5f

        val resizedLayers = document.layers.map { scaleLayerTree(it, scaleX, scaleY, avgScale) }
        commit(document.copy(width = targetW, height = targetH, layers = resizedLayers))
    }

    fun updateBackground(transform: (PosterBackground) -> PosterBackground) {
        commit(document.copy(background = transform(document.background)))
    }

    // =========================================================================
    // Add Layers (Text, Shapes, Custom Shape, Photos, SVGs)
    // =========================================================================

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
                boxEnabled = true,
                boxFill = FillSpec(mode = FillMode.SOLID, solidColor = 0xFF2563EB),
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
            "text_border" -> {
                val edge = 24f
                TextLayer(
                    name = "Text Border Frame",
                    x = edge,
                    y = edge,
                    width = (w - edge * 2f).coerceAtLeast(64f),
                    height = (h - edge * 2f).coerceAtLeast(64f),
                    text = "✦  FORMA STUDIO  ✦",
                    fontStyle = FontStylePreset.EDITORIAL_SERIF,
                    fontSize = 62f,
                    textColor = 0xFFD4AF37,
                    alignment = TextAlignOption.CENTER,
                    bold = true,
                    repeatFrame = ImageRepeatFrame(
                        enabled = true,
                        thickness = 60f,
                        gap = 18f,
                        edgeDistance = edge,
                        flipInside = false,
                        cornerRadius = 16f
                    )
                )
            }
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
        commit(withActiveLayers(document) { it + layer })
        selectedLayerId = layer.id
    }

    fun addShape(kind: ShapeKind) {
        val w = document.width.toFloat()
        val h = document.height.toFloat()
        val isLine = kind == ShapeKind.DIVIDER_LINE
        val boxW = when (kind) {
            ShapeKind.DIVIDER_LINE -> w * 0.55f
            ShapeKind.RIBBON_BANNER -> (w * 0.56f).coerceIn(260f, 640f)
            ShapeKind.MIHRAB_ARCH -> (w * 0.48f).coerceIn(240f, 540f)
            else -> 300f
        }
        val boxH = when (kind) {
            ShapeKind.DIVIDER_LINE -> 10f
            ShapeKind.PILL -> 110f
            ShapeKind.RIBBON_BANNER -> 110f
            ShapeKind.MIHRAB_ARCH -> (boxW * 1.32f).coerceAtMost(h * 0.72f)
            ShapeKind.SHIELD -> 340f
            else -> 300f
        }
        val layer = ShapeLayer(
            name = kind.label,
            x = (w - boxW) * 0.5f,
            y = (h - boxH) * 0.5f,
            width = boxW,
            height = boxH,
            shapeKind = kind,
            fillColor = when (kind) {
                ShapeKind.DIVIDER_LINE -> 0xFFFFFFFF
                ShapeKind.MIHRAB_ARCH, ShapeKind.CRESCENT, ShapeKind.OCTAGON_STAR, ShapeKind.RIBBON_BANNER -> 0xFFD4AF37
                else -> 0xFF2563EB
            },
            cornerRadius = if (kind == ShapeKind.PILL) 99f else 28f,
            starPoints = when (kind) {
                ShapeKind.STARBURST_12 -> 12
                ShapeKind.OCTAGON_STAR -> 8
                else -> 5
            },
            starInnerRatio = when (kind) {
                ShapeKind.STARBURST_12, ShapeKind.OCTAGON_STAR -> 0.72f
                else -> 0.45f
            }
        )
        commit(withActiveLayers(document) { it + layer })
        selectedLayerId = layer.id
    }

    fun addJaaliLayer(
        kind: PatternKind = PatternKind.ISLAMIC_STAR,
        color: Long = 0xFFD4AF37,
        opacity: Float = 0.28f,
        scale: Float = 1.40f
    ) {
        val w = document.width.toFloat()
        val h = document.height.toFloat()
        val layer = ShapeLayer(
            name = "${kind.label} Jaali",
            x = 0f,
            y = 0f,
            width = w,
            height = h,
            opacity = opacity.coerceIn(0.05f, 1f),
            shapeKind = ShapeKind.RECTANGLE,
            fillColor = color,
            fillEnabled = true,
            fillSpec = FillSpec(
                mode = FillMode.PATTERN,
                solidColor = color,
                patternKind = kind,
                patternColor1 = color,
                patternColor2 = 0x00000000L,
                patternScale = scale.coerceIn(0.35f, 2.8f)
            ),
            cornerRadius = 0f
        )
        commit(withActiveLayers(document) { it + layer })
        selectedLayerId = layer.id
    }

    fun addQuickTextSnippet(snippet: QuickTextSnippet) {
        val w = document.width.toFloat()
        val h = document.height.toFloat()
        val boxW = w * 0.84f
        val boxH = (snippet.fontSize * 2.2f).coerceIn(110f, 340f)
        val layer = TextLayer(
            name = snippet.label,
            x = (w - boxW) * 0.5f,
            y = (h - boxH) * 0.42f,
            width = boxW,
            height = boxH,
            text = snippet.text,
            fontStyle = FontStylePreset.EDITORIAL_SERIF,
            customFontName = snippet.fontAssetId,
            fontSize = snippet.fontSize,
            textColor = snippet.color,
            alignment = TextAlignOption.CENTER,
            isRtl = snippet.isRtl,
            lineHeightMultiplier = if (snippet.isRtl) 1.55f else 1.15f,
            shadowEnabled = true,
            shadowColor = 0xAA000000,
            shadowBlur = 18f
        )
        commit(withActiveLayers(document) { it + layer })
        selectedLayerId = layer.id
    }

    fun applyTextStylePreset(id: String, preset: TextStylePreset) {
        val next = withActiveLayers(document) { list ->
            list.map { layer ->
                if (layer.id == id && layer is TextLayer) {
                    layer.copy(
                        textColor = preset.fillSpec.solidColor,
                        textGradientEnd = null,
                        fillSpec = preset.fillSpec,
                        borders = preset.borders,
                        strokeWidth = 0f,
                        shadowEnabled = preset.shadowEnabled,
                        shadowColor = preset.shadowColor,
                        shadowOpacity = preset.shadowOpacity,
                        shadowOffsetX = preset.shadowOffsetX,
                        shadowOffsetY = preset.shadowOffsetY,
                        shadowBlur = preset.shadowBlur,
                        extrudeEnabled = preset.extrudeEnabled,
                        extrudeDepth = preset.extrudeDepth,
                        extrudeAngle = preset.extrudeAngle,
                        extrudeColorMode = preset.extrudeColorMode,
                        extrudeColor1 = preset.extrudeColor1,
                        extrudeColor2 = preset.extrudeColor2,
                        embossEnabled = preset.embossEnabled,
                        embossIntensity = preset.embossIntensity,
                        boxEnabled = preset.boxEnabled,
                        badgeBgColor = null,
                        boxFill = preset.boxFill,
                        badgeCornerRadius = preset.badgeCornerRadius,
                        badgePadding = preset.badgePadding
                    )
                } else layer
            }
        }
        commit(next)
    }

    fun addCustomShapeLayer(
        points: List<CustomPoint>,
        smooth: Boolean,
        closed: Boolean,
        name: String = "Custom Shape"
    ) {
        if (points.size < 2) return
        val w = document.width.toFloat()
        val h = document.height.toFloat()
        val size = min(w, h) * 0.42f
        val layer = ShapeLayer(
            name = name.trim().ifBlank { "Custom Shape" },
            x = (w - size) * 0.5f,
            y = (h - size) * 0.5f,
            width = size,
            height = size,
            shapeKind = ShapeKind.CUSTOM_PATH,
            fillColor = 0xFF2563EB,
            fillEnabled = closed,
            outlines = if (!closed) listOf(ShapeOutline(color = 0xFFFFFFFF, width = 10f)) else emptyList(),
            customPoints = points,
            customSmooth = smooth,
            customClosed = closed
        )
        commit(withActiveLayers(document) { it + layer })
        selectedLayerId = layer.id
    }

    fun addStockPhoto(resName: String, title: String, aspectRatio: Float? = null) {
        val w = document.width.toFloat()
        val h = document.height.toFloat()
        val ratio = (aspectRatio ?: 0.8f).coerceIn(0.25f, 4.0f)
        val maxW = w * 0.68f
        val maxH = h * 0.68f
        val (imgW, imgH) = if (maxW / ratio <= maxH) {
            maxW to (maxW / ratio)
        } else {
            (maxH * ratio) to maxH
        }
        val layer = ImageLayer(
            name = title,
            x = (w - imgW) * 0.5f,
            y = (h - imgH) * 0.45f,
            width = imgW.coerceAtLeast(80f),
            height = imgH.coerceAtLeast(80f),
            imageResName = resName,
            cornerRadius = 0f
        )
        commit(withActiveLayers(document) { it + layer })
        selectedLayerId = layer.id
    }

    fun addCustomPhoto(uriString: String, aspectRatio: Float? = null) {
        val w = document.width.toFloat()
        val h = document.height.toFloat()
        val ratio = (aspectRatio ?: 0.85f).coerceIn(0.25f, 4.0f)
        val maxW = w * 0.72f
        val maxH = h * 0.72f
        val (imgW, imgH) = if (maxW / ratio <= maxH) {
            maxW to (maxW / ratio)
        } else {
            (maxH * ratio) to maxH
        }
        val layer = ImageLayer(
            name = "Gallery Photo",
            x = (w - imgW) * 0.5f,
            y = (h - imgH) * 0.44f,
            width = imgW.coerceAtLeast(80f),
            height = imgH.coerceAtLeast(80f),
            customImageUri = uriString,
            originalImageUri = uriString,
            cornerRadius = 0f
        )
        commit(withActiveLayers(document) { it + layer })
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
        commit(withActiveLayers(document) { it + layer })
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
        commit(withActiveLayers(document) { it + layer })
        selectedLayerId = layer.id
    }

    /**
     * Batch-add multiple bundled SVG assets in a single undoable commit,
     * arranged in a tidy centered grid so layers never stack invisibly on top of each other.
     */
    fun addSvgAssetsBatch(items: List<Triple<String, String, Float>>) {
        if (items.isEmpty()) return
        if (items.size == 1) {
            val (path, title, ratio) = items.first()
            addSvgAsset(path, title, ratio)
            return
        }
        val layers = buildBatchSvgLayers(items) { content, title, x, y, w, h ->
            SvgLayer(
                name = title,
                x = x,
                y = y,
                width = w,
                height = h,
                assetPath = content
            )
        }
        commit(withActiveLayers(document) { it + layers })
        selectedLayerId = layers.last().id
    }

    /**
     * Batch-add multiple imported phone .svg files in a single undoable commit,
     * arranged in a tidy centered grid on the canvas.
     */
    fun addCustomSvgsBatch(items: List<Triple<String, String, Float>>) {
        if (items.isEmpty()) return
        if (items.size == 1) {
            val (xml, title, ratio) = items.first()
            addCustomSvg(xml, title, ratio)
            return
        }
        val layers = buildBatchSvgLayers(items) { content, title, x, y, w, h ->
            SvgLayer(
                name = title,
                x = x,
                y = y,
                width = w,
                height = h,
                customSvgContent = content
            )
        }
        commit(withActiveLayers(document) { it + layers })
        selectedLayerId = layers.last().id
    }

    private fun buildBatchSvgLayers(
        items: List<Triple<String, String, Float>>,
        factory: (content: String, title: String, x: Float, y: Float, w: Float, h: Float) -> SvgLayer
    ): List<SvgLayer> {
        val docW = document.width.toFloat().coerceAtLeast(200f)
        val docH = document.height.toFloat().coerceAtLeast(200f)
        val count = items.size
        val cols = when {
            count <= 4 -> 2
            count <= 9 -> 3
            else -> 4
        }
        val rows = (count + cols - 1) / cols
        val gap = min(docW, docH) * 0.032f
        val maxGridW = docW * 0.84f
        val maxGridH = docH * 0.76f
        val cellW = ((maxGridW - gap * (cols - 1)) / cols).coerceIn(72f, min(docW, docH) * 0.34f)
        val cellH = ((maxGridH - gap * (rows - 1)) / rows).coerceIn(72f, min(docW, docH) * 0.34f)
        val cellSize = min(cellW, cellH)
        val totalGridH = rows * cellSize + (rows - 1) * gap
        val startY = (docH - totalGridH) * 0.48f

        return items.mapIndexed { idx, (content, title, rawRatio) ->
            val ratio = rawRatio.coerceIn(0.2f, 5f)
            val row = idx / cols
            val col = idx % cols
            val itemsInRow = if (row == rows - 1) count - row * cols else cols
            val rowWidth = itemsInRow * cellSize + (itemsInRow - 1) * gap
            val rowStartX = (docW - rowWidth) * 0.5f
            val svgW = (if (ratio >= 1f) cellSize else cellSize * ratio).coerceAtLeast(52f)
            val svgH = (if (ratio >= 1f) cellSize / ratio else cellSize).coerceAtLeast(52f)
            val cx = rowStartX + col * (cellSize + gap) + cellSize * 0.5f
            val cy = startY + row * (cellSize + gap) + cellSize * 0.5f
            factory(
                content,
                title,
                (cx - svgW * 0.5f).coerceIn(8f, (docW - svgW - 8f).coerceAtLeast(8f)),
                (cy - svgH * 0.5f).coerceIn(8f, (docH - svgH - 8f).coerceAtLeast(8f)),
                svgW,
                svgH
            )
        }
    }

    // =========================================================================
    // Layer Mutations & Gestures
    // =========================================================================

    fun updateLayer(id: String, recordHistory: Boolean = true, transform: (PosterLayer) -> PosterLayer) {
        val docW = document.width.toFloat()
        val next = withActiveLayers(document) { list ->
            list.map { layer ->
                if (layer.id == id) {
                    val updated = transform(layer)
                    if (layer is TextLayer && updated is TextLayer) {
                        TextEffectsRenderer.autoFitTextLayer(repository.appContext, layer, updated, docW)
                    } else {
                        updated
                    }
                } else {
                    layer
                }
            }
        }
        commit(next, recordHistory = recordHistory)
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
            documentVersion++
        }
        dragSnapshot = null
        snapGuides = SnapGuides()
    }

    fun dragLayerBy(id: String, dx: Float, dy: Float): Boolean {
        val target = activeLayers.firstOrNull { it.id == id } ?: return false
        if (target.locked) return false

        var nx = target.x + dx
        var ny = target.y + dy
        val snapThreshold = 10f

        var guideX: Float? = null
        var guideY: Float? = null
        var snapped = false

        if (snapToGrid && gridSize >= 10) {
            val gx = (nx / gridSize).roundToInt() * gridSize.toFloat()
            val gy = (ny / gridSize).roundToInt() * gridSize.toFloat()
            if (abs(nx - gx) < 9f) {
                nx = gx
                guideX = gx
                snapped = true
            }
            if (abs(ny - gy) < 9f) {
                ny = gy
                guideY = gy
                snapped = true
            }
        }

        if (!isInsideGroup) {
            val centerX = document.width * 0.5f
            val centerY = document.height * 0.5f
            val layerCenterX = nx + target.width * 0.5f
            val layerCenterY = ny + target.height * 0.5f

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
        }

        val prevGuides = snapGuides
        snapGuides = SnapGuides(guideX, guideY)
        val newlySnapped = snapped && (guideX != prevGuides.verticalX || guideY != prevGuides.horizontalY)

        document = syncActivePage(
            withActiveLayers(document) { list ->
                list.map { if (it.id == id) it.copyTransform(x = nx, y = ny) else it }
            }
        )
        return newlySnapped
    }

    fun scaleLayerUniformFromCenter(id: String, startLayer: PosterLayer, rawScale: Float) {
        if (startLayer.locked) return
        val minW = 24f
        val minH = if (startLayer is ShapeLayer && startLayer.shapeKind == ShapeKind.DIVIDER_LINE) 4f else 18f
        val minScale = maxOf(minW / startLayer.width.coerceAtLeast(1f), minH / startLayer.height.coerceAtLeast(1f))
        val maxScale = minOf(
            (document.width * 4.0f) / startLayer.width.coerceAtLeast(1f),
            (document.height * 4.0f) / startLayer.height.coerceAtLeast(1f)
        ).coerceAtLeast(minScale)

        val scale = rawScale.coerceIn(minScale, maxScale)
        val newW = startLayer.width * scale
        val newH = startLayer.height * scale
        val cx = startLayer.x + startLayer.width * 0.5f
        val cy = startLayer.y + startLayer.height * 0.5f
        val newX = cx - newW * 0.5f
        val newY = cy - newH * 0.5f

        document = syncActivePage(
            withActiveLayers(document) { list ->
                list.map {
                    if (it.id == id) {
                        when {
                            startLayer is TextLayer && it is TextLayer -> it.copy(
                                x = newX,
                                y = newY,
                                width = newW,
                                height = newH,
                                fontSize = if (startLayer.repeatFrame.enabled) startLayer.fontSize else (startLayer.fontSize * scale).coerceIn(10f, 700f)
                            )
                            startLayer is GroupLayer && it is GroupLayer -> it.copy(
                                x = newX,
                                y = newY,
                                width = newW,
                                height = newH,
                                children = startLayer.children.map { child ->
                                    scaleLayerTree(child, scale, scale, scale)
                                }
                            )
                            else -> it.copyTransform(x = newX, y = newY, width = newW, height = newH)
                        }
                    } else it
                }
            }
        )
    }

    fun pinchTransformLayer(
        id: String,
        startLayer: PosterLayer,
        rawScale: Float,
        rawRotDeg: Float
    ): Pair<Float, Boolean> {
        if (startLayer.locked) return startLayer.rotation to false
        scaleLayerUniformFromCenter(id, startLayer, rawScale)
        return rotateLayerTo(id, rawRotDeg)
    }

    fun scaleLayerByFactor(id: String, factor: Float, recordHistory: Boolean = false) {
        val current = activeLayers.firstOrNull { it.id == id } ?: return
        if (current.locked) return
        val clamped = factor.coerceIn(0.05f, 6.0f)
        val cx = current.x + current.width * 0.5f
        val cy = current.y + current.height * 0.5f
        val baseRef = minOf(document.width, document.height).toFloat().coerceAtLeast(100f)
        val aspect = current.height / current.width.coerceAtLeast(1f)
        val newW = (baseRef * 0.5f * clamped).coerceIn(24f, document.width * 4f)
        val newH = (newW * aspect).coerceIn(8f, document.height * 4f)
        val ratio = newW / current.width.coerceAtLeast(1f)
        val newX = cx - newW * 0.5f
        val newY = cy - newH * 0.5f

        updateLayer(id, recordHistory = recordHistory) { layer ->
            when (layer) {
                is TextLayer -> layer.copy(
                    x = newX,
                    y = newY,
                    width = newW,
                    height = newH,
                    fontSize = if (layer.repeatFrame.enabled) layer.fontSize else (layer.fontSize * ratio).coerceIn(10f, 700f)
                )
                is GroupLayer -> layer.copy(
                    x = newX,
                    y = newY,
                    width = newW,
                    height = newH,
                    children = layer.children.map { scaleLayerTree(it, ratio, ratio, ratio) }
                )
                else -> layer.copyTransform(x = newX, y = newY, width = newW, height = newH)
            }
        }
    }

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
                newW = (startLayer.width + proj).coerceIn(32f, document.width * 3.0f)
                val deltaW = newW - startLayer.width
                newCx = startCx + uxX * (deltaW * 0.5f)
                newCy = startCy + uxY * (deltaW * 0.5f)
            }
            ResizeAxis.LEFT -> {
                val proj = worldDx * uxX + worldDy * uxY
                newW = (startLayer.width - proj).coerceIn(32f, document.width * 3.0f)
                val deltaW = newW - startLayer.width
                newCx = startCx - uxX * (deltaW * 0.5f)
                newCy = startCy - uxY * (deltaW * 0.5f)
            }
            ResizeAxis.BOTTOM -> {
                val proj = worldDx * uyX + worldDy * uyY
                val minH = if (startLayer is ShapeLayer && startLayer.shapeKind == ShapeKind.DIVIDER_LINE) 4f else 24f
                newH = (startLayer.height + proj).coerceIn(minH, document.height * 3.0f)
                val deltaH = newH - startLayer.height
                newCx = startCx + uyX * (deltaH * 0.5f)
                newCy = startCy + uyY * (deltaH * 0.5f)
            }
            ResizeAxis.TOP -> {
                val proj = worldDx * uyX + worldDy * uyY
                val minH = if (startLayer is ShapeLayer && startLayer.shapeKind == ShapeKind.DIVIDER_LINE) 4f else 24f
                newH = (startLayer.height - proj).coerceIn(minH, document.height * 3.0f)
                val deltaH = newH - startLayer.height
                newCx = startCx - uyX * (deltaH * 0.5f)
                newCy = startCy - uyY * (deltaH * 0.5f)
            }
        }

        val newX = newCx - newW * 0.5f
        val newY = newCy - newH * 0.5f
        val sx = newW / startLayer.width.coerceAtLeast(1f)
        val sy = newH / startLayer.height.coerceAtLeast(1f)
        val isHorizontal = axis == ResizeAxis.LEFT || axis == ResizeAxis.RIGHT

        document = syncActivePage(
            withActiveLayers(document) { list ->
                list.map {
                    if (it.id == id) {
                        when {
                            startLayer is GroupLayer && it is GroupLayer -> it.copy(
                                x = newX,
                                y = newY,
                                width = newW,
                                height = newH,
                                children = startLayer.children.map { child ->
                                    scaleLayerTree(child, sx, sy, (sx + sy) * 0.5f)
                                }
                            )
                            startLayer is TextLayer && it is TextLayer -> {
                                if (startLayer.repeatFrame.enabled) {
                                    it.copy(
                                        x = newX,
                                        y = newY,
                                        width = newW,
                                        height = newH
                                    )
                                } else if (isHorizontal) {
                                    // Reflow wrapped lines to the new width and auto-fit height while keeping top edge anchored
                                    val candidate = it.copy(
                                        x = newX,
                                        y = newY,
                                        width = newW,
                                        height = newH,
                                        wrapWidth = 0f
                                    )
                                    val fittedH = TextEffectsRenderer.measureHeightForWidth(
                                        repository.appContext,
                                        candidate,
                                        newW
                                    )
                                    val deltaH = fittedH - startLayer.height
                                    val adjCx = newCx + uyX * (deltaH * 0.5f)
                                    val adjCy = newCy + uyY * (deltaH * 0.5f)
                                    candidate.copy(
                                        x = adjCx - newW * 0.5f,
                                        y = adjCy - fittedH * 0.5f,
                                        height = fittedH
                                    )
                                } else {
                                    val scaledFont = (startLayer.fontSize * sy).coerceIn(10f, 700f)
                                    val scaledW = (startLayer.width * sy).coerceIn(48f, document.width * 3.0f)
                                    val candidate = it.copy(
                                        fontSize = scaledFont,
                                        width = scaledW,
                                        wrapWidth = 0f
                                    )
                                    val fittedH = TextEffectsRenderer.measureHeightForWidth(
                                        repository.appContext,
                                        candidate,
                                        scaledW
                                    )
                                    val deltaH = fittedH - startLayer.height
                                    val anchorSign = if (axis == ResizeAxis.BOTTOM) 1f else -1f
                                    val adjCx = startCx + uyX * (deltaH * 0.5f * anchorSign)
                                    val adjCy = startCy + uyY * (deltaH * 0.5f * anchorSign)
                                    candidate.copy(
                                        x = adjCx - scaledW * 0.5f,
                                        y = adjCy - fittedH * 0.5f,
                                        width = scaledW,
                                        height = fittedH
                                    )
                                }
                            }
                            else -> it.copyTransform(x = newX, y = newY, width = newW, height = newH)
                        }
                    } else it
                }
            }
        )
    }

    fun rotateLayerTo(id: String, rawDeg: Float): Pair<Float, Boolean> {
        val target = activeLayers.firstOrNull { it.id == id } ?: return 0f to false
        if (target.locked) return target.rotation to false

        var normalized = ((rawDeg + 180f) % 360f + 360f) % 360f - 180f
        val snapAngles = floatArrayOf(-180f, -135f, -90f, -45f, 0f, 45f, 90f, 135f, 180f)
        var snapped = false
        for (sa in snapAngles) {
            if (abs(normalized - sa) <= 4.0f) {
                normalized = if (sa == -180f) 180f else sa
                snapped = true
                break
            }
        }
        val didNewlySnap = snapped && abs(target.rotation - normalized) > 0.1f

        document = syncActivePage(
            withActiveLayers(document) { list ->
                list.map {
                    if (it.id == id) it.copyTransform(rotation = normalized.roundToInt().toFloat()) else it
                }
            }
        )
        return normalized to didNewlySnap
    }

    fun duplicateSelected() {
        val layer = selectedLayer ?: return
        val copy = layer.duplicate(30f)
        commit(withActiveLayers(document) { it + copy })
        selectedLayerId = copy.id
    }

    fun deleteLayer(id: String) {
        if (selectedLayerId == id) selectedLayerId = null
        selectedLayerIds = selectedLayerIds - id
        if (activePaintLayerId == id) activePaintLayerId = null
        commit(withActiveLayers(document) { list -> list.filterNot { it.id == id } })
    }

    fun moveLayerOrder(id: String, delta: Int) {
        val list = activeLayers
        val idx = list.indexOfFirst { it.id == id }
        if (idx == -1) return
        val newIdx = (idx + delta).coerceIn(0, list.lastIndex)
        if (newIdx == idx) return
        val mutable = list.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(newIdx, item)
        commit(withActiveLayers(document) { mutable })
    }

    fun moveLayerToTop(id: String) {
        val list = activeLayers
        val idx = list.indexOfFirst { it.id == id }
        if (idx == -1 || idx == list.lastIndex) return
        val mutable = list.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(item)
        commit(withActiveLayers(document) { mutable })
    }

    fun moveLayerToBottom(id: String) {
        val list = activeLayers
        val idx = list.indexOfFirst { it.id == id }
        if (idx <= 0) return
        val mutable = list.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(0, item)
        commit(withActiveLayers(document) { mutable })
    }

    fun toggleLock(id: String) {
        updateLayer(id) { it.copyTransform(locked = !it.locked) }
    }

    fun toggleVisibility(id: String) {
        updateLayer(id) { it.copyTransform(visible = !it.visible) }
    }

    fun nudgeLayer(id: String, dx: Float, dy: Float) {
        val target = activeLayers.firstOrNull { it.id == id } ?: return
        if (target.locked) return
        updateLayer(id) { it.copyTransform(x = it.x + dx, y = it.y + dy) }
    }

    fun alignLayer(id: String, align: CanvasAlign) {
        val target = activeLayers.firstOrNull { it.id == id } ?: return
        if (target.locked) return
        val margin = 48f
        val containerW = openGroupLayer?.width ?: document.width.toFloat()
        val containerH = openGroupLayer?.height ?: document.height.toFloat()
        updateLayer(id) {
            when (align) {
                CanvasAlign.LEFT -> it.copyTransform(x = if (isInsideGroup) 0f else margin)
                CanvasAlign.CENTER_H -> it.copyTransform(x = (containerW - it.width) * 0.5f)
                CanvasAlign.RIGHT -> it.copyTransform(x = containerW - it.width - (if (isInsideGroup) 0f else margin))
                CanvasAlign.TOP -> it.copyTransform(y = if (isInsideGroup) 0f else margin)
                CanvasAlign.CENTER_V -> it.copyTransform(y = (containerH - it.height) * 0.5f)
                CanvasAlign.BOTTOM -> it.copyTransform(y = containerH - it.height - (if (isInsideGroup) 0f else margin))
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
