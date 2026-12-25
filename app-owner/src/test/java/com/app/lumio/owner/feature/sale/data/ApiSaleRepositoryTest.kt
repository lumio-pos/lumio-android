package com.app.lumio.owner.feature.sale.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.Page
import com.app.lumio.network.SaleSummary
import com.app.lumio.network.SaleTender
import com.app.lumio.owner.feature.sale.domain.Payment
import com.app.lumio.owner.feature.sale.domain.Receipt
import com.app.lumio.owner.feature.sale.domain.ReceiptPage
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.feature.sale.domain.SaleResult
import com.app.lumio.owner.rejected
import java.time.Instant
import java.time.LocalDate
import kotlin.time.Instant as ApiInstant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ApiSaleRepositoryTest {
    private val sunday = LocalDate.of(2026, 12, 20)
    private val sale = SaleSummary(
        id = "a2c",
        receiptNumber = "A01-000444",
        orderNumber = "A-044",
        soldAt = ApiInstant.parse("2026-12-20T07:28:10Z"),
        businessDate = sunday,
        totalAmount = 48_000,
        tenders = listOf(SaleTender("cash", "Cash"), SaleTender("voucher", "Voucher")),
        status = "paid",
        flags = emptyList(),
    )

    @Test
    fun `a receipt keeps the facts of its sale and the page its cursor`() {
        val receipt = Receipt(
            id = "a2c",
            receiptNumber = "A01-000444",
            businessDate = sunday,
            soldAt = Instant.parse("2026-12-20T07:28:10Z"),
            orderNumber = "A-044",
            totalAmount = 48_000,
            payments = listOf(Payment(isCash = true, "Cash"), Payment(isCash = false, "Voucher")),
            status = ReceiptStatus.Paid,
            flagged = false,
        )

        assertEquals(
            SaleResult.Success(ReceiptPage(listOf(receipt), "1797665200~a2c")),
            receipts(ApiResult.Success(Page(listOf(sale), "1797665200~a2c"))),
        )
    }

    @Test
    fun `any flag marks the receipt, a new one too`() {
        val flags = listOf(
            listOf("totals_mismatch"),
            listOf("clock_out_of_range", "totals_mismatch"),
            listOf("a_later_flag"),
            emptyList(),
        )

        assertEquals(listOf(true, true, true, false), mapped(flags.map { sale.copy(flags = it) }).map { it.flagged })
    }

    @Test
    fun `a status that the app does not know does not break the list`() {
        val statuses = listOf("paid", "partially_refunded", "refunded", "a_later_status")

        assertEquals(
            listOf(ReceiptStatus.Paid, ReceiptStatus.PartiallyRefunded, ReceiptStatus.Refunded, null),
            mapped(statuses.map { sale.copy(status = it) }).map { it.status },
        )
    }

    @Test
    fun `the filters and the cursor go to the API as it names them`() {
        val requests = mutableListOf<List<Any?>>()
        val repository = ApiSaleRepository { outletId, from, to, status, cursor ->
            requests += listOf(outletId, from, to, status, cursor)
            ApiResult.NoAnswer
        }

        runBlocking {
            repository.receipts("ca0", sunday.minusDays(6)..sunday, ReceiptStatus.PartiallyRefunded, "1797685800~a0c")
            repository.receipts("ca0", sunday..sunday, ReceiptStatus.Refunded, null)
            repository.receipts("ca2", null, ReceiptStatus.Paid, null)
            repository.receipts("ca2", null, null, null)
        }

        assertEquals(
            listOf(
                listOf("ca0", sunday.minusDays(6), sunday, "partially_refunded", "1797685800~a0c"),
                listOf("ca0", sunday, sunday, "refunded", null),
                listOf("ca2", null, null, "paid", null),
                listOf("ca2", null, null, null, null),
            ),
            requests,
        )
    }

    @Test
    fun `every failure has a meaning for the user`() {
        val answers = mapOf(
            rejected("E-110011") to SaleResult.NoAccess,
            rejected("E-180002") to SaleResult.OutletLost,
            rejected("E-100011") to SaleResult.CursorRefused,
            ApiResult.NoConnection to SaleResult.NoConnection,
            rejected("E-100004") to SaleResult.Failed,
            ApiResult.NoAnswer to SaleResult.Failed,
            ApiResult.Unreadable(520) to SaleResult.Failed,
            ApiResult.SignedOut to SaleResult.Failed,
        )

        for ((answer, result) in answers) assertEquals("$answer", result, receipts(answer))
    }

    private fun mapped(sales: List<SaleSummary>) =
        (receipts(ApiResult.Success(Page(sales, null))) as SaleResult.Success).value.receipts

    private fun receipts(answer: ApiResult<Page<SaleSummary>>) = runBlocking {
        ApiSaleRepository { _, _, _, _, _ -> answer }.receipts("ca0", sunday..sunday, null, null)
    }
}
