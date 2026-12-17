package com.metrolist.desktop.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.playback.ListenTogetherState
import com.metrolist.desktop.state.playback.LyricsState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.window.glassRim
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.cast
import com.metrolist.shared.generated.resources.fullscreen
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.now_playing
import com.metrolist.shared.generated.resources.repeat
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.video
import com.metrolist.shared.generated.resources.volume
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.isLikedAsState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.utils.ShareUrls
import org.jetbrains.compose.resources.stringResource

/** The AllanK glass card player is used for the standard player type with a normal (not full-bleed) cover. */
internal fun usesGlassCardPlayer(): Boolean =
    Settings.shared.playerType != PlayerType.CLASSIC &&
        Settings.shared.playerType != PlayerType.VINTAGE &&
        !usesFullscreenPlayerArtwork()

/**
 * The song on a large glass card (cover beside the title, seek bar and controls under them) with a glass
 * panel beside it holding the queue, or the lyrics while they are switched on. Narrow windows fall back to
 * the side-by-side layout.
 */
@Composable
internal fun GlassCardPlayerLayout(
    currentTrack: SongItem?,
    toggleWindowFullscreen: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 1000.dp || maxHeight < 520.dp) {
            WidePlayerLayout(currentTrack, toggleWindowFullscreen)
            return@BoxWithConstraints
        }
        val playerMenu = rememberCursorContextMenuState()
        val dialogs = remember { PlayerDialogState() }
        val ink = playerContentColor()
        val sideWidth = (maxWidth * 0.27f).coerceIn(300.dp, 420.dp)
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .cursorContextMenu(playerMenu)
                    .padding(start = 48.dp, end = 48.dp, top = 64.dp, bottom = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            GlassPanel(ink, 28.dp, Modifier.weight(1f).fillMaxHeight()) {
                GlassCardContent(currentTrack, ink, playerMenu, dialogs, toggleWindowFullscreen)
            }
            GlassPanel(ink, 28.dp, Modifier.width(sideWidth).fillMaxHeight(), fill = 0.05f) {
                if (UiState.showLyricsDrawer) {
                    Box(Modifier.fillMaxSize().padding(8.dp)) { LyricsSection(textSizeMultiplier = 1.1f) }
                } else {
                    MaterialTheme(colorScheme = MaterialTheme.colorScheme.onPlayerGlass(ink)) {
                        DesktopQueueContent(
                            onDismiss = {},
                            colorScheme = MaterialTheme.colorScheme,
                            glass = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
        PlayerDialogs(dialogs)
    }
}

@Composable
internal fun GlassPanel(
    ink: Color,
    radius: Dp,
    modifier: Modifier,
    fill: Float = 0.08f,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .glassRim(shape)
            .clip(shape)
            .background(ink.copy(alpha = fill)),
    ) { content() }
}

@Composable
private fun GlassCardContent(
    currentTrack: SongItem?,
    ink: Color,
    playerMenu: com.metrolist.shared.ui.menu.CursorContextMenuState,
    dialogs: PlayerDialogState,
    toggleWindowFullscreen: () -> Unit,
) {
    val guest = ListenTogetherState.isListenTogetherGuest()
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 44.dp, vertical = 36.dp), contentAlignment = Alignment.Center) {
        val artSize = minOf(maxWidth * 0.42f, maxHeight - 230.dp, 440.dp).coerceAtLeast(140.dp)
        Column(
            modifier = Modifier.widthIn(max = 980.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                FullscreenArtwork(currentTrack, Modifier.size(artSize))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(Res.string.now_playing).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 1.2.sp,
                        color = ink.copy(alpha = 0.6f),
                    )
                    PlayerTrackHeader(
                        currentTrack = currentTrack,
                        textColor = ink,
                        titleStyle = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                        artistStyle = MaterialTheme.typography.titleLarge,
                        actions = {},
                        titleMaxLines = 2,
                    )
                    ActiveLyricsLine(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val liked = currentTrack?.let { SongLikeState.isLikedAsState(it.id) } == true
                        GlassRoundButton(
                            icon = if (liked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                            label = stringResource(Res.string.action_like),
                            ink = ink,
                            active = liked,
                            onClick = { currentTrack?.let { PlayerState.toggleLike(it) } },
                        )
                        GlassRoundButton(
                            icon = MetrolistIcons.Outlined.Share,
                            label = stringResource(Res.string.share),
                            ink = ink,
                            onClick = { currentTrack?.let { AppState.copyToClipboard(ShareUrls.song(it.id)) } },
                        )
                        GlassRoundButton(
                            icon = MetrolistIcons.Default.Lyrics,
                            label = stringResource(Res.string.lyrics),
                            ink = ink,
                            active = UiState.showLyricsDrawer,
                            onClick = { LyricsState.toggleLyricsDrawer() },
                        )
                        PlayerMoreMenu(playerMenu, dialogs) {
                            GlassRoundButton(
                                icon = MetrolistIcons.Default.MoreVert,
                                label = stringResource(Res.string.more_options),
                                ink = ink,
                                active = playerMenu.expanded,
                                onClick = { playerMenu.openAnchored() },
                                modifier = Modifier.navigationPopupSource(),
                            )
                        }
                    }
                }
            }

            PlayerProgressSection()

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.width(200.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!guest) {
                        PlainIconButton(
                            icon = MetrolistIcons.Rounded.Shuffle,
                            label = stringResource(Res.string.shuffle),
                            ink = ink,
                            active = PlayerState.shuffleEnabled,
                            onClick = { PlayerState.toggleShuffle() },
                        )
                        PlainIconButton(
                            icon = if (PlayerState.repeatMode == RepeatMode.ONE) MetrolistIcons.Rounded.RepeatOne else MetrolistIcons.Rounded.Repeat,
                            label = stringResource(Res.string.repeat),
                            ink = ink,
                            active = PlayerState.repeatMode != RepeatMode.OFF,
                            onClick = { PlayerState.cycleRepeatMode() },
                        )
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (!guest) PlayerTransportControls(buttonHeight = 64.dp)
                }
                Row(
                    Modifier.width(200.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val volume = PlayerState.volume
                    PlainIconButton(
                        icon =
                            when {
                                volume <= 0f -> MetrolistIcons.AutoMirrored.Filled.VolumeOff
                                volume < 0.5f -> MetrolistIcons.AutoMirrored.Filled.VolumeDown
                                else -> MetrolistIcons.AutoMirrored.Filled.VolumeUp
                            },
                        label = stringResource(Res.string.volume),
                        ink = ink,
                        active = true,
                        onClick = { PlayerState.setVolumeLevel(if (volume > 0f) 0f else 0.7f) },
                    )
                    ThinSlider(volume, { PlayerState.setVolumeLevel(it) }, ink, Modifier.width(110.dp))
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth(),
            ) {
                PlainIconButton(
                    icon = MetrolistIcons.Outlined.Bedtime,
                    label = stringResource(Res.string.sleep_timer),
                    ink = ink,
                    onClick = { dialogs.showSleep = true },
                )
                if (!guest) {
                    PlainIconButton(
                        icon = MetrolistIcons.Outlined.Cast,
                        label = stringResource(Res.string.cast),
                        ink = ink,
                        onClick = { dialogs.showCast = true },
                    )
                }
                if (shouldShowVideoButton()) {
                    PlainIconButton(
                        icon = MetrolistIcons.Filled.Movie,
                        label = stringResource(Res.string.video),
                        ink = ink,
                        onClick = { PlayerState.toggleFullscreenVideo() },
                    )
                }
                PlainIconButton(
                    icon = if (PlayerState.isFullscreen || UiState.isNativeFullscreen) MetrolistIcons.Outlined.FullscreenExit else MetrolistIcons.Outlined.Fullscreen,
                    label = stringResource(Res.string.fullscreen),
                    ink = ink,
                    onClick = toggleWindowFullscreen,
                )
            }
        }
    }
}

/** A round glass button: a faint fill with a lit rim; white fill while [active]. */
@Composable
internal fun GlassRoundButton(
    icon: ImageVector,
    label: String,
    ink: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) = HoverName(label) {
    Box(
        modifier
            .size(44.dp)
            .glassRim(CircleShape)
            .clip(CircleShape)
            .background(if (active) ink.copy(alpha = 0.9f) else ink.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (active) inkContrast(ink) else ink, modifier = Modifier.size(20.dp))
    }
}

/** A bare icon: full strength while [active], faded otherwise. */
@Composable
internal fun PlainIconButton(
    icon: ImageVector,
    label: String,
    ink: Color,
    onClick: () -> Unit,
    active: Boolean = false,
) = HoverName(label) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = ink.copy(alpha = if (active) 1f else 0.6f), modifier = Modifier.size(22.dp))
    }
}

/** A thin track with a small round thumb, for the volume. */
@Composable
internal fun ThinSlider(
    value: Float,
    onChange: (Float) -> Unit,
    ink: Color,
    modifier: Modifier,
) {
    Canvas(
        modifier
            .height(24.dp)
            .pointerInput(Unit) { detectTapGestures { onChange((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectDragGestures { change, _ -> onChange((change.position.x / size.width).coerceIn(0f, 1f)) }
            },
    ) {
        val track = 4.dp.toPx()
        val y = size.height / 2
        val x = size.width * value.coerceIn(0f, 1f)
        drawRoundRect(ink.copy(alpha = 0.25f), Offset(0f, y - track / 2), Size(size.width, track), CornerRadius(track / 2))
        drawRoundRect(ink, Offset(0f, y - track / 2), Size(x, track), CornerRadius(track / 2))
        drawCircle(ink, 6.dp.toPx(), Offset(x, y))
    }
}

internal fun inkContrast(ink: Color): Color =
    if (ink.red * 0.3f + ink.green * 0.59f + ink.blue * 0.11f > 0.5f) Color(0xFF141418) else Color.White

/** Colours for app content laid on the player's glass: faint ink panes and ink text instead of solid surfaces. */
internal fun androidx.compose.material3.ColorScheme.onPlayerGlass(ink: Color): androidx.compose.material3.ColorScheme =
    copy(
        surface = Color.Transparent,
        surfaceDim = Color.Transparent,
        surfaceBright = ink.copy(alpha = 0.10f),
        surfaceContainerLowest = ink.copy(alpha = 0.04f),
        surfaceContainerLow = ink.copy(alpha = 0.06f),
        surfaceContainer = ink.copy(alpha = 0.08f),
        surfaceContainerHigh = ink.copy(alpha = 0.11f),
        // The queue's toolbar redraws these at 85% opacity, so they are a deep tone of the ink, not a see-through one.
        surfaceContainerHighest = lerp(inkContrast(ink), ink, 0.16f),
        tertiaryFixedDim = ink,
        onTertiaryFixedVariant = inkContrast(ink),
        primary = ink,
        secondary = ink.copy(alpha = 0.7f),
        surfaceVariant = ink.copy(alpha = 0.10f),
        onSurface = ink,
        onSurfaceVariant = ink.copy(alpha = 0.7f),
        primaryContainer = ink.copy(alpha = 0.22f),
        onPrimaryContainer = ink,
        secondaryContainer = ink.copy(alpha = 0.18f),
        onSecondaryContainer = ink,
        tertiaryContainer = ink.copy(alpha = 0.18f),
        onTertiaryContainer = ink,
        outline = ink.copy(alpha = 0.3f),
        outlineVariant = ink.copy(alpha = 0.15f),
    )

/**
 * The glass card player's background: AllanK's moving mesh, its four colours made from the cover's
 * accent (the accent itself, a warmer and a cooler neighbour, and a deep shade), drifting while music plays.
 */
@Composable
internal fun GlassCardMeshBackdrop(seedColor: Color) {
    // The cover's own colour, even when the app theme is not taken from the artwork.
    val coverColor = UiState.coverAccentColor ?: seedColor
    val colors = remember(coverColor) { meshColorsFrom(coverColor) }
    com.metrolist.shared.ui.player.AllankMeshBackdrop(
        colors = colors,
        base = Color.Black,
        moving =
            PlayerState.isPlaying && !UiState.videoFullscreenObscuresPlayer &&
                com.metrolist.shared.ui.navigation.rememberNavigationMotion().enabled,
        modifier = Modifier.fillMaxSize(),
    )
}

private fun meshColorsFrom(seed: Color): List<Color> {
    val hsv = FloatArray(3)
    java.awt.Color.RGBtoHSB((seed.red * 255).toInt(), (seed.green * 255).toInt(), (seed.blue * 255).toInt(), hsv)
    val hue = hsv[0] * 360f
    val sat = hsv[1]
    // A grey cover keeps its greys; any coloured cover gets a vivid accent.
    val vivid = if (sat < 0.12f) sat else sat.coerceIn(0.55f, 0.85f)
    return listOf(
        Color.hsv(hue, vivid, 0.78f),
        Color.hsv((hue + 28f) % 360f, vivid * 0.9f, 0.55f),
        Color.hsv((hue + 332f) % 360f, vivid * 0.95f, 0.5f),
        Color.hsv(hue, vivid, 0.32f),
    )
}
