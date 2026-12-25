package com.app.lumio.owner.feature.dashboard.ui

import java.time.Instant

/** What the page of one outlet shows. */
sealed interface OutletSalesState {
    data object Loading : OutletSalesState

    data object Failed : OutletSalesState

    data object NoPermission : OutletSalesState

    /** There are figures, but none of this outlet. The API does not say why. */
    data object Gone : OutletSalesState

    /** The figures can be old unless [isLive]. */
    data class Shown(val outlet: OutletFigures, val readAt: Instant, val isLive: Boolean) : OutletSalesState
}

/** Picks one outlet out of the figures of Beranda, so that both pages share one stream. */
fun outletSalesState(dashboard: DashboardUiState, outletId: String): OutletSalesState = when (dashboard) {
    DashboardUiState.Loading -> OutletSalesState.Loading
    DashboardUiState.Failed -> OutletSalesState.Failed
    DashboardUiState.NoPermission -> OutletSalesState.NoPermission
    is DashboardUiState.Figures -> dashboard.outlets.find { it.id == outletId }
        ?.let { OutletSalesState.Shown(it, dashboard.readAt, dashboard.isLive) }
        ?: OutletSalesState.Gone
}
