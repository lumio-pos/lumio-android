package com.app.lumio.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import androidx.compose.material3.Button as MaterialButton

enum class ButtonVariant(
    internal val fill: Color,
    internal val pressedFill: Color,
    internal val disabledFill: Color,
    internal val content: Color,
) {
    Primary(
        fill = LumioColors.actionPrimary,
        pressedFill = LumioColors.actionPrimaryPressed,
        disabledFill = LumioColors.actionDisabled,
        content = LumioColors.textOnPrimary,
    ),
    Secondary(
        fill = LumioColors.bgSurface,
        pressedFill = LumioColors.actionNeutralPressed,
        disabledFill = LumioColors.bgSurface,
        content = LumioColors.textPrimary,
    ),
    Ghost(
        fill = Color.Transparent,
        pressedFill = LumioColors.actionNeutralPressed,
        disabledFill = Color.Transparent,
        content = LumioColors.textPrimary,
    ),
    Danger(
        fill = LumioColors.actionDanger,
        pressedFill = LumioColors.actionDangerPressed,
        disabledFill = LumioColors.actionDisabled,
        content = LumioColors.textOnDanger,
    ),
}

enum class ButtonSize(
    internal val height: Dp,
    internal val sidePadding: Dp,
    internal val iconSize: Dp,
    internal val labelStyle: TextStyle,
) {
    Medium(LumioSize.control48, LumioSpace.space20, LumioSize.icon20, LumioTypography.label),
    Large(LumioSize.control56, LumioSpace.space24, LumioSize.icon24, LumioTypography.titleM),
}

/**
 * Triggers an action. One [ButtonVariant.Primary] per screen. [ButtonVariant.Danger] is only for actions
 * that cannot be undone, and the screen asks for confirmation first.
 *
 * While [loading], the button ignores taps and shows a spinner in place of the icons.
 */
@Composable
fun Button(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    size: ButtonSize = ButtonSize.Medium,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: Painter? = null,
    trailingIcon: Painter? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val pressed by interactionSource.collectIsVisiblyPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val active = enabled && !loading
    val fill = when {
        !active -> variant.disabledFill
        pressed -> variant.pressedFill
        else -> variant.fill
    }
    val content = when {
        loading -> LumioColors.textSecondary
        !enabled -> LumioColors.textDisabled
        else -> variant.content
    }

    // The library shows a press with the fill alone.
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        MaterialButton(
            onClick = { if (!loading) onClick() },
            modifier = modifier
                .focusRing(visible = focused)
                .sizeIn(minWidth = LumioSpace.space64, minHeight = size.height)
                .semantics { if (loading) disabled() },
            // A disabled Material button drops the keyboard focus, so a loading one stays enabled.
            enabled = enabled,
            shape = RoundedCornerShape(LumioRadius.radius12),
            colors = ButtonDefaults.buttonColors(
                containerColor = fill,
                contentColor = content,
                disabledContainerColor = fill,
                disabledContentColor = content,
            ),
            elevation = null,
            border = when (variant) {
                ButtonVariant.Secondary ->
                    BorderStroke(1.dp, if (active) LumioColors.borderControl else LumioColors.borderDefault)
                else -> null
            },
            // The vertical padding keeps a label of several lines off the edge. One line fits the height of the size.
            contentPadding = PaddingValues(horizontal = size.sidePadding, vertical = LumioSpace.space4),
            interactionSource = interactionSource,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (loading) {
                    Spinner(Modifier.size(size.iconSize))
                } else if (leadingIcon != null) {
                    Icon(leadingIcon, contentDescription = null, Modifier.size(size.iconSize))
                }
                Text(
                    text = label,
                    modifier = Modifier.weight(1f, fill = false),
                    textAlign = TextAlign.Center,
                    style = size.labelStyle,
                )
                if (!loading && trailingIcon != null) {
                    Icon(trailingIcon, contentDescription = null, Modifier.size(size.iconSize))
                }
            }
        }
    }
}

/**
 * Keeps the pressed state for a moment after the release. In a scrolling screen Compose reports a quick
 * tap as a press and a release at the same time, and the pressed fill would never be seen.
 */
@Composable
private fun InteractionSource.collectIsVisiblyPressedAsState(): State<Boolean> =
    produceState(initialValue = false, this) {
        interactions.filterIsInstance<PressInteraction>().collectLatest { interaction ->
            if (interaction !is PressInteraction.Press) delay(PRESSED_MILLIS)
            value = interaction is PressInteraction.Press
        }
    }

private const val PRESSED_MILLIS = 100L

/** Drawn outside the bounds, so the ring does not move what is around the button. */
private fun Modifier.focusRing(visible: Boolean) = drawBehind {
    if (!visible) return@drawBehind
    val stroke = LumioSpace.space2.toPx()
    // A stroke is drawn on both sides of its line, so the line runs half a stroke inside the outer edge.
    val outset = LumioSpace.space4.toPx() - stroke / 2
    drawRoundRect(
        color = LumioColors.borderFocus,
        topLeft = Offset(-outset, -outset),
        size = Size(size.width + 2 * outset, size.height + 2 * outset),
        cornerRadius = CornerRadius(LumioRadius.radius16.toPx() - stroke / 2),
        style = Stroke(stroke),
    )
}

@Composable
private fun Spinner(modifier: Modifier = Modifier) {
    val rotation by rememberInfiniteTransition(label = "spinner").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1000, easing = LinearEasing)),
        label = "rotation",
    )
    Icon(
        painter = painterResource(R.drawable.ic_circle_notch),
        contentDescription = null,
        modifier = modifier.graphicsLayer { rotationZ = rotation },
    )
}

@Preview(name = "Font 100%", showBackground = true, widthDp = 1200)
@Preview(name = "Font 200%", showBackground = true, widthDp = 1200, fontScale = 2f)
@Composable
private fun ButtonPreview() {
    Column(Modifier.padding(LumioSpace.space16), Arrangement.spacedBy(LumioSpace.space16)) {
        for (variant in ButtonVariant.entries) {
            for (size in ButtonSize.entries) {
                ButtonStatesPreview(variant, size)
            }
        }
    }
}

/** Default, Pressed, Focused, Disabled, Loading, and Default with both icons. */
@Composable
private fun ButtonStatesPreview(variant: ButtonVariant, size: ButtonSize) {
    val icon = painterResource(R.drawable.ic_circle_notch)
    val pressed = remember { FixedInteractionSource(PressInteraction.Press(Offset.Zero)) }
    val focused = remember { FixedInteractionSource(FocusInteraction.Focus()) }
    Row(horizontalArrangement = Arrangement.spacedBy(LumioSpace.space16)) {
        Button("Simpan", {}, variant = variant, size = size)
        Button("Simpan", {}, variant = variant, size = size, interactionSource = pressed)
        Button("Simpan", {}, variant = variant, size = size, interactionSource = focused)
        Button("Simpan", {}, variant = variant, size = size, enabled = false)
        Button("Simpan", {}, variant = variant, size = size, loading = true)
        Button("Simpan", {}, variant = variant, size = size, leadingIcon = icon, trailingIcon = icon)
    }
}
