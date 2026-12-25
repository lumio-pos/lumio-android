package com.app.lumio.owner.navigation

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.sale.domain.SaleRepository
import com.app.lumio.owner.feature.sale.ui.ReceiptListScreen
import com.app.lumio.owner.feature.sale.ui.ReceiptListViewModel
import com.app.lumio.owner.shared.connection.Connection
import com.app.lumio.owner.shared.outlet.OutletRepository
import javax.inject.Inject
import javax.inject.Provider

class SalesPages @Inject constructor(
    private val sales: Provider<SaleRepository>,
    private val outlets: Provider<OutletRepository>,
    private val dashboard: Provider<DashboardRepository>,
    private val connection: Connection,
) : TabPages {
    override fun EntryProviderScope<NavKey>.add(tabs: OwnerTabs, viewModels: PartViewModels) {
        entry<SalesRoot> {
            val online by connection.online.collectAsState(initial = remember { connection.isOnline() })
            ReceiptListScreen(
                viewModel = viewModels.get(signedIn = true) {
                    ReceiptListViewModel(sales.get(), outlets.get(), dashboard.get())
                },
                online = online,
                contentPadding = LocalBarPadding.current,
            )
        }
    }
}
