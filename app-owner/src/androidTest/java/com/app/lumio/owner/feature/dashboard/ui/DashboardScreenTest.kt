package com.app.lumio.owner.feature.dashboard.ui

import androidx.compose.foundation.layout.PaddingValues
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.feature.dashboard.domain.BusinessRepository
import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.dashboard.domain.LiveStatus
import com.app.lumio.owner.feature.dashboard.domain.OutletSales
import com.app.lumio.owner.feature.dashboard.domain.Sales
import com.app.lumio.owner.feature.dashboard.domain.TodaySales
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import com.app.lumio.owner.feature.signin.domain.AccessRefresh
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import com.app.lumio.owner.feature.signin.domain.Profile
import com.app.lumio.owner.feature.stock.domain.StockRepository
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import com.app.lumio.owner.shared.subscription.Subscription
import com.app.lumio.owner.waitUntil
import java.time.Instant
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Proves that the stream of the figures is open only while someone can see them. */
class DashboardScreenTest {
    @get:Rule
    val screen = ScreenRule()

    private val dashboard = CountingDashboard()
    private val scope = CoroutineScope(Dispatchers.Main)
    private val viewModel = DashboardViewModel(
        dashboard = dashboard,
        business = object : BusinessRepository {
            override suspend fun name() = "Kedai Kopi Senja"
        },
        outlets = object : OutletRepository {
            override suspend fun outlets() = OutletsResult.NoAccess
        },
        access = FakeAccess(),
        stock = NoStock,
        scope = scope,
    )

    @After
    fun close() = scope.cancel()

    @Test
    fun theStreamClosesInTheBackgroundAndOpensOnceOnTheWayBack() = runBlocking(Dispatchers.Main) {
        show()

        screen.activity.moveTaskToBack(true)
        delay(2.seconds)
        assertEquals("a short look at another app keeps it", 1, dashboard.running)
        waitUntil(0) { dashboard.running }
        delay(1.seconds)
        assertEquals("nothing opens it in the background", 1, dashboard.opened)

        screen.bringToFront()
        waitUntil(1 to 2) { dashboard.running to dashboard.opened }
        waitUntil(true) { SALES in screen.texts() }
    }

    @Test
    fun aRotationKeepsTheStream() = runBlocking(Dispatchers.Main) {
        show()

        screen.recreate()
        show()

        // Longer than a stream stays open without a screen.
        delay(6.seconds)
        assertEquals(1 to 1, dashboard.running to dashboard.opened)
    }

    private suspend fun show() {
        screen.show { DashboardScreen(viewModel, PaddingValues(), onOutlet = {}, onOpenStock = {}) }
        waitUntil(true) { SALES in screen.texts() }
    }

    private class CountingDashboard : DashboardRepository {
        var opened = 0
        var running = 0

        override val today = flow {
            opened++
            running++
            try {
                emit(TodayState(null, LiveStatus.Connecting))
                val sales = Sales(count = 44, netAmount = 1_120_000, refundAmount = 0)
                val outlet = OutletSales("a0", "Bintaro", LocalDate.of(2026, 12, 20), sales)
                emit(TodayState(TodaySales(listOf(outlet), sales, Instant.EPOCH), LiveStatus.Live))
                awaitCancellation()
            } finally {
                running--
            }
        }
    }

    /** The screen itself asks for no stock. The page around it does. */
    private object NoStock : StockRepository {
        override suspend fun lowStock() = error("not read here")

        override suspend fun lowStockCount() = error("not read here")

        override suspend fun stock(outletId: String) = error("not read here")
    }

    private class FakeAccess : AccessRepository {
        override val permissions = MutableStateFlow<Set<String>?>(null)
        override val profile = MutableStateFlow<Profile?>(null)
        override val subscription = MutableStateFlow<Subscription?>(null)

        override suspend fun load() = Unit

        override suspend fun refresh() = AccessRefresh.Done

        override suspend fun clear() = Unit
    }

    private companion object {
        const val SALES = "Rp\u00A01.120.000"
    }
}
