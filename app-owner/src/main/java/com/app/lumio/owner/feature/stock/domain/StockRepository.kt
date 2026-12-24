package com.app.lumio.owner.feature.stock.domain

import kotlin.time.Duration

interface StockRepository {
    /**
     * The low items of every outlet that is not archived, outlets by name, the most urgent items first.
     * Outlets with no low item are left out.
     */
    suspend fun lowStock(): StockResult<List<OutletAlerts>>

    /** Every item of one outlet that has had a movement or a threshold there, by name. */
    suspend fun stock(outletId: String): StockResult<List<StockItem>>
}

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
