package com.formastudio.poster.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

data class StudioPalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val card: Color,
    val cardElevated: Color,
    val border: Color,
    val accent: Color,
    val accentSoft: Color,
    val gold: Color,
    val danger: Color,
    val success: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color
)

val DarkStudioPalette = StudioPalette(
    isDark = true,
    bg = Color(0xFF0D0E12),
    surface = Color(0xFF141720),
    card = Color(0xFF1B1F2C),
    cardElevated = Color(0xFF232838),
    border = Color(0xFF2A3042),
    accent = Color(0xFF2563EB),
    accentSoft = Color(0x332563EB),
    gold = Color(0xFFF59E0B),
    danger = Color(0xFFEF4444),
    success = Color(0xFF10B981),
    textPrimary = Color(0xFFF4F6FA),
    textSecondary = Color(0xFFA0AEC0),
    textMuted = Color(0xFF6B7280)
)

val LightStudioPalette = StudioPalette(
    isDark = false,
    bg = Color(0xFFECEFF5),
    surface = Color(0xFFFFFFFF),
    card = Color(0xFFF4F6FA),
    cardElevated = Color(0xFFE7ECF4),
    border = Color(0xFFD5DCE8),
    accent = Color(0xFF2563EB),
    accentSoft = Color(0x1F2563EB),
    gold = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    success = Color(0xFF059669),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B)
)

val LocalStudioColors = staticCompositionLocalOf { DarkStudioPalette }

object StudioColors {
    val Bg: Color @Composable @ReadOnlyComposable get() = LocalStudioColors.current.bg
    val Surface: Color @Composable @ReadOnlyComposable get() = LocalStudioColors.current.surface
    val Card: Color @Composable @ReadOnlyComposable get() = LocalStudioColors.current.card
    val CardElevated: Color @Composable @ReadOnlyComposable get() = LocalStudioColors.current.cardElevated
    val Border: Color @Composable @ReadOnlyComposable get() = LocalStudioColors.current.border
    val Accent: Color @Composable @ReadOnlyComposable get() = LocalStudioColors.current.accent
    val AccentSoft: Color @Composable @ReadOnlyComposable get() = LocalStudioColors.current.accentSoft
    val Gold: Color @Composable @ReadOnlyComposable get() = LocalStudioColors.current.gold
    val Danger: Color @Composable @ReadOnlyComposable get() = LocalStudioColors.current.danger
    val Success: Color @Composable @ReadOnlyComposable get() = LocalStudioColors.current.success
    val TextPrimary: Color @Composable @ReadOnlyComposable get() = LocalStudioColors.current.textPrimary
    val TextSecondary: Color @Composable @ReadOnlyComposable get() = LocalStudioColors.current.textSecondary
    val TextMuted: Color @Composable @ReadOnlyComposable get() = LocalStudioColors.current.textMuted
}

private val FormaDarkScheme = darkColorScheme(
    primary = DarkStudioPalette.accent,
    onPrimary = Color.White,
    secondary = DarkStudioPalette.gold,
    onSecondary = Color(0xFF121212),
    background = DarkStudioPalette.bg,
    onBackground = DarkStudioPalette.textPrimary,
    surface = DarkStudioPalette.surface,
    onSurface = DarkStudioPalette.textPrimary,
    surfaceVariant = DarkStudioPalette.card,
    onSurfaceVariant = DarkStudioPalette.textSecondary,
    outline = DarkStudioPalette.border,
    error = DarkStudioPalette.danger
)

private val FormaLightScheme = lightColorScheme(
    primary = LightStudioPalette.accent,
    onPrimary = Color.White,
    secondary = LightStudioPalette.gold,
    onSecondary = Color.White,
    background = LightStudioPalette.bg,
    onBackground = LightStudioPalette.textPrimary,
    surface = LightStudioPalette.surface,
    onSurface = LightStudioPalette.textPrimary,
    surfaceVariant = LightStudioPalette.card,
    onSurfaceVariant = LightStudioPalette.textSecondary,
    outline = LightStudioPalette.border,
    error = LightStudioPalette.danger
)

@Composable
fun resolveDarkTheme(mode: AppThemeMode): Boolean = when (mode) {
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    AppThemeMode.LIGHT -> false
    AppThemeMode.DARK -> true
}

@Composable
fun FormaStudioTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = resolveDarkTheme(themeMode)
    val palette = if (isDark) DarkStudioPalette else LightStudioPalette
    val colorScheme = if (isDark) FormaDarkScheme else FormaLightScheme

    CompositionLocalProvider(LocalStudioColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
