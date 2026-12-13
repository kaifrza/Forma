package com.formastudio.poster.model

import java.util.UUID

enum class PosterSizePreset(
    val label: String,
    val ratioLabel: String,
    val width: Int,
    val height: Int
) {
    SQUARE("Square", "1:1", 1080, 1080),
    PORTRAIT_SOCIAL("Portrait", "4:5", 1080, 1350),
    STORY_REEL("Story", "9:16", 1080, 1920),
    CINEMA_WIDE("Landscape", "16:9", 1920, 1080),
    BANNER_WIDE("Banner", "3:1", 1800, 600),
    A4_PRINT("A4 Print", "A4", 1240, 1754),
    WALLPAPER("Wallpaper", "9:19.5", 1080, 2340),
    YOUTUBE_THUMB("YouTube", "16:9", 1280, 720),
    CLASSIC_POSTER("Poster", "3:4", 1800, 2400)
}

enum class FontStylePreset(val displayName: String) {
    DISPLAY_BOLD("Display Bold"),
    EDITORIAL_SERIF("Editorial Serif"),
    GEOMETRIC_SANS("Geometric Sans"),
    CONDENSED_IMPACT("Condensed Impact"),
    TECH_MONO("Mono Technical"),
    SERIF_ITALIC("Serif Italic"),
    MINIMAL_LIGHT("Minimal Light"),
    HEAVY_BLACK("Heavy Black")
}

enum class TextAlignOption(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right"),
    JUSTIFY("Justify")
}

enum class ShapeKind(val label: String) {
    RECTANGLE("Box"),
    ROUNDED_RECT("Card"),
    CIRCLE("Ellipse"),
    PILL("Pill"),
    TRIANGLE("Triangle"),
    DIAMOND("Diamond"),
    HEXAGON("Hexagon"),
    STAR_5("Star"),
    STARBURST_12("Burst"),
    HEART("Heart"),
    ARROW_RIGHT("Arrow"),
    BUBBLE("Bubble"),
    CROSS("Cross"),
    BADGE_SEAL("Seal"),
    CORNER_FRAME("Frame"),
    DIVIDER_LINE("Line"),
    MIHRAB_ARCH("Arch"),
    CRESCENT("Crescent"),
    RIBBON_BANNER("Ribbon"),
    SHIELD("Shield"),
    OCTAGON_STAR("8-Star"),
    CUSTOM_PATH("Custom")
}

enum class PhotoFilterPreset(
    val label: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float
) {
    ORIGINAL("Original", 0f, 1f, 1f, 0f),
    NOIR_BW("Noir B&W", -0.04f, 1.28f, 0f, 0f),
    WARM_FILM("Warm Film", 0.04f, 1.1f, 1.12f, 0.24f),
    COOL_EDITORIAL("Cool Tone", 0f, 1.12f, 0.88f, -0.22f),
    HIGH_CONTRAST("Punchy", 0.02f, 1.35f, 1.25f, 0.05f),
    VINTAGE_FADE("Vintage", 0.07f, 0.86f, 0.72f, 0.28f)
}

enum class BackgroundType {
    SOLID,
    GRADIENT,
    PATTERN,
    IMAGE,
    TRANSPARENT
}

enum class GradientType(val label: String) {
    LINEAR("Linear"),
    RADIAL("Radial"),
    CONIC("Conic")
}

data class GradientStop(
    val color: Long,
    val position: Float
)

enum class PatternKind(val label: String) {
    DOTS("Dots"),
    STRIPES("Stripes"),
    H_STRIPES("H-Stripes"),
    DIAGONAL("Diagonal"),
    CHECKER("Checker"),
    GRID("Grid"),
    DOT_GRID("Dot Grid"),
    ZIGZAG("Zigzag"),
    CROSSHATCH("Crosshatch"),
    DIAMONDS("Diamonds"),
    HEXAGONS("Hexagons"),
    ISLAMIC_STAR("Islamic Star"),
    ARABESQUE("Arabesque"),
    WAVES("Waves"),
    BRICKS("Bricks"),
    TRIANGLES("Triangles"),
    CONCENTRIC("Rings"),
    PLUS_GRID("Plus"),
    CONFETTI("Confetti"),
    SUNBURST_TILE("Starburst")
}

enum class JaaliFadeMode(val label: String) {
    FULL("Full"),
    CENTER_FADE("Halo"),
    EDGE_FADE("Center"),
    TOP_FADE("Top Fade"),
    BOTTOM_FADE("Bottom Fade")
}

enum class PhotoFitMode(val label: String) {
    COVER("Cover"),
    CONTAIN("Contain")
}

enum class FillMode(val label: String) {
    SOLID("Solid"),
    GRADIENT("Gradient"),
    TEXTURE("Texture"),
    PATTERN("Pattern")
}

data class FillSpec(
    val mode: FillMode = FillMode.SOLID,
    val solidColor: Long = 0xFFFFFFFF,
    val gradientType: GradientType = GradientType.LINEAR,
    val gradientAngle: Float = 135f,
    val gradientStops: List<GradientStop> = listOf(
        GradientStop(0xFFFDE047, 0f),
        GradientStop(0xFFEA580C, 1f)
    ),
    val textureUri: String? = null,
    val textureResName: String? = null,
    val textureScale: Float = 1f,
    val patternKind: PatternKind = PatternKind.DOTS,
    val patternColor1: Long = 0xFF2563EB,
    val patternColor2: Long = 0xFFFFFFFF,
    val patternScale: Float = 1f
)

enum class LayerBlendMode(val label: String) {
    NORMAL("Normal"),
    MULTIPLY("Multiply"),
    SCREEN("Screen"),
    OVERLAY("Overlay"),
    DARKEN("Darken"),
    LIGHTEN("Lighten"),
    COLOR_DODGE("Color Dodge"),
    COLOR_BURN("Color Burn"),
    HARD_LIGHT("Hard Light"),
    SOFT_LIGHT("Soft Light"),
    DIFFERENCE("Difference"),
    EXCLUSION("Exclusion"),
    HUE("Hue"),
    SATURATION("Saturation"),
    COLOR("Color"),
    LUMINOSITY("Luminosity")
}

data class TextBorder(
    val color: Long = 0xFF000000,
    val width: Float = 6f
)

enum class ExtrudeColorMode(val label: String) {
    AUTO_SHADED("Auto"),
    SOLID("Solid"),
    GRADIENT("Gradient")
}

enum class BlurKind(val label: String) {
    NONE("Off"),
    GAUSSIAN("Gaussian"),
    MOTION("Motion"),
    RADIAL_ZOOM("Zoom"),
    RADIAL_SPIN("Spin")
}

enum class OutlineDashStyle(val label: String) {
    SOLID("Solid"),
    DASHED("Dashed"),
    LONG("Long"),
    DOTTED("Dotted"),
    DASH_DOT("Dash-Dot"),
    SQUARES("Squares")
}

data class ShapeOutline(
    val color: Long = 0xFFFFFFFF,
    val width: Float = 6f,
    val style: OutlineDashStyle = OutlineDashStyle.SOLID,
    val gap: Float = 1.5f
)

enum class ImageOutlineMode(val label: String) {
    AUTO("Auto"),
    PHOTO_SHAPE("Photo Shape"),
    BOX("Box")
}

data class ColorRemovalRule(
    val id: String = UUID.randomUUID().toString().take(8),
    val color: Long,
    val tolerance: Float = 28f,
    val softness: Float = 14f
)

data class ImageRepeatFrame(
    val enabled: Boolean = false,
    val thickness: Float = 90f,
    val gap: Float = 0f,
    val edgeDistance: Float = 0f,
    val flipInside: Boolean = false,
    val cornerRadius: Float = 0f,
    val roundTL: Boolean = true,
    val roundTR: Boolean = true,
    val roundBR: Boolean = true,
    val roundBL: Boolean = true
)

data class CustomPoint(
    val x: Float,
    val y: Float
)

data class SavedCustomShape(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String = "My Shape",
    val points: List<CustomPoint> = emptyList(),
    val smooth: Boolean = false,
    val closed: Boolean = true
)

data class PaintStroke(
    val points: List<CustomPoint> = emptyList(),
    val color: Long = 0xFFFFFFFF,
    val size: Float = 18f,
    val opacity: Float = 1f,
    val isEraser: Boolean = false
)

enum class BooleanOpKind(val label: String) {
    UNION("Union"),
    CUT("Cut"),
    INTERSECT("Intersect"),
    EXCLUDE("Exclude"),
    PHOTO_IN_SHAPE("Photo in Shape"),
    MERGE("Merge")
}

data class PageFx(
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val hue: Float = 0f,
    val vignetteColor: Long = 0xFF000000,
    val applyToEverything: Boolean = false
) {
    fun isNeutral(): Boolean =
        kotlin.math.abs(brightness) < 0.005f &&
            kotlin.math.abs(contrast - 1f) < 0.005f &&
            kotlin.math.abs(saturation - 1f) < 0.005f &&
            kotlin.math.abs(hue) < 0.5f
}

data class PosterBackground(
    val type: BackgroundType = BackgroundType.GRADIENT,
    val solidColor: Long = 0xFF12141C,
    val gradientStart: Long = 0xFF0F172A,
    val gradientMid: Long? = 0xFF1E293B,
    val gradientEnd: Long = 0xFF090B10,
    val gradientAngle: Float = 135f,
    val gradientType: GradientType = GradientType.LINEAR,
    val gradientStops: List<GradientStop> = emptyList(),
    val patternKind: PatternKind = PatternKind.DOTS,
    val patternColor1: Long = 0xFF1E293B,
    val patternColor2: Long = 0xFF0F172A,
    val patternScale: Float = 1f,
    val imageResName: String? = null,
    val customImageUri: String? = null,
    val photoFitMode: PhotoFitMode = PhotoFitMode.COVER,
    val scrimColor: Long = 0xFF080A0F,
    val scrimOpacity: Float = 0.35f,
    val grainAmount: Float = 0.14f,
    val vignetteAmount: Float = 0.25f,
    val jaaliEnabled: Boolean = false,
    val jaaliKind: PatternKind = PatternKind.ISLAMIC_STAR,
    val jaaliColor: Long = 0xFFD4AF37,
    val jaaliOpacity: Float = 0.24f,
    val jaaliScale: Float = 1.35f,
    val jaaliFadeMode: JaaliFadeMode = JaaliFadeMode.FULL,
    val jaaliBlendMode: LayerBlendMode = LayerBlendMode.NORMAL
) {
    fun resolvedGradientStops(): List<GradientStop> {
        if (gradientStops.size >= 2) {
            return gradientStops.sortedBy { it.position }
        }
        return if (gradientMid != null) {
            listOf(
                GradientStop(gradientStart, 0f),
                GradientStop(gradientMid, 0.5f),
                GradientStop(gradientEnd, 1f)
            )
        } else {
            listOf(
                GradientStop(gradientStart, 0f),
                GradientStop(gradientEnd, 1f)
            )
        }
    }
}

sealed interface PosterLayer {
    val id: String
    val name: String
    val x: Float
    val y: Float
    val width: Float
    val height: Float
    val rotation: Float
    val opacity: Float
    val visible: Boolean
    val locked: Boolean
    val blendMode: LayerBlendMode
    val blendInLayerId: String?
    val flipH: Boolean
    val flipV: Boolean
    val rotX: Float
    val rotY: Float

    fun copyTransform(
        x: Float = this.x,
        y: Float = this.y,
        width: Float = this.width,
        height: Float = this.height,
        rotation: Float = this.rotation,
        opacity: Float = this.opacity,
        visible: Boolean = this.visible,
        locked: Boolean = this.locked,
        name: String = this.name,
        blendMode: LayerBlendMode = this.blendMode,
        blendInLayerId: String? = this.blendInLayerId,
        flipH: Boolean = this.flipH,
        flipV: Boolean = this.flipV,
        rotX: Float = this.rotX,
        rotY: Float = this.rotY
    ): PosterLayer

    fun duplicate(offset: Float = 30f): PosterLayer
}

data class TextLayer(
    override val id: String = "txt_${UUID.randomUUID().toString().take(8)}",
    override val name: String = "Headline",
    override val x: Float,
    override val y: Float,
    override val width: Float,
    override val height: Float,
    override val rotation: Float = 0f,
    override val opacity: Float = 1f,
    override val visible: Boolean = true,
    override val locked: Boolean = false,
    override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
    override val blendInLayerId: String? = null,
    override val flipH: Boolean = false,
    override val flipV: Boolean = false,
    override val rotX: Float = 0f,
    override val rotY: Float = 0f,
    val text: String = "FORMA STUDIO",
    val fontStyle: FontStylePreset = FontStylePreset.DISPLAY_BOLD,
    val customFontName: String? = null,
    val fontSize: Float = 96f,
    val textColor: Long = 0xFFF8FAFC,
    val textGradientEnd: Long? = null,
    val fillSpec: FillSpec? = null,
    val alignment: TextAlignOption = TextAlignOption.LEFT,
    val letterSpacing: Float = 0.02f,
    val lineHeightMultiplier: Float = 1.08f,
    val uppercase: Boolean = false,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val isRtl: Boolean = false,
    val wrapWidth: Float = 0f,
    val curveAmount: Float = 0f,
    val shadowEnabled: Boolean = false,
    val shadowColor: Long = 0xAA000000,
    val shadowOpacity: Float = 0.7f,
    val shadowOffsetX: Float = 0f,
    val shadowOffsetY: Float = 8f,
    val shadowBlur: Float = 18f,
    val innerShadowEnabled: Boolean = false,
    val innerShadowColor: Long = 0xFF000000,
    val innerShadowOpacity: Float = 0.65f,
    val innerShadowOffsetX: Float = 4f,
    val innerShadowOffsetY: Float = 6f,
    val innerShadowBlur: Float = 10f,
    val strokeWidth: Float = 0f,
    val strokeColor: Long = 0xFF000000,
    val borders: List<TextBorder> = emptyList(),
    val badgeBgColor: Long? = null,
    val boxEnabled: Boolean = false,
    val boxFill: FillSpec = FillSpec(mode = FillMode.SOLID, solidColor = 0xFF2563EB),
    val boxOpacity: Float = 1f,
    val badgeCornerRadius: Float = 18f,
    val badgePadding: Float = 20f,
    val extrudeEnabled: Boolean = false,
    val extrudeDepth: Int = 18,
    val extrudeAngle: Float = 135f,
    val extrudeColorMode: ExtrudeColorMode = ExtrudeColorMode.AUTO_SHADED,
    val extrudeColor1: Long = 0xFF1E293B,
    val extrudeColor2: Long = 0xFF0F172A,
    val extrudeDarken: Float = 45f,
    val embossEnabled: Boolean = false,
    val embossIntensity: Float = 0.65f,
    val embossBevel: Float = 5f,
    val embossHardness: Float = 0.55f,
    val embossLightAngle: Float = 315f,
    val embossIncludeOutline: Boolean = false,
    val reflectionEnabled: Boolean = false,
    val reflectionGap: Float = 8f,
    val reflectionLength: Float = 0.55f,
    val reflectionStrength: Float = 0.45f,
    val fadeEnabled: Boolean = false,
    val fadeFrom: Float = 0.45f,
    val fadeTo: Float = 1.0f,
    val repeatFrame: ImageRepeatFrame = ImageRepeatFrame()
) : PosterLayer {
    fun resolvedFill(): FillSpec {
        fillSpec?.let { return it }
        val gradEnd = textGradientEnd
        return if (gradEnd != null) {
            FillSpec(
                mode = FillMode.GRADIENT,
                solidColor = textColor,
                gradientType = GradientType.LINEAR,
                gradientAngle = 135f,
                gradientStops = listOf(GradientStop(textColor, 0f), GradientStop(gradEnd, 1f))
            )
        } else {
            FillSpec(mode = FillMode.SOLID, solidColor = textColor)
        }
    }

    fun resolvedBorders(): List<TextBorder> {
        if (borders.isNotEmpty()) return borders.filter { it.width > 0.25f }
        if (strokeWidth > 0.25f) return listOf(TextBorder(color = strokeColor, width = strokeWidth))
        return emptyList()
    }

    fun isBoxActive(): Boolean = boxEnabled || badgeBgColor != null

    fun resolvedBoxFill(): FillSpec {
        if (boxEnabled) return boxFill
        val legacy = badgeBgColor
        return if (legacy != null) FillSpec(mode = FillMode.SOLID, solidColor = legacy) else boxFill
    }

    override fun copyTransform(
        x: Float, y: Float, width: Float, height: Float, rotation: Float,
        opacity: Float, visible: Boolean, locked: Boolean, name: String,
        blendMode: LayerBlendMode, blendInLayerId: String?,
        flipH: Boolean, flipV: Boolean, rotX: Float, rotY: Float
    ): TextLayer = copy(
        x = x, y = y, width = width, height = height, rotation = rotation,
        opacity = opacity, visible = visible, locked = locked, name = name,
        blendMode = blendMode, blendInLayerId = blendInLayerId,
        flipH = flipH, flipV = flipV, rotX = rotX, rotY = rotY
    )

    override fun duplicate(offset: Float): TextLayer = copy(
        id = "txt_${UUID.randomUUID().toString().take(8)}",
        name = "$name Copy",
        x = x + offset,
        y = y + offset,
        locked = false
    )
}

data class ShapeLayer(
    override val id: String = "shp_${UUID.randomUUID().toString().take(8)}",
    override val name: String = "Shape",
    override val x: Float,
    override val y: Float,
    override val width: Float,
    override val height: Float,
    override val rotation: Float = 0f,
    override val opacity: Float = 1f,
    override val visible: Boolean = true,
    override val locked: Boolean = false,
    override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
    override val blendInLayerId: String? = null,
    override val flipH: Boolean = false,
    override val flipV: Boolean = false,
    override val rotX: Float = 0f,
    override val rotY: Float = 0f,
    val shapeKind: ShapeKind = ShapeKind.ROUNDED_RECT,
    val fillColor: Long = 0xFF2563EB,
    val fillEnabled: Boolean = true,
    val fillSpec: FillSpec? = null,
    val strokeColor: Long = 0xFFFFFFFF,
    val strokeWidth: Float = 0f,
    val outlines: List<ShapeOutline> = emptyList(),
    val cornerRadius: Float = 28f,
    val cornerTL: Float? = null,
    val cornerTR: Float? = null,
    val cornerBR: Float? = null,
    val cornerBL: Float? = null,
    val starPoints: Int = 5,
    val starInnerRatio: Float = 0.45f,
    val shadowEnabled: Boolean = false,
    val shadowColor: Long = 0x88000000,
    val shadowBlur: Float = 22f,
    val blurKind: BlurKind = BlurKind.NONE,
    val blurAmount: Float = 0f,
    val blurAngle: Float = 0f,
    val colorRemovals: List<ColorRemovalRule> = emptyList(),
    val customPoints: List<CustomPoint> = emptyList(),
    val customSmooth: Boolean = false,
    val customClosed: Boolean = true
) : PosterLayer {
    fun resolvedFill(): FillSpec = fillSpec ?: FillSpec(mode = FillMode.SOLID, solidColor = fillColor)

    fun resolvedOutlines(): List<ShapeOutline> {
        if (outlines.isNotEmpty()) return outlines.filter { it.width > 0.25f }
        if (strokeWidth > 0.25f) return listOf(ShapeOutline(color = strokeColor, width = strokeWidth))
        return emptyList()
    }

    override fun copyTransform(
        x: Float, y: Float, width: Float, height: Float, rotation: Float,
        opacity: Float, visible: Boolean, locked: Boolean, name: String,
        blendMode: LayerBlendMode, blendInLayerId: String?,
        flipH: Boolean, flipV: Boolean, rotX: Float, rotY: Float
    ): ShapeLayer = copy(
        x = x, y = y, width = width, height = height, rotation = rotation,
        opacity = opacity, visible = visible, locked = locked, name = name,
        blendMode = blendMode, blendInLayerId = blendInLayerId,
        flipH = flipH, flipV = flipV, rotX = rotX, rotY = rotY
    )

    override fun duplicate(offset: Float): ShapeLayer = copy(
        id = "shp_${UUID.randomUUID().toString().take(8)}",
        name = "$name Copy",
        x = x + offset,
        y = y + offset,
        locked = false
    )
}

data class ImageLayer(
    override val id: String = "img_${UUID.randomUUID().toString().take(8)}",
    override val name: String = "Photo",
    override val x: Float,
    override val y: Float,
    override val width: Float,
    override val height: Float,
    override val rotation: Float = 0f,
    override val opacity: Float = 1f,
    override val visible: Boolean = true,
    override val locked: Boolean = false,
    override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
    override val blendInLayerId: String? = null,
    override val flipH: Boolean = false,
    override val flipV: Boolean = false,
    override val rotX: Float = 0f,
    override val rotY: Float = 0f,
    val imageResName: String? = null,
    val customImageUri: String? = null,
    val originalImageUri: String? = null,
    val cornerRadius: Float = 0f,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 0f,
    val cropBottom: Float = 0f,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val hue: Float = 0f,
    val grayscale: Float = 0f,
    val sepia: Float = 0f,
    val tintColor: Long? = null,
    val tintStrength: Float = 0f,
    val blurKind: BlurKind = BlurKind.NONE,
    val blurAmount: Float = 0f,
    val blurAngle: Float = 0f,
    val borderWidth: Float = 0f,
    val borderColor: Long = 0xFFFFFFFF,
    val outlines: List<ShapeOutline> = emptyList(),
    val outlineMode: ImageOutlineMode = ImageOutlineMode.AUTO,
    val repeatFrame: ImageRepeatFrame = ImageRepeatFrame(),
    val colorRemovals: List<ColorRemovalRule> = emptyList(),
    val shadowEnabled: Boolean = false,
    val shadowColor: Long = 0xAA000000,
    val shadowOpacity: Float = 0.65f,
    val shadowOffsetX: Float = 0f,
    val shadowOffsetY: Float = 10f,
    val shadowBlur: Float = 20f,
    val mergedChildren: List<PosterLayer> = emptyList()
) : PosterLayer {
    fun resolvedOutlines(): List<ShapeOutline> {
        if (outlines.isNotEmpty()) return outlines.filter { it.width > 0.25f }
        if (borderWidth > 0.25f) return listOf(ShapeOutline(color = borderColor, width = borderWidth))
        return emptyList()
    }

    override fun copyTransform(
        x: Float, y: Float, width: Float, height: Float, rotation: Float,
        opacity: Float, visible: Boolean, locked: Boolean, name: String,
        blendMode: LayerBlendMode, blendInLayerId: String?,
        flipH: Boolean, flipV: Boolean, rotX: Float, rotY: Float
    ): ImageLayer = copy(
        x = x, y = y, width = width, height = height, rotation = rotation,
        opacity = opacity, visible = visible, locked = locked, name = name,
        blendMode = blendMode, blendInLayerId = blendInLayerId,
        flipH = flipH, flipV = flipV, rotX = rotX, rotY = rotY
    )

    override fun duplicate(offset: Float): ImageLayer = copy(
        id = "img_${UUID.randomUUID().toString().take(8)}",
        name = "$name Copy",
        x = x + offset,
        y = y + offset,
        locked = false
    )
}

data class SvgLayer(
    override val id: String = "svg_${UUID.randomUUID().toString().take(8)}",
    override val name: String = "Vector SVG",
    override val x: Float,
    override val y: Float,
    override val width: Float,
    override val height: Float,
    override val rotation: Float = 0f,
    override val opacity: Float = 1f,
    override val visible: Boolean = true,
    override val locked: Boolean = false,
    override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
    override val blendInLayerId: String? = null,
    override val flipH: Boolean = false,
    override val flipV: Boolean = false,
    override val rotX: Float = 0f,
    override val rotY: Float = 0f,
    val assetPath: String? = null,
    val customSvgContent: String? = null,
    val tintColor: Long? = null,
    val gradientEndColor: Long? = null,
    val shadowEnabled: Boolean = false,
    val shadowColor: Long = 0xAA000000,
    val shadowBlur: Float = 18f,
    val repeatFrame: ImageRepeatFrame = ImageRepeatFrame()
) : PosterLayer {
    override fun copyTransform(
        x: Float, y: Float, width: Float, height: Float, rotation: Float,
        opacity: Float, visible: Boolean, locked: Boolean, name: String,
        blendMode: LayerBlendMode, blendInLayerId: String?,
        flipH: Boolean, flipV: Boolean, rotX: Float, rotY: Float
    ): SvgLayer = copy(
        x = x, y = y, width = width, height = height, rotation = rotation,
        opacity = opacity, visible = visible, locked = locked, name = name,
        blendMode = blendMode, blendInLayerId = blendInLayerId,
        flipH = flipH, flipV = flipV, rotX = rotX, rotY = rotY
    )

    override fun duplicate(offset: Float): SvgLayer = copy(
        id = "svg_${UUID.randomUUID().toString().take(8)}",
        name = "$name Copy",
        x = x + offset,
        y = y + offset,
        locked = false
    )
}

data class GroupLayer(
    override val id: String = "grp_${UUID.randomUUID().toString().take(8)}",
    override val name: String = "Group",
    override val x: Float,
    override val y: Float,
    override val width: Float,
    override val height: Float,
    override val rotation: Float = 0f,
    override val opacity: Float = 1f,
    override val visible: Boolean = true,
    override val locked: Boolean = false,
    override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
    override val blendInLayerId: String? = null,
    override val flipH: Boolean = false,
    override val flipV: Boolean = false,
    override val rotX: Float = 0f,
    override val rotY: Float = 0f,
    val children: List<PosterLayer> = emptyList(),
    val outlines: List<ShapeOutline> = emptyList(),
    val outlineMode: ImageOutlineMode = ImageOutlineMode.AUTO,
    val shadowEnabled: Boolean = false,
    val shadowColor: Long = 0xAA000000,
    val shadowBlur: Float = 18f,
    val shadowOffsetX: Float = 0f,
    val shadowOffsetY: Float = 8f,
    val blurKind: BlurKind = BlurKind.NONE,
    val blurAmount: Float = 0f,
    val blurAngle: Float = 0f,
    val colorRemovals: List<ColorRemovalRule> = emptyList()
) : PosterLayer {
    override fun copyTransform(
        x: Float, y: Float, width: Float, height: Float, rotation: Float,
        opacity: Float, visible: Boolean, locked: Boolean, name: String,
        blendMode: LayerBlendMode, blendInLayerId: String?,
        flipH: Boolean, flipV: Boolean, rotX: Float, rotY: Float
    ): GroupLayer = copy(
        x = x, y = y, width = width, height = height, rotation = rotation,
        opacity = opacity, visible = visible, locked = locked, name = name,
        blendMode = blendMode, blendInLayerId = blendInLayerId,
        flipH = flipH, flipV = flipV, rotX = rotX, rotY = rotY
    )

    override fun duplicate(offset: Float): GroupLayer = copy(
        id = "grp_${UUID.randomUUID().toString().take(8)}",
        name = "$name Copy",
        x = x + offset,
        y = y + offset,
        locked = false,
        children = children.map { it.duplicate(0f) }
    )
}

data class PaintLayer(
    override val id: String = "pnt_${UUID.randomUUID().toString().take(8)}",
    override val name: String = "Paint Layer",
    override val x: Float = 0f,
    override val y: Float = 0f,
    override val width: Float,
    override val height: Float,
    override val rotation: Float = 0f,
    override val opacity: Float = 1f,
    override val visible: Boolean = true,
    override val locked: Boolean = false,
    override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
    override val blendInLayerId: String? = null,
    override val flipH: Boolean = false,
    override val flipV: Boolean = false,
    override val rotX: Float = 0f,
    override val rotY: Float = 0f,
    val strokes: List<PaintStroke> = emptyList()
) : PosterLayer {
    override fun copyTransform(
        x: Float, y: Float, width: Float, height: Float, rotation: Float,
        opacity: Float, visible: Boolean, locked: Boolean, name: String,
        blendMode: LayerBlendMode, blendInLayerId: String?,
        flipH: Boolean, flipV: Boolean, rotX: Float, rotY: Float
    ): PaintLayer = copy(
        x = x, y = y, width = width, height = height, rotation = rotation,
        opacity = opacity, visible = visible, locked = locked, name = name,
        blendMode = blendMode, blendInLayerId = blendInLayerId,
        flipH = flipH, flipV = flipV, rotX = rotX, rotY = rotY
    )

    override fun duplicate(offset: Float): PaintLayer = copy(
        id = "pnt_${UUID.randomUUID().toString().take(8)}",
        name = "$name Copy",
        x = x + offset,
        y = y + offset,
        locked = false
    )
}

data class PosterPage(
    val id: String = "pg_${UUID.randomUUID().toString().take(8)}",
    val name: String = "Page 1",
    val width: Int = 1080,
    val height: Int = 1440,
    val background: PosterBackground = PosterBackground(),
    val pageFx: PageFx = PageFx(),
    val layers: List<PosterLayer> = emptyList()
)

data class PosterDocument(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Midnight Jazz",
    val width: Int = 1080,
    val height: Int = 1440,
    val background: PosterBackground = PosterBackground(),
    val layers: List<PosterLayer> = emptyList(),
    val pageFx: PageFx = PageFx(),
    val pages: List<PosterPage> = emptyList(),
    val activePageIndex: Int = 0
) {
    fun resolvedPages(): List<PosterPage> {
        if (pages.isEmpty()) {
            return listOf(
                PosterPage(
                    id = "pg_main",
                    name = "Page 1",
                    width = width,
                    height = height,
                    background = background,
                    pageFx = pageFx,
                    layers = layers
                )
            )
        }
        val idx = activePageIndex.coerceIn(0, pages.lastIndex)
        return pages.mapIndexed { i, p ->
            if (i == idx) p.copy(width = width, height = height, background = background, pageFx = pageFx, layers = layers)
            else p
        }
    }
}

data class TemplateSpec(
    val id: String,
    val title: String,
    val category: String,
    val previewResName: String?,
    val accentColor: Long,
    val builder: () -> PosterDocument
)

data class StockPhotoItem(
    val resName: String,
    val title: String,
    val tag: String
)

data class GradientPreset(
    val name: String,
    val start: Long,
    val mid: Long?,
    val end: Long,
    val angle: Float = 135f,
    val type: GradientType = GradientType.LINEAR
)

data class PatternPreset(
    val name: String,
    val kind: PatternKind,
    val color1: Long,
    val color2: Long,
    val scale: Float = 1f
)

data class JaaliPreset(
    val name: String,
    val kind: PatternKind,
    val color: Long,
    val opacity: Float = 0.24f,
    val scale: Float = 1.35f,
    val fadeMode: JaaliFadeMode = JaaliFadeMode.FULL,
    val blendMode: LayerBlendMode = LayerBlendMode.NORMAL
)

data class TextStylePreset(
    val name: String,
    val previewColor: Long,
    val previewAccent: Long,
    val fillSpec: FillSpec,
    val borders: List<TextBorder> = emptyList(),
    val shadowEnabled: Boolean = false,
    val shadowColor: Long = 0xCC000000,
    val shadowOpacity: Float = 0.72f,
    val shadowOffsetX: Float = 0f,
    val shadowOffsetY: Float = 10f,
    val shadowBlur: Float = 20f,
    val extrudeEnabled: Boolean = false,
    val extrudeDepth: Int = 14,
    val extrudeAngle: Float = 135f,
    val extrudeColorMode: ExtrudeColorMode = ExtrudeColorMode.AUTO_SHADED,
    val extrudeColor1: Long = 0xFF1E293B,
    val extrudeColor2: Long = 0xFF0F172A,
    val embossEnabled: Boolean = false,
    val embossIntensity: Float = 0.65f,
    val boxEnabled: Boolean = false,
    val boxFill: FillSpec = FillSpec(mode = FillMode.SOLID, solidColor = 0xFF111827),
    val badgeCornerRadius: Float = 20f,
    val badgePadding: Float = 22f
)

data class QuickTextSnippet(
    val label: String,
    val text: String,
    val isRtl: Boolean = false,
    val fontAssetId: String? = null,
    val fontSize: Float = 84f,
    val color: Long = 0xFFF6E27A
)

data class SnapGuides(
    val verticalX: Float? = null,
    val horizontalY: Float? = null
)

enum class ExportFormat(val label: String, val ext: String, val mimeType: String) {
    PNG("PNG (Lossless)", "png", "image/png"),
    JPEG("JPG (Compact)", "jpg", "image/jpeg"),
    WEBP("WebP (Modern)", "webp", "image/webp"),
    PDF("PDF (Print)", "pdf", "application/pdf")
}

data class ExportOptions(
    val format: ExportFormat = ExportFormat.PNG,
    val scale: Int = 2,
    val useCustomResolution: Boolean = false,
    val customWidth: Int = 2160,
    val customHeight: Int = 2880,
    val lockAspectRatio: Boolean = true,
    val quality: Int = 95,
    val includeCropMarks: Boolean = false,
    val customFileName: String = ""
) {
    fun resolvedWidth(doc: PosterDocument): Int =
        if (useCustomResolution) customWidth.coerceIn(64, 8000) else (doc.width * scale.coerceIn(1, 5)).coerceIn(64, 8000)

    fun resolvedHeight(doc: PosterDocument): Int =
        if (useCustomResolution) customHeight.coerceIn(64, 8000) else (doc.height * scale.coerceIn(1, 5)).coerceIn(64, 8000)
}
