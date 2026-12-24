package com.app.lumio.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Picks one category above a list. "Semua" comes first, and the labels are one or two words, with a count if
 * the list has one ("Minus 1").
 *
 * The row scrolls sideways up to the edges of the screen and brings the selected tab into view. It has the side
 * margin of the screen inside it, so give it the full width, without a padding.
 */
@Composable
fun CategoryRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val widths = remember { mutableStateMapOf<Int, Int>() }
    val viewport = scroll.viewportSize
    val density = LocalDensity.current

    // Not a BringIntoViewRequester, which would also scroll the list that the row stands in.
    LaunchedEffect(selectedIndex, viewport) {
        val gap = with(density) { LumioSpace.space8.roundToPx() }
        val margin = with(density) { LumioSpace.space16.roundToPx() }
        // A new width, as from a count in a label, moves the row only if the tab was whole in view before it.
        // Otherwise the user has scrolled away to look at the other tabs.
        var inView = 0..Int.MAX_VALUE
        snapshotFlow {
            // A sum and not a position, which counts from the left also when the row runs from right to left.
            widths[selectedIndex]?.let { width ->
                (0 until selectedIndex).sumOf { widths.getValue(it) + gap } to width
            }
        }.filterNotNull().collect { (start, width) ->
            val first = start + width + 2 * margin - scroll.viewportSize
            if (scroll.value in inView) {
                // In its own job, because a touch cancels the scroll and would end the collection with it.
                launch { scroll.animateScrollTo(scroll.value.coerceIn(minOf(first, start), start)) }.join()
            }
            inView = first - margin..start + margin
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .selectableGroup()
            .padding(horizontal = LumioSpace.space16),
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8),
    ) {
        labels.forEachIndexed { index, label ->
            CategoryTab(
                label = label,
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                modifier = Modifier.onSizeChanged { widths[index] = it.width },
            )
        }
    }
}

/** One category in a [CategoryRow]. */
@Composable
internal fun CategoryTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val pressed by interactionSource.collectIsVisiblyPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()

    // The library shows a press with the fill alone.
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        Surface(
            selected = selected,
            onClick = onClick,
            modifier = modifier
                .focusRing(visible = focused, radius = LumioRadius.radiusFull)
                .height(LumioSize.control48)
                .semantics { role = Role.Tab },
            shape = RoundedCornerShape(LumioRadius.radiusFull),
            color = when {
                selected -> LumioColors.bgSelected
                pressed -> LumioColors.actionNeutralPressed
                else -> LumioColors.bgSurface
            },
            contentColor = if (selected) LumioColors.textBrand else LumioColors.textPrimary,
            border = if (selected) {
                BorderStroke(LumioSpace.space2, LumioColors.borderSelected)
            } else {
                BorderStroke(1.dp, LumioColors.borderDefault)
            },
            interactionSource = interactionSource,
        ) {
            Box(
                modifier = Modifier.padding(horizontal = LumioSpace.space20),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = label, softWrap = false, style = LumioTypography.label)
            }
        }
    }
}

@Preview(name = "Font 100%", widthDp = 360)
@Preview(name = "Font 200%", widthDp = 360, fontScale = 2f)
@Composable
private fun CategoryTabPreview() {
    val labels = listOf("Semua", "Lunas", "Refund sebagian", "Direfund")
    Column(
        modifier = Modifier
            .background(LumioColors.bgApp)
            .padding(vertical = LumioSpace.space16),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space16),
    ) {
        CategoryTabStatesPreview()
        CategoryRow(labels = labels, selectedIndex = 0, onSelect = {})
        CategoryRow(labels = labels, selectedIndex = labels.lastIndex, onSelect = {})
    }
}

/** Default, Pressed, then Focused, Selected. */
@Composable
private fun CategoryTabStatesPreview() {
    val pressed = remember { FixedInteractionSource(PressInteraction.Press(Offset.Zero)) }
    val focused = remember { FixedInteractionSource(FocusInteraction.Focus()) }
    Column(
        modifier = Modifier.padding(horizontal = LumioSpace.space16),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space16),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(LumioSpace.space16)) {
            CategoryTab(label = "Kategori", selected = false, onClick = {})
            CategoryTab(label = "Kategori", selected = false, onClick = {}, interactionSource = pressed)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(LumioSpace.space16)) {
            CategoryTab(label = "Kategori", selected = false, onClick = {}, interactionSource = focused)
            CategoryTab(label = "Kategori", selected = true, onClick = {})
        }
    }
}
