package com.app.lumio.owner.feature.stock.domain

/** The order of the entries is the order of the rows on the screen. */
enum class StockBadge { Minus, Empty, Low }

/**
 * Null when nobody has to look at the item. [onHand] is the decimal text of the API. The API does not call an
 * item at 0 low while it has no threshold, but it is empty all the same.
 */
fun stockBadge(onHand: String, isNegative: Boolean, isLow: Boolean): StockBadge? = when {
    isNegative -> StockBadge.Minus
    onHand.none { it in '1'..'9' } -> StockBadge.Empty
    isLow -> StockBadge.Low
    else -> null
}

/**
 * [onHand] and [threshold] are decimal texts as the API sends them. [threshold] is null when nobody has
 * set a level.
 */
data class StockItem(
    val id: String,
    val name: String,
    val onHand: String,
    /** Null when the API did not give one. The quantity then shows without a unit. */
    val unit: String?,
    val threshold: String?,
    /** Null when nobody has to look at the item. */
    val badge: StockBadge?,
)

/** The low items of one outlet, at least one. */
data class OutletAlerts(val outletId: String, val outletName: String, val items: List<StockItem>)
