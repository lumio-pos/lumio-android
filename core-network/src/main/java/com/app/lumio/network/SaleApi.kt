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
