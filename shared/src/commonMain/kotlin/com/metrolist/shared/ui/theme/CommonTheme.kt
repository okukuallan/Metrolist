/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:Suppress("FunctionName")

package com.metrolist.shared.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.hct.Hct
import com.materialkolor.material3.dynamicColorScheme
import com.materialkolor.score.Score
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemePaletteStyle
import com.metrolist.shared.ui.haptics.MetrolistHapticsProvider
import com.metrolist.shared.ui.settings.IosAppearanceProvider
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.artworkColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// AllanK's coral.
val DefaultThemeColor = Color(0xFFFF6B57)

val LocalPlayerDarkThemeColorScheme = staticCompositionLocalOf<ColorScheme?> { null }

// Official material-color-utilities Score fallback (Google Blue), used when the artwork has no usable colour.
val ArtworkFallbackSeedColor = Color(0xFF4285F4)

fun parseThemeSeedColor(value: Long): Color {
    if (value == 0L) return DefaultThemeColor
    val ulong = value.toULong()
    return try {
        val color =
            if (value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() || ulong <= 0xFFFFFFFFUL) {
                Color(color = 0xFF000000L or (value and 0xFFFFFFL))
            } else {
                val c = Color(value = ulong)
                if (c.red.isNaN() || c.green.isNaN() || c.blue.isNaN()) {
                    Color(color = 0xFF000000L or (value and 0xFFFFFFL))
                } else {
                    c
                }
            }
        if (color.red.isNaN() || color.green.isNaN() || color.blue.isNaN()) {
            DefaultThemeColor
        } else {
            color
        }
    } catch (_: Exception) {
        DefaultThemeColor
    }
}

fun resolveThemeSeedColor(
    materialYouEnabled: Boolean,
    songArtworkColorsEnabled: Boolean,
    selectedThemeColor: Long,
    artworkSeedColor: Color?,
): Color =
    when {
        !materialYouEnabled -> parseThemeSeedColor(selectedThemeColor)
        songArtworkColorsEnabled && artworkSeedColor != null -> artworkSeedColor
        else -> DefaultThemeColor
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MetrolistTheme(
    seedColor: Color = DefaultThemeColor,
    darkTheme: Boolean = false,
    pureBlack: Boolean = false,
    seedFromArtwork: Boolean = false,
    colorScheme: ColorScheme? = null,
    playerDarkColorScheme: ColorScheme? = null,
    content: @Composable () -> Unit,
) {
    val baseColorScheme = colorScheme ?: rememberDynamicColorScheme(seedColor, darkTheme, seedFromArtwork)
    val darkPlayerColorScheme = playerDarkColorScheme ?: rememberDynamicColorScheme(seedColor, true, seedFromArtwork)

    val colorScheme =
        remember(baseColorScheme, darkTheme, seedColor) {
            baseColorScheme.allankSurfaces(darkTheme, seedColor)
        }

    val motionScheme = remember { MotionScheme.expressive() }
    val animatedColorScheme = animateColorScheme(colorScheme, motionScheme)

    CompositionLocalProvider(LocalPlayerDarkThemeColorScheme provides darkPlayerColorScheme) {
        IosAppearanceProvider {
            MaterialExpressiveTheme(
                colorScheme = animatedColorScheme,
                typography = MetrolistTypography(),
                shapes = MetrolistShapes,
                motionScheme = motionScheme,
                content = { MetrolistHapticsProvider(content) },
            )
        }
    }
}

@Composable
fun rememberDynamicColorScheme(
    seedColor: Color,
    isDark: Boolean,
    seedFromArtwork: Boolean = false,
): ColorScheme {
    val paletteStyle = Settings.shared.themePaletteStyle
    return remember(seedColor, isDark, paletteStyle, seedFromArtwork) {
        themeColorScheme(seedColor, isDark, paletteStyle, seedFromArtwork = seedFromArtwork)
    }
}

fun themeColorScheme(
    seedColor: Color,
    isDark: Boolean,
    paletteStyle: ThemePaletteStyle,
    contrastLevel: Double = 0.0,
    seedFromArtwork: Boolean = false,
): ColorScheme {
    val seed = if (seedColor.isOpaqueAndFinite()) seedColor else seedColor.copy(alpha = 1f).takeIf { it.isOpaqueAndFinite() }
    val contrast = contrastLevel.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 0.0
    val style = resolvePaletteStyle(paletteStyle, seed ?: DefaultThemeColor, seedFromArtwork)
    val scheme = generatedColorScheme(seed ?: DefaultThemeColor, isDark, style, contrast)
    if (seed == DefaultThemeColor || scheme.isLegible(isDark)) return scheme
    Logger.w("Theme", "Generated $paletteStyle palette is illegible; using the default seed")
    return generatedColorScheme(DefaultThemeColor, isDark, style, contrast)
}

fun resolvePaletteStyle(
    paletteStyle: ThemePaletteStyle,
    seedColor: Color,
    seedFromArtwork: Boolean,
): PaletteStyle =
    when (paletteStyle) {
        ThemePaletteStyle.TONAL_SPOT -> {
            PaletteStyle.TonalSpot
        }

        ThemePaletteStyle.VIBRANT -> {
            PaletteStyle.Vibrant
        }

        ThemePaletteStyle.EXPRESSIVE -> {
            PaletteStyle.Expressive
        }

        ThemePaletteStyle.RAINBOW -> {
            PaletteStyle.Rainbow
        }

        ThemePaletteStyle.FRUIT_SALAD -> {
            PaletteStyle.FruitSalad
        }

        ThemePaletteStyle.MONOCHROME -> {
            PaletteStyle.Monochrome
        }

        ThemePaletteStyle.NEUTRAL -> {
            PaletteStyle.Neutral
        }

        ThemePaletteStyle.CONTENT -> {
            PaletteStyle.Content
        }

        ThemePaletteStyle.DYNAMIC -> {
            if (seedFromArtwork) dynamicArtworkPaletteStyle(seedColor) else PaletteStyle.TonalSpot
        }
    }

private fun dynamicArtworkPaletteStyle(seedColor: Color): PaletteStyle {
    if (seedColor == ArtworkFallbackSeedColor) return PaletteStyle.Monochrome
    val chroma = Hct.fromInt(seedColor.toArgb()).chroma
    return when {
        chroma < 24.0 -> PaletteStyle.Neutral
        chroma < 48.0 -> PaletteStyle.TonalSpot
        else -> PaletteStyle.Vibrant
    }
}

fun shouldUseSystemDynamicColors(
    paletteStyle: ThemePaletteStyle,
    seedColor: Color,
): Boolean = resolvePaletteStyle(paletteStyle, seedColor, seedFromArtwork = false) == PaletteStyle.TonalSpot

private fun generatedColorScheme(
    seedColor: Color,
    isDark: Boolean,
    style: PaletteStyle,
    contrastLevel: Double,
): ColorScheme =
    dynamicColorScheme(
        seedColor = seedColor,
        isDark = isDark,
        style = style,
        contrastLevel = contrastLevel,
        specVersion = ColorSpec.SpecVersion.SPEC_2025,
    )

/**
 * AllanK's surfaces: black (dark) or white (light) pages with neutral grey cards, so colour comes
 * only from the accent and the artwork, never from tinted surfaces. With the default seed the accent
 * is AllanK's own coral rather than the tonal palette's pastel of it.
 */
fun ColorScheme.allankSurfaces(
    dark: Boolean,
    seedColor: Color,
): ColorScheme {
    val coral = seedColor == DefaultThemeColor
    return if (dark) {
        copy(
            primary = if (coral) Color(0xFFFF6B57) else primary,
            onPrimary = if (coral) Color(0xFF1A0905) else onPrimary,
            // Filled buttons are white pills or grey, not tinted: the accent stays for what is playing.
            primaryContainer = if (coral) Color(0xFF3A3A3C) else primaryContainer,
            onPrimaryContainer = if (coral) Color(0xFFF2F2F3) else onPrimaryContainer,
            secondaryContainer = Color(0xFF2D2D30),
            onSecondaryContainer = Color(0xFFF2F2F3),
            background = Color.Black,
            onBackground = Color(0xFFF2F2F3),
            surface = Color.Black,
            onSurface = Color(0xFFF2F2F3),
            surfaceDim = Color.Black,
            surfaceBright = Color(0xFF2D2D30),
            surfaceVariant = Color(0xFF242426),
            onSurfaceVariant = Color(0xFF9A9AA0),
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0E0E0F),
            surfaceContainer = Color(0xFF1B1B1D),
            surfaceContainerHigh = Color(0xFF232325),
            surfaceContainerHighest = Color(0xFF2D2D30),
            outline = Color(0xFF4A4A4F),
            outlineVariant = Color(0xFF2E2E32),
        )
    } else {
        copy(
            primary = if (coral) Color(0xFFD9432F) else primary,
            onPrimary = if (coral) Color.White else onPrimary,
            secondaryContainer = Color(0xFFE5E5EA),
            onSecondaryContainer = Color(0xFF1D1D1F),
            background = Color.White,
            onBackground = Color(0xFF1D1D1F),
            surface = Color.White,
            onSurface = Color(0xFF1D1D1F),
            surfaceDim = Color(0xFFE5E5EA),
            surfaceBright = Color.White,
            surfaceVariant = Color(0xFFEFEFF1),
            onSurfaceVariant = Color(0xFF6E6E73),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF7F7F8),
            surfaceContainer = Color(0xFFF2F2F4),
            surfaceContainerHigh = Color(0xFFECECEF),
            surfaceContainerHighest = Color(0xFFE5E5EA),
            outline = Color(0xFFAEAEB2),
            outlineVariant = Color(0xFFD8D8DC),
        )
    }
}

/**
 * AllanK's desktop dark: a calm graphite page (#1C1C1E), the sidebar a step deeper and raised
 * layers a step lighter each; a whole window of black is harsh on a big screen.
 */
/** The window's shell (sidebar and the area around pages); the desktop app turns it clear over window glass. */
object WindowShell {
    var color: (Color) -> Color = { it }

    /** Fill for controls that sit on the window glass (chips, search, player bar): a light glass pane there. */
    var pane: (Color) -> Color = { it }

    /** Fill for Settings cards and rows: a faint glass card there instead of a solid Material block. */
    var card: (Color) -> Color = { it }

    /** True while the window is glass (Windows Mica, Acrylic or HyperGlass), so pages can drop solid strips. */
    val isGlass: Boolean get() = card(Color.Magenta) != Color.Magenta

    /** A top bar's fill: clear on the window glass, [color] otherwise. */
    fun bar(color: Color): Color = if (isGlass) Color.Transparent else color
}

fun ColorScheme.allankGraphite(): ColorScheme =
    copy(
        background = Color(0xFF1C1C1E),
        surface = Color(0xFF1C1C1E),
        onBackground = Color(0xFFF5F5F7),
        onSurface = Color(0xFFF5F5F7),
        surfaceDim = Color(0xFF161618),
        surfaceBright = Color(0xFF3A3A3C),
        surfaceVariant = Color(0xFF2C2C2E),
        onSurfaceVariant = Color(0xFFA1A1A6),
        surfaceContainerLowest = Color(0xFF0F0F10),
        surfaceContainerLow = Color(0xFF161618),
        surfaceContainer = Color(0xFF232325),
        surfaceContainerHigh = Color(0xFF2C2C2E),
        surfaceContainerHighest = Color(0xFF3A3A3C),
        secondaryContainer = Color(0xFF2C2C2E),
        outline = Color(0xFF545458),
        outlineVariant = Color(0xFF38383A),
    )

fun ColorScheme.pureBlack() =
    copy(
        surface = Color.Black,
        background = Color.Black,
        surfaceDim = Color.Black,
        surfaceBright = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color.Black,
        surfaceContainer = Color.Black,
        surfaceContainerHigh = Color.Black,
        surfaceContainerHighest = Color.Black,
        surfaceVariant = Color.Black,
    )

expect class ThemeColorExtractor() {
    fun extractSeedColor(image: Any): Color

    fun isArtworkBright(image: Any): Boolean
}

fun Color.toHsv(): FloatArray {
    val r = red
    val g = green
    val b = blue
    val max = maxOf(r, maxOf(g, b))
    val min = minOf(r, minOf(g, b))
    val d = max - min
    val h =
        when (max) {
            min -> 0f
            r -> (g - b) / d + (if (g < b) 6 else 0)
            g -> (b - r) / d + 2
            else -> (r - g) / d + 4
        }
    val s = if (max == 0f) 0f else d / max

    val normalizedH = (h * 60f + 360f) % 360f
    return floatArrayOf(normalizedH, s, max)
}

fun selectArtworkSeedColor(
    width: Int,
    height: Int,
    pixelAt: (x: Int, y: Int) -> Int,
): Color {
    if (width <= 0 || height <= 0) return DefaultThemeColor
    val sampleWidth = minOf(width, 128)
    val sampleHeight = minOf(height, 128)
    val sampleCount = sampleWidth * sampleHeight
    // The sample is bounded; keep its exact colors so sparse accents are not merged into neutrals.
    // Counted in primitive arrays in first-seen order, so Score sees the same map without boxing every pixel.
    val keys = IntArray(sampleCount)
    val counts = IntArray(sampleCount)
    val mask = ((sampleCount * 2 - 1).takeHighestOneBit() shl 1) - 1
    val slots = IntArray(mask + 1) { -1 }
    var unique = 0
    for (index in 0 until sampleCount) {
        val pixel = pixelAt((index % sampleWidth) * width / sampleWidth, (index / sampleWidth) * height / sampleHeight)
        if (pixel ushr 24 < 128) continue
        val color = pixel or 0xFF000000.toInt()
        var slot = (color * -0x61c88647) ushr 8 and mask
        while (slots[slot] >= 0 && keys[slots[slot]] != color) slot = (slot + 1) and mask
        if (slots[slot] < 0) {
            slots[slot] = unique
            keys[unique++] = color
        }
        counts[slots[slot]]++
    }
    if (unique == 0) return ArtworkFallbackSeedColor
    val colors = LinkedHashMap<Int, Int>(unique * 2)
    for (i in 0 until unique) colors[keys[i]] = counts[i]
    return Color(Score.score(colors, fallbackColorArgb = ArtworkFallbackSeedColor.toArgb()).first())
}

internal fun isArtworkBright(argbPixels: List<Int>): Boolean {
    if (argbPixels.isEmpty()) return false
    val opaque = argbPixels.filter { it ushr 24 and 0xFF >= 128 }
    if (opaque.isEmpty()) return false
    return opaque
        .map { pixel ->
            val red = pixel ushr 16 and 0xFF
            val green = pixel ushr 8 and 0xFF
            val blue = pixel and 0xFF
            (red * 299 + green * 587 + blue * 114) / 1_000
        }.average() >= 160.0
}

fun getGradientColors(accentColor: Color): List<Color> {
    val hsv = accentColor.toHsv()
    val c1 = Color.hsv(hsv[0], hsv[1].coerceAtLeast(0.7f), 0.4f)
    val c2 = Color.hsv((hsv[0] + 30f) % 360f, hsv[1].coerceIn(0.4f, 0.6f), 0.2f)
    val c3 = Color.hsv((hsv[0] - 30f + 360f) % 360f, hsv[1].coerceIn(0.3f, 0.5f), 0.1f)
    return listOf(c1, c2, c3, Color.Black)
}

@Composable
fun rememberArtworkSeedColor(url: String?): Color? {
    val context = LocalPlatformContext.current
    var color by remember(url) { mutableStateOf<Color?>(null) }
    LaunchedEffect(url) {
        color =
            url?.let {
                runCatching {
                    val request =
                        ImageRequest
                            .Builder(context)
                            .artworkColors(it)
                            .build()
                    val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult
                    val bitmap = (result?.image as? BitmapImage)?.bitmap
                    withContext(Dispatchers.Default) { bitmap?.let(ThemeColorExtractor()::extractSeedColor) }
                }.getOrNull()
            }
    }
    return color
}
