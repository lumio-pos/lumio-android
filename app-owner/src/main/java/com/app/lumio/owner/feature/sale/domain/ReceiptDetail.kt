package com.app.lumio.owner.feature.sale.domain

import java.time.Instant

/**
 * Whole rupiah, each amount as the API sends it. On a flagged receipt they may not add up.
 * [discountAmount] holds the discounts of the lines and of the order, and can be negative on a flagged
 * receipt. [orderDiscounts] are the names of the latter. [status] is null when this version of the app
 * does not know it. A receipt of Rp 0 has no [payments].
 */
data class ReceiptDetail(
    val receiptNumber: String,
    val orderNumber: String,
    val soldAt: Instant,
    val totalAmount: Long,
    val discountAmount: Long,
    val taxAmount: Long,
    val taxIncluded: Boolean,
    val status: ReceiptStatus?,
    val flags: List<ReceiptFlag>,
    val lines: List<ReceiptLine>,
    val orderDiscounts: List<String>,
    val payments: List<ReceiptPayment>,
    val refunds: List<ReceiptRefund>,
) {
    /** What is left after the refunds. Negative when more was paid back than the receipt had. */
    val netAmount: Long get() = totalAmount - refunds.sumOf { it.totalAmount }
}

/** [amount] is before the [discounts], with the [options]. Discounts of the order are not among them. */
data class ReceiptLine(
    val quantity: Int,
    val name: String,
    val amount: Long,
    val options: List<PricedName>,
    val discounts: List<PricedName>,
    val refundedQuantity: Int,
)

/** An option with its price for one piece, which can be 0 or negative, or a discount with what it takes off. */
data class PricedName(val name: String, val amount: Long)

data class ReceiptPayment(val tender: Payment, val amount: Long, val reference: String?)

data class ReceiptRefund(
    val madeAt: Instant,
    val reason: RefundReason,
    val staffName: String,
    val tender: Payment,
    val reference: String?,
    val totalAmount: Long,
    val lines: List<RefundedLine>,
)

data class RefundedLine(val name: String, val quantity: Int, val amount: Long)

/** [Other] stands for every flag that this version of the app does not know. */
enum class ReceiptFlag { TotalsMismatch, NumberReused, UnknownReference, LackedPermission, ClockOutOfRange, Other }

/** [Other] also stands for a reason that this version of the app does not know. */
enum class RefundReason { CustomerReturned, WrongItem, QualityIssue, CashierError, Other }
