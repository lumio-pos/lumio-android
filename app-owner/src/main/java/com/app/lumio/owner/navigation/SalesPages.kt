package com.app.lumio.owner.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.sale.domain.SaleRepository
import com.app.lumio.owner.feature.sale.ui.ReceiptDetailContent
import com.app.lumio.owner.feature.sale.ui.ReceiptDetailScreen
import com.app.lumio.owner.feature.sale.ui.ReceiptDetailViewModel
import com.app.lumio.owner.feature.sale.ui.ReceiptListScreen
import com.app.lumio.owner.feature.sale.ui.ReceiptListViewModel
import com.app.lumio.owner.shared.connection.Connection
import com.app.lumio.owner.shared.outlet.OutletRepository
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Provider
import kotlinx.serialization.Serializable

/**
 * [receiptNumber] is there for the title while the receipt loads. [outletName] and [timeZone], that of the
 * outlet, do not come with a receipt.
 */
@Serializable
data class OpenReceipt(
    val saleId: String,
    val receiptNumber: String,
    val outletName: String,
    val timeZone: String,
) : NavKey

class SalesPages @Inject constructor(
    private val sales: Provider<SaleRepository>,
    private val outlets: Provider<OutletRepository>,
    private val dashboard: Provider<DashboardRepository>,
    private val connection: Connection,
) : TabPages {
    override fun EntryProviderScope<NavKey>.add(tabs: OwnerTabs, viewModels: PartViewModels) {
        entry<SalesRoot> {
            ReceiptListScreen(
                viewModel = viewModels.get(signedIn = true) {
                    ReceiptListViewModel(sales.get(), outlets.get(), dashboard.get())
                },
                online = isOnline(),
                contentPadding = LocalBarPadding.current,
                onOpen = { receipt, outlet ->
                    val page = OpenReceipt(receipt.id, receipt.receiptNumber, outlet.name, outlet.zone.id)
                    tabs.open(page, from = SalesRoot)
                },
            )
        }
        entry<OpenReceipt> { page ->
            val viewModel = viewModels.get(signedIn = true) { ReceiptDetailViewModel(sales.get()) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            val online = isOnline()
            // Not with the resume, which a page reaches only when it has faded in.
            LifecycleStartEffect(viewModel, page.saleId, online) {
                viewModel.onShown(page.saleId, online)
                onStopOrDispose { viewModel.onHidden(page.saleId) }
            }
            ReceiptDetailScreen(
                // The first frame still has the receipt that was open before.
                content = if (state.saleId == page.saleId) state.content else ReceiptDetailContent.Loading,
                receiptNumber = page.receiptNumber,
                outletName = page.outletName,
                zone = ZoneId.of(page.timeZone),
                onBack = { tabs.close(page) },
                onRetry = { viewModel.open(page.saleId) },
                contentPadding = LocalBarPadding.current,
            )
        }
    }

    @Composable
    private fun isOnline(): Boolean {
        val online by connection.online.collectAsState(initial = remember { connection.isOnline() })
        return online
    }
}
