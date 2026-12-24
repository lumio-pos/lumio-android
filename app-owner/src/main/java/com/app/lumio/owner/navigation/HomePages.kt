package com.app.lumio.owner.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.app.lumio.owner.feature.dashboard.domain.BusinessRepository
import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.dashboard.ui.DashboardScreen
import com.app.lumio.owner.feature.dashboard.ui.DashboardViewModel
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import com.app.lumio.owner.shared.outlet.OutletRepository
import javax.inject.Inject
import javax.inject.Provider

class HomePages @Inject constructor(
    private val dashboard: Provider<DashboardRepository>,
    private val business: Provider<BusinessRepository>,
    private val outlets: Provider<OutletRepository>,
    private val access: Provider<AccessRepository>,
) : TabPages {
    override fun EntryProviderScope<NavKey>.add(tabs: OwnerTabs, viewModels: PartViewModels) {
        entry<HomeRoot> {
            DashboardScreen(
                viewModel = viewModels.get(signedIn = true) {
                    DashboardViewModel(dashboard.get(), business.get(), outlets.get(), access.get())
                },
                contentPadding = LocalBarPadding.current,
            )
        }
    }
}
