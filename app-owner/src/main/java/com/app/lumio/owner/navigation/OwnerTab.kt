package com.app.lumio.owner.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoot : NavKey

@Serializable
data object SalesRoot : NavKey

@Serializable
data object StockRoot : NavKey

@Serializable
data object AccountRoot : NavKey

/** The tabs in the order of the bar. One with a [permission] shows only to a role that has it. */
enum class OwnerTab(val root: NavKey, val permission: String? = null) {
    HomeTab(HomeRoot),
    SalesTab(SalesRoot, "sales.view"),
    StockTab(StockRoot, "stock.view"),
    AccountTab(AccountRoot),
}
