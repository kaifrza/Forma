package com.formastudio.poster.engine

import android.content.Context
import android.graphics.*
import android.os.Build
import com.formastudio.poster.model.*
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

object PaintShaderFactory {

    fun buildGradientShader(
        type: GradientType,
        stops: List<GradientStop>,
        angleDeg: Float,
        width: Float,
        height: Float
    ): Shader {
        val safeW = width.coerceAtLeast(1f)
        val safeH = height.coerceAtLeast(1f)
        val sorted = if (stops.size >= 2) {
            stops.sortedBy { it.position }
        } else {
            val c = stops.firstOrNull()?.color ?: 0xFFFFFFFF
            listOf(GradientStop(c, 0f), GradientStop(c, 1f))
        }

        val colors = IntArray(sorted.size) { sorted[it].color.toInt() }
        val positions = FloatArray(sorted.size) { sorted[it].position.coerceIn(0f, 1f) }
        val cx = safeW * 0.5f
        val cy = safeH * 0.5f

        return when (type) {
            GradientType.LINEAR -> {
                val rad = Math.toRadians(angleDeg.toDouble())
                val halfDiag = hypot(safeW.toDouble(), safeH.toDouble()).toFloat() * 0.5f
                val dx = (cos(rad) * halfDiag).toFloat()
                val dy = (sin(rad) * halfDiag).toFloat()
                LinearGradient(
                    cx - dx, cy - dy,
                    cx + dx, cy + dy,
                    colors,
                    positions,
                    Shader.TileMode.CLAMP
                )
            }
            GradientType.RADIAL -> {
                val radius = max(safeW, safeH) * 0.65f
                RadialGradient(
                    cx, cy,
                    radius.coerceAtLeast(1f),
                    colors,
                    positions,
                    Shader.TileMode.CLAMP
                )
            }
            GradientType.CONIC -> {
                val sweep = SweepGradient(cx, cy, colors, positions)
                if (angleDeg != 0f) {
                    val m = Matrix()
                    m.setRotate(angleDeg, cx, cy)
                    sweep.setLocalMatrix(m)
                }
                sweep
            }
        }
    }

    fun getPatternTileBitmap(
        kind: PatternKind,
        color1: Long,
        color2: Long,
        tileSize: Int = 64
    ): Bitmap? {
        val safeSize = tileSize.coerceIn(20, 220)
        val key = "pat_${kind.name}_${color1}_${color2}_$safeSize"
        return BitmapCache.getOrCreateCachedBitmap(key) {
            createPatternTile(kind, color1.toInt(), color2.toInt(), safeSize)
        }
    }

    fun buildPatternShader(
        kind: PatternKind,
        color1: Long,
        color2: Long,
        scale: Float
    ): Shader {
        val tileSize = (64f * scale.coerceIn(0.3f, 3.0f)).toInt().coerceIn(20, 220)
        val bmp = getPatternTileBitmap(kind, color1, color2, tileSize)
        return if (bmp != null) {
            BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        } else {
            LinearGradient(0f, 0f, 1f, 1f, color1.toInt(), color2.toInt(), Shader.TileMode.CLAMP)
        }
    }

    private fun createPatternTile(kind: PatternKind, c1: Int, c2: Int, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = size.toFloat()
        val isTransparentBg = Color.alpha(c2) == 0
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = c2
            style = Paint.Style.FILL
            if (isTransparentBg) {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            }
        }
        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c1; style = Paint.Style.FILL }
        if (!isTransparentBg) {
            c.drawRect(0f, 0f, s, s, bgPaint)
        }

        fun strokePaint(widthFactor: Float, minPx: Float = 1.6f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = c1
            style = Paint.Style.STROKE
            strokeWidth = (s * widthFactor).coerceAtLeast(minPx)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        when (kind) {
            PatternKind.DOTS -> {
                val r = s * 0.19f
                c.drawCircle(s * 0.25f, s * 0.25f, r, fgPaint)
                c.drawCircle(s * 0.75f, s * 0.75f, r, fgPaint)
            }
            PatternKind.STRIPES -> {
                c.drawRect(0f, 0f, s * 0.5f, s, fgPaint)
            }
            PatternKind.H_STRIPES -> {
                c.drawRect(0f, 0f, s, s * 0.5f, fgPaint)
            }
            PatternKind.DIAGONAL -> {
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = c1
                    style = Paint.Style.STROKE
                    strokeWidth = s * 0.26f
                }
                c.drawLine(-s * 0.25f, s * 0.25f, s * 0.25f, -s * 0.25f, stroke)
                c.drawLine(-s * 0.25f, s * 1.25f, s * 1.25f, -s * 0.25f, stroke)
                c.drawLine(s * 0.75f, s * 1.25f, s * 1.25f, s * 0.75f, stroke)
            }
            PatternKind.CHECKER -> {
                val half = s * 0.5f
                c.drawRect(0f, 0f, half, half, fgPaint)
                c.drawRect(half, half, s, s, fgPaint)
            }
            PatternKind.GRID -> {
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = c1
                    style = Paint.Style.STROKE
                    strokeWidth = (s * 0.08f).coerceAtLeast(1.8f)
                }
                c.drawLine(0f, 0f, s, 0f, stroke)
                c.drawLine(0f, 0f, 0f, s, stroke)
            }
            PatternKind.DOT_GRID -> {
                val r = (s * 0.10f).coerceAtLeast(1.8f)
                c.drawCircle(s * 0.5f, s * 0.5f, r, fgPaint)
            }
            PatternKind.ZIGZAG -> {
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = c1
                    style = Paint.Style.STROKE
                    strokeWidth = (s * 0.14f).coerceAtLeast(2.5f)
                    strokeJoin = Paint.Join.MITER
                }
                val p = Path().apply {
                    moveTo(0f, s * 0.75f)
                    lineTo(s * 0.25f, s * 0.25f)
                    lineTo(s * 0.5f, s * 0.75f)
                    lineTo(s * 0.75f, s * 0.25f)
                    lineTo(s, s * 0.75f)
                }
                c.drawPath(p, stroke)
            }
            PatternKind.CROSSHATCH -> {
                val stroke = strokePaint(0.07f, 1.5f)
                c.drawLine(0f, s, s, 0f, stroke)
                c.drawLine(0f, 0f, s, s, stroke)
                c.drawLine(-s * 0.5f, s * 0.5f, s * 0.5f, -s * 0.5f, stroke)
                c.drawLine(s * 0.5f, s * 1.5f, s * 1.5f, s * 0.5f, stroke)
                c.drawLine(-s * 0.5f, s * 0.5f, s * 0.5f, s * 1.5f, stroke)
                c.drawLine(s * 0.5f, -s * 0.5f, s * 1.5f, s * 0.5f, stroke)
            }
            PatternKind.DIAMONDS -> {
                val p = Path().apply {
                    moveTo(s * 0.5f, 0f)
                    lineTo(s, s * 0.5f)
                    lineTo(s * 0.5f, s)
                    lineTo(0f, s * 0.5f)
                    close()
                }
                c.drawPath(p, fgPaint)
                val inner = Path().apply {
                    moveTo(s * 0.5f, s * 0.26f)
                    lineTo(s * 0.74f, s * 0.5f)
                    lineTo(s * 0.5f, s * 0.74f)
                    lineTo(s * 0.26f, s * 0.5f)
                    close()
                }
                c.drawPath(inner, bgPaint)
            }
            PatternKind.HEXAGONS -> {
                val stroke = strokePaint(0.075f, 1.6f)
                val y1 = s / 6f
                val y2 = s * 0.5f
                val y3 = s * 4f / 6f
                // Seamless honeycomb lattice
                c.drawLine(0f, y1, 0f, y2, stroke)
                c.drawLine(s, y1, s, y2, stroke)
                c.drawLine(s * 0.5f, y3, s * 0.5f, s, stroke)
                c.drawLine(0f, y1, s * 0.5f, 0f, stroke)
                c.drawLine(s, y1, s * 0.5f, 0f, stroke)
                c.drawLine(0f, y2, s * 0.5f, y3, stroke)
                c.drawLine(s, y2, s * 0.5f, y3, stroke)
            }
            PatternKind.ISLAMIC_STAR -> {
                val stroke = strokePaint(0.065f, 1.5f)
                val cx = s * 0.5f
                val cy = s * 0.5f
                val rSq = s * 0.24f
                // Axis-aligned square
                c.drawRect(cx - rSq, cy - rSq, cx + rSq, cy + rSq, stroke)
                // 45-degree rotated square (Rub el Hizb 8-point star)
                val rDiag = rSq * 1.4142f
                val starDiag = Path().apply {
                    moveTo(cx, cy - rDiag)
                    lineTo(cx + rDiag, cy)
                    lineTo(cx, cy + rDiag)
                    lineTo(cx - rDiag, cy)
                    close()
                }
                c.drawPath(starDiag, stroke)
                // Cardinal connectors to tile edges
                c.drawLine(cx, 0f, cx, cy - rDiag, stroke)
                c.drawLine(cx, cy + rDiag, cx, s, stroke)
                c.drawLine(0f, cy, cx - rDiag, cy, stroke)
                c.drawLine(cx + rDiag, cy, s, cy, stroke)
                // Corner diamond accents so adjacent stars interlock seamlessly
                val cr = s * 0.16f
                val corners = arrayOf(0f to 0f, s to 0f, 0f to s, s to s)
                corners.forEach { (px, py) ->
                    val cp = Path().apply {
                        moveTo(px, py - cr)
                        lineTo(px + cr, py)
                        lineTo(px, py + cr)
                        lineTo(px - cr, py)
                        close()
                    }
                    c.drawPath(cp, stroke)
                }
                c.drawCircle(cx, cy, (s * 0.06f).coerceAtLeast(1.6f), fgPaint)
            }
            PatternKind.ARABESQUE -> {
                val stroke = strokePaint(0.07f, 1.5f)
                val r = s * 0.5f
                // Interlocking Moroccan quatrefoil arcs at all 4 corners + center
                c.drawCircle(0f, 0f, r, stroke)
                c.drawCircle(s, 0f, r, stroke)
                c.drawCircle(0f, s, r, stroke)
                c.drawCircle(s, s, r, stroke)
                val innerR = s * 0.16f
                val centerPetal = Path().apply {
                    moveTo(s * 0.5f, s * 0.5f - innerR)
                    lineTo(s * 0.5f + innerR, s * 0.5f)
                    lineTo(s * 0.5f, s * 0.5f + innerR)
                    lineTo(s * 0.5f - innerR, s * 0.5f)
                    close()
                }
                c.drawPath(centerPetal, stroke)
                val dotR = (s * 0.055f).coerceAtLeast(1.5f)
                c.drawCircle(0f, 0f, dotR, fgPaint)
                c.drawCircle(s, 0f, dotR, fgPaint)
                c.drawCircle(0f, s, dotR, fgPaint)
                c.drawCircle(s, s, dotR, fgPaint)
            }
            PatternKind.WAVES -> {
                val stroke = strokePaint(0.065f, 1.4f)
                fun drawFan(cx: Float, cy: Float) {
                    c.drawCircle(cx, cy, s * 0.50f, bgPaint)
                    c.drawCircle(cx, cy, s * 0.50f, stroke)
                    c.drawCircle(cx, cy, s * 0.34f, stroke)
                    c.drawCircle(cx, cy, s * 0.18f, stroke)
                }
                // Seamless Seigaiha overlapping fish-scale waves
                drawFan(0f, 0f)
                drawFan(s, 0f)
                drawFan(s * 0.5f, s * 0.5f)
                drawFan(0f, s)
                drawFan(s, s)
            }
            PatternKind.BRICKS -> {
                val stroke = strokePaint(0.075f, 1.6f)
                c.drawLine(0f, 0f, s, 0f, stroke)
                c.drawLine(0f, s * 0.5f, s, s * 0.5f, stroke)
                c.drawLine(s * 0.5f, 0f, s * 0.5f, s * 0.5f, stroke)
                c.drawLine(0f, s * 0.5f, 0f, s, stroke)
                c.drawLine(s, s * 0.5f, s, s, stroke)
            }
            PatternKind.TRIANGLES -> {
                fun tri(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
                    val p = Path().apply {
                        moveTo(x1, y1)
                        lineTo(x2, y2)
                        lineTo(x3, y3)
                        close()
                    }
                    c.drawPath(p, fgPaint)
                }
                tri(0f, 0f, s * 0.5f, 0f, s * 0.25f, s * 0.5f)
                tri(s * 0.5f, 0f, s, 0f, s * 0.75f, s * 0.5f)
                tri(s * 0.25f, s * 0.5f, s * 0.75f, s * 0.5f, s * 0.5f, s)
                tri(0f, s * 0.5f, s * 0.25f, s * 0.5f, 0f, s)
                tri(s * 0.75f, s * 0.5f, s, s * 0.5f, s, s)
            }
            PatternKind.CONCENTRIC -> {
                val stroke = strokePaint(0.07f, 1.5f)
                c.drawCircle(s * 0.5f, s * 0.5f, s * 0.39f, stroke)
                c.drawCircle(s * 0.5f, s * 0.5f, s * 0.22f, stroke)
                c.drawCircle(s * 0.5f, s * 0.5f, (s * 0.08f).coerceAtLeast(1.8f), fgPaint)
                val cr = s * 0.22f
                c.drawCircle(0f, 0f, cr, stroke)
                c.drawCircle(s, 0f, cr, stroke)
                c.drawCircle(0f, s, cr, stroke)
                c.drawCircle(s, s, cr, stroke)
            }
            PatternKind.PLUS_GRID -> {
                val stroke = strokePaint(0.09f, 1.8f)
                val arm = s * 0.13f
                fun drawPlus(cx: Float, cy: Float) {
                    c.drawLine(cx - arm, cy, cx + arm, cy, stroke)
                    c.drawLine(cx, cy - arm, cx, cy + arm, stroke)
                }
                drawPlus(s * 0.25f, s * 0.25f)
                drawPlus(s * 0.75f, s * 0.75f)
            }
            PatternKind.CONFETTI -> {
                // Festive dots, rotated bars, and diamond confetti
                c.drawCircle(s * 0.20f, s * 0.22f, s * 0.075f, fgPaint)
                c.drawCircle(s * 0.78f, s * 0.74f, s * 0.065f, fgPaint)
                val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = c1
                    style = Paint.Style.STROKE
                    strokeWidth = (s * 0.085f).coerceAtLeast(2f)
                    strokeCap = Paint.Cap.ROUND
                }
                c.drawLine(s * 0.62f, s * 0.16f, s * 0.84f, s * 0.32f, bar)
                c.drawLine(s * 0.16f, s * 0.78f, s * 0.38f, s * 0.64f, bar)
                val d = Path().apply {
                    moveTo(s * 0.50f, s * 0.38f)
                    lineTo(s * 0.60f, s * 0.50f)
                    lineTo(s * 0.50f, s * 0.62f)
                    lineTo(s * 0.40f, s * 0.50f)
                    close()
                }
                c.drawPath(d, fgPaint)
            }
            PatternKind.SUNBURST_TILE -> {
                fun drawSparkle(cx: Float, cy: Float, r: Float) {
                    val p = Path().apply {
                        moveTo(cx, cy - r)
                        quadTo(cx, cy, cx + r, cy)
                        quadTo(cx, cy, cx, cy + r)
                        quadTo(cx, cy, cx - r, cy)
                        quadTo(cx, cy, cx, cy - r)
                        close()
                    }
                    c.drawPath(p, fgPaint)
                }
                drawSparkle(s * 0.5f, s * 0.5f, s * 0.34f)
                val cr = s * 0.22f
                drawSparkle(0f, 0f, cr)
                drawSparkle(s, 0f, cr)
                drawSparkle(0f, s, cr)
                drawSparkle(s, s, cr)
            }
        }
        return bmp
    }

    fun applyFillSpec(
        context: Context,
        paint: Paint,
        spec: FillSpec,
        width: Float,
        height: Float,
        maxImgDim: Int = 1024
    ) {
        paint.shader = null
        when (spec.mode) {
            FillMode.SOLID -> {
                paint.color = spec.solidColor.toInt()
            }
            FillMode.GRADIENT -> {
                paint.color = Color.WHITE
                paint.shader = buildGradientShader(
                    type = spec.gradientType,
                    stops = spec.gradientStops,
                    angleDeg = spec.gradientAngle,
                    width = width,
                    height = height
                )
            }
            FillMode.PATTERN -> {
                paint.color = Color.WHITE
                paint.shader = buildPatternShader(
                    kind = spec.patternKind,
                    color1 = spec.patternColor1,
                    color2 = spec.patternColor2,
                    scale = spec.patternScale
                )
            }
            FillMode.TEXTURE -> {
                val bmp = if (!spec.textureUri.isNullOrBlank()) {
                    BitmapCache.getUriBitmap(context, spec.textureUri, maxImgDim)
                } else {
                    BitmapCache.getDrawableBitmap(context, spec.textureResName ?: "poster_jazz", maxImgDim)
                }
                if (bmp != null) {
                    paint.color = Color.WHITE
                    val shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                    val s = spec.textureScale.coerceIn(0.2f, 4.0f)
                    val m = Matrix().apply { setScale(s, s) }
                    shader.setLocalMatrix(m)
                    paint.shader = shader
                } else {
                    paint.color = spec.solidColor.toInt()
                }
            }
        }
    }

    fun applyBlendMode(paint: Paint, mode: LayerBlendMode) {
        if (mode == LayerBlendMode.NORMAL) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                paint.blendMode = null
            }
            paint.xfermode = null
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            paint.blendMode = when (mode) {
                LayerBlendMode.NORMAL -> BlendMode.SRC_OVER
                LayerBlendMode.MULTIPLY -> BlendMode.MULTIPLY
                LayerBlendMode.SCREEN -> BlendMode.SCREEN
                LayerBlendMode.OVERLAY -> BlendMode.OVERLAY
                LayerBlendMode.DARKEN -> BlendMode.DARKEN
                LayerBlendMode.LIGHTEN -> BlendMode.LIGHTEN
                LayerBlendMode.COLOR_DODGE -> BlendMode.COLOR_DODGE
                LayerBlendMode.COLOR_BURN -> BlendMode.COLOR_BURN
                LayerBlendMode.HARD_LIGHT -> BlendMode.HARD_LIGHT
                LayerBlendMode.SOFT_LIGHT -> BlendMode.SOFT_LIGHT
                LayerBlendMode.DIFFERENCE -> BlendMode.DIFFERENCE
                LayerBlendMode.EXCLUSION -> BlendMode.EXCLUSION
                LayerBlendMode.HUE -> BlendMode.HUE
                LayerBlendMode.SATURATION -> BlendMode.SATURATION
                LayerBlendMode.COLOR -> BlendMode.COLOR
                LayerBlendMode.LUMINOSITY -> BlendMode.LUMINOSITY
            }
        } else {
            val pd = when (mode) {
                LayerBlendMode.MULTIPLY, LayerBlendMode.COLOR_BURN -> PorterDuff.Mode.MULTIPLY
                LayerBlendMode.SCREEN, LayerBlendMode.COLOR_DODGE -> PorterDuff.Mode.SCREEN
                LayerBlendMode.OVERLAY, LayerBlendMode.HARD_LIGHT, LayerBlendMode.SOFT_LIGHT -> PorterDuff.Mode.OVERLAY
                LayerBlendMode.DARKEN -> PorterDuff.Mode.DARKEN
                LayerBlendMode.LIGHTEN -> PorterDuff.Mode.LIGHTEN
                else -> PorterDuff.Mode.SRC_OVER
            }
            paint.xfermode = PorterDuffXfermode(pd)
        }
    }

    fun buildTilt3DMatrix(rotX: Float, rotY: Float, pivotX: Float, pivotY: Float): Matrix {
        val m = Matrix()
        if (rotX == 0f && rotY == 0f) return m
        val cam = Camera()
        cam.save()
        cam.setLocation(0f, 0f, -14f)
        cam.rotateX(rotX.coerceIn(-75f, 75f))
        cam.rotateY(rotY.coerceIn(-75f, 75f))
        cam.getMatrix(m)
        cam.restore()
        m.preTranslate(-pivotX, -pivotY)
        m.postTranslate(pivotX, pivotY)
        return m
    }
}
