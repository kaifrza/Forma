package com.formastudio.poster.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object StudioColors {
    val Bg = Color(0xFF0D0E12)
    val Surface = Color(0xFF141720)
    val Card = Color(0xFF1B1F2C)
    val CardElevated = Color(0xFF232838)
    val Border = Color(0xFF2A3042)
    val Accent = Color(0xFF2563EB)
    val AccentSoft = Color(0x332563EB)
    val Gold = Color(0xFFF59E0B)
    val Danger = Color(0xFFEF4444)
    val Success = Color(0xFF10B981)
    val TextPrimary = Color(0xFFF4F6FA)
    val TextSecondary = Color(0xFFA0AEC0)
    val TextMuted = Color(0xFF6B7280)
}

private val FormaDarkScheme = darkColorScheme(
    primary = StudioColors.Accent,
    onPrimary = Color.White,
    secondary = StudioColors.Gold,
    onSecondary = Color(0xFF121212),
    background = StudioColors.Bg,
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.Surface,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.Card,
    onSurfaceVariant = StudioColors.TextSecondary,
    outline = StudioColors.Border,
    error = StudioColors.Danger
)

@Composable
fun FormaStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FormaDarkScheme,
        content = content
    )
}
