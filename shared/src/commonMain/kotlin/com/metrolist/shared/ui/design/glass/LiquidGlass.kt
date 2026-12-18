/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Liquid Glass ported from AllanK (justshivv/AllanK, GPL-3.0), app/ui/components/Glass.kt:
 * its "Frosted" material, touch swell and lit rim, drawn with Kyant's backdrop library on
 * Android, desktop and iOS alike.
 */

package com.metrolist.shared.ui.design.glass

import androidx.compose.ui.draw.blur
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.isRenderEffectSupported
import com.kyant.backdrop.isRuntimeShaderSupported
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow

/**
 * The recorded page that floating glass bends: the shell provides it, the page records into it
 * with [glassSource], and the dock, search button and mini player, drawn outside that recording,
 * read it. Glass inside the layer it samples would sample itself, so pages' own controls use
 * [liquidGlass] only when they sit outside it.
 */
val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/**
 * True inside the recorded page. Glass there must not read the page's backdrop (it would draw
 * itself inside itself, which newer Android versions crash on), so it becomes clear glass: a
 * see-through film with the same lit rim, without bending what's behind.
 */
val LocalInsideGlassSource = staticCompositionLocalOf { false }

/** Provides a fresh backdrop to everything in [content]: put it above both the page and its floating chrome. */
@Composable
fun GlassBackdropHost(content: @Composable () -> Unit) {
    val backdrop = rememberLayerBackdrop()
    CompositionLocalProvider(LocalGlassBackdrop provides backdrop, content = content)
}

/**
 * Records this content as what the glass bends, over the theme's background so the glass never
 * sees through to an empty layer.
 */
@Composable
fun Modifier.glassSource(): Modifier {
    val backdrop = LocalGlassBackdrop.current ?: return this
    return this.layerBackdrop(backdrop).background(MaterialTheme.colorScheme.background)
}

/** Frosted's blur behind the lens, so colours read as soft fields rather than detail. */
private val LIQUID_BLUR = 18.dp

/** Glass with no lens (Android 12, or nothing recorded behind): the clearest frost. */
private val FROST_BLUR = 20.dp
private const val FROST_FILM = 0.30f
private const val FROST_SATURATION = 2.0f
private const val LIQUID_SWELL = 0.05f

/**
 * AllanK's glass for floating controls, in three grades:
 *
 * - Liquid Glass (Android 13+, desktop, iOS): what's behind is softly frosted, bent at the edges
 *   by a deep lens that splits light into a colour fringe, lifted by vibrancy, with a specular
 *   highlight, an inner shade, a sheen across the top and a lit rim.
 * - Frosted (Android 12): the content behind, blurred and saturated under a film.
 * - Solid (older phones, or nothing recorded): the film laid over the surface colour.
 *
 * [tint] is the glass's film when see-through; an opaque one is laid on thin.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color = Color.Unspecified,
    touchResponse: Boolean = true,
    swell: Boolean = true,
    bend: Boolean = true,
): Modifier {
    val inPage = LocalInsideGlassSource.current
    val backdrop = LocalGlassBackdrop.current.takeUnless { inPage }
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() <= 0.5f
    val edge = scheme.onSurface.copy(alpha = 0.10f)
    val baseTint = if (tint.isSpecified) tint else scheme.surfaceContainerHigh
    val frostFilm = if (baseTint.alpha < 1f) baseTint else baseTint.copy(alpha = FROST_FILM)

    val touch = remember { LiquidTouch() }
    val liquid = backdrop != null && isRuntimeShaderSupported()
    val live = liquid && touchResponse
    val press by animateFloatAsState(
        if (live && touch.down) 1f else 0f,
        spring(dampingRatio = 0.5f, stiffness = 320f),
        label = "liquidPress",
    )
    val body = if (live) this.liquidTouch(touch, swell) { press } else this

    if (backdrop != null && liquid) {
        val film = if (tint.isSpecified && tint.alpha < 1f) tint else Color.White.copy(alpha = if (dark) 0.05f else 0.2f)
        return body.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(LIQUID_BLUR.toPx())
                // Deep enough that the glass reads as thick, never past the middle of a short pill.
                val depth = minOf(30.dp.toPx(), size.minDimension * 0.42f).coerceAtLeast(0f)
                // The lens only knows rounded rectangles; a morphing or polygon shape gets frost without bending.
                if (bend && shape is CornerBasedShape) {
                    lens(depth, 62.dp.toPx() * depth / 30.dp.toPx(), depthEffect = true, chromaticAberration = true)
                }
            },
            highlight = { Highlight.Default },
            shadow = { Shadow.Default },
            innerShadow = { InnerShadow.Default },
            onDrawSurface = {
                drawRect(film)
                // Light falling across the top, fading by the middle: the curved-slab sheen.
                drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = if (dark) 0.10f else 0.18f), 0.5f to Color.Transparent))
                // And light gathering at the lower edge, where thick glass catches it.
                drawRect(Brush.verticalGradient(0.72f to Color.Transparent, 1f to Color.White.copy(alpha = if (dark) 0.07f else 0.12f)))
                touchLight(touch, press, dark)
            },
        ).border(
            1.1.dp,
            // A rim lit brightest where light would catch it: top left and bottom right.
            Brush.linearGradient(
                0f to Color.White.copy(alpha = if (dark) 0.6f else 0.85f),
                0.45f to Color.White.copy(alpha = if (dark) 0.14f else 0.3f),
                1f to Color.White.copy(alpha = if (dark) 0.44f else 0.65f),
            ),
            shape,
        )
    }
    if (backdrop != null && isRenderEffectSupported()) {
        return this.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                colorControls(saturation = FROST_SATURATION)
                blur(FROST_BLUR.toPx())
            },
            shadow = { Shadow.Default },
            onDrawSurface = { drawRect(frostFilm) },
        ).border(0.75.dp, edge, shape)
    }
    if (inPage) {
        // Clear glass over the page: a light film and a lit rim, so what's behind still shows.
        val film = if (tint.isSpecified) tint else Color.White.copy(alpha = if (dark) 0.12f else 0.35f)
        return this.clip(shape).background(film).border(
            1.1.dp,
            Brush.linearGradient(
                0f to Color.White.copy(alpha = if (dark) 0.5f else 0.85f),
                0.45f to Color.White.copy(alpha = if (dark) 0.12f else 0.3f),
                1f to Color.White.copy(alpha = if (dark) 0.36f else 0.65f),
            ),
            shape,
        )
    }
    val face = if (baseTint.alpha < 1f) lerp(scheme.surfaceContainerHigh, baseTint.copy(alpha = 1f), baseTint.alpha) else baseTint
    return this.clip(shape).background(face).border(0.75.dp, edge, shape)
}

/** A glass shape holding [content], for pills and round buttons. */
@Composable
fun GlassBox(
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier.liquidGlass(shape)) { content() }
}

/** Where a finger is on a piece of glass, and whether it's down. */
@Stable
private class LiquidTouch {
    var down by mutableStateOf(false)
    var at by mutableStateOf(Offset.Unspecified)
}

/**
 * Watches touches without taking them, and swells the glass toward the finger by [press]. [press]
 * runs on a spring, so letting go sends it a little past rest and back: it settles like a drop.
 */
private fun Modifier.liquidTouch(
    touch: LiquidTouch,
    swell: Boolean,
    press: () -> Float,
): Modifier {
    val tracked =
        this.pointerInput(touch) {
            awaitEachGesture {
                val first = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.pressed } ?: return@awaitEachGesture
                touch.at = first.position
                touch.down = true
                while (true) {
                    val still = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.pressed } ?: break
                    touch.at = still.position
                }
                touch.down = false
            }
        }
    if (!swell) return tracked
    return tracked.graphicsLayer {
        val p = press()
        if (p == 0f || size.width <= 0f || size.height <= 0f) return@graphicsLayer
        // About 8 dp wider and 5 dp taller at most, whatever the size.
        scaleX = 1f + minOf(LIQUID_SWELL, 8.dp.toPx() / size.width) * p
        scaleY = 1f + minOf(LIQUID_SWELL, 5.dp.toPx() / size.height) * p
        val at = touch.at
        // Anchored away from the finger, so the glass grows toward it.
        if (at.isSpecified) {
            transformOrigin = TransformOrigin(1f - (at.x / size.width).coerceIn(0f, 1f), 1f - (at.y / size.height).coerceIn(0f, 1f))
        }
    }
}

/** A soft pool of light under the finger, gone when the finger is. */
private fun DrawScope.touchLight(
    touch: LiquidTouch,
    press: Float,
    dark: Boolean,
) {
    val at = touch.at
    val strength = press.coerceIn(0f, 1f)
    if (strength < 0.01f || at.isUnspecified) return
    drawRect(
        Brush.radialGradient(
            0f to Color.White.copy(alpha = (if (dark) 0.30f else 0.42f) * strength),
            1f to Color.Transparent,
            center = at,
            radius = maxOf(size.width, size.height) * 0.62f,
        ),
    )
}

/**
 * HyperGlass for a whole window: [picture] is what sits behind the window (captured by the desktop
 * shell), drawn frosted, coloured and bent at the window's edges like a slab of glass, under a [tint].
 * [frost] blurs, [saturation] lifts colour (1 = as is), [edge] is how far in from the edge the bending reaches.
 */
@Composable
fun HyperGlassWindowBackdrop(
    picture: androidx.compose.ui.graphics.ImageBitmap?,
    backdrop: WindowGlassBackdrop,
    tint: Color,
    saturation: Float,
    refraction: androidx.compose.ui.unit.Dp,
    cornerRadius: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val colour =
        remember(saturation) {
            androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(saturation) },
            )
        }
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius)
    Box(modifier) {
        // The frosted picture and tint are recorded once; the window's rim and the glass panes inside bend them.
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop.layer)) {
            if (picture != null) {
                androidx.compose.foundation.Image(
                    bitmap = picture,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
                    colorFilter = colour,
                )
                Box(Modifier.fillMaxSize().background(tint))
            } else {
                Box(Modifier.fillMaxSize().background(tint.copy(alpha = 1f)))
            }
        }
        if (refraction.value > 0.5f && isRuntimeShaderSupported()) {
            Box(
                Modifier.fillMaxSize().drawBackdrop(
                    backdrop = backdrop.layer,
                    shape = { shape },
                    effects = {
                        val depth = minOf(refraction.toPx(), size.minDimension * 0.3f)
                        lens(depth, depth * 2f, depthEffect = true)
                    },
                ),
            )
        }
    }
}

/** The desktop window's HyperGlass picture, shared so glass panes inside the window can bend it too. */
@Stable
class WindowGlassBackdrop internal constructor(
    internal val layer: LayerBackdrop,
)

@Composable
fun rememberWindowGlassBackdrop(): WindowGlassBackdrop {
    val layer = rememberLayerBackdrop()
    return remember(layer) { WindowGlassBackdrop(layer) }
}

private val LocalWindowGlass = androidx.compose.runtime.compositionLocalOf<WindowGlassBackdrop?> { null }
private val LocalWindowGlassRefraction = androidx.compose.runtime.compositionLocalOf { 0.dp }

/** Lets [windowGlassPane]s inside [content] bend the window's HyperGlass picture. */
@Composable
fun ProvideWindowGlass(
    backdrop: WindowGlassBackdrop?,
    refraction: androidx.compose.ui.unit.Dp,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalWindowGlass provides backdrop, LocalWindowGlassRefraction provides refraction, content = content)
}

/** True when a HyperGlass picture lies behind this part of the window. */
@Composable
fun hasWindowGlass(): Boolean = LocalWindowGlass.current != null

/**
 * A glass pane on the window: over HyperGlass it shows the picture behind bent at its rim (refraction) under
 * [fill]; elsewhere it is just [fill].
 */
@Composable
fun Modifier.windowGlassPane(
    shape: Shape,
    fill: Color,
): Modifier {
    val backdrop = LocalWindowGlass.current ?: return this.background(fill, shape)
    val refraction = LocalWindowGlassRefraction.current
    return this.drawBackdrop(
        backdrop = backdrop.layer,
        shape = { shape },
        effects = {
            val depth = minOf(refraction.toPx(), size.minDimension * 0.35f)
            if (depth > 1f && isRuntimeShaderSupported()) lens(depth, depth * 1.6f, depthEffect = true)
        },
        onDrawSurface = { drawRect(fill) },
    )
}

