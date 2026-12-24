package com.app.lumio.owner.feature.dashboard.domain

import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** The sales of today. One instance belongs to one sign-in, because it keeps the last figures in memory. */
interface DashboardRepository {
    /**
     * Follows the sales for as long as one collector collects, and starts with the last figures. It
     * ends when nobody is signed in any more or when the user may not see them.
     */
    val today: Flow<TodayState>
}

/** [sales] are the last figures, whatever the [status]. Null when there are none yet or when they may not be shown. */
data class TodayState(val sales: TodaySales?, val status: LiveStatus)

enum class LiveStatus {
    /** The first answer is on its way. */
    Connecting,

    /** The figures follow each sale. A short reconnect stays live. */
    Live,

    /** The phone has no connection. */
    Offline,

    /** Lumio does not answer as it should. The figures can be old, and it keeps trying. */
    Failed,

    /** The role of the user does not have the permission for reports. */
    NotAllowed,
}

data class TodaySales(val outlets: List<OutletSales>, val allOutlets: Sales, val generatedAt: Instant)

/** Outlets in other time zones can be on another [businessDate]. */
data class OutletSales(val outletId: String, val name: String, val businessDate: LocalDate, val sales: Sales)

/** Whole rupiah. [netAmount] is without the refunds, so it is below 0 when more was paid back than sold. */
data class Sales(val count: Int, val netAmount: Long, val refundAmount: Long)
