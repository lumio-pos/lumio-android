package com.app.lumio.owner.feature.dashboard.ui

import androidx.compose.runtime.Immutable
import com.app.lumio.model.averageAmount
import com.app.lumio.model.sharePercent
import com.app.lumio.owner.feature.dashboard.domain.LiveStatus
import com.app.lumio.owner.feature.dashboard.domain.TodaySales
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

sealed interface DashboardUiState {
    data object Loading : DashboardUiState

    /** There are no figures, not even old ones. */
    data object Failed : DashboardUiState

    data object NoPermission : DashboardUiState

    /**
     * Whole rupiah. [average] is null without a sale. [hasActivity] is false when nothing was sold or
     * paid back today. The figures can be old unless [isLive].
     */
    data class Figures(
        val netSales: Long,
        val salesCount: Int,
        val average: Long?,
        val refund: Long,
        val hasActivity: Boolean,
        val readAt: Instant,
        val isLive: Boolean,
        val outlets: List<OutletFigures>,
    ) : DashboardUiState
}

/**
 * [share] is a whole percent from 0 to 100, and null for every outlet when one of them or the total does
 * not allow it. [zone] is there only when it is known and is not WIB. [netSales] is without the [refund].
 * Outlets in other time zones can be on another [businessDate].
 */
// Compose cannot tell that a ZoneId never changes, and would draw every row again for one sale.
@Immutable
data class OutletFigures(
    val id: String,
    val name: String,
    val netSales: Long,
    val salesCount: Int,
    val refund: Long,
    val share: Long?,
    val zone: ZoneId?,
    val businessDate: LocalDate,
)

/** [zones] are the time zones of the outlets by id, as far as they are known. */
fun dashboardUiState(today: TodayState, zones: Map<String, ZoneId>): DashboardUiState {
    val sales = today.sales
    return when {
        today.status == LiveStatus.NotAllowed -> DashboardUiState.NoPermission
        sales != null -> sales.toFigures(isLive = today.status == LiveStatus.Live, zones)
        today.status == LiveStatus.Connecting -> DashboardUiState.Loading
        else -> DashboardUiState.Failed
    }
}

private fun TodaySales.toFigures(isLive: Boolean, zones: Map<String, ZoneId>): DashboardUiState.Figures {
    val total = allOutlets.netAmount
    // An outlet below 0 would push the share of another one above 100%.
    val hasShares = total > 0 && outlets.none { it.sales.netAmount < 0 }
    return DashboardUiState.Figures(
        netSales = total,
        salesCount = allOutlets.count,
        average = averageAmount(total, allOutlets.count),
        refund = allOutlets.refundAmount,
        hasActivity = allOutlets.count != 0 || allOutlets.refundAmount != 0L,
        readAt = generatedAt,
        isLive = isLive,
        outlets = outlets.map {
            OutletFigures(
                id = it.outletId,
                name = it.name,
                netSales = it.sales.netAmount,
                salesCount = it.sales.count,
                refund = it.sales.refundAmount,
                share = if (hasShares) sharePercent(it.sales.netAmount, total) else null,
                zone = zones[it.outletId]?.takeIf { zone -> zone != WIB },
                businessDate = it.businessDate,
            )
        },
    )
}

/** The part of the day that the greeting names. */
enum class DayPart { Morning, Midday, Afternoon, Night }

fun dayPart(time: LocalTime): DayPart = when (time.hour) {
    in 4..10 -> DayPart.Morning
    in 11..14 -> DayPart.Midday
    in 15..17 -> DayPart.Afternoon
    else -> DayPart.Night
}

private val WIB = ZoneId.of("Asia/Jakarta")
