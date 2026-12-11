package com.formastudio.poster.data

import com.formastudio.poster.model.*

object PosterTemplates {

    val studioSwatches: List<Long> = listOf(
        0xFFFFFFFF, 0xFFF5F1E8, 0xFFE2E8F0, 0xFF94A3B8,
        0xFF0D0E12, 0xFF181B24, 0xFF2563EB, 0xFF38BDF8,
        0xFFE11D48, 0xFFEA580C, 0xFFF59E0B, 0xFFEAB308,
        0xFF10B981, 0xFF14B8A6, 0xFF7C3AED, 0xFFD946EF
    )

    val gradientPresets: List<GradientPreset> = listOf(
        GradientPreset("Obsidian", 0xFF0D0E12, 0xFF1A1F2E, 0xFF090A0E, 140f),
        GradientPreset("Cobalt Night", 0xFF0B132B, 0xFF1D4ED8, 0xFF0F172A, 135f),
        GradientPreset("Sunset Flame", 0xFF1E1B4B, 0xFFBE123C, 0xFFF59E0B, 145f),
        GradientPreset("Warm Paper", 0xFFF7F3EA, 0xFFEBE2D0, 0xFFD9CEB8, 160f),
        GradientPreset("Emerald Dusk", 0xFF062C2B, 0xFF0F766E, 0xFF091A1A, 130f),
        GradientPreset("Royal Velvet", 0xFF1E1038, 0xFF6D28D9, 0xFF0F172A, 140f),
        GradientPreset("Copper Noir", 0xFF1C1412, 0xFF9A3412, 0xFF140D0B, 135f),
        GradientPreset("Swiss Slate", 0xFF111827, 0xFF374151, 0xFF030712, 180f),
        GradientPreset("Cyber Mint", 0xFF091A2B, 0xFF0EA5E9, 0xFF10B981, 125f),
        GradientPreset("Rose Editorial", 0xFF2B111C, 0xFF9D174D, 0xFF170B12, 150f)
    )

    val stockPhotos: List<StockPhotoItem> = listOf(
        StockPhotoItem("poster_jazz", "Midnight Brass", "Music"),
        StockPhotoItem("poster_perfume", "Maison Noir", "Luxury"),
        StockPhotoItem("poster_architecture", "Concrete Light", "Architecture"),
        StockPhotoItem("poster_sneaker", "Street Runner", "Streetwear"),
        StockPhotoItem("poster_coffee", "Roastery Pour", "Artisan"),
        StockPhotoItem("poster_bauhaus", "Bauhaus Study", "Abstract")
    )

    val templates: List<TemplateSpec> = listOf(
        TemplateSpec(
            id = "midnight_jazz",
            title = "Midnight Jazz",
            category = "Music",
            previewResName = "poster_jazz",
            accentColor = 0xFFF59E0B,
            builder = ::buildMidnightJazz
        ),
        TemplateSpec(
            id = "maison_noir",
            title = "Maison Noir",
            category = "Luxury",
            previewResName = "poster_perfume",
            accentColor = 0xFFD6B588,
            builder = ::buildMaisonNoir
        ),
        TemplateSpec(
            id = "brutalist_exhibit",
            title = "Concrete Form",
            category = "Gallery",
            previewResName = "poster_architecture",
            accentColor = 0xFFE2E8F0,
            builder = ::buildBrutalistExhibit
        ),
        TemplateSpec(
            id = "kicks_drop",
            title = "Kicks Drop 09",
            category = "Streetwear",
            previewResName = "poster_sneaker",
            accentColor = 0xFFEA580C,
            builder = ::buildKicksDrop
        ),
        TemplateSpec(
            id = "coffee_roastery",
            title = "Single Origin",
            category = "Cafe",
            previewResName = "poster_coffee",
            accentColor = 0xFFD97706,
            builder = ::buildCoffeeRoastery
        ),
        TemplateSpec(
            id = "bauhaus_modern",
            title = "Bauhaus 2026",
            category = "Editorial",
            previewResName = "poster_bauhaus",
            accentColor = 0xFFE11D48,
            builder = ::buildBauhausModern
        ),
        TemplateSpec(
            id = "swiss_design_fest",
            title = "Swiss Grid Fest",
            category = "Minimal",
            previewResName = null,
            accentColor = 0xFF2563EB,
            builder = ::buildSwissGridFest
        )
    )

    fun defaultDocument(): PosterDocument = buildMidnightJazz()

    private fun buildMidnightJazz(): PosterDocument = PosterDocument(
        id = "tpl_midnight_jazz",
        title = "Midnight Jazz",
        width = 1080,
        height = 1440,
        background = PosterBackground(
            type = BackgroundType.IMAGE,
            imageResName = "poster_jazz",
            scrimColor = 0xFF0A0908,
            scrimOpacity = 0.42f,
            grainAmount = 0.18f,
            vignetteAmount = 0.42f
        ),
        layers = listOf(
            ShapeLayer(
                id = "jazz_border",
                name = "Outer Frame",
                x = 46f,
                y = 46f,
                width = 988f,
                height = 1348f,
                shapeKind = ShapeKind.RECTANGLE,
                fillEnabled = false,
                strokeColor = 0x88F5C26B,
                strokeWidth = 3f
            ),
            TextLayer(
                id = "jazz_tag",
                name = "Live Badge",
                x = 88f,
                y = 92f,
                width = 360f,
                height = 72f,
                text = "LIVE IN CONCERT",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 26f,
                textColor = 0xFF14110B,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.14f,
                badgeBgColor = 0xFFF59E0B,
                badgeCornerRadius = 99f,
                badgePadding = 16f
            ),
            TextLayer(
                id = "jazz_headline",
                name = "Main Headline",
                x = 84f,
                y = 850f,
                width = 912f,
                height = 290f,
                text = "MIDNIGHT\nJAZZ SESSIONS",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                fontSize = 112f,
                textColor = 0xFFFFF8EB,
                alignment = TextAlignOption.LEFT,
                letterSpacing = -0.02f,
                lineHeightMultiplier = 0.96f,
                shadowEnabled = true,
                shadowBlur = 26f
            ),
            ShapeLayer(
                id = "jazz_rule",
                name = "Accent Divider",
                x = 88f,
                y = 1152f,
                width = 240f,
                height = 10f,
                shapeKind = ShapeKind.DIVIDER_LINE,
                fillColor = 0xFFF59E0B
            ),
            TextLayer(
                id = "jazz_meta",
                name = "Date & Venue",
                x = 88f,
                y = 1188f,
                width = 900f,
                height = 150f,
                text = "SAT 24 OCT  •  BLUE NOTE HALL  •  22:30\nTHE MARCUS COLE QUARTET",
                fontStyle = FontStylePreset.GEOMETRIC_SANS,
                fontSize = 34f,
                textColor = 0xFFE7DFD0,
                alignment = TextAlignOption.LEFT,
                letterSpacing = 0.08f,
                lineHeightMultiplier = 1.45f
            )
        )
    )

    private fun buildMaisonNoir(): PosterDocument = PosterDocument(
        id = "tpl_maison_noir",
        title = "Maison Noir",
        width = 1080,
        height = 1440,
        background = PosterBackground(
            type = BackgroundType.IMAGE,
            imageResName = "poster_perfume",
            scrimColor = 0xFF0C0A09,
            scrimOpacity = 0.36f,
            grainAmount = 0.12f,
            vignetteAmount = 0.45f
        ),
        layers = listOf(
            TextLayer(
                id = "perf_eyebrow",
                name = "Brand Eyebrow",
                x = 140f,
                y = 106f,
                width = 800f,
                height = 68f,
                text = "PARIS  •  EDITION NO. 04",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 26f,
                textColor = 0xFFD6B588,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.24f
            ),
            TextLayer(
                id = "perf_title",
                name = "Fragrance Name",
                x = 90f,
                y = 186f,
                width = 900f,
                height = 190f,
                text = "MAISON NOIR",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                fontSize = 118f,
                textColor = 0xFFFAF5EC,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.08f,
                shadowEnabled = true
            ),
            TextLayer(
                id = "perf_sub",
                name = "Subtitle",
                x = 140f,
                y = 1164f,
                width = 800f,
                height = 150f,
                text = "EAU DE PARFUM INTENSE\nAMBER  •  SMOKED CEDAR  •  BERGAMOT",
                fontStyle = FontStylePreset.MINIMAL_LIGHT,
                fontSize = 30f,
                textColor = 0xFFEADBC4,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.15f,
                lineHeightMultiplier = 1.55f
            )
        )
    )

    private fun buildBrutalistExhibit(): PosterDocument = PosterDocument(
        id = "tpl_brutalist",
        title = "Concrete Form",
        width = 1080,
        height = 1440,
        background = PosterBackground(
            type = BackgroundType.SOLID,
            solidColor = 0xFFF1EFEA,
            grainAmount = 0.16f,
            vignetteAmount = 0.12f
        ),
        layers = listOf(
            ImageLayer(
                id = "arch_photo",
                name = "Architecture Photo",
                x = 76f,
                y = 320f,
                width = 928f,
                height = 760f,
                imageResName = "poster_architecture",
                cornerRadius = 12f,
                contrast = 1.15f,
                saturation = 0.72f
            ),
            TextLayer(
                id = "arch_title",
                name = "Exhibition Title",
                x = 76f,
                y = 76f,
                width = 928f,
                height = 220f,
                text = "CONCRETE &\nSILENT LIGHT",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 98f,
                textColor = 0xFF141519,
                alignment = TextAlignOption.LEFT,
                letterSpacing = -0.02f,
                lineHeightMultiplier = 0.98f
            ),
            ShapeLayer(
                id = "arch_rule",
                name = "Bottom Line",
                x = 76f,
                y = 1134f,
                width = 928f,
                height = 6f,
                shapeKind = ShapeKind.DIVIDER_LINE,
                fillColor = 0xFF141519
            ),
            TextLayer(
                id = "arch_footer",
                name = "Museum Details",
                x = 76f,
                y = 1168f,
                width = 928f,
                height = 190f,
                text = "MODERN ARCHITECTURE SYMPOSIUM\nTATE PAVILION  •  NOV 12 – JAN 18  •  FREE ENTRY",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 28f,
                textColor = 0xFF2B2E36,
                alignment = TextAlignOption.LEFT,
                letterSpacing = 0.08f,
                lineHeightMultiplier = 1.5f
            )
        )
    )

    private fun buildKicksDrop(): PosterDocument = PosterDocument(
        id = "tpl_kicks_drop",
        title = "Kicks Drop 09",
        width = 1080,
        height = 1440,
        background = PosterBackground(
            type = BackgroundType.IMAGE,
            imageResName = "poster_sneaker",
            scrimColor = 0xFF0A0D14,
            scrimOpacity = 0.34f,
            grainAmount = 0.14f,
            vignetteAmount = 0.35f
        ),
        layers = listOf(
            ShapeLayer(
                id = "kicks_burst",
                name = "Drop Starburst",
                x = 760f,
                y = 92f,
                width = 230f,
                height = 230f,
                rotation = -12f,
                shapeKind = ShapeKind.STARBURST_12,
                fillColor = 0xFFEA580C
            ),
            TextLayer(
                id = "kicks_burst_txt",
                name = "Drop Number",
                x = 778f,
                y = 160f,
                width = 194f,
                height = 96f,
                rotation = -12f,
                text = "DROP\n#09",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 38f,
                textColor = 0xFFFFFFFF,
                alignment = TextAlignOption.CENTER,
                lineHeightMultiplier = 0.95f
            ),
            TextLayer(
                id = "kicks_headline",
                name = "Headline",
                x = 72f,
                y = 910f,
                width = 936f,
                height = 300f,
                text = "VELOCITY\nAPEX RUN",
                fontStyle = FontStylePreset.CONDENSED_IMPACT,
                fontSize = 142f,
                textColor = 0xFFFFFFFF,
                alignment = TextAlignOption.LEFT,
                letterSpacing = 0.03f,
                lineHeightMultiplier = 0.9f,
                shadowEnabled = true,
                shadowBlur = 28f
            ),
            TextLayer(
                id = "kicks_cta",
                name = "Release Pill",
                x = 76f,
                y = 1244f,
                width = 520f,
                height = 88f,
                text = "LIMITED RELEASE  •  THIS FRIDAY",
                fontStyle = FontStylePreset.DISPLAY_BOLD,
                fontSize = 28f,
                textColor = 0xFFFFFFFF,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.08f,
                badgeBgColor = 0xFFEA580C,
                badgeCornerRadius = 16f,
                badgePadding = 18f
            )
        )
    )

    private fun buildCoffeeRoastery(): PosterDocument = PosterDocument(
        id = "tpl_coffee",
        title = "Single Origin",
        width = 1080,
        height = 1440,
        background = PosterBackground(
            type = BackgroundType.IMAGE,
            imageResName = "poster_coffee",
            scrimColor = 0xFF140D09,
            scrimOpacity = 0.45f,
            grainAmount = 0.2f,
            vignetteAmount = 0.42f
        ),
        layers = listOf(
            TextLayer(
                id = "cof_badge",
                name = "Roast Origin",
                x = 270f,
                y = 102f,
                width = 540f,
                height = 68f,
                text = "SMALL BATCH ROASTERY",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 26f,
                textColor = 0xFFF5D0A9,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.18f
            ),
            TextLayer(
                id = "cof_title",
                name = "Main Title",
                x = 84f,
                y = 920f,
                width = 912f,
                height = 240f,
                text = "ETHIOPIA\nYIRGACHEFFE",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                fontSize = 98f,
                textColor = 0xFFFFF6EB,
                alignment = TextAlignOption.CENTER,
                lineHeightMultiplier = 1.02f,
                shadowEnabled = true
            ),
            TextLayer(
                id = "cof_notes",
                name = "Tasting Notes",
                x = 120f,
                y = 1192f,
                width = 840f,
                height = 120f,
                text = "JASMINE  •  DARK CACAO  •  BLOOD ORANGE\nFRESHLY POURED DAILY FROM 07:00",
                fontStyle = FontStylePreset.GEOMETRIC_SANS,
                fontSize = 28f,
                textColor = 0xFFEAD2B7,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.1f,
                lineHeightMultiplier = 1.55f
            )
        )
    )

    private fun buildBauhausModern(): PosterDocument = PosterDocument(
        id = "tpl_bauhaus",
        title = "Bauhaus 2026",
        width = 1080,
        height = 1440,
        background = PosterBackground(
            type = BackgroundType.IMAGE,
            imageResName = "poster_bauhaus",
            scrimColor = 0xFF0E1015,
            scrimOpacity = 0.28f,
            grainAmount = 0.16f,
            vignetteAmount = 0.22f
        ),
        layers = listOf(
            ShapeLayer(
                id = "bau_card",
                name = "Editorial Panel",
                x = 76f,
                y = 920f,
                width = 928f,
                height = 420f,
                shapeKind = ShapeKind.ROUNDED_RECT,
                fillColor = 0xEE11131A,
                cornerRadius = 28f
            ),
            TextLayer(
                id = "bau_title",
                name = "Exhibition Title",
                x = 124f,
                y = 968f,
                width = 832f,
                height = 180f,
                text = "FORM FOLLOWS\nRHYTHM",
                fontStyle = FontStylePreset.DISPLAY_BOLD,
                fontSize = 84f,
                textColor = 0xFFF8FAFC,
                alignment = TextAlignOption.LEFT,
                lineHeightMultiplier = 1.0f
            ),
            TextLayer(
                id = "bau_meta",
                name = "Details",
                x = 124f,
                y = 1178f,
                width = 832f,
                height = 120f,
                text = "BAUHAUS ARCHIVE  •  BERLIN\nOCTOBER 14 – DECEMBER 20",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 28f,
                textColor = 0xFFCBD5E1,
                alignment = TextAlignOption.LEFT,
                letterSpacing = 0.1f,
                lineHeightMultiplier = 1.5f
            )
        )
    )

    private fun buildSwissGridFest(): PosterDocument = PosterDocument(
        id = "tpl_swiss_grid",
        title = "Swiss Grid Fest",
        width = 1080,
        height = 1440,
        background = PosterBackground(
            type = BackgroundType.GRADIENT,
            gradientStart = 0xFF0B1120,
            gradientMid = 0xFF172554,
            gradientEnd = 0xFF090D16,
            gradientAngle = 140f,
            grainAmount = 0.15f,
            vignetteAmount = 0.28f
        ),
        layers = listOf(
            ShapeLayer(
                id = "sw_circle",
                name = "Cobalt Sphere",
                x = 500f,
                y = 180f,
                width = 480f,
                height = 480f,
                shapeKind = ShapeKind.CIRCLE,
                fillColor = 0xFF2563EB,
                opacity = 0.92f
            ),
            ShapeLayer(
                id = "sw_ring",
                name = "Accent Ring",
                x = 120f,
                y = 420f,
                width = 340f,
                height = 340f,
                shapeKind = ShapeKind.CIRCLE,
                fillEnabled = false,
                strokeColor = 0xFFF59E0B,
                strokeWidth = 14f
            ),
            TextLayer(
                id = "sw_num",
                name = "Edition Number",
                x = 84f,
                y = 88f,
                width = 400f,
                height = 80f,
                text = "NO. 26 / ZURICH",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 30f,
                textColor = 0xFF93C5FD,
                alignment = TextAlignOption.LEFT,
                letterSpacing = 0.14f
            ),
            TextLayer(
                id = "sw_title",
                name = "Main Title",
                x = 84f,
                y = 820f,
                width = 912f,
                height = 330f,
                text = "SWISS\nDESIGN\nFESTIVAL",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 112f,
                textColor = 0xFFFFFFFF,
                alignment = TextAlignOption.LEFT,
                lineHeightMultiplier = 0.94f
            ),
            ShapeLayer(
                id = "sw_divider",
                name = "Divider",
                x = 84f,
                y = 1184f,
                width = 912f,
                height = 6f,
                shapeKind = ShapeKind.DIVIDER_LINE,
                fillColor = 0x66FFFFFF
            ),
            TextLayer(
                id = "sw_footer",
                name = "Schedule",
                x = 84f,
                y = 1222f,
                width = 912f,
                height = 120f,
                text = "TYPOGRAPHY  •  MOTION  •  SYSTEMS\nNOV 06 – 09  •  KUNSTHALLE MAIN STAGE",
                fontStyle = FontStylePreset.GEOMETRIC_SANS,
                fontSize = 28f,
                textColor = 0xFFCBD5E1,
                alignment = TextAlignOption.LEFT,
                letterSpacing = 0.08f,
                lineHeightMultiplier = 1.5f
            )
        )
    )
}
