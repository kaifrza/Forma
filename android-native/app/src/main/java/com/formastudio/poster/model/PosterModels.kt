package com.formastudio.poster.model

import java.util.UUID

enum class PosterSizePreset(
    val label: String,
    val ratioLabel: String,
    val width: Int,
    val height: Int
) {
    CLASSIC_POSTER("Poster", "3:4", 1080, 1440),
    PORTRAIT_SOCIAL("Portrait", "4:5", 1080, 1350),
    SQUARE("Square", "1:1", 1080, 1080),
    STORY_REEL("Story", "9:16", 1080, 1920),
    CINEMA_WIDE("Banner", "16:9", 1920, 1080)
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
    RIGHT("Right")
}

enum class ShapeKind(val label: String) {
    RECTANGLE("Box"),
    ROUNDED_RECT("Card"),
    CIRCLE("Circle"),
    PILL("Pill"),
    TRIANGLE("Triangle"),
    DIAMOND("Diamond"),
    HEXAGON("Hexagon"),
    STAR_5("Star"),
    STARBURST_12("Burst"),
    ARROW_RIGHT("Arrow"),
    HEART("Heart"),
    BADGE_SEAL("Seal"),
    CORNER_FRAME("Frame"),
    DIVIDER_LINE("Line")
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
    IMAGE,
    TRANSPARENT
}

data class PosterBackground(
    val type: BackgroundType = BackgroundType.GRADIENT,
    val solidColor: Long = 0xFF12141C,
    val gradientStart: Long = 0xFF0F172A,
    val gradientMid: Long? = 0xFF1E293B,
    val gradientEnd: Long = 0xFF090B10,
    val gradientAngle: Float = 135f,
    val imageResName: String? = null,
    val customImageUri: String? = null,
    val scrimColor: Long = 0xFF080A0F,
    val scrimOpacity: Float = 0.35f,
    val grainAmount: Float = 0.14f,
    val vignetteAmount: Float = 0.25f
)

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

    fun copyTransform(
        x: Float = this.x,
        y: Float = this.y,
        width: Float = this.width,
        height: Float = this.height,
        rotation: Float = this.rotation,
        opacity: Float = this.opacity,
        visible: Boolean = this.visible,
        locked: Boolean = this.locked,
        name: String = this.name
    ): PosterLayer

    fun duplicate(offset: Float = 36f): PosterLayer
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
    val text: String = "FORMA STUDIO",
    val fontStyle: FontStylePreset = FontStylePreset.DISPLAY_BOLD,
    val fontSize: Float = 96f,
    val textColor: Long = 0xFFF8FAFC,
    val textGradientEnd: Long? = null,
    val alignment: TextAlignOption = TextAlignOption.LEFT,
    val letterSpacing: Float = 0.02f,
    val lineHeightMultiplier: Float = 1.08f,
    val uppercase: Boolean = false,
    val shadowEnabled: Boolean = false,
    val shadowColor: Long = 0xAA000000,
    val shadowBlur: Float = 18f,
    val strokeWidth: Float = 0f,
    val strokeColor: Long = 0xFF000000,
    val badgeBgColor: Long? = null,
    val badgeCornerRadius: Float = 18f,
    val badgePadding: Float = 20f
) : PosterLayer {
    override fun copyTransform(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        rotation: Float,
        opacity: Float,
        visible: Boolean,
        locked: Boolean,
        name: String
    ): TextLayer = copy(
        x = x,
        y = y,
        width = width,
        height = height,
        rotation = rotation,
        opacity = opacity,
        visible = visible,
        locked = locked,
        name = name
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
    val shapeKind: ShapeKind = ShapeKind.ROUNDED_RECT,
    val fillColor: Long = 0xFF2563EB,
    val fillEnabled: Boolean = true,
    val strokeColor: Long = 0xFFFFFFFF,
    val strokeWidth: Float = 0f,
    val cornerRadius: Float = 28f,
    val shadowEnabled: Boolean = false,
    val shadowColor: Long = 0x88000000,
    val shadowBlur: Float = 22f
) : PosterLayer {
    override fun copyTransform(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        rotation: Float,
        opacity: Float,
        visible: Boolean,
        locked: Boolean,
        name: String
    ): ShapeLayer = copy(
        x = x,
        y = y,
        width = width,
        height = height,
        rotation = rotation,
        opacity = opacity,
        visible = visible,
        locked = locked,
        name = name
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
    val imageResName: String? = null,
    val customImageUri: String? = null,
    val cornerRadius: Float = 0f,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val borderWidth: Float = 0f,
    val borderColor: Long = 0xFFFFFFFF
) : PosterLayer {
    override fun copyTransform(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        rotation: Float,
        opacity: Float,
        visible: Boolean,
        locked: Boolean,
        name: String
    ): ImageLayer = copy(
        x = x,
        y = y,
        width = width,
        height = height,
        rotation = rotation,
        opacity = opacity,
        visible = visible,
        locked = locked,
        name = name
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
    val assetPath: String? = null,
    val customSvgContent: String? = null,
    val tintColor: Long? = null,
    val gradientEndColor: Long? = null,
    val shadowEnabled: Boolean = false,
    val shadowColor: Long = 0xAA000000,
    val shadowBlur: Float = 18f,
    val flipH: Boolean = false,
    val flipV: Boolean = false
) : PosterLayer {
    override fun copyTransform(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        rotation: Float,
        opacity: Float,
        visible: Boolean,
        locked: Boolean,
        name: String
    ): SvgLayer = copy(
        x = x,
        y = y,
        width = width,
        height = height,
        rotation = rotation,
        opacity = opacity,
        visible = visible,
        locked = locked,
        name = name
    )

    override fun duplicate(offset: Float): SvgLayer = copy(
        id = "svg_${UUID.randomUUID().toString().take(8)}",
        name = "$name Copy",
        x = x + offset,
        y = y + offset,
        locked = false
    )
}

data class PosterDocument(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Midnight Jazz",
    val width: Int = 1080,
    val height: Int = 1440,
    val background: PosterBackground = PosterBackground(),
    val layers: List<PosterLayer> = emptyList()
)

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
    val angle: Float = 135f
)

data class SnapGuides(
    val verticalX: Float? = null,
    val horizontalY: Float? = null
)

enum class ExportFormat(val label: String, val ext: String, val mimeType: String) {
    PNG("PNG (Lossless)", "png", "image/png"),
    JPEG("JPG (Compact)", "jpg", "image/jpeg"),
    WEBP("WebP (Modern)", "webp", "image/webp")
}

data class ExportOptions(
    val format: ExportFormat = ExportFormat.PNG,
    val scale: Int = 2,
    val useCustomResolution: Boolean = false,
    val customWidth: Int = 2160,
    val customHeight: Int = 2880,
    val lockAspectRatio: Boolean = true,
    val quality: Int = 95,
    val includeCropMarks: Boolean = false
) {
    fun resolvedWidth(doc: PosterDocument): Int =
        if (useCustomResolution) customWidth.coerceIn(100, 6000) else doc.width * scale.coerceIn(1, 3)

    fun resolvedHeight(doc: PosterDocument): Int =
        if (useCustomResolution) customHeight.coerceIn(100, 6000) else doc.height * scale.coerceIn(1, 3)
}
