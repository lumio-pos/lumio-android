package com.app.lumio.owner.navigation

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.app.lumio.owner.feature.stock.domain.StockRepository
import com.app.lumio.owner.feature.stock.ui.StockScreen
import com.app.lumio.owner.feature.stock.ui.StockViewModel
import com.app.lumio.owner.shared.connection.Connection
import com.app.lumio.owner.shared.connection.collectIsOnline
import com.app.lumio.owner.shared.outlet.OutletRepository
import javax.inject.Inject
import javax.inject.Provider

class StockPages @Inject constructor(
    private val stock: Provider<StockRepository>,
    private val outlets: Provider<OutletRepository>,
    private val connection: Connection,
) : TabPages {
    override fun EntryProviderScope<NavKey>.add(tabs: OwnerTabs, viewModels: PartViewModels) {
        entry<StockRoot> {
            val viewModel = viewModels.get(signedIn = true) { StockViewModel(stock.get(), outlets.get()) }
            val state by viewModel.state.collectAsState()
            val online by connection.collectIsOnline()
            LifecycleResumeEffect(viewModel, online) {
                viewModel.refresh(online)
                onPauseOrDispose { viewModel.onHidden() }
            }
            StockScreen(
                state = state,
                contentPadding = LocalBarPadding.current,
                onOutlet = { viewModel.chooseOutlet(it, online) },
                onFilter = viewModel::chooseFilter,
                onRetry = { viewModel.refresh(online) },
            )
        }
    }
}
