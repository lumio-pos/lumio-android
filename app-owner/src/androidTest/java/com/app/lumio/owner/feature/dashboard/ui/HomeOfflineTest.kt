package com.app.lumio.owner.feature.dashboard.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.test.platform.app.InstrumentationRegistry
import com.app.lumio.network.OwnerDashboard
import com.app.lumio.network.OwnerDashboardOutlet
import com.app.lumio.network.SalesTotals
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.feature.dashboard.data.LiveDashboardRepository
import com.app.lumio.owner.feature.dashboard.domain.BusinessRepository
import com.app.lumio.owner.feature.signin.domain.AccessRefresh
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import com.app.lumio.owner.feature.signin.domain.Profile
import com.app.lumio.owner.feature.stock.domain.StockRepository
import com.app.lumio.owner.shared.connection.DeviceConnection
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import com.app.lumio.owner.shared.subscription.Subscription
import com.app.lumio.owner.shell
import com.app.lumio.owner.waitUntil
import java.time.LocalDate
import java.util.TimeZone
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Switches the airplane mode of the phone, so it needs a phone that is online without it. */
class HomeOfflineTest {
    @get:Rule
    val screen = ScreenRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val connection = DeviceConnection(instrumentation.targetContext)
    private val zoneOfThePhone = TimeZone.getDefault()
    private var answer = dashboard(net = 1_120_000)
    private val scope = CoroutineScope(Dispatchers.Main)
    private val viewModel = DashboardViewModel(
        dashboard = LiveDashboardRepository(
            stream = { onDashboard ->
                onDashboard(answer)
                awaitCancellation()
            },
            read = { error("only the stream is read") },
            online = connection.online,
        ),
        business = object : BusinessRepository {
            override suspend fun name() = "Kedai Kopi Senja"
        },
        outlets = object : OutletRepository {
            override suspend fun outlets() = OutletsResult.NoAccess
        },
        access = InGrace(),
        stock = NoStock,
        scope = scope,
    )

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"))
        runBlocking { airplaneMode(false) }
    }

    @After
    fun goBack() {
        scope.cancel()
        TimeZone.setDefault(zoneOfThePhone)
        runBlocking { airplaneMode(false) }
    }

    @Test
    fun theLastFiguresStayOfflineAndAreLiveAgainAfterwards() = runBlocking(Dispatchers.Main) {
        screen.show { DashboardScreen(viewModel, PaddingValues(), onOutlet = {}, onOpenStock = {}) }
        waitUntil(true) { "Rp\u00A01.120.000" in screen.texts() && isLive() }
        assertEquals(listOf(GRACE), banners())

        airplaneMode(true)
        waitUntil(listOf("Offline. Angka dari 19\u00A0Des pukul\u00A013.58.")) { banners() }
        waitUntil(false) { isLive() }
        assertTrue("Rp\u00A01.120.000" in screen.texts())

        answer = dashboard(net = 1_150_000)
        airplaneMode(false)
        waitUntil(true) { "Rp\u00A01.150.000" in screen.texts() && isLive() }
        // The banner and the figures are two flows, so one can be a frame behind the other.
        waitUntil(listOf(GRACE)) { banners() }
    }

    private fun isLive() = screen.texts().any { it.startsWith("Langsung") }

    private fun banners() = screen.texts().filter { it == GRACE || it.startsWith("Offline") }

    private suspend fun airplaneMode(on: Boolean) = withContext(Dispatchers.IO) {
        shell("cmd connectivity airplane-mode ${if (on) "enable" else "disable"}")
        waitUntil(!on) { connection.isOnline() }
    }

    /** The screen itself asks for no stock. The page around it does. */
    private object NoStock : StockRepository {
        override suspend fun lowStock() = error("not read here")

        override suspend fun lowStockCount() = error("not read here")

        override suspend fun stock(outletId: String) = error("not read here")
    }

    private class InGrace : AccessRepository {
        override val permissions = MutableStateFlow<Set<String>?>(null)
        override val profile = MutableStateFlow<Profile?>(null)
        override val subscription = MutableStateFlow<Subscription?>(Subscription.Grace(LocalDate.of(2027, 1, 3)))

        override suspend fun load() = Unit

        override suspend fun refresh() = AccessRefresh.Done

        override suspend fun clear() = Unit
    }

    private companion object {
        const val GRACE = "Langganan belum dibayar"

        fun dashboard(net: Long): OwnerDashboard {
            val totals = SalesTotals(salesCount = 44, totalAmount = net, refundAmount = 0)
            return OwnerDashboard(
                outlets = listOf(OwnerDashboardOutlet("a0", "Bintaro", LocalDate.of(2026, 12, 19), totals)),
                allOutlets = totals,
                generatedAt = Instant.parse("2026-12-19T06:58:00Z"),
            )
        }
    }
}
