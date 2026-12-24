package com.app.lumio.owner.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import javax.inject.Inject

/**
 * The pages that one tab brings. Any tab can open them.
 *
 * They are built with the signed-in part, so a repository that comes in directly never reaches the next user,
 * unless it is a singleton. A singleton must be cleared at the sign-out, as `AccessRepository` is.
 */
interface TabPages {
    /** Runs once. What can change is read inside the content of an entry. */
    fun EntryProviderScope<NavKey>.add(tabs: OwnerTabs, viewModels: PartViewModels)
}

class OwnerPages @Inject constructor(
    home: HomePages,
    sales: SalesPages,
    stock: StockPages,
    account: AccountPages,
) {
    val all: List<TabPages> = listOf(home, sales, stock, account)
}
