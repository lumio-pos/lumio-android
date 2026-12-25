package com.app.lumio.owner.feature.stock.domain

import kotlin.time.Duration

interface StockRepository {
    /**
     * The low items of every outlet that is not archived, outlets by name, the most urgent items first.
     * Outlets with no low item are left out.
     */
    suspend fun lowStock(): StockResult<List<OutletAlerts>>

    /** How many low items [lowStock] has, without the reads for their units and the names of the outlets. */
    suspend fun lowStockCount(): StockResult<LowStockCount>

    /** Every item of one outlet that has had a movement or a threshold there, by name. */
    suspend fun stock(outletId: String): StockResult<List<StockItem>>
}

/** An item that is low in two outlets counts twice in [items]. [outlets] have at least one low item. */
data class LowStockCount(val items: Int, val outlets: Int)

sealed interface StockResult<out T> {
    data class Success<T>(val value: T) : StockResult<T>

    sealed interface Failure : StockResult<Nothing> {
        data object NoConnection : Failure

        /** The role of the user does not have a permission that the read needs. */
        data object NoAccess : Failure

        /** The outlet is gone, or the user does not work in it any more. Only [StockRepository.stock] gives it. */
        data object OutletLost : Failure

        /** The next try may come after [retryAfter] at the earliest. */
        data class NoAnswer(val retryAfter: Duration = Duration.ZERO) : Failure
    }
}
