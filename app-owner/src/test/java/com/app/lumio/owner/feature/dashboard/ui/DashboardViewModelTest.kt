package com.app.lumio.owner.feature.dashboard.ui

import com.app.lumio.network.ApiResult
import com.app.lumio.network.OwnerDashboard
import com.app.lumio.network.SalesTotals
import com.app.lumio.owner.feature.dashboard.data.LiveDashboardRepository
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
import com.app.lumio.owner.feature.stock.domain.LowStockCount
import com.app.lumio.owner.feature.stock.domain.StockRepository
import com.app.lumio.owner.feature.stock.domain.StockResult
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import com.app.lumio.owner.shared.stale.StaleReason
import com.app.lumio.owner.shared.subscription.Subscription
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant as ApiInstant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardViewModelTest {
    private val dashboard = FakeDashboard()
    private val business = FakeBusiness()
    private val outlets = FakeOutlets()
    private val access = FakeAccess()
    private val stock = FakeStock()
    private val screen = CoroutineScope(Dispatchers.Unconfined)

    /** Every wait that began. It ends when the test completes it. */
    private val waits = mutableListOf<Pair<Duration, CompletableDeferred<Unit>>>()
    private val viewModel = viewModel()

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
        for (failure in listOf(OutletsResult.NoConnection, OutletsResult.Failed())) {
            val outlets = FakeOutlets().apply { answer = failure }
            val dashboard = FakeDashboard()
            val viewModel = viewModel(dashboard, FakeBusiness(), outlets)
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

    @Test
    fun `old figures say so only after 5 seconds without an answer`() {
        openBanner()
        dashboard.show(live(net = 1_000))
        dashboard.show(failed(net = 1_000))
        assertNull(viewModel.banner.value)
        assertEquals(listOf(5.seconds), waits.map { it.first })

        waits.single().second.complete(Unit)

        assertEquals(NO_ANSWER, viewModel.banner.value)
        dashboard.show(live(net = 2_000))
        assertNull(viewModel.banner.value)
    }

    @Test
    fun `a failure that is over before the wait ends shows nothing and the next one waits again`() {
        openBanner()
        dashboard.show(failed(net = 1_000))
        dashboard.show(live(net = 1_000))
        waits.single().second.complete(Unit)
        assertNull(viewModel.banner.value)

        dashboard.show(failed(net = 1_000))

        assertNull(viewModel.banner.value)
        assertEquals(2, waits.size)
    }

    @Test
    fun `new figures during a failure do not start the wait again`() {
        openBanner()
        dashboard.show(failed(net = 1_000))
        dashboard.show(failed(net = 2_000))
        assertEquals(1, waits.size)

        waits.single().second.complete(Unit)

        assertEquals(NO_ANSWER, viewModel.banner.value)
    }

    @Test
    fun `a rotation keeps the banner of a long failure`() {
        val firstScreen = openBanner()
        dashboard.show(failed(net = 1_000))
        waits.single().second.complete(Unit)

        firstScreen.cancel()
        assertEquals(listOf<HomeBanner?>(NO_ANSWER), shownBanners())
    }

    @Test
    fun `old figures that only connect say so after 5 seconds`() {
        openBanner()
        dashboard.show(live(net = 1_000))
        dashboard.show(old(LiveStatus.Connecting))
        assertNull(viewModel.banner.value)

        waits.single().second.complete(Unit)

        assertEquals(NO_ANSWER, viewModel.banner.value)
    }

    @Test
    fun `a short connecting after live figures shows nothing`() {
        openBanner()
        val shown = shownBanners()
        dashboard.show(live(net = 1_000))
        dashboard.show(old(LiveStatus.Connecting))
        dashboard.show(live(net = 2_000))
        waits.single().second.complete(Unit)

        assertEquals(listOf<HomeBanner?>(null), shown)
    }

    @Test
    fun `another status does not start the 5 seconds again`() {
        openBanner()
        dashboard.show(old(LiveStatus.Connecting))
        dashboard.show(old(LiveStatus.Failed))
        dashboard.show(old(LiveStatus.Connecting))
        assertNull(viewModel.banner.value)

        waits.single().second.complete(Unit)

        assertEquals(NO_ANSWER, viewModel.banner.value)
    }

    @Test
    fun `the banner of old figures stays while the status changes`() {
        for (subscription in listOf(null, GRACE)) {
            access.subscription.value = subscription
            for ((first, second) in listOf(
                LiveStatus.Failed to LiveStatus.Connecting,
                LiveStatus.Offline to LiveStatus.Connecting,
                LiveStatus.Offline to LiveStatus.Failed,
            )) {
                val case = "$first, $second, $subscription"
                val dashboard = FakeDashboard()
                val viewModel = viewModel(dashboard)
                openBanner(viewModel)
                dashboard.show(old(first))
                if (first == LiveStatus.Failed) waits.last().second.complete(Unit)
                val banner = if (first == LiveStatus.Failed) NO_ANSWER else OFFLINE
                val shown = shownBanners(viewModel)

                dashboard.show(old(second))
                dashboard.show(old(first))

                assertEquals(case, listOf<HomeBanner?>(banner), shown)
                dashboard.show(live(net = 2_000))
                assertEquals(case, subscription?.let { HomeBanner.Grace(it.stopsOn) }, viewModel.banner.value)
            }
        }
    }

    @Test
    fun `the offline banner turns into no answer after 5 seconds without going away`() {
        openBanner()
        dashboard.show(old(LiveStatus.Offline))
        val shown = shownBanners()

        dashboard.show(old(LiveStatus.Failed))
        waits.single().second.complete(Unit)

        assertEquals(listOf<HomeBanner?>(OFFLINE, NO_ANSWER), shown)
    }

    @Test
    fun `a connection that returns after long never says no answer`() {
        openBanner()
        val shown = shownBanners()
        dashboard.show(old(LiveStatus.Offline))
        waits.single().second.complete(Unit)

        dashboard.show(old(LiveStatus.Connecting))
        dashboard.show(live(net = 2_000))

        assertEquals(listOf(null, OFFLINE, null), shown)
    }

    @Test
    fun `the banner is still there when the app comes back after its stream closed`() = runBlocking {
        access.subscription.value = GRACE
        val firstScreen = openBanner()
        dashboard.show(old(LiveStatus.Offline))
        waits.single().second.complete(Unit)

        firstScreen.cancel()
        delay(5.5.seconds)
        assertEquals(0, dashboard.running)
        dashboard.first = old(LiveStatus.Connecting)
        val shown = shownBanners()
        dashboard.show(old(LiveStatus.Offline))

        assertEquals(1 to 2, dashboard.running to dashboard.opened)
        assertEquals(listOf<HomeBanner?>(OFFLINE), shown)
    }

    @Test
    fun `one failed request after a return shows no banner`() = runBlocking {
        val totals = SalesTotals(salesCount = 1, totalAmount = 1_000, refundAmount = 0)
        val pause = CompletableDeferred<Unit>()
        var requests = 0
        val repository = LiveDashboardRepository(
            stream = { show ->
                if (++requests == 2) {
                    ApiResult.NoConnection
                } else {
                    show(OwnerDashboard(emptyList(), totals, ApiInstant.fromEpochSeconds(0)))
                    awaitCancellation()
                }
            },
            read = { ApiResult.NoAnswer },
            online = MutableStateFlow(true),
            wait = { pause.await() },
        )
        val viewModel = viewModel(repository)
        val firstScreen = openBanner(viewModel)
        assertEquals(LiveStatus.Live, viewModel.today.value.status)

        firstScreen.cancel()
        delay(5.5.seconds)
        val shown = shownBanners(viewModel)
        assertEquals(2, requests)
        pause.complete(Unit)

        assertEquals(listOf<HomeBanner?>(null), shown)
        assertEquals(LiveStatus.Live, viewModel.today.value.status)
    }

    @Test
    fun `the banner of a known subscription is there before the first frame`() {
        access.subscription.value = GRACE

        assertEquals(HomeBanner.Grace(GRACE.stopsOn), viewModel().banner.value)
    }

    @Test
    fun `the banner and the figures share one stream`() {
        open()
        openBanner()

        assertEquals(1 to 1, dashboard.running to dashboard.opened)
    }

    @Test
    fun `a closed grace period stays closed until its day changes or the app starts again`() {
        access.subscription.value = GRACE
        openBanner()
        assertEquals(HomeBanner.Grace(GRACE.stopsOn), viewModel.banner.value)

        viewModel.closeBanner()

        assertNull(viewModel.banner.value)
        access.subscription.value = null
        access.subscription.value = GRACE
        assertNull(viewModel.banner.value)

        val restarted = viewModel()
        openBanner(restarted)
        assertEquals(HomeBanner.Grace(GRACE.stopsOn), restarted.banner.value)

        val later = GRACE.stopsOn.plusDays(1)
        access.subscription.value = Subscription.Grace(later)
        assertEquals(HomeBanner.Grace(later), viewModel.banner.value)
    }

    @Test
    fun `the figures still follow the sales when the subscription is read-only`() {
        val since = LocalDate.of(2026, 12, 19)
        open()
        openBanner()

        access.subscription.value = Subscription.ReadOnly(since)
        dashboard.show(live(net = 1_000))
        dashboard.show(live(net = 2_000))

        assertEquals(2_000L, figures().netSales)
        assertEquals(HomeBanner.ReadOnly(since), viewModel.banner.value)
    }

    @Test
    fun `the low stock loads once and later reads keep the last count`() {
        assertEquals(LowStockState.Hidden, viewModel.lowStock.value)
        viewModel.refreshLowStock(canView = true, online = true)
        assertEquals(LowStockState.Loading, viewModel.lowStock.value)
        stock.answer(items = 6, outlets = 2)
        assertEquals(LowStockState.Shown(6, 2), viewModel.lowStock.value)

        viewModel.refreshLowStock(canView = true, online = true)
        assertEquals(LowStockState.Shown(6, 2), viewModel.lowStock.value)
        stock.answer(items = 0, outlets = 0)
        assertEquals(LowStockState.Hidden, viewModel.lowStock.value)

        viewModel.refreshLowStock(canView = true, online = true)
        assertEquals("no second skeleton", LowStockState.Hidden, viewModel.lowStock.value)
        stock.answer(items = 7, outlets = 2)
        assertEquals(LowStockState.Shown(7, 2), viewModel.lowStock.value)
    }

    @Test
    fun `without the permission nothing is asked until it arrives`() {
        viewModel.refreshLowStock(canView = false, online = true)
        assertEquals(LowStockState.Hidden, viewModel.lowStock.value)
        assertEquals(0, stock.reads.size)

        viewModel.refreshLowStock(canView = true, online = true)
        assertEquals(LowStockState.Loading, viewModel.lowStock.value)
        stock.answer(items = 6, outlets = 2)
        assertEquals(LowStockState.Shown(6, 2), viewModel.lowStock.value)
    }

    @Test
    fun `a permission that is lost hides the count, also when a read still answers`() {
        viewModel.refreshLowStock(canView = true, online = true)
        stock.answer(items = 6, outlets = 2)
        viewModel.refreshLowStock(canView = true, online = true)

        viewModel.refreshLowStock(canView = false, online = true)
        assertEquals(LowStockState.Hidden, viewModel.lowStock.value)
        stock.answer(items = 7, outlets = 2)

        assertEquals(LowStockState.Hidden, viewModel.lowStock.value)
        assertEquals(2, stock.reads.size)
    }

    @Test
    fun `the late answer of an older read does not replace the newer one`() {
        viewModel.refreshLowStock(canView = true, online = true)
        viewModel.refreshLowStock(canView = true, online = true)
        assertEquals(LowStockState.Loading, viewModel.lowStock.value)

        stock.answer(items = 7, outlets = 2, read = 1)
        stock.answer(items = 6, outlets = 2, read = 0)

        assertEquals(LowStockState.Shown(7, 2), viewModel.lowStock.value)
    }

    @Test
    fun `a failed read is tried again after growing pauses until it answers`() {
        viewModel.refreshLowStock(canView = true, online = true)
        stock.fail(StockResult.Failure.NoAnswer())
        assertEquals(LowStockState.Hidden, viewModel.lowStock.value)
        waits.last().second.complete(Unit)
        stock.fail(StockResult.Failure.NoConnection)
        waits.last().second.complete(Unit)
        stock.fail(StockResult.Failure.NoAnswer(retryAfter = 30.seconds))
        assertEquals(listOf(2, 4, 30).map { it.seconds }, waits.map { it.first })
        assertEquals(3, stock.reads.size)

        waits.last().second.complete(Unit)
        stock.answer(items = 6, outlets = 2)

        assertEquals(LowStockState.Shown(6, 2), viewModel.lowStock.value)
        assertEquals(3 to 4, waits.size to stock.reads.size)
    }

    @Test
    fun `a count that shows stays while the API does not answer`() {
        viewModel.refreshLowStock(canView = true, online = true)
        stock.answer(items = 6, outlets = 2)
        viewModel.refreshLowStock(canView = true, online = true)

        stock.fail(StockResult.Failure.NoAnswer())

        assertEquals(LowStockState.Shown(6, 2), viewModel.lowStock.value)
    }

    @Test
    fun `a read without access is not tried again`() {
        viewModel.refreshLowStock(canView = true, online = true)

        stock.fail(StockResult.Failure.NoAccess)

        assertEquals(LowStockState.Hidden, viewModel.lowStock.value)
        assertEquals(0 to 1, waits.size to stock.reads.size)
    }

    @Test
    fun `nothing is tried again after Beranda left the front`() {
        viewModel.refreshLowStock(canView = true, online = true)
        stock.fail(StockResult.Failure.NoAnswer())

        viewModel.stopLowStock()
        waits.single().second.complete(Unit)

        assertEquals(1, stock.reads.size)
    }

    @Test
    fun `offline nothing is asked, the skeleton ends and a count stays`() {
        viewModel.refreshLowStock(canView = true, online = false)
        assertEquals(LowStockState.Hidden, viewModel.lowStock.value)
        assertEquals(0, stock.reads.size)

        viewModel.refreshLowStock(canView = true, online = true)
        assertEquals(LowStockState.Loading, viewModel.lowStock.value)
        viewModel.refreshLowStock(canView = true, online = false)
        assertEquals(LowStockState.Hidden, viewModel.lowStock.value)

        viewModel.refreshLowStock(canView = true, online = true)
        stock.answer(items = 6, outlets = 2)
        viewModel.refreshLowStock(canView = true, online = false)
        assertEquals(LowStockState.Shown(6, 2), viewModel.lowStock.value)
        assertEquals(2 to 0, stock.reads.size to waits.size)
    }

    @Test
    fun `the sales and the low stock do not touch each other when one of them fails`() {
        open()
        openBanner()
        dashboard.show(live(net = 1_000))
        val sales = viewModel.state.value
        viewModel.refreshLowStock(canView = true, online = true)
        stock.fail(StockResult.Failure.NoAnswer())
        assertEquals(LowStockState.Hidden, viewModel.lowStock.value)
        assertEquals(sales to null, viewModel.state.value to viewModel.banner.value)

        viewModel.refreshLowStock(canView = true, online = true)
        stock.answer(items = 6, outlets = 2)
        dashboard.show(TodayState(null, LiveStatus.Failed))

        assertEquals(DashboardUiState.Failed, viewModel.state.value)
        assertEquals(LowStockState.Shown(6, 2), viewModel.lowStock.value)
    }

    private fun viewModel(
        dashboard: DashboardRepository = this.dashboard,
        business: BusinessRepository = this.business,
        outlets: OutletRepository = this.outlets,
    ) = DashboardViewModel(
        dashboard,
        business,
        outlets,
        access,
        stock,
        wait = { time -> CompletableDeferred<Unit>().also { waits += time to it }.await() },
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    private fun openBanner(viewModel: DashboardViewModel = this.viewModel) =
        screen.launch { viewModel.banner.collect {} }

    /** Everything that the banner shows from now on, starting with what is there. */
    private fun shownBanners(viewModel: DashboardViewModel = this.viewModel): List<HomeBanner?> {
        val shown = mutableListOf<HomeBanner?>()
        screen.launch { viewModel.banner.collect { shown += it } }
        return shown
    }

    private fun failed(net: Long) = live(net).copy(status = LiveStatus.Failed)

    private fun old(status: LiveStatus) = live(net = 1_000).copy(status = status)

    private fun open(viewModel: DashboardViewModel = this.viewModel) {
        screen.launch { viewModel.state.collect {} }
    }

    private fun figures() = viewModel.state.value as DashboardUiState.Figures

    private fun live(net: Long, vararg outlets: Outlet = arrayOf(DENPASAR)): TodayState {
        val sales = Sales(count = 1, netAmount = net, refundAmount = 0)
        val rows = outlets.map { OutletSales(it.id, it.name, LocalDate.of(2026, 12, 20), sales) }
        return TodayState(TodaySales(rows, sales, Instant.EPOCH), LiveStatus.Live)
    }

    /** Like the real one it starts with Connecting and the last figures, here [first], and ends after NotAllowed. */
    private class FakeDashboard : DashboardRepository {
        private val states = MutableSharedFlow<TodayState>(extraBufferCapacity = 1)
        var first = TodayState(null, LiveStatus.Connecting)
        var opened = 0
        var running = 0

        override val today: Flow<TodayState> = flow {
            opened++
            running++
            try {
                emit(first)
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

    /** Goes on after a cancel, as the API does while it renews the tokens. */
    private class FakeStock : StockRepository {
        val reads = mutableListOf<CompletableDeferred<StockResult<LowStockCount>>>()

        fun answer(items: Int, outlets: Int, read: Int = reads.lastIndex) {
            reads[read].complete(StockResult.Success(LowStockCount(items, outlets)))
        }

        fun fail(failure: StockResult.Failure) {
            reads.last().complete(failure)
        }

        override suspend fun lowStockCount(): StockResult<LowStockCount> {
            val answer = CompletableDeferred<StockResult<LowStockCount>>().also { reads += it }
            return withContext(NonCancellable) { answer.await() }
        }

        override suspend fun lowStock() = error("Beranda shows only the count")

        override suspend fun stock(outletId: String) = error("Beranda shows only the count")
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
        val OFFLINE = HomeBanner.Stale(StaleReason.Offline, Instant.EPOCH)
        val NO_ANSWER = HomeBanner.Stale(StaleReason.NoAnswer, Instant.EPOCH)
        val GRACE = Subscription.Grace(LocalDate.of(2027, 1, 3))
        val WITA: ZoneId = ZoneId.of("Asia/Makassar")
        val WIT: ZoneId = ZoneId.of("Asia/Jayapura")
        val DENPASAR =
            Outlet("a1", "Kopi Senja · Denpasar", null, null, WITA, LocalTime.of(4, 0), null, isActive = true)
        val JAYAPURA = DENPASAR.copy(id = "a4", name = "Kopi Senja · Jayapura", zone = WIT)
    }
}
