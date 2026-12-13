package com.formastudio.poster.engine

import android.content.Context
import android.graphics.*
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.formastudio.poster.model.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object TextEffectsRenderer {

    fun drawTextLayer(
        context: Context,
        canvas: Canvas,
        layer: TextLayer,
        maxImgDim: Int
    ) {
        val alphaMul = layer.opacity.coerceIn(0f, 1f)
        if (alphaMul <= 0.005f) return

        if (layer.repeatFrame.enabled) {
            drawRepeatTextBorderFrame(context, canvas, layer, maxImgDim, alphaMul)
            return
        }

        val displayText = if (layer.uppercase) layer.text.uppercase() else layer.text
        val boxActive = layer.isBoxActive()

        if (displayText.isEmpty()) {
            if (boxActive) {
                val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    style = Paint.Style.FILL
                }
                val boxFill = layer.resolvedBoxFill()
                PaintShaderFactory.applyFillSpec(context, boxPaint, boxFill, layer.width, layer.height, maxImgDim)
                val baseA = if (boxFill.mode == FillMode.SOLID) Color.alpha(boxFill.solidColor.toInt()) else 255
                boxPaint.alpha = (baseA * layer.boxOpacity.coerceIn(0f, 1f) * alphaMul).toInt().coerceIn(0, 255)
                val r = min(layer.badgeCornerRadius, min(layer.width, layer.height) * 0.5f)
                canvas.drawRoundRect(RectF(0f, 0f, layer.width, layer.height), r, r, boxPaint)
            }
            return
        }

        val horizPad = if (boxActive) layer.badgePadding.coerceAtLeast(0f) else 0f
        val effectiveWrap = if (layer.wrapWidth > 20f) {
            layer.wrapWidth.coerceIn(40f, 2000f)
        } else {
            (layer.width - horizPad * 2f).coerceAtLeast(24f)
        }
        val textWidth = effectiveWrap.toInt().coerceAtLeast(24)

        val baseTypeface = resolveStyledTypeface(context, layer)
        val basePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = layer.fontSize.coerceIn(10f, 700f)
            typeface = baseTypeface
            letterSpacing = layer.letterSpacing.coerceIn(-0.4f, 1.5f)
            isUnderlineText = layer.underline
            isStrikeThruText = layer.strikethrough
            isFakeBoldText = layer.bold && !baseTypeface.isBold
        }

        val align = when (layer.alignment) {
            TextAlignOption.LEFT, TextAlignOption.JUSTIFY -> Layout.Alignment.ALIGN_NORMAL
            TextAlignOption.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignOption.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        val borders = layer.resolvedBorders()
        val isCurved = abs(layer.curveAmount) > 0.5f
        val needsOffscreen = layer.innerShadowEnabled ||
            layer.embossEnabled ||
            layer.fadeEnabled ||
            layer.reflectionEnabled ||
            layer.shadowEnabled ||
            layer.extrudeEnabled ||
            isCurved

        val baseLayout = buildStaticLayout(displayText, basePaint, textWidth, align, layer)
        val textH = baseLayout.height.toFloat().coerceAtLeast(layer.fontSize)
        val vertOffset = if (boxActive) {
            ((layer.height - textH) * 0.5f).coerceAtLeast(0f)
        } else {
            0f
        }
        val horizOffset = if (layer.wrapWidth > 20f) {
            when (layer.alignment) {
                TextAlignOption.CENTER -> (layer.width - textWidth) * 0.5f
                TextAlignOption.RIGHT -> layer.width - textWidth - horizPad
                TextAlignOption.LEFT, TextAlignOption.JUSTIFY -> horizPad
            }
        } else {
            horizPad
        }

        val textBoundsLocal = computeTextContentBounds(
            displayText = displayText,
            basePaint = basePaint,
            baseLayout = baseLayout,
            coreW = textWidth.toFloat(),
            coreH = textH,
            isCurved = isCurved,
            curveAmount = layer.curveAmount
        )

        // 1. Dynamic Auto-Fitting Text Box behind text (automatically adapts to font size, lines & curve arc!)
        if (boxActive) {
            val strokeExpand = borders.sumOf { it.width.toDouble() }.toFloat()
            val padX = layer.badgePadding.coerceAtLeast(4f) + strokeExpand
            val padY = (layer.badgePadding * 0.72f).coerceAtLeast(4f) + strokeExpand
            val boxRect = RectF(
                horizOffset + textBoundsLocal.left - padX,
                vertOffset + textBoundsLocal.top - padY,
                horizOffset + textBoundsLocal.right + padX,
                vertOffset + textBoundsLocal.bottom + padY
            )
            val bw = boxRect.width().coerceAtLeast(8f)
            val bh = boxRect.height().coerceAtLeast(8f)
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                style = Paint.Style.FILL
            }
            val boxFill = layer.resolvedBoxFill()
            PaintShaderFactory.applyFillSpec(context, boxPaint, boxFill, bw, bh, maxImgDim)
            val baseA = if (boxFill.mode == FillMode.SOLID) Color.alpha(boxFill.solidColor.toInt()) else 255
            boxPaint.alpha = (baseA * layer.boxOpacity.coerceIn(0f, 1f) * alphaMul).toInt().coerceIn(0, 255)
            val r = min(layer.badgeCornerRadius, min(bw, bh) * 0.5f)
            canvas.save()
            canvas.translate(boxRect.left, boxRect.top)
            canvas.drawRoundRect(RectF(0f, 0f, bw, bh), r, r, boxPaint)
            canvas.restore()
        }

        // Fast direct path when no complex multi-pass bitmap effects are enabled
        if (!needsOffscreen) {
            canvas.save()
            canvas.translate(horizOffset, vertOffset)
            drawStackedBordersDirect(canvas, displayText, basePaint, textWidth, align, layer, borders, alphaMul)
            val fillPaint = TextPaint(basePaint)
            val fillSpec = layer.resolvedFill()
            PaintShaderFactory.applyFillSpec(context, fillPaint, fillSpec, textWidth.toFloat(), textH, maxImgDim)
            val baseA = if (fillSpec.mode == FillMode.SOLID) Color.alpha(fillSpec.solidColor.toInt()) else 255
            fillPaint.alpha = (baseA * alphaMul).toInt().coerceIn(0, 255)
            buildStaticLayout(displayText, fillPaint, textWidth, align, layer).draw(canvas)
            canvas.restore()
            return
        }

        // Full studio offscreen multi-pass pipeline (Curve / Extrude / Multi-Border / InnerShadow / Emboss / OuterShadow / Fade / Reflection)
        try {
            renderTextEffectsPipeline(
                context = context,
                targetCanvas = canvas,
                layer = layer,
                displayText = displayText,
                basePaint = basePaint,
                textWidth = textWidth,
                textHeight = textH,
                horizOffset = horizOffset,
                vertOffset = vertOffset,
                textBoundsLocal = textBoundsLocal,
                align = align,
                borders = borders,
                isCurved = isCurved,
                alphaMul = alphaMul,
                maxImgDim = maxImgDim
            )
        } catch (_: OutOfMemoryError) {
            // Graceful fallback: draw direct fill so app never crashes on huge font sizes
            canvas.save()
            canvas.translate(horizOffset, vertOffset)
            basePaint.color = layer.textColor.toInt()
            basePaint.alpha = (255 * alphaMul).toInt()
            baseLayout.draw(canvas)
            canvas.restore()
        }
    }

    /** Exact visual bounds of a TextLayer in its own local coordinates (for Convert Text to Object). */
    fun measureVisualBoundsInLayer(context: Context, layer: TextLayer): RectF {
        if (layer.repeatFrame.enabled) {
            return RectF(0f, 0f, layer.width.coerceAtLeast(16f), layer.height.coerceAtLeast(16f))
        }
        val displayText = if (layer.uppercase) layer.text.uppercase() else layer.text
        val boxActive = layer.isBoxActive()
        if (displayText.isEmpty()) {
            return RectF(0f, 0f, layer.width.coerceAtLeast(16f), layer.height.coerceAtLeast(16f))
        }
        val horizPad = if (boxActive) layer.badgePadding.coerceAtLeast(0f) else 0f
        val effectiveWrap = if (layer.wrapWidth > 20f) {
            layer.wrapWidth.coerceIn(40f, 2000f)
        } else {
            (layer.width - horizPad * 2f).coerceAtLeast(24f)
        }
        val textWidth = effectiveWrap.toInt().coerceAtLeast(24)
        val baseTypeface = resolveStyledTypeface(context, layer)
        val basePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = layer.fontSize.coerceIn(10f, 700f)
            typeface = baseTypeface
            letterSpacing = layer.letterSpacing.coerceIn(-0.4f, 1.5f)
            isUnderlineText = layer.underline
            isStrikeThruText = layer.strikethrough
            isFakeBoldText = layer.bold && !baseTypeface.isBold
        }
        val align = when (layer.alignment) {
            TextAlignOption.LEFT, TextAlignOption.JUSTIFY -> Layout.Alignment.ALIGN_NORMAL
            TextAlignOption.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignOption.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }
        val baseLayout = buildStaticLayout(displayText, basePaint, textWidth, align, layer)
        val textH = baseLayout.height.toFloat().coerceAtLeast(layer.fontSize)
        val vertOffset = if (boxActive) ((layer.height - textH) * 0.5f).coerceAtLeast(0f) else 0f
        val horizOffset = if (layer.wrapWidth > 20f) {
            when (layer.alignment) {
                TextAlignOption.CENTER -> (layer.width - textWidth) * 0.5f
                TextAlignOption.RIGHT -> layer.width - textWidth - horizPad
                TextAlignOption.LEFT, TextAlignOption.JUSTIFY -> horizPad
            }
        } else {
            horizPad
        }
        val isCurved = abs(layer.curveAmount) > 0.5f
        val local = computeTextContentBounds(displayText, basePaint, baseLayout, textWidth.toFloat(), textH, isCurved, layer.curveAmount)
        val borders = layer.resolvedBorders()
        val strokeExpand = borders.sumOf { it.width.toDouble() }.toFloat()
        val extrudeExpand = if (layer.extrudeEnabled) layer.extrudeDepth.coerceIn(1, 120).toFloat() else 0f
        val shadowExpand = if (layer.shadowEnabled) {
            layer.shadowBlur.coerceIn(0f, 80f) + max(abs(layer.shadowOffsetX), abs(layer.shadowOffsetY))
        } else 0f
        val boxPadX = if (boxActive) layer.badgePadding.coerceAtLeast(4f) else 0f
        val boxPadY = if (boxActive) (layer.badgePadding * 0.72f).coerceAtLeast(4f) else 0f
        val extraX = max(boxPadX, extrudeExpand + shadowExpand) + strokeExpand + 18f
        val extraTop = max(boxPadY, extrudeExpand + shadowExpand) + strokeExpand + 18f
        val reflExtra = if (layer.reflectionEnabled) local.height() * layer.reflectionLength.coerceIn(0.1f, 1f) + layer.reflectionGap + 12f else 0f
        val extraBottom = max(boxPadY, extrudeExpand + shadowExpand + reflExtra) + strokeExpand + 18f
        return RectF(
            horizOffset + local.left - extraX,
            vertOffset + local.top - extraTop,
            horizOffset + local.right + extraX,
            vertOffset + local.bottom + extraBottom
        )
    }

    /**
     * Dynamically auto-fits TextLayer width & height whenever text content, font, size, spacing,
     * curve, wrap width, or text box padding changes so selection edges & handles stay aligned.
     */
    fun autoFitTextLayer(
        context: Context,
        oldLayer: TextLayer,
        newLayer: TextLayer,
        docWidth: Float
    ): TextLayer {
        // Never shrink a TextLayer that is acting as a 4-sided border frame
        if (newLayer.repeatFrame.enabled || oldLayer.repeatFrame.enabled) {
            return newLayer
        }
        // Respect explicit manual width/height transformations made by the caller
        if (abs(oldLayer.width - newLayer.width) > 0.5f || abs(oldLayer.height - newLayer.height) > 0.5f) {
            return newLayer
        }
        val layoutChanged = oldLayer.text != newLayer.text ||
            oldLayer.uppercase != newLayer.uppercase ||
            oldLayer.fontSize != newLayer.fontSize ||
            oldLayer.fontStyle != newLayer.fontStyle ||
            oldLayer.customFontName != newLayer.customFontName ||
            oldLayer.letterSpacing != newLayer.letterSpacing ||
            oldLayer.lineHeightMultiplier != newLayer.lineHeightMultiplier ||
            oldLayer.bold != newLayer.bold ||
            oldLayer.italic != newLayer.italic ||
            oldLayer.curveAmount != newLayer.curveAmount ||
            oldLayer.boxEnabled != newLayer.boxEnabled ||
            oldLayer.badgeBgColor != newLayer.badgeBgColor ||
            oldLayer.badgePadding != newLayer.badgePadding ||
            oldLayer.wrapWidth != newLayer.wrapWidth ||
            oldLayer.alignment != newLayer.alignment
        if (!layoutChanged) return newLayer

        val displayText = if (newLayer.uppercase) newLayer.text.uppercase() else newLayer.text
        if (displayText.isEmpty()) return newLayer

        val newPaint = createTextPaint(context, newLayer)
        val boxActive = newLayer.isBoxActive()
        val padX = if (boxActive) newLayer.badgePadding.coerceAtLeast(4f) else 0f
        val padY = if (boxActive) (newLayer.badgePadding * 0.72f).coerceAtLeast(4f) else 0f
        val oldCx = oldLayer.x + oldLayer.width * 0.5f
        val oldCy = oldLayer.y + oldLayer.height * 0.5f

        if (abs(newLayer.curveAmount) > 0.5f) {
            val curved = computeCurvedTextBounds(displayText, newPaint, oldLayer.width, oldLayer.height, newLayer.curveAmount)
            val fittedW = (curved.width() + padX * 2f + 16f).coerceIn(64f, docWidth * 2.5f)
            val fittedH = (curved.height() + padY * 2f + 16f).coerceIn(40f, docWidth * 2.5f)
            return newLayer.copy(
                x = oldCx - fittedW * 0.5f,
                y = oldCy - fittedH * 0.5f,
                width = fittedW,
                height = fittedH
            )
        }

        val maxAutoW = max(docWidth * 0.88f, oldLayer.width).coerceAtLeast(160f)
        val newNaturalLineW = displayText.split('\n')
            .maxOfOrNull { ceil(newPaint.measureText(it)).coerceAtLeast(24f) }
            ?: 64f
        val newNaturalBoxW = newNaturalLineW + padX * 2f + 8f

        // Detect whether the user had previously constrained this text into a narrow wrapped column
        val oldDisplayText = if (oldLayer.uppercase) oldLayer.text.uppercase() else oldLayer.text
        val oldPaint = createTextPaint(context, oldLayer)
        val oldPadX = if (oldLayer.isBoxActive()) oldLayer.badgePadding.coerceAtLeast(4f) else 0f
        val oldNaturalLineW = oldDisplayText.split('\n')
            .maxOfOrNull { ceil(oldPaint.measureText(it)).coerceAtLeast(24f) }
            ?: 64f
        val wasConstrainedColumn = (oldNaturalLineW + oldPadX * 2f) > (oldLayer.width + 18f) &&
            oldLayer.width < docWidth * 0.82f

        val targetBoxW = when {
            newLayer.wrapWidth > 20f -> (newLayer.wrapWidth.coerceIn(40f, 2000f) + padX * 2f)
            wasConstrainedColumn && newNaturalBoxW >= oldLayer.width -> oldLayer.width
            else -> newNaturalBoxW.coerceIn(64f, maxAutoW)
        }

        val innerTextW = (targetBoxW - padX * 2f).toInt().coerceAtLeast(24)
        val align = when (newLayer.alignment) {
            TextAlignOption.LEFT, TextAlignOption.JUSTIFY -> Layout.Alignment.ALIGN_NORMAL
            TextAlignOption.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignOption.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }
        val layout = buildStaticLayout(displayText, newPaint, innerTextW, align, newLayer)

        val finalW = if (newLayer.wrapWidth <= 20f && layout.lineCount == 1) {
            val tightLineW = ceil(layout.getLineWidth(0)).coerceAtLeast(24f)
            (tightLineW + padX * 2f + 8f).coerceIn(64f, targetBoxW)
        } else {
            targetBoxW.coerceAtLeast(64f)
        }
        val finalH = (layout.height.toFloat().coerceAtLeast(newLayer.fontSize) + padY * 2f + 6f)
            .coerceAtLeast(36f)

        val newX = if (abs(newLayer.rotation) > 0.5f) {
            oldCx - finalW * 0.5f
        } else {
            when (newLayer.alignment) {
                TextAlignOption.CENTER -> oldCx - finalW * 0.5f
                TextAlignOption.RIGHT -> oldLayer.x + oldLayer.width - finalW
                TextAlignOption.LEFT, TextAlignOption.JUSTIFY -> oldLayer.x
            }
        }
        val boxToggled = oldLayer.isBoxActive() != newLayer.isBoxActive()
        val newY = if (abs(newLayer.rotation) > 0.5f || boxToggled) {
            oldCy - finalH * 0.5f
        } else {
            oldLayer.y
        }

        return newLayer.copy(
            x = newX,
            y = newY,
            width = finalW,
            height = finalH
        )
    }

    /**
     * Computes exact auto-reflowed TextLayer height for a given box width (used when dragging
     * left/right selection handles so wrapped text lines reflow smoothly and handles fit height).
     */
    fun measureHeightForWidth(
        context: Context,
        layer: TextLayer,
        targetBoxWidth: Float
    ): Float {
        val displayText = if (layer.uppercase) layer.text.uppercase() else layer.text
        if (displayText.isEmpty()) return layer.height.coerceAtLeast(36f)
        val paint = createTextPaint(context, layer)
        val boxActive = layer.isBoxActive()
        val padX = if (boxActive) layer.badgePadding.coerceAtLeast(4f) else 0f
        val padY = if (boxActive) (layer.badgePadding * 0.72f).coerceAtLeast(4f) else 0f

        if (abs(layer.curveAmount) > 0.5f) {
            val curved = computeCurvedTextBounds(displayText, paint, targetBoxWidth, layer.height, layer.curveAmount)
            return (curved.height() + padY * 2f + 16f).coerceAtLeast(40f)
        }

        val innerW = (targetBoxWidth - padX * 2f).toInt().coerceAtLeast(24)
        val align = when (layer.alignment) {
            TextAlignOption.LEFT, TextAlignOption.JUSTIFY -> Layout.Alignment.ALIGN_NORMAL
            TextAlignOption.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignOption.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }
        val layout = buildStaticLayout(displayText, paint, innerW, align, layer)
        return (layout.height.toFloat().coerceAtLeast(layer.fontSize) + padY * 2f + 6f)
            .coerceAtLeast(36f)
    }

    /**
     * Fits a TextLayer to a clean centered natural bounding box (used when turning Border Frame Mode off).
     */
    fun fitTextLayerBox(
        context: Context,
        layer: TextLayer,
        docWidth: Float,
        docHeight: Float
    ): TextLayer {
        val displayText = if (layer.uppercase) layer.text.uppercase() else layer.text
        if (displayText.isEmpty()) {
            val w = (docWidth * 0.5f).coerceIn(120f, docWidth * 0.9f)
            val h = (layer.fontSize * 1.4f).coerceIn(48f, docHeight * 0.4f)
            return layer.copy(
                x = (docWidth - w) * 0.5f,
                y = (docHeight - h) * 0.5f,
                width = w,
                height = h,
                wrapWidth = 0f
            )
        }
        val paint = createTextPaint(context, layer)
        val boxActive = layer.isBoxActive()
        val padX = if (boxActive) layer.badgePadding.coerceAtLeast(4f) else 0f
        val natLineW = displayText.split('\n')
            .maxOfOrNull { ceil(paint.measureText(it)).coerceAtLeast(24f) }
            ?: 120f
        val targetW = (natLineW + padX * 2f + 12f).coerceIn(80f, docWidth * 0.88f)
        val probe = layer.copy(width = targetW, wrapWidth = 0f, repeatFrame = layer.repeatFrame.copy(enabled = false))
        val targetH = measureHeightForWidth(context, probe, targetW).coerceIn(40f, docHeight * 0.85f)
        return probe.copy(
            x = (docWidth - targetW) * 0.5f,
            y = (docHeight - targetH) * 0.5f,
            width = targetW,
            height = targetH
        )
    }

    private fun drawRepeatTextBorderFrame(
        context: Context,
        canvas: Canvas,
        layer: TextLayer,
        maxImgDim: Int,
        alphaMul: Float
    ) {
        if (layer.text.isEmpty() && !layer.isBoxActive()) return
        val qualityBucket = if (maxImgDim >= 1800) 2 else 1
        val cacheKey = buildTextFrameTileCacheKey(layer, qualityBucket)
        val tileBmp = BitmapCache.getOrCreateCachedBitmap(cacheKey) {
            renderTextFrameTileBitmap(context, layer, maxImgDim, qualityBucket)
        } ?: return

        val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (255 * alphaMul).toInt().coerceIn(0, 255)
        }
        ImageEffectsEngine.drawRepeatBorderFrame(
            canvas = canvas,
            bmp = tileBmp,
            w = layer.width,
            h = layer.height,
            frame = layer.repeatFrame,
            paint = mainPaint
        )
    }

    private fun renderTextFrameTileBitmap(
        context: Context,
        layer: TextLayer,
        maxImgDim: Int,
        qualityBucket: Int
    ): Bitmap? {
        return try {
            val displayText = if (layer.uppercase) layer.text.uppercase() else layer.text
            val boxActive = layer.isBoxActive()
            val padX = if (boxActive) layer.badgePadding.coerceAtLeast(4f) else 0f
            val paint = createTextPaint(context, layer)
            val naturalLineW = if (displayText.isEmpty()) {
                160f
            } else {
                displayText.split('\n')
                    .maxOfOrNull { ceil(paint.measureText(it)).coerceAtLeast(24f) }
                    ?: 120f
            }
            val natW = (naturalLineW + padX * 2f + 28f).coerceIn(64f, 2400f)
            val cleanBase = layer.copy(
                x = 0f,
                y = 0f,
                width = natW,
                height = max(layer.fontSize * 1.5f, 64f),
                rotation = 0f,
                opacity = 1f,
                flipH = false,
                flipV = false,
                rotX = 0f,
                rotY = 0f,
                blendMode = LayerBlendMode.NORMAL,
                blendInLayerId = null,
                wrapWidth = 0f,
                alignment = TextAlignOption.CENTER,
                repeatFrame = ImageRepeatFrame(enabled = false)
            )
            val natH = measureHeightForWidth(context, cleanBase, natW).coerceIn(36f, 1200f)
            val tileLayer = cleanBase.copy(height = natH)

            val bounds = measureVisualBoundsInLayer(context, tileLayer)
            // Generous margin so Nastaliq/Arabic diacritics, swashes, strokes, and shadows never clip
            val extraPadX = max(18f, layer.fontSize * 0.30f)
            val extraPadY = max(22f, layer.fontSize * 0.45f)
            bounds.inset(-extraPadX, -extraPadY)

            val spanW = bounds.width().coerceAtLeast(24f)
            val spanH = bounds.height().coerceAtLeast(24f)
            val targetTileH = if (qualityBucket >= 2) 340f else 220f
            val maxTileW = if (qualityBucket >= 2) 1600f else 1100f
            val renderScale = min(targetTileH / spanH, maxTileW / spanW).coerceIn(0.25f, 3.0f)

            val bmpW = (spanW * renderScale).roundToInt().coerceIn(24, maxTileW.toInt())
            val bmpH = (spanH * renderScale).roundToInt().coerceIn(24, 520)

            val workBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val workCanvas = Canvas(workBmp)
            workCanvas.scale(renderScale, renderScale)
            workCanvas.translate(-bounds.left, -bounds.top)
            drawTextLayer(context, workCanvas, tileLayer, maxImgDim)

            val trimmed = cropAlphaWithPadding(workBmp, padX = 8, padY = 4)
            if (trimmed != workBmp) {
                workBmp.recycle()
            }
            trimmed
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun cropAlphaWithPadding(src: Bitmap, padX: Int, padY: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                val a = (pixels[rowOff + x] ushr 24) and 0xFF
                if (a > 6) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return src
        val left = (minX - padX).coerceAtLeast(0)
        val top = (minY - padY).coerceAtLeast(0)
        val right = (maxX + 1 + padX).coerceAtMost(w)
        val bottom = (maxY + 1 + padY).coerceAtMost(h)
        val cw = (right - left).coerceAtLeast(2)
        val ch = (bottom - top).coerceAtLeast(2)
        if (left == 0 && top == 0 && cw == w && ch == h) return src
        return Bitmap.createBitmap(src, left, top, cw, ch)
    }

    private fun buildTextFrameTileCacheKey(layer: TextLayer, qualityBucket: Int): String {
        val fill = layer.resolvedFill()
        val stopsSig = fill.gradientStops.joinToString(",") { "${it.color}@${(it.position * 100f).roundToInt()}" }
        val bordersSig = layer.resolvedBorders().joinToString(",") { "${it.color}:${(it.width * 10f).roundToInt()}" }
        val boxFill = layer.resolvedBoxFill()
        val boxStopsSig = boxFill.gradientStops.joinToString(",") { "${it.color}@${(it.position * 100f).roundToInt()}" }
        return buildString(256) {
            append("txt_frame_q").append(qualityBucket).append('|')
            append(layer.text).append('|')
            append(layer.fontStyle.name).append('|')
            append(layer.customFontName.orEmpty()).append('|')
            append((layer.fontSize * 10f).roundToInt()).append('|')
            append(layer.uppercase).append(layer.bold).append(layer.italic)
            append(layer.underline).append(layer.strikethrough).append(layer.isRtl).append('|')
            append((layer.letterSpacing * 100f).roundToInt()).append('|')
            append((layer.lineHeightMultiplier * 100f).roundToInt()).append('|')
            append((layer.curveAmount * 10f).roundToInt()).append('|')
            append(fill.mode.name).append(':').append(fill.solidColor).append(':')
            append(fill.gradientType.name).append(':').append(fill.gradientAngle.roundToInt()).append(':')
            append(stopsSig).append(':').append(fill.textureUri.orEmpty()).append(':')
            append(fill.textureResName.orEmpty()).append(':').append((fill.textureScale * 100f).roundToInt()).append(':')
            append(fill.patternKind.name).append(':').append(fill.patternColor1).append(':')
            append(fill.patternColor2).append(':').append((fill.patternScale * 100f).roundToInt()).append('|')
            append(bordersSig).append('|')
            append(layer.isBoxActive()).append(':').append(boxFill.mode.name).append(':')
            append(boxFill.solidColor).append(':').append(boxStopsSig).append(':')
            append((layer.boxOpacity * 100f).roundToInt()).append(':')
            append(layer.badgeCornerRadius.roundToInt()).append(':').append(layer.badgePadding.roundToInt()).append('|')
            append(layer.shadowEnabled).append(':').append(layer.shadowColor).append(':')
            append((layer.shadowOpacity * 100f).roundToInt()).append(':').append(layer.shadowOffsetX.roundToInt()).append(':')
            append(layer.shadowOffsetY.roundToInt()).append(':').append(layer.shadowBlur.roundToInt()).append('|')
            append(layer.innerShadowEnabled).append(':').append(layer.innerShadowColor).append(':')
            append((layer.innerShadowOpacity * 100f).roundToInt()).append(':').append(layer.innerShadowOffsetX.roundToInt()).append(':')
            append(layer.innerShadowOffsetY.roundToInt()).append(':').append(layer.innerShadowBlur.roundToInt()).append('|')
            append(layer.extrudeEnabled).append(':').append(layer.extrudeDepth).append(':')
            append(layer.extrudeAngle.roundToInt()).append(':').append(layer.extrudeColorMode.name).append(':')
            append(layer.extrudeColor1).append(':').append(layer.extrudeColor2).append(':')
            append(layer.extrudeDarken.roundToInt()).append('|')
            append(layer.embossEnabled).append(':').append((layer.embossIntensity * 100f).roundToInt()).append(':')
            append((layer.embossBevel * 10f).roundToInt()).append(':').append((layer.embossHardness * 100f).roundToInt()).append(':')
            append(layer.embossLightAngle.roundToInt()).append(':').append(layer.embossIncludeOutline).append('|')
            append(layer.reflectionEnabled).append(':').append(layer.reflectionGap.roundToInt()).append(':')
            append((layer.reflectionLength * 100f).roundToInt()).append(':').append((layer.reflectionStrength * 100f).roundToInt()).append('|')
            append(layer.fadeEnabled).append(':').append((layer.fadeFrom * 100f).roundToInt()).append(':')
            append((layer.fadeTo * 100f).roundToInt())
        }
    }

    private fun createTextPaint(context: Context, layer: TextLayer): TextPaint {
        val baseTypeface = resolveStyledTypeface(context, layer)
        return TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = layer.fontSize.coerceIn(10f, 700f)
            typeface = baseTypeface
            letterSpacing = layer.letterSpacing.coerceIn(-0.4f, 1.5f)
            isUnderlineText = layer.underline
            isStrikeThruText = layer.strikethrough
            isFakeBoldText = layer.bold && !baseTypeface.isBold
        }
    }

    private fun renderTextEffectsPipeline(
        context: Context,
        targetCanvas: Canvas,
        layer: TextLayer,
        displayText: String,
        basePaint: TextPaint,
        textWidth: Int,
        textHeight: Float,
        horizOffset: Float,
        vertOffset: Float,
        textBoundsLocal: RectF,
        align: Layout.Alignment,
        borders: List<TextBorder>,
        isCurved: Boolean,
        alphaMul: Float,
        maxImgDim: Int
    ) {
        val totalBorderWidth = borders.sumOf { it.width.toDouble() }.toFloat()
        val extrudePad = if (layer.extrudeEnabled) layer.extrudeDepth.coerceIn(1, 120).toFloat() else 0f
        val shadowPad = if (layer.shadowEnabled) {
            layer.shadowBlur.coerceIn(0f, 80f) + max(abs(layer.shadowOffsetX), abs(layer.shadowOffsetY))
        } else 0f
        val effectPad = (totalBorderWidth + extrudePad + shadowPad + 32f).coerceIn(32f, 360f)

        val coreW = textWidth.toFloat()
        val coreH = textHeight
        val contentLeft = min(0f, textBoundsLocal.left)
        val contentTop = min(0f, textBoundsLocal.top)
        val contentRight = max(coreW, textBoundsLocal.right)
        val contentBottom = max(coreH, textBoundsLocal.bottom)

        val originX = -contentLeft + effectPad
        val originY = -contentTop + effectPad
        val rawBmpW = ((contentRight - contentLeft) + effectPad * 2f).roundToInt().coerceAtLeast(64)
        val rawBmpH = ((contentBottom - contentTop) + effectPad * 2f).roundToInt().coerceAtLeast(64)

        val cap = maxImgDim.coerceIn(1024, 2400)
        val downScale = min(1f, min(cap.toFloat() / rawBmpW.toFloat(), cap.toFloat() / rawBmpH.toFloat()))
        val bmpW = (rawBmpW * downScale).roundToInt().coerceAtLeast(32)
        val bmpH = (rawBmpH * downScale).roundToInt().coerceAtLeast(32)

        fun drawGlyphPass(c: Canvas, paint: TextPaint) {
            c.save()
            c.scale(downScale, downScale)
            c.translate(originX, originY)
            if (isCurved) {
                drawCurvedText(c, displayText, paint, coreW, coreH, layer.curveAmount)
            } else {
                buildStaticLayout(displayText, paint, textWidth, align, layer).draw(c)
            }
            c.restore()
        }

        // A. Render Filled Text Art (+ Inner Shadow + optional Emboss on text)
        val fillBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val fillCanvas = Canvas(fillBmp)
        val fillPaint = TextPaint(basePaint)
        val fillSpec = layer.resolvedFill()
        PaintShaderFactory.applyFillSpec(
            context,
            fillPaint,
            fillSpec,
            textBoundsLocal.width().coerceAtLeast(coreW),
            textBoundsLocal.height().coerceAtLeast(coreH),
            maxImgDim
        )
        drawGlyphPass(fillCanvas, fillPaint)

        // Inner Shadow (clipped to fillBmp alpha via SRC_IN)
        if (layer.innerShadowEnabled) {
            applyInnerShadow(fillBmp, layer, downScale)
        }

        // B. Build complete styled text bitmap (Extrude -> Outward Borders -> Fill -> Emboss)
        val styledBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val styledCanvas = Canvas(styledBmp)

        // B1. 3D Extrude behind borders & fill
        if (layer.extrudeEnabled) {
            val depth = layer.extrudeDepth.coerceIn(1, 120)
            val rad = Math.toRadians(layer.extrudeAngle.toDouble())
            val dx = cos(rad).toFloat()
            val dy = sin(rad).toFloat()
            val baseSolidColor = when (fillSpec.mode) {
                FillMode.SOLID -> fillSpec.solidColor.toInt()
                FillMode.GRADIENT -> fillSpec.gradientStops.firstOrNull()?.color?.toInt() ?: layer.textColor.toInt()
                else -> layer.textColor.toInt()
            }
            val darkenRatio = (layer.extrudeDarken / 100f).coerceIn(0f, 0.95f)
            val stepCount = min(depth, 60)
            val stepSize = depth.toFloat() / stepCount.toFloat()

            // Reuse silhouette bitmap of outermost shape (borders if any, else text) for crisp fast extrusion
            val extrudeSource = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val exSrcCanvas = Canvas(extrudeSource)
            if (borders.isNotEmpty()) {
                val outerPaint = TextPaint(basePaint).apply {
                    style = Paint.Style.FILL_AND_STROKE
                    strokeWidth = totalBorderWidth * 2f
                    strokeJoin = Paint.Join.ROUND
                    color = Color.WHITE
                }
                drawGlyphPass(exSrcCanvas, outerPaint)
            } else {
                val solidP = TextPaint(basePaint).apply { color = Color.WHITE }
                drawGlyphPass(exSrcCanvas, solidP)
            }

            val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            for (s in stepCount downTo 1) {
                val t = s.toFloat() / stepCount.toFloat()
                val stepColor = when (layer.extrudeColorMode) {
                    ExtrudeColorMode.AUTO_SHADED -> darkenColor(baseSolidColor, darkenRatio * (0.35f + 0.65f * t))
                    ExtrudeColorMode.SOLID -> darkenColor(layer.extrudeColor1.toInt(), darkenRatio * t * 0.6f)
                    ExtrudeColorMode.GRADIENT -> lerpColor(layer.extrudeColor1.toInt(), layer.extrudeColor2.toInt(), t)
                }
                tintPaint.colorFilter = PorterDuffColorFilter(stepColor, PorterDuff.Mode.SRC_IN)
                val ox = dx * s * stepSize * downScale
                val oy = dy * s * stepSize * downScale
                styledCanvas.drawBitmap(extrudeSource, ox, oy, tintPaint)
            }
            extrudeSource.recycle()
        }

        // B2. Unlimited Outward Stacked Borders (drawn from outermost cumulative width down to Border 1)
        if (borders.isNotEmpty()) {
            var cumulative = totalBorderWidth
            for (i in borders.lastIndex downTo 0) {
                val b = borders[i]
                val bp = TextPaint(basePaint).apply {
                    shader = null
                    style = Paint.Style.STROKE
                    strokeWidth = (cumulative * 2f).coerceAtLeast(1f)
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                    color = b.color.toInt()
                }
                drawGlyphPass(styledCanvas, bp)
                cumulative -= b.width
            }
        }

        // B3. Main Fill (+ Inner Shadow)
        if (layer.embossEnabled && !layer.embossIncludeOutline) {
            applyEmboss(fillBmp, layer, downScale)
        }
        styledCanvas.drawBitmap(fillBmp, 0f, 0f, null)
        fillBmp.recycle()

        // Optional Emboss including outline
        if (layer.embossEnabled && layer.embossIncludeOutline) {
            applyEmboss(styledBmp, layer, downScale)
        }

        val visualSpanH = textBoundsLocal.height().coerceAtLeast(coreH)

        // B4. Fade Mask (top -> bottom alpha ramp via DST_IN)
        if (layer.fadeEnabled) {
            applyFadeMask(styledBmp, (originY + textBoundsLocal.top) * downScale, visualSpanH * downScale, layer.fadeFrom, layer.fadeTo)
        }

        // C. Composite onto targetCanvas: Outer Shadow -> Styled Text -> Reflection
        val invScale = 1f / downScale
        val destRect = RectF(
            horizOffset - originX,
            vertOffset - originY,
            horizOffset - originX + bmpW * invScale,
            vertOffset - originY + bmpH * invScale
        )

        // C1. Outer Shadow / Glow
        if (layer.shadowEnabled) {
            val blurPx = (layer.shadowBlur * downScale).coerceIn(0.5f, 72f)
            val alphaBmp = styledBmp.extractAlpha()
            val shPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                val rgb = layer.shadowColor.toInt()
                color = Color.argb(
                    (layer.shadowOpacity.coerceIn(0f, 1f) * alphaMul * 255f).toInt().coerceIn(0, 255),
                    Color.red(rgb),
                    Color.green(rgb),
                    Color.blue(rgb)
                )
                if (blurPx > 0.8f) {
                    maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                }
            }
            val shDest = RectF(destRect).apply {
                offset(layer.shadowOffsetX, layer.shadowOffsetY)
            }
            targetCanvas.drawBitmap(alphaBmp, null, shDest, shPaint)
            alphaBmp.recycle()
        }

        // C2. Draw Styled Text
        val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (alphaMul * 255f).toInt().coerceIn(0, 255)
        }
        targetCanvas.drawBitmap(styledBmp, null, destRect, mainPaint)

        // C3. Reflection (vertically flipped copy below text with linear alpha fade)
        if (layer.reflectionEnabled) {
            val reflBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val rc = Canvas(reflBmp)
            rc.save()
            val flipCenterY = (originY + textBoundsLocal.centerY()) * downScale
            rc.scale(1f, -1f, bmpW * 0.5f, flipCenterY)
            rc.drawBitmap(styledBmp, 0f, 0f, null)
            rc.restore()

            val topY = (originY + textBoundsLocal.top) * downScale
            val reflLenPx = (visualSpanH * layer.reflectionLength.coerceIn(0.1f, 1f) * downScale).coerceAtLeast(8f)
            val maxAlpha = (layer.reflectionStrength.coerceIn(0.05f, 1f) * 255f).toInt().coerceIn(1, 255)
            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                shader = LinearGradient(
                    0f, topY,
                    0f, topY + reflLenPx,
                    intArrayOf(Color.argb(maxAlpha, 255, 255, 255), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            rc.drawRect(0f, 0f, bmpW.toFloat(), bmpH.toFloat(), maskPaint)

            val reflDest = RectF(destRect).apply {
                offset(0f, visualSpanH + layer.reflectionGap)
            }
            targetCanvas.drawBitmap(reflBmp, null, reflDest, mainPaint)
            reflBmp.recycle()
        }

        styledBmp.recycle()
    }

    private fun drawStackedBordersDirect(
        canvas: Canvas,
        displayText: String,
        basePaint: TextPaint,
        textWidth: Int,
        align: Layout.Alignment,
        layer: TextLayer,
        borders: List<TextBorder>,
        alphaMul: Float
    ) {
        if (borders.isEmpty()) return
        var cumulative = borders.sumOf { it.width.toDouble() }.toFloat()
        for (i in borders.lastIndex downTo 0) {
            val b = borders[i]
            val strokePaint = TextPaint(basePaint).apply {
                shader = null
                style = Paint.Style.STROKE
                strokeWidth = (cumulative * 2f).coerceAtLeast(1f)
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = b.color.toInt()
                alpha = (Color.alpha(b.color.toInt()) * alphaMul).toInt().coerceIn(0, 255)
            }
            buildStaticLayout(displayText, strokePaint, textWidth, align, layer).draw(canvas)
            cumulative -= b.width
        }
    }

    private fun drawCurvedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        boxW: Float,
        boxH: Float,
        curvePercent: Float
    ) {
        val singleLine = text.replace('\n', ' ')
        val textLen = paint.measureText(singleLine).coerceAtLeast(1f)
        val clamped = curvePercent.coerceIn(-100f, 100f)
        val sweepDeg = (abs(clamped) / 100f) * 320f
        if (sweepDeg < 2f) {
            canvas.drawText(singleLine, (boxW - textLen) * 0.5f, boxH * 0.75f, paint)
            return
        }

        val sweepRad = Math.toRadians(sweepDeg.toDouble()).toFloat()
        val radius = (textLen / sweepRad).coerceIn(paint.textSize * 0.9f, 5000f)
        val cx = boxW * 0.5f
        val path = Path()

        val originalAlign = paint.textAlign
        paint.textAlign = Paint.Align.CENTER

        if (clamped > 0f) {
            // Arch upward (rainbow)
            val cy = boxH * 0.5f + radius - paint.textSize * 0.25f
            val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            val startAngle = -90f - sweepDeg * 0.5f
            path.addArc(oval, startAngle, sweepDeg)
            canvas.drawTextOnPath(singleLine, path, 0f, 0f, paint)
        } else {
            // Smile downward (bowl)
            val cy = boxH * 0.5f - radius + paint.textSize * 0.25f
            val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            val startAngle = 90f + sweepDeg * 0.5f
            path.addArc(oval, startAngle, -sweepDeg)
            canvas.drawTextOnPath(singleLine, path, 0f, paint.textSize * 0.3f, paint)
        }

        paint.textAlign = originalAlign
    }

    private fun computeTextContentBounds(
        displayText: String,
        basePaint: TextPaint,
        baseLayout: StaticLayout,
        coreW: Float,
        coreH: Float,
        isCurved: Boolean,
        curveAmount: Float
    ): RectF {
        if (isCurved) {
            return computeCurvedTextBounds(displayText, basePaint, coreW, coreH, curveAmount)
        }
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        for (i in 0 until baseLayout.lineCount) {
            minX = min(minX, baseLayout.getLineLeft(i))
            maxX = max(maxX, baseLayout.getLineRight(i))
        }
        if (!minX.isFinite() || !maxX.isFinite() || maxX <= minX) {
            minX = 0f
            maxX = coreW
        }
        return RectF(minX, 0f, maxX, coreH)
    }

    private fun computeCurvedTextBounds(
        text: String,
        paint: TextPaint,
        boxW: Float,
        boxH: Float,
        curvePercent: Float
    ): RectF {
        val singleLine = text.replace('\n', ' ')
        val textLen = paint.measureText(singleLine).coerceAtLeast(1f)
        val clamped = curvePercent.coerceIn(-100f, 100f)
        val sweepDeg = (abs(clamped) / 100f) * 320f
        val fm = paint.fontMetrics
        if (sweepDeg < 2f) {
            val left = (boxW - textLen) * 0.5f
            val baselineY = boxH * 0.75f
            return RectF(left, baselineY + fm.ascent, left + textLen, baselineY + fm.descent)
        }

        val sweepRad = Math.toRadians(sweepDeg.toDouble()).toFloat()
        val radius = (textLen / sweepRad).coerceIn(paint.textSize * 0.9f, 5000f)
        val cx = boxW * 0.5f

        val cy: Float
        val startDeg: Float
        val endDeg: Float
        val rOuter: Float
        val rInner: Float

        if (clamped > 0f) {
            cy = boxH * 0.5f + radius - paint.textSize * 0.25f
            startDeg = -90f - sweepDeg * 0.5f
            endDeg = -90f + sweepDeg * 0.5f
            rOuter = radius - fm.ascent
            rInner = (radius - fm.descent).coerceAtLeast(0f)
        } else {
            cy = boxH * 0.5f - radius + paint.textSize * 0.25f
            startDeg = 90f - sweepDeg * 0.5f
            endDeg = 90f + sweepDeg * 0.5f
            val vOff = paint.textSize * 0.3f
            val rBase = radius + vOff
            rOuter = rBase + fm.descent
            rInner = (rBase + fm.ascent).coerceAtLeast(0f)
        }

        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        fun includeAngle(deg: Float) {
            val rad = Math.toRadians(deg.toDouble())
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val ox = cx + rOuter * cosA
            val oy = cy + rOuter * sinA
            val ix = cx + rInner * cosA
            val iy = cy + rInner * sinA
            minX = min(minX, min(ox, ix))
            maxX = max(maxX, max(ox, ix))
            minY = min(minY, min(oy, iy))
            maxY = max(maxY, max(oy, iy))
        }

        val steps = 72
        for (i in 0..steps) {
            val deg = startDeg + (endDeg - startDeg) * (i.toFloat() / steps.toFloat())
            includeAngle(deg)
        }
        val cardinals = floatArrayOf(-270f, -180f, -90f, 0f, 90f, 180f, 270f)
        for (cDeg in cardinals) {
            if (cDeg in startDeg..endDeg) includeAngle(cDeg)
        }
        if (!minX.isFinite() || !minY.isFinite() || !maxX.isFinite() || !maxY.isFinite()) {
            return RectF(0f, 0f, boxW, boxH)
        }
        return RectF(minX, minY, maxX, maxY)
    }

    private fun applyInnerShadow(fillBmp: Bitmap, layer: TextLayer, downScale: Float) {
        val w = fillBmp.width
        val h = fillBmp.height
        val invBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val ic = Canvas(invBmp)
        val rgb = layer.innerShadowColor.toInt()
        val shadowColor = Color.argb(
            (layer.innerShadowOpacity.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255),
            Color.red(rgb),
            Color.green(rgb),
            Color.blue(rgb)
        )
        // Fill inverse mask with shadow color, then punch out shifted text silhouette
        ic.drawColor(shadowColor)
        val punchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
        ic.drawBitmap(
            fillBmp,
            layer.innerShadowOffsetX * downScale,
            layer.innerShadowOffsetY * downScale,
            punchPaint
        )

        // Blur the punched shadow mask
        val blurPx = (layer.innerShadowBlur * downScale).coerceIn(0.5f, 48f)
        val blurredBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val bc = Canvas(blurredBmp)
        val blurPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = shadowColor
            if (blurPx > 0.8f) {
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }
        }
        val alphaMask = invBmp.extractAlpha()
        bc.drawBitmap(alphaMask, 0f, 0f, blurPaint)
        alphaMask.recycle()
        invBmp.recycle()

        // Composite blurred inner shadow strictly inside fillBmp via SRC_ATOP
        val fc = Canvas(fillBmp)
        val atopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        fc.drawBitmap(blurredBmp, 0f, 0f, atopPaint)
        blurredBmp.recycle()
    }

    private fun applyEmboss(targetBmp: Bitmap, layer: TextLayer, downScale: Float) {
        val w = targetBmp.width
        val h = targetBmp.height
        val rad = Math.toRadians(layer.embossLightAngle.toDouble())
        val bevelDist = (layer.embossBevel * downScale).coerceIn(1f, 24f)
        val dx = (cos(rad) * bevelDist).toFloat()
        val dy = (sin(rad) * bevelDist).toFloat()
        val intensity = layer.embossIntensity.coerceIn(0f, 1f)
        val blurR = ((1f - layer.embossHardness.coerceIn(0f, 1f)) * bevelDist * 1.4f + 0.8f).coerceIn(0.8f, 24f)

        val alphaSrc = targetBmp.extractAlpha()
        val tc = Canvas(targetBmp)

        fun drawBevelEdge(offsetX: Float, offsetY: Float, colorInt: Int) {
            val edgeBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val ec = Canvas(edgeBmp)
            val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorInt }
            ec.drawBitmap(alphaSrc, 0f, 0f, fillP)
            val cutP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            }
            ec.drawBitmap(alphaSrc, offsetX, offsetY, cutP)

            val blurredEdge = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val bc = Canvas(blurredEdge)
            val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorInt
                maskFilter = BlurMaskFilter(blurR, BlurMaskFilter.Blur.NORMAL)
            }
            val eAlpha = edgeBmp.extractAlpha()
            bc.drawBitmap(eAlpha, 0f, 0f, bp)
            eAlpha.recycle()
            edgeBmp.recycle()

            val atop = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            }
            tc.drawBitmap(blurredEdge, 0f, 0f, atop)
            blurredEdge.recycle()
        }

        val hiAlpha = (intensity * 210f).toInt().coerceIn(0, 255)
        val loAlpha = (intensity * 195f).toInt().coerceIn(0, 255)
        drawBevelEdge(dx, dy, Color.argb(hiAlpha, 255, 255, 255))
        drawBevelEdge(-dx, -dy, Color.argb(loAlpha, 0, 0, 0))
        alphaSrc.recycle()
    }

    private fun applyFadeMask(bmp: Bitmap, topY: Float, contentH: Float, fromRatio: Float, toRatio: Float) {
        val c = Canvas(bmp)
        val f = fromRatio.coerceIn(0f, 0.99f)
        val t = toRatio.coerceIn(f + 0.01f, 1f)
        val y0 = topY + contentH * f
        val y1 = topY + contentH * t
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            shader = LinearGradient(
                0f, y0,
                0f, y1,
                intArrayOf(Color.WHITE, Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(), maskPaint)
    }

    private fun buildStaticLayout(
        displayText: String,
        paint: TextPaint,
        textWidth: Int,
        align: Layout.Alignment,
        layer: TextLayer
    ): StaticLayout {
        val builder = StaticLayout.Builder
            .obtain(displayText, 0, displayText.length, paint, textWidth)
            .setAlignment(align)
            .setLineSpacing(0f, layer.lineHeightMultiplier.coerceIn(0.6f, 2.5f))
            .setIncludePad(false)
        if (layer.alignment == TextAlignOption.JUSTIFY && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
        }
        if (layer.isRtl) {
            builder.setTextDirection(TextDirectionHeuristics.RTL)
        }
        return builder.build()
    }

    private fun resolveStyledTypeface(context: Context, layer: TextLayer): Typeface {
        return FontLibrary.resolveTypeface(
            context = context,
            customFontId = layer.customFontName,
            preset = layer.fontStyle,
            bold = layer.bold,
            italic = layer.italic
        )
    }

    private fun darkenColor(argb: Int, amount: Float): Int {
        val factor = (1f - amount.coerceIn(0f, 0.95f))
        return Color.argb(
            Color.alpha(argb),
            (Color.red(argb) * factor).roundToInt().coerceIn(0, 255),
            (Color.green(argb) * factor).roundToInt().coerceIn(0, 255),
            (Color.blue(argb) * factor).roundToInt().coerceIn(0, 255)
        )
    }

    private fun lerpColor(c1: Int, c2: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        return Color.argb(
            (Color.alpha(c1) + (Color.alpha(c2) - Color.alpha(c1)) * k).roundToInt(),
            (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * k).roundToInt(),
            (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * k).roundToInt(),
            (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * k).roundToInt()
        )
    }
}
