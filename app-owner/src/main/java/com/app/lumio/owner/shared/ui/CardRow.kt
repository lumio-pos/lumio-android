package com.app.lumio.owner.shared.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioRadius
import com.app.lumio.designsystem.LumioSize
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.focusRing

/** From this font scale on, a value beside a name leaves too little room for a long word. */
private const val LargeFontScale = 1.5f

/**
 * One row of a card, with [chip] in front of its lines. [divided] draws a line above it. The ring of a
 * [focused] row lies inside it, because the next row would cover what is drawn below the edge.
 */
@Composable
fun CardRow(
    divided: Boolean,
    modifier: Modifier = Modifier,
    focused: Boolean = false,
    chip: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier) {
        Row(
            modifier = Modifier.padding(
                start = LumioSpace.space12,
                top = LumioSpace.space12,
                end = LumioSpace.space8,
                bottom = LumioSpace.space12,
            ),
            horizontalArrangement = Arrangement.spacedBy(LumioSpace.space12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            chip?.invoke()
            Column(Modifier.weight(1f), Arrangement.spacedBy(LumioSpace.space4), content = content)
        }
        if (divided) HorizontalDivider(color = LumioColors.borderDefault)
        Box(Modifier.matchParentSize().padding(LumioSpace.space4).focusRing(focused, LumioRadius.radius12))
    }
}

/** The chip of a [CardRow]. Without an [icon] it is a block that loads. */
@Composable
fun IconChip(fill: Color, @DrawableRes icon: Int? = null, tint: Color = Color.Unspecified) {
    Box(
        modifier = Modifier
            .size(LumioSpace.space40)
            .background(fill, RoundedCornerShape(LumioRadius.radius12)),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(LumioSize.icon20), tint)
    }
}

/** [name] with [value] at the end of its line, or below it when the value is wide or the font is large. */
@Composable
fun NameAndValue(
    name: @Composable () -> Unit,
    value: @Composable () -> Unit,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
) {
    val largeFont = LocalDensity.current.fontScale >= LargeFontScale
    Layout(
        content = {
            Box { name() }
            Box { value() }
        },
    ) { (nameBox, valueBox), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val width = constraints.maxWidth
        val valuePlaced = valueBox.measure(loose)
        // Beside a value wider than two thirds, the name would break in the middle of its words.
        if (largeFont || valuePlaced.width * 3 > width * 2) {
            val namePlaced = nameBox.measure(loose)
            val valueTop = namePlaced.height + LumioSpace.space4.roundToPx()
            layout(width, valueTop + valuePlaced.height) {
                namePlaced.placeRelative(0, 0)
                valuePlaced.placeRelative(0, valueTop)
            }
        } else {
            val nameWidth = (width - valuePlaced.width - LumioSpace.space8.roundToPx()).coerceAtLeast(0)
            val namePlaced = nameBox.measure(loose.copy(maxWidth = nameWidth))
            val height = maxOf(namePlaced.height, valuePlaced.height)
            layout(width, height) {
                namePlaced.placeRelative(0, verticalAlignment.align(namePlaced.height, height))
                valuePlaced.placeRelative(
                    x = width - valuePlaced.width,
                    y = verticalAlignment.align(valuePlaced.height, height),
                )
            }
        }
    }
}

/** The surface of a card over the whole width. The padding comes after it. */
fun Modifier.card(fill: Color = LumioColors.bgSurface): Modifier {
    val shape = RoundedCornerShape(LumioRadius.radius16)
    return fillMaxWidth().background(fill, shape).border(1.dp, LumioColors.borderDefault, shape)
}

/**
 * The slice of a card behind one row, with the side margin of the page. A card around all rows would be a
 * single item of a lazy list, and the list would lay out hundreds of rows at once. What follows this
 * modifier, such as a click, leaves the margin out.
 */
fun Modifier.cardSlice(first: Boolean, last: Boolean): Modifier = this
    .fillMaxWidth()
    .padding(horizontal = LumioSpace.space16)
    .drawWithCache {
        val line = 1.dp.toPx()
        val radius = LumioRadius.radius16.toPx()
        // The round ends that do not belong to this slice lie outside of it and are cut off.
        val top = if (first) 0f else -radius
        val bottom = if (last) size.height else size.height + radius
        onDrawBehind {
            clipRect {
                drawRoundRect(
                    color = LumioColors.bgSurface,
                    topLeft = Offset(0f, top),
                    size = Size(size.width, bottom - top),
                    cornerRadius = CornerRadius(radius),
                )
                drawRoundRect(
                    color = LumioColors.borderDefault,
                    topLeft = Offset(line / 2, top + line / 2),
                    size = Size(size.width - line, bottom - top - line),
                    cornerRadius = CornerRadius(radius - line / 2),
                    style = Stroke(line),
                )
            }
        }
    }
    .padding(
        start = LumioSpace.space4,
        top = LumioSpace.space4,
        end = LumioSpace.space4,
        bottom = if (last) LumioSpace.space4 else LumioSpace.space0,
    )
