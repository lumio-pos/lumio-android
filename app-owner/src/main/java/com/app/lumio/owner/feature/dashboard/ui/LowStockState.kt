package com.app.lumio.owner.feature.dashboard.ui

import com.app.lumio.owner.feature.stock.domain.LowStockCount
import com.app.lumio.owner.feature.stock.domain.StockResult

/** What Beranda says about the items that run low. */
sealed interface LowStockState {
    /** Nothing is low, the count is not known, or the role may not see the stock. */
    data object Hidden : LowStockState

    data object Loading : LowStockState

    /** [items] is at least 1. An item that is low in two outlets counts twice. */
    data class Shown(val items: Int, val outlets: Int) : LowStockState
}

/** The last count stays while the API cannot be reached, as the figures do. Without a count the section is left out. */
internal fun LowStockState.after(result: StockResult<LowStockCount>): LowStockState = when (result) {
    is StockResult.Success -> {
        val (items, outlets) = result.value
        if (items == 0) LowStockState.Hidden else LowStockState.Shown(items, outlets)
    }
    StockResult.Failure.NoConnection,
    is StockResult.Failure.NoAnswer,
    -> this as? LowStockState.Shown ?: LowStockState.Hidden
    StockResult.Failure.NoAccess, StockResult.Failure.OutletLost -> LowStockState.Hidden
}
