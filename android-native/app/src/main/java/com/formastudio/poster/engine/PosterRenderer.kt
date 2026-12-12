package com.formastudio.poster.engine

import android.content.Context
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.formastudio.poster.model.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

object PosterRenderer {

    fun drawDocument(
        context: Context,
        canvas: Canvas,
        doc: PosterDocument,
        forExport: Boolean = false,
        maxExportDim: Int = 2400
    ) {
        val w = doc.width.toFloat()
        val h = doc.height.toFloat()
        val maxImgDim = if (forExport) maxExportDim.coerceIn(1280, 4096) else 1280

        canvas.save()
        canvas.clipRect(0f, 0f, w, h)

        // 1. Background
        drawBackground(context, canvas, doc.background, w, h, maxImgDim, forExport)

        // 2. Layers
        for (layer in doc.layers) {
            if (!layer.visible) continue
            drawLayer(context, canvas, layer, maxImgDim)
        }

        // 3. Vignette overlay (skip on transparent PNG backdrop)
        if (doc.background.type != BackgroundType.TRANSPARENT && doc.background.vignetteAmount > 0.01f) {
            drawVignette(canvas, w, h, doc.background.vignetteAmount)
        }

        // 4. Film Grain texture
        if (doc.background.type != BackgroundType.TRANSPARENT && doc.background.grainAmount > 0.01f) {
            drawGrain(canvas, w, h, doc.background.grainAmount)
        }

        canvas.restore()
    }

    private fun drawBackground(
        context: Context,
        canvas: Canvas,
        bg: PosterBackground,
        w: Float,
        h: Float,
        maxImgDim: Int,
        forExport: Boolean
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        when (bg.type) {
            BackgroundType.TRANSPARENT -> {
                if (!forExport) {
                    // Subtle studio alpha checkerboard on live canvas
                    val tile = 44f
                    val light = Paint().apply { color = 0xFFD8DEE9.toInt() }
                    val dark = Paint().apply { color = 0xFFB8C2D1.toInt() }
                    var y = 0f
                    var row = 0
                    while (y < h) {
                        var x = 0f
                        var col = 0
                        while (x < w) {
                            canvas.drawRect(x, y, x + tile, y + tile, if ((row + col) % 2 == 0) light else dark)
                            x += tile
                            col++
                        }
                        y += tile
                        row++
                    }
                }
            }
            BackgroundType.SOLID -> {
                paint.color = bg.solidColor.toInt()
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            BackgroundType.GRADIENT -> {
                val rad = Math.toRadians(bg.gradientAngle.toDouble())
                val cx = w * 0.5f
                val cy = h * 0.5f
                val halfDiag = hypot(w.toDouble(), h.toDouble()).toFloat() * 0.5f
                val dx = (cos(rad) * halfDiag).toFloat()
                val dy = (sin(rad) * halfDiag).toFloat()

                val colors = if (bg.gradientMid != null) {
                    intArrayOf(bg.gradientStart.toInt(), bg.gradientMid.toInt(), bg.gradientEnd.toInt())
                } else {
                    intArrayOf(bg.gradientStart.toInt(), bg.gradientEnd.toInt())
                }
                val positions = if (bg.gradientMid != null) {
                    floatArrayOf(0f, 0.5f, 1f)
                } else {
                    floatArrayOf(0f, 1f)
                }

                paint.shader = LinearGradient(
                    cx - dx, cy - dy,
                    cx + dx, cy + dy,
                    colors,
                    positions,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            BackgroundType.IMAGE -> {
                paint.color = bg.solidColor.toInt()
                canvas.drawRect(0f, 0f, w, h, paint)

                val bmp = if (!bg.customImageUri.isNullOrBlank()) {
                    BitmapCache.getUriBitmap(context, bg.customImageUri, maxImgDim)
                } else {
                    BitmapCache.getDrawableBitmap(context, bg.imageResName, maxImgDim)
                }
                if (bmp != null) {
                    drawBitmapCenterCrop(canvas, bmp, RectF(0f, 0f, w, h), paint)
                }
                if (bg.scrimOpacity > 0.01f) {
                    val scrimPaint = Paint().apply {
                        color = bg.scrimColor.toInt()
                        alpha = (bg.scrimOpacity.coerceIn(0f, 1f) * 255f).toInt()
                    }
                    canvas.drawRect(0f, 0f, w, h, scrimPaint)
                }
            }
        }
    }

    private fun drawLayer(
        context: Context,
        canvas: Canvas,
        layer: PosterLayer,
        maxImgDim: Int
    ) {
        val cx = layer.x + layer.width * 0.5f
        val cy = layer.y + layer.height * 0.5f

        canvas.save()
        if (layer.rotation != 0f) {
            canvas.rotate(layer.rotation, cx, cy)
        }
        canvas.translate(layer.x, layer.y)

        when (layer) {
            is ShapeLayer -> drawShapeLayer(canvas, layer)
            is ImageLayer -> drawImageLayer(context, canvas, layer, maxImgDim)
            is TextLayer -> drawTextLayer(canvas, layer)
            is SvgLayer -> drawSvgLayer(context, canvas, layer)
        }

        canvas.restore()
    }

    private fun drawShapeLayer(canvas: Canvas, layer: ShapeLayer) {
        val w = layer.width
        val h = layer.height
        val alphaMultiplier = layer.opacity.coerceIn(0f, 1f)
        val path = buildShapePath(layer.shapeKind, w, h, layer.cornerRadius)

        if (layer.fillEnabled) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = layer.fillColor.toInt()
                alpha = (Color.alpha(layer.fillColor.toInt()) * alphaMultiplier).toInt()
                if (layer.shadowEnabled) {
                    setShadowLayer(
                        layer.shadowBlur.coerceAtLeast(1f),
                        0f,
                        layer.shadowBlur * 0.35f,
                        layer.shadowColor.toInt()
                    )
                }
            }
            canvas.drawPath(path, fillPaint)
        }

        if (layer.strokeWidth > 0.5f) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = layer.strokeWidth
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = layer.strokeColor.toInt()
                alpha = (Color.alpha(layer.strokeColor.toInt()) * alphaMultiplier).toInt()
            }
            canvas.drawPath(path, strokePaint)
        }
    }

    private fun drawImageLayer(
        context: Context,
        canvas: Canvas,
        layer: ImageLayer,
        maxImgDim: Int
    ) {
        val rect = RectF(0f, 0f, layer.width, layer.height)
        val clipPath = Path().apply {
            addRoundRect(rect, layer.cornerRadius, layer.cornerRadius, Path.Direction.CW)
        }

        val bmp = if (!layer.customImageUri.isNullOrBlank()) {
            BitmapCache.getUriBitmap(context, layer.customImageUri, maxImgDim)
        } else {
            BitmapCache.getDrawableBitmap(context, layer.imageResName, maxImgDim)
        }

        canvas.save()
        canvas.clipPath(clipPath)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (layer.opacity.coerceIn(0f, 1f) * 255f).toInt()
            colorFilter = ColorMatrixColorFilter(
                buildColorMatrix(layer.brightness, layer.contrast, layer.saturation, layer.warmth)
            )
        }

        if (bmp != null) {
            drawBitmapCenterCrop(canvas, bmp, rect, paint)
        } else {
            val fallback = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1F2430.toInt() }
            canvas.drawRect(rect, fallback)
        }

        canvas.restore()

        if (layer.borderWidth > 0.5f) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = layer.borderWidth
                color = layer.borderColor.toInt()
                alpha = (Color.alpha(layer.borderColor.toInt()) * layer.opacity.coerceIn(0f, 1f)).toInt()
            }
            canvas.drawPath(clipPath, borderPaint)
        }
    }

    private fun drawSvgLayer(context: Context, canvas: Canvas, layer: SvgLayer) {
        val svg = if (!layer.customSvgContent.isNullOrBlank()) {
            SvgLibrary.getSvgFromXml(layer.customSvgContent)
        } else {
            SvgLibrary.getSvgFromAsset(context, layer.assetPath)
        } ?: return

        canvas.save()
        if (layer.flipH || layer.flipV) {
            canvas.scale(
                if (layer.flipH) -1f else 1f,
                if (layer.flipV) -1f else 1f,
                layer.width * 0.5f,
                layer.height * 0.5f
            )
        }
        SvgLibrary.renderSvgToRect(
            svg = svg,
            canvas = canvas,
            width = layer.width,
            height = layer.height,
            tintColor = layer.tintColor,
            gradientEndColor = layer.gradientEndColor,
            shadowEnabled = layer.shadowEnabled,
            shadowColor = layer.shadowColor,
            shadowBlur = layer.shadowBlur,
            opacity = layer.opacity
        )
        canvas.restore()
    }

    private fun drawTextLayer(canvas: Canvas, layer: TextLayer) {
        val alphaMultiplier = layer.opacity.coerceIn(0f, 1f)
        val displayText = if (layer.uppercase) layer.text.uppercase() else layer.text

        val badgeColor = layer.badgeBgColor
        if (badgeColor != null) {
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = badgeColor.toInt()
                alpha = (Color.alpha(badgeColor.toInt()) * alphaMultiplier).toInt()
            }
            val r = min(layer.badgeCornerRadius, min(layer.width, layer.height) * 0.5f)
            canvas.drawRoundRect(RectF(0f, 0f, layer.width, layer.height), r, r, badgePaint)
        }

        val horizontalPad = if (badgeColor != null) layer.badgePadding else 0f
        val textWidth = (layer.width - horizontalPad * 2f).coerceAtLeast(16f).toInt()

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = layer.fontSize
            typeface = resolveTypeface(layer.fontStyle)
            letterSpacing = layer.letterSpacing
            color = layer.textColor.toInt()
            alpha = (Color.alpha(layer.textColor.toInt()) * alphaMultiplier).toInt()
            if (layer.shadowEnabled) {
                setShadowLayer(
                    layer.shadowBlur.coerceAtLeast(1f),
                    0f,
                    layer.shadowBlur * 0.35f,
                    layer.shadowColor.toInt()
                )
            }
        }

        val align = when (layer.alignment) {
            TextAlignOption.LEFT -> Layout.Alignment.ALIGN_NORMAL
            TextAlignOption.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignOption.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        val layout = StaticLayout.Builder
            .obtain(displayText, 0, displayText.length, textPaint, textWidth)
            .setAlignment(align)
            .setLineSpacing(0f, layer.lineHeightMultiplier.coerceIn(0.75f, 2.2f))
            .setIncludePad(false)
            .build()

        // Optional Gradient Text Fill
        val gradEnd = layer.textGradientEnd
        if (gradEnd != null) {
            textPaint.shader = LinearGradient(
                0f, 0f,
                textWidth.toFloat(), layout.height.toFloat().coerceAtLeast(layer.fontSize),
                layer.textColor.toInt(),
                gradEnd.toInt(),
                Shader.TileMode.CLAMP
            )
        }

        val verticalOffset = if (badgeColor != null) {
            ((layer.height - layout.height) * 0.5f).coerceAtLeast(0f)
        } else {
            0f
        }

        canvas.save()
        canvas.translate(horizontalPad, verticalOffset)

        if (layer.strokeWidth > 0.5f) {
            val strokePaint = TextPaint(textPaint).apply {
                shader = null
                clearShadowLayer()
                style = Paint.Style.STROKE
                strokeWidth = layer.strokeWidth * 2f
                strokeJoin = Paint.Join.ROUND
                color = layer.strokeColor.toInt()
                alpha = (Color.alpha(layer.strokeColor.toInt()) * alphaMultiplier).toInt()
            }
            val strokeLayout = StaticLayout.Builder
                .obtain(displayText, 0, displayText.length, strokePaint, textWidth)
                .setAlignment(align)
                .setLineSpacing(0f, layer.lineHeightMultiplier.coerceIn(0.75f, 2.2f))
                .setIncludePad(false)
                .build()
            strokeLayout.draw(canvas)
        }

        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawVignette(canvas: Canvas, w: Float, h: Float, strength: Float) {
        val cx = w * 0.5f
        val cy = h * 0.5f
        val radius = hypot(cx.toDouble(), cy.toDouble()).toFloat()
        val edgeAlpha = (strength.coerceIn(0f, 1f) * 210f).toInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(0x00000000, Color.argb((edgeAlpha * 0.35f).toInt(), 0, 0, 0), Color.argb(edgeAlpha, 0, 0, 0)),
                floatArrayOf(0.45f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, paint)
    }

    private fun drawGrain(canvas: Canvas, w: Float, h: Float, strength: Float) {
        val grain = BitmapCache.getGrainTile()
        val paint = Paint().apply {
            shader = BitmapShader(grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            alpha = (strength.coerceIn(0f, 1f) * 140f).toInt()
        }
        canvas.drawRect(0f, 0f, w, h, paint)
    }

    private fun drawBitmapCenterCrop(canvas: Canvas, bitmap: Bitmap, dest: RectF, paint: Paint) {
        val bw = bitmap.width.toFloat()
        val bh = bitmap.height.toFloat()
        if (bw <= 0f || bh <= 0f) return

        val destRatio = dest.width() / dest.height()
        val bmpRatio = bw / bh

        val src = if (bmpRatio > destRatio) {
            val cropW = bh * destRatio
            val left = (bw - cropW) * 0.5f
            Rect(left.toInt(), 0, (left + cropW).toInt(), bh.toInt())
        } else {
            val cropH = bw / destRatio
            val top = (bh - cropH) * 0.5f
            Rect(0, top.toInt(), bw.toInt(), (top + cropH).toInt())
        }
        canvas.drawBitmap(bitmap, src, dest, paint)
    }

    fun resolveTypeface(style: FontStylePreset): Typeface = when (style) {
        FontStylePreset.DISPLAY_BOLD -> Typeface.create("sans-serif", Typeface.BOLD)
        FontStylePreset.EDITORIAL_SERIF -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
        FontStylePreset.GEOMETRIC_SANS -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
        FontStylePreset.CONDENSED_IMPACT -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
        FontStylePreset.TECH_MONO -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        FontStylePreset.SERIF_ITALIC -> Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        FontStylePreset.MINIMAL_LIGHT -> Typeface.create("sans-serif-light", Typeface.NORMAL)
        FontStylePreset.HEAVY_BLACK -> Typeface.create("sans-serif-black", Typeface.NORMAL)
    }

    fun buildShapePath(kind: ShapeKind, w: Float, h: Float, cornerRadius: Float): Path {
        val path = Path()
        when (kind) {
            ShapeKind.RECTANGLE -> {
                path.addRect(0f, 0f, w, h, Path.Direction.CW)
            }
            ShapeKind.ROUNDED_RECT -> {
                val r = min(cornerRadius, min(w, h) * 0.5f)
                path.addRoundRect(RectF(0f, 0f, w, h), r, r, Path.Direction.CW)
            }
            ShapeKind.CIRCLE -> {
                path.addOval(RectF(0f, 0f, w, h), Path.Direction.CW)
            }
            ShapeKind.PILL, ShapeKind.DIVIDER_LINE -> {
                val r = min(w, h) * 0.5f
                path.addRoundRect(RectF(0f, 0f, w, h), r, r, Path.Direction.CW)
            }
            ShapeKind.TRIANGLE -> {
                path.moveTo(w * 0.5f, 0f)
                path.lineTo(w, h)
                path.lineTo(0f, h)
                path.close()
            }
            ShapeKind.DIAMOND -> {
                path.moveTo(w * 0.5f, 0f)
                path.lineTo(w, h * 0.5f)
                path.lineTo(w * 0.5f, h)
                path.lineTo(0f, h * 0.5f)
                path.close()
            }
            ShapeKind.HEXAGON -> {
                addRegularPolygon(path, w, h, 6, -PI / 2.0)
            }
            ShapeKind.STAR_5 -> {
                addStar(path, w, h, 5, 0.44f)
            }
            ShapeKind.STARBURST_12 -> {
                addStar(path, w, h, 12, 0.72f)
            }
            ShapeKind.ARROW_RIGHT -> {
                path.moveTo(0f, h * 0.30f)
                path.lineTo(w * 0.56f, h * 0.30f)
                path.lineTo(w * 0.56f, 0f)
                path.lineTo(w, h * 0.50f)
                path.lineTo(w * 0.56f, h)
                path.lineTo(w * 0.56f, h * 0.70f)
                path.lineTo(0f, h * 0.70f)
                path.close()
            }
            ShapeKind.HEART -> {
                path.moveTo(w * 0.5f, h * 0.94f)
                path.cubicTo(w * 0.05f, h * 0.62f, 0f, h * 0.22f, w * 0.26f, h * 0.08f)
                path.cubicTo(w * 0.40f, 0f, w * 0.50f, h * 0.14f, w * 0.50f, h * 0.26f)
                path.cubicTo(w * 0.50f, h * 0.14f, w * 0.60f, 0f, w * 0.74f, h * 0.08f)
                path.cubicTo(w, h * 0.22f, w * 0.95f, h * 0.62f, w * 0.5f, h * 0.94f)
                path.close()
            }
            ShapeKind.BADGE_SEAL -> {
                addStar(path, w, h, 18, 0.86f)
            }
            ShapeKind.CORNER_FRAME -> {
                val t = min(w, h) * 0.11f
                path.addRect(0f, 0f, w, h, Path.Direction.CW)
                path.addRect(t, t, w - t, h - t, Path.Direction.CCW)
                path.fillType = Path.FillType.EVEN_ODD
            }
        }
        return path
    }

    private fun addRegularPolygon(path: Path, w: Float, h: Float, sides: Int, startRad: Double) {
        val cx = w * 0.5f
        val cy = h * 0.5f
        val rx = w * 0.5f
        val ry = h * 0.5f
        for (i in 0 until sides) {
            val angle = startRad + (2.0 * PI * i / sides)
            val px = cx + (cos(angle) * rx).toFloat()
            val py = cy + (sin(angle) * ry).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    private fun addStar(path: Path, w: Float, h: Float, points: Int, innerRatio: Float) {
        val cx = w * 0.5f
        val cy = h * 0.5f
        val rx = w * 0.5f
        val ry = h * 0.5f
        val total = points * 2
        val startRad = -PI / 2.0
        for (i in 0 until total) {
            val ratio = if (i % 2 == 0) 1f else innerRatio
            val angle = startRad + (PI * i / points)
            val px = cx + (cos(angle) * rx * ratio).toFloat()
            val py = cy + (sin(angle) * ry * ratio).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    private fun buildColorMatrix(
        brightness: Float,
        contrast: Float,
        saturation: Float,
        warmth: Float
    ): ColorMatrix {
        val result = ColorMatrix()

        val satMatrix = ColorMatrix().apply { setSaturation(saturation.coerceIn(0f, 2.2f)) }
        result.postConcat(satMatrix)

        val c = contrast.coerceIn(0.4f, 2.0f)
        val t = (-0.5f * c + 0.5f) * 255f + (brightness * 255f)
        val bcMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(bcMatrix)

        if (warmth != 0f) {
            val rScale = (1f + warmth * 0.22f).coerceIn(0.75f, 1.3f)
            val bScale = (1f - warmth * 0.22f).coerceIn(0.75f, 1.3f)
            val warmMatrix = ColorMatrix(
                floatArrayOf(
                    rScale, 0f, 0f, 0f, 0f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, bScale, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            result.postConcat(warmMatrix)
        }
        return result
    }

    fun drawPrintCropMarks(canvas: Canvas, contentWidth: Float, contentHeight: Float, margin: Float) {
        val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            strokeWidth = 2.5f
            style = Paint.Style.STROKE
        }
        val gap = margin * 0.22f
        val len = margin * 0.65f
        val left = margin
        val top = margin
        val right = margin + contentWidth
        val bottom = margin + contentHeight

        canvas.drawLine(left - gap - len, top, left - gap, top, markPaint)
        canvas.drawLine(left, top - gap - len, left, top - gap, markPaint)
        canvas.drawLine(right + gap, top, right + gap + len, top, markPaint)
        canvas.drawLine(right, top - gap - len, right, top - gap, markPaint)
        canvas.drawLine(left - gap - len, bottom, left - gap, bottom, markPaint)
        canvas.drawLine(left, bottom + gap, left, bottom + gap + len, markPaint)
        canvas.drawLine(right + gap, bottom, right + gap + len, bottom, markPaint)
        canvas.drawLine(right, bottom + gap, right, bottom + gap + len, markPaint)
    }
}
