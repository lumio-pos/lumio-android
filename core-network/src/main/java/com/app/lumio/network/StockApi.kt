package com.app.lumio.network

import kotlinx.serialization.Serializable

/** Reads every item that is low or below 0 in the outlets the user works in, by outlet name, then item name. */
suspend fun LumioApi.listStockAlerts(): ApiResult<List<StockAlert>> =
    // The same item can be low in several outlets.
    getAll("/stock-alerts", StockAlert.serializer(), key = { it.outletId to it.itemId })

/**
 * Reads the stock of one outlet, by item name. [status] is `all`, `low` or `negative`, and `low` has the
 * negative ones too.
 */
suspend fun LumioApi.listStockLevels(outletId: String, status: String): ApiResult<List<StockLevel>> =
    getAll("/outlets/$outletId/stock-levels", StockLevel.serializer(), key = { it.itemId }, "status" to status)

/**
 * [onHand] and [lowStockThreshold] are decimal texts. [isLow] is true at or below the threshold, so it is
 * false for a negative quantity without one.
 */
@Serializable
data class StockAlert(
    val outletId: String,
    val itemId: String,
    val itemName: String,
    val onHand: String,
    val lowStockThreshold: String?,
    val isLow: Boolean,
    val isNegative: Boolean,
)

/** As in [StockAlert], for any item that has had a movement or a threshold in the outlet. */
@Serializable
data class StockLevel(
    val itemId: String,
    val itemName: String,
    val unit: String,
    val onHand: String,
    val lowStockThreshold: String?,
    val isLow: Boolean,
    val isNegative: Boolean,
)
