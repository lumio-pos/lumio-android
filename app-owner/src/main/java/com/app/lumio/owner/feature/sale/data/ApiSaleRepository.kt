package com.app.lumio.owner.feature.sale.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.LumioApi
import com.app.lumio.network.NO_PERMISSION
import com.app.lumio.network.Page
import com.app.lumio.network.SaleSummary
import com.app.lumio.network.isRejectedWith
import com.app.lumio.network.listSales
import com.app.lumio.owner.feature.sale.domain.Payment
import com.app.lumio.owner.feature.sale.domain.Receipt
import com.app.lumio.owner.feature.sale.domain.ReceiptPage
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.feature.sale.domain.SaleRepository
import com.app.lumio.owner.feature.sale.domain.SaleResult
import java.time.LocalDate
import kotlin.time.toJavaInstant

class ApiSaleRepository internal constructor(
    private val list: suspend (
        outletId: String,
        from: LocalDate?,
        to: LocalDate?,
        status: String?,
        cursor: String?,
    ) -> ApiResult<Page<SaleSummary>>,
) : SaleRepository {
    constructor(api: LumioApi) : this(api::listSales)

    override suspend fun receipts(
        outletId: String,
        days: ClosedRange<LocalDate>?,
        status: ReceiptStatus?,
        cursor: String?,
    ): SaleResult<ReceiptPage> {
        val result = list(outletId, days?.start, days?.endInclusive, status?.apiValue, cursor)
        return when {
            result is ApiResult.Success ->
                SaleResult.Success(ReceiptPage(result.value.rows.map { it.toReceipt() }, result.value.nextCursor))
            result is ApiResult.NoConnection -> SaleResult.NoConnection
            result.isRejectedWith(NO_PERMISSION) -> SaleResult.NoAccess
            result.isRejectedWith(OUTSIDE_OUTLETS) -> SaleResult.OutletLost
            result.isRejectedWith(MALFORMED_CURSOR) -> SaleResult.CursorRefused
            else -> SaleResult.Failed
        }
    }
}

private fun SaleSummary.toReceipt() = Receipt(
    id = id,
    receiptNumber = receiptNumber,
    businessDate = businessDate,
    soldAt = soldAt.toJavaInstant(),
    orderNumber = orderNumber,
    totalAmount = totalAmount,
    payments = tenders.map { Payment(isCash = it.kind == "cash", name = it.name) },
    status = ReceiptStatus.entries.find { it.apiValue == status },
    flagged = flags.isNotEmpty(),
)

private val ReceiptStatus.apiValue
    get() = when (this) {
        ReceiptStatus.Paid -> "paid"
        ReceiptStatus.PartiallyRefunded -> "partially_refunded"
        ReceiptStatus.Refunded -> "refunded"
    }

private const val OUTSIDE_OUTLETS = "E-180002"
private const val MALFORMED_CURSOR = "E-100011"
