package com.app.lumio.owner.feature.sale.domain

import java.time.Instant
import java.time.LocalDate
import kotlin.time.Duration

interface SaleRepository {
    /**
     * Reads one page of the receipts of an outlet, newest first. [days] are business dates, null for
     * all of them. [cursor] is the [ReceiptPage.nextCursor] of the page before, read with the same
     * filters. Null reads the first page.
     */
    suspend fun receipts(
        outletId: String,
        days: ClosedRange<LocalDate>?,
        status: ReceiptStatus?,
        cursor: String?,
    ): SaleResult<ReceiptPage>

    /**
     * Reads one receipt with its refunds. Null when it does not exist, or when it is in an outlet that
     * the user does not work in.
     */
    suspend fun receipt(saleId: String): SaleResult<ReceiptDetail?>
}

/** [nextCursor] is null on the last page. */
data class ReceiptPage(val receipts: List<Receipt>, val nextCursor: String?)

/**
 * Whole rupiah. Refunds are not taken off [totalAmount], which can be negative when the sale is
 * [flagged]. [status] is null when this version of the app does not know it.
 */
data class Receipt(
    val id: String,
    val receiptNumber: String,
    val businessDate: LocalDate,
    val soldAt: Instant,
    val orderNumber: String,
    val totalAmount: Long,
    val payments: List<Payment>,
    val status: ReceiptStatus?,
    val flagged: Boolean,
)

/** Two payments of one receipt can have the same [name]. A receipt of Rp 0 has no payment. */
data class Payment(val isCash: Boolean, val name: String)

enum class ReceiptStatus { Paid, PartiallyRefunded, Refunded }

sealed interface SaleResult<out T> {
    data class Success<T>(val value: T) : SaleResult<T>

    /** The role of the user does not have the permission for sales. */
    data object NoAccess : SaleResult<Nothing>

    /** The user does not work in the outlet any more. */
    data object OutletLost : SaleResult<Nothing>

    /** The API does not take the cursor, so only the first page helps. */
    data object CursorRefused : SaleResult<Nothing>

    data object NoConnection : SaleResult<Nothing>

    /** The next try may come after [retryAfter] at the earliest. */
    data class Failed(val retryAfter: Duration = Duration.ZERO) : SaleResult<Nothing>
}
