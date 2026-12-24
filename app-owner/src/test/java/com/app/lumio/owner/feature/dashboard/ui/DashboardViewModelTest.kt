package com.app.lumio.owner.feature.dashboard.ui

import com.app.lumio.owner.feature.dashboard.domain.BusinessRepository
import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.dashboard.domain.LiveStatus
import com.app.lumio.owner.feature.dashboard.domain.OutletSales
import com.app.lumio.owner.feature.dashboard.domain.Sales
import com.app.lumio.owner.feature.dashboard.domain.TodaySales
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardViewModelTest {
    private val dashboard = FakeDashboard()
    private val business = FakeBusiness()
    private val outlets = FakeOutlets()
    private val screen = CoroutineScope(Dispatchers.Unconfined)
    private val viewModel =
        DashboardViewModel(dashboard, business, outlets, CoroutineScope(Dispatchers.Unconfined))

    @After
    fun leave() = screen.cancel()

    @Test
    fun `a new sale changes the figures without a tap`() {
        open()
        assertEquals(DashboardUiState.Loading, viewModel.state.value)

        dashboard.show(live(net = 865_000))
        assertEquals(865_000L, figures().netSales)

        dashboard.show(live(net = 913_000))
        assertEquals(913_000L, figures().netSales)
        assertEquals("Kedai Kopi Senja", viewModel.businessName.value)
        assertEquals(WITA, figures().outlets.single().zone)
    }

    @Test
    fun `nothing is read before the screen shows`() {
        assertEquals(0, dashboard.opened)
        assertEquals(0 to 0, business.reads to outlets.reads)
    }

    @Test
    fun `everybody shares one stream, also after a retry`() {
        open()
        open()
        screen.launch { viewModel.today.collect {} }
        assertEquals(1 to 1, dashboard.running to dashboard.opened)

        viewModel.retry()

        assertEquals(1 to 2, dashboard.running to dashboard.opened)
    }

    @Test
    fun `a retry asks again and shows that it loads`() {
        open()
        dashboard.show(TodayState(null, LiveStatus.Failed))
        assertEquals(DashboardUiState.Failed, viewModel.state.value)

        viewModel.retry()

        assertEquals(DashboardUiState.Loading, viewModel.state.value)
        dashboard.show(live(net = 1_000))
        assertEquals(1_000L, figures().netSales)
    }

    @Test
    fun `without the permission the figures end, the name stays and a retry asks again`() {
        open()
        dashboard.show(TodayState(null, LiveStatus.NotAllowed))
        assertEquals(DashboardUiState.NoPermission, viewModel.state.value)
        assertEquals("Kedai Kopi Senja", viewModel.businessName.value)
        assertEquals(0, dashboard.running)

        viewModel.retry()

        assertEquals(1, dashboard.running)
        assertEquals(DashboardUiState.Loading, viewModel.state.value)
    }

    @Test
    fun `a name that could not be read is read again when the figures are live`() {
        business.answer = null
        open()
        dashboard.show(TodayState(null, LiveStatus.Failed))
        assertNull(viewModel.businessName.value)
        assertEquals(1, business.reads)

        business.answer = "Kedai Kopi Senja"
        dashboard.show(live(net = 1_000))

        assertEquals("Kedai Kopi Senja", viewModel.businessName.value)
        assertEquals(2 to 1, business.reads to outlets.reads)
    }

    @Test
    fun `zones that could not be read leave the figures alone and are read again when they are live`() {
        for (failure in listOf(OutletsResult.NoConnection, OutletsResult.Failed)) {
            val outlets = FakeOutlets().apply { answer = failure }
            val dashboard = FakeDashboard()
            val viewModel =
                DashboardViewModel(dashboard, FakeBusiness(), outlets, CoroutineScope(Dispatchers.Unconfined))
            open(viewModel)
            dashboard.show(live(net = 1_000))
            assertNull("$failure", (viewModel.state.value as DashboardUiState.Figures).outlets.single().zone)
            assertEquals("Kedai Kopi Senja", viewModel.businessName.value)

            outlets.answer = OutletsResult.Loaded(listOf(DENPASAR))
            dashboard.show(live(net = 1_000).copy(status = LiveStatus.Failed))
            dashboard.show(live(net = 2_000))

            assertEquals("$failure", WITA, (viewModel.state.value as DashboardUiState.Figures).outlets.single().zone)
        }
    }

    @Test
    fun `a new sale alone reads nothing again`() {
        business.answer = null
        open()
        dashboard.show(live(net = 1_000))
        val reads = business.reads

        dashboard.show(live(net = 2_000))

        assertEquals(reads, business.reads)
    }

    @Test
    fun `a retry reads only what is missing`() {
        business.answer = null
        open()

        viewModel.retry()

        assertEquals(2 to 1, business.reads to outlets.reads)
    }

    @Test
    fun `zones that the role may not read are not asked for again`() {
        outlets.answer = OutletsResult.NoAccess
        open()
        dashboard.show(live(net = 1_000))

        viewModel.retry()
        dashboard.show(live(net = 1_000))

        assertEquals(1, outlets.reads)
        assertNull(figures().outlets.single().zone)
    }

    @Test
    fun `an outlet that is new gets its zone`() {
        open()
        dashboard.show(live(net = 1_000))
        assertEquals(1, outlets.reads)

        outlets.answer = OutletsResult.Loaded(listOf(DENPASAR, JAYAPURA))
        dashboard.show(live(net = 1_000, DENPASAR, JAYAPURA))

        assertEquals(listOf(WITA, WIT), figures().outlets.map { it.zone })
        assertEquals(2, outlets.reads)
    }

    @Test
    fun `an outlet that has no zone is asked for once`() {
        open()

        dashboard.show(live(net = 1_000, DENPASAR, JAYAPURA))
        dashboard.show(live(net = 2_000, DENPASAR, JAYAPURA))
        dashboard.show(live(net = 2_000, JAYAPURA))
        viewModel.retry()
        dashboard.show(live(net = 3_000, DENPASAR, JAYAPURA))

        assertEquals(2, outlets.reads)
        assertEquals(listOf(WITA, null), figures().outlets.map { it.zone })
    }

    @Test
    fun `a read that still runs is not doubled, and is tried again when it fails`() {
        val firstRead = CompletableDeferred<Unit>()
        business.answers = firstRead
        business.answer = null
        open()
        dashboard.show(live(net = 1_000))
        assertEquals(1, business.reads)

        business.answer = "Kedai Kopi Senja"
        firstRead.complete(Unit)

        assertEquals("Kedai Kopi Senja", viewModel.businessName.value)
        assertEquals(2, business.reads)
    }

    private fun open(viewModel: DashboardViewModel = this.viewModel) {
        screen.launch { viewModel.state.collect {} }
    }

    private fun figures() = viewModel.state.value as DashboardUiState.Figures

    private fun live(net: Long, vararg outlets: Outlet = arrayOf(DENPASAR)): TodayState {
        val sales = Sales(count = 1, netAmount = net, refundAmount = 0)
        val rows = outlets.map { OutletSales(it.id, it.name, LocalDate.of(2026, 12, 20), sales) }
        return TodayState(TodaySales(rows, sales, Instant.EPOCH), LiveStatus.Live)
    }

    /** Like the real one it starts with Connecting and ends after NotAllowed. */
    private class FakeDashboard : DashboardRepository {
        private val states = MutableSharedFlow<TodayState>(extraBufferCapacity = 1)
        var opened = 0
        var running = 0

        override val today: Flow<TodayState> = flow {
            opened++
            running++
            try {
                emit(TodayState(null, LiveStatus.Connecting))
                emitAll(states.transformWhile {
                    emit(it)
                    it.status != LiveStatus.NotAllowed
                })
            } finally {
                running--
            }
        }

        fun show(state: TodayState) = check(states.tryEmit(state))
    }

    private class FakeBusiness : BusinessRepository {
        var answer: String? = "Kedai Kopi Senja"
        var answers = CompletableDeferred(Unit)
        var reads = 0

        override suspend fun name(): String? {
            reads++
            return answer.also { answers.await() }
        }
    }

    private class FakeOutlets : OutletRepository {
        var answer: OutletsResult = OutletsResult.Loaded(listOf(DENPASAR))
        var reads = 0

        override suspend fun outlets(): OutletsResult {
            reads++
            return answer
        }
    }

    private companion object {
        val WITA: ZoneId = ZoneId.of("Asia/Makassar")
        val WIT: ZoneId = ZoneId.of("Asia/Jayapura")
        val DENPASAR =
            Outlet("a1", "Kopi Senja · Denpasar", null, null, WITA, LocalTime.of(4, 0), null, isActive = true)
        val JAYAPURA = DENPASAR.copy(id = "a4", name = "Kopi Senja · Jayapura", zone = WIT)
    }
}
