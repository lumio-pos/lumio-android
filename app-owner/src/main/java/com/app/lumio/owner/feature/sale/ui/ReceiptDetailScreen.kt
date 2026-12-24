package com.app.lumio.owner.feature.sale.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.Badge
import com.app.lumio.designsystem.BadgeTone
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioRadius
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.StatusBanner
import com.app.lumio.designsystem.StatusBannerTone
import com.app.lumio.designsystem.TopBar
import com.app.lumio.model.formatNumber
import com.app.lumio.model.formatRupiah
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.sale.domain.ReceiptDetail
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.shared.stale.StaleBanner
import com.app.lumio.owner.shared.ui.LoadFailed
import com.app.lumio.owner.shared.ui.NoAccess
import com.app.lumio.owner.shared.ui.SkeletonBlock
import java.time.ZoneId

/**
 * One receipt in full, read-only. [receiptNumber], [outletName] and [zone], that of the outlet, are known before
 * the receipt is read. [contentPadding] is the room that the bar with the tabs takes.
 */
@Composable
fun ReceiptDetailScreen(
    content: ReceiptDetailContent,
    receiptNumber: String,
    outletName: String,
    zone: ZoneId,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
) {
    Column(Modifier.fillMaxSize().background(LumioColors.bgApp)) {
        TopBar(stringResource(R.string.receipt_title, receiptNumber), onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding + PaddingValues(LumioSpace.space16)),
            verticalArrangement = Arrangement.spacedBy(LumioSpace.space16),
        ) {
            when (content) {
                ReceiptDetailContent.Loading -> LoadingReceipt(outletName)
                ReceiptDetailContent.Failed -> LoadFailed(onRetry)
                ReceiptDetailContent.NoAccess -> NoAccess(
                    title = stringResource(R.string.sales_no_access_title),
                    body = stringResource(R.string.sales_no_access_body),
                )
                ReceiptDetailContent.NotThere -> NoAccess(
                    title = stringResource(R.string.receipt_not_there_title),
                    body = stringResource(R.string.receipt_not_there_body),
                )
                is ReceiptDetailContent.Loaded -> {
                    if (content.stale != null) StaleBanner(content.stale, content.readAt)
                    Receipt(content.receipt, outletName, zone)
                }
            }
        }
    }
}

@Composable
private fun Receipt(receipt: ReceiptDetail, outletName: String, zone: ZoneId) {
    for (flag in receipt.flags) {
        StatusBanner(
            message = stringResource(flag.body),
            tone = StatusBannerTone.Warning,
            title = stringResource(flag.title),
        )
    }
    Card(Modifier.semantics(mergeDescendants = true) {}) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(LumioSpace.space8),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(formatRupiah(receipt.totalAmount), style = LumioTypography.titleM)
            StatusBadges(receipt)
        }
        SecondaryText(soldAtText(receipt, zone))
        SecondaryText(outletName)
    }
    Items(receipt)
    if (receipt.payments.isNotEmpty()) Payments(receipt)
    if (receipt.refunds.isNotEmpty()) Refunds(receipt, zone)
    Text(
        text = stringResource(R.string.receipt_read_only_note),
        color = LumioColors.textSecondary,
        style = LumioTypography.caption,
    )
}

@Composable
private fun StatusBadges(receipt: ReceiptDetail) {
    val flagged = receipt.flags.isNotEmpty()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space4),
    ) {
        if (receipt.status != ReceiptStatus.Paid || !flagged) {
            Badge(stringResource(receipt.status?.label ?: R.string.receipt_status_other))
        }
        if (flagged) Badge(stringResource(R.string.sales_flagged), tone = BadgeTone.Warning)
    }
}

@Composable
private fun Items(receipt: ReceiptDetail) {
    Section(stringResource(R.string.receipt_items)) {
        for (line in receipt.lines) {
            AmountRow(
                name = stringResource(R.string.receipt_line, formatNumber(line.quantity.toLong()), line.name),
                amount = line.amount,
                details = lineDetails(line),
            )
        }
        if (receipt.discountAmount != 0L) {
            AmountRow(
                name = stringResource(R.string.receipt_discount),
                amount = -receipt.discountAmount,
                details = orderDiscountNames(receipt),
            )
        }
        val hasTax = receipt.taxAmount != 0L
        if (hasTax && !receipt.taxIncluded) AmountRow(stringResource(R.string.receipt_tax), receipt.taxAmount)
        ResultRow(
            name = stringResource(R.string.receipt_total),
            amount = receipt.totalAmount,
            details = if (hasTax && receipt.taxIncluded) {
                stringResource(R.string.receipt_tax_included, formatRupiah(receipt.taxAmount))
            } else {
                null
            },
        )
    }
}

@Composable
private fun Payments(receipt: ReceiptDetail) {
    Section(stringResource(R.string.receipt_payments)) {
        for (payment in receipt.payments) {
            AmountRow(
                name = tenderName(payment.tender),
                amount = payment.amount,
                details = payment.reference?.let { stringResource(R.string.receipt_reference, it) },
            )
        }
    }
}

@Composable
private fun Refunds(receipt: ReceiptDetail, zone: ZoneId) {
    Section(stringResource(R.string.receipt_refunds)) {
        for (refund in receipt.refunds) {
            refund.lines.forEachIndexed { index, line ->
                val quantity = formatNumber(line.quantity.toLong())
                AmountRow(
                    name = stringResource(R.string.receipt_refund_line, line.name, quantity),
                    amount = -line.amount,
                    // Once for the whole refund.
                    details = if (index == refund.lines.lastIndex) refundDetails(refund, receipt, zone) else null,
                )
            }
        }
        ResultRow(stringResource(R.string.receipt_net), receipt.netAmount)
    }
}

/** The labels and the outlet are known, so only the values are missing. */
@Composable
private fun LoadingReceipt(outletName: String) {
    Card {
        SkeletonBlock(120.dp, LumioSpace.space16, Modifier.padding(vertical = LumioSpace.space4))
        SkeletonBlock(200.dp, LumioSpace.space12, Modifier.padding(vertical = LumioSpace.space4))
        SecondaryText(outletName)
    }
    Section(stringResource(R.string.receipt_items)) {
        LoadingRow { SkeletonBlock(152.dp, LumioSpace.space12) }
        LoadingRow { SkeletonBlock(128.dp, LumioSpace.space12) }
        BelowLine {
            LoadingRow { Text(stringResource(R.string.receipt_total), style = LumioTypography.titleS) }
        }
    }
}

@Composable
private fun LoadingRow(name: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        name()
        SkeletonBlock(64.dp, LumioSpace.space12, Modifier.padding(vertical = LumioSpace.space4))
    }
}

@Composable
private fun Section(title: String, rows: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
        Text(title, Modifier.semantics { heading() }, style = LumioTypography.titleS)
        Card(content = rows)
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(LumioRadius.radius16)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(LumioColors.bgSurface, shape)
            .border(1.dp, LumioColors.borderDefault, shape)
            .padding(horizontal = LumioSpace.space16, vertical = LumioSpace.space12),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space8),
        content = content,
    )
}

/** What the rows above come to. */
@Composable
private fun ResultRow(name: String, amount: Long, details: String? = null) {
    BelowLine { AmountRow(name, amount, details, LumioTypography.titleS) }
}

/** The line lies on the top edge, inside the space above the row. */
@Composable
private fun BelowLine(row: @Composable () -> Unit) {
    Box {
        HorizontalDivider(color = LumioColors.borderDefault)
        Box(Modifier.padding(top = LumioSpace.space8)) { row() }
    }
}

@Composable
private fun AmountRow(
    name: String,
    amount: Long,
    details: String? = null,
    nameStyle: TextStyle = LumioTypography.bodyM,
) {
    Column(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space4),
    ) {
        val value = formatRupiah(amount)
        if (LocalDensity.current.fontScale < AmountBelowFontScale) {
            Row(horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
                Text(name, Modifier.weight(1f), style = nameStyle)
                Text(value, style = LumioTypography.titleS)
            }
        } else {
            Text(name, style = nameStyle)
            Text(value, style = LumioTypography.titleS)
        }
        if (details != null) {
            Text(details, color = LumioColors.textSecondary, style = LumioTypography.caption)
        }
    }
}

@Composable
private fun SecondaryText(text: String) {
    Text(text, color = LumioColors.textSecondary, style = LumioTypography.bodyM)
}
