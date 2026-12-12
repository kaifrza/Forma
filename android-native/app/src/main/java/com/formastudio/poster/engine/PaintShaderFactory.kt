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

    fun buildPatternShader(
        kind: PatternKind,
        color1: Long,
        color2: Long,
        scale: Float
    ): Shader {
        val tileSize = (64f * scale.coerceIn(0.3f, 3.0f)).toInt().coerceIn(20, 220)
        val key = "pat_${kind.name}_${color1}_${color2}_$tileSize"
        val bmp = BitmapCache.getOrCreateCachedBitmap(key) {
            createPatternTile(kind, color1.toInt(), color2.toInt(), tileSize)
        }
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
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c2; style = Paint.Style.FILL }
        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c1; style = Paint.Style.FILL }
        c.drawRect(0f, 0f, s, s, bgPaint)

        when (kind) {
            PatternKind.DOTS -> {
                val r = s * 0.19f
                c.drawCircle(s * 0.25f, s * 0.25f, r, fgPaint)
                c.drawCircle(s * 0.75f, s * 0.75f, r, fgPaint)
            }
            PatternKind.STRIPES -> {
                c.drawRect(0f, 0f, s * 0.5f, s, fgPaint)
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
                    strokeWidth = (s * 0.08f).coerceAtLeast(2f)
                }
                c.drawLine(0f, 0f, s, 0f, stroke)
                c.drawLine(0f, 0f, 0f, s, stroke)
            }
            PatternKind.ZIGZAG -> {
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = c1
                    style = Paint.Style.STROKE
                    strokeWidth = (s * 0.14f).coerceAtLeast(3f)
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
