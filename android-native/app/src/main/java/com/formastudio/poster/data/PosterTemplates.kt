package com.formastudio.poster.data

import com.formastudio.poster.model.*

object PosterTemplates {

    val studioSwatches: List<Long> = listOf(
        0xFFFFFFFF, 0xFFFBF6EC, 0xFFF5F1E8, 0xFFE2E8F0, 0xFF94A3B8,
        0xFF0D0E12, 0xFF181B24, 0xFF1E3A8A, 0xFF2563EB, 0xFF38BDF8,
        0xFF7F1D1D, 0xFFE11D48, 0xFFC2410C, 0xFFEA580C, 0xFFD4AF37,
        0xFFF59E0B, 0xFFEAB308, 0xFF064E3B, 0xFF10B981, 0xFF14B8A6,
        0xFFA7F3D0, 0xFF7C3AED, 0xFFD946EF, 0xFFFBCFE8
    )

    val gradientPresets: List<GradientPreset> = listOf(
        // Dark & Luxury
        GradientPreset("Obsidian", 0xFF0D0E12, 0xFF1A1F2E, 0xFF090A0E, 140f),
        GradientPreset("Midnight Gold", 0xFF2B2210, 0xFF13110D, 0xFF070709, 135f, GradientType.RADIAL),
        GradientPreset("Royal Emerald", 0xFF03231D, 0xFF065F46, 0xFF021612, 140f),
        GradientPreset("Emerald Glow", 0xFF0F766E, 0xFF064E3B, 0xFF021A15, 135f, GradientType.RADIAL),
        GradientPreset("Imperial Ruby", 0xFF3F0718, 0xFF881337, 0xFF1A040B, 145f),
        GradientPreset("Royal Velvet", 0xFF1E1038, 0xFF6D28D9, 0xFF0F172A, 140f),
        GradientPreset("Copper Noir", 0xFF1C1412, 0xFF9A3412, 0xFF140D0B, 135f),
        GradientPreset("Gold Foil", 0xFFF6E27A, 0xFFD4AF37, 0xFF8A621B, 135f),
        GradientPreset("Bronze Silk", 0xFF451A03, 0xFFB45309, 0xFF1C0F06, 130f),
        GradientPreset("Swiss Slate", 0xFF111827, 0xFF374151, 0xFF030712, 180f),
        // Warm Paper, Cream & Editorial
        GradientPreset("Warm Paper", 0xFFF7F3EA, 0xFFEBE2D0, 0xFFD9CEB8, 160f),
        GradientPreset("Ivory Parchment", 0xFFFFFDF7, 0xFFF6ECDA, 0xFFE7D7BA, 145f),
        GradientPreset("Champagne", 0xFFFDF8EE, 0xFFF3E2C3, 0xFFDCC090, 135f),
        GradientPreset("Sandstone", 0xFFFDEBD0, 0xFFE8BE8E, 0xFFC58C59, 150f),
        GradientPreset("Blush Silk", 0xFFFFF1F2, 0xFFFECDD3, 0xFFFDA4AF, 135f),
        GradientPreset("Soft Peach", 0xFFFFF7ED, 0xFFFED7AA, 0xFFFB923C, 140f),
        // Vibrant Social & Promo
        GradientPreset("Sunset Flame", 0xFF1E1B4B, 0xFFBE123C, 0xFFF59E0B, 145f),
        GradientPreset("Instagram", 0xFF833AB4, 0xFFFD1D1D, 0xFFFCB045, 135f),
        GradientPreset("Crimson Burst", 0xFFEF4444, 0xFFB91C1C, 0xFF450A0A, 135f, GradientType.RADIAL),
        GradientPreset("Festive Saffron", 0xFFFDE047, 0xFFF97316, 0xFFC2410C, 145f),
        GradientPreset("Mango Pop", 0xFFFEF08A, 0xFFF59E0B, 0xFFEA580C, 130f),
        GradientPreset("Coral Sunrise", 0xFFFF6B6B, 0xFFFF8E53, 0xFFFFD166, 135f),
        GradientPreset("Electric Berry", 0xFF4C0519, 0xFFBE185D, 0xFFEC4899, 140f),
        GradientPreset("Rose Editorial", 0xFF2B111C, 0xFF9D174D, 0xFF170B12, 150f),
        // Tech, Cyber & Ocean
        GradientPreset("Cobalt Night", 0xFF0B132B, 0xFF1D4ED8, 0xFF0F172A, 135f),
        GradientPreset("Cyber Mint", 0xFF091A2B, 0xFF0EA5E9, 0xFF10B981, 125f),
        GradientPreset("Ocean Depths", 0xFF042F2E, 0xFF0E7490, 0xFF1E3A8A, 150f),
        GradientPreset("Neon Aurora", 0xFF0F172A, 0xFF7C3AED, 0xFF06B6D4, 135f),
        GradientPreset("Electric Indigo", 0xFF312E81, 0xFF4F46E5, 0xFF06B6D4, 135f),
        GradientPreset("Emerald Dusk", 0xFF062C2B, 0xFF0F766E, 0xFF091A1A, 130f),
        // Soft Pastels & Clean Light
        GradientPreset("Sky Mist", 0xFFF0F9FF, 0xFFBAE6FD, 0xFF38BDF8, 150f),
        GradientPreset("Lavender Haze", 0xFFF5F3FF, 0xFFDDD6FE, 0xFFA78BFA, 140f),
        GradientPreset("Mint Breeze", 0xFFECFDF5, 0xFFA7F3D0, 0xFF34D399, 145f),
        GradientPreset("Silver Pearl", 0xFFF8FAFC, 0xFFE2E8F0, 0xFF94A3B8, 160f)
    )

    val patternPresets: List<PatternPreset> = listOf(
        PatternPreset("Emerald Star", PatternKind.ISLAMIC_STAR, 0xFF1B6E57, 0xFF052E23, 1.35f),
        PatternPreset("Ivory Arabesque", PatternKind.ARABESQUE, 0xFFD9C398, 0xFFFBF6EC, 1.30f),
        PatternPreset("Royal Star", PatternKind.ISLAMIC_STAR, 0xFF3B5284, 0xFF0C1836, 1.40f),
        PatternPreset("Gold Sparkle", PatternKind.SUNBURST_TILE, 0xFFD4AF37, 0xFF1A1025, 1.20f),
        PatternPreset("Midnight Waves", PatternKind.WAVES, 0xFF334155, 0xFF0F172A, 1.30f),
        PatternPreset("Parchment Grid", PatternKind.GRID, 0xFFDFD3BC, 0xFFF8F3E8, 0.95f),
        PatternPreset("Swiss Dots", PatternKind.DOT_GRID, 0xFF94A3B8, 0xFFF8FAFC, 0.85f),
        PatternPreset("Obsidian Hex", PatternKind.HEXAGONS, 0xFF283548, 0xFF0D1117, 1.25f),
        PatternPreset("Ruby Diamonds", PatternKind.DIAMONDS, 0xFF6B1028, 0xFF3A0614, 1.20f),
        PatternPreset("Blueprint", PatternKind.GRID, 0xFF3B82F6, 0xFF1E3A8A, 1.00f),
        PatternPreset("Festive Confetti", PatternKind.CONFETTI, 0xFFF59E0B, 0xFF1E1B4B, 1.45f),
        PatternPreset("Blush Confetti", PatternKind.CONFETTI, 0xFFE11D48, 0xFFFFF1F2, 1.35f),
        PatternPreset("Teal Crosshatch", PatternKind.CROSSHATCH, 0xFF14B8A6, 0xFF042F2E, 1.15f),
        PatternPreset("Cream Stripes", PatternKind.STRIPES, 0xFFEFE5D2, 0xFFFAF5EA, 1.10f),
        PatternPreset("Vintage Bricks", PatternKind.BRICKS, 0xFFC2410C, 0xFF431407, 1.30f),
        PatternPreset("Rose Rings", PatternKind.CONCENTRIC, 0xFF9D174D, 0xFF2A0A18, 1.30f),
        PatternPreset("Minimal Plus", PatternKind.PLUS_GRID, 0xFFCBD5E1, 0xFFFFFFFF, 1.05f),
        PatternPreset("Geo Triangles", PatternKind.TRIANGLES, 0xFF1D4ED8, 0xFF0B132B, 1.25f),
        PatternPreset("Classic Checker", PatternKind.CHECKER, 0xFFE2D9C8, 0xFFF6F1E6, 1.15f),
        PatternPreset("Gold Zigzag", PatternKind.ZIGZAG, 0xFFB45309, 0xFF1C1410, 1.15f)
    )

    val jaaliPresets: List<JaaliPreset> = listOf(
        JaaliPreset("Gold Islamic", PatternKind.ISLAMIC_STAR, 0xFFD4AF37, 0.24f, 1.45f, JaaliFadeMode.FULL, LayerBlendMode.NORMAL),
        JaaliPreset("Halo Arabesque", PatternKind.ARABESQUE, 0xFFF6E27A, 0.30f, 1.40f, JaaliFadeMode.CENTER_FADE, LayerBlendMode.NORMAL),
        JaaliPreset("Ivory Star", PatternKind.ISLAMIC_STAR, 0xFFFFFFFF, 0.16f, 1.50f, JaaliFadeMode.CENTER_FADE, LayerBlendMode.SOFT_LIGHT),
        JaaliPreset("Center Medallion", PatternKind.ISLAMIC_STAR, 0xFFD4AF37, 0.32f, 1.55f, JaaliFadeMode.EDGE_FADE, LayerBlendMode.SCREEN),
        JaaliPreset("Top Sparkle", PatternKind.SUNBURST_TILE, 0xFFFDE047, 0.26f, 1.30f, JaaliFadeMode.TOP_FADE, LayerBlendMode.SCREEN),
        JaaliPreset("Bottom Waves", PatternKind.WAVES, 0xFFE2E8F0, 0.20f, 1.35f, JaaliFadeMode.BOTTOM_FADE, LayerBlendMode.OVERLAY),
        JaaliPreset("Royal Diamonds", PatternKind.DIAMONDS, 0xFFD4AF37, 0.18f, 1.25f, JaaliFadeMode.CENTER_FADE, LayerBlendMode.NORMAL),
        JaaliPreset("Subtle Hex", PatternKind.HEXAGONS, 0xFFFFFFFF, 0.14f, 1.35f, JaaliFadeMode.FULL, LayerBlendMode.OVERLAY),
        JaaliPreset("Rose Rings", PatternKind.CONCENTRIC, 0xFFFBCFE8, 0.22f, 1.35f, JaaliFadeMode.CENTER_FADE, LayerBlendMode.SCREEN),
        JaaliPreset("Emerald Lattice", PatternKind.CROSSHATCH, 0xFF34D399, 0.18f, 1.20f, JaaliFadeMode.FULL, LayerBlendMode.SOFT_LIGHT),
        JaaliPreset("Dark Ink Jaali", PatternKind.ARABESQUE, 0xFF0F172A, 0.12f, 1.40f, JaaliFadeMode.CENTER_FADE, LayerBlendMode.MULTIPLY),
        JaaliPreset("Festive Confetti", PatternKind.CONFETTI, 0xFFF59E0B, 0.28f, 1.45f, JaaliFadeMode.TOP_FADE, LayerBlendMode.NORMAL),
        JaaliPreset("Swiss Grid", PatternKind.GRID, 0xFFFFFFFF, 0.14f, 1.00f, JaaliFadeMode.FULL, LayerBlendMode.NORMAL),
        JaaliPreset("Pearl Dots", PatternKind.DOT_GRID, 0xFFFFFFFF, 0.20f, 0.90f, JaaliFadeMode.BOTTOM_FADE, LayerBlendMode.NORMAL)
    )

    val textStylePresets: List<TextStylePreset> = listOf(
        TextStylePreset(
            name = "Royal Gold 3D",
            previewColor = 0xFFF6E27A,
            previewAccent = 0xFF78350F,
            fillSpec = FillSpec(
                mode = FillMode.GRADIENT,
                solidColor = 0xFFF6E27A,
                gradientType = GradientType.LINEAR,
                gradientAngle = 120f,
                gradientStops = listOf(
                    GradientStop(0xFFFFF7C2, 0f),
                    GradientStop(0xFFD4AF37, 0.50f),
                    GradientStop(0xFF9A6B1E, 1f)
                )
            ),
            borders = listOf(TextBorder(0xFF2B1B06, 5f)),
            shadowEnabled = true,
            shadowColor = 0xCC000000,
            shadowOffsetY = 12f,
            shadowBlur = 22f,
            extrudeEnabled = true,
            extrudeDepth = 12,
            extrudeAngle = 135f,
            extrudeColorMode = ExtrudeColorMode.SOLID,
            extrudeColor1 = 0xFF5C3A0B
        ),
        TextStylePreset(
            name = "Emerald Foil",
            previewColor = 0xFF34D399,
            previewAccent = 0xFF064E3B,
            fillSpec = FillSpec(
                mode = FillMode.GRADIENT,
                solidColor = 0xFF34D399,
                gradientType = GradientType.LINEAR,
                gradientAngle = 135f,
                gradientStops = listOf(
                    GradientStop(0xFFA7F3D0, 0f),
                    GradientStop(0xFF10B981, 0.55f),
                    GradientStop(0xFF065F46, 1f)
                )
            ),
            borders = listOf(TextBorder(0xFFD4AF37, 4f)),
            shadowEnabled = true,
            shadowBlur = 18f,
            embossEnabled = true,
            embossIntensity = 0.6f
        ),
        TextStylePreset(
            name = "Poster White",
            previewColor = 0xFFFFFFFF,
            previewAccent = 0xFF0F172A,
            fillSpec = FillSpec(mode = FillMode.SOLID, solidColor = 0xFFFFFFFF),
            borders = listOf(TextBorder(0xFF0F172A, 7f)),
            shadowEnabled = true,
            shadowColor = 0xDD000000,
            shadowOffsetY = 12f,
            shadowBlur = 24f
        ),
        TextStylePreset(
            name = "Crimson Impact",
            previewColor = 0xFFFACC15,
            previewAccent = 0xFF7F1D1D,
            fillSpec = FillSpec(
                mode = FillMode.GRADIENT,
                solidColor = 0xFFFACC15,
                gradientType = GradientType.LINEAR,
                gradientAngle = 90f,
                gradientStops = listOf(
                    GradientStop(0xFFFEF08A, 0f),
                    GradientStop(0xFFF59E0B, 1f)
                )
            ),
            borders = listOf(TextBorder(0xFF7F1D1D, 8f)),
            extrudeEnabled = true,
            extrudeDepth = 16,
            extrudeAngle = 135f,
            extrudeColorMode = ExtrudeColorMode.SOLID,
            extrudeColor1 = 0xFF450A0A,
            shadowEnabled = true,
            shadowBlur = 20f
        ),
        TextStylePreset(
            name = "Neon Glow",
            previewColor = 0xFF38BDF8,
            previewAccent = 0xFF7C3AED,
            fillSpec = FillSpec(
                mode = FillMode.GRADIENT,
                solidColor = 0xFF38BDF8,
                gradientType = GradientType.LINEAR,
                gradientAngle = 135f,
                gradientStops = listOf(
                    GradientStop(0xFF67E8F9, 0f),
                    GradientStop(0xFF38BDF8, 0.5f),
                    GradientStop(0xFFC084FC, 1f)
                )
            ),
            shadowEnabled = true,
            shadowColor = 0xFF38BDF8,
            shadowOpacity = 0.9f,
            shadowOffsetY = 0f,
            shadowBlur = 30f
        ),
        TextStylePreset(
            name = "Calligraphy Ink",
            previewColor = 0xFF1F2937,
            previewAccent = 0xFFD4AF37,
            fillSpec = FillSpec(mode = FillMode.SOLID, solidColor = 0xFF14211D),
            borders = listOf(TextBorder(0xFFFDF8EE, 4f)),
            shadowEnabled = true,
            shadowColor = 0x44000000,
            shadowOffsetY = 6f,
            shadowBlur = 12f
        ),
        TextStylePreset(
            name = "Sunset Pop",
            previewColor = 0xFFFF6B6B,
            previewAccent = 0xFFF59E0B,
            fillSpec = FillSpec(
                mode = FillMode.GRADIENT,
                solidColor = 0xFFFF6B6B,
                gradientType = GradientType.LINEAR,
                gradientAngle = 135f,
                gradientStops = listOf(
                    GradientStop(0xFFFFD166, 0f),
                    GradientStop(0xFFFF6B6B, 0.55f),
                    GradientStop(0xFFBE123C, 1f)
                )
            ),
            borders = listOf(TextBorder(0xFFFFFFFF, 6f)),
            shadowEnabled = true,
            shadowBlur = 22f
        ),
        TextStylePreset(
            name = "Silver Emboss",
            previewColor = 0xFFE2E8F0,
            previewAccent = 0xFF475569,
            fillSpec = FillSpec(
                mode = FillMode.GRADIENT,
                solidColor = 0xFFF8FAFC,
                gradientType = GradientType.LINEAR,
                gradientAngle = 120f,
                gradientStops = listOf(
                    GradientStop(0xFFFFFFFF, 0f),
                    GradientStop(0xFFCBD5E1, 0.55f),
                    GradientStop(0xFF64748B, 1f)
                )
            ),
            embossEnabled = true,
            embossIntensity = 0.78f,
            shadowEnabled = true,
            shadowBlur = 18f
        ),
        TextStylePreset(
            name = "Gold Pill",
            previewColor = 0xFF0A1412,
            previewAccent = 0xFFD4AF37,
            fillSpec = FillSpec(mode = FillMode.SOLID, solidColor = 0xFF0A1412),
            boxEnabled = true,
            boxFill = FillSpec(
                mode = FillMode.GRADIENT,
                solidColor = 0xFFD4AF37,
                gradientType = GradientType.LINEAR,
                gradientAngle = 135f,
                gradientStops = listOf(
                    GradientStop(0xFFF6E27A, 0f),
                    GradientStop(0xFFD4AF37, 1f)
                )
            ),
            badgeCornerRadius = 99f,
            badgePadding = 22f
        ),
        TextStylePreset(
            name = "Clean Ivory",
            previewColor = 0xFFFFFDF7,
            previewAccent = 0xFF94A3B8,
            fillSpec = FillSpec(mode = FillMode.SOLID, solidColor = 0xFFFFFDF7),
            shadowEnabled = false
        )
    )

    val urduSnippets: List<QuickTextSnippet> = listOf(
        QuickTextSnippet(
            label = "Bismillah",
            text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
            isRtl = true,
            fontAssetId = "asset:fonts/urdu/Amiri_Quran.ttf",
            fontSize = 62f,
            color = 0xFFF6E27A
        ),
        QuickTextSnippet(
            label = "Eid Mubarak",
            text = "عید مبارک",
            isRtl = true,
            fontAssetId = "asset:fonts/urdu/Aref_Ruqaa_Bold.ttf",
            fontSize = 112f,
            color = 0xFFF6E27A
        ),
        QuickTextSnippet(
            label = "Jummah Mubarak",
            text = "جمعہ مبارک",
            isRtl = true,
            fontAssetId = "asset:fonts/urdu/Gulzar_Nastaliq.ttf",
            fontSize = 104f,
            color = 0xFFF6E27A
        ),
        QuickTextSnippet(
            label = "Mashallah",
            text = "مَا شَاءَ اللَّهُ",
            isRtl = true,
            fontAssetId = "asset:fonts/urdu/Amiri_Bold.ttf",
            fontSize = 96f,
            color = 0xFFFFFFFF
        ),
        QuickTextSnippet(
            label = "Subhanallah",
            text = "سُبْحَانَ اللَّهِ",
            isRtl = true,
            fontAssetId = "asset:fonts/urdu/Scheherazade_New_Bold.ttf",
            fontSize = 92f,
            color = 0xFFF6E27A
        ),
        QuickTextSnippet(
            label = "Khush Amdeed",
            text = "خوش آمدید",
            isRtl = true,
            fontAssetId = "asset:fonts/urdu/Noto_Nastaliq_Urdu.ttf",
            fontSize = 96f,
            color = 0xFFFFFFFF
        ),
        QuickTextSnippet(
            label = "Ramazan Kareem",
            text = "رمضان کریم",
            isRtl = true,
            fontAssetId = "asset:fonts/urdu/Rakkas_Display.ttf",
            fontSize = 104f,
            color = 0xFFF6E27A
        ),
        QuickTextSnippet(
            label = "Durood",
            text = "صَلَّى اللَّهُ عَلَيْهِ وَسَلَّمَ",
            isRtl = true,
            fontAssetId = "asset:fonts/urdu/Amiri_Bold.ttf",
            fontSize = 72f,
            color = 0xFFF6E27A
        ),
        QuickTextSnippet(
            label = "Urdu Poster Title",
            text = "محفلِ مشاعرہ",
            isRtl = true,
            fontAssetId = "asset:fonts/urdu/Lalezar_Poster.ttf",
            fontSize = 108f,
            color = 0xFFFFFFFF
        ),
        QuickTextSnippet(
            label = "Ornament Divider",
            text = "❖  ───  ✦  ───  ❖",
            isRtl = false,
            fontAssetId = null,
            fontSize = 44f,
            color = 0xFFD4AF37
        )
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
        ),
        TemplateSpec(
            id = "eid_mubarak_gold",
            title = "Eid Mubarak Gold",
            category = "Festive",
            previewResName = null,
            accentColor = 0xFFD4AF37,
            builder = ::buildEidMubarakGold
        ),
        TemplateSpec(
            id = "islamic_calligraphy_frame",
            title = "Calligraphy Frame",
            category = "Islamic",
            previewResName = null,
            accentColor = 0xFF065F46,
            builder = ::buildIslamicCalligraphyFrame
        ),
        TemplateSpec(
            id = "urdu_shayari_poster",
            title = "Urdu Shayari",
            category = "Urdu",
            previewResName = null,
            accentColor = 0xFFD4AF37,
            builder = ::buildUrduShayariPoster
        ),
        TemplateSpec(
            id = "jummah_royal_urdu",
            title = "Jummah Royal",
            category = "Urdu",
            previewResName = null,
            accentColor = 0xFF10B981,
            builder = ::buildJummahRoyalUrdu
        ),
        TemplateSpec(
            id = "royal_wedding_invite",
            title = "Royal Invitation",
            category = "Invite",
            previewResName = null,
            accentColor = 0xFFB45309,
            builder = ::buildRoyalWeddingInvite
        ),
        TemplateSpec(
            id = "mega_sale_promo",
            title = "Mega Sale 50%",
            category = "Sale",
            previewResName = null,
            accentColor = 0xFFFACC15,
            builder = ::buildMegaSalePromo
        ),
        TemplateSpec(
            id = "editorial_quote",
            title = "Daily Quote Card",
            category = "Quote",
            previewResName = null,
            accentColor = 0xFFC2410C,
            builder = ::buildEditorialQuote
        ),
        TemplateSpec(
            id = "youtube_viral_thumb",
            title = "YouTube Viral",
            category = "YouTube",
            previewResName = null,
            accentColor = 0xFFF59E0B,
            builder = ::buildYouTubeViralThumb
        ),
        TemplateSpec(
            id = "instagram_story_launch",
            title = "Story Launch",
            category = "Story",
            previewResName = null,
            accentColor = 0xFFEC4899,
            builder = ::buildInstagramStoryLaunch
        ),
        TemplateSpec(
            id = "grand_opening_flyer",
            title = "Grand Opening",
            category = "Business",
            previewResName = null,
            accentColor = 0xFFD4AF37,
            builder = ::buildGrandOpeningFlyer
        ),
        TemplateSpec(
            id = "birthday_celebration",
            title = "Happy Birthday",
            category = "Celebration",
            previewResName = null,
            accentColor = 0xFFF59E0B,
            builder = ::buildBirthdayCelebration
        ),
        TemplateSpec(
            id = "gold_certificate",
            title = "Gold Certificate",
            category = "Certificate",
            previewResName = null,
            accentColor = 0xFFB45309,
            builder = ::buildGoldCertificate
        ),
        TemplateSpec(
            id = "podcast_live_show",
            title = "Podcast Live",
            category = "Social",
            previewResName = null,
            accentColor = 0xFF06B6D4,
            builder = ::buildPodcastLiveShow
        ),
        TemplateSpec(
            id = "restaurant_special",
            title = "Chef's Special",
            category = "Food",
            previewResName = null,
            accentColor = 0xFFF59E0B,
            builder = ::buildRestaurantSpecial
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

    private fun buildEidMubarakGold(): PosterDocument = PosterDocument(
        id = "tpl_eid_mubarak",
        title = "Eid Mubarak Gold",
        width = 1080,
        height = 1440,
        background = PosterBackground(
            type = BackgroundType.GRADIENT,
            gradientType = GradientType.RADIAL,
            gradientStart = 0xFF0F766E,
            gradientMid = 0xFF064E3B,
            gradientEnd = 0xFF021A15,
            gradientAngle = 135f,
            grainAmount = 0.08f,
            vignetteAmount = 0.45f,
            jaaliEnabled = true,
            jaaliKind = PatternKind.ISLAMIC_STAR,
            jaaliColor = 0xFFD4AF37,
            jaaliOpacity = 0.24f,
            jaaliScale = 1.55f,
            jaaliFadeMode = JaaliFadeMode.CENTER_FADE,
            jaaliBlendMode = LayerBlendMode.NORMAL
        ),
        layers = listOf(
            ShapeLayer(
                id = "eid_outer_frame",
                name = "Gold Outer Frame",
                x = 52f,
                y = 52f,
                width = 976f,
                height = 1336f,
                shapeKind = ShapeKind.ROUNDED_RECT,
                fillEnabled = false,
                strokeColor = 0xFFD4AF37,
                strokeWidth = 5f,
                cornerRadius = 26f
            ),
            ShapeLayer(
                id = "eid_inner_frame",
                name = "Inner Hairline Frame",
                x = 76f,
                y = 76f,
                width = 928f,
                height = 1288f,
                shapeKind = ShapeKind.ROUNDED_RECT,
                fillEnabled = false,
                strokeColor = 0x88F6E27A,
                strokeWidth = 2f,
                cornerRadius = 18f
            ),
            ShapeLayer(
                id = "eid_medallion",
                name = "Eid Crescent",
                x = 450f,
                y = 155f,
                width = 180f,
                height = 180f,
                shapeKind = ShapeKind.CRESCENT,
                fillColor = 0xFFD4AF37,
                shadowEnabled = true,
                shadowColor = 0x99000000,
                shadowBlur = 24f
            ),
            TextLayer(
                id = "eid_bismillah",
                name = "Arabic Greeting",
                x = 120f,
                y = 385f,
                width = 840f,
                height = 130f,
                text = "عید مبارک",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                customFontName = "asset:fonts/urdu/Aref_Ruqaa_Bold.ttf",
                fontSize = 104f,
                textColor = 0xFFF6E27A,
                alignment = TextAlignOption.CENTER,
                isRtl = true,
                shadowEnabled = true,
                shadowBlur = 18f
            ),
            TextLayer(
                id = "eid_headline",
                name = "Main Headline",
                x = 90f,
                y = 550f,
                width = 900f,
                height = 290f,
                text = "EID\nMUBARAK",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                customFontName = "asset:fonts/english/Cinzel_Bold.ttf",
                fontSize = 124f,
                textColor = 0xFFF6E27A,
                fillSpec = FillSpec(
                    mode = FillMode.GRADIENT,
                    solidColor = 0xFFF6E27A,
                    gradientType = GradientType.LINEAR,
                    gradientAngle = 120f,
                    gradientStops = listOf(
                        GradientStop(0xFFFFF4B8, 0f),
                        GradientStop(0xFFD4AF37, 0.52f),
                        GradientStop(0xFF9A6B1E, 1f)
                    )
                ),
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.08f,
                lineHeightMultiplier = 0.96f,
                shadowEnabled = true,
                shadowBlur = 24f
            ),
            ShapeLayer(
                id = "eid_divider",
                name = "Gold Divider",
                x = 390f,
                y = 890f,
                width = 300f,
                height = 6f,
                shapeKind = ShapeKind.DIVIDER_LINE,
                fillColor = 0xFFD4AF37
            ),
            TextLayer(
                id = "eid_wishes",
                name = "Warm Wishes",
                x = 140f,
                y = 945f,
                width = 800f,
                height = 190f,
                text = "MAY THIS BLESSED DAY BRING PEACE,\nPROSPERITY & JOY TO YOUR HOME",
                fontStyle = FontStylePreset.GEOMETRIC_SANS,
                fontSize = 30f,
                textColor = 0xFFE6F4EE,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.12f,
                lineHeightMultiplier = 1.6f
            ),
            TextLayer(
                id = "eid_sender",
                name = "Family Credit",
                x = 240f,
                y = 1210f,
                width = 600f,
                height = 76f,
                text = "WARM WISHES FROM YOUR FAMILY",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 24f,
                textColor = 0xFF04261D,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.14f,
                badgeBgColor = 0xFFD4AF37,
                badgeCornerRadius = 99f,
                badgePadding = 16f
            )
        )
    )

    private fun buildIslamicCalligraphyFrame(): PosterDocument = PosterDocument(
        id = "tpl_islamic_text_frame",
        title = "Calligraphy Frame",
        width = 1080,
        height = 1440,
        background = PosterBackground(
            type = BackgroundType.GRADIENT,
            gradientStart = 0xFFFFFDF7,
            gradientMid = 0xFFF4EBD8,
            gradientEnd = 0xFFE5D4B4,
            gradientAngle = 145f,
            grainAmount = 0.12f,
            vignetteAmount = 0.22f,
            jaaliEnabled = true,
            jaaliKind = PatternKind.ARABESQUE,
            jaaliColor = 0xFFB8862D,
            jaaliOpacity = 0.16f,
            jaaliScale = 1.45f,
            jaaliFadeMode = JaaliFadeMode.CENTER_FADE,
            jaaliBlendMode = LayerBlendMode.MULTIPLY
        ),
        layers = listOf(
            TextLayer(
                id = "cal_text_border",
                name = "Text Border Frame",
                x = 28f,
                y = 28f,
                width = 1024f,
                height = 1384f,
                text = "✦  سبحان الله  ✦",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                customFontName = "asset:fonts/urdu/Amiri_Bold.ttf",
                fontSize = 68f,
                textColor = 0xFF1F3B2E,
                alignment = TextAlignOption.CENTER,
                isRtl = true,
                bold = true,
                repeatFrame = ImageRepeatFrame(
                    enabled = true,
                    thickness = 64f,
                    gap = 18f,
                    edgeDistance = 28f,
                    flipInside = false,
                    cornerRadius = 18f
                )
            ),
            ShapeLayer(
                id = "cal_inner_box",
                name = "Inner Gold Border",
                x = 114f,
                y = 114f,
                width = 852f,
                height = 1212f,
                shapeKind = ShapeKind.ROUNDED_RECT,
                fillEnabled = false,
                strokeColor = 0xFFB8862D,
                strokeWidth = 4f,
                cornerRadius = 16f
            ),
            TextLayer(
                id = "cal_top_tag",
                name = "Header Verse",
                x = 180f,
                y = 220f,
                width = 720f,
                height = 110f,
                text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                customFontName = "asset:fonts/urdu/Amiri_Quran.ttf",
                fontSize = 48f,
                textColor = 0xFF9A6B1E,
                alignment = TextAlignOption.CENTER,
                isRtl = true
            ),
            TextLayer(
                id = "cal_main_title",
                name = "Main Calligraphy",
                x = 140f,
                y = 485f,
                width = 800f,
                height = 260f,
                text = "جُمُعَة مُبَارَكَة",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                customFontName = "asset:fonts/urdu/Aref_Ruqaa_Bold.ttf",
                fontSize = 122f,
                textColor = 0xFF064E3B,
                alignment = TextAlignOption.CENTER,
                isRtl = true,
                bold = true,
                shadowEnabled = true,
                shadowColor = 0x33000000,
                shadowBlur = 14f
            ),
            ShapeLayer(
                id = "cal_rule",
                name = "Ornamental Rule",
                x = 390f,
                y = 795f,
                width = 300f,
                height = 6f,
                shapeKind = ShapeKind.DIVIDER_LINE,
                fillColor = 0xFFB8862D
            ),
            TextLayer(
                id = "cal_english_sub",
                name = "Subtitle",
                x = 160f,
                y = 855f,
                width = 760f,
                height = 190f,
                text = "JUMMAH MUBARAK\nREMEMBER ALLAH IN EVERY MOMENT\nOF GRATITUDE AND PEACE",
                fontStyle = FontStylePreset.GEOMETRIC_SANS,
                fontSize = 30f,
                textColor = 0xFF2D3A34,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.10f,
                lineHeightMultiplier = 1.55f
            )
        )
    )

    private fun buildRoyalWeddingInvite(): PosterDocument = PosterDocument(
        id = "tpl_royal_wedding",
        title = "Royal Invitation",
        width = 1080,
        height = 1440,
        background = PosterBackground(
            type = BackgroundType.PATTERN,
            patternKind = PatternKind.ARABESQUE,
            patternColor1 = 0xFFD9C398,
            patternColor2 = 0xFFFBF6EC,
            patternScale = 1.45f,
            grainAmount = 0.08f,
            vignetteAmount = 0.18f
        ),
        layers = listOf(
            ShapeLayer(
                id = "wed_card",
                name = "Ivory Center Panel",
                x = 104f,
                y = 124f,
                width = 872f,
                height = 1192f,
                shapeKind = ShapeKind.ROUNDED_RECT,
                fillColor = 0xF5FFFDF8,
                strokeColor = 0xFFB8862D,
                strokeWidth = 5f,
                cornerRadius = 24f,
                shadowEnabled = true,
                shadowColor = 0x33000000,
                shadowBlur = 32f
            ),
            ShapeLayer(
                id = "wed_inner_line",
                name = "Inner Accent Border",
                x = 128f,
                y = 148f,
                width = 824f,
                height = 1144f,
                shapeKind = ShapeKind.ROUNDED_RECT,
                fillEnabled = false,
                strokeColor = 0x66B8862D,
                strokeWidth = 2f,
                cornerRadius = 18f
            ),
            TextLayer(
                id = "wed_eyebrow",
                name = "Invitation Header",
                x = 180f,
                y = 228f,
                width = 720f,
                height = 90f,
                text = "TOGETHER WITH THEIR FAMILIES\nINVITE YOU TO CELEBRATE",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 24f,
                textColor = 0xFF8C6223,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.16f,
                lineHeightMultiplier = 1.55f
            ),
            TextLayer(
                id = "wed_names",
                name = "Couple Names",
                x = 160f,
                y = 430f,
                width = 760f,
                height = 320f,
                text = "AARAV\n&\nZOYA",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                fontSize = 112f,
                textColor = 0xFF2C1E14,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.08f,
                lineHeightMultiplier = 0.96f
            ),
            ShapeLayer(
                id = "wed_rule",
                name = "Gold Line",
                x = 410f,
                y = 810f,
                width = 260f,
                height = 4f,
                shapeKind = ShapeKind.DIVIDER_LINE,
                fillColor = 0xFFB8862D
            ),
            TextLayer(
                id = "wed_date",
                name = "Wedding Date",
                x = 180f,
                y = 870f,
                width = 720f,
                height = 170f,
                text = "SATURDAY  •  18 NOVEMBER 2026\nAT 7:30 PM ONWARDS",
                fontStyle = FontStylePreset.DISPLAY_BOLD,
                fontSize = 32f,
                textColor = 0xFF6B421A,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.08f,
                lineHeightMultiplier = 1.5f
            ),
            TextLayer(
                id = "wed_venue",
                name = "Venue Details",
                x = 180f,
                y = 1090f,
                width = 720f,
                height = 120f,
                text = "THE GRAND PALACE GARDENS\nROYAL HALL  •  NEW DELHI",
                fontStyle = FontStylePreset.MINIMAL_LIGHT,
                fontSize = 28f,
                textColor = 0xFF5C4B3B,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.12f,
                lineHeightMultiplier = 1.55f
            )
        )
    )

    private fun buildMegaSalePromo(): PosterDocument = PosterDocument(
        id = "tpl_mega_sale",
        title = "Mega Sale 50%",
        width = 1080,
        height = 1350,
        background = PosterBackground(
            type = BackgroundType.GRADIENT,
            gradientType = GradientType.RADIAL,
            gradientStart = 0xFFEF4444,
            gradientMid = 0xFFB91C1C,
            gradientEnd = 0xFF450A0A,
            gradientAngle = 135f,
            grainAmount = 0.10f,
            vignetteAmount = 0.35f
        ),
        layers = listOf(
            ShapeLayer(
                id = "sale_burst",
                name = "Discount Burst",
                x = 735f,
                y = 85f,
                width = 270f,
                height = 270f,
                rotation = 10f,
                shapeKind = ShapeKind.STARBURST_12,
                fillColor = 0xFFFACC15,
                shadowEnabled = true,
                shadowColor = 0x66000000,
                shadowBlur = 24f
            ),
            TextLayer(
                id = "sale_off_txt",
                name = "50% Off",
                x = 755f,
                y = 152f,
                width = 230f,
                height = 136f,
                rotation = 10f,
                text = "50%\nOFF",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 56f,
                textColor = 0xFF7F1D1D,
                alignment = TextAlignOption.CENTER,
                lineHeightMultiplier = 0.92f
            ),
            TextLayer(
                id = "sale_eyebrow",
                name = "Promo Badge",
                x = 90f,
                y = 120f,
                width = 430f,
                height = 76f,
                text = "LIMITED TIME OFFER",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 26f,
                textColor = 0xFF18181B,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.14f,
                badgeBgColor = 0xFFFFFFFF,
                badgeCornerRadius = 99f,
                badgePadding = 16f
            ),
            TextLayer(
                id = "sale_headline",
                name = "Mega Sale Headline",
                x = 76f,
                y = 390f,
                width = 928f,
                height = 460f,
                text = "MEGA\nSEASON\nSALE",
                fontStyle = FontStylePreset.CONDENSED_IMPACT,
                fontSize = 186f,
                textColor = 0xFFFFFFFF,
                alignment = TextAlignOption.LEFT,
                letterSpacing = 0.02f,
                lineHeightMultiplier = 0.88f,
                extrudeEnabled = true,
                extrudeDepth = 16,
                extrudeAngle = 135f,
                extrudeColorMode = ExtrudeColorMode.SOLID,
                extrudeColor1 = 0xFF450A0A,
                shadowEnabled = true,
                shadowBlur = 24f
            ),
            TextLayer(
                id = "sale_sub",
                name = "Sale Details",
                x = 84f,
                y = 945f,
                width = 900f,
                height = 120f,
                text = "EXTRA 10% OFF ON ORDERS OVER ₹999\nUSE CODE: FORMA50 AT CHECKOUT",
                fontStyle = FontStylePreset.DISPLAY_BOLD,
                fontSize = 32f,
                textColor = 0xFFFEF08A,
                alignment = TextAlignOption.LEFT,
                letterSpacing = 0.06f,
                lineHeightMultiplier = 1.45f
            ),
            TextLayer(
                id = "sale_cta",
                name = "Shop Now CTA",
                x = 84f,
                y = 1130f,
                width = 460f,
                height = 104f,
                text = "SHOP NOW  →",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 38f,
                textColor = 0xFF7F1D1D,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.10f,
                badgeBgColor = 0xFFFACC15,
                badgeCornerRadius = 18f,
                badgePadding = 22f
            )
        )
    )

    private fun buildEditorialQuote(): PosterDocument = PosterDocument(
        id = "tpl_daily_quote",
        title = "Daily Quote Card",
        width = 1080,
        height = 1080,
        background = PosterBackground(
            type = BackgroundType.GRADIENT,
            gradientStart = 0xFFFAF5EA,
            gradientMid = 0xFFF1E6D2,
            gradientEnd = 0xFFE3D3B8,
            gradientAngle = 150f,
            grainAmount = 0.16f,
            vignetteAmount = 0.18f
        ),
        layers = listOf(
            ShapeLayer(
                id = "qt_border",
                name = "Editorial Frame",
                x = 56f,
                y = 56f,
                width = 968f,
                height = 968f,
                shapeKind = ShapeKind.RECTANGLE,
                fillEnabled = false,
                strokeColor = 0x441E1B18,
                strokeWidth = 3f
            ),
            TextLayer(
                id = "qt_mark",
                name = "Quote Mark",
                x = 110f,
                y = 100f,
                width = 200f,
                height = 200f,
                text = "“",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                fontSize = 210f,
                textColor = 0xFFC2410C,
                alignment = TextAlignOption.LEFT
            ),
            TextLayer(
                id = "qt_body",
                name = "Quote Text",
                x = 118f,
                y = 310f,
                width = 844f,
                height = 420f,
                text = "Simplicity is about subtracting the obvious and adding the meaningful.",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                fontSize = 68f,
                textColor = 0xFF1C1917,
                alignment = TextAlignOption.LEFT,
                lineHeightMultiplier = 1.24f
            ),
            ShapeLayer(
                id = "qt_divider",
                name = "Accent Bar",
                x = 118f,
                y = 795f,
                width = 140f,
                height = 8f,
                shapeKind = ShapeKind.DIVIDER_LINE,
                fillColor = 0xFFC2410C
            ),
            TextLayer(
                id = "qt_author",
                name = "Author",
                x = 118f,
                y = 835f,
                width = 760f,
                height = 86f,
                text = "JOHN MAEDA  •  DAILY DESIGN NOTE",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 26f,
                textColor = 0xFF57534E,
                alignment = TextAlignOption.LEFT,
                letterSpacing = 0.14f
            )
        )
    )

    private fun buildYouTubeViralThumb(): PosterDocument = PosterDocument(
        id = "tpl_youtube_viral",
        title = "YouTube Viral",
        width = 1280,
        height = 720,
        background = PosterBackground(
            type = BackgroundType.GRADIENT,
            gradientStart = 0xFF0F172A,
            gradientMid = 0xFF4C1D95,
            gradientEnd = 0xFFBE185D,
            gradientAngle = 125f,
            grainAmount = 0.08f,
            vignetteAmount = 0.35f
        ),
        layers = listOf(
            ShapeLayer(
                id = "yt_glow_circle",
                name = "Hero Glow",
                x = 760f,
                y = 90f,
                width = 460f,
                height = 460f,
                shapeKind = ShapeKind.CIRCLE,
                fillColor = 0x44F59E0B
            ),
            ShapeLayer(
                id = "yt_photo_slot",
                name = "Subject Cutout Card",
                x = 790f,
                y = 86f,
                width = 420f,
                height = 548f,
                shapeKind = ShapeKind.ROUNDED_RECT,
                fillColor = 0x33FFFFFF,
                strokeColor = 0xFFF59E0B,
                strokeWidth = 6f,
                cornerRadius = 28f
            ),
            TextLayer(
                id = "yt_slot_hint",
                name = "Photo Hint",
                x = 815f,
                y = 315f,
                width = 370f,
                height = 90f,
                text = "DROP YOUR\nPHOTO HERE",
                fontStyle = FontStylePreset.DISPLAY_BOLD,
                fontSize = 32f,
                textColor = 0xCCFFFFFF,
                alignment = TextAlignOption.CENTER,
                lineHeightMultiplier = 1.2f
            ),
            TextLayer(
                id = "yt_badge",
                name = "Episode Tag",
                x = 64f,
                y = 72f,
                width = 330f,
                height = 74f,
                text = "★  PRO SECRETS 2026",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 26f,
                textColor = 0xFF0F172A,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.08f,
                badgeBgColor = 0xFFFACC15,
                badgeCornerRadius = 14f,
                badgePadding = 16f
            ),
            TextLayer(
                id = "yt_title",
                name = "Thumbnail Title",
                x = 64f,
                y = 185f,
                width = 690f,
                height = 360f,
                text = "10X FASTER\nDESIGN\nWORKFLOW",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 104f,
                textColor = 0xFFFFFFFF,
                alignment = TextAlignOption.LEFT,
                lineHeightMultiplier = 0.94f,
                borders = listOf(TextBorder(color = 0xFF090D16, width = 10f)),
                extrudeEnabled = true,
                extrudeDepth = 12,
                extrudeAngle = 135f,
                extrudeColorMode = ExtrudeColorMode.SOLID,
                extrudeColor1 = 0xFF090D16,
                shadowEnabled = true,
                shadowBlur = 22f
            ),
            TextLayer(
                id = "yt_sub",
                name = "Bottom Hook",
                x = 64f,
                y = 588f,
                width = 660f,
                height = 76f,
                text = "STEP-BY-STEP MOBILE GUIDE",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 30f,
                textColor = 0xFFFDE047,
                alignment = TextAlignOption.LEFT,
                letterSpacing = 0.12f
            )
        )
    )

    private fun buildInstagramStoryLaunch(): PosterDocument = PosterDocument(
        id = "tpl_story_launch",
        title = "Story Launch",
        width = 1080,
        height = 1920,
        background = PosterBackground(
            type = BackgroundType.GRADIENT,
            gradientStart = 0xFF1E1038,
            gradientMid = 0xFF7C3AED,
            gradientEnd = 0xFFEC4899,
            gradientAngle = 155f,
            grainAmount = 0.10f,
            vignetteAmount = 0.30f
        ),
        layers = listOf(
            ShapeLayer(
                id = "st_ring_top",
                name = "Accent Ring",
                x = 680f,
                y = 140f,
                width = 320f,
                height = 320f,
                shapeKind = ShapeKind.CIRCLE,
                fillEnabled = false,
                strokeColor = 0x55FFFFFF,
                strokeWidth = 10f
            ),
            TextLayer(
                id = "st_top_pill",
                name = "Drop Pill",
                x = 310f,
                y = 190f,
                width = 460f,
                height = 78f,
                text = "NEW COLLECTION LIVE",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 26f,
                textColor = 0xFFFFFFFF,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.14f,
                badgeBgColor = 0x44000000,
                badgeCornerRadius = 99f,
                badgePadding = 18f
            ),
            ShapeLayer(
                id = "st_glass_card",
                name = "Showcase Card",
                x = 92f,
                y = 430f,
                width = 896f,
                height = 980f,
                shapeKind = ShapeKind.ROUNDED_RECT,
                fillColor = 0xCC0F1020,
                strokeColor = 0x44FFFFFF,
                strokeWidth = 3f,
                cornerRadius = 40f,
                shadowEnabled = true,
                shadowColor = 0x66000000,
                shadowBlur = 36f
            ),
            TextLayer(
                id = "st_headline",
                name = "Launch Headline",
                x = 140f,
                y = 540f,
                width = 800f,
                height = 380f,
                text = "ELEVATE\nYOUR\nSTYLE",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 126f,
                textColor = 0xFFFFFFFF,
                fillSpec = FillSpec(
                    mode = FillMode.GRADIENT,
                    solidColor = 0xFFFFFFFF,
                    gradientType = GradientType.LINEAR,
                    gradientAngle = 120f,
                    gradientStops = listOf(
                        GradientStop(0xFFFFFFFF, 0f),
                        GradientStop(0xFFF9A8D4, 1f)
                    )
                ),
                alignment = TextAlignOption.CENTER,
                lineHeightMultiplier = 0.94f
            ),
            TextLayer(
                id = "st_desc",
                name = "Body Copy",
                x = 160f,
                y = 995f,
                width = 760f,
                height = 170f,
                text = "CRAFTED FOR CREATORS & BRANDS.\nLIMITED EDITION DROPPING TONIGHT AT 8 PM.",
                fontStyle = FontStylePreset.GEOMETRIC_SANS,
                fontSize = 30f,
                textColor = 0xFFE2E8F0,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.06f,
                lineHeightMultiplier = 1.55f
            ),
            TextLayer(
                id = "st_cta",
                name = "Link CTA",
                x = 260f,
                y = 1220f,
                width = 560f,
                height = 102f,
                text = "TAP LINK TO EXPLORE  ↗",
                fontStyle = FontStylePreset.DISPLAY_BOLD,
                fontSize = 30f,
                textColor = 0xFF1E1038,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.08f,
                badgeBgColor = 0xFFFFFFFF,
                badgeCornerRadius = 99f,
                badgePadding = 22f
            ),
            TextLayer(
                id = "st_handle",
                name = "Brand Handle",
                x = 240f,
                y = 1680f,
                width = 600f,
                height = 70f,
                text = "@YOURBRANDSTUDIO",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 30f,
                textColor = 0xE6FFFFFF,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.18f
            )
        )
    )

    private fun buildGrandOpeningFlyer(): PosterDocument = PosterDocument(
        id = "tpl_grand_opening",
        title = "Grand Opening",
        width = 1080,
        height = 1440,
        background = PosterBackground(
            type = BackgroundType.GRADIENT,
            gradientStart = 0xFF0A142E,
            gradientMid = 0xFF172554,
            gradientEnd = 0xFF070C1C,
            gradientAngle = 140f,
            grainAmount = 0.12f,
            vignetteAmount = 0.42f
        ),
        layers = listOf(
            ShapeLayer(
                id = "go_frame",
                name = "Gold Frame",
                x = 58f,
                y = 58f,
                width = 964f,
                height = 1324f,
                shapeKind = ShapeKind.RECTANGLE,
                fillEnabled = false,
                strokeColor = 0xFFD4AF37,
                strokeWidth = 4f
            ),
            ShapeLayer(
                id = "go_seal",
                name = "VIP Seal",
                x = 450f,
                y = 128f,
                width = 180f,
                height = 180f,
                shapeKind = ShapeKind.BADGE_SEAL,
                fillColor = 0xFFD4AF37
            ),
            TextLayer(
                id = "go_seal_txt",
                name = "VIP Text",
                x = 468f,
                y = 184f,
                width = 144f,
                height = 72f,
                text = "VIP\nINVITE",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 28f,
                textColor = 0xFF0A142E,
                alignment = TextAlignOption.CENTER,
                lineHeightMultiplier = 0.96f
            ),
            TextLayer(
                id = "go_title",
                name = "Main Headline",
                x = 96f,
                y = 390f,
                width = 888f,
                height = 310f,
                text = "GRAND\nOPENING",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                fontSize = 132f,
                textColor = 0xFFF6E27A,
                fillSpec = FillSpec(
                    mode = FillMode.GRADIENT,
                    solidColor = 0xFFF6E27A,
                    gradientType = GradientType.LINEAR,
                    gradientAngle = 130f,
                    gradientStops = listOf(
                        GradientStop(0xFFFFF4B8, 0f),
                        GradientStop(0xFFD4AF37, 0.5f),
                        GradientStop(0xFFA16207, 1f)
                    )
                ),
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.08f,
                lineHeightMultiplier = 0.95f,
                shadowEnabled = true,
                shadowBlur = 22f
            ),
            TextLayer(
                id = "go_brand",
                name = "Business Name",
                x = 120f,
                y = 740f,
                width = 840f,
                height = 96f,
                text = "AURA BOUTIQUE & STUDIO",
                fontStyle = FontStylePreset.DISPLAY_BOLD,
                fontSize = 42f,
                textColor = 0xFFFFFFFF,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.18f
            ),
            ShapeLayer(
                id = "go_info_box",
                name = "Event Card",
                x = 120f,
                y = 900f,
                width = 840f,
                height = 290f,
                shapeKind = ShapeKind.ROUNDED_RECT,
                fillColor = 0x26D4AF37,
                strokeColor = 0x88D4AF37,
                strokeWidth = 2f,
                cornerRadius = 22f
            ),
            TextLayer(
                id = "go_details",
                name = "Date & Location",
                x = 156f,
                y = 950f,
                width = 768f,
                height = 190f,
                text = "SUNDAY, 15 DECEMBER  •  11:00 AM\n24 PARK AVENUE, CENTRAL PLAZA\nFLAT 20% INAUGURAL DISCOUNT",
                fontStyle = FontStylePreset.GEOMETRIC_SANS,
                fontSize = 30f,
                textColor = 0xFFF8FAFC,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.08f,
                lineHeightMultiplier = 1.55f
            ),
            TextLayer(
                id = "go_rsvp",
                name = "Contact Footer",
                x = 180f,
                y = 1255f,
                width = 720f,
                height = 68f,
                text = "RSVP: +91 98765 43210  •  ALL ARE WELCOME",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 24f,
                textColor = 0xFFD4AF37,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.10f
            )
        )
    )

    private fun buildBirthdayCelebration(): PosterDocument = PosterDocument(
        id = "tpl_birthday_bash",
        title = "Happy Birthday",
        width = 1080,
        height = 1080,
        background = PosterBackground(
            type = BackgroundType.PATTERN,
            patternKind = PatternKind.CONFETTI,
            patternColor1 = 0xFFF59E0B,
            patternColor2 = 0xFF1E1B4B,
            patternScale = 1.45f,
            grainAmount = 0.06f,
            vignetteAmount = 0.45f
        ),
        layers = listOf(
            ShapeLayer(
                id = "bday_card",
                name = "Celebration Card",
                x = 96f,
                y = 96f,
                width = 888f,
                height = 888f,
                shapeKind = ShapeKind.ROUNDED_RECT,
                fillColor = 0xEC16133B,
                strokeColor = 0xFFF59E0B,
                strokeWidth = 6f,
                cornerRadius = 36f,
                shadowEnabled = true,
                shadowColor = 0x77000000,
                shadowBlur = 30f
            ),
            TextLayer(
                id = "bday_eyebrow",
                name = "Party Pill",
                x = 320f,
                y = 165f,
                width = 440f,
                height = 72f,
                text = "★  YOU'RE INVITED  ★",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 26f,
                textColor = 0xFF1E1B4B,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.14f,
                badgeBgColor = 0xFFFACC15,
                badgeCornerRadius = 99f,
                badgePadding = 16f
            ),
            TextLayer(
                id = "bday_title",
                name = "Birthday Title",
                x = 136f,
                y = 290f,
                width = 808f,
                height = 290f,
                text = "HAPPY\nBIRTHDAY!",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 116f,
                textColor = 0xFFFDE047,
                fillSpec = FillSpec(
                    mode = FillMode.GRADIENT,
                    solidColor = 0xFFFDE047,
                    gradientType = GradientType.LINEAR,
                    gradientAngle = 120f,
                    gradientStops = listOf(
                        GradientStop(0xFFFEF08A, 0f),
                        GradientStop(0xFFF59E0B, 0.55f),
                        GradientStop(0xFFEC4899, 1f)
                    )
                ),
                alignment = TextAlignOption.CENTER,
                lineHeightMultiplier = 0.96f,
                shadowEnabled = true,
                shadowBlur = 22f
            ),
            TextLayer(
                id = "bday_name",
                name = "Honoree Name",
                x = 160f,
                y = 615f,
                width = 760f,
                height = 96f,
                text = "CELEBRATING ANANYA'S 25TH",
                fontStyle = FontStylePreset.DISPLAY_BOLD,
                fontSize = 38f,
                textColor = 0xFFFFFFFF,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.10f
            ),
            TextLayer(
                id = "bday_details",
                name = "Party Info",
                x = 160f,
                y = 755f,
                width = 760f,
                height = 140f,
                text = "SATURDAY 20 NOV  •  8:00 PM\nSKYLINE LOUNGE  •  CAKE & MUSIC",
                fontStyle = FontStylePreset.GEOMETRIC_SANS,
                fontSize = 28f,
                textColor = 0xFFC7D2FE,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.08f,
                lineHeightMultiplier = 1.55f
            )
        )
    )

    private fun buildGoldCertificate(): PosterDocument = PosterDocument(
        id = "tpl_gold_certificate",
        title = "Gold Certificate",
        width = 1440,
        height = 1080,
        background = PosterBackground(
            type = BackgroundType.GRADIENT,
            gradientStart = 0xFFFFFDF7,
            gradientMid = 0xFFF7F0E0,
            gradientEnd = 0xFFEADBC0,
            gradientAngle = 140f,
            grainAmount = 0.10f,
            vignetteAmount = 0.15f
        ),
        layers = listOf(
            TextLayer(
                id = "cert_text_frame",
                name = "Ornamental Text Frame",
                x = 24f,
                y = 24f,
                width = 1392f,
                height = 1032f,
                text = "★  EXCELLENCE  ★",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                fontSize = 54f,
                textColor = 0xFF9A6B1E,
                alignment = TextAlignOption.CENTER,
                bold = true,
                repeatFrame = ImageRepeatFrame(
                    enabled = true,
                    thickness = 52f,
                    gap = 18f,
                    edgeDistance = 24f,
                    flipInside = false,
                    cornerRadius = 12f
                )
            ),
            ShapeLayer(
                id = "cert_inner_frame",
                name = "Inner Border",
                x = 96f,
                y = 96f,
                width = 1248f,
                height = 888f,
                shapeKind = ShapeKind.RECTANGLE,
                fillEnabled = false,
                strokeColor = 0xFF1E293B,
                strokeWidth = 3f
            ),
            TextLayer(
                id = "cert_title",
                name = "Certificate Title",
                x = 180f,
                y = 152f,
                width = 1080f,
                height = 124f,
                text = "CERTIFICATE OF EXCELLENCE",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                fontSize = 64f,
                textColor = 0xFF1E293B,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.12f,
                bold = true
            ),
            TextLayer(
                id = "cert_sub",
                name = "Presented To",
                x = 240f,
                y = 290f,
                width = 960f,
                height = 60f,
                text = "PROUDLY PRESENTED TO",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 26f,
                textColor = 0xFF9A6B1E,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.22f
            ),
            TextLayer(
                id = "cert_recipient",
                name = "Recipient Name",
                x = 180f,
                y = 376f,
                width = 1080f,
                height = 140f,
                text = "REHAN AHMED",
                fontStyle = FontStylePreset.SERIF_ITALIC,
                fontSize = 98f,
                textColor = 0xFF0F172A,
                alignment = TextAlignOption.CENTER
            ),
            ShapeLayer(
                id = "cert_name_line",
                name = "Name Underline",
                x = 390f,
                y = 530f,
                width = 660f,
                height = 4f,
                shapeKind = ShapeKind.DIVIDER_LINE,
                fillColor = 0xFFB8862D
            ),
            TextLayer(
                id = "cert_body",
                name = "Citation",
                x = 220f,
                y = 568f,
                width = 1000f,
                height = 128f,
                text = "IN RECOGNITION OF OUTSTANDING CREATIVITY, DEDICATION,\nAND ACHIEVEMENT IN GRAPHIC DESIGN & VISUAL ARTS.",
                fontStyle = FontStylePreset.GEOMETRIC_SANS,
                fontSize = 27f,
                textColor = 0xFF334155,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.08f,
                lineHeightMultiplier = 1.55f
            ),
            ShapeLayer(
                id = "cert_seal",
                name = "Gold Seal",
                x = 640f,
                y = 735f,
                width = 160f,
                height = 160f,
                shapeKind = ShapeKind.BADGE_SEAL,
                fillColor = 0xFFD4AF37
            ),
            TextLayer(
                id = "cert_seal_year",
                name = "Seal Year",
                x = 660f,
                y = 786f,
                width = 120f,
                height = 58f,
                text = "2026",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 30f,
                textColor = 0xFF1E293B,
                alignment = TextAlignOption.CENTER
            ),
            TextLayer(
                id = "cert_sig_left",
                name = "Date Signature",
                x = 190f,
                y = 815f,
                width = 340f,
                height = 76f,
                text = "__________________\nDATE OF AWARD",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 22f,
                textColor = 0xFF475569,
                alignment = TextAlignOption.CENTER,
                lineHeightMultiplier = 1.45f
            ),
            TextLayer(
                id = "cert_sig_right",
                name = "Director Signature",
                x = 910f,
                y = 815f,
                width = 340f,
                height = 76f,
                text = "__________________\nPROGRAM DIRECTOR",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 22f,
                textColor = 0xFF475569,
                alignment = TextAlignOption.CENTER,
                lineHeightMultiplier = 1.45f
            )
        )
    )

    private fun buildPodcastLiveShow(): PosterDocument = PosterDocument(
        id = "tpl_podcast_live",
        title = "Podcast Live",
        width = 1080,
        height = 1080,
        background = PosterBackground(
            type = BackgroundType.GRADIENT,
            gradientStart = 0xFF090D16,
            gradientMid = 0xFF0F2942,
            gradientEnd = 0xFF064E3B,
            gradientAngle = 135f,
            grainAmount = 0.12f,
            vignetteAmount = 0.40f
        ),
        layers = listOf(
            ShapeLayer(
                id = "pod_ring",
                name = "Studio Ring",
                x = 640f,
                y = 90f,
                width = 360f,
                height = 360f,
                shapeKind = ShapeKind.CIRCLE,
                fillEnabled = false,
                strokeColor = 0x4406B6D4,
                strokeWidth = 14f
            ),
            TextLayer(
                id = "pod_live_pill",
                name = "Live Indicator",
                x = 84f,
                y = 92f,
                width = 290f,
                height = 72f,
                text = "●  LIVE EPISODE",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 26f,
                textColor = 0xFFFFFFFF,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.10f,
                badgeBgColor = 0xFFE11D48,
                badgeCornerRadius = 99f,
                badgePadding = 16f
            ),
            TextLayer(
                id = "pod_ep_num",
                name = "Episode Number",
                x = 84f,
                y = 265f,
                width = 540f,
                height = 68f,
                text = "EPISODE #42  •  DESIGN TALKS",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 28f,
                textColor = 0xFF38BDF8,
                alignment = TextAlignOption.LEFT,
                letterSpacing = 0.14f
            ),
            TextLayer(
                id = "pod_headline",
                name = "Episode Title",
                x = 84f,
                y = 355f,
                width = 912f,
                height = 360f,
                text = "BUILDING\nCREATIVE\nBRANDS",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 114f,
                textColor = 0xFFFFFFFF,
                alignment = TextAlignOption.LEFT,
                lineHeightMultiplier = 0.94f,
                shadowEnabled = true,
                shadowBlur = 24f
            ),
            ShapeLayer(
                id = "pod_bar",
                name = "Accent Divider",
                x = 84f,
                y = 775f,
                width = 240f,
                height = 8f,
                shapeKind = ShapeKind.DIVIDER_LINE,
                fillColor = 0xFF06B6D4
            ),
            TextLayer(
                id = "pod_footer",
                name = "Host & Schedule",
                x = 84f,
                y = 825f,
                width = 912f,
                height = 140f,
                text = "HOSTED BY KABIR SHAH\nFRIDAY 9:00 PM  •  SPOTIFY & YOUTUBE",
                fontStyle = FontStylePreset.GEOMETRIC_SANS,
                fontSize = 32f,
                textColor = 0xFFCBD5E1,
                alignment = TextAlignOption.LEFT,
                letterSpacing = 0.08f,
                lineHeightMultiplier = 1.5f
            )
        )
    )

    private fun buildRestaurantSpecial(): PosterDocument = PosterDocument(
        id = "tpl_chef_special",
        title = "Chef's Special",
        width = 1080,
        height = 1350,
        background = PosterBackground(
            type = BackgroundType.GRADIENT,
            gradientStart = 0xFF1C1410,
            gradientMid = 0xFF5C220D,
            gradientEnd = 0xFF120B08,
            gradientAngle = 145f,
            grainAmount = 0.14f,
            vignetteAmount = 0.45f
        ),
        layers = listOf(
            ShapeLayer(
                id = "food_frame",
                name = "Warm Gold Border",
                x = 54f,
                y = 54f,
                width = 972f,
                height = 1242f,
                shapeKind = ShapeKind.ROUNDED_RECT,
                fillEnabled = false,
                strokeColor = 0x88F59E0B,
                strokeWidth = 4f,
                cornerRadius = 24f
            ),
            TextLayer(
                id = "food_eyebrow",
                name = "Kitchen Tag",
                x = 180f,
                y = 120f,
                width = 720f,
                height = 68f,
                text = "THE SPICE HOUSE  •  WEEKEND MENU",
                fontStyle = FontStylePreset.TECH_MONO,
                fontSize = 26f,
                textColor = 0xFFF59E0B,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.16f
            ),
            TextLayer(
                id = "food_headline",
                name = "Dish Title",
                x = 96f,
                y = 230f,
                width = 888f,
                height = 290f,
                text = "CHEF'S\nSPECIAL\nBIRYANI",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                fontSize = 112f,
                textColor = 0xFFFFF8EB,
                alignment = TextAlignOption.CENTER,
                lineHeightMultiplier = 0.95f,
                shadowEnabled = true,
                shadowBlur = 24f
            ),
            ShapeLayer(
                id = "food_price_burst",
                name = "Price Badge",
                x = 415f,
                y = 620f,
                width = 250f,
                height = 250f,
                shapeKind = ShapeKind.STARBURST_12,
                fillColor = 0xFFF59E0B
            ),
            TextLayer(
                id = "food_price_txt",
                name = "Price Text",
                x = 435f,
                y = 690f,
                width = 210f,
                height = 110f,
                text = "ONLY\n₹299",
                fontStyle = FontStylePreset.HEAVY_BLACK,
                fontSize = 48f,
                textColor = 0xFF1C1410,
                alignment = TextAlignOption.CENTER,
                lineHeightMultiplier = 0.96f
            ),
            TextLayer(
                id = "food_desc",
                name = "Menu Description",
                x = 130f,
                y = 945f,
                width = 820f,
                height = 140f,
                text = "SLOW-COOKED SAFFRON BASMATI  •  ROYAL SPICES\nSERVED WITH MINT RAITA & SALAN",
                fontStyle = FontStylePreset.GEOMETRIC_SANS,
                fontSize = 28f,
                textColor = 0xFFFDE68A,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.08f,
                lineHeightMultiplier = 1.55f
            ),
            TextLayer(
                id = "food_cta",
                name = "Order Pill",
                x = 240f,
                y = 1135f,
                width = 600f,
                height = 88f,
                text = "ORDER NOW: +91 98765 00000",
                fontStyle = FontStylePreset.DISPLAY_BOLD,
                fontSize = 28f,
                textColor = 0xFF1C1410,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.08f,
                badgeBgColor = 0xFFF59E0B,
                badgeCornerRadius = 99f,
                badgePadding = 18f
            )
        )
    )

    private fun buildUrduShayariPoster(): PosterDocument = PosterDocument(
        id = "tpl_urdu_shayari",
        title = "Urdu Shayari",
        width = 1080,
        height = 1350,
        background = PosterBackground(
            type = BackgroundType.GRADIENT,
            gradientType = GradientType.RADIAL,
            gradientStart = 0xFF3F0718,
            gradientMid = 0xFF210718,
            gradientEnd = 0xFF09040C,
            gradientAngle = 140f,
            grainAmount = 0.12f,
            vignetteAmount = 0.42f,
            jaaliEnabled = true,
            jaaliKind = PatternKind.ARABESQUE,
            jaaliColor = 0xFFD4AF37,
            jaaliOpacity = 0.22f,
            jaaliScale = 1.45f,
            jaaliFadeMode = JaaliFadeMode.CENTER_FADE,
            jaaliBlendMode = LayerBlendMode.NORMAL
        ),
        layers = listOf(
            ShapeLayer(
                id = "shy_arch_outer",
                name = "Royal Arch Frame",
                x = 110f,
                y = 95f,
                width = 860f,
                height = 1160f,
                shapeKind = ShapeKind.MIHRAB_ARCH,
                fillColor = 0x66120610,
                strokeColor = 0xFFD4AF37,
                strokeWidth = 5f
            ),
            ShapeLayer(
                id = "shy_star",
                name = "Top Medallion",
                x = 485f,
                y = 210f,
                width = 110f,
                height = 110f,
                shapeKind = ShapeKind.OCTAGON_STAR,
                fillColor = 0xFFD4AF37
            ),
            TextLayer(
                id = "shy_couplet",
                name = "Urdu Shayari",
                x = 150f,
                y = 420f,
                width = 780f,
                height = 440f,
                text = "خودی کو کر بلند اتنا\nکہ ہر تقدیر سے پہلے",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                customFontName = "asset:fonts/urdu/Gulzar_Nastaliq.ttf",
                fontSize = 86f,
                textColor = 0xFFFFF8E7,
                fillSpec = FillSpec(
                    mode = FillMode.GRADIENT,
                    solidColor = 0xFFFFF8E7,
                    gradientType = GradientType.LINEAR,
                    gradientAngle = 120f,
                    gradientStops = listOf(
                        GradientStop(0xFFFFFDF5, 0f),
                        GradientStop(0xFFF6E27A, 0.65f),
                        GradientStop(0xFFD4AF37, 1f)
                    )
                ),
                alignment = TextAlignOption.CENTER,
                isRtl = true,
                lineHeightMultiplier = 1.75f,
                shadowEnabled = true,
                shadowColor = 0xCC000000,
                shadowOffsetY = 10f,
                shadowBlur = 22f
            ),
            TextLayer(
                id = "shy_ornament",
                name = "Ornament",
                x = 240f,
                y = 895f,
                width = 600f,
                height = 70f,
                text = "❖  ───  ✦  ───  ❖",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                fontSize = 36f,
                textColor = 0xFFD4AF37,
                alignment = TextAlignOption.CENTER
            ),
            TextLayer(
                id = "shy_poet",
                name = "Poet Name",
                x = 210f,
                y = 995f,
                width = 660f,
                height = 120f,
                text = "علامہ اقبال",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                customFontName = "asset:fonts/urdu/Noto_Nastaliq_Urdu.ttf",
                fontSize = 54f,
                textColor = 0xFFF3E2C3,
                alignment = TextAlignOption.CENTER,
                isRtl = true
            )
        )
    )

    private fun buildJummahRoyalUrdu(): PosterDocument = PosterDocument(
        id = "tpl_jummah_royal_urdu",
        title = "Jummah Royal",
        width = 1080,
        height = 1440,
        background = PosterBackground(
            type = BackgroundType.GRADIENT,
            gradientType = GradientType.RADIAL,
            gradientStart = 0xFF0A4D3C,
            gradientMid = 0xFF052E24,
            gradientEnd = 0xFF021410,
            gradientAngle = 135f,
            grainAmount = 0.08f,
            vignetteAmount = 0.38f,
            jaaliEnabled = true,
            jaaliKind = PatternKind.ISLAMIC_STAR,
            jaaliColor = 0xFFF6E27A,
            jaaliOpacity = 0.26f,
            jaaliScale = 1.50f,
            jaaliFadeMode = JaaliFadeMode.FULL,
            jaaliBlendMode = LayerBlendMode.SOFT_LIGHT
        ),
        layers = listOf(
            ShapeLayer(
                id = "jum_arch_card",
                name = "Emerald Mihrab",
                x = 96f,
                y = 96f,
                width = 888f,
                height = 1248f,
                shapeKind = ShapeKind.MIHRAB_ARCH,
                fillColor = 0xAA031E18,
                strokeColor = 0xFFD4AF37,
                strokeWidth = 6f,
                shadowEnabled = true,
                shadowColor = 0x88000000,
                shadowBlur = 30f
            ),
            TextLayer(
                id = "jum_bismillah",
                name = "Bismillah",
                x = 180f,
                y = 260f,
                width = 720f,
                height = 110f,
                text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                customFontName = "asset:fonts/urdu/Amiri_Quran.ttf",
                fontSize = 48f,
                textColor = 0xFFF6E27A,
                alignment = TextAlignOption.CENTER,
                isRtl = true
            ),
            TextLayer(
                id = "jum_title",
                name = "Jummah Calligraphy",
                x = 130f,
                y = 480f,
                width = 820f,
                height = 290f,
                text = "جمعہ مبارک",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                customFontName = "asset:fonts/urdu/Aref_Ruqaa_Bold.ttf",
                fontSize = 148f,
                textColor = 0xFFF6E27A,
                fillSpec = FillSpec(
                    mode = FillMode.GRADIENT,
                    solidColor = 0xFFF6E27A,
                    gradientType = GradientType.LINEAR,
                    gradientAngle = 120f,
                    gradientStops = listOf(
                        GradientStop(0xFFFFF8C9, 0f),
                        GradientStop(0xFFD4AF37, 0.55f),
                        GradientStop(0xFF9A6B1E, 1f)
                    )
                ),
                borders = listOf(TextBorder(0xFF021612, 6f)),
                alignment = TextAlignOption.CENTER,
                isRtl = true,
                shadowEnabled = true,
                shadowColor = 0xCC000000,
                shadowOffsetY = 12f,
                shadowBlur = 24f
            ),
            TextLayer(
                id = "jum_dua",
                name = "Urdu Dua",
                x = 160f,
                y = 835f,
                width = 760f,
                height = 210f,
                text = "اللہ تعالیٰ آپ کے گھر میں\nرحمت، برکت اور سکون عطا فرمائے",
                fontStyle = FontStylePreset.EDITORIAL_SERIF,
                customFontName = "asset:fonts/urdu/Gulzar_Nastaliq.ttf",
                fontSize = 52f,
                textColor = 0xFFE6F4EE,
                alignment = TextAlignOption.CENTER,
                isRtl = true,
                lineHeightMultiplier = 1.8f
            ),
            ShapeLayer(
                id = "jum_ribbon",
                name = "Gold Ribbon",
                x = 240f,
                y = 1125f,
                width = 600f,
                height = 84f,
                shapeKind = ShapeKind.RIBBON_BANNER,
                fillColor = 0xFFD4AF37
            ),
            TextLayer(
                id = "jum_ribbon_txt",
                name = "Ribbon Caption",
                x = 270f,
                y = 1143f,
                width = 540f,
                height = 56f,
                text = "REMEMBER IN YOUR PRAYERS",
                fontStyle = FontStylePreset.DISPLAY_BOLD,
                customFontName = "asset:fonts/english/Montserrat_ExtraBold.ttf",
                fontSize = 24f,
                textColor = 0xFF031E18,
                alignment = TextAlignOption.CENTER,
                letterSpacing = 0.12f
            )
        )
    )
}
