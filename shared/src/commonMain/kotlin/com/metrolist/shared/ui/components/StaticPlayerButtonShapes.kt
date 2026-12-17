@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.ui.design.glass.liquidGlass
import com.metrolist.shared.ui.design.glass.LocalGlassBackdrop
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.player.asStaticShape

internal fun ToggleButtonShapes.withStaticCorners(): ToggleButtonShapes =
    copy(
        shape = shape.asStaticShape(),
        pressedShape = pressedShape.asStaticShape(),
        checkedShape = checkedShape.asStaticShape(),
    )

/** Connected-group corners that turn fully round when checked; a lone button is always round. */
@Composable
internal fun playerGroupButtonShapes(
    leading: Boolean,
    trailing: Boolean,
): ToggleButtonShapes =
    when {
        leading && trailing -> {
            ButtonGroupDefaults.connectedLeadingButtonShapes(
                shape = CircleShape,
                pressedShape = CircleShape,
                checkedShape = CircleShape,
            )
        }

        leading -> {
            ButtonGroupDefaults.connectedLeadingButtonShapes()
        }

        trailing -> {
            ButtonGroupDefaults.connectedTrailingButtonShapes()
        }

        else -> {
            ButtonGroupDefaults.connectedMiddleButtonShapes()
        }
    }.withStaticCorners()

/** Width of an icon-only button in a player group of the given height. */
internal fun playerGroupButtonWidth(height: Dp): Dp = height + 8.dp

/**
 * One button of the player's connected button groups (queue, lyrics, like, more and so on). Android and desktop both
 * use it so every group in the player has the same shape and tonal colours.
 */
@Composable
fun PlayerGroupToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    leading: Boolean,
    trailing: Boolean,
    height: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val shapes = playerGroupButtonShapes(leading, trailing)
    // AllanK: at rest each button is Liquid Glass over the player's colours; a chosen one stays solid.
    val glassy = LocalGlassBackdrop.current != null
    ToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        // A fixed height: the button's 40dp minimum would overflow a shorter group and be clipped by the blend layer.
        modifier = modifier.height(height).then(if (glassy) Modifier.liquidGlass(shapes.shape) else Modifier),
        enabled = enabled,
        shapes = shapes,
        colors =
            ToggleButtonDefaults.colors(
                containerColor = if (glassy) Color.Transparent else playerInactiveControlContainerColor(),
                contentColor = playerControlContentColor(),
                checkedContainerColor =
                    if (usesAdaptiveMonochromePlayerControls()) playerAccentContainerColor() else MaterialTheme.colorScheme.secondary,
                checkedContentColor =
                    if (usesAdaptiveMonochromePlayerControls()) playerOnAccentContentColor() else MaterialTheme.colorScheme.onSecondary,
            ),
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}
