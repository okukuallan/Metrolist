/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.window

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.window.jna.structure.isWindows11OrLater
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.design.glass.HyperGlassWindowBackdrop
import com.metrolist.shared.utils.OsUtil
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.GDI32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinGDI
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import com.sun.jna.win32.W32APIOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.awt.Window as AwtWindow

/** What the Windows window is made of. [dwmBackdrop] is DWM's DWMWA_SYSTEMBACKDROP_TYPE for it. */
enum class WindowMaterial(
    val dwmBackdrop: Int,
) {
    // Solid keeps the Mica the frame always had under its opaque paint.
    SOLID(2),
    MICA(2),
    MICA_ALT(4),
    ACRYLIC(3),
    HYPERGLASS(1),
}

object WindowGlass {
    /** The material in use: Windows only; Mica, Mica Alt and Acrylic only on Windows 11. */
    val material: WindowMaterial
        get() {
            if (!OsUtil.isWindows) return WindowMaterial.SOLID
            val chosen =
                runCatching { WindowMaterial.valueOf(Settings.shared.desktopWindowMaterial) }.getOrDefault(WindowMaterial.SOLID)
            val needsWindows11 = chosen == WindowMaterial.MICA || chosen == WindowMaterial.MICA_ALT || chosen == WindowMaterial.ACRYLIC
            return if (needsWindows11 && !isWindows11OrLater()) WindowMaterial.SOLID else chosen
        }

    val isGlass: Boolean get() = material != WindowMaterial.SOLID

    init {
        com.metrolist.shared.ui.theme.WindowShell.color = ::shellColor
        com.metrolist.shared.ui.theme.WindowShell.pane = ::glassPane
        com.metrolist.shared.ui.theme.WindowShell.card = ::glassCard
    }

    /** The DWM backdrop for the material, read again whenever the window procedure resets the frame. */
    fun dwmBackdrop(): Int = material.dwmBackdrop
}

/** A shell surface (title bar, rail, the area around pages) becomes clear over glass. */
fun shellColor(color: Color): Color {
    if (!WindowGlass.isGlass) return color
    // A tint (the Tint slider) keeps text readable over bright wallpaper; HyperGlass tints its own picture.
    if (WindowGlass.material == WindowMaterial.HYPERGLASS) return Color.Transparent
    val tint = Settings.shared.desktopGlassTint.coerceIn(0, 100) / 100f
    val ink = if (color.luminance() < 0.5f) Color(0xFF121218) else Color(0xFFF4F4F6)
    return ink.copy(alpha = tint)
}

/** A control resting on the glass (chips, search, player bar, page): a light pane like the mockup's. */
fun glassPane(color: Color): Color {
    if (!WindowGlass.isGlass) return color
    return if (color.luminance() < 0.5f) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.55f)
}

/** Settings cards over glass: the mockup's faint card, not a solid white or near-black block. */
fun glassCard(color: Color): Color {
    if (!WindowGlass.isGlass) return color
    return if (color.luminance() < 0.5f) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.24f)
}

/** The mockup's lit glass rim: a bright top edge and a faint ring. */
fun Modifier.glassRim(shape: androidx.compose.ui.graphics.Shape): Modifier {
    if (!WindowGlass.isGlass) return this
    return this.border(
        1.dp,
        androidx.compose.ui.graphics.Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.42f),
            0.25f to Color.White.copy(alpha = 0.14f),
            1f to Color.White.copy(alpha = 0.08f),
        ),
        shape,
    )
}

/**
 * The app's colours over glass: the page and plain surfaces turn see-through, lightly washed so text
 * still reads, while menus, dialogs and cards (the container colours) stay solid.
 */
fun ColorScheme.onWindowGlass(dark: Boolean): ColorScheme {
    if (!WindowGlass.isGlass) return this
    val washAlpha = Settings.shared.desktopGlassWash.coerceIn(0, 100) / 100f
    val ink = if (dark) Color(0xFF121218) else Color(0xFFFFFFFF)
    return copy(
        background = Color.Transparent,
        surface = ink.copy(alpha = washAlpha),
        surfaceDim = ink.copy(alpha = washAlpha),
        // Menus (Material's dropdown groups) draw on the low containers, so those stay solid.
        // The selected sidebar item and tonal buttons become light glass; grey labels turn near-white to read on it.
        secondaryContainer = if (dark) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.38f),
        onSurfaceVariant = if (dark) Color.White.copy(alpha = 0.82f) else Color.Black.copy(alpha = 0.7f),
    )
}

private interface User32Glass : Library {
    fun SetWindowDisplayAffinity(
        hWnd: WinDef.HWND,
        affinity: Int,
    ): Boolean

    fun ClientToScreen(
        hWnd: WinDef.HWND,
        point: WinDef.POINT,
    ): Boolean

    companion object {
        val instance: User32Glass? by lazy {
            runCatching { Native.load("user32", User32Glass::class.java, W32APIOptions.DEFAULT_OPTIONS) }.getOrNull()
        }
    }
}

private interface Gdi32Glass : Library {
    fun StretchBlt(
        dest: WinDef.HDC,
        xDest: Int,
        yDest: Int,
        wDest: Int,
        hDest: Int,
        src: WinDef.HDC,
        xSrc: Int,
        ySrc: Int,
        wSrc: Int,
        hSrc: Int,
        rop: Int,
    ): Boolean

    fun SetStretchBltMode(
        hdc: WinDef.HDC,
        mode: Int,
    ): Int

    companion object {
        val instance: Gdi32Glass? by lazy {
            runCatching { Native.load("gdi32", Gdi32Glass::class.java, W32APIOptions.DEFAULT_OPTIONS) }.getOrNull()
        }
    }
}

private interface DwmGlass : Library {
    fun DwmSetWindowAttribute(
        hwnd: WinDef.HWND,
        attribute: Int,
        value: IntByReference,
        size: Int,
    ): WinNT.HRESULT

    fun DwmFlush(): WinNT.HRESULT

    companion object {
        val instance: DwmGlass? by lazy { runCatching { Native.load("dwmapi", DwmGlass::class.java) }.getOrNull() }
    }
}

private const val DWMWA_USE_IMMERSIVE_DARK_MODE = 20
private const val DWMWA_SYSTEMBACKDROP_TYPE = 38
private const val WDA_NONE = 0
private const val WDA_EXCLUDEFROMCAPTURE = 0x11
private const val REFRESH_MS = 1500L
private const val SRCCOPY = 0x00CC0020
private const val COLORONCOLOR = 3

/** Tells DWM which backdrop to draw under the window, and hides the window from captures under HyperGlass. */
fun applyWindowMaterial(
    hwnd: WinDef.HWND,
    material: WindowMaterial,
    dark: Boolean,
) {
    runCatching {
        val dwm = DwmGlass.instance
        val a = dwm?.DwmSetWindowAttribute(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE, IntByReference(if (dark) 1 else 0), 4)
        val b = if (isWindows11OrLater()) dwm?.DwmSetWindowAttribute(hwnd, DWMWA_SYSTEMBACKDROP_TYPE, IntByReference(material.dwmBackdrop), 4) else null
    }
    // The window stays visible to screenshots; HyperGlass hides it only for the instant of its own photo.
    runCatching { User32Glass.instance?.SetWindowDisplayAffinity(hwnd, WDA_NONE) }
}

/** Grabs the screen behind a rectangle at half size, with the window itself left out by its display affinity. */
private class ScreenGrabber {
    private var memDc: WinDef.HDC? = null
    private var bitmap: WinDef.HBITMAP? = null
    private var oldObject: WinNT.HANDLE? = null
    private var bits: Pointer? = null
    private var width = 0
    private var height = 0

    fun grab(
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        blurSigma: Float,
    ): ImageBitmap? {
        if (w <= 0 || h <= 0) return null
        val gdi = Gdi32Glass.instance ?: return null
        val outW = (w / 2).coerceAtLeast(1)
        val outH = (h / 2).coerceAtLeast(1)
        val screen = User32.INSTANCE.GetDC(null) ?: return null
        try {
            if (outW != width || outH != height || memDc == null) {
                release()
                val dc = GDI32.INSTANCE.CreateCompatibleDC(screen) ?: return null
                val info = WinGDI.BITMAPINFO()
                info.bmiHeader.biWidth = outW
                info.bmiHeader.biHeight = -outH
                info.bmiHeader.biPlanes = 1
                info.bmiHeader.biBitCount = 32
                info.bmiHeader.biCompression = WinGDI.BI_RGB
                val bitsRef = PointerByReference()
                val bmp = GDI32.INSTANCE.CreateDIBSection(dc, info, WinGDI.DIB_RGB_COLORS, bitsRef, null, 0) ?: return null
                memDc = dc
                bitmap = bmp
                oldObject = GDI32.INSTANCE.SelectObject(dc, bmp)
                bits = bitsRef.value
                width = outW
                height = outH
            }
            val dc = memDc ?: return null
            gdi.SetStretchBltMode(dc, COLORONCOLOR)
            if (!gdi.StretchBlt(dc, 0, 0, outW, outH, screen, x, y, w, h, SRCCOPY)) return null
            val bytes = bits?.getByteArray(0, outW * outH * 4) ?: return null
            // GDI leaves the alpha byte at zero; without this the photo draws fully see-through.
            var i = 3
            while (i < bytes.size) {
                bytes[i] = 0xFF.toByte()
                i += 4
            }
            val image =
                Image.makeRaster(
                    ImageInfo(outW, outH, ColorType.BGRA_8888, ColorAlphaType.OPAQUE),
                    bytes,
                    outW * 4,
                )
            if (blurSigma < 0.5f) return image.toComposeImageBitmap()
            // Frost on the CPU side, so it holds on every renderer.
            val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(outW, outH)
            val paint =
                org.jetbrains.skia.Paint().apply {
                    imageFilter = org.jetbrains.skia.ImageFilter.makeBlur(blurSigma, blurSigma, org.jetbrains.skia.FilterTileMode.CLAMP)
                }
            surface.canvas.drawImage(image, 0f, 0f, paint)
            return surface.makeImageSnapshot().toComposeImageBitmap()
        } finally {
            User32.INSTANCE.ReleaseDC(null, screen)
        }
    }

    fun release() {
        memDc?.let { dc ->
            oldObject?.let { GDI32.INSTANCE.SelectObject(dc, it) }
            bitmap?.let { GDI32.INSTANCE.DeleteObject(it) }
            GDI32.INSTANCE.DeleteDC(dc)
        }
        memDc = null
        bitmap = null
        oldObject = null
        bits = null
        width = 0
        height = 0
    }
}

/**
 * The window's HyperGlass: keeps a fresh half-size photo of what is behind [window] (about 30 times a second
 * while it is in front, or always when freezing is off) and draws it as frosted, bent glass.
 */
@Composable
fun HyperGlassWindowLayer(
    window: AwtWindow,
    hwnd: WinDef.HWND,
    dark: Boolean,
    backdrop: com.metrolist.shared.ui.design.glass.WindowGlassBackdrop,
    modifier: Modifier = Modifier,
) {
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    var bounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val grabber = remember { ScreenGrabber() }
    // The photo is half size, so its blur radius is half the on-screen frost.
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val blurSigma by androidx.compose.runtime.rememberUpdatedState(
        Settings.shared.desktopGlassFrost.coerceIn(0, 100) * 0.4f * density / 2f,
    )
    DisposableEffect(grabber) { onDispose { grabber.release() } }

    LaunchedEffect(window, hwnd) {
        withContext(Dispatchers.IO) {
            // The window is left out of captures only for the instant of each photo, so screenshots and screen
            // sharing still see it. Photos are taken when the window moves or resizes, and otherwise every
            // [REFRESH_MS] while it is in front (or always, when freezing is off).
            var lastKey = ""
            var lastGrab = 0L
            while (isActive) {
                val area = bounds
                val origin = WinDef.POINT(0, 0)
                val placed = User32Glass.instance?.ClientToScreen(hwnd, origin) == true
                if (placed && window.isShowing && area.width > 0f && area.height > 0f) {
                    val x = origin.x + area.left.toInt()
                    val y = origin.y + area.top.toInt()
                    val w = area.width.toInt()
                    val h = area.height.toInt()
                    val key = "$x,$y,$w,$h,$blurSigma"
                    val now = System.currentTimeMillis()
                    val awake = window.isActive || !Settings.shared.desktopGlassFreeze
                    if (key != lastKey || picture == null || (awake && now - lastGrab > REFRESH_MS)) {
                        val user32 = User32Glass.instance
                        runCatching { user32?.SetWindowDisplayAffinity(hwnd, WDA_EXCLUDEFROMCAPTURE) }
                        runCatching { DwmGlass.instance?.DwmFlush() }
                        grabber.grab(x, y, w, h, blurSigma)?.let { picture = it }
                        runCatching { user32?.SetWindowDisplayAffinity(hwnd, WDA_NONE) }
                        lastKey = key
                        lastGrab = now
                    }
                }
                delay(40)
            }
        }
    }

    val settings = Settings.shared
    val tintAlpha = settings.desktopGlassTint.coerceIn(0, 100) / 100f
    Box(modifier.onGloballyPositioned { bounds = it.boundsInWindow() }) {
        HyperGlassWindowBackdrop(
            picture = picture,
            backdrop = backdrop,
            tint = (if (dark) Color(0xFF121218) else Color(0xFFF4F4F6)).copy(alpha = tintAlpha),
            saturation = 1f + settings.desktopGlassColour.coerceIn(0, 100) / 100f,
            refraction = glassRefraction(),
            cornerRadius = 8.dp,
            modifier = Modifier.fillMaxSize(),
        )
    }
}


/** How far in the glass bends what is behind it (the Refraction slider). */
fun glassRefraction(): androidx.compose.ui.unit.Dp = (Settings.shared.desktopGlassEdge.coerceIn(0, 100) * 0.3f).dp
