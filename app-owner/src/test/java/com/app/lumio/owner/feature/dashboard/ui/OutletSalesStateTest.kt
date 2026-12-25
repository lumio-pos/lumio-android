package com.app.lumio.owner.feature.dashboard.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class OutletSalesStateTest {
    @Test
    fun `the page shows the outlet with its id and says how old the figures are`() {
        for (isLive in listOf(true, false)) {
            val figures = figures(BINTARO, DENPASAR, isLive = isLive)

            assertEquals(OutletSalesState.Shown(DENPASAR, READ_AT, isLive), outletSalesState(figures, "denpasar"))
            assertEquals(OutletSalesState.Shown(BINTARO, READ_AT, isLive), outletSalesState(figures, "bintaro"))
        }
    }

    @Test
    fun `an outlet that left the figures is gone, also from old ones`() {
        for (isLive in listOf(true, false)) {
            assertEquals(OutletSalesState.Gone, outletSalesState(figures(BINTARO, isLive = isLive), "denpasar"))
            assertEquals(OutletSalesState.Gone, outletSalesState(figures(isLive = isLive), "denpasar"))
        }
    }

    @Test
    fun `without figures the page says why`() {
        val expected = mapOf(
            DashboardUiState.Loading to OutletSalesState.Loading,
            DashboardUiState.Failed to OutletSalesState.Failed,
            DashboardUiState.NoPermission to OutletSalesState.NoPermission,
        )
        for ((dashboard, state) in expected) assertEquals(state, outletSalesState(dashboard, "denpasar"))
    }

    private fun figures(vararg outlets: OutletFigures, isLive: Boolean) = DashboardUiState.Figures(
        netSales = 1_985_000,
        salesCount = 75,
        average = 26_467,
        refund = 28_000,
        hasActivity = true,
        readAt = READ_AT,
        isLive = isLive,
        outlets = outlets.toList(),
    )

    private companion object {
        val READ_AT: Instant = Instant.parse("2026-12-20T07:32:00Z")
        val BINTARO = OutletFigures(
            id = "bintaro",
            name = "Kopi Bintaro",
            netSales = 1_120_000,
            salesCount = 44,
            refund = 28_000,
            share = 56,
            zone = null,
            businessDate = LocalDate.of(2026, 12, 20),
        )
        val DENPASAR = OutletFigures(
            id = "denpasar",
            name = "Kopi Denpasar",
            netSales = 865_000,
            salesCount = 31,
            refund = 0,
            share = 44,
            zone = ZoneId.of("Asia/Makassar"),
            businessDate = LocalDate.of(2026, 12, 21),
        )
    }
}
