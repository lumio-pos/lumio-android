package com.app.lumio.owner.feature.stock.ui

import com.app.lumio.owner.feature.stock.domain.OutletAlerts
import com.app.lumio.owner.feature.stock.domain.StockBadge
import com.app.lumio.owner.feature.stock.domain.StockItem
import com.app.lumio.owner.feature.stock.domain.StockRepository
import com.app.lumio.owner.feature.stock.domain.StockResult
import com.app.lumio.owner.feature.stock.domain.StockResult.Failure
import com.app.lumio.owner.shared.stale.StaleReason
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StockViewModelTest {
    private val stock = FakeStock()
    private var now = NINE
    private val pauses = mutableListOf<Duration>()
    private val pauseEnds = Channel<Unit>(Channel.UNLIMITED)
    private val viewModel = StockViewModel(stock, { now }, CoroutineScope(Dispatchers.Unconfined)) {
        pauses += it
        pauseEnds.receive()
    }

    @Test
    fun `the first read shows its rows with the time it started`() {
        assertEquals(StockState.Loading, viewModel.state.value)

        viewModel.refresh(online = true)
        assertEquals(StockState.Loading, viewModel.state.value)
        now = TEN
        stock.answer(StockResult.Success(ROWS))

        assertEquals(StockState.Loaded(ROWS, NINE, stale = null), viewModel.state.value)
    }

    @Test
    fun `without rows a failure takes the whole screen`() {
        val states = mapOf(
            Failure.NoConnection to StockState.Failed,
            Failure.NoAnswer() to StockState.Failed,
            Failure.NoAccess to StockState.NoAccess,
        )

        for ((failure, state) in states) {
            viewModel.refresh(online = true)
            assertEquals("$failure: a retry loads", StockState.Loading, viewModel.state.value)
            stock.answer(failure)
            assertEquals("$failure", state, viewModel.state.value)
        }
    }

    @Test
    fun `old rows stay with their time and say why they are old`() {
        val reasons = mapOf(
            Failure.NoConnection to StaleReason.Offline,
            Failure.NoAnswer() to StaleReason.NoAnswer,
        )

        for (rows in listOf(ROWS, emptyList())) {
            for ((failure, reason) in reasons) {
                load(rows)
                now = TEN

                viewModel.refresh(online = true)
                assertEquals(StockState.Loaded(rows, NINE, stale = null), viewModel.state.value)
                stock.answer(failure)

                assertEquals(StockState.Loaded(rows, NINE, reason), viewModel.state.value)
            }
        }
    }

    @Test
    fun `a read that works takes the place of old rows, and their banner stays until then`() {
        load(ROWS)
        viewModel.refresh(online = false)
        now = TEN

        viewModel.refresh(online = true)
        assertEquals(StockState.Loaded(ROWS, NINE, StaleReason.Offline), viewModel.state.value)
        stock.answer(StockResult.Success(emptyList()))

        assertEquals(StockState.Loaded(emptyList(), TEN, stale = null), viewModel.state.value)
    }

    @Test
    fun `rows go away when the role may not see them any more`() {
        load(ROWS)

        viewModel.refresh(online = true)
        stock.answer(Failure.NoAccess)

        assertEquals(StockState.NoAccess, viewModel.state.value)
    }

    @Test
    fun `offline nothing is sent`() {
        viewModel.refresh(online = false)
        assertEquals(StockState.Failed, viewModel.state.value)
        assertEquals(0, stock.reads.size)

        load(ROWS)
        viewModel.refresh(online = false)
        assertEquals(StockState.Loaded(ROWS, NINE, StaleReason.Offline), viewModel.state.value)
        assertEquals(1, stock.reads.size)
    }

    @Test
    fun `a failed reload tries again with growing pauses until it succeeds`() {
        load(ROWS)
        now = TEN
        viewModel.refresh(online = true)
        stock.answer(Failure.NoAnswer(retryAfter = 30.seconds))
        for (failure in listOf(Failure.NoConnection, Failure.NoAnswer())) {
            pauseEnds.trySend(Unit)
            stock.answer(failure)
        }
        assertEquals(listOf(30, 4, 8).map { it.seconds }, pauses)
        assertEquals(StockState.Loaded(ROWS, NINE, StaleReason.NoAnswer), viewModel.state.value)

        pauseEnds.trySend(Unit)
        stock.answer(StockResult.Success(ROWS))

        assertEquals(StockState.Loaded(ROWS, TEN, stale = null), viewModel.state.value)
        assertEquals(3, pauses.size)
    }

    @Test
    fun `nothing is asked again in the background, offline or without rows`() {
        for (leave in listOf({ viewModel.onHidden() }, { viewModel.refresh(online = false) })) {
            load(ROWS)
            viewModel.refresh(online = true)
            stock.answer(Failure.NoAnswer())
            leave()
            assertNothingIsAsked()
        }

        viewModel.refresh(online = true)
        stock.answer(Failure.NoAccess)
        viewModel.refresh(online = true)
        stock.answer(Failure.NoAnswer())
        assertEquals(StockState.Failed, viewModel.state.value)
        assertNothingIsAsked()
    }

    @Test
    fun `a cancelled read that still answers does not write over a newer one`() {
        stock.ignoresCancel = true
        for (late in listOf(StockResult.Success(emptyList<OutletAlerts>()), Failure.NoAccess, Failure.NoAnswer())) {
            viewModel.refresh(online = true)
            val cancelled = stock.reads.last()
            load(ROWS)

            cancelled.complete(late)

            assertEquals("$late", StockState.Loaded(ROWS, NINE, stale = null), viewModel.state.value)
        }
    }

    @Test
    fun `a read that the lost connection cancels does not remove the banner`() {
        load(ROWS)
        stock.ignoresCancel = true

        viewModel.refresh(online = true)
        viewModel.refresh(online = false)
        stock.answer(StockResult.Success(emptyList()))

        assertEquals(StockState.Loaded(ROWS, NINE, StaleReason.Offline), viewModel.state.value)
    }

    private fun load(rows: List<OutletAlerts>) {
        now = NINE
        viewModel.refresh(online = true)
        stock.answer(StockResult.Success(rows))
        assertEquals(StockState.Loaded(rows, NINE, stale = null), viewModel.state.value)
    }

    private fun assertNothingIsAsked() {
        val reads = stock.reads.size
        pauseEnds.trySend(Unit)
        assertEquals(reads, stock.reads.size)
        assertTrue("nobody waits", pauseEnds.tryReceive().isSuccess)
    }

    private class FakeStock : StockRepository {
        val reads = mutableListOf<CompletableDeferred<StockResult<List<OutletAlerts>>>>()

        /** As the API does while it renews the tokens. */
        var ignoresCancel = false

        fun answer(result: StockResult<List<OutletAlerts>>) {
            reads.last().complete(result)
        }

        override suspend fun lowStock(): StockResult<List<OutletAlerts>> {
            val read = CompletableDeferred<StockResult<List<OutletAlerts>>>()
            reads += read
            return if (ignoresCancel) withContext(NonCancellable) { read.await() } else read.await()
        }
    }

    private companion object {
        val NINE: Instant = Instant.parse("2026-12-25T02:00:00Z")
        val TEN: Instant = Instant.parse("2026-12-25T03:00:00Z")
        val ROWS = listOf(
            OutletAlerts("1", "Bintaro", listOf(StockItem("7", "Susu", "2", "liter", "5", StockBadge.Low))),
        )
    }
}
