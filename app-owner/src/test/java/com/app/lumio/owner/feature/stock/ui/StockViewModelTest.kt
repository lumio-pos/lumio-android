package com.app.lumio.owner.feature.stock.ui

import com.app.lumio.owner.feature.stock.domain.OutletAlerts
import com.app.lumio.owner.feature.stock.domain.StockBadge
import com.app.lumio.owner.feature.stock.domain.StockFilter
import com.app.lumio.owner.feature.stock.domain.StockItem
import com.app.lumio.owner.feature.stock.domain.StockRepository
import com.app.lumio.owner.feature.stock.domain.StockResult
import com.app.lumio.owner.feature.stock.domain.StockResult.Failure
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import com.app.lumio.owner.shared.stale.StaleReason
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StockViewModelTest {
    private val stock = FakeStock()
    private val outlets = FakeOutlets()
    private var now = NINE
    private val pauses = mutableListOf<Duration>()
    private val pauseEnds = Channel<Unit>(Channel.UNLIMITED)
    private val viewModel = StockViewModel(stock, outlets, { now }, CoroutineScope(Dispatchers.Unconfined)) {
        pauses += it
        pauseEnds.receive()
    }

    private val state get() = viewModel.state.value

    private val content get() = (state.stock as? StockState.Loaded)?.content as? StockContent.OneOutlet

    /** The names of the rows of the picked outlet, or null when it shows none. */
    private val rows get() = content?.stock?.rows(StockFilter.All)?.map { it.name }

    @Test
    fun `the first read shows its rows with the time it started`() {
        assertEquals(StockState.Loading, state.stock)

        viewModel.refresh(online = true)
        assertEquals(StockState.Loading, state.stock)
        now = TEN
        stock.answerAll(StockResult.Success(ROWS))

        assertEquals(loaded(ROWS, NINE, stale = null), state.stock)
    }

    @Test
    fun `without rows a failure takes the whole screen`() {
        val states = mapOf(
            Failure.NoConnection to StockState.Failed,
            Failure.NoAnswer() to StockState.Failed,
            Failure.NoAccess to StockState.NoAccess,
        )

        for ((failure, shown) in states) {
            viewModel.refresh(online = true)
            assertEquals("$failure: a retry loads", StockState.Loading, state.stock)
            stock.answerAll(failure)
            assertEquals("$failure", shown, state.stock)
        }
    }

    @Test
    fun `old rows stay with their time and say why they are old`() {
        for (rows in listOf(ROWS, emptyList())) {
            for ((failure, reason) in REASONS) {
                loadAll(rows)
                now = TEN

                viewModel.refresh(online = true)
                assertEquals(loaded(rows, NINE, stale = null), state.stock)
                stock.answerAll(failure)

                assertEquals(loaded(rows, NINE, reason), state.stock)
            }
        }
    }

    @Test
    fun `a read that works takes the place of old rows, and their banner stays until then`() {
        loadAll()
        viewModel.refresh(online = false)
        now = TEN

        viewModel.refresh(online = true)
        assertEquals(loaded(ROWS, NINE, StaleReason.Offline), state.stock)
        stock.answerAll(StockResult.Success(emptyList()))

        assertEquals(loaded(emptyList(), TEN, stale = null), state.stock)
    }

    @Test
    fun `rows go away when the role may not see them any more`() {
        loadAll()
        viewModel.refresh(online = true)
        stock.answerAll(Failure.NoAccess)
        assertEquals(StockState.NoAccess, state.stock)

        loadOutlet("a", "Susu")
        viewModel.refresh(online = true)
        stock.answer("a", Failure.NoAccess)
        assertEquals(StockState.NoAccess, state.stock)
    }

    @Test
    fun `offline nothing is sent`() {
        viewModel.refresh(online = false)
        assertEquals(StockState.Failed, state.stock)
        assertEquals(0, stock.reads.size + outlets.reads)

        loadAll()
        viewModel.refresh(online = false)
        assertEquals(loaded(ROWS, NINE, StaleReason.Offline), state.stock)
        assertEquals(1, stock.reads.size)
        assertEquals(1, outlets.reads)
    }

    @Test
    fun `a cancelled read that still answers does not write over a newer one`() {
        stock.ignoresCancel = true
        for (late in listOf(StockResult.Success(emptyList<OutletAlerts>()), Failure.NoAccess, Failure.NoAnswer())) {
            viewModel.refresh(online = true)
            val cancelled = stock.all.last()
            loadAll()

            cancelled.complete(late)

            assertEquals("$late", loaded(ROWS, NINE, stale = null), state.stock)
        }
    }

    @Test
    fun `a read that the lost connection cancels does not remove the banner`() {
        loadAll()
        stock.ignoresCancel = true

        viewModel.refresh(online = true)
        viewModel.refresh(online = false)
        stock.answerAll(StockResult.Success(emptyList()))

        assertEquals(loaded(ROWS, NINE, StaleReason.Offline), state.stock)
    }

    @Test
    fun `the picker offers the outlets that are not archived, also while the stock loads`() {
        viewModel.refresh(online = true)

        assertEquals(listOf("a", "b"), state.outlets.map { it.id })
        assertNull(state.picked)
        assertEquals(StockState.Loading, state.stock)
    }

    @Test
    fun `the last outlets stay when a later read of them fails`() {
        loadAll()

        for (failure in listOf(OutletsResult.Failed(), OutletsResult.NoConnection, OutletsResult.NoAccess)) {
            outlets.answer = failure
            viewModel.refresh(online = true)
            assertEquals("$failure", listOf("a", "b"), state.outlets.map { it.id })
        }
    }

    @Test
    fun `a picked outlet gets its new name, and stays when it is archived`() {
        loadOutlet("a", "Susu")
        val renamed = outlet("a", "Antasari Baru", isActive = false)

        outlets.answer = OutletsResult.Loaded(listOf(renamed, B))
        viewModel.refresh(online = true)

        assertEquals(renamed, state.picked)
        assertEquals(listOf(B), state.outlets)
        assertEquals(listOf("Susu"), rows)
    }

    @Test
    fun `an outlet shows its own rows with the time their read started`() {
        loadAll()
        now = TEN

        viewModel.chooseOutlet("a", online = true)
        assertEquals(StockUiState(listOf(A, B), A, StockFilter.All, StockState.Loading), state)
        now = NINE
        stock.answer("a", items("Susu"))

        assertOutletRows(TEN, stale = null)
        assertEquals("the outlets are not read for it", 1, outlets.reads)
    }

    @Test
    fun `the first read of an outlet that fails leaves no rows, and a retry reads it again`() {
        loadAll()
        viewModel.chooseOutlet("a", online = true)

        stock.answer("a", Failure.NoAnswer())
        assertEquals(StockState.Failed, state.stock)

        viewModel.refresh(online = true)
        assertEquals(StockState.Loading, state.stock)
        stock.answer("a", items("Susu"))
        assertEquals(listOf("Susu"), rows)
        assertEquals(listOf(null, "a", "a"), stock.reads)
    }

    @Test
    fun `old rows of an outlet stay with their time and say why they are old`() {
        loadOutlet("a", "Susu")
        now = TEN

        for ((failure, reason) in REASONS) {
            viewModel.refresh(online = true)
            assertEquals(listOf("Susu"), rows)
            stock.answer("a", failure)
            assertOutletRows(NINE, reason)
        }

        viewModel.refresh(online = false)
        assertOutletRows(NINE, StaleReason.Offline)
    }

    @Test
    fun `offline another outlet has no rows and sends nothing, and loads when the connection returns`() {
        loadOutlet("a", "Susu")
        viewModel.refresh(online = false)

        viewModel.chooseOutlet("b", online = false)
        assertEquals(B to StockState.Failed, state.picked to state.stock)
        assertEquals(listOf(null, "a"), stock.reads)

        viewModel.refresh(online = true)
        stock.answer("b", items("Teh"))
        assertEquals(listOf("Teh"), rows)
    }

    @Test
    fun `a filter sends nothing, stays through a reload and ends with another outlet`() {
        loadOutlet("a", "Susu")

        viewModel.chooseFilter(StockFilter.Low)
        assertEquals(StockFilter.Low, state.filter)
        assertEquals(listOf(null, "a"), stock.reads)

        viewModel.refresh(online = true)
        stock.answer("a", items("Kopi"))
        assertEquals(StockFilter.Low, state.filter)

        viewModel.chooseOutlet("b", online = true)
        assertEquals(StockFilter.All, state.filter)
    }

    @Test
    fun `the outlet that is picked already, or that is not in the list, changes nothing`() {
        loadAll()
        val all = state
        for (id in listOf(null, "gone", "archived")) {
            viewModel.chooseOutlet(id, online = true)
            assertEquals("$id", all, state)
        }

        loadOutlet("a", "Susu")
        viewModel.chooseFilter(StockFilter.Low)
        val one = state
        viewModel.chooseOutlet("a", online = true)
        assertEquals(one, state)
        assertEquals(listOf(null, "a"), stock.reads)
    }

    @Test
    fun `a late answer of the outlet that was left never shows`() {
        val lates = listOf(items("Susu"), Failure.NoAnswer(), Failure.NoAccess, Failure.OutletLost)
        for (ignoresCancel in listOf(false, true)) {
            stock.ignoresCancel = ignoresCancel
            for (late in lates) {
                viewModel.chooseOutlet(null, online = true)
                loadAll()
                viewModel.chooseOutlet("a", online = true)
                val left = stock.ofOutlet.getValue("a")

                viewModel.chooseOutlet("b", online = true)
                left.complete(late)
                assertEquals("$late", B to StockState.Loading, state.picked to state.stock)
                stock.answer("b", items("Teh"))

                assertEquals("$late", B to listOf("Teh"), state.picked to rows)
            }
        }
    }

    @Test
    fun `a late answer never shows between one outlet and all of them`() {
        stock.ignoresCancel = true
        loadAll()

        viewModel.chooseOutlet("a", online = true)
        viewModel.chooseOutlet(null, online = true)
        stock.answer("a", Failure.NoAnswer())
        assertEquals(null to StockState.Loading, state.picked to state.stock)

        viewModel.chooseOutlet("b", online = true)
        stock.answerAll(Failure.NoAnswer())
        assertEquals(B to StockState.Loading, state.picked to state.stock)
    }

    @Test
    fun `an outlet that is picked again is read again`() {
        stock.ignoresCancel = true
        loadAll()
        viewModel.chooseOutlet("a", online = true)
        val first = stock.ofOutlet.getValue("a")
        viewModel.chooseOutlet("b", online = true)
        viewModel.chooseOutlet("a", online = true)

        first.complete(items("Susu"))
        assertEquals(A to StockState.Loading, state.picked to state.stock)
        stock.answer("a", items("Kopi"))

        assertEquals(listOf("Kopi"), rows)
    }

    @Test
    fun `a lost outlet leads back to all outlets with a new list of them`() {
        for (hadRows in listOf(false, true)) {
            outlets.answer = OutletsResult.Loaded(listOf(A, B))
            loadAll()
            viewModel.chooseOutlet("a", online = true)
            if (hadRows) {
                stock.answer("a", items("Susu"))
                viewModel.refresh(online = true)
            }
            viewModel.chooseFilter(StockFilter.Low)
            outlets.answer = OutletsResult.Loaded(listOf(B))
            val readsBefore = outlets.reads

            stock.answer("a", Failure.OutletLost)

            assertEquals(StockUiState(listOf(B), null, StockFilter.All, StockState.Loading), state)
            assertEquals(readsBefore + 1, outlets.reads)
            stock.answerAll(StockResult.Success(ROWS))
            assertEquals(loaded(ROWS, NINE, stale = null), state.stock)
        }
    }

    @Test
    fun `a failed reload of all outlets or of one tries again with growing pauses until it succeeds`() {
        for (outletId in listOf(null, "a")) {
            pauses.clear()
            loadAll()
            if (outletId != null) loadOutlet(outletId, "Susu")
            now = TEN
            viewModel.refresh(online = true)
            stock.fail(outletId, Failure.NoAnswer(retryAfter = 30.seconds))
            for (failure in listOf(Failure.NoConnection, Failure.NoAnswer())) {
                pauseEnds.trySend(Unit)
                stock.fail(outletId, failure)
            }
            assertEquals(listOf(30, 4, 8).map { it.seconds }, pauses)
            val old = state.stock as StockState.Loaded
            assertEquals("$outletId", NINE to StaleReason.NoAnswer, old.readAt to old.stale)

            pauseEnds.trySend(Unit)
            if (outletId == null) stock.answerAll(StockResult.Success(ROWS)) else stock.answer("a", items("Kopi"))

            val new = state.stock as StockState.Loaded
            assertEquals("$outletId", TEN to null, new.readAt to new.stale)
            assertEquals(3, pauses.size)
        }
    }

    @Test
    fun `nothing is asked again in the background, offline, without rows or after another pick`() {
        val ways = listOf(
            { viewModel.onHidden() },
            { viewModel.refresh(online = false) },
            { viewModel.chooseOutlet("b", online = false) },
        )
        for (leave in ways) {
            viewModel.chooseOutlet(null, online = true)
            loadAll()
            loadOutlet("a", "Susu")
            viewModel.refresh(online = true)
            stock.answer("a", Failure.NoAnswer())
            leave()
            assertNothingIsAsked()
        }

        for (failure in listOf(Failure.NoAccess, Failure.NoAnswer())) {
            viewModel.chooseOutlet(null, online = true)
            viewModel.chooseOutlet("a", online = true)
            stock.answer("a", failure)
            assertNothingIsAsked()
        }
    }

    @Test
    fun `outlets that cannot be read are asked again although the stock loads`() {
        val failures = mapOf(
            OutletsResult.Failed(30.seconds) to 30.seconds,
            OutletsResult.Failed() to 2.seconds,
            OutletsResult.NoConnection to 2.seconds,
        )
        for ((failure, pause) in failures) {
            pauses.clear()
            outlets.answer = OutletsResult.Loaded(listOf(B))
            loadAll()
            outlets.answer = failure
            loadAll()
            assertEquals("$failure", listOf(pause), pauses)
            assertEquals(listOf(B), state.outlets)

            outlets.answer = OutletsResult.Loaded(listOf(A, B))
            pauseEnds.trySend(Unit)

            assertEquals("$failure", listOf(A, B), state.outlets)
            assertEquals(1, pauses.size)
        }
    }

    @Test
    fun `the outlets are not asked again in the background, offline or without access`() {
        for (leave in listOf({ viewModel.onHidden() }, { viewModel.refresh(online = false) })) {
            outlets.answer = OutletsResult.Failed()
            loadAll()
            leave()
            assertNothingIsAsked()
        }

        outlets.answer = OutletsResult.NoAccess
        loadAll()
        assertNothingIsAsked()
    }

    @Test
    fun `a pick does not stop the read of the outlets`() {
        loadAll()
        val late = CompletableDeferred<OutletsResult>()
        outlets.late = late
        viewModel.refresh(online = true)

        viewModel.chooseOutlet("a", online = true)
        late.complete(OutletsResult.Loaded(listOf(A)))

        assertEquals(A to listOf(A), state.picked to state.outlets)
    }

    @Test
    fun `a cancelled read of the outlets does not write over a newer one`() {
        val late = CompletableDeferred<OutletsResult>()
        outlets.late = late
        viewModel.refresh(online = true)
        outlets.late = null
        loadAll()

        late.complete(OutletsResult.Loaded(listOf(B)))

        assertEquals(listOf(A, B), state.outlets)
    }

    @Test
    fun `a pick goes by the connection of the moment, not by that of the last visit`() {
        loadAll()
        viewModel.refresh(online = false)
        val reads = stock.reads.size

        viewModel.chooseOutlet("a", online = true)

        assertEquals(StockState.Loading, state.stock)
        assertEquals(reads + 1, stock.reads.size)
    }

    private fun assertNothingIsAsked() {
        val reads = stock.reads.size + outlets.reads
        pauseEnds.trySend(Unit)
        assertEquals(reads, stock.reads.size + outlets.reads)
        assertTrue("nobody waits", pauseEnds.tryReceive().isSuccess)
    }

    private fun loadAll(rows: List<OutletAlerts> = ROWS) {
        now = NINE
        viewModel.refresh(online = true)
        stock.answerAll(StockResult.Success(rows))
        assertEquals(loaded(rows, NINE, stale = null), state.stock)
    }

    private fun loadOutlet(id: String, item: String) {
        if (state.outlets.isEmpty()) loadAll()
        viewModel.chooseOutlet(id, online = true)
        stock.answer(id, items(item))
        assertEquals(listOf(item), rows)
    }

    private fun assertOutletRows(readAt: Instant, stale: StaleReason?) {
        assertEquals(listOf("Susu"), rows)
        val shown = state.stock as StockState.Loaded
        assertEquals(readAt to stale, shown.readAt to shown.stale)
    }

    private class FakeStock : StockRepository {
        /** The id of the outlet of each read, or null for all outlets. */
        val reads = mutableListOf<String?>()
        val all = mutableListOf<CompletableDeferred<StockResult<List<OutletAlerts>>>>()

        /** The last read of each outlet. */
        val ofOutlet = mutableMapOf<String, CompletableDeferred<StockResult<List<StockItem>>>>()

        /** As the API does while it renews the tokens. */
        var ignoresCancel = false

        fun answerAll(result: StockResult<List<OutletAlerts>>) {
            all.last().complete(result)
        }

        fun fail(outletId: String?, failure: Failure) =
            if (outletId == null) answerAll(failure) else answer(outletId, failure)

        fun answer(outletId: String, result: StockResult<List<StockItem>>) {
            ofOutlet.getValue(outletId).complete(result)
        }

        override suspend fun lowStock(): StockResult<List<OutletAlerts>> {
            reads += null
            return CompletableDeferred<StockResult<List<OutletAlerts>>>().also { all += it }.answer()
        }

        override suspend fun lowStockCount() = error("Only Beranda counts")

        override suspend fun stock(outletId: String): StockResult<List<StockItem>> {
            reads += outletId
            return CompletableDeferred<StockResult<List<StockItem>>>().also { ofOutlet[outletId] = it }.answer()
        }

        private suspend fun <T> CompletableDeferred<T>.answer(): T =
            if (ignoresCancel) withContext(NonCancellable) { await() } else await()
    }

    private class FakeOutlets : OutletRepository {
        var answer: OutletsResult = OutletsResult.Loaded(listOf(A, outlet("archived", "Arsip", isActive = false), B))
        var reads = 0

        /** When set, a read waits for it and goes on after a cancel, as the API does while it renews the tokens. */
        var late: CompletableDeferred<OutletsResult>? = null

        override suspend fun outlets(): OutletsResult {
            reads++
            return late?.let { withContext(NonCancellable) { it.await() } } ?: answer
        }
    }

    private companion object {
        val NINE: Instant = Instant.parse("2026-12-25T02:00:00Z")
        val TEN: Instant = Instant.parse("2026-12-25T03:00:00Z")
        val REASONS = mapOf(
            Failure.NoAnswer() to StaleReason.NoAnswer,
            Failure.NoConnection to StaleReason.Offline,
        )
        fun loaded(rows: List<OutletAlerts>, readAt: Instant, stale: StaleReason?) =
            StockState.Loaded(StockContent.EveryOutlet(rows), readAt, stale)

        val ROWS = listOf(
            OutletAlerts("a", "Antasari", listOf(StockItem("7", "Susu", "2", "liter", "5", StockBadge.Low))),
        )
        val A = outlet("a", "Antasari")
        val B = outlet("b", "Bintaro")

        fun outlet(id: String, name: String, isActive: Boolean = true) =
            Outlet(id, name, null, null, ZoneId.of("Asia/Jakarta"), LocalTime.of(4, 0), null, isActive)

        fun items(name: String) =
            StockResult.Success(listOf(StockItem(name, name, "2", "liter", "5", StockBadge.Low)))
    }
}
