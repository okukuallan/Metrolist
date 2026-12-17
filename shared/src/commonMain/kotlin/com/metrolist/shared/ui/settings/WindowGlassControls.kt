/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.settings.Settings
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val DEFAULT_FROST = 46
private const val DEFAULT_TINT = 28
private const val DEFAULT_REFRACTION = 55
private const val DEFAULT_COLOUR = 90
private const val DEFAULT_WASH = 10

/**
 * AllanK's window glass panel (Settings › Appearance): the mockup's thin glass sliders, each changing the window
 * live, with Reset and the freeze switch. Frost, Refraction and Colour only apply to HyperGlass.
 */
@Composable
internal fun WindowGlassControls(
    settings: Settings,
    title: String,
    hyperGlass: Boolean,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val soft = ink.copy(alpha = 0.78f)
    val chip = if (ink.luminance() > 0.5f) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.08f)
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(chip)
                    .clickable {
                        settings.desktopGlassFrost = DEFAULT_FROST
                        settings.desktopGlassTint = DEFAULT_TINT
                        settings.desktopGlassEdge = DEFAULT_REFRACTION
                        settings.desktopGlassColour = DEFAULT_COLOUR
                        settings.desktopGlassWash = DEFAULT_WASH
                        settings.desktopGlassFreeze = true
                    }.padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(stringResource(Res.string.settings_glass_reset), color = ink, fontSize = 13.sp)
            }
        }
        if (hyperGlass) {
            GlassSliderRow(stringResource(Res.string.settings_glass_frost), stringResource(Res.string.settings_glass_frost_description), settings.desktopGlassFrost, ink, soft) {
                settings.desktopGlassFrost = it
            }
        }
        GlassSliderRow(stringResource(Res.string.settings_glass_tint), stringResource(Res.string.settings_glass_tint_description), settings.desktopGlassTint, ink, soft) {
            settings.desktopGlassTint = it
        }
        if (hyperGlass) {
            GlassSliderRow(stringResource(Res.string.settings_glass_edge), stringResource(Res.string.settings_glass_edge_description), settings.desktopGlassEdge, ink, soft) {
                settings.desktopGlassEdge = it
            }
            GlassSliderRow(stringResource(Res.string.settings_glass_colour), stringResource(Res.string.settings_glass_colour_description), settings.desktopGlassColour, ink, soft) {
                settings.desktopGlassColour = it
            }
        }
        GlassSliderRow(stringResource(Res.string.settings_glass_wash), stringResource(Res.string.settings_glass_wash_description), settings.desktopGlassWash, ink, soft) {
            settings.desktopGlassWash = it
        }
        if (hyperGlass) {
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.settings_glass_freeze), color = ink, fontSize = 14.sp)
                    Text(stringResource(Res.string.settings_glass_freeze_description), color = soft, fontSize = 12.sp)
                }
                GlassSwitch(settings.desktopGlassFreeze, ink) { settings.desktopGlassFreeze = it }
            }
        }
    }
}

@Composable
private fun GlassSliderRow(
    title: String,
    description: String,
    value: Int,
    ink: Color,
    soft: Color,
    onChange: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, color = ink, fontSize = 14.sp)
            Text(description, color = soft, fontSize = 12.sp, maxLines = 2)
        }
        GlassSlider(value, ink, Modifier.width(220.dp), onChange)
        Text("$value", color = ink, fontSize = 13.sp, modifier = Modifier.width(32.dp))
    }
}

/** A thin track with a round thumb, no Material chrome; drag or click anywhere on it. */
@Composable
private fun GlassSlider(
    value: Int,
    ink: Color,
    modifier: Modifier = Modifier,
    onChange: (Int) -> Unit,
) {
    val change by rememberUpdatedState(onChange)
    fun pick(
        x: Float,
        width: Int,
    ) = change(((x / width.coerceAtLeast(1)) * 100f).roundToInt().coerceIn(0, 100))
    Canvas(
        modifier
            .height(24.dp)
            .pointerInput(Unit) { detectTapGestures { pick(it.x, size.width) } }
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> pick(change.position.x, size.width) } },
    ) {
        val y = size.height / 2f
        val x = size.width * (value / 100f)
        drawLine(ink.copy(alpha = 0.28f), Offset(0f, y), Offset(size.width, y), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
        drawLine(ink, Offset(0f, y), Offset(x, y), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(ink, radius = 8.dp.toPx(), center = Offset(x.coerceIn(8.dp.toPx(), size.width - 8.dp.toPx()), y))
    }
}

@Composable
private fun GlassSwitch(
    checked: Boolean,
    ink: Color,
    onChange: (Boolean) -> Unit,
) {
    val track = if (checked) ink else ink.copy(alpha = 0.25f)
    val knob = if (checked) (if (ink.luminance() > 0.5f) Color(0xFF141416) else Color.White) else ink
    Box(
        Modifier
            .size(width = 46.dp, height = 26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(track)
            .clickable { onChange(!checked) }
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(20.dp).clip(RoundedCornerShape(10.dp)).background(knob))
    }
}
