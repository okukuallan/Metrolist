package com.metrolist.desktop.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.now_playing
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.repeat
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.video
import com.metrolist.shared.generated.resources.volume
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.isLikedAsState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.utils.ArtworkBlurStyle
import com.metrolist.shared.utils.ShareUrls
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.min

/**
 * The colours of the playing cover for the Poster player: [main] (its own strongest colour), [mid] and
 * [deep] (darker shades of it), [soft] (a pale tint for secondary text), and [accent] with [onAccent]
 * for the play button: a second colour of the cover when it has one that stands apart, otherwise white.
 */
data class CoverPalette(
    val main: Color,
    val mid: Color,
    val deep: Color,
    val soft: Color,
    val accent: Color,
    val onAccent: Color,
)

private val DefaultPalette =
    CoverPalette(
        main = Color(0xFF3A3A40),
        mid = Color(0xFF222226),
        deep = Color(0xFF0C0C0E),
        soft = Color(0xFFE6E6EA),
        accent = Color.White,
        onAccent = Color(0xFF141418),
    )

/** Reads the cover's colours: hues weighted by how colourful and how present they are. */
internal fun coverPaletteFrom(bitmap: org.jetbrains.skia.Bitmap): CoverPalette {
    val buckets = 18
    val weight = DoubleArray(buckets)
    val satSum = DoubleArray(buckets)
    val hueX = DoubleArray(buckets)
    val hueY = DoubleArray(buckets)
    val stepX = maxOf(1, bitmap.width / 64)
    val stepY = maxOf(1, bitmap.height / 64)
    val hsv = FloatArray(3)
    var pixels = 0
    var y = 0
    while (y < bitmap.height) {
        var x = 0
        while (x < bitmap.width) {
            val c = bitmap.getColor(x, y)
            java.awt.Color.RGBtoHSB((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF, hsv)
            pixels++
            val s = hsv[1]
            val v = hsv[2]
            if (s > 0.15f && v > 0.15f) {
                val b = ((hsv[0] * buckets).toInt()).coerceIn(0, buckets - 1)
                val w = (s * min(1f, v * 1.4f)).toDouble()
                weight[b] += w
                satSum[b] += s * w
                val angle = hsv[0] * 2 * Math.PI
                hueX[b] += kotlin.math.cos(angle) * w
                hueY[b] += kotlin.math.sin(angle) * w
            }
            x += stepX
        }
        y += stepY
    }
    if (pixels == 0) return DefaultPalette
    fun hueOf(b: Int): Float = (((Math.atan2(hueY[b], hueX[b]) / (2 * Math.PI) + 1.0) % 1.0) * 360.0).toFloat()
    // Spread each bucket into its neighbours, so a hue split across two buckets still counts as one colour.
    val score = DoubleArray(buckets) { weight[it] + 0.5 * (weight[(it + 1) % buckets] + weight[(it + buckets - 1) % buckets]) }
    val top = score.indices.maxByOrNull { score[it] } ?: 0
    // A cover with hardly any colour (black and white photos) keeps neutral greys.
    if (weight.sum() / pixels < 0.06) return DefaultPalette
    val hue = hueOf(top)
    val sat = (satSum[top] / weight[top]).toFloat()
    val s1 = sat.coerceIn(0.5f, 0.85f)
    val main = Color.hsv(hue, s1, 0.72f)
    val mid = Color.hsv(hue, sat.coerceIn(0.5f, 0.9f), 0.38f)
    val deep = Color.hsv(hue, (sat * 0.9f).coerceIn(0.35f, 0.9f), 0.12f)
    val soft = Color.hsv(hue, min(sat, 0.22f), 0.97f)
    val second =
        weight.indices
            .filter { b ->
                weight[b] > 0 && run {
                    val d = abs(hueOf(b) - hue)
                    min(d, 360f - d) >= 45f
                } && score[b] >= score[top] * 0.12
            }.maxByOrNull { score[it] }
    return if (second != null) {
        val h2 = hueOf(second)
        val s2 = (satSum[second] / weight[second]).toFloat()
        CoverPalette(main, mid, deep, soft, Color.hsv(h2, s2.coerceIn(0.3f, 0.6f), 0.9f), Color.hsv(hue, 0.7f, 0.22f))
    } else {
        CoverPalette(main, mid, deep, soft, Color.White, Color.hsv(hue, s1.coerceAtLeast(0.7f), 0.62f))
    }
}

/** The Poster layout needs room: smaller windows keep the glass card's side-by-side fallback. */
internal fun posterFits(
    width: Dp,
    height: Dp,
): Boolean = width >= 1000.dp && height >= 520.dp

@Composable
private fun animatedPalette(): CoverPalette {
    val p = UiState.coverPalette ?: DefaultPalette
    val main by animateColorAsState(p.main, label = "posterMain")
    val mid by animateColorAsState(p.mid, label = "posterMid")
    val deep by animateColorAsState(p.deep, label = "posterDeep")
    val soft by animateColorAsState(p.soft, label = "posterSoft")
    val accent by animateColorAsState(p.accent, label = "posterAccent")
    val onAccent by animateColorAsState(p.onAccent, label = "posterOnAccent")
    return CoverPalette(main, mid, deep, soft, accent, onAccent)
}

/**
 * The Poster background: the cover, sharp, fills the left of the window and fades into the rest, which
 * is the same cover blurred and mixed with a gradient of its own colours.
 */
@Composable
internal fun PosterBackdrop(seedColor: Color) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (!posterFits(maxWidth, maxHeight)) {
            GlassCardMeshBackdrop(seedColor)
            return@BoxWithConstraints
        }
        val p = animatedPalette()
        val url = PlayerState.currentArtworkUrl.orEmpty()
        Box(Modifier.fillMaxSize().background(p.deep))
        if (url.isNotBlank()) {
            AsyncImage(
                url = url,
                artworkPreview = PlayerState.artworkPreview,
                modifier = Modifier.fillMaxSize(),
                shape = RectangleShape,
                contentScale = ContentScale.Crop,
                saturation = 1.8f,
                blur =
                    ArtworkBlurStyle(
                        radius = 90.dp,
                        backgroundColor = p.deep,
                        scale = 1.4f,
                        edgeTreatment = BlurredEdgeTreatment.Unbounded,
                        scrimColor = Color.Black.copy(alpha = 0.12f),
                    ),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.55f }
                .background(Brush.linearGradient(0f to p.main, 0.45f to p.mid, 1f to p.deep)),
        )
        val coverWidth = maxWidth * 0.57f
        // A light veil under the details on the right, so white text reads on bright covers.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.49f to Color.Transparent,
                        0.62f to Color.Black.copy(alpha = 0.22f),
                        1f to Color.Black.copy(alpha = 0.22f),
                    ),
                ),
        )
        if (url.isNotBlank()) {
            Box(
                Modifier
                    .width(coverWidth)
                    .fillMaxHeight()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.horizontalGradient(0.5f to Color.Black, 0.98f to Color.Transparent),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                AsyncImage(
                    url = url,
                    artworkPreview = PlayerState.artworkPreview,
                    modifier = Modifier.fillMaxSize(),
                    shape = RectangleShape,
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

/**
 * The Poster player's details on the right of the window: the title, the seek bar and controls coloured
 * from the cover, a row of plain buttons, and a glass panel with the queue (or the lyrics while they are on).
 */
@Composable
internal fun PosterPlayerLayout(
    currentTrack: SongItem?,
    toggleWindowFullscreen: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (!posterFits(maxWidth, maxHeight)) {
            WidePlayerLayout(currentTrack, toggleWindowFullscreen)
            return@BoxWithConstraints
        }
        val p = animatedPalette()
        val ink = Color.White
        val playerMenu = rememberCursorContextMenuState()
        val dialogs = remember { PlayerDialogState() }
        val guest = ListenTogetherState.isListenTogetherGuest()
        Column(
            Modifier
                .fillMaxHeight()
                .padding(start = maxWidth * 0.55f, end = 56.dp, top = 56.dp, bottom = 32.dp)
                .cursorContextMenu(playerMenu),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(Res.string.now_playing).uppercase(),
                    color = p.onAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.4.sp,
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(p.accent)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                )
                currentTrack?.album?.name?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = ink.copy(alpha = 0.75f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(14.dp))
            PlayerTrackHeader(
                currentTrack = currentTrack,
                textColor = ink,
                titleStyle = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 50.sp, lineHeight = 54.sp),
                artistStyle = MaterialTheme.typography.headlineSmall,
                actions = {},
                titleMaxLines = 2,
            )
            ActiveLyricsLine(modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            Spacer(Modifier.height(18.dp))
            PlayerProgressSection(color = p.accent)
            Spacer(Modifier.height(18.dp))
            // The dock: one glass pill holding the playback controls, the main actions and the volume dial.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val dockShape = RoundedCornerShape(50)
                Row(
                    Modifier
                        .glassRim(dockShape)
                        .clip(dockShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (!guest) {
                        PlainIconButton(
                            icon = MetrolistIcons.Rounded.Shuffle,
                            label = stringResource(Res.string.shuffle),
                            ink = ink,
                            active = PlayerState.shuffleEnabled,
                            onClick = { PlayerState.toggleShuffle() },
                        )
                        PosterSkip(MetrolistIcons.Rounded.SkipPrevious, stringResource(Res.string.previous)) {
                            if (PlayerState.canSkipPrevious) PlayerState.skipPrevious()
                        }
                        val playing = PlayerState.isPlaying
                        val playLabel = stringResource(if (playing) Res.string.pause else Res.string.play)
                        HoverName(playLabel) {
                            Box(
                                Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(p.accent)
                                    .clickable { PlayerState.togglePlay() }
                                    .semantics { contentDescription = playLabel },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (playing) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                                    null,
                                    tint = p.onAccent,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        PosterSkip(MetrolistIcons.Rounded.SkipNext, stringResource(Res.string.next)) { PlayerState.skipNext() }
                        PlainIconButton(
                            icon = if (PlayerState.repeatMode == RepeatMode.ONE) MetrolistIcons.Rounded.RepeatOne else MetrolistIcons.Rounded.Repeat,
                            label = stringResource(Res.string.repeat),
                            ink = ink,
                            active = PlayerState.repeatMode != RepeatMode.OFF,
                            onClick = { PlayerState.cycleRepeatMode() },
                        )
                        DockDivider()
                    }
                    val liked = currentTrack?.let { SongLikeState.isLikedAsState(it.id) } == true
                    PlainIconButton(
                        icon = if (liked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                        label = stringResource(Res.string.action_like),
                        ink = ink,
                        active = liked,
                        onClick = { currentTrack?.let { PlayerState.toggleLike(it) } },
                    )
                    PlainIconButton(
                        icon = MetrolistIcons.Default.Lyrics,
                        label = stringResource(Res.string.lyrics),
                        ink = ink,
                        active = UiState.showLyricsDrawer,
                        onClick = { LyricsState.toggleLyricsDrawer() },
                    )
                    PlainIconButton(
                        icon = MetrolistIcons.Outlined.Bedtime,
                        label = stringResource(Res.string.sleep_timer),
                        ink = ink,
                        onClick = { dialogs.showSleep = true },
                    )
                    PlayerMoreMenu(playerMenu, dialogs) {
                        Box(Modifier.navigationPopupSource()) {
                            PlainIconButton(
                                icon = MetrolistIcons.Default.MoreVert,
                                label = stringResource(Res.string.more_options),
                                ink = ink,
                                active = playerMenu.expanded,
                                onClick = { playerMenu.openAnchored() },
                            )
                        }
                    }
                    DockDivider()
                    VolumeDial(p.accent, stringResource(Res.string.volume))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = 0.75f },
            ) {
                if (!guest) {
                    PlainIconButton(
                        icon = MetrolistIcons.Outlined.Cast,
                        label = stringResource(Res.string.cast),
                        ink = ink,
                        onClick = { dialogs.showCast = true },
                    )
                }
                PlainIconButton(
                    icon = MetrolistIcons.Outlined.Share,
                    label = stringResource(Res.string.share),
                    ink = ink,
                    onClick = { currentTrack?.let { AppState.copyToClipboard(ShareUrls.song(it.id)) } },
                )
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
            Spacer(Modifier.height(18.dp))
            val shape = RoundedCornerShape(22.dp)
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .glassRim(shape)
                    .clip(shape)
                    .background(Color.Black.copy(alpha = 0.18f)),
            ) {
                if (UiState.showLyricsDrawer) {
                    Box(Modifier.fillMaxSize().padding(8.dp)) { LyricsSection(textSizeMultiplier = 1f) }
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
private fun PosterSkip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) = HoverName(label) {
    Box(
        Modifier
            .size(52.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(36.dp))
    }
}

/** Shows [label] in a small dark pill above [content] after the pointer rests on it for a moment. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun HoverName(
    label: String,
    content: @Composable () -> Unit,
) {
    androidx.compose.foundation.TooltipArea(
        tooltip = {
            Text(
                label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xEE1C1C20))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        },
        delayMillis = 450,
        tooltipPlacement =
            androidx.compose.foundation.TooltipPlacement.ComponentRect(
                anchor = Alignment.TopCenter,
                alignment = Alignment.TopCenter,
                offset = androidx.compose.ui.unit.DpOffset(0.dp, (-6).dp),
            ),
    ) { content() }
}

@Composable
private fun DockDivider() {
    Box(Modifier.padding(horizontal = 6.dp).width(1.dp).height(28.dp).background(Color.White.copy(alpha = 0.18f)))
}

/**
 * The volume as a small round dial: an arc filling in the cover's accent. Scroll over it or drag up and
 * down to change it; a click mutes and unmutes. Hovering shows the level.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun VolumeDial(
    accent: Color,
    label: String,
) {
    val volume = PlayerState.volume
    val restore = remember { floatArrayOf(0.7f) }
    val percent = (volume * 100).toInt()
    HoverName("$label $percent%") {
        Box(
            Modifier
                .size(46.dp)
                .glassRim(CircleShape)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .onPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Scroll) { e ->
                    val dy = e.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                    PlayerState.setVolumeLevel((PlayerState.volume - dy * 0.05f).coerceIn(0f, 1f))
                }.pointerInput(Unit) {
                    detectVerticalDragGestures { _, drag ->
                        PlayerState.setVolumeLevel((PlayerState.volume - drag / 220f).coerceIn(0f, 1f))
                    }
                }.clickable {
                    if (PlayerState.volume > 0f) {
                        restore[0] = PlayerState.volume
                        PlayerState.setVolumeLevel(0f)
                    } else {
                        PlayerState.setVolumeLevel(restore[0].coerceAtLeast(0.1f))
                    }
                }.semantics { contentDescription = "$label $percent%" },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Canvas(Modifier.size(38.dp)) {
                val stroke = 3.5.dp.toPx()
                val inset = stroke / 2
                val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
                val style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawArc(Color.White.copy(alpha = 0.2f), 135f, 270f, false, topLeft, arcSize, style = style)
                if (volume > 0f) drawArc(accent, 135f, 270f * volume.coerceIn(0f, 1f), false, topLeft, arcSize, style = style)
            }
            Icon(
                when {
                    volume <= 0f -> MetrolistIcons.AutoMirrored.Filled.VolumeOff
                    volume < 0.5f -> MetrolistIcons.AutoMirrored.Filled.VolumeDown
                    else -> MetrolistIcons.AutoMirrored.Filled.VolumeUp
                },
                null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
