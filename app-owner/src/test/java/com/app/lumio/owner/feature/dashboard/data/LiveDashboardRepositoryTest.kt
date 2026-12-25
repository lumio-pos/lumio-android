package com.app.lumio.owner.feature.dashboard.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.OwnerDashboard
import com.app.lumio.network.OwnerDashboardOutlet
import com.app.lumio.network.SalesTotals
import com.app.lumio.owner.feature.dashboard.domain.LiveStatus
import com.app.lumio.owner.feature.dashboard.domain.OutletSales
import com.app.lumio.owner.feature.dashboard.domain.Sales
import com.app.lumio.owner.feature.dashboard.domain.TodaySales
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import com.app.lumio.owner.rejected
import java.time.Instant
import java.time.LocalDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant as ApiInstant
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

/** Most tests end with a sign-out, because that ends the flow. */
class LiveDashboardRepositoryTest {
    private val waits = mutableListOf<Duration>()
    private var reads = 0
    private var connections = 0

    @Test
    fun `the figures follow each sale, without the refunds`() {
        val states = states({ show ->
            show(dashboard(total = 100_000, refund = 0))
            show(dashboard(total = 100_000, refund = 130_000))
            ApiResult.SignedOut
        })

        assertEquals(
            listOf(
                TodayState(null, LiveStatus.Connecting),
                TodayState(sales(net = 100_000, refund = 0), LiveStatus.Live),
                TodayState(sales(net = -30_000, refund = 130_000), LiveStatus.Live),
                TodayState(null, LiveStatus.Failed),
            ),
            states,
        )
    }

    @Test
    fun `a stream that ends after its figures stays live and connects again after a second`() {
        val states = states(live(1_000), live(2_000), { ApiResult.SignedOut })

        assertEquals(
            listOf(LiveStatus.Connecting, LiveStatus.Live, LiveStatus.Live, LiveStatus.Failed),
            states.map { it.status },
        )
        assertEquals(listOf(1.seconds, 1.seconds), waits)
    }

    @Test
    fun `a failure keeps the figures and says what is wrong`() {
        val failures = mapOf(
            ApiResult.NoAnswer to LiveStatus.Failed,
            ApiResult.Unreadable(502) to LiveStatus.Failed,
            rejected("E-100004") to LiveStatus.Failed,
            // Open and ended without any figures: the API could not read its database.
            ApiResult.Success(Unit) to LiveStatus.Failed,
        )

        for ((failure, status) in failures) {
            val states = states(live(1_000), { failure }, { ApiResult.SignedOut })
            assertEquals("$failure", TodayState(sales(net = 1_000), status), states[2])
        }
        assertEquals(0, reads)
    }

    @Test
    fun `after a return only the second request in a row without a connection says offline`() {
        val states = statesAfterReturn(noConnection, noConnection, { ApiResult.SignedOut })

        assertEquals(
            listOf(
                TodayState(sales(net = 1_000), LiveStatus.Connecting),
                TodayState(sales(net = 1_000), LiveStatus.Offline),
                TodayState(null, LiveStatus.Failed),
            ),
            states,
        )
        assertEquals(listOf(1.seconds, 2.seconds), waits)
    }

    @Test
    fun `one request without a connection is quiet after a return, but not during a longer failure`() {
        val states = statesAfterReturn(noConnection, live(2_000), noAnswer, noConnection, { ApiResult.SignedOut })

        assertEquals(
            listOf(
                LiveStatus.Connecting,
                LiveStatus.Live,
                LiveStatus.Failed,
                LiveStatus.Offline,
                LiveStatus.Failed,
            ),
            states.map { it.status },
        )
    }

    @Test
    fun `without figures the first request without a connection says offline`() {
        val states = states(noConnection, { ApiResult.SignedOut })

        assertEquals(listOf(LiveStatus.Connecting, LiveStatus.Offline, LiveStatus.Failed), states.map { it.status })
    }

    @Test
    fun `a stream that breaks after its figures is not live and tries again after a second`() {
        for (failure in listOf(ApiResult.NoAnswer, ApiResult.Unreadable(200))) {
            waits.clear()
            val states = states(noAnswer, noAnswer, { show ->
                show(dashboard(1_000))
                failure
            }, { ApiResult.SignedOut })

            assertEquals(TodayState(sales(net = 1_000), LiveStatus.Failed), states[3])
            assertEquals(listOf(1.seconds, 2.seconds, 1.seconds), waits)
        }
    }

    @Test
    fun `each failure waits longer, up to 30 seconds, until figures come again`() {
        states(*Array(7) { noAnswer }, live(1_000), noAnswer, { ApiResult.SignedOut })

        assertEquals(listOf(1, 2, 4, 8, 16, 30, 30, 1, 2).map { it.seconds }, waits)
    }

    @Test
    fun `when all streams are taken it reads once per wait and says that it is not live`() {
        val full: Connection = { rejected("E-600004", retryAfter = 30.seconds) }

        val states = states(full, full, { ApiResult.SignedOut })

        assertEquals(TodayState(sales(net = 5_000), LiveStatus.Failed), states[1])
        assertEquals(2, reads)
        assertEquals(listOf(30.seconds, 30.seconds), waits)
    }

    @Test
    fun `a sign-out or a missing permission drops the figures and ends it, whatever the network does`() = runBlocking {
        val stops = mapOf(ApiResult.SignedOut to LiveStatus.Failed, rejected("E-110011") to LiveStatus.NotAllowed)

        for ((answer, status) in stops) {
            connections = 0
            val online = MutableStateFlow(true)
            val states = mutableListOf<TodayState>()
            val repository = repository(online, live(1_000), { answer })
            val collector = launch { repository.today.toList(states) }

            withTimeout(60.seconds) { collector.join() }
            for (isOnline in listOf(false, true)) {
                online.value = isOnline
                yield()
            }

            assertEquals(TodayState(null, status), states.last())
            assertEquals(2, connections)
        }
        assertEquals(0, reads)
    }

    @Test
    fun `a pause that the API asks for has limits`() {
        val tooShort: Connection = { rejected("E-100004", retryAfter = 0.seconds) }
        val tooLong: Connection = { rejected("E-100004", retryAfter = 1.hours) }

        states(tooShort, tooShort, tooLong, { ApiResult.SignedOut })

        assertEquals(listOf(1.seconds, 2.seconds, 5.minutes), waits)
    }

    @Test
    fun `a refused read stops it like a refused stream`() = runBlocking {
        val stops = mapOf(ApiResult.SignedOut to LiveStatus.Failed, rejected("E-110011") to LiveStatus.NotAllowed)

        for ((answer, status) in stops) {
            connections = 0
            val repository = repository(
                MutableStateFlow(true),
                live(1_000),
                { rejected("E-600004", retryAfter = 30.seconds) },
                read = { answer },
            )

            val states = withTimeout(60.seconds) { repository.today.toList() }

            assertEquals(TodayState(null, status), states.last())
            assertEquals(2, connections)
        }
    }

    @Test
    fun `offline shows at once while a request runs`() = runBlocking {
        val online = MutableStateFlow(true)
        val repository = repository(online, live(1_000), { awaitCancellation() })
        val states = Channel<TodayState>()
        val collector = launch { repository.today.collect { states.send(it) } }

        withTimeout(60.seconds) {
            assertEquals(LiveStatus.Connecting, states.receive().status)
            assertEquals(LiveStatus.Live, states.receive().status)
            while (connections < 2) yield()
            online.value = false
            assertEquals(LiveStatus.Offline, states.receive().status)
        }
        collector.cancel()
    }

    @Test
    fun `nothing runs offline, and a network that returns does not wait`() = runBlocking {
        val online = MutableStateFlow(true)
        val repository = repository(online, noAnswer, liveUntilClosed(1_000), wait = { awaitCancellation() })
        val states = Channel<TodayState>()
        val collector = launch { repository.today.collect { states.send(it) } }

        withTimeout(60.seconds) {
            assertEquals(LiveStatus.Connecting, states.receive().status)
            assertEquals(LiveStatus.Failed, states.receive().status)
            online.value = false
            assertEquals(LiveStatus.Offline, states.receive().status)
            assertEquals(1, connections)
            online.value = true
            assertEquals(TodayState(sales(net = 1_000), LiveStatus.Live), states.receive())
        }
        collector.cancel()
    }

    @Test
    fun `collecting again starts with the last figures, but not after a sign-out`() = runBlocking {
        val signedOut: Connection = { ApiResult.SignedOut }
        val repository = repository(MutableStateFlow(true), liveUntilClosed(1_000), signedOut, signedOut)

        withTimeout(60.seconds) {
            repository.today.take(2).toList()

            assertEquals(TodayState(sales(net = 1_000), LiveStatus.Connecting), repository.today.toList().first())
            assertEquals(TodayState(null, LiveStatus.Connecting), repository.today.toList().first())
        }
    }

    private fun states(vararg script: Connection) = runBlocking {
        withTimeout(60.seconds) { repository(MutableStateFlow(true), *script).today.toList() }
    }

    /** The states of the second collector. The first one saw live figures and left. */
    private fun statesAfterReturn(vararg script: Connection) = runBlocking {
        val repository = repository(MutableStateFlow(true), liveUntilClosed(1_000), *script)
        withTimeout(60.seconds) {
            repository.today.take(2).toList()
            repository.today.toList()
        }
    }

    private fun repository(
        online: Flow<Boolean>,
        vararg script: Connection,
        read: suspend () -> ApiResult<OwnerDashboard> = { ApiResult.Success(dashboard(5_000)) },
        wait: suspend (Duration) -> Unit = {
            waits += it
            // Ends when it is cancelled, as delay does.
            yield()
        },
    ): LiveDashboardRepository {
        val next = script.iterator()
        return LiveDashboardRepository(
            stream = { show ->
                connections++
                next.next()(show)
            },
            read = {
                reads++
                read()
            },
            online = online,
            wait = wait,
        )
    }

    private val noConnection: Connection = { ApiResult.NoConnection }

    private val noAnswer: Connection = { ApiResult.NoAnswer }

    private fun live(total: Long): Connection = { show ->
        show(dashboard(total))
        ApiResult.Success(Unit)
    }

    private fun liveUntilClosed(total: Long): Connection = { show ->
        show(dashboard(total))
        awaitCancellation()
    }

    private fun dashboard(total: Long, refund: Long = 0): OwnerDashboard {
        val totals = SalesTotals(salesCount = 3, totalAmount = total, refundAmount = refund)
        return OwnerDashboard(
            outlets = listOf(OwnerDashboardOutlet("1", "Bintaro", LocalDate.of(2026, 12, 24), totals)),
            allOutlets = totals,
            generatedAt = ApiInstant.parse("2026-12-24T06:58:00Z"),
        )
    }

    private fun sales(net: Long, refund: Long = 0): TodaySales {
        val sales = Sales(count = 3, netAmount = net, refundAmount = refund)
        return TodaySales(
            outlets = listOf(OutletSales("1", "Bintaro", LocalDate.of(2026, 12, 24), sales)),
            allOutlets = sales,
            generatedAt = Instant.parse("2026-12-24T06:58:00Z"),
        )
    }
}

private typealias Connection = suspend (suspend (OwnerDashboard) -> Unit) -> ApiResult<Unit>
