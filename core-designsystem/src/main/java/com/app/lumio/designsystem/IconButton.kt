package com.app.lumio.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class IconButtonVariant(internal val fill: Color) {
    Ghost(Color.Transparent),
    Secondary(LumioColors.bgSurface),
}

enum class IconButtonSize(internal val side: Dp) {
    Medium(LumioSize.control48),
    Large(LumioSize.control56),
}

/**
 * Triggers an action with an icon alone. Only for an icon that is widely understood, such as back or close.
 * Any other action takes a [Button] with a label.
 *
 * TalkBack reads [contentDescription], so it names the action and not the picture.
 */
@Composable
fun IconButton(
    icon: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: IconButtonVariant = IconButtonVariant.Ghost,
    size: IconButtonSize = IconButtonSize.Medium,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val pressed by interactionSource.collectIsVisiblyPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val fill = if (enabled && pressed) LumioColors.actionNeutralPressed else variant.fill

    // The library shows a press with the fill alone.
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        OutlinedIconButton(
            onClick = onClick,
            modifier = modifier
                .focusRing(visible = focused)
                .size(size.side),
            enabled = enabled,
            shape = RoundedCornerShape(LumioRadius.radius12),
            colors = IconButtonDefaults.outlinedIconButtonColors(
                containerColor = fill,
                contentColor = LumioColors.textPrimary,
                disabledContainerColor = fill,
                disabledContentColor = LumioColors.textDisabled,
            ),
            border = when (variant) {
                IconButtonVariant.Secondary ->
                    BorderStroke(1.dp, if (enabled) LumioColors.borderControl else LumioColors.borderDefault)
                IconButtonVariant.Ghost -> null
            },
            interactionSource = interactionSource,
        ) {
            Icon(icon, contentDescription, Modifier.size(LumioSize.icon24))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun IconButtonPreview() {
    Column(Modifier.padding(LumioSpace.space16), Arrangement.spacedBy(LumioSpace.space16)) {
        for (variant in IconButtonVariant.entries) {
            for (size in IconButtonSize.entries) {
                IconButtonStatesPreview(variant, size)
            }
        }
    }
}

/** Default, Pressed, Focused, Disabled. */
@Composable
private fun IconButtonStatesPreview(variant: IconButtonVariant, size: IconButtonSize) {
    val icon = painterResource(R.drawable.ic_arrow_left)
    val pressed = remember { FixedInteractionSource(PressInteraction.Press(Offset.Zero)) }
    val focused = remember { FixedInteractionSource(FocusInteraction.Focus()) }
    Row(horizontalArrangement = Arrangement.spacedBy(LumioSpace.space16)) {
        IconButton(icon, "Kembali", {}, variant = variant, size = size)
        IconButton(icon, "Kembali", {}, variant = variant, size = size, interactionSource = pressed)
        IconButton(icon, "Kembali", {}, variant = variant, size = size, interactionSource = focused)
        IconButton(icon, "Kembali", {}, variant = variant, size = size, enabled = false)
    }
}
