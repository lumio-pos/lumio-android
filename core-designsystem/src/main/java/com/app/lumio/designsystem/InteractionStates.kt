package com.app.lumio.designsystem

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

/**
 * Keeps the pressed state for a moment after the release. In a scrolling screen Compose reports a quick
 * tap as a press and a release at the same time, and the pressed fill would never be seen.
 */
@Composable
fun InteractionSource.collectIsVisiblyPressedAsState(): State<Boolean> =
    produceState(initialValue = false, this) {
        interactions.filterIsInstance<PressInteraction>().collectLatest { interaction ->
            if (interaction !is PressInteraction.Press) delay(PRESSED_MILLIS)
            value = interaction is PressInteraction.Press
        }
    }

private const val PRESSED_MILLIS = 100L

/**
 * Drawn outside the bounds, so the ring does not move what is around the component. [radius] is that of the
 * ring. The default goes around a component with `radius12`.
 */
fun Modifier.focusRing(visible: Boolean, radius: Dp = LumioRadius.radius16): Modifier = drawBehind {
    if (!visible) return@drawBehind
    val stroke = LumioSpace.space2.toPx()
    // A stroke is drawn on both sides of its line, so the line runs half a stroke inside the outer edge.
    val outset = LumioSpace.space4.toPx() - stroke / 2
    drawRoundRect(
        color = LumioColors.borderFocus,
        topLeft = Offset(-outset, -outset),
        size = Size(size.width + 2 * outset, size.height + 2 * outset),
        cornerRadius = CornerRadius(radius.toPx() - stroke / 2),
        style = Stroke(stroke),
    )
}
