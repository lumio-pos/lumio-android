package com.app.lumio.owner.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.app.lumio.owner.feature.dashboard.domain.BusinessRepository
import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.dashboard.ui.DashboardScreen
import com.app.lumio.owner.feature.dashboard.ui.DashboardViewModel
import com.app.lumio.owner.feature.dashboard.ui.HomeBanner
import com.app.lumio.owner.feature.dashboard.ui.OutletSalesScreen
import com.app.lumio.owner.feature.dashboard.ui.outletSalesState
import com.app.lumio.owner.feature.sale.ui.SalesFilter
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import com.app.lumio.owner.feature.stock.domain.StockRepository
import com.app.lumio.owner.shared.connection.Connection
import com.app.lumio.owner.shared.connection.collectIsOnline
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.subscription.Subscription
import javax.inject.Inject
import javax.inject.Provider
import kotlinx.serialization.Serializable

/** The sales of today of one outlet. [outletName] is there for the title while there are no figures of it. */
@Serializable
data class OutletSalesPage(val outletId: String, val outletName: String) : NavKey

class HomePages @Inject constructor(
    private val dashboard: Provider<DashboardRepository>,
    private val business: Provider<BusinessRepository>,
    private val outlets: Provider<OutletRepository>,
    private val access: Provider<AccessRepository>,
    private val stock: Provider<StockRepository>,
    private val connection: Connection,
    private val sales: SalesPages,
    private val stockPages: StockPages,
) : TabPages {
    override fun EntryProviderScope<NavKey>.add(tabs: OwnerTabs, viewModels: PartViewModels) {
        entry<HomeRoot> {
            val viewModel = figures(viewModels)
            val online by connection.collectIsOnline()
            // Not known yet counts as no, so the row never leads to a tab that does not show.
            val canViewStock = OwnerTab.StockTab in tabs.visible
            LifecycleResumeEffect(viewModel, online, canViewStock) {
                viewModel.refreshLowStock(canViewStock, online)
                onPauseOrDispose { viewModel.stopLowStock() }
            }
            DashboardScreen(
                viewModel = viewModel,
                contentPadding = LocalBarPadding.current,
                onOutlet = { tabs.open(OutletSalesPage(it.id, it.name), from = HomeRoot) },
                onOpenStock = { stockPages.openAllOutlets(tabs, viewModels, from = HomeRoot) },
            )
        }
        entry<OutletSalesPage> { page ->
            val viewModel = figures(viewModels)
            val figures by viewModel.state.collectAsStateWithLifecycle()
            val banner by viewModel.banner.collectAsStateWithLifecycle()
            val subscription by viewModel.subscription.collectAsStateWithLifecycle()
            OutletSalesScreen(
                state = outletSalesState(figures, page.outletId),
                // The banners about the subscription stay on Beranda.
                stale = banner as? HomeBanner.Stale,
                isReadOnly = subscription is Subscription.ReadOnly,
                fallbackName = page.outletName,
                canOpenReceipts = OwnerTab.SalesTab in tabs.visible,
                onBack = { tabs.close(page) },
                onOpenReceipts = {
                    sales.openReceipts(SalesFilter(outletId = page.outletId), tabs, viewModels, from = page)
                },
                onRetry = viewModel::retry,
                contentPadding = LocalBarPadding.current,
            )
        }
    }

    /** The same one for Beranda and for each outlet, so that they share one stream. */
    private fun figures(viewModels: PartViewModels) = viewModels.get(signedIn = true) {
        DashboardViewModel(dashboard.get(), business.get(), outlets.get(), access.get(), stock.get())
    }
}
