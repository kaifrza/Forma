package com.formastudio.poster.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.formastudio.poster.data.StudioPrefsStore
import com.formastudio.poster.ui.theme.StudioColors
import java.util.Locale
import kotlin.math.roundToInt

/**
 * CompositionLocal hook allowing any color picker anywhere in the studio
 * to launch the live Canvas Eyedropper (11×11 magnifier loupe, F-58).
 */
val LocalCanvasEyedropperTrigger = staticCompositionLocalOf<(((Long) -> Unit) -> Unit)?> { null }

object RecentColorsStore {
    val recentColors = mutableStateListOf<Long>()

    fun record(argb: Long) {
        recentColors.remove(argb)
        recentColors.add(0, argb)
        while (recentColors.size > 10) {
            recentColors.removeAt(recentColors.lastIndex)
        }
    }
}

private enum class ColorPickerTab(val label: String) {
    SPECTRUM("Spectrum"),
    SWATCHES("Swatches"),
    RGB("RGB")
}

private val designerSwatchRows: List<List<Long>> = listOf(
    // Neutrals & Papers
    listOf(0xFFFFFFFF, 0xFFF5F3EF, 0xFFE5E0D8, 0xFFC7C2BA, 0xFF9CA3AF, 0xFF6B7280, 0xFF4B5563, 0xFF27272A, 0xFF141417, 0xFF000000),
    // Royal Golds & Warm Terracotta
    listOf(0xFFFFF8E1, 0xFFFFE082, 0xFFFACC15, 0xFFEAB308, 0xFFD9A441, 0xFFC69214, 0xFFB45309, 0xFF92400E, 0xFF78350F, 0xFF451A03),
    // Coral, Crimson & Editorial Red
    listOf(0xFFFFE4E6, 0xFFFDA4AF, 0xFFFB7185, 0xFFF43F5E, 0xFFEF4444, 0xFFDC2626, 0xFFB91C1C, 0xFF991B1B, 0xFF7F1D1D, 0xFF4C0519),
    // Sage, Emerald & Forest
    listOf(0xFFECFDF5, 0xFFA7F3D0, 0xFF6EE7B7, 0xFF34D399, 0xFF10B981, 0xFF059669, 0xFF047857, 0xFF065F46, 0xFF064E3B, 0xFF022C22),
    // Sky, Cobalt & Midnight Navy
    listOf(0xFFE0F2FE, 0xFF7DD3FC, 0xFF38BDF8, 0xFF0EA5E9, 0xFF3B82F6, 0xFF2563EB, 0xFF1D4ED8, 0xFF1E3A8A, 0xFF172554, 0xFF0B1120),
    // Lavender, Violet & Magenta
    listOf(0xFFF3E8FF, 0xFFD8B4FE, 0xFFC084FC, 0xFFA855F7, 0xFF8B5CF6, 0xFF7C3AED, 0xFF6D28D9, 0xFFDB2777, 0xFF9D174D, 0xFF3B0764)
)

@Composable
fun CustomColorPickerDialog(
    initialColor: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val context = LocalContext.current
    val eyedropperTrigger = LocalCanvasEyedropperTrigger.current

    val initHsv = remember(initialColor) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColor.toInt(), it) }
    }
    var hue by remember(initialColor) { mutableFloatStateOf(initHsv[0]) }
    var sat by remember(initialColor) { mutableFloatStateOf(initHsv[1]) }
    var value by remember(initialColor) { mutableFloatStateOf(initHsv[2]) }
    var activeTab by remember { mutableStateOf(ColorPickerTab.SPECTRUM) }

    var savedColors by remember { mutableStateOf(StudioPrefsStore.loadSavedColors(context)) }
    var deleteSavedMode by remember { mutableStateOf(false) }

    fun currentArgb(): Long {
        val c = AndroidColor.HSVToColor(255, floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f)))
        return c.toLong() and 0xFFFFFFFFL
    }

    var hexInput by remember(initialColor) {
        mutableStateOf(String.format(Locale.US, "%06X", initialColor.toInt() and 0xFFFFFF))
    }

    fun syncHexFromHsv() {
        val c = AndroidColor.HSVToColor(255, floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f)))
        hexInput = String.format(Locale.US, "%06X", c and 0xFFFFFF)
    }

    fun applyArgb(argb: Long) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(argb.toInt(), hsv)
        if (hsv[1] > 0.005f) {
            hue = hsv[0]
        }
        sat = hsv[1]
        value = hsv[2]
        hexInput = String.format(Locale.US, "%06X", argb.toInt() and 0xFFFFFF)
    }

    fun applyRgb(r: Int, g: Int, b: Int) {
        val argb = (0xFF000000L or ((r.coerceIn(0, 255).toLong()) shl 16) or ((g.coerceIn(0, 255).toLong()) shl 8) or b.coerceIn(0, 255).toLong())
        applyArgb(argb)
    }

    val previewArgb = currentArgb()
    val rVal = AndroidColor.red(previewArgb.toInt())
    val gVal = AndroidColor.green(previewArgb.toInt())
    val bVal = AndroidColor.blue(previewArgb.toInt())

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = StudioColors.Surface,
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 420.dp)
                .border(1.dp, StudioColors.Border, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Row: Title + Eyedropper + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(StudioColors.AccentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = StudioColors.Accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "Color Studio",
                            color = StudioColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (eyedropperTrigger != null) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StudioColors.AccentSoft)
                                    .border(1.dp, StudioColors.Accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        onDismiss()
                                        eyedropperTrigger { sampled ->
                                            RecentColorsStore.record(sampled)
                                            onConfirm(sampled)
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Colorize,
                                    contentDescription = "Eyedropper",
                                    tint = StudioColors.Accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    "Pick",
                                    color = StudioColors.Accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(StudioColors.CardElevated)
                                .clickable { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = StudioColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Clean Segmented Mode Tabs: Spectrum | Swatches | RGB
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.CardElevated)
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    ColorPickerTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) StudioColors.Accent else Color.Transparent)
                                .clickable { activeTab = tab },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                color = if (selected) Color.White else StudioColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Active Tab Body
                when (activeTab) {
                    ColorPickerTab.SPECTRUM -> {
                        // 2D Interactive Saturation × Brightness Picker Box
                        SaturationBrightnessPanel(
                            hue = hue,
                            saturation = sat,
                            brightness = value,
                            pickedColor = Color(previewArgb),
                            onChange = { newSat, newVal ->
                                sat = newSat
                                value = newVal
                                syncHexFromHsv()
                            }
                        )

                        // Interactive Draggable Rainbow Hue Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HueSpectrumBar(
                                hue = hue,
                                onChange = { newHue ->
                                    hue = newHue
                                    syncHexFromHsv()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${hue.roundToInt()}°",
                                color = StudioColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(34.dp)
                            )
                        }

                        // Instant 7-step Tonal Harmony Strip for current hue
                        val tonalStrip = remember(hue, sat) {
                            val baseSat = sat.coerceAtLeast(0.25f)
                            listOf(
                                AndroidColor.HSVToColor(255, floatArrayOf(hue, (baseSat * 0.28f).coerceIn(0f, 1f), 0.99f)),
                                AndroidColor.HSVToColor(255, floatArrayOf(hue, (baseSat * 0.55f).coerceIn(0f, 1f), 0.96f)),
                                AndroidColor.HSVToColor(255, floatArrayOf(hue, (baseSat * 0.82f).coerceIn(0f, 1f), 0.90f)),
                                AndroidColor.HSVToColor(255, floatArrayOf(hue, baseSat, 0.78f)),
                                AndroidColor.HSVToColor(255, floatArrayOf(hue, baseSat, 0.60f)),
                                AndroidColor.HSVToColor(255, floatArrayOf(hue, (baseSat * 0.95f).coerceIn(0f, 1f), 0.40f)),
                                AndroidColor.HSVToColor(255, floatArrayOf(hue, (baseSat * 0.90f).coerceIn(0f, 1f), 0.22f))
                            ).map { it.toLong() and 0xFFFFFFFFL }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, StudioColors.Border, RoundedCornerShape(8.dp))
                        ) {
                            tonalStrip.forEach { shade ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(Color(shade))
                                        .clickable { applyArgb(shade) }
                                )
                            }
                        }
                    }

                    ColorPickerTab.SWATCHES -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            designerSwatchRows.forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    row.forEach { swatchArgb ->
                                        val isCurrent = (swatchArgb and 0xFFFFFFL) == (previewArgb and 0xFFFFFFL)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(Color(swatchArgb))
                                                .border(
                                                    width = if (isCurrent) 2.dp else 0.75.dp,
                                                    color = if (isCurrent) StudioColors.Accent else StudioColors.Border.copy(alpha = 0.6f),
                                                    shape = RoundedCornerShape(7.dp)
                                                )
                                                .clickable { applyArgb(swatchArgb) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isCurrent) {
                                                val lum = (0.299f * AndroidColor.red(swatchArgb.toInt()) +
                                                    0.587f * AndroidColor.green(swatchArgb.toInt()) +
                                                    0.114f * AndroidColor.blue(swatchArgb.toInt()))
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = if (lum > 155f) Color.Black else Color.White,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ColorPickerTab.RGB -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            RgbChannelGradientBar(
                                label = "Red",
                                value = rVal,
                                startColor = Color(0, gVal, bVal),
                                endColor = Color(255, gVal, bVal),
                                thumbColor = Color(previewArgb),
                                onChange = { applyRgb(it, gVal, bVal) }
                            )
                            RgbChannelGradientBar(
                                label = "Green",
                                value = gVal,
                                startColor = Color(rVal, 0, bVal),
                                endColor = Color(rVal, 255, bVal),
                                thumbColor = Color(previewArgb),
                                onChange = { applyRgb(rVal, it, bVal) }
                            )
                            RgbChannelGradientBar(
                                label = "Blue",
                                value = bVal,
                                startColor = Color(rVal, gVal, 0),
                                endColor = Color(rVal, gVal, 255),
                                thumbColor = Color(previewArgb),
                                onChange = { applyRgb(rVal, gVal, it) }
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StudioColors.CardElevated)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("H ${hue.roundToInt()}°", color = StudioColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("S ${(sat * 100f).roundToInt()}%", color = StudioColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("V ${(value * 100f).roundToInt()}%", color = StudioColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("RGB $rVal,$gVal,$bVal", color = StudioColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Old vs New Split Swatch + HEX Input + Quick Save Bookmark
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Split Compare Swatch (Tap Left = Revert to Original)
                    Row(
                        modifier = Modifier
                            .width(74.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.5.dp, StudioColors.Border, RoundedCornerShape(12.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color(initialColor))
                                .clickable { applyArgb(initialColor) },
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Text(
                                text = "Old",
                                color = if (isLightColor(initialColor)) Color.Black.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.8f),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color(previewArgb)),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Text(
                                text = "New",
                                color = if (isLightColor(previewArgb)) Color.Black.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.8f),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            val cleaned = raw.uppercase(Locale.US).filter { it in "0123456789ABCDEF" }.take(6)
                            hexInput = cleaned
                            if (cleaned.length == 6) {
                                runCatching {
                                    val parsed = AndroidColor.parseColor("#$cleaned")
                                    val hsv = FloatArray(3)
                                    AndroidColor.colorToHSV(parsed, hsv)
                                    hue = hsv[0]
                                    sat = hsv[1]
                                    value = hsv[2]
                                }
                            }
                        },
                        prefix = { Text("#", fontWeight = FontWeight.Bold, color = StudioColors.TextMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    )

                    // 1-tap Save current color to palette
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioColors.CardElevated)
                            .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
                            .clickable {
                                savedColors = StudioPrefsStore.addSavedColor(context, previewArgb)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.BookmarkAdd,
                            contentDescription = "Save Color",
                            tint = StudioColors.Accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Saved Colors (Persisted up to 48)
                if (savedColors.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SAVED PALETTE (${savedColors.size}/48)",
                            color = StudioColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp
                        )
                        Text(
                            text = if (deleteSavedMode) "Done" else "Edit",
                            color = if (deleteSavedMode) StudioColors.Success else StudioColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { deleteSavedMode = !deleteSavedMode }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        savedColors.forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (deleteSavedMode) 2.dp else 1.dp,
                                        color = if (deleteSavedMode) StudioColors.Danger else StudioColors.Border,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        if (deleteSavedMode) {
                                            savedColors = StudioPrefsStore.removeSavedColor(context, argb)
                                        } else {
                                            applyArgb(argb)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (deleteSavedMode) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Delete",
                                        tint = if (isLightColor(argb)) Color.Black else Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Recent Colors Row
                if (RecentColorsStore.recentColors.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "RECENT",
                            color = StudioColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            RecentColorsStore.recentColors.forEach { argb ->
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(1.dp, StudioColors.Border, CircleShape)
                                        .clickable { applyArgb(argb) }
                                )
                            }
                        }
                    }
                }

                // Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            val chosen = currentArgb()
                            RecentColorsStore.record(chosen)
                            onConfirm(chosen)
                        },
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                        modifier = Modifier
                            .weight(1.35f)
                            .height(44.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(Color(previewArgb))
                                .border(1.5.dp, Color.White, CircleShape)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Apply Color", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun SaturationBrightnessPanel(
    hue: Float,
    saturation: Float,
    brightness: Float,
    pickedColor: Color,
    onChange: (sat: Float, brightness: Float) -> Unit
) {
    val borderColor = StudioColors.Border
    val latestOnChange by rememberUpdatedState(onChange)
    val pureHueColor = remember(hue) {
        Color(AndroidColor.HSVToColor(255, floatArrayOf(hue.coerceIn(0f, 360f), 1f, 1f)))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(186.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)

                    fun emit(pos: Offset) {
                        val s = (pos.x / w).coerceIn(0f, 1f)
                        val v = (1f - pos.y / h).coerceIn(0f, 1f)
                        latestOnChange(s, v)
                    }

                    down.consume()
                    emit(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        emit(change.position)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Horizontal White -> Pure Hue gradient
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.White, pureHueColor)
                )
            )
            // Vertical Transparent -> Black gradient overlay
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black)
                )
            )

            // Crisp Loupe Reticle at (saturation, 1 - brightness)
            val cx = (saturation.coerceIn(0f, 1f) * size.width)
            val cy = ((1f - brightness.coerceIn(0f, 1f)) * size.height)
            val center = Offset(cx, cy)

            // Subtle dark outer halo for visibility over white
            drawCircle(
                color = Color.Black.copy(alpha = 0.45f),
                radius = 12.5.dp.toPx(),
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
            // Live picked color center
            drawCircle(
                color = pickedColor,
                radius = 9.5.dp.toPx(),
                center = center
            )
            // Crisp white inner ring
            drawCircle(
                color = Color.White,
                radius = 10.5.dp.toPx(),
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }
    }
}

@Composable
private fun HueSpectrumBar(
    hue: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = StudioColors.Border
    val latestOnChange by rememberUpdatedState(onChange)
    val thumbHueColor = remember(hue) {
        Color(AndroidColor.HSVToColor(255, floatArrayOf(hue.coerceIn(0f, 360f), 1f, 1f)))
    }
    val rainbow = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000)
        )
    }

    Box(
        modifier = modifier
            .height(28.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    fun emit(x: Float) {
                        val hDeg = ((x / w).coerceIn(0f, 1f) * 360f).coerceIn(0f, 359.9f)
                        latestOnChange(hDeg)
                    }
                    down.consume()
                    emit(down.position.x)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        emit(change.position.x)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val barH = 14.dp.toPx()
            val top = (size.height - barH) * 0.5f
            val rad = barH * 0.5f
            drawRoundRect(
                brush = Brush.horizontalGradient(rainbow),
                topLeft = Offset(0f, top),
                size = androidx.compose.ui.geometry.Size(size.width, barH),
                cornerRadius = CornerRadius(rad, rad)
            )
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(0f, top),
                size = androidx.compose.ui.geometry.Size(size.width, barH),
                cornerRadius = CornerRadius(rad, rad),
                style = Stroke(width = 1.dp.toPx())
            )

            val thumbR = 11.dp.toPx()
            val cx = (hue.coerceIn(0f, 360f) / 360f * (size.width - thumbR * 2f) + thumbR)
            val cy = size.height * 0.5f
            val center = Offset(cx, cy)

            drawCircle(color = Color.Black.copy(alpha = 0.35f), radius = thumbR + 1.5.dp.toPx(), center = center)
            drawCircle(color = Color.White, radius = thumbR, center = center)
            drawCircle(color = thumbHueColor, radius = thumbR - 3.dp.toPx(), center = center)
        }
    }
}

@Composable
private fun RgbChannelGradientBar(
    label: String,
    value: Int,
    startColor: Color,
    endColor: Color,
    thumbColor: Color,
    onChange: (Int) -> Unit
) {
    val borderColor = StudioColors.Border
    val latestOnChange by rememberUpdatedState(onChange)

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = StudioColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(StudioColors.CardElevated)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = value.toString(),
                    color = StudioColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        fun emit(x: Float) {
                            val v = ((x / w).coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                            latestOnChange(v)
                        }
                        down.consume()
                        emit(down.position.x)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            emit(change.position.x)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barH = 14.dp.toPx()
                val top = (size.height - barH) * 0.5f
                val rad = barH * 0.5f
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(startColor, endColor)),
                    topLeft = Offset(0f, top),
                    size = androidx.compose.ui.geometry.Size(size.width, barH),
                    cornerRadius = CornerRadius(rad, rad)
                )
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(0f, top),
                    size = androidx.compose.ui.geometry.Size(size.width, barH),
                    cornerRadius = CornerRadius(rad, rad),
                    style = Stroke(width = 1.dp.toPx())
                )

                val thumbR = 11.dp.toPx()
                val frac = value.coerceIn(0, 255) / 255f
                val cx = frac * (size.width - thumbR * 2f) + thumbR
                val cy = size.height * 0.5f
                val center = Offset(cx, cy)

                drawCircle(color = Color.Black.copy(alpha = 0.35f), radius = thumbR + 1.5.dp.toPx(), center = center)
                drawCircle(color = Color.White, radius = thumbR, center = center)
                drawCircle(color = thumbColor, radius = thumbR - 3.dp.toPx(), center = center)
            }
        }
    }
}

private fun isLightColor(argb: Long): Boolean {
    val c = argb.toInt()
    val lum = 0.299f * AndroidColor.red(c) + 0.587f * AndroidColor.green(c) + 0.114f * AndroidColor.blue(c)
    return lum > 155f
}
