package com.app.lumio.owner.feature.sale.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.LumioApi
import com.app.lumio.network.NO_PERMISSION
import com.app.lumio.network.Page
import com.app.lumio.network.Refund
import com.app.lumio.network.Sale
import com.app.lumio.network.SaleLine
import com.app.lumio.network.SaleSummary
import com.app.lumio.network.askedPause
import com.app.lumio.network.getRefund
import com.app.lumio.network.getSale
import com.app.lumio.network.isRejectedWith
import com.app.lumio.network.listSales
import com.app.lumio.owner.feature.sale.domain.Payment
import com.app.lumio.owner.feature.sale.domain.PricedName
import com.app.lumio.owner.feature.sale.domain.Receipt
import com.app.lumio.owner.feature.sale.domain.ReceiptDetail
import com.app.lumio.owner.feature.sale.domain.ReceiptFlag
import com.app.lumio.owner.feature.sale.domain.ReceiptLine
import com.app.lumio.owner.feature.sale.domain.ReceiptPage
import com.app.lumio.owner.feature.sale.domain.ReceiptPayment
import com.app.lumio.owner.feature.sale.domain.ReceiptRefund
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.feature.sale.domain.RefundReason
import com.app.lumio.owner.feature.sale.domain.RefundedLine
import com.app.lumio.owner.feature.sale.domain.SaleRepository
import com.app.lumio.owner.feature.sale.domain.SaleResult
import java.time.LocalDate
import kotlin.time.toJavaInstant
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class ApiSaleRepository internal constructor(
    private val list: suspend (
        outletId: String,
        from: LocalDate?,
        to: LocalDate?,
        status: String?,
        cursor: String?,
    ) -> ApiResult<Page<SaleSummary>>,
    private val readSale: suspend (saleId: String) -> ApiResult<Sale>,
    private val readRefund: suspend (refundId: String) -> ApiResult<Refund>,
) : SaleRepository {
    constructor(api: LumioApi) : this(api::listSales, api::getSale, api::getRefund)

    override suspend fun receipts(
        outletId: String,
        days: ClosedRange<LocalDate>?,
        status: ReceiptStatus?,
        cursor: String?,
    ): SaleResult<ReceiptPage> {
        return when (val result = list(outletId, days?.start, days?.endInclusive, status?.apiValue, cursor)) {
            is ApiResult.Success ->
                SaleResult.Success(ReceiptPage(result.value.rows.map { it.toReceipt() }, result.value.nextCursor))
            is ApiResult.Failure -> result.toResult()
        }
    }

    override suspend fun receipt(saleId: String): SaleResult<ReceiptDetail?> {
        val sale = when (val result = readSale(saleId)) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure ->
                return if (result.isRejectedWith(SALE_NOT_FOUND)) SaleResult.Success(null) else result.toResult()
        }
        // The refunds inside a sale have no items, no name of the tender and no reference.
        val results = coroutineScope { sale.refunds.map { async { readRefund(it.id) } }.awaitAll() }
        val refunds = results.map { result ->
            when (result) {
                is ApiResult.Success -> result.value.toReceiptRefund()
                is ApiResult.Failure -> return result.toResult()
            }
        }
        return SaleResult.Success(sale.toReceiptDetail(refunds))
    }
}

private fun ApiResult.Failure.toResult(): SaleResult<Nothing> = when {
    this is ApiResult.NoConnection -> SaleResult.NoConnection
    isRejectedWith(NO_PERMISSION) -> SaleResult.NoAccess
    isRejectedWith(OUTSIDE_OUTLETS) -> SaleResult.OutletLost
    isRejectedWith(MALFORMED_CURSOR) -> SaleResult.CursorRefused
    else -> SaleResult.Failed(askedPause)
}

private fun SaleSummary.toReceipt() = Receipt(
    id = id,
    receiptNumber = receiptNumber,
    businessDate = businessDate,
    soldAt = soldAt.toJavaInstant(),
    orderNumber = orderNumber,
    totalAmount = totalAmount,
    payments = tenders.map { payment(it.kind, it.name) },
    status = receiptStatus(status),
    flagged = flags.isNotEmpty(),
)

private fun Sale.toReceiptDetail(refunds: List<ReceiptRefund>) = ReceiptDetail(
    receiptNumber = receiptNumber,
    orderNumber = orderNumber,
    soldAt = soldAt.toJavaInstant(),
    totalAmount = totalAmount,
    discountAmount = discountAmount,
    taxAmount = taxAmount,
    taxIncluded = isTaxInclusive,
    status = receiptStatus(status),
    flags = flags.map(::receiptFlag).distinct(),
    lines = lines.map { it.toReceiptLine() },
    orderDiscounts = lines.flatMap { it.discounts }
        .filter { it.scope == ORDER_SCOPE }
        .distinctBy { it.applicationId }
        .map { it.name },
    payments = tenders.map {
        ReceiptPayment(payment(it.kind, it.name), it.amount, it.referenceNumber?.ifBlank { null })
    },
    refunds = refunds,
)

private fun SaleLine.toReceiptLine() = ReceiptLine(
    quantity = quantity,
    name = itemName,
    amount = lineAmount,
    options = modifiers.map { PricedName(it.name, it.priceDelta) },
    discounts = discounts.filter { it.scope != ORDER_SCOPE }.map { PricedName(it.name, it.amount) },
    refundedQuantity = refundedQuantity,
)

private fun Refund.toReceiptRefund() = ReceiptRefund(
    madeAt = createdAt.toJavaInstant(),
    reason = refundReason(reason),
    staffName = staffName,
    tender = payment(kind, tenderName),
    reference = referenceNumber?.ifBlank { null },
    totalAmount = totalAmount,
    lines = lines.map { RefundedLine(it.itemName, it.quantity, it.amount) },
)

private fun payment(kind: String, name: String) = Payment(isCash = kind == "cash", name = name)

private fun receiptStatus(value: String) = ReceiptStatus.entries.find { it.apiValue == value }

private fun receiptFlag(value: String) = when (value) {
    "totals_mismatch" -> ReceiptFlag.TotalsMismatch
    "receipt_number_reused" -> ReceiptFlag.NumberReused
    "unknown_reference" -> ReceiptFlag.UnknownReference
    "staff_lacked_permission" -> ReceiptFlag.LackedPermission
    "clock_out_of_range" -> ReceiptFlag.ClockOutOfRange
    else -> ReceiptFlag.Other
}

private fun refundReason(value: String) = when (value) {
    "customer_returned" -> RefundReason.CustomerReturned
    "wrong_item" -> RefundReason.WrongItem
    "quality_issue" -> RefundReason.QualityIssue
    "cashier_error" -> RefundReason.CashierError
    else -> RefundReason.Other
}

private val ReceiptStatus.apiValue
    get() = when (this) {
        ReceiptStatus.Paid -> "paid"
        ReceiptStatus.PartiallyRefunded -> "partially_refunded"
        ReceiptStatus.Refunded -> "refunded"
    }

private const val ORDER_SCOPE = "order"
private const val SALE_NOT_FOUND = "E-400001"
private const val OUTSIDE_OUTLETS = "E-180002"
private const val MALFORMED_CURSOR = "E-100011"
