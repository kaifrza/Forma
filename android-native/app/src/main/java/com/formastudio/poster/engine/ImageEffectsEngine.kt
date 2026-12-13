package com.formastudio.poster.engine

import android.content.Context
import android.graphics.*
import com.formastudio.poster.model.*
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.*

data class BgRemoveResult(
    val success: Boolean,
    val fileUri: String? = null,
    val removedPercent: Float = 0f,
    val message: String = ""
)

data class EnhanceResult(
    val success: Boolean,
    val fileUri: String? = null,
    val message: String = ""
)

data class BooleanOpResult(
    val success: Boolean,
    val layer: ImageLayer? = null,
    val message: String = ""
)

object ImageEffectsEngine {

    fun buildColorMatrix(
        brightness: Float = 0f,
        contrast: Float = 1f,
        saturation: Float = 1f,
        warmth: Float = 0f,
        hueDeg: Float = 0f,
        grayscale: Float = 0f,
        sepia: Float = 0f
    ): ColorMatrix {
        val cm = ColorMatrix()

        // 1. Saturation (blend toward 0 when grayscale > 0)
        val effSat = (saturation * (1f - grayscale.coerceIn(0f, 1f))).coerceIn(0f, 3f)
        if (abs(effSat - 1f) > 0.005f) {
            val satM = ColorMatrix()
            satM.setSaturation(effSat)
            cm.postConcat(satM)
        }

        // 2. Hue rotation (-180..180 deg)
        if (abs(hueDeg) > 0.5f) {
            val rad = Math.toRadians(hueDeg.toDouble())
            val cosVal = cos(rad).toFloat()
            val sinVal = sin(rad).toFloat()
            val lumR = 0.213f
            val lumG = 0.715f
            val lumB = 0.072f
            val hueM = ColorMatrix(
                floatArrayOf(
                    lumR + cosVal * (1f - lumR) + sinVal * (-lumR),
                    lumG + cosVal * (-lumG) + sinVal * (-lumG),
                    lumB + cosVal * (-lumB) + sinVal * (1f - lumB), 0f, 0f,
                    lumR + cosVal * (-lumR) + sinVal * (0.143f),
                    lumG + cosVal * (1f - lumG) + sinVal * (0.140f),
                    lumB + cosVal * (-lumB) + sinVal * (-0.283f), 0f, 0f,
                    lumR + cosVal * (-lumR) + sinVal * (-(1f - lumR)),
                    lumG + cosVal * (-lumG) + sinVal * (lumG),
                    lumB + cosVal * (1f - lumB) + sinVal * (lumB), 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            cm.postConcat(hueM)
        }

        // 3. Sepia blend (0..1)
        val sep = sepia.coerceIn(0f, 1f)
        if (sep > 0.005f) {
            val inv = 1f - sep
            val sepM = ColorMatrix(
                floatArrayOf(
                    inv + sep * 0.393f, sep * 0.769f, sep * 0.189f, 0f, 0f,
                    sep * 0.349f, inv + sep * 0.686f, sep * 0.168f, 0f, 0f,
                    sep * 0.272f, sep * 0.534f, inv + sep * 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            cm.postConcat(sepM)
        }

        // 4. Contrast, Brightness, Warmth
        val c = contrast.coerceIn(0.2f, 2.5f)
        val b = brightness.coerceIn(-1f, 1f) * 255f
        val t = (-0.5f * c + 0.5f) * 255f + b
        val w = warmth.coerceIn(-0.6f, 0.6f)
        val adjM = ColorMatrix(
            floatArrayOf(
                c * (1f + w * 0.28f), 0f, 0f, 0f, t,
                0f, c * (1f + w * 0.05f), 0f, 0f, t,
                0f, 0f, c * (1f - w * 0.28f), 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(adjM)
        return cm
    }

    fun buildDashPathEffect(style: OutlineDashStyle, strokeWidth: Float, gap: Float): PathEffect? {
        val sw = strokeWidth.coerceAtLeast(1f)
        val g = (gap.coerceIn(0.5f, 8f) * sw).coerceAtLeast(2f)
        return when (style) {
            OutlineDashStyle.SOLID -> null
            OutlineDashStyle.DASHED -> DashPathEffect(floatArrayOf(sw * 3f, g), 0f)
            OutlineDashStyle.LONG -> DashPathEffect(floatArrayOf(sw * 6f, g * 1.15f), 0f)
            OutlineDashStyle.DOTTED -> DashPathEffect(floatArrayOf(sw * 0.3f, g * 1.1f), 0f)
            OutlineDashStyle.DASH_DOT -> DashPathEffect(floatArrayOf(sw * 4f, g, sw * 0.4f, g), 0f)
            OutlineDashStyle.SQUARES -> DashPathEffect(floatArrayOf(sw, g), 0f)
        }
    }

    fun applyBlur(src: Bitmap, kind: BlurKind, amount: Float, angleDeg: Float): Bitmap {
        if (kind == BlurKind.NONE || amount <= 0.5f) return src
        val w = src.width
        val h = src.height
        val norm = (amount / 100f).coerceIn(0.01f, 1f)
        return when (kind) {
            BlurKind.NONE -> src
            BlurKind.GAUSSIAN -> {
                val radius = (norm * 24f).roundToInt().coerceIn(1, 24)
                fastBoxBlur(src, radius, passes = 2)
            }
            BlurKind.MOTION -> {
                val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val c = Canvas(out)
                val steps = 11
                val dist = norm * min(w, h) * 0.14f
                val rad = Math.toRadians(angleDeg.toDouble())
                val dx = cos(rad).toFloat()
                val dy = sin(rad).toFloat()
                val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = (255f / steps * 1.7f).roundToInt().coerceIn(28, 255)
                }
                for (i in 0 until steps) {
                    val f = (i.toFloat() / (steps - 1) - 0.5f) * 2f
                    c.drawBitmap(src, dx * dist * f, dy * dist * f, p)
                }
                out
            }
            BlurKind.RADIAL_ZOOM -> {
                val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val c = Canvas(out)
                val steps = 10
                val maxZoom = 1f + norm * 0.24f
                val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = (255f / steps * 1.8f).roundToInt().coerceIn(30, 255)
                }
                val cx = w * 0.5f
                val cy = h * 0.5f
                for (i in 0 until steps) {
                    val s = 1f + (maxZoom - 1f) * (i.toFloat() / (steps - 1))
                    c.save()
                    c.scale(s, s, cx, cy)
                    c.drawBitmap(src, 0f, 0f, p)
                    c.restore()
                }
                out
            }
            BlurKind.RADIAL_SPIN -> {
                val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val c = Canvas(out)
                val steps = 11
                val maxDeg = norm * 24f
                val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = (255f / steps * 1.8f).roundToInt().coerceIn(30, 255)
                }
                val cx = w * 0.5f
                val cy = h * 0.5f
                for (i in 0 until steps) {
                    val deg = (i.toFloat() / (steps - 1) - 0.5f) * 2f * maxDeg
                    c.save()
                    c.rotate(deg, cx, cy)
                    c.drawBitmap(src, 0f, 0f, p)
                    c.restore()
                }
                out
            }
        }
    }

    /** Fast O(W*H) separable box blur (2 passes approximate Gaussian cleanly on API 24+). */
    fun fastBoxBlur(src: Bitmap, radius: Int, passes: Int = 2): Bitmap {
        val w = src.width
        val h = src.height
        val r = radius.coerceIn(1, min(w, h).coerceAtLeast(2) / 2)
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        val div = r * 2 + 1

        repeat(passes.coerceIn(1, 3)) {
            // Horizontal pass
            for (y in 0 until h) {
                val row = y * w
                var sa = 0; var sr = 0; var sg = 0; var sb = 0
                for (i in -r..r) {
                    val px = pix[row + i.coerceIn(0, w - 1)]
                    sa += (px ushr 24) and 0xFF
                    sr += (px ushr 16) and 0xFF
                    sg += (px ushr 8) and 0xFF
                    sb += px and 0xFF
                }
                for (x in 0 until w) {
                    tmp[row + x] = ((sa / div) shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                    val rem = pix[row + (x - r).coerceIn(0, w - 1)]
                    val add = pix[row + (x + r + 1).coerceIn(0, w - 1)]
                    sa += ((add ushr 24) and 0xFF) - ((rem ushr 24) and 0xFF)
                    sr += ((add ushr 16) and 0xFF) - ((rem ushr 16) and 0xFF)
                    sg += ((add ushr 8) and 0xFF) - ((rem ushr 8) and 0xFF)
                    sb += (add and 0xFF) - (rem and 0xFF)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                var sa = 0; var sr = 0; var sg = 0; var sb = 0
                for (i in -r..r) {
                    val px = tmp[i.coerceIn(0, h - 1) * w + x]
                    sa += (px ushr 24) and 0xFF
                    sr += (px ushr 16) and 0xFF
                    sg += (px ushr 8) and 0xFF
                    sb += px and 0xFF
                }
                for (y in 0 until h) {
                    pix[y * w + x] = ((sa / div) shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                    val rem = tmp[(y - r).coerceIn(0, h - 1) * w + x]
                    val add = tmp[(y + r + 1).coerceIn(0, h - 1) * w + x]
                    sa += ((add ushr 24) and 0xFF) - ((rem ushr 24) and 0xFF)
                    sr += ((add ushr 16) and 0xFF) - ((rem ushr 16) and 0xFF)
                    sg += ((add ushr 8) and 0xFF) - ((rem ushr 8) and 0xFF)
                    sb += (add and 0xFF) - (rem and 0xFF)
                }
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    /** F-51: Remove chosen colors with tolerance (0..100) and edge softness (0..60). */
    fun applyColorRemovals(src: Bitmap, rules: List<ColorRemovalRule>): Bitmap {
        if (rules.isEmpty()) return src
        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)

        val targetsR = IntArray(rules.size) { Color.red(rules[it].color.toInt()) }
        val targetsG = IntArray(rules.size) { Color.green(rules[it].color.toInt()) }
        val targetsB = IntArray(rules.size) { Color.blue(rules[it].color.toInt()) }
        val tols = FloatArray(rules.size) { rules[it].tolerance.coerceIn(0f, 100f) * 4.41f }
        val softs = FloatArray(rules.size) { rules[it].softness.coerceIn(0f, 60f) * 3.0f }

        for (i in pix.indices) {
            val px = pix[i]
            val a = (px ushr 24) and 0xFF
            if (a == 0) continue
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            var alphaFactor = 1f
            for (k in rules.indices) {
                val dr = (r - targetsR[k]).toFloat()
                val dg = (g - targetsG[k]).toFloat()
                val db = (b - targetsB[k]).toFloat()
                val dist = sqrt(dr * dr + dg * dg + db * db)
                val tol = tols[k]
                val soft = softs[k]
                if (dist <= tol) {
                    alphaFactor = 0f
                    break
                } else if (soft > 0.5f && dist < tol + soft) {
                    val f = ((dist - tol) / soft).coerceIn(0f, 1f)
                    if (f < alphaFactor) alphaFactor = f
                }
            }
            if (alphaFactor < 0.999f) {
                val newA = (a * alphaFactor).roundToInt().coerceIn(0, 255)
                pix[i] = (newA shl 24) or (px and 0x00FFFFFF)
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    /** F-51: Extract up to 8 dominant distinct colors from a bitmap for one-tap removal chips. */
    fun extractDominantColors(src: Bitmap, maxCount: Int = 8): List<Long> {
        val sampleW = min(src.width, 96).coerceAtLeast(8)
        val sampleH = min(src.height, 96).coerceAtLeast(8)
        val scaled = Bitmap.createScaledBitmap(src, sampleW, sampleH, true)
        val pix = IntArray(sampleW * sampleH)
        scaled.getPixels(pix, 0, sampleW, 0, 0, sampleW, sampleH)
        if (scaled !== src) scaled.recycle()

        val buckets = HashMap<Int, Int>()
        for (px in pix) {
            if (((px ushr 24) and 0xFF) < 60) continue
            val rq = (((px ushr 16) and 0xFF) / 24) * 24 + 12
            val gq = (((px ushr 8) and 0xFF) / 24) * 24 + 12
            val bq = ((px and 0xFF) / 24) * 24 + 12
            val key = (0xFF shl 24) or (rq.coerceAtMost(255) shl 16) or (gq.coerceAtMost(255) shl 8) or bq.coerceAtMost(255)
            buckets[key] = (buckets[key] ?: 0) + 1
        }
        val sorted = buckets.entries.sortedByDescending { it.value }
        val result = mutableListOf<Long>()
        for (entry in sorted) {
            val c = entry.key
            val r = Color.red(c); val g = Color.green(c); val b = Color.blue(c)
            val tooClose = result.any { existing ->
                val ec = existing.toInt()
                val dr = r - Color.red(ec); val dg = g - Color.green(ec); val db = b - Color.blue(ec)
                dr * dr + dg * dg + db * db < 1800
            }
            if (!tooClose) {
                result.add(c.toLong() and 0xFFFFFFFFL)
                if (result.size >= maxCount) break
            }
        }
        return result
    }

    /** F-46: Non-AI edge flood-fill background remover with dominant border detection + feathering. */
    fun removeBackgroundFloodFill(
        context: Context,
        sourceBmp: Bitmap,
        strength: Float,
        feather: Float
    ): BgRemoveResult {
        return try {
            val maxDim = 2200
            val scale = min(1f, maxDim.toFloat() / max(sourceBmp.width, sourceBmp.height).coerceAtLeast(1))
            val w = (sourceBmp.width * scale).roundToInt().coerceAtLeast(8)
            val h = (sourceBmp.height * scale).roundToInt().coerceAtLeast(8)
            val work = if (scale < 0.999f) Bitmap.createScaledBitmap(sourceBmp, w, h, true) else sourceBmp.copy(Bitmap.Config.ARGB_8888, true)

            val pix = IntArray(w * h)
            work.getPixels(pix, 0, w, 0, 0, w, h)

            // 1. Sample border pixels to find dominant background RGB
            val borderBuckets = HashMap<Int, Int>()
            fun samplePixel(px: Int) {
                if (((px ushr 24) and 0xFF) < 60) return
                val rq = (((px ushr 16) and 0xFF) / 16) * 16 + 8
                val gq = (((px ushr 8) and 0xFF) / 16) * 16 + 8
                val bq = ((px and 0xFF) / 16) * 16 + 8
                val key = (rq.coerceAtMost(255) shl 16) or (gq.coerceAtMost(255) shl 8) or bq.coerceAtMost(255)
                borderBuckets[key] = (borderBuckets[key] ?: 0) + 1
            }
            for (x in 0 until w) {
                samplePixel(pix[x])
                samplePixel(pix[(h - 1) * w + x])
            }
            for (y in 0 until h) {
                samplePixel(pix[y * w])
                samplePixel(pix[y * w + (w - 1)])
            }
            val dom = borderBuckets.maxByOrNull { it.value }?.key
                ?: return BgRemoveResult(false, message = "No background found (image is already transparent)")
            val bgR = (dom ushr 16) and 0xFF
            val bgG = (dom ushr 8) and 0xFF
            val bgB = dom and 0xFF

            val tol = strength.coerceIn(5f, 80f) * 3.8f
            val tolSq = tol * tol
            val featherRange = (feather.coerceIn(0f, 30f) * 3.2f)
            val visited = BooleanArray(w * h)
            val removed = BooleanArray(w * h)
            val queue = IntArray(w * h)
            var qHead = 0
            var qTail = 0

            fun matchesBg(idx: Int): Boolean {
                val px = pix[idx]
                val a = (px ushr 24) and 0xFF
                if (a < 20) return true
                val dr = ((px ushr 16) and 0xFF) - bgR
                val dg = ((px ushr 8) and 0xFF) - bgG
                val db = (px and 0xFF) - bgB
                return (dr * dr + dg * dg + db * db).toFloat() <= tolSq
            }

            fun tryEnqueue(idx: Int) {
                if (!visited[idx] && matchesBg(idx)) {
                    visited[idx] = true
                    queue[qTail++] = idx
                }
            }

            // Seed from all 4 outer edges
            for (x in 0 until w) {
                tryEnqueue(x)
                tryEnqueue((h - 1) * w + x)
            }
            for (y in 0 until h) {
                tryEnqueue(y * w)
                tryEnqueue(y * w + (w - 1))
            }

            var removedCount = 0
            while (qHead < qTail) {
                val idx = queue[qHead++]
                removed[idx] = true
                removedCount++
                val x = idx % w
                val y = idx / w
                if (x > 0) tryEnqueue(idx - 1)
                if (x < w - 1) tryEnqueue(idx + 1)
                if (y > 0) tryEnqueue(idx - w)
                if (y < h - 1) tryEnqueue(idx + w)
            }

            val pct = (removedCount.toFloat() / (w * h).toFloat()) * 100f
            if (pct < 0.8f) {
                work.recycle()
                return BgRemoveResult(false, removedPercent = pct, message = "No background detected — increase strength or try Drop Color")
            }

            // Apply transparent cutout + optional 1-2px edge feathering
            for (i in pix.indices) {
                if (removed[i]) {
                    pix[i] = pix[i] and 0x00FFFFFF
                } else if (featherRange > 1f) {
                    val x = i % w
                    val y = i / w
                    val touchesRemoved = (x > 0 && removed[i - 1]) ||
                        (x < w - 1 && removed[i + 1]) ||
                        (y > 0 && removed[i - w]) ||
                        (y < h - 1 && removed[i + w])
                    if (touchesRemoved) {
                        val px = pix[i]
                        val a = (px ushr 24) and 0xFF
                        val dr = ((px ushr 16) and 0xFF) - bgR
                        val dg = ((px ushr 8) and 0xFF) - bgG
                        val db = (px and 0xFF) - bgB
                        val dist = sqrt((dr * dr + dg * dg + db * db).toFloat())
                        val factor = ((dist - tol) / featherRange).coerceIn(0.18f, 1f)
                        pix[i] = ((a * factor).roundToInt().coerceIn(0, 255) shl 24) or (px and 0x00FFFFFF)
                    }
                }
            }

            work.setPixels(pix, 0, w, 0, 0, w, h)
            val savedUri = saveProcessedPng(context, work, "bgrem")
            work.recycle()

            val msg = if (pct > 94f) {
                "Warning: most of the photo was removed (${pct.roundToInt()}%) — lower strength or tap Restore Original"
            } else {
                "Background removed (${pct.roundToInt()}%)"
            }
            BgRemoveResult(true, fileUri = savedUri, removedPercent = pct, message = msg)
        } catch (_: OutOfMemoryError) {
            BgRemoveResult(false, message = "Low memory — try a smaller photo")
        } catch (e: Exception) {
            BgRemoveResult(false, message = e.localizedMessage ?: "Background removal failed")
        }
    }

    /** F-52: Client-side Enhance Quality (stepwise 1.6x upscale cap 3600px, sharpen, denoise, deblur, clean edges). */
    fun enhanceImageBitmap(
        context: Context,
        sourceBmp: Bitmap,
        upscaleFactor: Int, // 1, 2, 3, 4
        sharpenAmount: Float, // 0..1
        denoiseAmount: Float, // 0..1
        strongDeblur: Boolean,
        cleanCutoutEdges: Boolean
    ): EnhanceResult {
        return try {
            var cur = sourceBmp.copy(Bitmap.Config.ARGB_8888, true)

            // 1. Stepwise 1.6x upscale capped at 3600px long side
            if (upscaleFactor > 1) {
                val maxCap = 3600
                val targetW = (cur.width * upscaleFactor).coerceAtMost(maxCap)
                val targetH = (cur.height * upscaleFactor).coerceAtMost(maxCap)
                val ratio = min(targetW.toFloat() / cur.width, targetH.toFloat() / cur.height)
                val finalW = (cur.width * ratio).roundToInt().coerceAtLeast(cur.width)
                val finalH = (cur.height * ratio).roundToInt().coerceAtLeast(cur.height)
                while (cur.width < finalW || cur.height < finalH) {
                    val nextW = min((cur.width * 1.6f).roundToInt(), finalW)
                    val nextH = min((cur.height * 1.6f).roundToInt(), finalH)
                    if (nextW == cur.width && nextH == cur.height) break
                    val stepped = Bitmap.createScaledBitmap(cur, nextW, nextH, true)
                    cur.recycle()
                    cur = stepped
                }
            }

            // 2. Edge-preserving noise reduction
            if (denoiseAmount > 0.05f) {
                val blur = fastBoxBlur(cur, radius = (denoiseAmount * 3f).roundToInt().coerceIn(1, 3), passes = 1)
                val w = cur.width; val h = cur.height
                val pOrig = IntArray(w * h); val pBlur = IntArray(w * h)
                cur.getPixels(pOrig, 0, w, 0, 0, w, h)
                blur.getPixels(pBlur, 0, w, 0, 0, w, h)
                blur.recycle()
                val threshold = 18f + denoiseAmount * 32f
                val mix = (denoiseAmount * 0.65f).coerceIn(0f, 0.7f)
                for (i in pOrig.indices) {
                    val o = pOrig[i]; val b = pBlur[i]
                    val a = (o ushr 24) and 0xFF
                    val ro = (o ushr 16) and 0xFF; val go = (o ushr 8) and 0xFF; val bo = o and 0xFF
                    val rb = (b ushr 16) and 0xFF; val gb = (b ushr 8) and 0xFF; val bb = b and 0xFF
                    val diff = abs(ro - rb) + abs(go - gb) + abs(bo - bb)
                    if (diff < threshold * 2f) {
                        val nr = (ro + (rb - ro) * mix).roundToInt().coerceIn(0, 255)
                        val ng = (go + (gb - go) * mix).roundToInt().coerceIn(0, 255)
                        val nb = (bo + (bb - bo) * mix).roundToInt().coerceIn(0, 255)
                        pOrig[i] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
                    }
                }
                cur.setPixels(pOrig, 0, w, 0, 0, w, h)
            }

            // 3. Unsharp mask Sharpen (+ Strong Deblur shock-contrast pass)
            val totalSharp = sharpenAmount.coerceIn(0f, 1f) + (if (strongDeblur) 0.75f else 0f)
            if (totalSharp > 0.05f) {
                val blurRad = if (strongDeblur) 2 else 1
                val blurred = fastBoxBlur(cur, radius = blurRad, passes = 1)
                val w = cur.width; val h = cur.height
                val pOrig = IntArray(w * h); val pBlur = IntArray(w * h)
                cur.getPixels(pOrig, 0, w, 0, 0, w, h)
                blurred.getPixels(pBlur, 0, w, 0, 0, w, h)
                blurred.recycle()
                val strength = totalSharp * 1.4f
                for (i in pOrig.indices) {
                    val o = pOrig[i]; val b = pBlur[i]
                    val a = (o ushr 24) and 0xFF
                    val ro = (o ushr 16) and 0xFF; val go = (o ushr 8) and 0xFF; val bo = o and 0xFF
                    val rb = (b ushr 16) and 0xFF; val gb = (b ushr 8) and 0xFF; val bb = b and 0xFF
                    val nr = (ro + (ro - rb) * strength).roundToInt().coerceIn(0, 255)
                    val ng = (go + (go - gb) * strength).roundToInt().coerceIn(0, 255)
                    val nb = (bo + (bo - bb) * strength).roundToInt().coerceIn(0, 255)
                    pOrig[i] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
                }
                cur.setPixels(pOrig, 0, w, 0, 0, w, h)
            }

            // 4. Clean cut-out edges (remove faint halo semi-transparent pixels)
            if (cleanCutoutEdges) {
                val w = cur.width; val h = cur.height
                val pix = IntArray(w * h)
                cur.getPixels(pix, 0, w, 0, 0, w, h)
                for (i in pix.indices) {
                    val a = (pix[i] ushr 24) and 0xFF
                    if (a in 1..245) {
                        val cleanedA = ((a - 45f) / 185f * 255f).roundToInt().coerceIn(0, 255)
                        pix[i] = (cleanedA shl 24) or (pix[i] and 0x00FFFFFF)
                    }
                }
                cur.setPixels(pix, 0, w, 0, 0, w, h)
            }

            val savedUri = saveProcessedPng(context, cur, "enh")
            val dims = "${cur.width}×${cur.height} px"
            cur.recycle()
            EnhanceResult(true, fileUri = savedUri, message = "Enhanced ($dims)")
        } catch (_: OutOfMemoryError) {
            EnhanceResult(false, message = "Low memory — try a lower upscale factor")
        } catch (e: Exception) {
            EnhanceResult(false, message = e.localizedMessage ?: "Enhancement failed")
        }
    }

    /** F-49: Smooth photo-shape outline following transparent alpha contour (multi-ring outward stacked). */
    fun drawPhotoShapeOutlines(
        canvas: Canvas,
        contentBmp: Bitmap,
        outlines: List<ShapeOutline>,
        destRect: RectF
    ) {
        if (outlines.isEmpty()) return
        val alphaMask = contentBmp.extractAlpha()
        val scaleX = destRect.width() / contentBmp.width.coerceAtLeast(1)
        val scaleY = destRect.height() / contentBmp.height.coerceAtLeast(1)
        val avgScale = ((scaleX + scaleY) * 0.5f).coerceAtLeast(0.1f)

        var cumulative = outlines.sumOf { it.width.toDouble() }.toFloat()
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        for (i in outlines.lastIndex downTo 0) {
            val o = outlines[i]
            val radiusCanvas = cumulative.coerceAtLeast(1f)
            ringPaint.color = o.color.toInt()
            val samples = 16
            for (s in 0 until samples) {
                val rad = (2.0 * PI * s) / samples
                val ox = (cos(rad) * radiusCanvas).toFloat()
                val oy = (sin(rad) * radiusCanvas).toFloat()
                val shifted = RectF(destRect).apply { offset(ox, oy) }
                canvas.drawBitmap(alphaMask, null, shifted, ringPaint)
            }
            if (radiusCanvas > 6f * avgScale) {
                val midR = radiusCanvas * 0.55f
                for (s in 0 until 8) {
                    val rad = (2.0 * PI * s) / 8.0
                    val shifted = RectF(destRect).apply {
                        offset((cos(rad) * midR).toFloat(), (sin(rad) * midR).toFloat())
                    }
                    canvas.drawBitmap(alphaMask, null, shifted, ringPaint)
                }
            }
            cumulative -= o.width
        }
        alphaMask.recycle()
    }

    /** F-50: Repeat image/SVG around all 4 edges with seamless mirror-mitered corners (zero chopped motifs). */
    fun drawRepeatBorderFrame(
        canvas: Canvas,
        bmp: Bitmap,
        w: Float,
        h: Float,
        frame: ImageRepeatFrame,
        paint: Paint
    ) {
        val t = frame.thickness.coerceIn(10f, min(w, h) * 0.48f)
        val gap = frame.gap.coerceIn(0f, 300f)
        val tileAspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
        val desiredTileLen = (t * tileAspect).coerceIn(12f, max(w, h))
        val desiredStep = (desiredTileLen + gap).coerceAtLeast(12f)

        canvas.save()
        if (frame.cornerRadius > 0.5f) {
            val r = frame.cornerRadius.coerceIn(0f, min(w, h) * 0.5f)
            val radii = floatArrayOf(
                if (frame.roundTL) r else 0f, if (frame.roundTL) r else 0f,
                if (frame.roundTR) r else 0f, if (frame.roundTR) r else 0f,
                if (frame.roundBR) r else 0f, if (frame.roundBR) r else 0f,
                if (frame.roundBL) r else 0f, if (frame.roundBL) r else 0f
            )
            val clipPath = Path().apply { addRoundRect(RectF(0f, 0f, w, h), radii, Path.Direction.CW) }
            canvas.clipPath(clipPath)
        }

        // Helper: draws one edge with exact integer motifs across the inner span [t .. edgeLength - t]
        // and symmetric corner extensions across both 45-degree miter diagonals so all 4 corners meet pixel-for-pixel!
        fun drawTopEdgeStrip(edgeLength: Float) {
            canvas.save()
            // Clip first to strip bounds, then to 45-degree miter trapezoid (with 0.75px overlap to prevent hairline cracks)
            canvas.clipRect(0f, 0f, edgeLength, t)
            val eps = 0.75f
            val trap = Path().apply {
                moveTo(-eps, -eps)
                lineTo(edgeLength + eps, -eps)
                lineTo(edgeLength - t + eps, t + eps)
                lineTo(t - eps, t + eps)
                close()
            }
            canvas.clipPath(trap)

            val innerLen = (edgeLength - 2f * t).coerceAtLeast(0f)
            val count = if (innerLen >= 8f) {
                max(1, (innerLen / desiredStep).roundToInt())
            } else {
                0
            }
            val fittedStep = if (count > 0) innerLen / count else desiredStep
            val fittedTileLen = (fittedStep - gap).coerceAtLeast(min(fittedStep, 8f))

            fun drawTileAt(xPos: Float) {
                if (frame.flipInside) {
                    canvas.save()
                    canvas.scale(1f, -1f, xPos + fittedTileLen * 0.5f, t * 0.5f)
                    canvas.drawBitmap(bmp, null, RectF(xPos, 0f, xPos + fittedTileLen, t), paint)
                    canvas.restore()
                } else {
                    canvas.drawBitmap(bmp, null, RectF(xPos, 0f, xPos + fittedTileLen, t), paint)
                }
            }

            // 1. Exact integer motifs spanning cleanly from inner-left corner (t) to inner-right corner (edgeLength - t)
            for (k in 0 until count) {
                drawTileAt(t + k * fittedStep)
            }

            // 2. Right corner miter extension: seamlessly continues forward from (edgeLength - t) outward to edgeLength
            var rightOff = 0f
            while (rightOff < t + fittedStep) {
                drawTileAt((edgeLength - t) + rightOff)
                rightOff += fittedStep
            }

            // 3. Left corner miter extension: horizontally mirrored across x = t so BOTH strips draw
            // the EXACT same pixel along the 45-degree diagonal AND join continuously at x = t!
            canvas.save()
            canvas.scale(-1f, 1f, t, 0f)
            var leftOff = 0f
            while (leftOff < t + fittedStep) {
                drawTileAt(t + leftOff)
                leftOff += fittedStep
            }
            canvas.restore()

            canvas.restore()
        }

        // Top edge
        drawTopEdgeStrip(w)
        // Bottom edge
        canvas.save()
        canvas.translate(w, h)
        canvas.rotate(180f)
        drawTopEdgeStrip(w)
        canvas.restore()
        // Right edge
        canvas.save()
        canvas.translate(w, 0f)
        canvas.rotate(90f)
        drawTopEdgeStrip(h)
        canvas.restore()
        // Left edge
        canvas.save()
        canvas.translate(0f, h)
        canvas.rotate(-90f)
        drawTopEdgeStrip(h)
        canvas.restore()

        canvas.restore()
    }

    /** F-26: Raster Boolean Ops (Union, Cut, Intersect, Exclude, Photo in Shape, Merge) with alpha crop. */
    fun performBooleanOp(
        context: Context,
        doc: PosterDocument,
        selectedLayers: List<PosterLayer>,
        op: BooleanOpKind
    ): BooleanOpResult {
        if (selectedLayers.size < 2) {
            return BooleanOpResult(false, message = "Select at least 2 layers")
        }
        return try {
            val maxDim = 2400
            val scale = min(1f, maxDim.toFloat() / max(doc.width, doc.height).coerceAtLeast(1))
            val bw = (doc.width * scale).roundToInt().coerceAtLeast(64)
            val bh = (doc.height * scale).roundToInt().coerceAtLeast(64)

            val outBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val outCanvas = Canvas(outBmp)

            when (op) {
                BooleanOpKind.MERGE -> {
                    outCanvas.save()
                    outCanvas.scale(scale, scale)
                    selectedLayers.forEach { layer ->
                        PosterRenderer.drawSingleLayerDirect(context, outCanvas, layer, maxDim)
                    }
                    outCanvas.restore()
                }
                BooleanOpKind.UNION -> {
                    val baseColor = when (val first = selectedLayers.first()) {
                        is ShapeLayer -> first.resolvedFill().solidColor.toInt()
                        is TextLayer -> first.resolvedFill().solidColor.toInt()
                        else -> Color.WHITE
                    }
                    outCanvas.save()
                    outCanvas.scale(scale, scale)
                    selectedLayers.forEach { layer ->
                        PosterRenderer.drawSingleLayerDirect(context, outCanvas, layer, maxDim)
                    }
                    outCanvas.restore()
                    val tintP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = baseColor
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                    }
                    outCanvas.drawRect(0f, 0f, bw.toFloat(), bh.toFloat(), tintP)
                }
                BooleanOpKind.CUT, BooleanOpKind.INTERSECT, BooleanOpKind.EXCLUDE -> {
                    val base = selectedLayers.first()
                    val rest = selectedLayers.drop(1)
                    outCanvas.save()
                    outCanvas.scale(scale, scale)
                    PosterRenderer.drawSingleLayerDirect(context, outCanvas, base, maxDim)
                    outCanvas.restore()

                    val maskBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                    val mc = Canvas(maskBmp)
                    mc.scale(scale, scale)
                    rest.forEach { layer ->
                        PosterRenderer.drawSingleLayerDirect(context, mc, layer, maxDim)
                    }
                    val mode = when (op) {
                        BooleanOpKind.CUT -> PorterDuff.Mode.DST_OUT
                        BooleanOpKind.INTERSECT -> PorterDuff.Mode.DST_IN
                        BooleanOpKind.EXCLUDE -> PorterDuff.Mode.XOR
                        else -> PorterDuff.Mode.SRC_OVER
                    }
                    val xp = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(mode) }
                    outCanvas.drawBitmap(maskBmp, 0f, 0f, xp)
                    maskBmp.recycle()
                }
                BooleanOpKind.PHOTO_IN_SHAPE -> {
                    val photo = selectedLayers.firstOrNull { it is ImageLayer }
                        ?: selectedLayers.last()
                    val shapeMask = selectedLayers.firstOrNull { it.id != photo.id }
                        ?: selectedLayers.first()
                    outCanvas.save()
                    outCanvas.scale(scale, scale)
                    PosterRenderer.drawSingleLayerDirect(context, outCanvas, photo, maxDim)
                    outCanvas.restore()

                    val maskBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                    val mc = Canvas(maskBmp)
                    mc.scale(scale, scale)
                    PosterRenderer.drawSingleLayerDirect(context, mc, shapeMask, maxDim)
                    val xp = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
                    outCanvas.drawBitmap(maskBmp, 0f, 0f, xp)
                    maskBmp.recycle()
                }
            }

            // Alpha-crop to tight non-transparent bounding box
            val cropRect = findAlphaBounds(outBmp)
            if (cropRect == null || cropRect.width() < 2 || cropRect.height() < 2) {
                outBmp.recycle()
                return BooleanOpResult(false, message = "Result is empty — layers must overlap")
            }

            val cropped = Bitmap.createBitmap(outBmp, cropRect.left, cropRect.top, cropRect.width(), cropRect.height())
            outBmp.recycle()

            val fileUri = saveProcessedPng(context, cropped, "bool_${op.name.lowercase()}")
            cropped.recycle()

            val invScale = 1f / scale
            val newLayer = ImageLayer(
                name = if (op == BooleanOpKind.MERGE) "Merged (${selectedLayers.size})" else "${op.label} Result",
                x = cropRect.left * invScale,
                y = cropRect.top * invScale,
                width = (cropRect.width() * invScale).coerceAtLeast(24f),
                height = (cropRect.height() * invScale).coerceAtLeast(24f),
                customImageUri = fileUri,
                mergedChildren = if (op == BooleanOpKind.MERGE) selectedLayers else emptyList()
            )
            BooleanOpResult(true, layer = newLayer, message = "${op.label} done")
        } catch (_: OutOfMemoryError) {
            BooleanOpResult(false, message = "Low memory — try a smaller canvas size")
        } catch (e: Exception) {
            BooleanOpResult(false, message = e.localizedMessage ?: "${op.label} failed")
        }
    }

    /**
     * CorelDRAW-style "Convert Text to Object":
     * Rasterizes a styled TextLayer (custom font, curve, gradient/texture, outlines, 3D depth, emboss, shadow, box)
     * at crisp high resolution, alpha-crops tightly, and places the resulting ImageLayer at the exact same canvas spot
     * while preserving rotation, flip, 3D tilt, opacity, blend mode, and storing the original TextLayer for Unmerge!
     */
    fun convertTextLayerToObject(
        context: Context,
        textLayer: TextLayer
    ): BooleanOpResult {
        if (textLayer.text.isBlank() && !textLayer.isBoxActive()) {
            return BooleanOpResult(false, message = "Cannot convert empty text to an object")
        }
        return try {
            val bounds = TextEffectsRenderer.measureVisualBoundsInLayer(context, textLayer)
            bounds.inset(-16f, -16f)
            val spanW = bounds.width().coerceAtLeast(32f)
            val spanH = bounds.height().coerceAtLeast(32f)

            val maxDim = 2200f
            val renderScale = min(2.5f, maxDim / max(spanW, spanH)).coerceIn(0.5f, 2.5f)
            val bmpW = (spanW * renderScale).roundToInt().coerceIn(32, 2400)
            val bmpH = (spanH * renderScale).roundToInt().coerceIn(32, 2400)

            val workBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(workBmp)
            canvas.scale(renderScale, renderScale)
            canvas.translate(-bounds.left, -bounds.top)

            // Render at full opacity without outer transform so transform transfers cleanly onto ImageLayer
            val cleanText = textLayer.copy(
                opacity = 1f,
                rotation = 0f,
                flipH = false,
                flipV = false,
                rotX = 0f,
                rotY = 0f,
                blendMode = LayerBlendMode.NORMAL,
                blendInLayerId = null
            )
            TextEffectsRenderer.drawTextLayer(context, canvas, cleanText, 2400)

            val rawCrop = findAlphaBounds(workBmp)
            if (rawCrop == null || rawCrop.width() < 2 || rawCrop.height() < 2) {
                workBmp.recycle()
                return BooleanOpResult(false, message = "Rendered text is empty")
            }

            // 2px AA safety margin so strokes/shadows never touch bitmap edges
            val cropRect = Rect(
                (rawCrop.left - 2).coerceAtLeast(0),
                (rawCrop.top - 2).coerceAtLeast(0),
                (rawCrop.right + 2).coerceAtMost(bmpW),
                (rawCrop.bottom + 2).coerceAtMost(bmpH)
            )
            val cropped = Bitmap.createBitmap(
                workBmp,
                cropRect.left,
                cropRect.top,
                cropRect.width().coerceAtLeast(2),
                cropRect.height().coerceAtLeast(2)
            )
            workBmp.recycle()

            val fileUri = saveProcessedPng(context, cropped, "text_obj")
            cropped.recycle()

            val invScale = 1f / renderScale
            val localLeft = bounds.left + cropRect.left * invScale
            val localTop = bounds.top + cropRect.top * invScale
            val localW = (cropRect.width() * invScale).coerceAtLeast(16f)
            val localH = (cropRect.height() * invScale).coerceAtLeast(16f)

            // Exact pivot-preserving placement across any rotation and flip
            val localCx = localLeft + localW * 0.5f
            val localCy = localTop + localH * 0.5f
            val dx = localCx - textLayer.width * 0.5f
            val dy = localCy - textLayer.height * 0.5f
            val fdx = if (textLayer.flipH) -dx else dx
            val fdy = if (textLayer.flipV) -dy else dy
            val rad = Math.toRadians(textLayer.rotation.toDouble())
            val cosR = cos(rad).toFloat()
            val sinR = sin(rad).toFloat()
            val worldCx = (textLayer.x + textLayer.width * 0.5f) + (fdx * cosR - fdy * sinR)
            val worldCy = (textLayer.y + textLayer.height * 0.5f) + (fdx * sinR + fdy * cosR)

            val cleanName = textLayer.text.trim().replace('\n', ' ').take(22).ifBlank { textLayer.name }
            val objectLayer = ImageLayer(
                name = "$cleanName (Obj)",
                x = worldCx - localW * 0.5f,
                y = worldCy - localH * 0.5f,
                width = localW,
                height = localH,
                rotation = textLayer.rotation,
                opacity = textLayer.opacity,
                visible = textLayer.visible,
                locked = textLayer.locked,
                blendMode = textLayer.blendMode,
                blendInLayerId = textLayer.blendInLayerId,
                flipH = textLayer.flipH,
                flipV = textLayer.flipV,
                rotX = textLayer.rotX,
                rotY = textLayer.rotY,
                customImageUri = fileUri,
                mergedChildren = listOf(textLayer)
            )
            BooleanOpResult(true, layer = objectLayer, message = "Converted text to object (tap Unmerge anytime to restore text)")
        } catch (_: OutOfMemoryError) {
            BooleanOpResult(false, message = "Low memory — try reducing font size")
        } catch (e: Exception) {
            BooleanOpResult(false, message = e.localizedMessage ?: "Conversion failed")
        }
    }

    private fun findAlphaBounds(bmp: Bitmap): Rect? {
        val w = bmp.width
        val h = bmp.height
        val pix = IntArray(w * h)
        bmp.getPixels(pix, 0, w, 0, 0, w, h)
        var minX = w; var minY = h; var maxX = -1; var maxY = -1
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if (((pix[row + x] ushr 24) and 0xFF) > 3) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return null
        return Rect(minX, minY, maxX + 1, maxY + 1)
    }

    fun saveProcessedPng(context: Context, bmp: Bitmap, prefix: String): String {
        val dir = File(context.filesDir, "forma_assets").apply { if (!exists()) mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return "file://${file.absolutePath}"
    }

    /** F-43: Ramer-Douglas-Peucker simplification for freehand custom shapes. */
    fun simplifyRdp(points: List<CustomPoint>, epsilon: Float = 0.015f): List<CustomPoint> {
        if (points.size <= 3) return points
        var maxDist = 0f
        var maxIdx = 0
        val first = points.first()
        val last = points.last()
        for (i in 1 until points.lastIndex) {
            val d = perpendicularDistance(points[i], first, last)
            if (d > maxDist) {
                maxDist = d
                maxIdx = i
            }
        }
        return if (maxDist > epsilon) {
            val left = simplifyRdp(points.subList(0, maxIdx + 1), epsilon)
            val right = simplifyRdp(points.subList(maxIdx, points.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(first, last)
        }
    }

    private fun perpendicularDistance(pt: CustomPoint, a: CustomPoint, b: CustomPoint): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lenSq = dx * dx + dy * dy
        if (lenSq < 1e-6f) return hypot((pt.x - a.x).toDouble(), (pt.y - a.y).toDouble()).toFloat()
        val num = abs(dy * pt.x - dx * pt.y + b.x * a.y - b.y * a.x)
        return num / sqrt(lenSq)
    }

    /** Build smooth Catmull-Rom -> Cubic Bezier or straight polygon Path from normalized custom points. */
    fun buildCustomShapePath(
        points: List<CustomPoint>,
        w: Float,
        h: Float,
        smooth: Boolean,
        closed: Boolean
    ): Path {
        val path = Path()
        if (points.size < 2) return path
        val px = FloatArray(points.size) { points[it].x * w }
        val py = FloatArray(points.size) { points[it].y * h }
        path.moveTo(px[0], py[0])
        if (!smooth || points.size < 3) {
            for (i in 1 until points.size) {
                path.lineTo(px[i], py[i])
            }
            if (closed && points.size >= 3) path.close()
            return path
        }
        val n = points.size
        val segCount = if (closed) n else n - 1
        for (i in 0 until segCount) {
            val i0 = if (closed) (i - 1 + n) % n else (i - 1).coerceAtLeast(0)
            val i1 = i
            val i2 = if (closed) (i + 1) % n else (i + 1).coerceAtMost(n - 1)
            val i3 = if (closed) (i + 2) % n else (i + 2).coerceAtMost(n - 1)
            val cp1x = px[i1] + (px[i2] - px[i0]) / 6f
            val cp1y = py[i1] + (py[i2] - py[i0]) / 6f
            val cp2x = px[i2] - (px[i3] - px[i1]) / 6f
            val cp2y = py[i2] - (py[i3] - py[i1]) / 6f
            path.cubicTo(cp1x, cp1y, cp2x, cp2y, px[i2], py[i2])
        }
        if (closed) path.close()
        return path
    }

    /**
     * Canonical quadratic-Bezier midpoint stroke path shared by live canvas preview
     * and committed PaintLayer rendering so live drawing and final strokes are 100% identical.
     */
    fun buildSmoothStrokePath(
        points: List<CustomPoint>,
        scaleX: Float = 1f,
        scaleY: Float = 1f,
        offsetX: Float = 0f,
        offsetY: Float = 0f
    ): Path {
        val path = Path()
        if (points.isEmpty()) return path
        val x0 = offsetX + points[0].x * scaleX
        val y0 = offsetY + points[0].y * scaleY
        path.moveTo(x0, y0)
        if (points.size == 1) return path
        if (points.size == 2) {
            path.lineTo(offsetX + points[1].x * scaleX, offsetY + points[1].y * scaleY)
            return path
        }
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val cur = points[i]
            val px = offsetX + prev.x * scaleX
            val py = offsetY + prev.y * scaleY
            val mx = offsetX + (prev.x + cur.x) * 0.5f * scaleX
            val my = offsetY + (prev.y + cur.y) * 0.5f * scaleY
            path.quadTo(px, py, mx, my)
        }
        val last = points.last()
        path.lineTo(offsetX + last.x * scaleX, offsetY + last.y * scaleY)
        return path
    }
}

/**
 * 2-stage cascaded real-time stroke stabilizer (Procreate StreamLine-style filter)
 * that eliminates >95% of touchscreen tremor LIVE while dragging, while keeping
 * responsive tracking during fast sweeps and zero-pop finishing on finger lift.
 */
class LiveStrokeStabilizer(
    smoothness: Float = 0.55f,
    private val minSpacing: Float = 1.6f
) {
    private val s = smoothness.coerceIn(0f, 1f)
    private val baseAlpha = 1f - s * 0.72f
    private var initialized = false
    private var f1x = 0f
    private var f1y = 0f
    private var fx = 0f
    private var fy = 0f
    private var lastEmittedX = 0f
    private var lastEmittedY = 0f

    fun start(pt: CustomPoint): CustomPoint {
        initialized = true
        f1x = pt.x
        f1y = pt.y
        fx = pt.x
        fy = pt.y
        lastEmittedX = pt.x
        lastEmittedY = pt.y
        return pt
    }

    fun push(raw: CustomPoint): CustomPoint? {
        if (!initialized) return start(raw)
        val dx1 = raw.x - f1x
        val dy1 = raw.y - f1y
        val dist = hypot(dx1.toDouble(), dy1.toDouble()).toFloat()
        if (dist < 1e-4f) return null

        // Adaptive velocity boost keeps fast calligraphic sweeps responsive without lag
        val speedBoost = ((dist / (minSpacing.coerceAtLeast(0.001f) * 18f)).coerceIn(0f, 1f)) * 0.22f
        val alpha1 = (baseAlpha + speedBoost).coerceIn(0.20f, 1f)
        val alpha2 = (baseAlpha * 0.85f + speedBoost).coerceIn(0.18f, 1f)

        // Stage 1: remove raw touch jitter
        f1x += dx1 * alpha1
        f1y += dy1 * alpha1

        // Stage 2: smooth tangent velocity (when smoothness == 0, passes straight through)
        if (s <= 0.01f) {
            fx = f1x
            fy = f1y
        } else {
            fx += (f1x - fx) * alpha2
            fy += (f1y - fy) * alpha2
        }

        val emitDist = hypot((fx - lastEmittedX).toDouble(), (fy - lastEmittedY).toDouble()).toFloat()
        if (emitDist >= minSpacing) {
            lastEmittedX = fx
            lastEmittedY = fy
            return CustomPoint(fx, fy)
        }
        return null
    }

    /** Gently catches up to the final touch position on finger-up with zero kink. */
    fun finish(rawEnd: CustomPoint): List<CustomPoint> {
        if (!initialized) return emptyList()
        val tail = mutableListOf<CustomPoint>()
        val remDist = hypot((rawEnd.x - fx).toDouble(), (rawEnd.y - fy).toDouble()).toFloat()
        if (remDist <= minSpacing * 0.35f) return tail

        val midX = fx + (rawEnd.x - fx) * 0.50f
        val midY = fy + (rawEnd.y - fy) * 0.50f
        if (hypot((midX - lastEmittedX).toDouble(), (midY - lastEmittedY).toDouble()).toFloat() >= minSpacing * 0.45f) {
            tail.add(CustomPoint(midX, midY))
            lastEmittedX = midX
            lastEmittedY = midY
        }
        val endX = fx + (rawEnd.x - fx) * (1f - s * 0.22f)
        val endY = fy + (rawEnd.y - fy) * (1f - s * 0.22f)
        if (hypot((endX - lastEmittedX).toDouble(), (endY - lastEmittedY).toDouble()).toFloat() >= minSpacing * 0.25f) {
            tail.add(CustomPoint(endX, endY))
            lastEmittedX = endX
            lastEmittedY = endY
        }
        f1x = endX
        f1y = endY
        fx = endX
        fy = endY
        return tail
    }
}

