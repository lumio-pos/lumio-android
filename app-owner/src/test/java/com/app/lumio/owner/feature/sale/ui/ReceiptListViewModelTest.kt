package com.app.lumio.owner.feature.sale.ui

import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.dashboard.domain.LiveStatus
import com.app.lumio.owner.feature.dashboard.domain.OutletSales
import com.app.lumio.owner.feature.dashboard.domain.Sales
import com.app.lumio.owner.feature.dashboard.domain.TodaySales
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import com.app.lumio.owner.feature.sale.domain.Receipt
import com.app.lumio.owner.feature.sale.domain.ReceiptDetail
import com.app.lumio.owner.feature.sale.domain.ReceiptPage
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.feature.sale.domain.SaleRepository
import com.app.lumio.owner.feature.sale.domain.SaleResult
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import com.app.lumio.owner.shared.stale.StaleReason
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptListViewModelTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val sales = FakeSales()
    private val outlets = FakeOutlets()
    private val today = MutableStateFlow(TodayState(sales = null, LiveStatus.Connecting))
    private val dashboard = object : DashboardRepository {
        override val today = this@ReceiptListViewModelTest.today
    }
    private var now = Instant.parse("2026-12-20T07:34:00Z")
    private var figuresMade = 0L
    private val pauses = mutableListOf<Duration>()
    private val pauseEnds = Channel<Unit>(Channel.UNLIMITED)
    private val viewModel = ReceiptListViewModel(sales, outlets, dashboard, { now }, scope) {
        pauses += it
        pauseEnds.receive()
    }

    private val content get() = viewModel.state.value.content
    private val rows get() = content as ReceiptContent.Loaded
    private val ids get() = rows.receipts.map { it.id }

    @Test
    fun `the first list is that of today in the first active outlet`() {
        outlets.answer = OutletsResult.Loaded(listOf(DEPOK, BINTARO, DENPASAR))
        sales.add(3)

        open()

        assertEquals(listOf(Request("bintaro", day(20)..day(20))), sales.requests)
        val state = viewModel.state.value
        assertEquals(SalesFilter("bintaro"), state.filter)
        assertEquals(BINTARO, state.outlet)
        assertEquals(listOf("s3", "s2", "s1"), ids)
        assertEquals(More.None to now, rows.more to rows.readAt)
    }

    @Test
    fun `each period asks for its business dates`() {
        open()

        show { copy(period = Period.Yesterday) }
        show { copy(period = Period.Last7Days) }
        show { copy(status = ReceiptStatus.Refunded) }
        show { copy(outletId = "denpasar", period = Period.Today, status = null) }

        assertEquals(
            listOf(
                Request("bintaro", day(19)..day(19)),
                Request("bintaro", day(14)..day(20)),
                Request("bintaro", day(14)..day(20), ReceiptStatus.Refunded),
                Request("denpasar", day(20)..day(20)),
            ),
            sales.requests.drop(1),
        )
        assertEquals("the outlets are known", 1, outlets.reads)
    }

    @Test
    fun `today follows the time zone and the cut-off of the outlet`() {
        // Bintaro, Denpasar, Denpasar Malam.
        val expected = mapOf(
            "2026-12-19T16:30:00Z" to listOf(19, 19, 20),
            "2026-12-19T19:59:59Z" to listOf(19, 19, 20),
            "2026-12-19T20:00:00Z" to listOf(19, 20, 20),
            "2026-12-19T21:00:00Z" to listOf(20, 20, 20),
        )
        for ((instant, days) in expected) {
            now = Instant.parse(instant)
            val viewModel = ReceiptListViewModel(sales, outlets, dashboard, { now }, scope)
            sales.requests.clear()

            for (outlet in ACTIVE) viewModel.show(SalesFilter(outlet.id))

            assertEquals(instant, days.map { day(it)..day(it) }, sales.requests.map { it.days })
        }
    }

    @Test
    fun `the filter that shows already starts at the top again`() {
        open()
        val state = viewModel.state.value

        viewModel.show(state.filter)

        assertEquals(state.filter, viewModel.state.value.filter)
        assertTrue(viewModel.state.value.listId > state.listId)
        assertEquals(2, sales.requests.size)
    }

    @Test
    fun `a new filter is a new list from its first page`() {
        sales.add(60)
        open()
        viewModel.loadMore()
        val listId = viewModel.state.value.listId

        val answer = sales.hold()
        show { copy(status = ReceiptStatus.Paid) }
        assertEquals(ReceiptContent.Loading, content)
        assertTrue(viewModel.state.value.listId > listId)
        answer.complete(Unit)

        assertNull(sales.requests.last().cursor)
        assertEquals(50, ids.size)
    }

    @Test
    fun `an answer that comes after a new filter is not shown`() {
        sales.add(60)
        open()
        val late = sales.hold(stoppable = false)
        viewModel.loadMore()

        show { copy(period = Period.Last7Days) }
        late.complete(Unit)

        assertEquals(50, ids.size)
        assertEquals(day(14)..day(20), rows.days)
        viewModel.loadMore()
        assertEquals((60 downTo 1).map { "s$it" }, ids)
    }

    @Test
    fun `all dates stay only with an archived outlet`() {
        viewModel.show(SalesFilter("depok", Period.All))
        assertEquals(Request("depok", days = null), sales.requests.last())
        assertNull(rows.days)

        show { copy(outletId = "denpasar") }

        assertEquals(SalesFilter("denpasar", Period.Today), viewModel.state.value.filter)
        assertEquals(Request("denpasar", day(20)..day(20)), sales.requests.last())
    }

    @Test
    fun `an outlet that was archived after the last read still opens with all dates`() {
        open()
        outlets.answer = OutletsResult.Loaded(listOf(BINTARO, DENPASAR.copy(isActive = false)))
        val gate = CompletableDeferred<Unit>()
        outlets.gate = gate

        viewModel.show(SalesFilter("denpasar", Period.All))
        assertEquals("the name stays while the outlets are read", "Denpasar", viewModel.state.value.outlet?.name)
        gate.complete(Unit)

        assertEquals(SalesFilter("denpasar", Period.All), viewModel.state.value.filter)
        assertEquals(listOf(Request("denpasar", days = null)), sales.requests.drop(1))
        assertEquals(2, outlets.reads)
    }

    @Test
    fun `an outlet that the phone does not know yet is looked up`() {
        open()
        outlets.answer = OutletsResult.Loaded(ACTIVE + BINTARO.copy(id = "new"))

        viewModel.show(SalesFilter("new"))

        assertEquals("new", viewModel.state.value.outlet?.id)
        assertEquals(2, outlets.reads)
    }

    @Test
    fun `without an active outlet the archived one shows`() {
        outlets.answer = OutletsResult.Loaded(listOf(DEPOK))

        open()

        assertEquals(DEPOK, viewModel.state.value.outlet)
        assertEquals(Request("depok", day(20)..day(20)), sales.requests.single())
    }

    @Test
    fun `without any outlet nothing is asked`() {
        outlets.answer = OutletsResult.Loaded(emptyList())

        open()

        assertEquals(ReceiptContent.NoOutlet, content)
        assertEquals(emptyList<Request>(), sales.requests)
    }

    @Test
    fun `outlets that cannot be read say why, and a retry reads them again`() {
        val failures = mapOf(
            OutletsResult.NoAccess to ReceiptContent.NoAccess,
            OutletsResult.NoConnection to ReceiptContent.Failed,
            OutletsResult.Failed() to ReceiptContent.Failed,
        )
        for ((answer, expected) in failures) {
            outlets.answer = answer
            viewModel.onShown(atTop = true, online = true)
            assertEquals("$answer", expected, content)
        }
        outlets.answer = OutletsResult.Loaded(ACTIVE)

        viewModel.retry()

        assertEquals(emptyList<String>(), ids)
    }

    @Test
    fun `500 receipts come in order and once each while new sales arrive`() {
        sales.add(500)
        open()
        while (rows.more == More.Ready) {
            sales.add(2)
            viewModel.loadMore()
        }
        assertEquals((500 downTo 1).map { "s$it" }, ids)
        assertEquals(10, sales.requests.size)

        viewModel.onShown(atTop = true, online = true)
        while (rows.more == More.Ready) viewModel.loadMore()

        assertEquals((518 downTo 1).map { "s$it" }, ids)
    }

    @Test
    fun `the next page loads once at a time and not after the end`() {
        sales.add(60)
        open()
        val answer = sales.hold()

        viewModel.loadMore()
        viewModel.loadMore()
        assertEquals(More.Loading, rows.more)
        assertEquals(2, sales.requests.size)

        answer.complete(Unit)
        viewModel.loadMore()
        assertEquals(More.None, rows.more)
        assertEquals(2, sales.requests.size)
    }

    @Test
    fun `later pages keep the dates of the first one`() {
        sales.add(60)
        open()
        now = Instant.parse("2026-12-20T21:00:00Z")

        viewModel.loadMore()

        assertEquals(day(20)..day(20), sales.requests.last().days)
    }

    @Test
    fun `a failed page keeps the rows and is asked again with the same cursor`() {
        for (failure in listOf(SaleResult.Failed(), SaleResult.NoConnection)) {
            sales.reset(60)
            viewModel.show(SalesFilter("denpasar"))
            viewModel.show(SalesFilter("bintaro"))
            sales.failure = failure
            viewModel.loadMore()
            val cursor = sales.requests.last().cursor
            assertEquals(50 to More.Failed, ids.size to rows.more)

            val requests = sales.requests.size
            viewModel.loadMore()
            assertEquals("only a retry asks again", requests, sales.requests.size)

            sales.failure = null
            viewModel.retry()
            assertEquals(cursor, sales.requests.last().cursor)
            assertEquals(60 to More.None, ids.size to rows.more)
        }
    }

    @Test
    fun `a cursor that the API refuses makes the retry start from the first page`() {
        sales.add(60)
        open()
        sales.failure = SaleResult.CursorRefused
        viewModel.loadMore()
        assertEquals(50 to More.Failed, ids.size to rows.more)
        val listId = viewModel.state.value.listId

        sales.failure = null
        viewModel.retry()

        assertNull(sales.requests.last().cursor)
        assertEquals(50 to More.Ready, ids.size to rows.more)
        assertTrue(viewModel.state.value.listId > listId)
    }

    @Test
    fun `a first page that fails can be tried again`() {
        sales.failure = SaleResult.Failed()
        open()
        assertEquals(ReceiptContent.Failed, content)

        sales.failure = null
        viewModel.retry()

        assertEquals(emptyList<String>(), ids)
        assertEquals(2, outlets.reads)
    }

    @Test
    fun `without the permission the rows go`() {
        sales.add(60)
        open()
        sales.failure = SaleResult.NoAccess

        viewModel.loadMore()
        assertEquals(ReceiptContent.NoAccess, content)

        sales.failure = null
        open()
        sales.failure = SaleResult.NoAccess
        open()
        assertEquals(ReceiptContent.NoAccess, content)
    }

    @Test
    fun `an outlet that is lost makes way for the first active one`() {
        sales.add(60)
        open()
        sales.lostOutlet = "bintaro"
        outlets.answer = OutletsResult.Loaded(ACTIVE - BINTARO)

        viewModel.loadMore()

        assertEquals(SalesFilter("denpasar"), viewModel.state.value.filter)
        assertEquals("denpasar", sales.requests.last().outletId)
        assertEquals(50, ids.size)
    }

    @Test
    fun `a list near its end does not stop the search for another outlet`() {
        sales.add(60)
        open()
        sales.lostOutlet = "bintaro"
        outlets.answer = OutletsResult.Loaded(ACTIVE - BINTARO)
        val answer = CompletableDeferred<Unit>()
        outlets.gate = answer

        repeat(3) { viewModel.loadMore() }
        assertEquals(ReceiptContent.Loading, content)
        assertEquals(2 to 2, sales.requests.size to outlets.reads)

        answer.complete(Unit)
        assertEquals("denpasar", viewModel.state.value.outlet?.id)
        assertEquals(50, ids.size)
    }

    @Test
    fun `an outlet that is refused right after the outlets were read fails`() {
        sales.lostOutlet = "bintaro"

        open()

        assertEquals(ReceiptContent.Failed, content)
        assertEquals(1 to 1, sales.requests.size to outlets.reads)
    }

    @Test
    fun `an outlet that a new sale finds lost makes way for the first active one`() {
        sales.add(3)
        openWithFigures(count = 3)
        sales.lostOutlet = "bintaro"
        outlets.answer = OutletsResult.Loaded(ACTIVE - BINTARO)

        today.value = figures(4)

        assertEquals("denpasar", viewModel.state.value.outlet?.id)
        assertEquals(3, ids.size)
        assertEquals(2, outlets.reads)
    }

    @Test
    fun `a reload that fails keeps the rows and says why they are old`() {
        sales.add(3)
        open()
        val readAt = now
        now = now.plusSeconds(60)

        for ((failure, reason) in listOf(
            SaleResult.NoConnection to StaleReason.Offline,
            SaleResult.Failed() to StaleReason.NoAnswer,
        )) {
            sales.failure = failure
            open()
            assertEquals(Triple(3, readAt, reason), Triple(ids.size, rows.readAt, rows.stale))
        }

        sales.failure = null
        open()
        assertEquals(now to null, rows.readAt to rows.stale)
    }

    @Test
    fun `a screen that comes back leaves a first page that still loads alone`() {
        val answer = sales.hold()
        open()

        open()
        viewModel.onShown(atTop = true, online = false)

        assertEquals(ReceiptContent.Loading, content)
        answer.complete(Unit)
        assertEquals(1, sales.requests.size)
        assertEquals(emptyList<String>(), ids)
    }

    @Test
    fun `a first page starts again when the connection drops and returns meanwhile`() {
        sales.add(3)
        sales.failure = SaleResult.Failed()
        val old = sales.hold(stoppable = false)
        open()
        sales.failure = null

        viewModel.onShown(atTop = true, online = false)
        assertEquals("offline nothing is asked", 1, sales.requests.size)
        viewModel.onShown(atTop = true, online = true)
        old.complete(Unit)

        assertEquals(3, ids.size)
        assertEquals(2, sales.requests.size)
    }

    @Test
    fun `a first page that lands offline says so, but not one that lands in the background`() {
        for ((leave, stale) in listOf(
            { viewModel.onShown(atTop = true, online = false) } to StaleReason.Offline,
            { viewModel.onHidden() } to null,
        )) {
            open()
            val answer = sales.hold()
            viewModel.show(SalesFilter("bintaro"))
            leave()
            answer.complete(Unit)

            assertEquals(stale, rows.stale)
        }
    }

    @Test
    fun `a filter that is picked right after the return still reads the outlets`() {
        open()
        val answer = CompletableDeferred<Unit>()
        outlets.gate = answer
        open()

        show { copy(status = ReceiptStatus.Paid) }
        answer.complete(Unit)

        assertEquals(3, outlets.reads)
        assertEquals(emptyList<String>(), ids)
    }

    @Test
    fun `offline nothing is asked, and a list that was scrolled stays old until it is back at the top`() {
        viewModel.onShown(atTop = true, online = false)
        assertEquals(ReceiptContent.Failed, content)
        assertEquals(0 to 0, outlets.reads to sales.requests.size)

        for (filter in listOf(
            SalesFilter("bintaro", Period.Last7Days),
            SalesFilter("bintaro", status = ReceiptStatus.Paid),
        )) {
            sales.reset(60)
            viewModel.onShown(atTop = true, online = true)
            viewModel.show(filter)
            viewModel.onScrolled(atTop = false)
            viewModel.onShown(atTop = false, online = false)
            sales.add(1)
            val requests = sales.requests.size

            viewModel.onShown(atTop = false, online = true)
            assertEquals("the rows are still old", StaleReason.Offline, rows.stale)
            viewModel.loadMore()
            assertEquals("a next page does not make them new", StaleReason.Offline, rows.stale)
            assertEquals(60 to requests + 1, ids.size to sales.requests.size)

            viewModel.onScrolled(atTop = true)
            assertNull(rows.stale)
            assertEquals("s61" to requests + 2, ids.first() to sales.requests.size)
        }
    }

    @Test
    fun `a screen that comes back on the next business day starts a new list`() {
        sales.add(3)
        open()
        val listId = viewModel.state.value.listId
        now = Instant.parse("2026-12-20T21:00:00Z")

        viewModel.onShown(atTop = false, online = true)

        assertEquals(Request("bintaro", day(21)..day(21)), sales.requests.last())
        assertTrue(viewModel.state.value.listId > listId)
    }

    @Test
    fun `a first page that lands on the next business day is asked again`() {
        now = Instant.parse("2026-12-20T20:59:59Z")
        val answer = sales.hold()
        open()
        now = Instant.parse("2026-12-20T21:00:00Z")

        answer.complete(Unit)

        assertEquals(listOf(day(20)..day(20), day(21)..day(21)), sales.requests.map { it.days })
        assertEquals(day(21)..day(21), rows.days)
    }

    @Test
    fun `a new cut-off starts a new list`() {
        now = Instant.parse("2026-12-20T20:30:00Z")
        open()
        val listId = viewModel.state.value.listId
        outlets.answer = OutletsResult.Loaded(listOf(BINTARO.copy(cutoff = LocalTime.MIDNIGHT)))

        open()

        assertEquals(day(21)..day(21), rows.days)
        assertTrue(viewModel.state.value.listId > listId)
    }

    @Test
    fun `a failed page is asked again by itself, after a pause or when the page comes back`() {
        sales.add(60)
        for (event in listOf({ pauseEnds.trySend(Unit) }, { viewModel.onShown(atTop = false, online = true) })) {
            viewModel.show(SalesFilter("bintaro"))
            open()
            viewModel.onScrolled(atTop = false)
            sales.failure = SaleResult.NoConnection
            viewModel.loadMore()
            assertEquals(More.Failed, rows.more)
            sales.failure = null

            event()

            assertEquals(60 to More.None, ids.size to rows.more)
        }
    }

    @Test
    fun `a failed page does not keep the top from being loaded`() {
        sales.add(60)
        open()
        viewModel.onScrolled(atTop = false)
        sales.failure = SaleResult.NoConnection
        viewModel.loadMore()
        viewModel.onShown(atTop = false, online = false)
        viewModel.onScrolled(atTop = true)
        sales.failure = null
        sales.add(1)

        viewModel.onShown(atTop = true, online = true)

        assertEquals("s61" to null, ids.first() to rows.stale)
        assertNull(sales.requests.last().cursor)
    }

    @Test
    fun `at the top the rows stay until the new ones are there`() {
        sales.add(3)
        open()
        val listId = viewModel.state.value.listId
        sales.add(1)
        val answer = sales.hold()

        open()
        assertEquals(listOf("s3", "s2", "s1"), ids)

        answer.complete(Unit)
        assertEquals(listOf("s4", "s3", "s2", "s1"), ids)
        assertEquals(listId, viewModel.state.value.listId)
    }

    @Test
    fun `further down nothing moves until the list is back at the top`() {
        sales.add(3)
        open()
        viewModel.onScrolled(atTop = false)
        sales.add(1)

        viewModel.onShown(atTop = false, online = true)
        assertEquals(1 to 3, sales.requests.size to ids.size)

        viewModel.onScrolled(atTop = true)
        assertEquals(2 to 4, sales.requests.size to ids.size)
    }

    @Test
    fun `a next page waits for a reload`() {
        sales.add(60)
        open()
        sales.add(1)
        val reload = sales.hold()
        open()

        viewModel.loadMore()
        assertEquals(More.Loading to 2, rows.more to sales.requests.size)
        reload.complete(Unit)

        assertEquals("s61" to 50, ids.first() to ids.size)
        viewModel.loadMore()
        assertEquals((61 downTo 1).map { "s$it" }, ids)
    }

    @Test
    fun `a reload that a fling stops gives way to the next page and comes back at the top`() {
        sales.add(60)
        open()
        viewModel.onScrolled(atTop = false)
        val page = sales.hold(stoppable = false)
        viewModel.loadMore()
        viewModel.onShown(atTop = false, online = true)
        sales.add(1)
        val reload = sales.hold(stoppable = false)
        viewModel.onScrolled(atTop = true)
        assertNull("the reload goes first", sales.requests.last().cursor)

        viewModel.onScrolled(atTop = false)
        page.complete(Unit)
        reload.complete(Unit)
        assertEquals((60 downTo 1).map { "s$it" }, ids)

        viewModel.onScrolled(atTop = true)
        assertEquals("s61", ids.first())
    }

    @Test
    fun `a sale and a refund load the list again, the first figures do not`() {
        for (filter in listOf(
            SalesFilter("bintaro"),
            SalesFilter("bintaro", status = ReceiptStatus.Paid),
            SalesFilter("bintaro", Period.Last7Days),
        )) {
            sales.reset(3)
            today.value = TodayState(sales = null, LiveStatus.Connecting)
            val viewModel = ReceiptListViewModel(sales, outlets, dashboard, { now }, scope)
            val collector = scope.launch { viewModel.todayCount.collect {} }
            viewModel.show(filter)
            viewModel.onShown(atTop = true, online = true)
            val requests = sales.requests.size
            val reads = outlets.reads
            today.value = figures(3)
            assertEquals("$filter", requests, sales.requests.size)

            sales.add(1)
            today.value = figures(4)
            assertEquals("$filter", 4, (viewModel.state.value.content as ReceiptContent.Loaded).receipts.size)
            assertEquals(requests + 1, sales.requests.size)

            today.value = figures(4, refund = 22_000)
            assertEquals("$filter", requests + 2, sales.requests.size)

            today.value = figures(4, refund = 22_000, denpasar = 15)
            assertEquals("a sale of another outlet", requests + 2, sales.requests.size)
            assertEquals("the outlets are known", reads, outlets.reads)
            // The stream stays open for a moment, and this one must not ask during the next round.
            viewModel.onHidden()
            collector.cancel()
        }
    }

    @Test
    fun `a sale that comes while the first page loads loads it again`() {
        sales.add(3)
        openWithFigures(count = 3)
        val answer = sales.hold()
        show { copy(status = ReceiptStatus.Paid) }
        sales.add(1)
        today.value = figures(4)

        answer.complete(Unit)

        assertEquals(4, ids.size)
    }

    @Test
    fun `a reload does not touch a list that was scrolled, and comes back at the top`() {
        sales.add(3)
        open()
        sales.add(1)
        val late = sales.hold(stoppable = false)
        open()

        viewModel.onScrolled(atTop = false)
        late.complete(Unit)
        assertEquals(3, ids.size)

        viewModel.onScrolled(atTop = true)
        assertEquals(4, ids.size)

        val requests = sales.requests.size
        viewModel.onScrolled(atTop = false)
        viewModel.onScrolled(atTop = true)
        assertEquals("the rows are new", requests, sales.requests.size)
    }

    @Test
    fun `scrolling does not stop the next page`() {
        sales.add(60)
        open()
        val answer = sales.hold()
        viewModel.loadMore()

        viewModel.onScrolled(atTop = false)
        answer.complete(Unit)

        assertEquals(60, ids.size)
    }

    @Test
    fun `a failed reload tries again with growing pauses until it succeeds`() {
        sales.add(3)
        open()
        sales.failure = SaleResult.Failed()
        open()
        repeat(6) { pauseEnds.trySend(Unit) }
        assertEquals(listOf(2, 4, 8, 16, 32, 60, 60).map { it.seconds }, pauses)
        assertEquals(StaleReason.NoAnswer, rows.stale)

        sales.failure = null
        pauseEnds.trySend(Unit)

        assertNull(rows.stale)
        assertEquals(7, pauses.size)
    }

    @Test
    fun `a failed reload waits for as long as the API asks`() {
        sales.add(3)
        open()
        sales.failure = SaleResult.Failed(retryAfter = 90.seconds)
        open()
        sales.failure = null
        outlets.answer = OutletsResult.Failed(retryAfter = 100.seconds)
        open()
        // Without a wish of the API the pauses are the usual ones.
        outlets.answer = OutletsResult.NoConnection
        open()

        assertEquals(listOf(90, 100, 2).map { it.seconds }, pauses)
    }

    @Test
    fun `a failed next page waits for as long as the API asks`() {
        sales.add(120)
        open()
        sales.failure = SaleResult.Failed(retryAfter = 90.seconds)

        viewModel.loadMore()

        assertEquals(More.Failed to listOf(90.seconds), rows.more to pauses)
    }

    @Test
    fun `nothing is asked again in the background or without a connection`() {
        sales.add(3)
        for (leave in listOf({ viewModel.onHidden() }, { viewModel.onShown(atTop = true, online = false) })) {
            sales.failure = null
            open()
            sales.failure = SaleResult.Failed()
            open()
            leave()
            val requests = sales.requests.size

            pauseEnds.trySend(Unit)
            assertEquals(requests, sales.requests.size)
            assertTrue("nobody waits", pauseEnds.tryReceive().isSuccess)
        }

        sales.failure = null
        openWithFigures(count = 3)
        viewModel.onHidden()
        val requests = sales.requests.size
        today.value = figures(4)
        assertEquals(requests, sales.requests.size)
    }

    @Test
    fun `a sale whose reload failed asks again`() {
        sales.add(3)
        openWithFigures(count = 3)
        sales.add(1)
        sales.failure = SaleResult.Failed()
        today.value = figures(4)
        assertEquals(3, ids.size)

        sales.failure = null
        pauseEnds.trySend(Unit)

        assertEquals(4, ids.size)
    }

    @Test
    fun `late first figures load a list with more pages again, also after a scroll`() {
        sales.add(60)
        collectCount()
        open()
        viewModel.onScrolled(atTop = false)
        sales.add(1)
        now = now.plusSeconds(6)

        today.value = figures(61)
        assertEquals(1, sales.requests.size)

        viewModel.onScrolled(atTop = true)
        assertEquals("s61" to 2, ids.first() to sales.requests.size)
    }

    @Test
    fun `first figures that come with the first page load nothing`() {
        sales.add(60)
        collectCount()
        open()
        now = now.plusSeconds(4)

        today.value = figures(61)

        assertEquals(1, sales.requests.size)
    }

    @Test
    fun `a first count that a complete list does not have loads it again once`() {
        sales.add(3)
        collectCount()
        open()
        sales.add(1)

        today.value = figures(4)
        assertEquals(4, ids.size)

        // The dashboard and the list can differ for longer. That must not ask without end.
        show { copy(outletId = "denpasar") }
        assertEquals(4, sales.requests.size)
    }

    @Test
    fun `a list that stays open starts again when the business date changes`() {
        for ((status, liveStatus) in listOf(null to LiveStatus.Live, ReceiptStatus.Paid to LiveStatus.Failed)) {
            now = Instant.parse("2026-12-20T20:59:00Z")
            today.value = figures(44)
            val viewModel = ReceiptListViewModel(sales, outlets, dashboard, { now }, scope)
            val collector = scope.launch { viewModel.todayCount.collect {} }
            viewModel.show(SalesFilter("bintaro", status = status))
            viewModel.onShown(atTop = false, online = true)
            val listId = viewModel.state.value.listId

            now = Instant.parse("2026-12-20T21:00:01Z")
            // With all streams taken the repository reads once in a while and says so.
            today.value = figures(0, day = day(21), denpasar = 0).copy(status = liveStatus)

            val state = viewModel.state.value
            assertEquals(day(21)..day(21), (state.content as ReceiptContent.Loaded).days)
            assertTrue(state.listId > listId)
            collector.cancel()
        }
    }

    @Test
    fun `while a new cut-off waits the date is that of the dashboard`() {
        // 00.30 in Bintaro. The new cut-off of 00.00 starts later, so the business day is still the old one.
        now = Instant.parse("2026-12-20T17:30:00Z")
        val waiting = BINTARO.copy(cutoff = LocalTime.MIDNIGHT, scheduleFrom = Instant.parse("2026-12-22T17:00:00Z"))
        outlets.answer = OutletsResult.Loaded(listOf(waiting))
        collectCount()
        open()
        assertEquals("nobody knows better yet", day(21)..day(21), rows.days)

        today.value = figures(44)

        assertEquals(day(20)..day(20), rows.days)
        assertEquals(44, viewModel.todayCount.value)
    }

    @Test
    fun `newer figures without a change still correct the date`() {
        // 23.00 in Bintaro, then 00.30. The new cut-off of 00.00 waits, so the outlet still sells on the old day.
        now = Instant.parse("2026-12-20T16:00:00Z")
        outlets.answer = OutletsResult.Loaded(listOf(BINTARO.copy(cutoff = LocalTime.MIDNIGHT)))
        openWithFigures(count = 44)
        viewModel.onHidden()
        now = Instant.parse("2026-12-20T17:30:00Z")
        open()
        assertEquals("nobody knows better yet", day(21)..day(21), rows.days)

        today.value = figures(44)

        assertEquals(day(20)..day(20), rows.days)
    }

    @Test
    fun `old figures do not bring back yesterday`() {
        collectCount()
        val old = figures(44)
        today.value = old
        open()
        viewModel.onHidden()
        now = Instant.parse("2026-12-21T01:00:00Z")

        open()
        assertEquals(day(21)..day(21), rows.days)
        today.value = old.copy(status = LiveStatus.Connecting)

        assertEquals(day(21)..day(21), rows.days)
        assertNull(viewModel.todayCount.value)
    }

    @Test
    fun `the count shows for all receipts of today`() {
        collectCount()
        open()
        assertNull(viewModel.todayCount.value)

        today.value = figures(44)
        assertEquals(44, viewModel.todayCount.value)
        show { copy(outletId = "denpasar") }
        assertEquals(14, viewModel.todayCount.value)

        today.value = TodayState(sales = null, LiveStatus.NotAllowed)
        assertNull(viewModel.todayCount.value)
    }

    @Test
    fun `yesterday holds no stream, and other filters show no count`() {
        today.value = figures(44)
        collectCount()
        open()
        assertEquals(44 to 1, viewModel.todayCount.value to today.subscriptionCount.value)

        viewModel.show(SalesFilter("bintaro", Period.Yesterday))
        assertEquals(null to 0, viewModel.todayCount.value to today.subscriptionCount.value)

        for (filter in listOf(
            SalesFilter("bintaro", Period.Last7Days),
            SalesFilter("bintaro", status = ReceiptStatus.Paid),
        )) {
            viewModel.show(filter)
            assertEquals("$filter", null to 1, viewModel.todayCount.value to today.subscriptionCount.value)
        }

        viewModel.show(SalesFilter("bintaro"))
        assertEquals(44 to 1, viewModel.todayCount.value to today.subscriptionCount.value)
    }

    /** The screen comes to the front with the list at the top. */
    private fun open() = viewModel.onShown(atTop = true, online = true)

    private fun show(change: SalesFilter.() -> SalesFilter) = viewModel.show(viewModel.state.value.filter.change())

    private fun collectCount() {
        scope.launch { viewModel.todayCount.collect {} }
    }

    private fun day(day: Int) = LocalDate.of(2026, 12, day)

    private fun figures(bintaro: Int, refund: Long = 0, day: LocalDate = day(20), denpasar: Int = 14) = TodayState(
        TodaySales(
            outlets = listOf(
                OutletSales("bintaro", "Bintaro", day, Sales(bintaro, 0, refund)),
                OutletSales("denpasar", "Denpasar", day, Sales(denpasar, 0, 0)),
            ),
            allOutlets = Sales(bintaro + denpasar, 0, refund),
            generatedAt = now.plusMillis(++figuresMade),
        ),
        LiveStatus.Live,
    )

    private fun openWithFigures(count: Int) {
        today.value = figures(count)
        collectCount()
        open()
    }

    private data class Request(
        val outletId: String,
        val days: ClosedRange<LocalDate>?,
        val status: ReceiptStatus? = null,
        val cursor: String? = null,
    )

    /** Pages like the API: 50 rows, newest first, and a cursor that names the last row of the page before. */
    private class FakeSales : SaleRepository {
        val requests = mutableListOf<Request>()
        var failure: SaleResult<Nothing>? = null
        var lostOutlet: String? = null
        private var count = 0
        private var held: Pair<CompletableDeferred<Unit>, Boolean>? = null

        fun add(number: Int) {
            count += number
        }

        fun reset(number: Int) {
            count = number
        }

        /** The next answer waits for the result. One that is not [stoppable] comes even after it was cancelled. */
        fun hold(stoppable: Boolean = true) =
            CompletableDeferred<Unit>().also { held = it to stoppable }

        override suspend fun receipts(
            outletId: String,
            days: ClosedRange<LocalDate>?,
            status: ReceiptStatus?,
            cursor: String?,
        ): SaleResult<ReceiptPage> {
            requests += Request(outletId, days, status, cursor)
            val answer = when {
                failure != null -> failure!!
                outletId == lostOutlet -> SaleResult.OutletLost
                else -> SaleResult.Success(page(cursor))
            }
            held?.let { (gate, stoppable) ->
                held = null
                if (stoppable) gate.await() else withContext(NonCancellable) { gate.await() }
            }
            return answer
        }

        override suspend fun receipt(saleId: String): SaleResult<ReceiptDetail?> = error("The list reads no receipt")

        private fun page(cursor: String?): ReceiptPage {
            val newest = cursor?.let { it.removePrefix("after-s").toInt() - 1 } ?: count
            val rows = (newest downTo 1).take(50)
            return ReceiptPage(rows.map(::receipt), rows.lastOrNull()?.takeIf { it > 1 }?.let { "after-s$it" })
        }

        private fun receipt(number: Int) = Receipt(
            id = "s$number",
            receiptNumber = "A01-$number",
            businessDate = LocalDate.of(2026, 12, 20),
            soldAt = Instant.parse("2026-12-20T00:00:00Z").plusSeconds(number.toLong()),
            orderNumber = "A-$number",
            totalAmount = 48_000,
            payments = emptyList(),
            status = ReceiptStatus.Paid,
            flagged = false,
        )
    }

    private class FakeOutlets : OutletRepository {
        var answer: OutletsResult = OutletsResult.Loaded(ACTIVE + DEPOK)
        var reads = 0
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun outlets(): OutletsResult {
            reads++
            gate?.await()
            return answer
        }
    }

    private companion object {
        val BINTARO = Outlet(
            id = "bintaro",
            name = "Bintaro",
            address = null,
            phone = null,
            zone = ZoneId.of("Asia/Jakarta"),
            cutoff = LocalTime.of(4, 0),
            scheduleFrom = null,
            isActive = true,
        )
        val DENPASAR = BINTARO.copy(id = "denpasar", name = "Denpasar", zone = ZoneId.of("Asia/Makassar"))
        val DENPASAR_MALAM = DENPASAR.copy(id = "malam", name = "Denpasar Malam", cutoff = LocalTime.MIDNIGHT)
        val DEPOK = BINTARO.copy(id = "depok", name = "Depok", isActive = false)
        val ACTIVE = listOf(BINTARO, DENPASAR, DENPASAR_MALAM)
    }
}
