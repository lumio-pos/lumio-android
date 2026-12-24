package com.app.lumio.owner.feature.sale.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.Badge
import com.app.lumio.designsystem.BadgeTone
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioRadius
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.collectIsVisiblyPressedAsState
import com.app.lumio.designsystem.focusRing
import com.app.lumio.model.formatRupiah
import com.app.lumio.model.formatTime
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.sale.domain.Receipt
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.shared.ui.SkeletonBlock
import java.time.ZoneId

/** From this font scale on, an amount stands below its name. */
internal const val AmountBelowFontScale = 1.5f

/** [zone] is that of the outlet. */
@Composable
internal fun ReceiptRow(
    receipt: Receipt,
    zone: ZoneId,
    first: Boolean,
    last: Boolean,
    onOpen: () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsVisiblyPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    CardRow(
        first = first,
        last = last,
        modifier = Modifier
            .background(
                color = if (pressed) LumioColors.actionNeutralPressed else LumioColors.bgSurface,
                shape = RoundedCornerShape(LumioRadius.radius12),
            )
            .clickable(interactions, indication = null, role = Role.Button, onClick = onOpen),
        focused = focused,
    ) {
        val title = stringResource(
            R.string.sales_row_title,
            formatTime(receipt.soldAt.atZone(zone).toLocalTime()),
            receipt.orderNumber,
        )
        val total = formatRupiah(receipt.totalAmount)
        if (LocalDensity.current.fontScale < AmountBelowFontScale) {
            Row(horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
                Text(title, Modifier.weight(1f), style = LumioTypography.titleS)
                Text(total, style = LumioTypography.titleS)
            }
        } else {
            Text(title, style = LumioTypography.titleS)
            Text(total, style = LumioTypography.titleS)
        }
        // A sale of Rp 0 has no payment and keeps the line empty, so that it is as high as the others.
        Text(
            text = receipt.payments.map { tenderName(it) }.distinct().joinToString(" + "),
            color = LumioColors.textSecondary,
            style = LumioTypography.caption,
        )
        Badges(receipt)
    }
}

@Composable
private fun Badges(receipt: Receipt) {
    val refund = receipt.status?.takeIf { it != ReceiptStatus.Paid }
    if (refund == null && !receipt.flagged) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space4),
    ) {
        if (refund != null) Badge(stringResource(refund.label))
        if (receipt.flagged) Badge(stringResource(R.string.sales_flagged), tone = BadgeTone.Warning)
    }
}

internal val ReceiptStatus.label: Int
    get() = when (this) {
        ReceiptStatus.Paid -> R.string.sales_status_paid
        ReceiptStatus.PartiallyRefunded -> R.string.sales_status_partially_refunded
        ReceiptStatus.Refunded -> R.string.sales_status_refunded
    }

/** A row that is still loading. [title] and [payments] are the widths of its texts. */
@Composable
internal fun ReceiptSkeleton(title: Dp, payments: Dp, first: Boolean, last: Boolean) {
    CardRow(first, last) {
        Row(Modifier.fillMaxWidth().padding(vertical = LumioSpace.space4), Arrangement.SpaceBetween) {
            SkeletonBlock(title, LumioSpace.space12)
            SkeletonBlock(80.dp, LumioSpace.space12)
        }
        SkeletonBlock(payments, LumioSpace.space8, Modifier.padding(vertical = LumioSpace.space4))
    }
}

/**
 * One row of a card, with its slice of the card behind it. A card around all rows would be a single item of
 * the lazy list, and the list would lay out hundreds of receipts at once.
 *
 * The ring of a [focused] row lies inside it, because the next row would cover what is drawn below the edge.
 */
@Composable
internal fun CardRow(
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    focused: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        Modifier
            .padding(horizontal = LumioSpace.space16)
            .cardSlice(first, last)
            .padding(
                start = LumioSpace.space4,
                top = LumioSpace.space4,
                end = LumioSpace.space4,
                bottom = if (last) LumioSpace.space4 else LumioSpace.space0,
            )
            .then(modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = LumioSpace.space12,
                    top = LumioSpace.space12,
                    end = LumioSpace.space8,
                    bottom = LumioSpace.space12,
                ),
            verticalArrangement = Arrangement.spacedBy(LumioSpace.space4),
            content = content,
        )
        if (!first) HorizontalDivider(color = LumioColors.borderDefault)
        Box(Modifier.matchParentSize().padding(LumioSpace.space4).focusRing(focused, LumioRadius.radius12))
    }
}

private fun Modifier.cardSlice(first: Boolean, last: Boolean) = drawWithCache {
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
