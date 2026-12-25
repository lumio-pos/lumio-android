package com.app.lumio.owner.feature.dashboard.ui

import com.app.lumio.owner.feature.dashboard.domain.LiveStatus
import com.app.lumio.owner.feature.dashboard.domain.OutletSales
import com.app.lumio.owner.feature.dashboard.domain.Sales
import com.app.lumio.owner.feature.dashboard.domain.TodaySales
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardUiStateTest {
    @Test
    fun `the figures of a day with sales`() {
        val state = figures(
            outlet("Bintaro", count = 44, net = 1_120_000, refund = 28_000),
            outlet("Denpasar", count = 31, net = 865_000),
            outlet("Kemang", count = 63, net = 1_684_000, refund = 26_000),
            outlet("Sudirman", count = 48, net = 1_196_000),
            zones = mapOf("Denpasar" to ZoneId.of("Asia/Makassar")),
        )

        val expected = DashboardUiState.Figures(
            netSales = 4_865_000,
            salesCount = 186,
            average = 26_156,
            refund = 54_000,
            hasActivity = true,
            readAt = READ_AT,
            isLive = true,
            outlets = listOf(
                OutletFigures("Bintaro", "Kopi Bintaro", 1_120_000, 44, refund = 28_000, share = 23, zone = null, DAY),
                OutletFigures("Denpasar", "Kopi Denpasar", 865_000, 31, 0, 18, ZoneId.of("Asia/Makassar"), DAY),
                OutletFigures("Kemang", "Kopi Kemang", 1_684_000, 63, 26_000, 35, null, DAY),
                OutletFigures("Sudirman", "Kopi Sudirman", 1_196_000, 48, 0, 25, null, DAY),
            ),
        )
        assertEquals(expected, state)
    }

    @Test
    fun `a day without sales has no average, no share and no activity`() {
        val state = figures(outlet("Bintaro"), outlet("Denpasar"))

        assertNull(state.average)
        assertEquals(false, state.hasActivity)
        assertEquals(listOf(null, null), state.shares())
    }

    @Test
    fun `a tenant without an outlet has no rows`() {
        val state = figures()

        assertEquals(emptyList<OutletFigures>(), state.outlets)
        assertEquals(false, state.hasActivity)
    }

    @Test
    fun `a refund without a sale is activity below zero without an average`() {
        val state = figures(outlet("Bintaro", net = -28_000, refund = 28_000), outlet("Denpasar"))

        assertEquals(-28_000, state.netSales)
        assertEquals(28_000, state.refund)
        assertNull(state.average)
        assertEquals(true, state.hasActivity)
        assertEquals(listOf(null, null), state.shares())
    }

    @Test
    fun `sales of nothing are activity with an average of zero`() {
        val state = figures(outlet("Bintaro", count = 1), outlet("Denpasar"))

        assertEquals(0L, state.average)
        assertEquals(true, state.hasActivity)
        assertEquals(listOf(null, null), state.shares())
    }

    @Test
    fun `no outlet has a share when the total is zero or below`() {
        val refunded = figures(outlet("Bintaro", count = 2, net = 0, refund = 44_000), outlet("Denpasar"))
        val below = figures(outlet("Bintaro", count = 2, net = -70_000), outlet("Denpasar", count = 1, net = 22_000))

        assertEquals(listOf(null, null), refunded.shares())
        assertEquals(listOf(null, null), below.shares())
        assertEquals(-16_000L, below.average)
    }

    @Test
    fun `no outlet has a share when one of them is below zero`() {
        val state = figures(
            outlet("Bintaro", count = 20, net = 1_000_000),
            outlet("Denpasar", net = -28_000, refund = 28_000),
            outlet("Kemang", count = 1, net = -40_000),
        )

        assertEquals(932_000, state.netSales)
        assertEquals(44_381L, state.average)
        assertEquals(listOf(null, null, null), state.shares())
    }

    @Test
    fun `an outlet without a sale has a share of zero next to one that sells`() {
        val state = figures(outlet("Bintaro", count = 44, net = 1_120_000), outlet("Sudirman"))

        assertEquals(listOf(100L, 0L), state.shares())
    }

    @Test
    fun `a zone shows only when it is known and is not WIB`() {
        val state = figures(
            outlet("Bintaro"),
            outlet("Denpasar"),
            outlet("Jayapura"),
            outlet("Baru"),
            zones = mapOf(
                "Bintaro" to ZoneId.of("Asia/Jakarta"),
                "Denpasar" to ZoneId.of("Asia/Makassar"),
                "Jayapura" to ZoneId.of("Asia/Jayapura"),
            ),
        )

        val expected = listOf(null, ZoneId.of("Asia/Makassar"), ZoneId.of("Asia/Jayapura"), null)
        assertEquals(expected, state.outlets.map { it.zone })
    }

    @Test
    fun `each outlet has its own business date`() {
        val state = figures(outlet("Bintaro"), outlet("Jayapura", day = DAY.plusDays(1)))

        assertEquals(listOf(DAY, DAY.plusDays(1)), state.outlets.map { it.businessDate })
    }

    @Test
    fun `figures stay in every status but only Live says that they are live`() {
        val sales = sales(outlet("Bintaro", count = 1, net = 1_000))

        for (status in LiveStatus.entries - LiveStatus.NotAllowed) {
            val state = dashboardUiState(TodayState(sales, status), emptyMap()) as DashboardUiState.Figures
            assertEquals("$status", status == LiveStatus.Live, state.isLive)
            assertEquals("$status", 1_000L, state.netSales)
        }
    }

    @Test
    fun `without figures the status decides`() {
        val expected = mapOf(
            LiveStatus.Connecting to DashboardUiState.Loading,
            LiveStatus.Offline to DashboardUiState.Failed,
            LiveStatus.Failed to DashboardUiState.Failed,
            LiveStatus.NotAllowed to DashboardUiState.NoPermission,
        )
        for ((status, state) in expected) {
            assertEquals("$status", state, dashboardUiState(TodayState(null, status), emptyMap()))
        }
    }

    @Test
    fun `figures never show without the permission`() {
        val today = TodayState(sales(outlet("Bintaro", count = 1, net = 1_000)), LiveStatus.NotAllowed)

        assertEquals(DashboardUiState.NoPermission, dashboardUiState(today, emptyMap()))
    }

    @Test
    fun `each part of the day starts at its hour`() {
        val starts = mapOf(
            4 to (DayPart.Night to DayPart.Morning),
            11 to (DayPart.Morning to DayPart.Midday),
            15 to (DayPart.Midday to DayPart.Afternoon),
            18 to (DayPart.Afternoon to DayPart.Night),
        )
        for ((hour, parts) in starts) {
            val start = LocalTime.of(hour, 0)
            assertEquals("$start", parts, dayPart(start.minusMinutes(1)) to dayPart(start))
        }
        assertEquals(DayPart.Night, dayPart(LocalTime.MIDNIGHT))
    }

    private fun figures(vararg outlets: OutletSales, zones: Map<String, ZoneId> = emptyMap()) =
        dashboardUiState(TodayState(sales(*outlets), LiveStatus.Live), zones) as DashboardUiState.Figures

    private fun DashboardUiState.Figures.shares() = outlets.map { it.share }

    private fun outlet(id: String, count: Int = 0, net: Long = 0, refund: Long = 0, day: LocalDate = DAY) =
        OutletSales(id, "Kopi $id", day, Sales(count, net, refund))

    private fun sales(vararg outlets: OutletSales) = TodaySales(
        outlets = outlets.toList(),
        allOutlets = Sales(
            count = outlets.sumOf { it.sales.count },
            netAmount = outlets.sumOf { it.sales.netAmount },
            refundAmount = outlets.sumOf { it.sales.refundAmount },
        ),
        generatedAt = READ_AT,
    )

    private companion object {
        val READ_AT: Instant = Instant.parse("2026-12-20T07:32:00Z")
        val DAY: LocalDate = LocalDate.of(2026, 12, 20)
    }
}
