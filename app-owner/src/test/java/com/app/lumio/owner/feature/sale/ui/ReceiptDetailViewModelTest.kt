package com.app.lumio.owner.feature.sale.ui

import com.app.lumio.owner.feature.sale.domain.ReceiptDetail
import com.app.lumio.owner.feature.sale.domain.ReceiptPage
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.feature.sale.domain.SaleRepository
import com.app.lumio.owner.feature.sale.domain.SaleResult
import com.app.lumio.owner.shared.stale.StaleReason
import java.time.Instant
import java.time.LocalDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Test

class ReceiptDetailViewModelTest {
    private val sales = FakeSales()
    private var now = READ_AT
    private val pauses = mutableListOf<Duration>()
    private val pauseEnds = Channel<Unit>(Channel.UNLIMITED)
    private val viewModel = ReceiptDetailViewModel(sales, { now }, CoroutineScope(Dispatchers.Unconfined)) {
        pauses += it
        pauseEnds.receive()
    }

    private val state get() = viewModel.state.value
    private val content get() = state.content

    @Test
    fun `a receipt loads and then shows with the time it was read`() {
        val answer = sales.hold()

        viewModel.open("a")
        assertEquals(ReceiptDetailState("a", ReceiptDetailContent.Loading), state)
        now = LATER
        answer.complete(success("a"))

        assertEquals(ReceiptDetailState("a", loaded("a", readAt = LATER)), state)
    }

    @Test
    fun `another receipt shows nothing of the last one, and no late answer of it`() {
        viewModel.open("a")
        val late = sales.hold()
        viewModel.open("a")
        val answer = sales.hold()

        viewModel.open("b")
        assertEquals(ReceiptDetailState("b", ReceiptDetailContent.Loading), state)
        late.complete(success("a"))
        assertEquals(ReceiptDetailState("b", ReceiptDetailContent.Loading), state)
        answer.complete(success("b"))
        assertEquals(ReceiptDetailState("b", loaded("b")), state)
    }

    @Test
    fun `a late answer does not replace the receipt that opened since`() {
        for (answer in listOf(success("a"), SaleResult.Success(null), SaleResult.NoAccess, SaleResult.Failed())) {
            val late = sales.hold()
            viewModel.open("a")
            viewModel.open("b")

            late.complete(answer)

            assertEquals("$answer", ReceiptDetailState("b", loaded("b")), state)
        }
    }

    @Test
    fun `the same receipt stays while it is read again, and then shows the new answer`() {
        viewModel.open("a")
        val answer = sales.hold()

        viewModel.open("a")
        assertEquals(loaded("a"), content)
        now = LATER
        val refunded = RECEIPT.copy(receiptNumber = "a", status = ReceiptStatus.Refunded)
        answer.complete(SaleResult.Success(refunded))

        assertEquals(ReceiptDetailContent.Loaded(refunded, LATER, stale = null), content)
    }

    @Test
    fun `a receipt that cannot be read again stays and says why until an answer comes`() {
        val reasons = mapOf(
            SaleResult.NoConnection to StaleReason.Offline,
            SaleResult.Failed() to StaleReason.NoAnswer,
            SaleResult.OutletLost to StaleReason.NoAnswer,
            SaleResult.CursorRefused to StaleReason.NoAnswer,
        )
        viewModel.open("a")

        for ((failure, reason) in reasons) {
            now = LATER
            sales.answer = failure
            viewModel.open("a")
            assertEquals("$failure", loaded("a", stale = reason), content)
        }

        sales.answer = null
        viewModel.open("a")
        assertEquals(loaded("a", readAt = LATER), content)
    }

    @Test
    fun `a receipt that never loaded fails, and a retry loads it`() {
        val failures =
            listOf(SaleResult.NoConnection, SaleResult.Failed(), SaleResult.OutletLost, SaleResult.CursorRefused)
        for (failure in failures) {
            sales.answer = failure
            viewModel.open("$failure")
            assertEquals(ReceiptDetailState("$failure", ReceiptDetailContent.Failed), state)
        }

        sales.answer = null
        val answer = sales.hold()
        viewModel.open("${failures.last()}")
        assertEquals(ReceiptDetailContent.Loading, content)
        answer.complete(success("a"))
        assertEquals(loaded("a"), content)
    }

    @Test
    fun `a receipt that is gone or not allowed any more does not stay on the screen`() {
        val contents = mapOf(
            SaleResult.Success(null) to ReceiptDetailContent.NotThere,
            SaleResult.NoAccess to ReceiptDetailContent.NoAccess,
        )
        for ((answer, expected) in contents) {
            sales.answer = null
            viewModel.open("a")
            assertEquals(loaded("a"), content)

            sales.answer = answer
            viewModel.open("a")

            assertEquals(ReceiptDetailState("a", expected), state)
        }
    }

    @Test
    fun `a second tap on the retry does not read twice`() {
        sales.answer = SaleResult.Failed()
        viewModel.open("a")
        sales.answer = null
        val answer = sales.hold()

        repeat(2) { viewModel.open("a") }
        answer.complete(success("a"))

        assertEquals(listOf("a", "a"), sales.requests)
        assertEquals(loaded("a"), content)
    }

    @Test
    fun `a failed reload tries again with growing pauses until it succeeds`() {
        viewModel.onShown("a", online = true)
        sales.answer = SaleResult.NoConnection
        viewModel.onShown("a", online = true)
        repeat(6) { pauseEnds.trySend(Unit) }
        assertEquals(listOf(2, 4, 8, 16, 32, 60, 60).map { it.seconds }, pauses)
        assertEquals(loaded("a", stale = StaleReason.Offline), content)

        sales.answer = null
        pauseEnds.trySend(Unit)

        assertEquals(loaded("a"), content)
        assertEquals(7, pauses.size)
    }

    @Test
    fun `a failed reload waits for as long as the API asks`() {
        viewModel.onShown("a", online = true)
        sales.answer = SaleResult.Failed(retryAfter = 90.seconds)

        viewModel.onShown("a", online = true)

        assertEquals(listOf(90.seconds), pauses)
    }

    @Test
    fun `nothing is read again in the background, without a connection or without a receipt`() {
        val ends = listOf(
            { viewModel.onHidden("a") },
            { viewModel.onShown("a", online = false) },
            { viewModel.onShown("b", online = true) },
        )
        for ((index, end) in ends.withIndex()) {
            sales.answer = null
            viewModel.onShown("a", online = true)
            sales.answer = SaleResult.Failed()
            viewModel.onShown("a", online = true)
            end()
            val requests = sales.requests.size

            pauseEnds.trySend(Unit)

            assertEquals("case $index", requests, sales.requests.size)
            while (pauseEnds.tryReceive().isSuccess) Unit
        }
    }

    @Test
    fun `the end of the last page does not stop the next one`() {
        viewModel.onShown("a", online = true)
        viewModel.onShown("b", online = true)
        sales.answer = SaleResult.Failed()
        viewModel.onShown("b", online = true)

        viewModel.onHidden("a")
        sales.answer = null
        pauseEnds.trySend(Unit)

        assertEquals(ReceiptDetailState("b", loaded("b")), state)
    }

    @Test
    fun `a first read starts again when the connection returns`() {
        val late = sales.hold()
        viewModel.onShown("a", online = true)
        sales.answer = SaleResult.NoConnection
        viewModel.onShown("a", online = false)
        sales.answer = null

        viewModel.onShown("a", online = true)
        assertEquals(loaded("a"), content)

        late.complete(SaleResult.Failed())
        assertEquals(loaded("a"), content)
    }

    @Test
    fun `a first read goes on in the background`() {
        val answer = sales.hold()
        viewModel.onShown("a", online = true)

        viewModel.onHidden("a")
        answer.complete(success("a"))

        assertEquals(loaded("a"), content)
    }

    private fun loaded(number: String, readAt: Instant = READ_AT, stale: StaleReason? = null) =
        ReceiptDetailContent.Loaded(RECEIPT.copy(receiptNumber = number), readAt, stale)

    /** Answers with a receipt that has the id of its sale as its number. */
    private class FakeSales : SaleRepository {
        val requests = mutableListOf<String>()
        var answer: SaleResult<ReceiptDetail?>? = null
        private var held: CompletableDeferred<SaleResult<ReceiptDetail?>>? = null

        /** The next request gets the result, also after it was cancelled. */
        fun hold() = CompletableDeferred<SaleResult<ReceiptDetail?>>().also { held = it }

        override suspend fun receipt(saleId: String): SaleResult<ReceiptDetail?> {
            requests += saleId
            val gate = held ?: return answer ?: success(saleId)
            held = null
            return withContext(NonCancellable) { gate.await() }
        }

        override suspend fun receipts(
            outletId: String,
            days: ClosedRange<LocalDate>?,
            status: ReceiptStatus?,
            cursor: String?,
        ): SaleResult<ReceiptPage> = error("A receipt reads no list")
    }

    private companion object {
        val READ_AT: Instant = Instant.parse("2026-12-24T06:58:00Z")
        val LATER: Instant = READ_AT.plusSeconds(60)
        val RECEIPT = ReceiptDetail(
            receiptNumber = "",
            orderNumber = "A-052",
            soldAt = Instant.parse("2026-12-24T06:13:00Z"),
            totalAmount = 90_000,
            discountAmount = 0,
            taxAmount = 8_182,
            taxIncluded = true,
            status = ReceiptStatus.Paid,
            flags = emptyList(),
            lines = emptyList(),
            orderDiscounts = emptyList(),
            payments = emptyList(),
            refunds = emptyList(),
        )

        fun success(number: String): SaleResult<ReceiptDetail?> =
            SaleResult.Success(RECEIPT.copy(receiptNumber = number))
    }
}
