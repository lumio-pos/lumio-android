package com.app.lumio.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Pill = RoundedCornerShape(LumioRadius.radiusFull)

/**
 * The main navigation of a phone: a floating bar with 3 to 5 [TabItem]s.
 *
 * Give it to the `bottomBar` of a `Scaffold`. It keeps clear of the navigation bar of the system, and the
 * content scrolls behind the gap around it. A scrolling screen adds the bottom padding of the `Scaffold` to the
 * `contentPadding` of its list, not around the list, so the last row can scroll clear of the bar.
 */
@Composable
fun BottomNav(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Box(
        modifier
            .windowInsetsPadding(NavigationBarDefaults.windowInsets)
            .padding(horizontal = LumioSpace.space16, vertical = LumioSpace.space8)
            .fillMaxWidth()
            .raisedShadow(),
    ) {
        // Takes the touches between the tabs, which would reach the content behind. The tabs are not inside it,
        // because a Surface draws its border over its content and would cover their focus ring.
        Surface(
            modifier = Modifier.matchParentSize(),
            shape = Pill,
            color = LumioColors.bgSurface,
            border = BorderStroke(1.dp, LumioColors.borderDefault),
            content = {},
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LumioSpace.space4)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(LumioSpace.space4),
            content = content,
        )
    }
}

private fun Modifier.raisedShadow(): Modifier =
    LumioElevation.raised.fold(this) { modifier, shadow -> modifier.dropShadow(Pill, shadow) }

/** One destination in a [BottomNav]. The [label] is one word. [selectedIcon] is the filled form of [icon]. */
@Composable
fun RowScope.TabItem(
    label: String,
    icon: Painter,
    selectedIcon: Painter,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val pressed by interactionSource.collectIsVisiblyPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val fill = when {
        selected -> LumioColors.bgSelected
        pressed -> LumioColors.actionNeutralPressed
        else -> Color.Transparent
    }
    val density = LocalDensity.current
    val labelDensity = Density(density.density, density.fontScale.coerceAtMost(MAX_LABEL_SCALE))

    // The library shows a press with the fill alone.
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        Surface(
            selected = selected,
            onClick = onClick,
            modifier = modifier
                .focusRing(visible = focused, radius = LumioRadius.radiusFull)
                .weight(1f)
                .height(LumioSize.control56)
                .background(fill, Pill)
                .semantics { role = Role.Tab },
            // The pill is drawn behind, because a Surface with its shape would cut the ends of a wide label.
            color = Color.Transparent,
            contentColor = if (selected) LumioColors.textBrand else LumioColors.textSecondary,
            interactionSource = interactionSource,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(LumioSpace.space4, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    painter = if (selected) selectedIcon else icon,
                    contentDescription = null,
                    modifier = Modifier.size(LumioSize.icon24),
                )
                CompositionLocalProvider(LocalDensity provides labelDensity) {
                    Text(
                        text = label,
                        // Shrinks a label that is wider than its tab, as with 5 tabs on a narrow phone.
                        autoSize = TextAutoSize.StepBased(MinLabelSize, LumioTypography.caption.fontSize),
                        softWrap = false,
                        style = LumioTypography.caption,
                    )
                }
            }
        }
    }
}

/**
 * The bar has a fixed height and its tabs share the width, so a label cannot follow a large font size.
 * This is the largest scale at which "Transaksi" keeps 8 dp on both sides, with 4 tabs on a 360 dp phone.
 */
private const val MAX_LABEL_SCALE = 1.15f

/** At this size and the largest scale, "Transaksi" fits one of 5 tabs on a 320 dp phone. */
private val MinLabelSize = 10.sp

@Preview(name = "Font 100%", widthDp = 360)
@Preview(name = "Font 200%", widthDp = 360, fontScale = 2f)
@Composable
private fun BottomNavPreview() {
    Column(Modifier.background(LumioColors.bgApp)) {
        for (count in 3..5) {
            BottomNav {
                for (index in 0 until count) PreviewTab(index, selected = index == 0)
            }
        }
        BottomNavStatesPreview()
    }
}

/** Default, Pressed, Focused, Selected. */
@Composable
private fun BottomNavStatesPreview() {
    val pressed = remember { FixedInteractionSource(PressInteraction.Press(Offset.Zero)) }
    val focused = remember { FixedInteractionSource(FocusInteraction.Focus()) }
    BottomNav {
        PreviewTab(0)
        PreviewTab(1, interactionSource = pressed)
        PreviewTab(2, interactionSource = focused)
        PreviewTab(3, selected = true)
    }
}

@Composable
private fun RowScope.PreviewTab(
    index: Int,
    selected: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val (label, icon, selectedIcon) = previewTabs[index]
    TabItem(
        label = label,
        icon = painterResource(icon),
        selectedIcon = painterResource(selectedIcon),
        selected = selected,
        onClick = {},
        interactionSource = interactionSource,
    )
}

private val previewTabs = listOf(
    Triple("Beranda", R.drawable.ic_house, R.drawable.ic_house_fill),
    Triple("Transaksi", R.drawable.ic_receipt, R.drawable.ic_receipt_fill),
    Triple("Stok", R.drawable.ic_stack, R.drawable.ic_stack_fill),
    Triple("Akun", R.drawable.ic_user_circle, R.drawable.ic_user_circle_fill),
    Triple("Lainnya", R.drawable.ic_info, R.drawable.ic_info),
)
