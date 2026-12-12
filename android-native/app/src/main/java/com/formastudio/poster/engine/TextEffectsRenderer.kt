package com.formastudio.poster.engine

import android.content.Context
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.formastudio.poster.model.*
import kotlin.math.PI
import kotlin.math.abs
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

        val displayText = if (layer.uppercase) layer.text.uppercase() else layer.text
        val boxActive = layer.isBoxActive()

        // 1. Box behind text (full FillSpec + opacity + corner radius)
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

        if (displayText.isEmpty()) return

        val horizPad = if (boxActive) layer.badgePadding.coerceAtLeast(0f) else 0f
        val effectiveWrap = if (layer.wrapWidth > 20f) {
            layer.wrapWidth.coerceIn(40f, 2000f)
        } else {
            (layer.width - horizPad * 2f).coerceAtLeast(24f)
        }
        val textWidth = effectiveWrap.toInt().coerceAtLeast(24)

        val baseTypeface = resolveStyledTypeface(layer)
        val basePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = layer.fontSize.coerceIn(10f, 700f)
            typeface = baseTypeface
            letterSpacing = layer.letterSpacing.coerceIn(-0.4f, 1.5f)
            isUnderlineText = layer.underline
            isStrikeThruText = layer.strikethrough
            isFakeBoldText = layer.bold && !baseTypeface.isBold
        }

        val align = when (layer.alignment) {
            TextAlignOption.LEFT -> Layout.Alignment.ALIGN_NORMAL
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
                TextAlignOption.LEFT -> horizPad
            }
        } else {
            horizPad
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
        val curveExtra = if (isCurved) (layer.fontSize * 1.4f + textWidth * 0.25f) else 0f
        val pad = (totalBorderWidth + extrudePad + shadowPad + curveExtra + 32f).coerceIn(32f, 420f)

        val coreW = textWidth.toFloat()
        val coreH = textHeight
        val rawBmpW = (coreW + pad * 2f).roundToInt().coerceAtLeast(64)
        val rawBmpH = (coreH + pad * 2f).roundToInt().coerceAtLeast(64)

        val cap = maxImgDim.coerceIn(1024, 2400)
        val downScale = min(1f, min(cap.toFloat() / rawBmpW.toFloat(), cap.toFloat() / rawBmpH.toFloat()))
        val bmpW = (rawBmpW * downScale).roundToInt().coerceAtLeast(32)
        val bmpH = (rawBmpH * downScale).roundToInt().coerceAtLeast(32)

        fun drawGlyphPass(c: Canvas, paint: TextPaint) {
            c.save()
            c.scale(downScale, downScale)
            c.translate(pad, pad)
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
        PaintShaderFactory.applyFillSpec(context, fillPaint, fillSpec, coreW, coreH, maxImgDim)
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

        // B4. Fade Mask (top -> bottom alpha ramp via DST_IN)
        if (layer.fadeEnabled) {
            applyFadeMask(styledBmp, pad * downScale, coreH * downScale, layer.fadeFrom, layer.fadeTo)
        }

        // C. Composite onto targetCanvas: Outer Shadow -> Styled Text -> Reflection
        val invScale = 1f / downScale
        val destRect = RectF(
            horizOffset - pad,
            vertOffset - pad,
            horizOffset - pad + bmpW * invScale,
            vertOffset - pad + bmpH * invScale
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
            val flipCenterY = (pad + coreH * 0.5f) * downScale
            rc.scale(1f, -1f, bmpW * 0.5f, flipCenterY)
            rc.drawBitmap(styledBmp, 0f, 0f, null)
            rc.restore()

            val topY = pad * downScale
            val reflLenPx = (coreH * layer.reflectionLength.coerceIn(0.1f, 1f) * downScale).coerceAtLeast(8f)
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
                offset(0f, coreH + layer.reflectionGap)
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
        if (layer.isRtl) {
            builder.setTextDirection(TextDirectionHeuristics.RTL)
        }
        return builder.build()
    }

    private fun resolveStyledTypeface(layer: TextLayer): Typeface {
        val base = PosterRenderer.resolveTypeface(layer.fontStyle)
        val wantBold = layer.bold || base.isBold
        val wantItalic = layer.italic || base.isItalic
        val style = when {
            wantBold && wantItalic -> Typeface.BOLD_ITALIC
            wantBold -> Typeface.BOLD
            wantItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return if (style == base.style) base else Typeface.create(base, style)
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
