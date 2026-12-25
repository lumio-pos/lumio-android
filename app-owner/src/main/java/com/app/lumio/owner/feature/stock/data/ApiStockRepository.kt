package com.app.lumio.owner.feature.stock.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.LumioApi
import com.app.lumio.network.NO_PERMISSION
import com.app.lumio.network.StockAlert
import com.app.lumio.network.StockLevel
import com.app.lumio.network.askedPause
import com.app.lumio.network.isRejectedWith
import com.app.lumio.network.listStockAlerts
import com.app.lumio.network.listStockLevels
import com.app.lumio.owner.feature.stock.domain.LowStockCount
import com.app.lumio.owner.feature.stock.domain.OutletAlerts
import com.app.lumio.owner.feature.stock.domain.StockItem
import com.app.lumio.owner.feature.stock.domain.StockRepository
import com.app.lumio.owner.feature.stock.domain.StockResult
import com.app.lumio.owner.feature.stock.domain.stockBadge
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/** Never a singleton: the units of one account must not reach the next one. */
class ApiStockRepository internal constructor(
    private val outlets: OutletRepository,
    private val alerts: suspend () -> ApiResult<List<StockAlert>>,
    private val levels: suspend (outletId: String, status: String) -> ApiResult<List<StockLevel>>,
    private val unitsTimeout: Duration = 5.seconds,
) : StockRepository {
    constructor(api: LumioApi, outlets: OutletRepository) : this(outlets, api::listStockAlerts, api::listStockLevels)

    /** The last unit read of each item, by item id. */
    private var units = emptyMap<String, String>()

    override suspend fun lowStock(): StockResult<List<OutletAlerts>> = coroutineScope {
        val alertsRead = async { alerts() }
        val outletsResult = outlets.outlets()
        val alertsResult = alertsRead.await()
        if (outletsResult is OutletsResult.Loaded && alertsResult is ApiResult.Success) {
            StockResult.Success(byOutlet(outletsResult.outlets, alertsResult.value))
        } else {
            listOfNotNull(outletsResult.toStockFailure(), (alertsResult as? ApiResult.Failure)?.toStockFailure()).asOne()
        }
    }

    // The API leaves the archived outlets out of the alerts, so the outlets are not needed here.
    override suspend fun lowStockCount(): StockResult<LowStockCount> = when (val result = alerts()) {
        is ApiResult.Success -> {
            val rows = result.value
            StockResult.Success(LowStockCount(items = rows.size, outlets = rows.distinctBy { it.outletId }.size))
        }
        is ApiResult.Failure -> result.toStockFailure()
    }

    override suspend fun stock(outletId: String): StockResult<List<StockItem>> =
        when (val result = levels(outletId, "all")) {
            is ApiResult.Success -> StockResult.Success(result.value.map { it.toStockItem() })
            is ApiResult.Failure ->
                if (result.isRejectedWith(OUTLET_NOT_FOUND) || result.isRejectedWith(OUTLET_NOT_ALLOWED)) {
                    StockResult.Failure.OutletLost
                } else {
                    result.toStockFailure()
                }
        }

    private suspend fun byOutlet(outlets: List<Outlet>, alerts: List<StockAlert>): List<OutletAlerts> {
        val byOutlet = alerts.groupBy { it.outletId }
        // The two lists are read side by side, so an outlet can be archived or gone in one of them.
        val shown = outlets.filter { it.isActive && it.id in byOutlet }.associateWith { byOutlet.getValue(it.id) }
        readUnits(shown)
        return shown.map { (outlet, rows) ->
            // The sort is stable, so the names keep the order of the API inside each badge.
            val items = rows.map { it.toStockItem(units[it.itemId]) }.sortedBy { it.badge }
            OutletAlerts(outlet.id, outlet.name, items)
        }
    }

    /**
     * Reads the units, because an alert has none. An item has the same unit in every outlet, so an outlet
     * is read only when it has an item that no outlet before it has. A read that fails or takes long
     * leaves the units as they are, because the alerts matter more.
     */
    private suspend fun readUnits(alerts: Map<Outlet, List<StockAlert>>) {
        val items = alerts.mapValues { (_, rows) -> rows.map { it.itemId } }
        val asked = readUnitsOf(items)
        // Another outlet can have the items of one that failed. Only once, or a slow API would hold back the rows.
        readUnitsOf((items - asked).mapValues { (_, ids) -> ids.filter { it !in units } })
    }

    /** Asks, side by side, each outlet that has an item no outlet before it has. Returns those it asked. */
    private suspend fun readUnitsOf(items: Map<Outlet, List<String>>): Set<Outlet> = coroutineScope {
        val covered = mutableSetOf<String>()
        // addAll is true when at least one item is new.
        val toRead = items.filterValues { covered.addAll(it) }.keys
        units += toRead.map { async { withTimeoutOrNull(unitsTimeout) { levels(it.id, "low") } } }
            .awaitAll()
            .filterIsInstance<ApiResult.Success<List<StockLevel>>>()
            .flatMap { it.value }
            .associate { it.itemId to it.unit }
        toRead
    }
}

private fun StockAlert.toStockItem(unit: String?) = StockItem(
    id = itemId,
    name = itemName,
    onHand = onHand,
    unit = unit,
    threshold = lowStockThreshold,
    badge = stockBadge(onHand, isNegative, isLow),
)

private fun StockLevel.toStockItem() = StockItem(
    id = itemId,
    name = itemName,
    onHand = onHand,
    unit = unit,
    threshold = lowStockThreshold,
    badge = stockBadge(onHand, isNegative, isLow),
)

private fun OutletsResult.toStockFailure() = when (this) {
    is OutletsResult.Loaded -> null
    OutletsResult.NoAccess -> StockResult.Failure.NoAccess
    OutletsResult.NoConnection -> StockResult.Failure.NoConnection
    is OutletsResult.Failed -> StockResult.Failure.NoAnswer(retryAfter)
}

private fun ApiResult.Failure.toStockFailure() = when {
    this is ApiResult.NoConnection -> StockResult.Failure.NoConnection
    isRejectedWith(NO_PERMISSION) -> StockResult.Failure.NoAccess
    else -> StockResult.Failure.NoAnswer(askedPause)
}

/** A missing permission counts most. Else the next try waits for the longest pause that was asked. */
private fun List<StockResult.Failure>.asOne() = when {
    StockResult.Failure.NoAccess in this -> StockResult.Failure.NoAccess
    else -> filterIsInstance<StockResult.Failure.NoAnswer>().maxByOrNull { it.retryAfter }
        ?: StockResult.Failure.NoConnection
}

private const val OUTLET_NOT_FOUND = "E-180001"
private const val OUTLET_NOT_ALLOWED = "E-180002"
