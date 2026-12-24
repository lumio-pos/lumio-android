package com.app.lumio.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex

/**
 * The choices of a field, such as a [TextFieldPicker]. Put both in one `Box`, which holds nothing else: the menu
 * opens under that `Box`, or above it when there is more room, and is at least as wide.
 *
 * The caller holds [expanded] and ends it in [onDismissRequest], which runs after a choice, on back and on a tap
 * outside.
 */
@Composable
fun Menu(expanded: Boolean, onDismissRequest: () -> Unit, content: @Composable MenuScope.() -> Unit) {
    // Read outside the popup, whose window has its own insets, and before the menu opens, because the first read on
    // a screen gives 0. Without the keyboard, which closes when the popup takes the focus: the menu would jump
    // under the finger.
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    if (!expanded) return
    val anchor = remember { AnchorBounds() }
    Popup(
        popupPositionProvider = anchor,
        onDismissRequest = onDismissRequest,
        // The popup fills the window, because its own window would cut the shadow. So it must not keep the
        // back gesture from the edges of the screen.
        properties = PopupProperties(
            focusable = true,
            excludeFromSystemGesture = false,
            clippingEnabled = false,
        ),
    ) {
        Layout(
            content = {
                // Not `clickable`, which TalkBack would read as a button without a name.
                Box(Modifier.pointerInput(onDismissRequest) { detectTapGestures { onDismissRequest() } })
                MenuPanel(onDismissRequest, content = content)
            },
            modifier = Modifier.fillMaxSize(),
        ) { (outside, panel), constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val outsidePlaceable = outside.measure(Constraints.fixed(width, height))
            val field = anchor.bounds ?: return@Layout layout(width, height) { outsidePlaceable.place(0, 0) }

            val margin = LumioSpace.space16.roundToPx()
            val gap = LumioSpace.space4.roundToPx()
            val left = minOf(field.left, insets.getLeft(this, layoutDirection) + margin)
            val right = maxOf(field.right, width - insets.getRight(this, layoutDirection) - margin)
            val roomBelow = height - insets.getBottom(this) - margin - (field.bottom + gap)
            val roomAbove = field.top - gap - (insets.getTop(this) + margin)

            val menu = panel.measure(
                Constraints(
                    minWidth = maxOf(field.width, MinWidth.roundToPx()).coerceAtMost(right - left),
                    maxWidth = right - left,
                    maxHeight = maxOf(roomBelow, roomAbove, 0),
                ),
            )
            val x = if (field.left + menu.width <= right) field.left else field.right - menu.width
            val opensBelow = menu.height <= roomBelow || roomBelow >= roomAbove
            layout(width, height) {
                outsidePlaceable.place(0, 0)
                menu.place(
                    x = x.coerceIn(left, right - menu.width),
                    y = if (opensBelow) field.bottom + gap else field.top - gap - menu.height,
                )
            }
        }
    }
}

/** Keeps the popup at the origin of the window, and tells its content where the field is in that window. */
private class AnchorBounds : PopupPositionProvider {
    var bounds by mutableStateOf<IntRect?>(null)
        private set

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        bounds = anchorBounds
        return IntOffset.Zero
    }
}

/** The menu under a narrow field, as under the period of the transactions. */
private val MinWidth = 208.dp

class MenuScope internal constructor(internal val onDismissRequest: () -> Unit)

/** One choice in a [Menu], which closes after [onClick]. Only one item is [selected]. */
@Composable
fun MenuScope.MenuItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val pressed by interactionSource.collectIsVisiblyPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()

    Surface(
        selected = selected,
        onClick = {
            onClick()
            onDismissRequest()
        },
        modifier = modifier
            // Above the next item, which would paint over the focus ring.
            .zIndex(if (focused) 1f else 0f)
            .focusRing(visible = focused, radius = LumioRadius.radius12)
            .fillMaxWidth()
            .heightIn(min = LumioSize.control56)
            .semantics { role = Role.RadioButton },
        enabled = enabled,
        shape = RoundedCornerShape(LumioRadius.radius8),
        color = when {
            !enabled -> Color.Transparent
            selected -> LumioColors.bgSelected
            pressed -> LumioColors.actionNeutralPressed
            else -> Color.Transparent
        },
        contentColor = when {
            !enabled -> LumioColors.textDisabled
            selected -> LumioColors.textBrand
            else -> LumioColors.textPrimary
        },
        interactionSource = interactionSource,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = LumioSpace.space16, vertical = LumioSpace.space8),
            horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, modifier = Modifier.weight(1f), style = LumioTypography.bodyL)
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(LumioSize.icon20),
                )
            }
        }
    }
}

/** The menu without its window, for previews and tests. */
@Composable
internal fun MenuPanel(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable MenuScope.() -> Unit,
) {
    val scope = remember(onDismissRequest) { MenuScope(onDismissRequest) }
    val shape = RoundedCornerShape(LumioRadius.radius12)
    Box(
        modifier = modifier
            .width(IntrinsicSize.Max)
            .dropShadows(shape, LumioElevation.overlay),
        propagateMinConstraints = true,
    ) {
        // The items are not inside it, because a Surface draws its border over its content and would cover their
        // focus ring.
        Surface(
            modifier = Modifier.matchParentSize(),
            shape = shape,
            color = LumioColors.bgSurface,
            border = BorderStroke(1.dp, LumioColors.borderDefault),
            content = {},
        )
        // The library shows a press with the fill alone.
        CompositionLocalProvider(LocalRippleConfiguration provides null) {
            Column(
                modifier = Modifier
                    .clip(shape)
                    .verticalScroll(rememberScrollState())
                    .selectableGroup()
                    .padding(LumioSpace.space4),
            ) {
                scope.content()
            }
        }
    }
}

@Preview(name = "Font 100%", showBackground = true, widthDp = 360)
@Preview(name = "Font 200%", showBackground = true, widthDp = 360, fontScale = 2f)
@Composable
private fun MenuPreview() {
    Column(Modifier.padding(LumioSpace.space64), Arrangement.spacedBy(LumioSpace.space64)) {
        MenuStatesPreview()
        MenuPanel({}, Modifier.widthIn(min = MinWidth)) {
            for (period in listOf("Hari ini", "Kemarin", "7 hari terakhir", "Pilih tanggal")) {
                MenuItem(label = period, selected = period == "Hari ini", onClick = {})
            }
        }
    }
}

/** Default, Pressed, Focused, Selected, Disabled. */
@Composable
private fun MenuStatesPreview() {
    val pressed = remember { FixedInteractionSource(PressInteraction.Press(Offset.Zero)) }
    val focused = remember { FixedInteractionSource(FocusInteraction.Focus()) }
    MenuPanel({}, Modifier.widthIn(min = MinWidth)) {
        MenuItem(label = "Pilihan", selected = false, onClick = {})
        MenuItem(label = "Pilihan", selected = false, onClick = {}, interactionSource = pressed)
        MenuItem(label = "Pilihan", selected = false, onClick = {}, interactionSource = focused)
        MenuItem(label = "Pilihan", selected = true, onClick = {})
        MenuItem(label = "Pilihan", selected = false, onClick = {}, enabled = false)
    }
}
