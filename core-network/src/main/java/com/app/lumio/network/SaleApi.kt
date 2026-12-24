package com.app.lumio.network

import java.time.LocalDate
import kotlin.time.Instant
import kotlinx.serialization.Serializable

/**
 * Reads one page of the sales of an outlet, newest first. [from] and [to] are business dates, both
 * included. Without them the sales of every date come. [cursor] is the [Page.nextCursor] of the page
 * before, sent with the same filters.
 */
suspend fun LumioApi.listSales(
    outletId: String,
    from: LocalDate?,
    to: LocalDate?,
    status: String?,
    cursor: String?,
): ApiResult<Page<SaleSummary>> = getPage(
    "/sales",
    SaleSummary.serializer(),
    "outletId" to outletId,
    "businessDateFrom" to from?.toString(),
    "businessDateTo" to to?.toString(),
    "status" to status,
    "cursor" to cursor,
)

/**
 * Whole rupiah. Refunds are not taken off [totalAmount], which a flagged sale can make negative.
 * [tenders] is empty when it is 0. [status] and [flags] are text, because the API can add values.
 */
@Serializable
data class SaleSummary(
    val id: String,
    val receiptNumber: String,
    val orderNumber: String,
    val soldAt: Instant,
    @Serializable(with = LocalDateSerializer::class) val businessDate: LocalDate,
    val totalAmount: Long,
    val tenders: List<SaleTender>,
    val status: String,
    val flags: List<String>,
)

/** [kind] is text, because the API can add values. */
@Serializable
data class SaleTender(val kind: String, val name: String)

/** `E-400001` when the sale does not exist, or when it is in an outlet that the user does not work in. */
suspend fun LumioApi.getSale(saleId: String): ApiResult<Sale> = get("/sales/$saleId", Sale.serializer())

suspend fun LumioApi.getRefund(refundId: String): ApiResult<Refund> =
    get("/refunds/$refundId", Refund.serializer())

/**
 * Whole rupiah. Refunds are not taken off [totalAmount]. [discountAmount] holds the discounts of the
 * lines and of the order. The amounts of a flagged sale may not add up, and may be negative. [status] and
 * [flags] are text, because the API can add values.
 */
@Serializable
data class Sale(
    val receiptNumber: String,
    val orderNumber: String,
    val soldAt: Instant,
    val totalAmount: Long,
    val discountAmount: Long,
    val taxAmount: Long,
    val isTaxInclusive: Boolean,
    val status: String,
    val flags: List<String>,
    val lines: List<SaleLine>,
    val tenders: List<SalePayment>,
    val refunds: List<SaleRefund>,
)

/** [lineAmount] is before the [discounts], with the [modifiers]. */
@Serializable
data class SaleLine(
    val itemName: String,
    val quantity: Int,
    val lineAmount: Long,
    val modifiers: List<SaleModifier>,
    val discounts: List<SaleDiscount>,
    val refundedQuantity: Int,
)

/** [priceDelta] is for one piece, and can be negative. */
@Serializable
data class SaleModifier(val name: String, val priceDelta: Long)

/**
 * [scope] is `line` or `order`. A discount of the order stands on each line that it lowers, with the same
 * [applicationId] and the share of that line as its [amount].
 */
@Serializable
data class SaleDiscount(val applicationId: String, val name: String, val scope: String, val amount: Long)

/** The contract does not require [referenceNumber]. [kind] is text, because the API can add values. */
@Serializable
data class SalePayment(
    val kind: String,
    val name: String,
    val amount: Long,
    val referenceNumber: String? = null,
)

/** The rest comes with [getRefund]. */
@Serializable
data class SaleRefund(val id: String)

/** [reason] and [kind] are text, because the API can add values. [tenderName] is the name of today. */
@Serializable
data class Refund(
    val createdAt: Instant,
    val reason: String,
    val staffName: String,
    val kind: String,
    val tenderName: String,
    val referenceNumber: String?,
    val totalAmount: Long,
    val lines: List<RefundLine>,
)

@Serializable
data class RefundLine(val itemName: String, val quantity: Int, val amount: Long)
