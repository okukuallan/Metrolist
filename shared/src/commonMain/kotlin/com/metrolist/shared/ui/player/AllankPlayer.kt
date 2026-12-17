/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * The phone player's parts in AllanK's design (AllanK, GPL-3.0, github.com/justshivv/AllanK):
 * the "Playing from" header, the title row with its round like and menu buttons, the bare
 * play and skip glyphs, the volume bar, and the bottom row of lyrics, the sleep and output
 * pill, and the queue. Glyphs and icons are drawn as AllanK draws them.
 */

package com.metrolist.shared.ui.player

import androidx.compose.animation.animateColorAsState
import kotlin.math.sqrt
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** AllanK's player icons, on its 24-unit grid. */
internal object AllankIcons {
    private fun symbol(
        name: String,
        path: String,
    ): ImageVector =
        ImageVector
            .Builder(name, 24.dp, 24.dp, 24f, 24f)
            .apply {
                addPath(PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color.Black))
            }.build()

    val Bedtime by lazy {
        symbol(
            "Bedtime",
            "M12.1 22q-2.1 0-3.937-.8t-3.2-2.162t-2.163-3.2T2 11.9q0-3.2 1.8-5.8t4.825-3.65q.55-.2 1.025.138t.45.912q-.075 2.125.675 4.05t2.25 3.425t3.425 2.25t4.05.675q.65-.025.963.438t.112 1.037q-1.1 3-3.687 4.813T12.1 22m0-2q2.2 0 4.075-1.1t2.95-3.025q-2.15-.2-4.075-1.088t-3.45-2.412t-2.425-3.45T8.1 4.85Q6.175 5.925 5.088 7.813T4 11.9q0 3.375 2.363 5.738T12.1 20m-.5-7.625",
        )
    }
    val Phone by lazy {
        symbol(
            "Phone",
            "M7 23q-.825 0-1.412-.587T5 21V3q0-.825.588-1.412T7 1h10q.825 0 1.413.588T19 3v3.1q.45.175.725.55T20 7.5v2q0 .475-.275.85T19 10.9V21q0 .825-.587 1.413T17 23zm0-2h10V3H7zm0 0V3zm5.713-15.288Q13 5.425 13 5t-.288-.712T12 4t-.712.288T11 5t.288.713T12 6t.713-.288",
        )
    }
    val Queue by lazy {
        symbol(
            "Queue",
            "M10 19q-.425 0-.712-.288T9 18t.288-.712T10 17h10q.425 0 .713.288T21 18t-.288.713T20 19zm0-6q-.425 0-.712-.288T9 12t.288-.712T10 11h10q.425 0 .713.288T21 12t-.288.713T20 13zm0-6q-.425 0-.712-.288T9 6t.288-.712T10 5h10q.425 0 .713.288T21 6t-.288.713T20 7zM5 20q-.825 0-1.412-.587T3 18t.588-1.412T5 16t1.413.588T7 18t-.587 1.413T5 20m0-6q-.825 0-1.412-.587T3 12t.588-1.412T5 10t1.413.588T7 12t-.587 1.413T5 14M3.588 7.413Q3 6.825 3 6t.588-1.412T5 4t1.413.588T7 6t-.587 1.413T5 8t-1.412-.587",
        )
    }
    val HighQuality by lazy {
        symbol(
            "HighQuality",
            "M14.75 15v.75q0 .325.213.538t.537.212t.538-.213t.212-.537V15H17q.425 0 .713-.288T18 14v-4q0-.425-.288-.712T17 9h-3q-.425 0-.712.288T13 10v4q0 .425.288.713T14 15zM7.5 13h2v1.25q0 .325.213.538t.537.212t.538-.213t.212-.537v-4.5q0-.325-.213-.537T10.25 9t-.537.213t-.213.537v1.75h-2V9.75q0-.325-.213-.537T6.75 9t-.537.213T6 9.75v4.5q0 .325.213.538T6.75 15t.538-.213t.212-.537zm7 .5v-3h2v3zM4 20q-.825 0-1.412-.587T2 18V6q0-.825.588-1.412T4 4h16q.825 0 1.413.588T22 6v12q0 .825-.587 1.413T20 20z",
        )
    }
    val VolumeDown by lazy {
        symbol(
            "VolumeDown",
            "M9 15H6q-.425 0-.712-.288T5 14v-4q0-.425.288-.712T6 9h3l3.3-3.3q.475-.475 1.088-.213t.612.938v11.15q0 .675-.612.938T12.3 18.3zm9.5-3q0 1.05-.475 1.988t-1.25 1.537q-.25.15-.512.013T16 15.1V8.85q0-.3.263-.437t.512.012q.775.625 1.25 1.575t.475 2",
        )
    }
    val VolumeUp by lazy {
        symbol(
            "VolumeUp",
            "M19 11.975q0-2.075-1.1-3.787t-2.95-2.563q-.375-.175-.55-.537t-.05-.738q.15-.4.538-.575t.787 0Q18.1 4.85 19.55 7.063T21 11.974t-1.45 4.913t-3.875 3.287q-.4.175-.788 0t-.537-.575q-.125-.375.05-.737t.55-.538q1.85-.85 2.95-2.562t1.1-3.788M7 15H4q-.425 0-.712-.288T3 14v-4q0-.425.288-.712T4 9h3l3.3-3.3q.475-.475 1.088-.213t.612.938v11.15q0 .675-.612.938T10.3 18.3zm9.5-3q0 1.05-.475 1.988t-1.25 1.537q-.25.15-.513.013T14 15.1V8.85q0-.3.263-.437t.512.012q.775.625 1.25 1.575t.475 2",
        )
    }
    val MoreHoriz by lazy {
        symbol(
            "MoreHoriz",
            "M6 14q-.825 0-1.412-.587T4 12t.588-1.412T6 10t1.413.588T8 12t-.587 1.413T6 14m6 0q-.825 0-1.412-.587T10 12t.588-1.412T12 10t1.413.588T14 12t-.587 1.413T12 14m6 0q-.825 0-1.412-.587T16 12t.588-1.412T18 10t1.413.588T20 12t-.587 1.413T18 14",
        )
    }
    val HeartOutline by lazy {
        symbol(
            "HeartOutline",
            "M11.288 20.2q-.363-.125-.638-.4l-1.725-1.575q-2.65-2.425-4.787-4.812T2 8.15Q2 5.8 3.575 4.225T7.5 2.65q1.325 0 2.5.562t2 1.538q.825-.975 2-1.537t2.5-.563q2.35 0 3.925 1.575T22 8.15q0 2.875-2.125 5.275T15.05 18.25l-1.7 1.55q-.275.275-.637.4t-.713.125t-.712-.125M11.05 6.75q-.725-1.025-1.55-1.562t-2-.538q-1.5 0-2.5 1t-1 2.5q0 1.3.925 2.763t2.213 2.837t2.65 2.575T12 18.3q.85-.775 2.213-1.975t2.65-2.575t2.212-2.837T20 8.15q0-1.5-1-2.5t-2.5-1q-1.175 0-2 .538T12.95 6.75q-.175.25-.425.375T12 7.25t-.525-.125t-.425-.375m.95 4.725",
        )
    }
    val Heart by lazy {
        symbol(
            "Heart",
            "M11.288 20.2q-.363-.125-.638-.4l-1.725-1.575q-2.65-2.425-4.787-4.812T2 8.15Q2 5.8 3.575 4.225T7.5 2.65q1.325 0 2.5.562t2 1.538q.825-.975 2-1.537t2.5-.563q2.35 0 3.925 1.575T22 8.15q0 2.875-2.125 5.275T15.05 18.25l-1.7 1.55q-.275.275-.637.4t-.713.125t-.712-.125",
        )
    }

    /** A rounded speech bubble, outlined, with two quote marks inside. */
    val Lyrics by lazy {
        ImageVector
            .Builder("Lyrics", 24.dp, 24.dp, 24f, 24f)
            .apply {
                path(
                    fill = null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2f,
                    strokeLineJoin = StrokeJoin.Round,
                    strokeLineCap = StrokeCap.Round,
                ) {
                    moveTo(6f, 3.5f)
                    horizontalLineTo(18f)
                    arcToRelative(2.5f, 2.5f, 0f, false, true, 2.5f, 2.5f)
                    verticalLineTo(14.5f)
                    arcToRelative(2.5f, 2.5f, 0f, false, true, -2.5f, 2.5f)
                    horizontalLineTo(10.5f)
                    lineTo(6.5f, 20.5f)
                    verticalLineTo(17f)
                    horizontalLineTo(6f)
                    arcToRelative(2.5f, 2.5f, 0f, false, true, -2.5f, -2.5f)
                    verticalLineTo(6f)
                    arcToRelative(2.5f, 2.5f, 0f, false, true, 2.5f, -2.5f)
                    close()
                }
                path(fill = SolidColor(Color.Black)) {
                    quoteMark(8.6f, 8.6f)
                    quoteMark(12.8f, 8.6f)
                }
            }.build()
    }

    private fun PathBuilder.quoteMark(
        x: Float,
        y: Float,
    ) {
        moveTo(x, y)
        horizontalLineToRelative(2.6f)
        verticalLineToRelative(2.4f)
        curveToRelative(0f, 1.5f, -0.7f, 2.5f, -2.1f, 2.9f)
        lineToRelative(-0.35f, -0.85f)
        curveToRelative(0.7f, -0.3f, 1.05f, -0.8f, 1.1f, -1.45f)
        horizontalLineTo(x)
        close()
    }
}

/** The fill behind AllanK's round player buttons: the content colour, faint. */
private const val ALLANK_BUTTON_TINT = 0.14f

/** The grab pill and "Playing from" line at the top of the player; a tap collapses it. */
@Composable
internal fun AllankPlayingFrom(
    text: String?,
    collapseLabel: String,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = LocalContentColor.current
    Column(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = collapseLabel,
                onClick = onCollapse,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(ink.copy(alpha = 0.32f)),
        )
        Spacer(Modifier.height(10.dp))
        if (!text.isNullOrBlank()) {
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = ink.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 48.dp),
            )
        }
    }
}

/** AllanK's round like and menu buttons beside the title. */
@Composable
internal fun AllankTitleActions(
    liked: Boolean,
    likeLabel: String,
    unlikeLabel: String,
    moreLabel: String,
    onLike: () -> Unit,
    onMore: () -> Unit,
    likeColor: Color = Color(0xFFFF4F6D),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val heartTint by animateColorAsState(if (liked) likeColor else LocalContentColor.current, label = "allankHeart")
        val pop = remember { Animatable(1f) }
        var likes by remember { mutableIntStateOf(0) }
        LaunchedEffect(likes) {
            if (likes == 0) return@LaunchedEffect
            pop.snapTo(0.7f)
            pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
        }
        AllankRoundButton(
            icon = if (liked) AllankIcons.Heart else AllankIcons.HeartOutline,
            label = if (liked) unlikeLabel else likeLabel,
            tint = heartTint,
            iconScale = { pop.value },
            onClick = {
                if (!liked) likes++
                onLike()
            },
        )
        Spacer(Modifier.width(10.dp))
        AllankRoundButton(AllankIcons.MoreHoriz, moreLabel, onClick = onMore, iconSize = 26.dp)
    }
}

@Composable
private fun AllankRoundButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = LocalContentColor.current,
    iconSize: Dp = 24.dp,
    iconScale: () -> Float = { 1f },
) {
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(140), label = "allankRoundPress")
    Box(
        Modifier
            .size(46.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }.clip(CircleShape)
            .background(LocalContentColor.current.copy(alpha = ALLANK_BUTTON_TINT))
            .clickable(press, null, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            label,
            Modifier.size(iconSize).graphicsLayer {
                val s = iconScale()
                scaleX = s
                scaleY = s
            },
            tint = tint,
        )
    }
}

// ---------------------------------------------------------------- Transport

/** AllanK's transport: bare skip arrows either side of a large play glyph, a soft disc blooming under a press. */
@Composable
fun AllankTransport(
    isPlaying: Boolean,
    isLoading: Boolean,
    playLabel: String,
    pauseLabel: String,
    previousLabel: String,
    nextLabel: String,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    // 1 is the phone player's size; the desktop's slim bar draws the same controls smaller.
    scale: Float = 1f,
    fill: Boolean = true,
) {
    var nextRolls by remember { mutableIntStateOf(0) }
    var previousRolls by remember { mutableIntStateOf(0) }
    Row(
        (if (fill) modifier.fillMaxWidth() else modifier).height(86.dp * scale),
        horizontalArrangement = if (fill) Arrangement.SpaceEvenly else Arrangement.spacedBy(6.dp * scale),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AllankSkip(forward = false, previousRolls, animate, previousLabel, scale) {
            previousRolls++
            onPrevious()
        }
        AllankPlay(isPlaying, isLoading, animate, if (isPlaying) pauseLabel else playLabel, scale, onTogglePlay)
        AllankSkip(forward = true, nextRolls, animate, nextLabel, scale) {
            nextRolls++
            onNext()
        }
    }
}

@Composable
private fun pressAmount(
    pressed: Boolean,
    animate: Boolean,
): Float {
    val p by animateFloatAsState(
        if (pressed) 1f else 0f,
        if (!animate) tween(0) else if (pressed) spring(dampingRatio = 1f, stiffness = 1_400f) else spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "allankPress",
    )
    return p
}

private fun Modifier.allankButton(
    interaction: MutableInteractionSource,
    label: String,
    onClick: () -> Unit,
) = semantics { contentDescription = label }
    .clickable(interaction, null, role = Role.Button, onClick = onClick)

/** A soft disc behind the glyph that grows and brightens with the press. */
private fun Modifier.drawBloom(
    press: Float,
    ink: Color,
) = drawBehind {
    val r = size.minDimension / 2f
    if (press > 0.01f) drawCircle(ink.copy(alpha = 0.13f * press), radius = r * (0.62f + 0.38f * press))
}

@Composable
private fun AllankPlay(
    isPlaying: Boolean,
    isLoading: Boolean,
    animate: Boolean,
    label: String,
    scale: Float,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val press = pressAmount(interaction.collectIsPressedAsState().value, animate)
    val ink = LocalContentColor.current
    val turn =
        if (isLoading && animate) {
            rememberInfiniteTransition(label = "allankLoading")
                .animateFloat(0f, 1f, infiniteRepeatable(tween(1_100, easing = LinearEasing)), label = "allankTurn")
                .value
        } else {
            0f
        }
    Box(
        Modifier
            .size(82.dp * scale)
            .drawBloom(press, ink)
            .drawBehind {
                if (isLoading) {
                    drawArc(
                        ink.copy(alpha = 0.8f),
                        turn * 360f - 90f,
                        100f,
                        false,
                        topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                        size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                        style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }.allankButton(interaction, label, onClick),
        contentAlignment = Alignment.Center,
    ) {
        PlayPauseGlyph(
            isPlaying,
            ink,
            animate,
            Modifier.size(57.dp * scale).graphicsLayer {
                val s = 1f - 0.16f * press
                scaleX = s
                scaleY = s
            },
        )
    }
}

@Composable
private fun AllankSkip(
    forward: Boolean,
    rolls: Int,
    animate: Boolean,
    label: String,
    scale: Float,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val press = pressAmount(interaction.collectIsPressedAsState().value, animate)
    val ink = LocalContentColor.current
    Box(
        Modifier.size(61.dp * scale).drawBloom(press, ink).allankButton(interaction, label, onClick),
        contentAlignment = Alignment.Center,
    ) {
        SkipGlyph(
            forward,
            rolls,
            ink,
            animate,
            Modifier.size(40.dp * scale).graphicsLayer {
                val s = 1f - 0.16f * press
                scaleX = s
                scaleY = s
            },
        )
    }
}

/** Play folding into pause: a triangle cut down the middle whose halves become the two bars. */
@Composable
private fun PlayPauseGlyph(
    playing: Boolean,
    color: Color,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    val p by animateFloatAsState(
        if (playing) 1f else 0f,
        if (animate) spring(dampingRatio = 0.62f, stiffness = 420f) else tween(0),
        label = "allankPlayPause",
    )
    Canvas(modifier) { drawPlayPause(p, color) }
}

// The two pieces, as points in a unit square: top-left, top-right, bottom-right, bottom-left.
private val PLAY_LEFT = floatArrayOf(0.20f, 0.13f, 0.53f, 0.315f, 0.53f, 0.685f, 0.20f, 0.87f)
private val PLAY_RIGHT = floatArrayOf(0.53f, 0.315f, 0.86f, 0.5f, 0.86f, 0.5f, 0.53f, 0.685f)
private val PAUSE_LEFT = floatArrayOf(0.21f, 0.14f, 0.39f, 0.14f, 0.39f, 0.86f, 0.21f, 0.86f)
private val PAUSE_RIGHT = floatArrayOf(0.61f, 0.14f, 0.79f, 0.14f, 0.79f, 0.86f, 0.61f, 0.86f)

private fun DrawScope.drawPlayPause(
    p: Float,
    color: Color,
) {
    val w = size.minDimension
    // Carried past either end by the spring, the shape holds and swells a little instead.
    val shape = p.coerceIn(0f, 1f)
    val swell = 1f + 0.6f * abs(p - shape)
    val squeeze = (1f - 0.07f * sin(PI.toFloat() * shape)) * swell
    val stroke = Stroke(width = w * 0.09f, join = StrokeJoin.Round)
    scale(squeeze, squeeze) {
        for ((from, to) in listOf(PLAY_LEFT to PAUSE_LEFT, PLAY_RIGHT to PAUSE_RIGHT)) {
            val path = Path()
            for (i in 0 until 4) {
                val x = (from[2 * i] + (to[2 * i] - from[2 * i]) * shape) * w
                val y = (from[2 * i + 1] + (to[2 * i + 1] - from[2 * i + 1]) * shape) * w
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color, style = Fill)
            drawPath(path, color, style = stroke)
        }
    }
}

/** Two arrowheads; each tap rolls them a step on in the direction of travel. */
@Composable
private fun SkipGlyph(
    forward: Boolean,
    rolls: Int,
    color: Color,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    val t = remember { Animatable(1f) }
    LaunchedEffect(rolls) {
        if (rolls == 0 || !animate) return@LaunchedEffect
        t.snapTo(0f)
        t.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }
    Canvas(modifier) {
        val w = size.minDimension
        val nudge = sin(PI.toFloat() * t.value) * w * 0.06f
        scale(if (forward) 1f else -1f, 1f) {
            translate(left = nudge) { drawArrows(t.value, color) }
        }
    }
}

private fun DrawScope.drawArrows(
    t: Float,
    color: Color,
) {
    val w = size.minDimension
    val head = 0.42f * w
    val height = 0.6f * w
    val cy = size.height / 2f
    val start = (size.width - 2 * head) / 2f
    val shift = t * head
    val stroke = Stroke(width = w * 0.06f, join = StrokeJoin.Round)

    fun arrow(
        left: Float,
        scale: Float,
        alpha: Float,
    ) {
        if (scale <= 0.01f || alpha <= 0.01f) return
        val hw = head * scale
        val hh = height * scale
        val path =
            Path().apply {
                moveTo(left, cy - hh / 2f)
                lineTo(left + hw, cy)
                lineTo(left, cy + hh / 2f)
                close()
            }
        val ink = color.copy(alpha = color.alpha * alpha)
        drawPath(path, ink, style = Fill)
        drawPath(path, ink, style = stroke)
    }
    arrow(start, t, t)
    arrow(start + shift, 1f, 1f)
    arrow(start + head + shift, 1f - t, 1f - t)
}

// ---------------------------------------------------------------- Volume

/** A slim volume bar between a quiet and a loud speaker; drag or tap anywhere along it. */
@Composable
internal fun AllankVolumeBar(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    val ink = LocalContentColor.current
    val latest by rememberUpdatedState(onVolumeChange)
    var dragging by remember { mutableFloatStateOf(-1f) }
    val shown = if (dragging >= 0f) dragging else volume.coerceIn(0f, 1f)
    val thickness by animateFloatAsState(if (dragging >= 0f) 10f else 6f, label = "allankVolumeThick")
    Row(
        modifier.fillMaxWidth().height(36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AllankIcons.VolumeDown, null, Modifier.size(20.dp), tint = ink.copy(alpha = 0.7f))
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .semantics { contentDescription = label }
                .pointerInput(Unit) {
                    detectTapGestures { offset -> latest((offset.x / size.width).coerceIn(0f, 1f)) }
                }.pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset -> dragging = (offset.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = { dragging = -1f },
                        onDragCancel = { dragging = -1f },
                    ) { change, _ ->
                        change.consume()
                        dragging = (change.position.x / size.width).coerceIn(0f, 1f)
                        latest(dragging)
                    }
                }.drawBehind {
                    val h = thickness.dp.toPx()
                    val top = (size.height - h) / 2f
                    val r = CornerRadius(h / 2f)
                    drawRoundRect(ink.copy(alpha = 0.22f), Offset(0f, top), Size(size.width, h), r)
                    drawRoundRect(ink, Offset(0f, top), Size(size.width * shown, h), r)
                },
        )
        Spacer(Modifier.width(12.dp))
        Icon(AllankIcons.VolumeUp, null, Modifier.size(20.dp), tint = ink.copy(alpha = 0.7f))
    }
}

// ---------------------------------------------------------------- Bottom row

/** A round toggle that lights up while its page is open. */
@Composable
internal fun AllankGlassToggle(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    size: Dp = 52.dp,
) {
    val bg by animateColorAsState(
        if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent,
        spring(dampingRatio = 1f, stiffness = 500f),
        label = "allankToggle",
    )
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.88f else 1f,
        spring(dampingRatio = if (pressed) 1f else 0.5f, stiffness = if (pressed) 1_200f else 450f),
        label = "allankTogglePress",
    )
    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }.clip(CircleShape)
            .background(bg)
            .clickable(press, null, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(size * 0.5f))
    }
}

/** One button of the pill: the whole segment is the button, lit while [selected]. */
internal class AllankPillItem(
    val icon: ImageVector,
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit,
)

/** Lyrics on the left, the pill of sleep and output in the middle, the queue on the right. */
@Composable
internal fun AllankBottomRow(
    lyricsLabel: String,
    lyricsOpen: Boolean,
    onLyrics: () -> Unit,
    queueLabel: String,
    onQueue: () -> Unit,
    pill: List<AllankPillItem>,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AllankGlassToggle(AllankIcons.Lyrics, lyricsLabel, lyricsOpen, onLyrics)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (pill.isNotEmpty()) {
                Row(
                    Modifier
                        .height(52.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    pill.forEachIndexed { i, item ->
                        if (i > 0) {
                            Box(
                                Modifier
                                    .width(1.dp)
                                    .height(30.dp)
                                    .background(Color.White.copy(alpha = 0.18f)),
                            )
                        }
                        val fill by animateColorAsState(
                            if (item.selected) Color.White.copy(alpha = 0.20f) else Color.Transparent,
                            label = "allankPill",
                        )
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .width(60.dp)
                                .background(fill)
                                .clickable(role = Role.Button, onClickLabel = item.label, onClick = item.onClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(item.icon, item.label, Modifier.size(24.dp))
                        }
                    }
                }
            }
        }
        AllankGlassToggle(AllankIcons.Queue, queueLabel, false, onQueue)
    }
}

/** Where the sound is playing (or the sleep timer's time left), under the bottom row. */
@Composable
internal fun AllankDeviceLine(
    text: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = if (highlighted) MaterialTheme.colorScheme.primary else LocalContentColor.current.copy(alpha = 0.7f),
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
    )
}

/** AllanK's quality label: "Good Quality · 157 kbps" for a YouTube stream. */
internal fun allankQualityLabel(bitrate: Int?): String? {
    val kbps = (bitrate ?: 0) / 1000
    if (kbps <= 0) return null
    val tier = if (kbps >= 128) "Good Quality" else "Standard Quality"
    return "$tier · $kbps kbps"
}

/** The HQ mark and quality label in the middle of the seek bar's time row. */
@Composable
internal fun AllankQualityLabel(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(AllankIcons.HighQuality, null, Modifier.size(16.dp), tint = LocalContentColor.current.copy(alpha = 0.7f))
        Spacer(Modifier.width(5.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = LocalContentColor.current.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Normal,
        )
    }
}

// ---------------------------------------------------------------- Seek bar

/**
 * AllanK's seek bar as it ships: a slim straight track, a round dot at the playing point,
 * and three soft waves rolling along the whole bar, bright over the played part and dimmed
 * past it, flattening while the bar is dragged. The track thickens under the finger.
 * AllanK moves its waves with the music's levels; here they roll at an even, gentle pace.
 */
@Composable
fun AllankSeekTrack(
    fraction: () -> Float,
    buffered: () -> Float,
    playing: Boolean,
    enabled: Boolean,
    loading: Boolean,
    onDrag: (Float) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
) {
    val ink = color
    val scheme = MaterialTheme.colorScheme
    var dragging by remember { mutableStateOf(false) }
    val latestDrag by rememberUpdatedState(onDrag)
    val latestRelease by rememberUpdatedState(onRelease)
    val trackDp by animateDpAsState(if (dragging) 10.dp else 5.dp, label = "allankTrack")
    val thumbDp by animateDpAsState(if (dragging) 0.dp else 7.5.dp, label = "allankThumb")
    val waveScale by animateFloatAsState(if (dragging) 0.1f else 1f, tween(180), label = "allankWaveScale")

    // The waves' clock and their slow swell, run only while music plays and nothing is held.
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing && !dragging) {
        if (!(playing && !dragging)) return@LaunchedEffect
        var last = 0L
        while (true) {
            withInfiniteAnimationFrameNanos { now ->
                if (last != 0L) clock.floatValue = (clock.floatValue + (now - last) / 1_000_000_000f) % 3_600f
                last = now
            }
        }
    }

    fun Color.luminous(min: Float): Color = if (luminance() >= min) this else lerp(this, Color.White, (min - luminance()) * 1.4f)
    val layer1 = remember(scheme.tertiary) { scheme.tertiary.luminous(0.28f) }
    val layer2 = remember(scheme.secondary) { scheme.secondary.luminous(0.32f) }
    val waveA = remember { Path() }
    val waveB = remember { Path() }
    val waveC = remember { Path() }
    val sheen =
        if (loading) {
            rememberInfiniteTransition(label = "allankSeekLoading")
                .animateFloat(-0.3f, 1.3f, infiniteRepeatable(tween(1_300, easing = LinearEasing)), label = "allankSweep")
        } else {
            null
        }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .graphicsLayer()
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    latestDrag((offset.x / size.width).coerceIn(0f, 1f))
                    latestRelease()
                }
            }.pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        latestDrag((offset.x / size.width).coerceIn(0f, 1f))
                    },
                    onDragEnd = {
                        dragging = false
                        latestRelease()
                    },
                    onDragCancel = {
                        dragging = false
                        latestRelease()
                    },
                ) { change, _ ->
                    change.consume()
                    latestDrag((change.position.x / size.width).coerceIn(0f, 1f))
                }
            },
    ) {
        val h = trackDp.toPx()
        val mid = size.height / 2f
        val y = mid - h / 2f
        val r = CornerRadius(h / 2f)
        val span = size.width
        val f = fraction().coerceIn(0f, 1f)
        val thumbX = span * f

        if (sheen != null) {
            drawRoundRect(ink.copy(alpha = 0.18f), Offset(0f, y), Size(span, h), r)
            val at = sheen.value * span
            val band = span * 0.25f
            drawRoundRect(
                Brush.horizontalGradient(
                    0f to ink.copy(alpha = 0f),
                    0.5f to ink.copy(alpha = 0.55f),
                    1f to ink.copy(alpha = 0f),
                    startX = at - band,
                    endX = at + band,
                ),
                Offset(0f, y),
                Size(span, h),
                r,
            )
            return@Canvas
        }

        // The waves stand on the bar's top edge and leave and land at its tips.
        val t = clock.floatValue
        val transition = minOf(44.dp.toPx(), span * 0.5f)
        val step = 1.5.dp.toPx()

        fun smootherstep(v: Float): Float {
            val c = v.coerceIn(0f, 1f)
            return c * c * c * (c * (c * 6f - 15f) + 10f)
        }

        fun baseY(x: Float): Float {
            val d = minOf(x, span - x)
            val rr = h / 2f
            return if (d >= rr) y else mid - sqrt((rr * rr - (rr - d) * (rr - d)).coerceAtLeast(0f))
        }

        fun wave(
            path: Path,
            wavelengthDp: Float,
            amplitudeDp: Float,
            phase: Float,
            edge: Float,
            level: Float,
        ) {
            val amp = amplitudeDp.dp.toPx() * (0.32f + level * 0.95f) * waveScale
            val k = (2 * PI / wavelengthDp.dp.toPx()).toFloat()
            path.reset()
            path.moveTo(0f, mid)
            var x = 0f
            while (x < span) {
                val envelope = smootherstep(x / transition * edge) * smootherstep((span - x) / transition * edge)
                path.lineTo(x, baseY(x) - (0.5f + 0.5f * sin(x * k - phase)) * amp * envelope)
                x += step
            }
            path.lineTo(span, mid)
            var bx = span - step
            while (bx > 0f) {
                path.lineTo(bx, baseY(bx))
                bx -= step
            }
            path.close()
        }

        // An even, slow breathing in place of AllanK's beat-driven levels.
        val low = 0.45f + 0.25f * sin(t * 0.9f)
        val midLevel = 0.40f + 0.25f * sin(t * 1.3f + 1.1f)
        val high = 0.35f + 0.25f * sin(t * 1.9f + 2.3f)
        val tau = (2 * PI).toFloat()
        wave(waveA, 160f, 13f, (t / 2.4f * tau) + 2.2f, 1.8f, low)
        wave(waveB, 125f, 10f, (t / 1.8f * tau) + 1.2f, 1.8f, midLevel)
        wave(waveC, 95f, 7.5f, t / 1.3f * tau, 1f, high)

        fun layerBrush(
            color: Color,
            alpha: Float,
        ): Brush {
            val bright = color.copy(alpha = alpha)
            val dim = color.copy(alpha = alpha * 0.38f)
            val melt = 56.dp.toPx()
            val tip = 40.dp.toPx()
            val m0 = maxOf(0f, thumbX - melt / 2f)
            val m1 = minOf(span, thumbX + melt / 2f)
            val stops = mutableListOf<Pair<Float, Color>>()
            var last = 0f

            fun stop(
                px: Float,
                c: Color,
            ) {
                val v = maxOf((px / span).coerceIn(0f, 1f), last)
                stops += v to c
                last = v
            }
            stop(0f, bright.copy(alpha = 0f))
            stop(minOf(tip, m0), if (thumbX <= 0f) dim else bright)
            stop(m0, if (thumbX <= 0f) dim else bright)
            stop(m1, dim)
            stop(maxOf(span - tip, m1), dim)
            stop(span, dim.copy(alpha = 0f))
            return Brush.horizontalGradient(*stops.toTypedArray(), startX = 0f, endX = span)
        }
        if (waveScale > 0.05f) {
            drawPath(waveA, layerBrush(layer1, 0.36f))
            drawPath(waveB, layerBrush(layer2, 0.6f))
            drawPath(waveC, layerBrush(ink, 0.9f))
        }

        // The track: unplayed, buffered, then the played part and the dot.
        drawRoundRect(ink.copy(alpha = 0.18f), Offset(0f, y), Size(span, h), r)
        val bufferedTo = span * maxOf(buffered().coerceIn(0f, 1f), f)
        if (bufferedTo > 0f) drawRoundRect(ink.copy(alpha = 0.3f), Offset(0f, y), Size(bufferedTo, h), r)
        if (thumbX > 0f) drawRoundRect(ink, Offset(0f, y), Size(thumbX, h), r)
        if (thumbDp > 0.dp) drawCircle(ink, thumbDp.toPx(), Offset(thumbX, mid))
    }
}
