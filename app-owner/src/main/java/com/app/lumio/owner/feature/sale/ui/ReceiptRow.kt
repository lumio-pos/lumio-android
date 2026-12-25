package com.app.lumio.owner.feature.sale.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.Badge
import com.app.lumio.designsystem.BadgeTone
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.model.formatRupiah
import com.app.lumio.model.formatTime
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.sale.domain.Receipt
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.shared.ui.CardRow
import com.app.lumio.owner.shared.ui.NameAndValue
import com.app.lumio.owner.shared.ui.SkeletonBlock
import com.app.lumio.owner.shared.ui.Tappable
import com.app.lumio.owner.shared.ui.cardSlice
import java.time.ZoneId

/** [zone] is that of the outlet. */
@Composable
internal fun ReceiptRow(
    receipt: Receipt,
    zone: ZoneId,
    first: Boolean,
    last: Boolean,
    onOpen: () -> Unit,
) {
    Tappable(onOpen, Modifier.cardSlice(first, last)) { focused ->
        CardRow(divided = !first, focused = focused) {
            val title = stringResource(
                R.string.sales_row_title,
                formatTime(receipt.soldAt.atZone(zone).toLocalTime()),
                receipt.orderNumber,
            )
            NameAndValue(
                name = { Text(title, style = LumioTypography.titleS) },
                value = { Text(formatRupiah(receipt.totalAmount), style = LumioTypography.titleS) },
            )
            // A sale of Rp 0 has no payment and keeps the line empty, so that it is as high as the others.
            Text(
                text = receipt.payments.map { tenderName(it) }.distinct().joinToString(" + "),
                color = LumioColors.textSecondary,
                style = LumioTypography.caption,
            )
            Badges(receipt)
        }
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
    CardRow(divided = !first, modifier = Modifier.cardSlice(first, last)) {
        Row(Modifier.fillMaxWidth().padding(vertical = LumioSpace.space4), Arrangement.SpaceBetween) {
            SkeletonBlock(title, LumioSpace.space12)
            SkeletonBlock(80.dp, LumioSpace.space12)
        }
        SkeletonBlock(payments, LumioSpace.space8, Modifier.padding(vertical = LumioSpace.space4))
    }
}
