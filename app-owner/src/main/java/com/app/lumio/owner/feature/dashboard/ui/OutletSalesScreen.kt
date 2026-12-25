package com.app.lumio.owner.feature.dashboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.TopBar
import com.app.lumio.model.averageAmount
import com.app.lumio.model.formatDate
import com.app.lumio.model.unbroken
import com.app.lumio.owner.R
import com.app.lumio.owner.shared.stale.StaleBanner
import com.app.lumio.owner.shared.ui.CardRow
import com.app.lumio.owner.shared.ui.IconChip
import com.app.lumio.owner.shared.ui.LoadFailed
import com.app.lumio.owner.shared.ui.NoAccess
import com.app.lumio.owner.shared.ui.Tappable
import com.app.lumio.owner.shared.ui.card
import com.app.lumio.designsystem.R as DesignR

/** [fallbackName] names the outlet while there are no figures of it. */
@Composable
fun OutletSalesScreen(
    state: OutletSalesState,
    stale: HomeBanner.Stale?,
    isReadOnly: Boolean,
    fallbackName: String,
    canOpenReceipts: Boolean,
    onBack: () -> Unit,
    onOpenReceipts: () -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
) {
    val name = if (state is OutletSalesState.Shown) state.outlet.name else fallbackName
    Column(Modifier.fillMaxSize().background(LumioColors.bgApp)) {
        TopBar(name, onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding + PaddingValues(LumioSpace.space16)),
            verticalArrangement = Arrangement.spacedBy(LumioSpace.space16),
        ) {
            when (state) {
                OutletSalesState.Loading -> LoadingSalesCard(
                    label = stringResource(R.string.outlet_sales_net_loading),
                    outletName = name,
                )
                OutletSalesState.Failed -> LoadFailed(onRetry)
                OutletSalesState.NoPermission -> NoAccess(
                    title = stringResource(R.string.dashboard_no_access_title),
                    body = stringResource(R.string.dashboard_no_access_body),
                )
                OutletSalesState.Gone -> NoAccess(
                    title = stringResource(R.string.outlet_sales_gone),
                    body = null,
                    // The figures go away without a tap.
                    modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                )
                is OutletSalesState.Shown -> {
                    if (stale != null) StaleBanner(stale.reason, stale.readAt)
                    OutletCard(state, isReadOnly)
                    if (canOpenReceipts) ReceiptsLink(onOpenReceipts)
                }
            }
        }
    }
}

@Composable
private fun OutletCard(shown: OutletSalesState.Shown, isReadOnly: Boolean) {
    val outlet = shown.outlet
    SalesCard(
        label = stringResource(R.string.outlet_sales_net, formatDate(outlet.businessDate).unbroken()),
        netSales = outlet.netSales,
        salesCount = outlet.salesCount,
        average = averageAmount(outlet.netSales, outlet.salesCount),
        refund = outlet.refund,
        hasActivity = outlet.salesCount != 0 || outlet.refund != 0L,
        liveSince = shown.readAt.takeIf { shown.isLive },
        isReadOnly = isReadOnly,
        // The bar cuts a long name.
        outletName = outlet.name,
    )
}

@Composable
private fun ReceiptsLink(onOpen: () -> Unit) {
    Box(Modifier.card().padding(LumioSpace.space4)) {
        Tappable(onOpen) { focused ->
            CardRow(
                divided = false,
                focused = focused,
                chip = { IconChip(LumioColors.bgSubtle, DesignR.drawable.ic_receipt, LumioColors.textSecondary) },
            ) {
                Text(stringResource(R.string.outlet_sales_receipts), style = LumioTypography.titleS)
            }
        }
    }
}
