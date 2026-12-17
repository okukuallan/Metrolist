/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * The player background from AllanK (justshivv/AllanK, GPL-3.0), ios/Views/Design.swift
 * CoverBackdrop: the cover's colours, slowly moving while music plays, darkened toward the bottom.
 */

package com.metrolist.shared.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Four colours from the cover glow in from the corners, their centres drifting on slow circles,
 * over a darker middle; a shade deepens toward the bottom so the controls read. [moving] stops
 * the drift (paused, reduced motion, or the player off screen).
 */
@Composable
internal fun AllankMeshBackdrop(
    colors: List<Color>,
    base: Color,
    moving: Boolean,
    modifier: Modifier = Modifier,
) {
    val picked = if (colors.isEmpty()) List(4) { base } else List(4) { colors[it % colors.size] }
    val corners = picked.map { animateColorAsState(it, tween(800), label = "meshCorner").value }
    val middle = lerp(lerp(corners[0], corners[3], 0.5f), Color(0xFF0F0F10), 0.55f)
    val time: State<Float> =
        if (moving) {
            rememberInfiniteTransition(label = "meshDrift").animateFloat(
                initialValue = 0f,
                targetValue = (2 * PI).toFloat(),
                animationSpec = infiniteRepeatable(tween(36_000, easing = LinearEasing), RepeatMode.Restart),
                label = "meshPhase",
            )
        } else {
            remember { mutableFloatStateOf(0f) }
        }
    Box(
        modifier.drawBehind {
            val t = time.value
            drawRect(middle)
            // Each corner's colour drifts on its own small circle, as AllanK's mesh points do.
            val anchors = listOf(Offset(0f, 0f), Offset(1f, 0f), Offset(0f, 1f), Offset(1f, 1f))
            val speeds = listOf(1f, 0.8f, 1.2f, 0.9f)
            val reach = max(size.width, size.height) * 0.85f
            anchors.forEachIndexed { i, a ->
                val phase = t * speeds[i] + i * 1.7f
                val center =
                    Offset(
                        (a.x + 0.12f * cos(phase)) * size.width,
                        (a.y + 0.10f * sin(phase * 0.8f)) * size.height,
                    )
                drawRect(Brush.radialGradient(0f to corners[i], 1f to corners[i].copy(alpha = 0f), center = center, radius = reach))
            }
            // Darkened toward the bottom, so the controls read on any cover.
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.05f),
                    0.5f to Color.Black.copy(alpha = 0.2f),
                    1f to Color.Black.copy(alpha = 0.5f),
                ),
            )
        },
    )
}

/** A colour of the cover at another lightness, its chroma held to at most [maxChroma] (HCT, as AllanK tones it). */
private fun Color.atTone(
    tone: Double,
    maxChroma: Double,
): Color {
    val hct = com.materialkolor.hct.Hct.fromInt(toArgb())
    return Color(com.materialkolor.hct.Hct.from(hct.hue, minOf(hct.chroma, maxChroma), tone).toInt())
}

/**
 * AllanK's player backdrop: the cover's first colour taken down to a dark, nearly grey
 * tone, with a soft glow of its own colours behind the artwork, breathing while it plays.
 */
@Composable
internal fun AllankCoverGlowBackdrop(
    colors: List<Color>,
    playing: Boolean,
    glowCenterY: Float,
    modifier: Modifier = Modifier,
) {
    val first = colors.firstOrNull() ?: Color(0xFF3A3633)
    val second = colors.getOrNull(1) ?: first
    val base by animateColorAsState(remember(first) { first.atTone(20.0, 10.0) }, tween(800), label = "allankBase")
    val inner by animateColorAsState(remember(first) { first.atTone(62.0, 60.0) }, tween(800), label = "allankGlowA")
    val outer by animateColorAsState(remember(second) { second.atTone(50.0, 50.0) }, tween(800), label = "allankGlowB")
    val strength by androidx.compose.animation.core.animateFloatAsState(if (playing) 1f else 0.6f, tween(600), label = "allankGlow")
    val breath =
        if (playing) {
            rememberInfiniteTransition(label = "allankBreath")
                .animateFloat(0f, 1f, infiniteRepeatable(tween(4_200, easing = LinearEasing), RepeatMode.Reverse), label = "allankBreathT")
        } else {
            remember { mutableFloatStateOf(0f) }
        }
    Box(
        modifier.drawBehind {
            drawRect(base)
            val w = size.width
            val c = Offset(w / 2f, size.height * glowCenterY)
            val r = w * (0.78f + 0.05f * breath.value)
            val peak = (0.62f + 0.12f * breath.value) * strength
            // Soft falloff in the glow's own colours: a straight fade to transparent shows its edge.
            val stops =
                Array(11) { i ->
                    val t = i / 10f
                    val fall = (1f - t * t).let { it * it }
                    t to lerp(inner, outer, (t * 2f).coerceAtMost(1f)).copy(alpha = (peak * fall).coerceIn(0f, 1f))
                }
            drawCircle(Brush.radialGradient(*stops, center = c, radius = r), r, c)
            // Deepening toward the controls, as AllanK's does.
            drawRect(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.28f)))
        },
    )
}
