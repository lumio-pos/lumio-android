package com.app.lumio.network

import java.time.LocalDate
import kotlin.time.Instant
import kotlinx.serialization.Serializable

/** Reads the sales of today once. */
suspend fun LumioApi.getOwnerDashboard(): ApiResult<OwnerDashboard> =
    get("/owner-dashboard", OwnerDashboard.serializer())

/**
 * Hands over the sales of today at once and after each change, for as long as one connection lasts.
 * The API ends it after at most 15 minutes, which is a success. A connection that breaks is no answer.
 */
suspend fun LumioApi.streamOwnerDashboard(onDashboard: suspend (OwnerDashboard) -> Unit): ApiResult<Unit> =
    stream("/owner-dashboard/events", "dashboard", OwnerDashboard.serializer(), onDashboard)

@Serializable
data class OwnerDashboard(
    val outlets: List<OwnerDashboardOutlet>,
    val allOutlets: SalesTotals,
    val generatedAt: Instant,
)

/** Outlets in other time zones can be on another [businessDate]. */
@Serializable
data class OwnerDashboardOutlet(
    val outletId: String,
    val outletName: String,
    @Serializable(with = LocalDateSerializer::class) val businessDate: LocalDate,
    val totals: SalesTotals,
)

/** Whole rupiah. Refunds are not taken off [totalAmount], which a flagged sale can make negative. */
@Serializable
data class SalesTotals(val salesCount: Int, val totalAmount: Long, val refundAmount: Long)
