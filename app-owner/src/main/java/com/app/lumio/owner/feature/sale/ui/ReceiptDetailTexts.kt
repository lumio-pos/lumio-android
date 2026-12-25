package com.app.lumio.owner.feature.sale.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.app.lumio.model.formatDate
import com.app.lumio.model.formatDay
import com.app.lumio.model.formatNumber
import com.app.lumio.model.formatRupiah
import com.app.lumio.model.formatTime
import com.app.lumio.model.unbroken
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.sale.domain.Payment
import com.app.lumio.owner.feature.sale.domain.PricedName
import com.app.lumio.owner.feature.sale.domain.ReceiptDetail
import com.app.lumio.owner.feature.sale.domain.ReceiptFlag
import com.app.lumio.owner.feature.sale.domain.ReceiptLine
import com.app.lumio.owner.feature.sale.domain.ReceiptRefund
import com.app.lumio.owner.feature.sale.domain.RefundReason
import java.time.ZoneId

/** A dot never starts a line. */
private const val Separator = "\u00A0· "

@Composable
internal fun soldAtText(receipt: ReceiptDetail, zone: ZoneId): String {
    val soldAt = receipt.soldAt.atZone(zone)
    return stringResource(
        R.string.receipt_time_and_order,
        formatDay(soldAt.toLocalDate(), withYear = true).unbroken(),
        formatTime(soldAt.toLocalTime()),
        receipt.orderNumber,
        receipt.receiptNumber,
    )
}

/** The options, the discounts of this line and what was refunded. Null when there is none of them. */
@Composable
internal fun lineDetails(line: ReceiptLine): String? = buildList {
    for (option in line.options) add(optionText(option))
    for (discount in line.discounts) {
        // The minus sign of the amount says that it is taken off. A flagged sale can have one below zero.
        val name = discount.name.withWholeAmounts()
        add(stringResource(R.string.receipt_priced_name, name, formatRupiah(-discount.amount)))
    }
    if (line.refundedQuantity > 0) {
        add(stringResource(R.string.receipt_line_refunded, formatNumber(line.refundedQuantity.toLong())))
    }
}.joinToString(Separator).ifEmpty { null }

@Composable
private fun optionText(option: PricedName): String {
    if (option.amount == 0L) return option.name
    val price = formatRupiah(option.amount)
    return stringResource(R.string.receipt_priced_name, option.name, if (option.amount > 0) "+$price" else price)
}

/** The names of the discounts on the whole order. Null when there is none. */
internal fun orderDiscountNames(receipt: ReceiptDetail): String? =
    receipt.orderDiscounts.joinToString(Separator) { it.withWholeAmounts() }.ifEmpty { null }

/** When, why, by whom and how the money went back. */
@Composable
internal fun refundDetails(refund: ReceiptRefund, receipt: ReceiptDetail, zone: ZoneId): String {
    val madeAt = refund.madeAt.atZone(zone)
    val withYear = madeAt.year != receipt.soldAt.atZone(zone).year
    val tender = tenderName(refund.tender)
    return listOf(
        "${formatDate(madeAt.toLocalDate(), withYear)} ${formatTime(madeAt.toLocalTime())}".unbroken(),
        stringResource(refund.reason.text),
        refund.staffName,
        refund.reference?.let { stringResource(R.string.receipt_refund_tender_reference, tender, it) } ?: tender,
    ).joinToString(Separator)
}

/** The API has its own name for cash, which can be English. */
@Composable
internal fun tenderName(tender: Payment): String =
    if (tender.isCash) stringResource(R.string.sales_cash) else tender.name

private val RefundReason.text: Int
    get() = when (this) {
        RefundReason.CustomerReturned -> R.string.receipt_reason_customer_returned
        RefundReason.WrongItem -> R.string.receipt_reason_wrong_item
        RefundReason.QualityIssue -> R.string.receipt_reason_quality
        RefundReason.CashierError -> R.string.receipt_reason_cashier_error
        RefundReason.Other -> R.string.receipt_reason_other
    }

internal val ReceiptFlag.title: Int
    get() = when (this) {
        ReceiptFlag.TotalsMismatch -> R.string.receipt_flag_totals_title
        ReceiptFlag.NumberReused -> R.string.receipt_flag_number_title
        ReceiptFlag.UnknownReference -> R.string.receipt_flag_reference_title
        ReceiptFlag.LackedPermission -> R.string.receipt_flag_permission_title
        ReceiptFlag.ClockOutOfRange -> R.string.receipt_flag_clock_title
        ReceiptFlag.Other -> R.string.receipt_flag_other_title
    }

internal val ReceiptFlag.body: Int
    get() = when (this) {
        ReceiptFlag.TotalsMismatch -> R.string.receipt_flag_totals_body
        ReceiptFlag.NumberReused -> R.string.receipt_flag_number_body
        ReceiptFlag.UnknownReference -> R.string.receipt_flag_reference_body
        ReceiptFlag.LackedPermission -> R.string.receipt_flag_permission_body
        ReceiptFlag.ClockOutOfRange -> R.string.receipt_flag_clock_body
        ReceiptFlag.Other -> R.string.receipt_flag_other_body
    }

/** Keeps the amount in a name such as "Voucher Rp 10.000" on one line. */
private fun String.withWholeAmounts() = replace("Rp ", "Rp\u00A0")
