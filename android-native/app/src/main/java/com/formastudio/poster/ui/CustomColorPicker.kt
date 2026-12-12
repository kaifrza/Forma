package com.formastudio.poster.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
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
        while (recentColors.size > 8) {
            recentColors.removeAt(recentColors.lastIndex)
        }
    }
}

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

    var savedColors by remember { mutableStateOf(StudioPrefsStore.loadSavedColors(context)) }
    var deleteSavedMode by remember { mutableStateOf(false) }

    fun currentArgb(): Long {
        val c = AndroidColor.HSVToColor(255, floatArrayOf(hue, sat, value))
        return c.toLong() and 0xFFFFFFFFL
    }

    var hexInput by remember(initialColor) {
        mutableStateOf(String.format(Locale.US, "%06X", initialColor.toInt() and 0xFFFFFF))
    }

    fun syncHexFromHsv() {
        val c = AndroidColor.HSVToColor(255, floatArrayOf(hue, sat, value))
        hexInput = String.format(Locale.US, "%06X", c and 0xFFFFFF)
    }

    fun applyArgbToSliders(argb: Long) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(argb.toInt(), hsv)
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
        syncHexFromHsv()
    }

    val previewArgb = currentArgb()
    val rVal = AndroidColor.red(previewArgb.toInt())
    val gVal = AndroidColor.green(previewArgb.toInt())
    val bVal = AndroidColor.blue(previewArgb.toInt())

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = StudioColors.Surface,
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, StudioColors.Border, RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Color Picker & HEX",
                        color = StudioColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (eyedropperTrigger != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(StudioColors.AccentSoft)
                                .border(1.dp, StudioColors.Accent, RoundedCornerShape(9.dp))
                                .clickable {
                                    onDismiss()
                                    eyedropperTrigger { sampled ->
                                        RecentColorsStore.record(sampled)
                                        onConfirm(sampled)
                                    }
                                }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Colorize, contentDescription = "Eyedropper", tint = StudioColors.Accent, modifier = Modifier.size(14.dp))
                            Text("Eyedropper", color = StudioColors.Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Live Preview + Direct HEX Input + RGB readout
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(previewArgb))
                                .border(1.5.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                        )
                        Text(
                            text = "RGB $rVal,$gVal,$bVal",
                            color = StudioColors.TextMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        )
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
                        prefix = { Text("#", fontWeight = FontWeight.Bold) },
                        label = { Text("HEX Code") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Rainbow Hue Spectrum Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFFFF0000),
                                    Color(0xFFFFFF00),
                                    Color(0xFF00FF00),
                                    Color(0xFF00FFFF),
                                    Color(0xFF0000FF),
                                    Color(0xFFFF00FF),
                                    Color(0xFFFF0000)
                                )
                            )
                        )
                )

                StudioSliderRow(
                    label = "Hue",
                    valueText = "${hue.roundToInt()}°",
                    value = hue,
                    range = 0f..360f,
                    onChange = {
                        hue = it
                        syncHexFromHsv()
                    }
                )

                StudioSliderRow(
                    label = "Saturation",
                    valueText = "${(sat * 100f).roundToInt()}%",
                    value = sat,
                    range = 0f..1f,
                    onChange = {
                        sat = it
                        syncHexFromHsv()
                    }
                )

                StudioSliderRow(
                    label = "Brightness",
                    valueText = "${(value * 100f).roundToInt()}%",
                    value = value,
                    range = 0f..1f,
                    onChange = {
                        value = it
                        syncHexFromHsv()
                    }
                )

                // Persisted Saved Colors (max 48, F-58)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SAVED COLORS (${savedColors.size}/48)",
                        color = StudioColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "+ Save",
                            color = StudioColors.Accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    savedColors = StudioPrefsStore.addSavedColor(context, previewArgb)
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        if (savedColors.isNotEmpty()) {
                            Text(
                                text = if (deleteSavedMode) "Done" else "Remove",
                                color = if (deleteSavedMode) StudioColors.Success else StudioColors.Danger,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { deleteSavedMode = !deleteSavedMode }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (savedColors.isNotEmpty()) {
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
                                            applyArgbToSliders(argb)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (deleteSavedMode) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Delete", tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }

                if (RecentColorsStore.recentColors.isNotEmpty()) {
                    Text(
                        text = "RECENT COLORS",
                        color = StudioColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RecentColorsStore.recentColors.forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(1.dp, StudioColors.Border, CircleShape)
                                    .clickable { applyArgbToSliders(argb) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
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
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Accent),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(44.dp)
                    ) {
                        Text("Apply Color", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
