package com.app.lumio.owner.feature.account.ui.outlet

import com.app.lumio.owner.FakeConnection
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
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OutletsViewModelTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val outlets = FakeOutlets()
    private val connection = FakeConnection()
    private var time = MORNING
    private val pauses = mutableListOf<Duration>()
    private val pauseEnds = Channel<Unit>(Channel.UNLIMITED)
    private val viewModel = viewModel()

    @After
    fun stop() = scope.cancel()

    @Test
    fun `every outlet that came shows in the order of the API, archived ones apart`() {
        follow()
        assertEquals(OutletsState.Loading, viewModel.state)

        answer(OutletsResult.Loaded(listOf(DEPOK, BINTARO, BOGOR, DENPASAR)))

        val expected = OutletsState.Loaded(listOf(BINTARO, DENPASAR), listOf(DEPOK, BOGOR), MORNING, stale = null)
        assertEquals(expected, viewModel.state)
    }

    @Test
    fun `without outlets a failure shows as one and waits for a tap`() {
        for (failure in listOf(OutletsResult.NoConnection, OutletsResult.Failed())) {
            val fresh = viewModel()
            val shown = scope.launch { fresh.follow() }
            answer(failure)
            assertEquals(OutletsState.Failed, fresh.state)
            assertEquals(emptyList<Duration>(), pauses)
            shown.cancel()
        }
    }

    @Test
    fun `a start without a connection sends nothing and reads by itself once it is back`() {
        connection.online.value = false
        follow()
        assertEquals(OutletsState.Failed, viewModel.state)
        viewModel.retry()
        assertEquals(OutletsState.Failed, viewModel.state)
        assertEquals(0, outlets.requests.size)

        connection.online.value = true
        answer(LOADED)

        assertEquals(shown(MORNING), viewModel.state)
    }

    @Test
    fun `outlets stay with their time while offline and are new again after the next read`() {
        follow()
        answer(LOADED)

        time = NOON
        connection.online.value = false
        assertEquals(1, outlets.requests.size)
        assertEquals(shown(MORNING, StaleReason.Offline), viewModel.state)

        connection.online.value = true
        assertEquals(shown(MORNING, StaleReason.Offline), viewModel.state)
        answer(LOADED)
        assertEquals(shown(NOON), viewModel.state)
    }

    @Test
    fun `each return to a page reads again, and a failure keeps the outlets and says why they are old`() {
        val reasons = mapOf(
            OutletsResult.NoConnection to StaleReason.Offline,
            OutletsResult.Failed() to StaleReason.NoAnswer,
        )
        var page = follow()
        answer(LOADED)
        time = NOON

        for ((failure, reason) in reasons) {
            page.cancel()
            page = follow()
            answer(failure)
            assertEquals(shown(MORNING, reason), viewModel.state)
        }
        assertEquals(3, outlets.requests.size)
    }

    @Test
    fun `a failed read of old outlets is tried again with growing pauses until it succeeds`() {
        follow()
        answer(LOADED)
        connection.online.value = false
        connection.online.value = true

        answer(OutletsResult.Failed(retryAfter = 30.seconds))
        for (failure in listOf(OutletsResult.NoConnection, OutletsResult.Failed())) {
            pauseEnds.trySend(Unit)
            answer(failure)
        }
        assertEquals(listOf(30, 4, 8).map { it.seconds }, pauses)

        time = NOON
        pauseEnds.trySend(Unit)
        answer(LOADED)
        assertEquals(shown(NOON), viewModel.state)
        assertEquals(3, pauses.size)
    }

    @Test
    fun `nothing is tried again offline or while no page is in front`() {
        var page = follow()
        answer(LOADED)
        for (leave in listOf({ page.cancel() }, { connection.online.value = false })) {
            page.cancel()
            page = follow()
            answer(OutletsResult.Failed())
            leave()
            val sent = outlets.requests.size

            pauseEnds.trySend(Unit)

            assertEquals(sent, outlets.requests.size)
            assertTrue("nobody waits", pauseEnds.tryReceive().isSuccess)
        }
    }

    @Test
    fun `without the permission the old outlets go and nothing is tried again`() {
        follow()
        answer(LOADED)
        connection.online.value = false
        connection.online.value = true

        answer(OutletsResult.NoAccess)

        assertEquals(OutletsState.NoAccess, viewModel.state)
        assertEquals(emptyList<Duration>(), pauses)
    }

    @Test
    fun `the late answer of a read that was replaced changes nothing`() {
        outlets.ignoresCancel = true
        val firstPage = follow()
        val older = outlets.requests.single()
        firstPage.cancel()
        follow()
        answer(LOADED)

        older.complete(OutletsResult.NoAccess)

        assertEquals(shown(MORNING), viewModel.state)
    }

    @Test
    fun `a double tap on retry sends one request`() {
        follow()
        answer(OutletsResult.Failed())

        repeat(2) { viewModel.retry() }
        assertEquals(OutletsState.Loading, viewModel.state)
        assertEquals(2, outlets.requests.size)

        answer(LOADED)
        assertEquals(shown(MORNING), viewModel.state)
    }

    private fun viewModel() = OutletsViewModel(outlets, connection, now = { time }) {
        pauses += it
        pauseEnds.receive()
    }

    private fun follow() = scope.launch { viewModel.follow() }

    private fun answer(result: OutletsResult) {
        outlets.requests.last().complete(result)
    }

    private fun shown(readAt: Instant, stale: StaleReason? = null) =
        OutletsState.Loaded(listOf(BINTARO), listOf(DEPOK), readAt, stale)

    private class FakeOutlets : OutletRepository {
        val requests = mutableListOf<CompletableDeferred<OutletsResult>>()

        /** Goes on after a cancel, as the API does while it renews the tokens. */
        var ignoresCancel = false

        override suspend fun outlets(): OutletsResult {
            val request = CompletableDeferred<OutletsResult>().also { requests += it }
            return if (ignoresCancel) withContext(NonCancellable) { request.await() } else request.await()
        }
    }

    private companion object {
        val MORNING: Instant = Instant.parse("2026-12-20T01:00:00Z")
        val NOON: Instant = Instant.parse("2026-12-20T05:00:00Z")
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
        val DENPASAR = BINTARO.copy(id = "denpasar", name = "Denpasar")
        val DEPOK = BINTARO.copy(id = "depok", name = "Depok", isActive = false)
        val BOGOR = BINTARO.copy(id = "bogor", name = "Bogor", isActive = false)
        val LOADED = OutletsResult.Loaded(listOf(BINTARO, DEPOK))
    }
}
