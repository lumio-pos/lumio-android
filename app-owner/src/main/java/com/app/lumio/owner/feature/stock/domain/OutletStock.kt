package com.app.lumio.owner.feature.stock.domain

/** The tabs over the stock of one outlet, in their order on the screen. [All] has no [badge] and shows every item. */
enum class StockFilter(val badge: StockBadge?) {
    All(null),
    Minus(StockBadge.Minus),
    Empty(StockBadge.Empty),
    Low(StockBadge.Low),
}

/** The rows of every tab, worked out once. The number on a tab is the size of its list. */
class OutletStock(items: List<StockItem>) {
    // The sort is stable, so the names keep the order of the API inside each badge.
    private val all = items.sortedWith(compareBy(nullsLast<StockBadge>()) { it.badge })
    private val byBadge = all.groupBy { it.badge }

    /** The items with a badge come first, the most urgent ones on top. */
    fun rows(filter: StockFilter): List<StockItem> =
        if (filter == StockFilter.All) all else byBadge[filter.badge].orEmpty()
}
