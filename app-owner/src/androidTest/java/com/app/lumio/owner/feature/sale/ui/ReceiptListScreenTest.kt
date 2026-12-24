package com.app.lumio.owner.feature.sale.ui

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.app.lumio.designsystem.LumioTheme
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.dashboard.domain.LiveStatus
import com.app.lumio.owner.feature.dashboard.domain.OutletSales
import com.app.lumio.owner.feature.dashboard.domain.Sales
import com.app.lumio.owner.feature.dashboard.domain.TodaySales
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import com.app.lumio.owner.feature.sale.domain.Payment
import com.app.lumio.owner.feature.sale.domain.Receipt
import com.app.lumio.owner.feature.sale.domain.ReceiptPage
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.feature.sale.domain.SaleRepository
import com.app.lumio.owner.feature.sale.domain.SaleResult
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import com.app.lumio.owner.shared.stale.StaleReason
import com.app.lumio.owner.texts
import com.app.lumio.owner.waitUntil
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReceiptListScreenTest {
    @get:Rule
    val screen = ScreenRule()

    private val scope = CoroutineScope(Dispatchers.Main)
    private val sales = FakeSales()
    private val today = MutableStateFlow(TodayState(sales = null, LiveStatus.Connecting))

    @After
    fun close() = scope.cancel()

    @Test
    fun aRowTellsTheTimeOfTheOutletAndWhatNeedsAttention() = runBlocking(Dispatchers.Main) {
        val receipts = listOf(
            RECEIPT,
            RECEIPT.copy(
                id = "2",
                orderNumber = "A-043",
                totalAmount = -28_000,
                payments = listOf(Payment(true, "Cash"), Payment(false, "EDC BCA"), Payment(false, "EDC BCA")),
                status = ReceiptStatus.PartiallyRefunded,
                flagged = true,
            ),
            RECEIPT.copy(id = "3", orderNumber = "A-042", totalAmount = 0, payments = emptyList(), status = null),
        )
        show { Content(loaded(receipts)) }

        waitUntil(listOf("15.28 · Pesanan A-044", "Rp\u00A048.000", "Tunai", "Perlu dicek")) { row("A-044") }
        assertEquals(
            listOf(
                "15.28 · Pesanan A-043",
                "\u2212Rp\u00A028.000",
                "Tunai + EDC BCA",
                "Refund sebagian",
                "Perlu dicek",
            ),
            row("A-043"),
        )
        assertEquals(listOf("15.28 · Pesanan A-042", "Rp\u00A00", "Perlu dicek"), row("A-042"))
    }

    @Test
    fun eachDayHasOneHeadingAndTodayItsCount() = runBlocking(Dispatchers.Main) {
        val yesterday = RECEIPT.copy(businessDate = LocalDate.of(2026, 12, 19))
        val receipts = listOf(RECEIPT, yesterday.copy(id = "2"), yesterday.copy(id = "3"))
        show { Content(loaded(receipts), todayCount = 44) }

        waitUntil(listOf("Transaksi", "Min, 20 Des", "Sab, 19 Des")) { headings() }
        assertTrue("44 transaksi" in screen.texts())
    }

    @Test
    fun aRowIsAButtonOnlyWhenItLeadsSomewhere() = runBlocking(Dispatchers.Main) {
        show { Content(loaded(listOf(RECEIPT))) }
        waitUntil(false) { row("A-044").isEmpty() }
        assertFalse(SemanticsActions.OnClick in rowNode("A-044")!!.config)

        val opened = mutableListOf<Receipt>()
        show { Content(loaded(listOf(RECEIPT)), onOpen = { opened += it }) }
        waitUntil(true) { rowNode("A-044")?.config?.contains(SemanticsActions.OnClick) == true }
        rowNode("A-044")!!.config[SemanticsActions.OnClick].action!!.invoke()
        assertEquals(listOf(RECEIPT), opened)
    }

    @Test
    fun oldRowsStayBelowTheBannerThatSaysWhy() = runBlocking(Dispatchers.Main) {
        show { Content(loaded(listOf(RECEIPT)).copy(stale = StaleReason.Offline)) }

        waitUntil(true) { screen.texts().any { it.startsWith("Offline. Angka dari ") } }
        assertFalse(row("A-044").isEmpty())
    }

    @Test
    fun aListOf500ReceiptsScrollsToItsEndWithEachOnce() = runBlocking(Dispatchers.Main) {
        sales.count = 500
        val viewModel = viewModel()
        val listState = LazyListState()
        show {
            val state by viewModel.state.collectAsState()
            Content(state, listState = listState, onLoadMore = viewModel::loadMore)
        }
        viewModel.onShown(atTop = true, online = true)

        val seen = linkedSetOf<String>()
        withTimeout(180.seconds) {
            while ("Pesanan A-1" !in seen) {
                seen += screen.texts().filter { " · Pesanan " in it }.map { it.substringAfter(" · ") }
                // Less than a window, so that no row is jumped over.
                listState.scrollBy(listState.layoutInfo.viewportSize.height / 2f)
                delay(30.milliseconds)
            }
        }

        assertEquals((500 downTo 1).map { "Pesanan A-$it" }, seen.toList())
        assertEquals(10, sales.requests)
    }

    @Test
    fun aSaleThatArrivesShowsAtTheTopWithoutATouch() = runBlocking(Dispatchers.Main) {
        sales.count = 1
        today.value = figures(count = 1)
        val viewModel = viewModel()
        show { ReceiptListScreen(viewModel, online = true, contentPadding = PaddingValues()) }
        waitUntil(true) { "1 transaksi" in screen.texts() }

        sales.count = 2
        today.value = figures(count = 2)

        waitUntil(false) { row("A-2").isEmpty() }
        assertEquals(2, sales.requests)
    }

    @Test
    fun aListKeepsItsPlaceAndItsPagesWhenTheAppComesBack() = runBlocking(Dispatchers.Main) {
        sales.count = 200
        val viewModel = viewModel()
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        owner.lifecycle.currentState = Lifecycle.State.RESUMED
        show {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                ReceiptListScreen(viewModel, online = true, contentPadding = PaddingValues())
            }
        }
        waitUntil(false) { row("A-200").isEmpty() }
        scrollTo(45)
        waitUntil(2) { sales.requests }
        waitUntil(false) { row("A-155").isEmpty() }

        owner.lifecycle.currentState = Lifecycle.State.STARTED
        delay(100.milliseconds)
        owner.lifecycle.currentState = Lifecycle.State.RESUMED
        delay(500.milliseconds)

        assertEquals(2, sales.requests)
        assertFalse(row("A-155").isEmpty())
    }

    @Test
    fun aTapOnTheSelectedStatusLoadsNothing() = runBlocking(Dispatchers.Main) {
        sales.count = 1
        val viewModel = viewModel()
        show { ReceiptListScreen(viewModel, online = true, contentPadding = PaddingValues()) }
        waitUntil(false) { row("A-1").isEmpty() }

        tap("Semua")
        delay(500.milliseconds)
        assertEquals(1, sales.requests)

        tap("Lunas")
        waitUntil(2) { sales.requests }
    }

    private fun scrollTo(index: Int) = screen.nodes().single { SemanticsActions.ScrollToIndex in it.config }
        .config[SemanticsActions.ScrollToIndex].action!!.invoke(index)

    private fun tap(label: String) = screen.nodes()
        .single { label in it.texts() && SemanticsActions.OnClick in it.config }
        .config[SemanticsActions.OnClick].action!!.invoke()

    private fun viewModel() = ReceiptListViewModel(
        sales = sales,
        outlets = object : OutletRepository {
            override suspend fun outlets() = OutletsResult.Loaded(listOf(DENPASAR))
        },
        dashboard = object : DashboardRepository {
            override val today = this@ReceiptListScreenTest.today
        },
        now = { READ_AT },
        scope = scope,
    )

    private fun show(content: @Composable () -> Unit) = screen.show { LumioTheme(content) }

    @Composable
    private fun Content(
        content: ReceiptContent.Loaded,
        todayCount: Int? = null,
        onOpen: ((Receipt) -> Unit)? = null,
    ) = Content(
        ReceiptListState(SalesFilter(DENPASAR.id), listOf(DENPASAR), listId = 1, content),
        todayCount,
        LazyListState(),
        onOpen = onOpen,
    )

    @Composable
    private fun Content(
        state: ReceiptListState,
        todayCount: Int? = null,
        listState: LazyListState,
        onLoadMore: () -> Unit = {},
        onOpen: ((Receipt) -> Unit)? = null,
    ) = ReceiptListContent(
        state = state,
        todayCount = todayCount,
        listState = listState,
        contentPadding = PaddingValues(),
        onShow = {},
        onLoadMore = onLoadMore,
        onRetry = {},
        onOpen = onOpen,
    )

    private fun loaded(receipts: List<Receipt>) =
        ReceiptContent.Loaded(receipts, TODAY..TODAY, READ_AT, stale = null, More.None)

    private fun figures(count: Int): TodayState {
        val sales = Sales(count, netAmount = 0, refundAmount = 0)
        val outlet = OutletSales(DENPASAR.id, DENPASAR.name, TODAY, sales)
        return TodayState(TodaySales(listOf(outlet), sales, READ_AT.plusSeconds(count.toLong())), LiveStatus.Live)
    }

    /** The texts of the whole row, which is one stop for TalkBack. */
    private fun row(orderNumber: String) = rowNode(orderNumber)?.texts().orEmpty().filter { it.isNotEmpty() }

    private fun rowNode(orderNumber: String) =
        screen.nodes().singleOrNull { node -> node.texts().any { it.endsWith("Pesanan $orderNumber") } }

    private fun headings() = screen.nodes().filter { SemanticsProperties.Heading in it.config }.flatMap { it.texts() }

    /** Pages of 50, newest first. The cursor is the number of the next receipt. */
    private class FakeSales : SaleRepository {
        var count = 0
        var requests = 0

        override suspend fun receipts(
            outletId: String,
            days: ClosedRange<LocalDate>?,
            status: ReceiptStatus?,
            cursor: String?,
        ): SaleResult<ReceiptPage> {
            requests++
            val numbers = ((cursor?.toInt() ?: count) downTo 1).take(50)
            val next = numbers.last() - 1
            return SaleResult.Success(
                ReceiptPage(
                    receipts = numbers.map { RECEIPT.copy(id = "$it", orderNumber = "A-$it") },
                    nextCursor = if (next > 0) "$next" else null,
                ),
            )
        }
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 12, 20)
        val READ_AT: Instant = Instant.parse("2026-12-20T07:34:00Z")
        val DENPASAR = Outlet(
            id = "denpasar",
            name = "Denpasar",
            address = null,
            phone = null,
            zone = ZoneId.of("Asia/Makassar"),
            cutoff = LocalTime.of(4, 0),
            scheduleFrom = null,
            isActive = true,
        )
        val RECEIPT = Receipt(
            id = "1",
            receiptNumber = "A01-000444",
            businessDate = TODAY,
            soldAt = Instant.parse("2026-12-20T07:28:10Z"),
            orderNumber = "A-044",
            totalAmount = 48_000,
            payments = listOf(Payment(isCash = true, "Tunai")),
            status = ReceiptStatus.Paid,
            flagged = true,
        )
    }
}
