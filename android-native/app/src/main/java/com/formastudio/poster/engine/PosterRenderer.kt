package com.formastudio.poster.engine

import android.content.Context
import android.graphics.*
import com.formastudio.poster.model.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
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

        val fx = doc.pageFx
        val hasPageColorFx = !fx.isNeutral()

        val allFxSave = if (hasPageColorFx && fx.applyToEverything) {
            val fxPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(
                    ImageEffectsEngine.buildColorMatrix(
                        brightness = fx.brightness,
                        contrast = fx.contrast,
                        saturation = fx.saturation,
                        hueDeg = fx.hue
                    )
                )
            }
            canvas.saveLayer(RectF(0f, 0f, w, h), fxPaint)
        } else -1

        // 1. Background (with PageFx applied to background when !applyToEverything)
        val bgFxSave = if (hasPageColorFx && !fx.applyToEverything) {
            val fxPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(
                    ImageEffectsEngine.buildColorMatrix(
                        brightness = fx.brightness,
                        contrast = fx.contrast,
                        saturation = fx.saturation,
                        hueDeg = fx.hue
                    )
                )
            }
            canvas.saveLayer(RectF(0f, 0f, w, h), fxPaint)
        } else -1

        drawBackground(context, canvas, doc.background, w, h, maxImgDim, forExport)

        if (bgFxSave >= 0) {
            canvas.restoreToCount(bgFxSave)
        }

        // 2. Layers
        for (layer in doc.layers) {
            if (!layer.visible) continue
            val blendInTarget = layer.blendInLayerId?.let { tid ->
                doc.layers.firstOrNull { it.id == tid && it.visible && it.id != layer.id }
            }
            if (blendInTarget != null) {
                drawLayerWithBlendInMask(context, canvas, layer, blendInTarget, w, h, maxImgDim)
            } else {
                drawLayer(context, canvas, layer, maxImgDim)
            }
        }

        // 3. Vignette overlay
        if (doc.background.type != BackgroundType.TRANSPARENT && doc.background.vignetteAmount > 0.01f) {
            drawVignette(canvas, w, h, doc.background.vignetteAmount, fx.vignetteColor)
        }

        // 4. Film Grain texture
        if (doc.background.type != BackgroundType.TRANSPARENT && doc.background.grainAmount > 0.01f) {
            drawGrain(canvas, w, h, doc.background.grainAmount)
        }

        if (allFxSave >= 0) {
            canvas.restoreToCount(allFxSave)
        }

        canvas.restore()
    }

    fun drawSingleLayerDirect(context: Context, canvas: Canvas, layer: PosterLayer, maxImgDim: Int) {
        drawLayer(context, canvas, layer, maxImgDim)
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
                paint.shader = PaintShaderFactory.buildGradientShader(
                    type = bg.gradientType,
                    stops = bg.resolvedGradientStops(),
                    angleDeg = bg.gradientAngle,
                    width = w,
                    height = h
                )
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            BackgroundType.PATTERN -> {
                paint.shader = PaintShaderFactory.buildPatternShader(
                    kind = bg.patternKind,
                    color1 = bg.patternColor1,
                    color2 = bg.patternColor2,
                    scale = bg.patternScale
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
                    if (bg.photoFitMode == PhotoFitMode.CONTAIN) {
                        drawBitmapCenterInside(canvas, bmp, RectF(0f, 0f, w, h), paint)
                    } else {
                        drawBitmapCenterCrop(canvas, bmp, RectF(0f, 0f, w, h), paint)
                    }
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

        if (bg.type != BackgroundType.TRANSPARENT && bg.jaaliEnabled && bg.jaaliOpacity > 0.005f) {
            drawJaaliOverlay(canvas, bg, w, h)
        }
    }

    private fun drawJaaliOverlay(
        canvas: Canvas,
        bg: PosterBackground,
        w: Float,
        h: Float
    ) {
        val shader = PaintShaderFactory.buildPatternShader(
            kind = bg.jaaliKind,
            color1 = bg.jaaliColor,
            color2 = 0x00000000L,
            scale = bg.jaaliScale
        )
        val alphaInt = (bg.jaaliOpacity.coerceIn(0f, 1f) * 255f).toInt()
        if (bg.jaaliFadeMode == JaaliFadeMode.FULL) {
            val jaaliPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                this.shader = shader
                alpha = alphaInt
            }
            PaintShaderFactory.applyBlendMode(jaaliPaint, bg.jaaliBlendMode)
            canvas.drawRect(0f, 0f, w, h, jaaliPaint)
            return
        }

        val layerPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        PaintShaderFactory.applyBlendMode(layerPaint, bg.jaaliBlendMode)
        val save = canvas.saveLayer(RectF(0f, 0f, w, h), layerPaint)

        val jaaliPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.shader = shader
            alpha = alphaInt
        }
        canvas.drawRect(0f, 0f, w, h, jaaliPaint)

        val cx = w * 0.5f
        val cy = h * 0.5f
        val maxDim = max(w, h).coerceAtLeast(1f)
        val maskShader: Shader = when (bg.jaaliFadeMode) {
            JaaliFadeMode.CENTER_FADE -> RadialGradient(
                cx, cy, maxDim * 0.62f,
                intArrayOf(0x14FFFFFF, 0x66FFFFFF, 0xFFFFFFFF.toInt()),
                floatArrayOf(0f, 0.44f, 1f),
                Shader.TileMode.CLAMP
            )
            JaaliFadeMode.EDGE_FADE -> RadialGradient(
                cx, cy, maxDim * 0.58f,
                intArrayOf(0xFFFFFFFF.toInt(), 0xBBFFFFFF.toInt(), 0x00FFFFFF),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            JaaliFadeMode.TOP_FADE -> LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(0xFFFFFFFF.toInt(), 0x99FFFFFF.toInt(), 0x00FFFFFF),
                floatArrayOf(0f, 0.42f, 0.88f),
                Shader.TileMode.CLAMP
            )
            JaaliFadeMode.BOTTOM_FADE -> LinearGradient(
                0f, h, 0f, 0f,
                intArrayOf(0xFFFFFFFF.toInt(), 0x99FFFFFF.toInt(), 0x00FFFFFF),
                floatArrayOf(0f, 0.42f, 0.88f),
                Shader.TileMode.CLAMP
            )
            JaaliFadeMode.FULL -> LinearGradient(
                0f, 0f, 0f, h,
                0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = maskShader
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        canvas.drawRect(0f, 0f, w, h, maskPaint)
        canvas.restoreToCount(save)
    }

    private fun drawLayerWithBlendInMask(
        context: Context,
        canvas: Canvas,
        layer: PosterLayer,
        targetLayer: PosterLayer,
        docW: Float,
        docH: Float,
        maxImgDim: Int
    ) {
        val cap = min(maxImgDim, 1440)
        val scale = min(1f, min(cap / docW.coerceAtLeast(1f), cap / docH.coerceAtLeast(1f)))
        val bw = (docW * scale).roundToInt().coerceAtLeast(32)
        val bh = (docH * scale).roundToInt().coerceAtLeast(32)

        try {
            val layerBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val maskBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)

            val lc = Canvas(layerBmp)
            lc.scale(scale, scale)
            drawLayer(context, lc, layer.copyTransform(blendMode = LayerBlendMode.NORMAL, blendInLayerId = null), maxImgDim)

            val mc = Canvas(maskBmp)
            mc.scale(scale, scale)
            drawLayer(context, mc, targetLayer.copyTransform(blendMode = LayerBlendMode.NORMAL, blendInLayerId = null, opacity = 1f), maxImgDim)

            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            }
            lc.drawBitmap(maskBmp, 0f, 0f, maskPaint)
            maskBmp.recycle()

            val outPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            PaintShaderFactory.applyBlendMode(outPaint, layer.blendMode)
            canvas.drawBitmap(layerBmp, null, RectF(0f, 0f, docW, docH), outPaint)
            layerBmp.recycle()
        } catch (_: OutOfMemoryError) {
            drawLayer(context, canvas, layer, maxImgDim)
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

        val needsBlendLayer = layer.blendMode != LayerBlendMode.NORMAL
        val saveCount = if (needsBlendLayer) {
            val blendPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            PaintShaderFactory.applyBlendMode(blendPaint, layer.blendMode)
            val margin = maxOf(layer.width, layer.height) * 0.85f + 160f
            canvas.saveLayer(
                RectF(layer.x - margin, layer.y - margin, layer.x + layer.width + margin, layer.y + layer.height + margin),
                blendPaint
            )
        } else {
            canvas.save()
        }

        if (layer.rotation != 0f) {
            canvas.rotate(layer.rotation, cx, cy)
        }
        if (layer.rotX != 0f || layer.rotY != 0f) {
            canvas.concat(PaintShaderFactory.buildTilt3DMatrix(layer.rotX, layer.rotY, cx, cy))
        }
        canvas.translate(layer.x, layer.y)

        if (layer.flipH || layer.flipV) {
            canvas.scale(
                if (layer.flipH) -1f else 1f,
                if (layer.flipV) -1f else 1f,
                layer.width * 0.5f,
                layer.height * 0.5f
            )
        }

        when (layer) {
            is ShapeLayer -> drawShapeLayer(context, canvas, layer, maxImgDim)
            is ImageLayer -> drawImageLayer(context, canvas, layer, maxImgDim)
            is TextLayer -> TextEffectsRenderer.drawTextLayer(context, canvas, layer, maxImgDim)
            is SvgLayer -> drawSvgLayer(context, canvas, layer)
            is GroupLayer -> drawGroupLayer(context, canvas, layer, maxImgDim)
            is PaintLayer -> drawPaintLayer(canvas, layer)
        }

        canvas.restoreToCount(saveCount)
    }

    fun drawLayerThumbnail(context: Context, canvas: Canvas, layer: PosterLayer, sizePx: Float) {
        val lw = layer.width.coerceAtLeast(1f)
        val lh = layer.height.coerceAtLeast(1f)
        val pad = sizePx * 0.1f
        val avail = (sizePx - pad * 2f).coerceAtLeast(8f)
        val s = min(avail / lw, avail / lh)
        val ox = (sizePx - lw * s) * 0.5f
        val oy = (sizePx - lh * s) * 0.5f

        canvas.save()
        canvas.translate(ox, oy)
        canvas.scale(s, s)
        val normalized = layer.copyTransform(
            x = 0f,
            y = 0f,
            rotation = 0f,
            opacity = 1f,
            visible = true,
            blendMode = LayerBlendMode.NORMAL,
            blendInLayerId = null
        )
        drawLayer(context, canvas, normalized, 256)
        canvas.restore()
    }

    private fun drawShapeLayer(context: Context, canvas: Canvas, layer: ShapeLayer, maxImgDim: Int) {
        val w = layer.width
        val h = layer.height
        val alphaMul = layer.opacity.coerceIn(0f, 1f)
        val needsOffscreen = (layer.blurKind != BlurKind.NONE && layer.blurAmount > 0.5f) || layer.colorRemovals.isNotEmpty()

        if (!needsOffscreen) {
            drawShapeDirect(context, canvas, layer, w, h, alphaMul, maxImgDim)
            return
        }

        val outlines = layer.resolvedOutlines()
        val extra = (outlines.sumOf { it.width.toDouble() }.toFloat() + if (layer.shadowEnabled) layer.shadowBlur * 2f else 0f + 40f).coerceIn(32f, 240f)
        val rawW = (w + extra * 2f).roundToInt().coerceAtLeast(32)
        val rawH = (h + extra * 2f).roundToInt().coerceAtLeast(32)
        val cap = min(maxImgDim, 1400)
        val ds = min(1f, min(cap.toFloat() / rawW, cap.toFloat() / rawH))
        val bw = (rawW * ds).roundToInt().coerceAtLeast(24)
        val bh = (rawH * ds).roundToInt().coerceAtLeast(24)

        try {
            var bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.scale(ds, ds)
            c.translate(extra, extra)
            drawShapeDirect(context, c, layer, w, h, 1f, maxImgDim)

            if (layer.colorRemovals.isNotEmpty()) {
                val next = ImageEffectsEngine.applyColorRemovals(bmp, layer.colorRemovals)
                if (next !== bmp) { bmp.recycle(); bmp = next }
            }
            if (layer.blurKind != BlurKind.NONE && layer.blurAmount > 0.5f) {
                val next = ImageEffectsEngine.applyBlur(bmp, layer.blurKind, layer.blurAmount, layer.blurAngle)
                if (next !== bmp) { bmp.recycle(); bmp = next }
            }
            val inv = 1f / ds
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (alphaMul * 255f).roundToInt().coerceIn(0, 255)
            }
            canvas.drawBitmap(bmp, null, RectF(-extra, -extra, -extra + bw * inv, -extra + bh * inv), p)
            bmp.recycle()
        } catch (_: OutOfMemoryError) {
            drawShapeDirect(context, canvas, layer, w, h, alphaMul, maxImgDim)
        }
    }

    private fun drawShapeDirect(
        context: Context,
        canvas: Canvas,
        layer: ShapeLayer,
        w: Float,
        h: Float,
        alphaMul: Float,
        maxImgDim: Int
    ) {
        val path = buildShapePath(layer)
        val isOpenCustom = layer.shapeKind == ShapeKind.CUSTOM_PATH && !layer.customClosed

        if (layer.fillEnabled && !isOpenCustom) {
            val fillSpec = layer.resolvedFill()
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                style = Paint.Style.FILL
            }
            PaintShaderFactory.applyFillSpec(context, fillPaint, fillSpec, w, h, maxImgDim)
            val baseA = if (fillSpec.mode == FillMode.SOLID) Color.alpha(fillSpec.solidColor.toInt()) else 255
            fillPaint.alpha = (baseA * alphaMul).toInt().coerceIn(0, 255)
            if (layer.shadowEnabled) {
                fillPaint.setShadowLayer(
                    layer.shadowBlur.coerceAtLeast(1f),
                    0f,
                    layer.shadowBlur * 0.35f,
                    layer.shadowColor.toInt()
                )
            }
            canvas.drawPath(path, fillPaint)
        }

        val outlines = layer.resolvedOutlines()
        if (outlines.isNotEmpty()) {
            var cumulative = outlines.sumOf { it.width.toDouble() }.toFloat()
            for (i in outlines.lastIndex downTo 0) {
                val o = outlines[i]
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = cumulative.coerceAtLeast(1f)
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = if (o.style == OutlineDashStyle.DOTTED) Paint.Cap.ROUND else if (o.style == OutlineDashStyle.SQUARES) Paint.Cap.BUTT else Paint.Cap.ROUND
                    color = o.color.toInt()
                    alpha = (Color.alpha(o.color.toInt()) * alphaMul).toInt().coerceIn(0, 255)
                    pathEffect = ImageEffectsEngine.buildDashPathEffect(o.style, o.width, o.gap)
                }
                canvas.drawPath(path, strokePaint)
                cumulative -= o.width
            }
        }
    }

    private fun drawImageLayer(
        context: Context,
        canvas: Canvas,
        layer: ImageLayer,
        maxImgDim: Int
    ) {
        val w = layer.width
        val h = layer.height
        val rect = RectF(0f, 0f, w, h)
        val alphaMul = layer.opacity.coerceIn(0f, 1f)

        val rawBmp = if (!layer.customImageUri.isNullOrBlank()) {
            BitmapCache.getUriBitmap(context, layer.customImageUri, maxImgDim)
        } else {
            BitmapCache.getDrawableBitmap(context, layer.imageResName, maxImgDim)
        }

        if (rawBmp == null) {
            val fallback = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1F2430.toInt() }
            canvas.drawRoundRect(rect, layer.cornerRadius, layer.cornerRadius, fallback)
            return
        }

        // 1. Apply Crop (F-45)
        val cl = layer.cropLeft.coerceIn(0f, 0.85f)
        val ct = layer.cropTop.coerceIn(0f, 0.85f)
        val cr = layer.cropRight.coerceIn(0f, 0.85f - cl)
        val cb = layer.cropBottom.coerceIn(0f, 0.85f - ct)
        val srcRect = Rect(
            (rawBmp.width * cl).roundToInt().coerceIn(0, rawBmp.width - 1),
            (rawBmp.height * ct).roundToInt().coerceIn(0, rawBmp.height - 1),
            (rawBmp.width * (1f - cr)).roundToInt().coerceIn(1, rawBmp.width),
            (rawBmp.height * (1f - cb)).roundToInt().coerceIn(1, rawBmp.height)
        )

        // 2. Build processed working bitmap if needed (ColorRemovals / Blur / Tint / PhotoShape Outline / Shadow)
        val outlines = layer.resolvedOutlines()
        val usePhotoOutline = outlines.isNotEmpty() && when (layer.outlineMode) {
            ImageOutlineMode.PHOTO_SHAPE -> true
            ImageOutlineMode.BOX -> false
            ImageOutlineMode.AUTO -> rawBmp.hasAlpha() && layer.cornerRadius < 2f
        }
        val needsProcessedBmp = layer.colorRemovals.isNotEmpty() ||
            (layer.blurKind != BlurKind.NONE && layer.blurAmount > 0.5f) ||
            (layer.tintColor != null && layer.tintStrength > 0.01f) ||
            usePhotoOutline ||
            layer.shadowEnabled ||
            layer.repeatFrame.enabled

        val cm = ImageEffectsEngine.buildColorMatrix(
            brightness = layer.brightness,
            contrast = layer.contrast,
            saturation = layer.saturation,
            warmth = layer.warmth,
            hueDeg = layer.hue,
            grayscale = layer.grayscale,
            sepia = layer.sepia
        )

        val clipPath = Path().apply {
            val maxR = min(w, h) * 0.5f
            val r = layer.cornerRadius.coerceIn(0f, maxR)
            addRoundRect(rect, r, r, Path.Direction.CW)
        }

        if (!needsProcessedBmp) {
            canvas.save()
            canvas.clipPath(clipPath)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (alphaMul * 255f).roundToInt().coerceIn(0, 255)
                colorFilter = ColorMatrixColorFilter(cm)
            }
            // PixelLab-style non-cropping resize: map cropped srcRect cleanly to layer bounds
            canvas.drawBitmap(rawBmp, srcRect, rect, paint)
            canvas.restore()
            drawBoxOutlines(canvas, clipPath, outlines, alphaMul)
            return
        }

        // Render adjusted/cropped content into a working bitmap (cached-size safe)
        val cap = if (layer.repeatFrame.enabled) min(maxImgDim, 640) else min(maxImgDim, 1200)
        val aspect = if (layer.repeatFrame.enabled) {
            (srcRect.width().toFloat() / srcRect.height().coerceAtLeast(1).toFloat()).coerceIn(0.15f, 6.5f)
        } else {
            (w / h.coerceAtLeast(1f)).coerceIn(0.15f, 6.5f)
        }
        val targetRefW = if (layer.repeatFrame.enabled) cap else w.roundToInt().coerceAtLeast(64)
        val targetRefH = if (layer.repeatFrame.enabled) cap else h.roundToInt().coerceAtLeast(64)
        val workW = if (aspect >= 1f) min(cap, targetRefW) else (min(cap, targetRefH) * aspect).roundToInt().coerceAtLeast(32)
        val workH = if (aspect >= 1f) (workW / aspect).roundToInt().coerceAtLeast(32) else min(cap, targetRefH)

        try {
            var work = Bitmap.createBitmap(workW, workH, Bitmap.Config.ARGB_8888)
            val wc = Canvas(work)
            val workRect = RectF(0f, 0f, workW.toFloat(), workH.toFloat())
            val workPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(cm)
            }
            if (layer.cornerRadius > 0.5f && !layer.repeatFrame.enabled) {
                val sr = (layer.cornerRadius / w.coerceAtLeast(1f)) * workW
                wc.clipPath(Path().apply { addRoundRect(workRect, sr, sr, Path.Direction.CW) })
            }
            wc.drawBitmap(rawBmp, srcRect, workRect, workPaint)

            // Tint overlay (F-53)
            val tCol = layer.tintColor
            if (tCol != null && layer.tintStrength > 0.01f) {
                val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    val rgb = tCol.toInt()
                    color = Color.argb(
                        (layer.tintStrength.coerceIn(0f, 1f) * 255f).roundToInt(),
                        Color.red(rgb), Color.green(rgb), Color.blue(rgb)
                    )
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
                }
                wc.drawRect(workRect, tPaint)
            }

            // Color Removals (F-51)
            if (layer.colorRemovals.isNotEmpty()) {
                val next = ImageEffectsEngine.applyColorRemovals(work, layer.colorRemovals)
                if (next !== work) { work.recycle(); work = next }
            }

            // Blur (F-54)
            if (layer.blurKind != BlurKind.NONE && layer.blurAmount > 0.5f) {
                val next = ImageEffectsEngine.applyBlur(work, layer.blurKind, layer.blurAmount, layer.blurAngle)
                if (next !== work) { work.recycle(); work = next }
            }

            val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (alphaMul * 255f).roundToInt().coerceIn(0, 255)
            }

            // Repeat as Border Frame mode (F-50)
            if (layer.repeatFrame.enabled) {
                ImageEffectsEngine.drawRepeatBorderFrame(canvas, work, w, h, layer.repeatFrame, mainPaint)
                work.recycle()
                return
            }

            // Outer Shadow (F-55)
            if (layer.shadowEnabled) {
                val alphaBmp = work.extractAlpha()
                val shPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    val rgb = layer.shadowColor.toInt()
                    color = Color.argb(
                        (layer.shadowOpacity.coerceIn(0f, 1f) * alphaMul * 255f).roundToInt().coerceIn(0, 255),
                        Color.red(rgb), Color.green(rgb), Color.blue(rgb)
                    )
                    if (layer.shadowBlur > 0.8f) {
                        maskFilter = BlurMaskFilter(layer.shadowBlur.coerceIn(1f, 64f), BlurMaskFilter.Blur.NORMAL)
                    }
                }
                val shRect = RectF(rect).apply { offset(layer.shadowOffsetX, layer.shadowOffsetY) }
                canvas.drawBitmap(alphaBmp, null, shRect, shPaint)
                alphaBmp.recycle()
            }

            // Photo-shape alpha outline (F-49)
            if (usePhotoOutline) {
                ImageEffectsEngine.drawPhotoShapeOutlines(canvas, work, outlines, rect)
            }

            canvas.drawBitmap(work, null, rect, mainPaint)
            work.recycle()

            if (!usePhotoOutline) {
                drawBoxOutlines(canvas, clipPath, outlines, alphaMul)
            }
        } catch (_: OutOfMemoryError) {
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(rawBmp, srcRect, rect, Paint(Paint.ANTI_ALIAS_FLAG))
            canvas.restore()
        }
    }

    private fun drawBoxOutlines(canvas: Canvas, clipPath: Path, outlines: List<ShapeOutline>, alphaMul: Float) {
        if (outlines.isEmpty()) return
        var cumulative = outlines.sumOf { it.width.toDouble() }.toFloat()
        for (i in outlines.lastIndex downTo 0) {
            val o = outlines[i]
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = cumulative.coerceAtLeast(1f)
                strokeJoin = Paint.Join.ROUND
                strokeCap = if (o.style == OutlineDashStyle.DOTTED) Paint.Cap.ROUND else Paint.Cap.BUTT
                color = o.color.toInt()
                alpha = (Color.alpha(o.color.toInt()) * alphaMul).toInt().coerceIn(0, 255)
                pathEffect = ImageEffectsEngine.buildDashPathEffect(o.style, o.width, o.gap)
            }
            canvas.drawPath(clipPath, p)
            cumulative -= o.width
        }
    }

    private fun drawGroupLayer(
        context: Context,
        canvas: Canvas,
        layer: GroupLayer,
        maxImgDim: Int
    ) {
        val w = layer.width.coerceAtLeast(1f)
        val h = layer.height.coerceAtLeast(1f)
        val alphaMul = layer.opacity.coerceIn(0f, 1f)
        val needsOffscreen = layer.outlines.isNotEmpty() ||
            layer.shadowEnabled ||
            (layer.blurKind != BlurKind.NONE && layer.blurAmount > 0.5f) ||
            layer.colorRemovals.isNotEmpty() ||
            alphaMul < 0.99f

        if (!needsOffscreen) {
            layer.children.forEach { child ->
                if (child.visible) drawLayer(context, canvas, child, maxImgDim)
            }
            return
        }

        val pad = (layer.outlines.sumOf { it.width.toDouble() }.toFloat() + if (layer.shadowEnabled) layer.shadowBlur + 24f else 0f + 24f).coerceIn(24f, 200f)
        val rawW = (w + pad * 2f).roundToInt().coerceAtLeast(32)
        val rawH = (h + pad * 2f).roundToInt().coerceAtLeast(32)
        val cap = min(maxImgDim, 1400)
        val ds = min(1f, min(cap.toFloat() / rawW, cap.toFloat() / rawH))
        val bw = (rawW * ds).roundToInt().coerceAtLeast(24)
        val bh = (rawH * ds).roundToInt().coerceAtLeast(24)

        try {
            var bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val gc = Canvas(bmp)
            gc.scale(ds, ds)
            gc.translate(pad, pad)
            layer.children.forEach { child ->
                if (child.visible) drawLayer(context, gc, child, maxImgDim)
            }

            if (layer.colorRemovals.isNotEmpty()) {
                val next = ImageEffectsEngine.applyColorRemovals(bmp, layer.colorRemovals)
                if (next !== bmp) { bmp.recycle(); bmp = next }
            }
            if (layer.blurKind != BlurKind.NONE && layer.blurAmount > 0.5f) {
                val next = ImageEffectsEngine.applyBlur(bmp, layer.blurKind, layer.blurAmount, layer.blurAngle)
                if (next !== bmp) { bmp.recycle(); bmp = next }
            }

            val inv = 1f / ds
            val destRect = RectF(-pad, -pad, -pad + bw * inv, -pad + bh * inv)

            if (layer.shadowEnabled) {
                val alphaBmp = bmp.extractAlpha()
                val shPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    color = layer.shadowColor.toInt()
                    alpha = (Color.alpha(layer.shadowColor.toInt()) * alphaMul).roundToInt().coerceIn(0, 255)
                    if (layer.shadowBlur > 0.8f) {
                        maskFilter = BlurMaskFilter(layer.shadowBlur.coerceIn(1f, 64f), BlurMaskFilter.Blur.NORMAL)
                    }
                }
                val shRect = RectF(destRect).apply { offset(layer.shadowOffsetX, layer.shadowOffsetY) }
                canvas.drawBitmap(alphaBmp, null, shRect, shPaint)
                alphaBmp.recycle()
            }

            if (layer.outlines.isNotEmpty()) {
                ImageEffectsEngine.drawPhotoShapeOutlines(canvas, bmp, layer.outlines, destRect)
            }

            val outPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (alphaMul * 255f).roundToInt().coerceIn(0, 255)
            }
            canvas.drawBitmap(bmp, null, destRect, outPaint)
            bmp.recycle()
        } catch (_: OutOfMemoryError) {
            layer.children.forEach { child ->
                if (child.visible) drawLayer(context, canvas, child, maxImgDim)
            }
        }
    }

    private fun drawPaintLayer(canvas: Canvas, layer: PaintLayer) {
        if (layer.strokes.isEmpty()) return
        val w = layer.width.coerceAtLeast(1f)
        val h = layer.height.coerceAtLeast(1f)
        val layerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            alpha = (layer.opacity.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        }
        val pad = 220f
        val saveId = canvas.saveLayer(RectF(-pad, -pad, w + pad, h + pad), layerPaint)
        for (stroke in layer.strokes) {
            if (stroke.points.isEmpty()) continue
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke.size.coerceIn(1f, 200f)
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                if (stroke.isEraser) {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                } else {
                    color = stroke.color.toInt()
                    alpha = (stroke.opacity.coerceIn(0.05f, 1f) * 255f).roundToInt().coerceIn(1, 255)
                }
            }
            if (stroke.points.size == 1) {
                val pt = stroke.points.first()
                p.style = Paint.Style.FILL
                canvas.drawCircle(pt.x * w, pt.y * h, stroke.size * 0.5f, p)
            } else {
                val path = Path()
                path.moveTo(stroke.points[0].x * w, stroke.points[0].y * h)
                for (i in 1 until stroke.points.size) {
                    val prev = stroke.points[i - 1]
                    val cur = stroke.points[i]
                    val mx = (prev.x + cur.x) * 0.5f * w
                    val my = (prev.y + cur.y) * 0.5f * h
                    path.quadTo(prev.x * w, prev.y * h, mx, my)
                }
                val last = stroke.points.last()
                path.lineTo(last.x * w, last.y * h)
                canvas.drawPath(path, p)
            }
        }
        canvas.restoreToCount(saveId)
    }

    private fun drawSvgLayer(context: Context, canvas: Canvas, layer: SvgLayer) {
        val svg = if (!layer.customSvgContent.isNullOrBlank()) {
            SvgLibrary.getSvgFromXml(layer.customSvgContent)
        } else {
            SvgLibrary.getSvgFromAsset(context, layer.assetPath)
        } ?: return

        if (layer.repeatFrame.enabled) {
            val naturalAspect = SvgLibrary.aspectRatioOf(svg).coerceIn(0.2f, 8f)
            val tileH = 384
            val tileW = (tileH * naturalAspect).roundToInt().coerceIn(64, 1400)
            val cacheKey = "svgtile_${layer.assetPath ?: layer.customSvgContent.hashCode()}_${layer.tintColor}_${layer.gradientEndColor}_${layer.shadowEnabled}_${layer.shadowColor}_${layer.shadowBlur.roundToInt()}_${tileW}x${tileH}"
            val tileBmp = BitmapCache.getOrCreateCachedBitmap(cacheKey) {
                val bmp = Bitmap.createBitmap(tileW, tileH, Bitmap.Config.ARGB_8888)
                val tc = Canvas(bmp)
                SvgLibrary.renderSvgToRect(
                    svg = svg,
                    canvas = tc,
                    width = tileW.toFloat(),
                    height = tileH.toFloat(),
                    tintColor = layer.tintColor,
                    gradientEndColor = layer.gradientEndColor,
                    shadowEnabled = layer.shadowEnabled,
                    shadowColor = layer.shadowColor,
                    shadowBlur = layer.shadowBlur,
                    opacity = 1f
                )
                bmp
            }
            if (tileBmp != null && !tileBmp.isRecycled) {
                val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = (layer.opacity.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                }
                ImageEffectsEngine.drawRepeatBorderFrame(
                    canvas = canvas,
                    bmp = tileBmp,
                    w = layer.width,
                    h = layer.height,
                    frame = layer.repeatFrame,
                    paint = mainPaint
                )
                return
            }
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
    }

    private fun drawVignette(canvas: Canvas, w: Float, h: Float, strength: Float, colorLong: Long = 0xFF000000) {
        val cx = w * 0.5f
        val cy = h * 0.5f
        val radius = hypot(cx.toDouble(), cy.toDouble()).toFloat()
        val edgeAlpha = (strength.coerceIn(0f, 1f) * 210f).toInt()
        val cInt = colorLong.toInt()
        val r = Color.red(cInt); val g = Color.green(cInt); val b = Color.blue(cInt)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(
                    Color.argb(0, r, g, b),
                    Color.argb((edgeAlpha * 0.35f).toInt(), r, g, b),
                    Color.argb(edgeAlpha, r, g, b)
                ),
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

    private fun drawCroppedBitmapCenterCrop(canvas: Canvas, bitmap: Bitmap, crop: Rect, dest: RectF, paint: Paint) {
        val bw = crop.width().toFloat()
        val bh = crop.height().toFloat()
        if (bw <= 0f || bh <= 0f) return
        val destRatio = dest.width() / dest.height().coerceAtLeast(1f)
        val bmpRatio = bw / bh

        val src = if (bmpRatio > destRatio) {
            val cropW = bh * destRatio
            val left = crop.left + (bw - cropW) * 0.5f
            Rect(left.toInt(), crop.top, (left + cropW).toInt(), crop.bottom)
        } else {
            val cropH = bw / destRatio
            val top = crop.top + (bh - cropH) * 0.5f
            Rect(crop.left, top.toInt(), crop.right, (top + cropH).toInt())
        }
        canvas.drawBitmap(bitmap, src, dest, paint)
    }

    private fun drawBitmapCenterCrop(canvas: Canvas, bitmap: Bitmap, dest: RectF, paint: Paint) {
        drawCroppedBitmapCenterCrop(canvas, bitmap, Rect(0, 0, bitmap.width, bitmap.height), dest, paint)
    }

    private fun drawBitmapCenterInside(canvas: Canvas, bitmap: Bitmap, dest: RectF, paint: Paint) {
        val bw = bitmap.width.toFloat()
        val bh = bitmap.height.toFloat()
        if (bw <= 0f || bh <= 0f) return

        val scale = min(dest.width() / bw, dest.height() / bh)
        val drawW = bw * scale
        val drawH = bh * scale
        val left = dest.left + (dest.width() - drawW) * 0.5f
        val top = dest.top + (dest.height() - drawH) * 0.5f
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), paint)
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

    fun buildShapePath(layer: ShapeLayer): Path {
        val w = layer.width
        val h = layer.height
        val maxR = min(w, h) * 0.5f
        if (layer.shapeKind == ShapeKind.CUSTOM_PATH && layer.customPoints.size >= 2) {
            return ImageEffectsEngine.buildCustomShapePath(
                points = layer.customPoints,
                w = w,
                h = h,
                smooth = layer.customSmooth,
                closed = layer.customClosed
            )
        }
        if ((layer.shapeKind == ShapeKind.RECTANGLE || layer.shapeKind == ShapeKind.ROUNDED_RECT) &&
            (layer.cornerTL != null || layer.cornerTR != null || layer.cornerBR != null || layer.cornerBL != null)
        ) {
            val base = if (layer.shapeKind == ShapeKind.RECTANGLE) 0f else layer.cornerRadius
            val tl = (layer.cornerTL ?: base).coerceIn(0f, maxR)
            val tr = (layer.cornerTR ?: base).coerceIn(0f, maxR)
            val br = (layer.cornerBR ?: base).coerceIn(0f, maxR)
            val bl = (layer.cornerBL ?: base).coerceIn(0f, maxR)
            return Path().apply {
                addRoundRect(RectF(0f, 0f, w, h), floatArrayOf(tl, tl, tr, tr, br, br, bl, bl), Path.Direction.CW)
            }
        }
        if (layer.shapeKind == ShapeKind.STAR_5) {
            val path = Path()
            addStar(path, w, h, layer.starPoints.coerceIn(3, 32), layer.starInnerRatio.coerceIn(0.15f, 0.92f))
            return path
        }
        if (layer.shapeKind == ShapeKind.STARBURST_12) {
            val pts = if (layer.starPoints == 5) 12 else layer.starPoints.coerceIn(3, 32)
            val inner = if (layer.starInnerRatio == 0.45f) 0.72f else layer.starInnerRatio.coerceIn(0.15f, 0.92f)
            val path = Path()
            addStar(path, w, h, pts, inner)
            return path
        }
        return buildShapePath(layer.shapeKind, w, h, layer.cornerRadius)
    }

    fun buildShapePath(kind: ShapeKind, w: Float, h: Float, cornerRadius: Float): Path {
        val path = Path()
        when (kind) {
            ShapeKind.RECTANGLE -> path.addRect(0f, 0f, w, h, Path.Direction.CW)
            ShapeKind.ROUNDED_RECT -> {
                val r = min(cornerRadius, min(w, h) * 0.5f)
                path.addRoundRect(RectF(0f, 0f, w, h), r, r, Path.Direction.CW)
            }
            ShapeKind.CIRCLE -> path.addOval(RectF(0f, 0f, w, h), Path.Direction.CW)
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
            ShapeKind.HEXAGON -> addRegularPolygon(path, w, h, 6, -PI / 2.0)
            ShapeKind.STAR_5 -> addStar(path, w, h, 5, 0.44f)
            ShapeKind.STARBURST_12 -> addStar(path, w, h, 12, 0.72f)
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
            ShapeKind.BUBBLE -> {
                val bodyH = h * 0.78f
                val r = min(w, bodyH) * 0.22f
                path.addRoundRect(RectF(0f, 0f, w, bodyH), r, r, Path.Direction.CW)
                path.moveTo(w * 0.22f, bodyH - 2f)
                path.lineTo(w * 0.12f, h)
                path.lineTo(w * 0.42f, bodyH - 2f)
                path.close()
            }
            ShapeKind.CROSS -> {
                val a = w * 0.33f; val b = w * 0.67f
                val c = h * 0.33f; val d = h * 0.67f
                path.moveTo(a, 0f); path.lineTo(b, 0f); path.lineTo(b, c)
                path.lineTo(w, c); path.lineTo(w, d); path.lineTo(b, d)
                path.lineTo(b, h); path.lineTo(a, h); path.lineTo(a, d)
                path.lineTo(0f, d); path.lineTo(0f, c); path.lineTo(a, c)
                path.close()
            }
            ShapeKind.BADGE_SEAL -> addStar(path, w, h, 18, 0.86f)
            ShapeKind.CORNER_FRAME -> {
                val t = min(w, h) * 0.11f
                path.addRect(0f, 0f, w, h, Path.Direction.CW)
                path.addRect(t, t, w - t, h - t, Path.Direction.CCW)
                path.fillType = Path.FillType.EVEN_ODD
            }
            ShapeKind.MIHRAB_ARCH -> {
                // Classic Islamic / Mughal pointed ogee arch
                val shoulderY = h * 0.42f
                path.moveTo(w * 0.5f, 0f)
                path.cubicTo(w * 0.64f, h * 0.09f, w * 0.96f, h * 0.20f, w, shoulderY)
                path.lineTo(w, h)
                path.lineTo(0f, h)
                path.lineTo(0f, shoulderY)
                path.cubicTo(w * 0.04f, h * 0.20f, w * 0.36f, h * 0.09f, w * 0.5f, 0f)
                path.close()
            }
            ShapeKind.CRESCENT -> {
                val outer = Path().apply {
                    addOval(RectF(0f, 0f, w, h), Path.Direction.CW)
                }
                val inner = Path().apply {
                    addOval(RectF(w * 0.26f, -h * 0.06f, w * 1.12f, h * 0.88f), Path.Direction.CW)
                }
                if (!outer.op(inner, Path.Op.DIFFERENCE)) {
                    path.addOval(RectF(0f, 0f, w, h), Path.Direction.CW)
                } else {
                    path.set(outer)
                }
            }
            ShapeKind.RIBBON_BANNER -> {
                val notch = min(w * 0.13f, h * 0.65f)
                path.moveTo(0f, 0f)
                path.lineTo(w, 0f)
                path.lineTo(w - notch, h * 0.5f)
                path.lineTo(w, h)
                path.lineTo(0f, h)
                path.lineTo(notch, h * 0.5f)
                path.close()
            }
            ShapeKind.SHIELD -> {
                path.moveTo(w * 0.5f, 0f)
                path.lineTo(w, h * 0.16f)
                path.lineTo(w, h * 0.54f)
                path.cubicTo(w, h * 0.78f, w * 0.72f, h * 0.93f, w * 0.5f, h)
                path.cubicTo(w * 0.28f, h * 0.93f, 0f, h * 0.78f, 0f, h * 0.54f)
                path.lineTo(0f, h * 0.16f)
                path.close()
            }
            ShapeKind.OCTAGON_STAR -> {
                // Classic Rub el Hizb 8-pointed Islamic geometric star
                addStar(path, w, h, 8, 0.72f)
            }
            ShapeKind.CUSTOM_PATH -> {
                path.addRoundRect(RectF(0f, 0f, w, h), 18f, 18f, Path.Direction.CW)
            }
        }
        return path
    }

    private fun addRegularPolygon(path: Path, w: Float, h: Float, sides: Int, startRad: Double) {
        val cx = w * 0.5f; val cy = h * 0.5f
        val rx = w * 0.5f; val ry = h * 0.5f
        for (i in 0 until sides) {
            val angle = startRad + (2.0 * PI * i / sides)
            val px = cx + (cos(angle) * rx).toFloat()
            val py = cy + (sin(angle) * ry).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    private fun addStar(path: Path, w: Float, h: Float, points: Int, innerRatio: Float) {
        val cx = w * 0.5f; val cy = h * 0.5f
        val rx = w * 0.5f; val ry = h * 0.5f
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
