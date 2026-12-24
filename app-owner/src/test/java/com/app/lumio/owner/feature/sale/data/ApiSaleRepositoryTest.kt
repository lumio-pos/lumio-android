package com.app.lumio.owner.feature.sale.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.Page
import com.app.lumio.network.Refund
import com.app.lumio.network.RefundLine
import com.app.lumio.network.Sale
import com.app.lumio.network.SaleDiscount
import com.app.lumio.network.SaleLine
import com.app.lumio.network.SaleModifier
import com.app.lumio.network.SalePayment
import com.app.lumio.network.SaleRefund
import com.app.lumio.network.SaleSummary
import com.app.lumio.network.SaleTender
import com.app.lumio.owner.feature.sale.domain.Payment
import com.app.lumio.owner.feature.sale.domain.PricedName
import com.app.lumio.owner.feature.sale.domain.Receipt
import com.app.lumio.owner.feature.sale.domain.ReceiptDetail
import com.app.lumio.owner.feature.sale.domain.ReceiptFlag
import com.app.lumio.owner.feature.sale.domain.ReceiptLine
import com.app.lumio.owner.feature.sale.domain.ReceiptPage
import com.app.lumio.owner.feature.sale.domain.ReceiptPayment
import com.app.lumio.owner.feature.sale.domain.ReceiptRefund
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.feature.sale.domain.RefundReason
import com.app.lumio.owner.feature.sale.domain.RefundedLine
import com.app.lumio.owner.feature.sale.domain.SaleResult
import com.app.lumio.owner.rejected
import java.time.Instant
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant as ApiInstant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
        val repository = repository(
            list = { outletId, from, to, status, cursor ->
                requests += listOf(outletId, from, to, status, cursor)
                ApiResult.NoAnswer
            },
        )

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
            rejected("E-100004") to SaleResult.Failed(),
            rejected("E-100004", 30.seconds) to SaleResult.Failed(30.seconds),
            ApiResult.NoAnswer to SaleResult.Failed(),
            ApiResult.Unreadable(520) to SaleResult.Failed(),
            ApiResult.SignedOut to SaleResult.Failed(),
        )

        for ((answer, result) in answers) assertEquals("$answer", result, receipts(answer))
    }

    @Test
    fun `a receipt shows each discount once and every amount as the API sends it`() {
        val member = SaleDiscount("d06", "Member 5%", "order", 2_340)
        val voucher = SaleDiscount("d07", "Voucher Rp 5.000", "order", 3_305)
        val sale = PLAIN_SALE.copy(
            totalAmount = 62_260,
            discountAmount = 13_740,
            taxAmount = 5_660,
            lines = listOf(
                SaleLine(
                    itemName = "Kopi Susu",
                    quantity = 2,
                    lineAmount = 52_000,
                    modifiers = listOf(SaleModifier("Besar", 6_000), SaleModifier("Tanpa susu", -2_000)),
                    discounts = listOf(SaleDiscount("d12", "Promo Kopi 10%", "line", 5_200), member, voucher),
                    refundedQuantity = 1,
                ),
                line("Croissant Mentega", 24_000).copy(
                    discounts = listOf(member.copy(amount = 1_200), voucher.copy(amount = 1_695)),
                ),
            ),
            tenders = listOf(SalePayment("cash", "Cash", 50_000), SalePayment("edc_card", "EDC BCA", 12_260, "616380")),
        )

        val expected = ReceiptDetail(
            receiptNumber = "A-000046",
            orderNumber = "A-021",
            soldAt = Instant.parse("2026-12-24T03:30:00Z"),
            totalAmount = 62_260,
            discountAmount = 13_740,
            taxAmount = 5_660,
            taxIncluded = true,
            status = ReceiptStatus.Paid,
            flags = emptyList(),
            lines = listOf(
                ReceiptLine(
                    quantity = 2,
                    name = "Kopi Susu",
                    amount = 52_000,
                    options = listOf(PricedName("Besar", 6_000), PricedName("Tanpa susu", -2_000)),
                    discounts = listOf(PricedName("Promo Kopi 10%", 5_200)),
                    refundedQuantity = 1,
                ),
                ReceiptLine(1, "Croissant Mentega", 24_000, emptyList(), emptyList(), refundedQuantity = 0),
            ),
            orderDiscounts = listOf("Member 5%", "Voucher Rp 5.000"),
            payments = listOf(
                ReceiptPayment(Payment(isCash = true, "Cash"), 50_000, reference = null),
                ReceiptPayment(Payment(isCash = false, "EDC BCA"), 12_260, reference = "616380"),
            ),
            refunds = emptyList(),
        )
        assertEquals(expected, detail(sale))
        assertEquals("on top of the prices", false, detail(sale.copy(isTaxInclusive = false)).taxIncluded)
    }

    @Test
    fun `amounts that do not add up show as they were sent`() {
        val receipt = detail(
            PLAIN_SALE.copy(
                totalAmount = 57_000,
                discountAmount = -3_000,
                taxAmount = 5_182,
                flags = listOf("totals_mismatch"),
                lines = listOf(line("Americano", 35_000), line("Croissant Mentega", 25_000)),
                tenders = listOf(SalePayment("cash", "Tunai", 50_000)),
            ),
        )

        assertEquals(
            listOf(57_000L, -3_000L, 5_182L, 57_000L),
            listOf(receipt.totalAmount, receipt.discountAmount, receipt.taxAmount, receipt.netAmount),
        )
        assertEquals(listOf(35_000L, 25_000L), receipt.lines.map { it.amount })
        assertEquals(listOf(50_000L), receipt.payments.map { it.amount })
    }

    @Test
    fun `two discounts of the order with one name are both named`() {
        val discounts = listOf("d06", "d07").map { SaleDiscount(it, "Voucher", "order", 1_000) }
        val sale = PLAIN_SALE.copy(lines = List(2) { line("Americano", 18_000).copy(discounts = discounts) })

        assertEquals(listOf("Voucher", "Voucher"), detail(sale).orderDiscounts)
    }

    @Test
    fun `each refund is read in the order of the sale`() {
        val refunds = mapOf(
            "f57" to PLAIN_REFUND,
            "f58" to PLAIN_REFUND.copy(
                createdAt = ApiInstant.parse("2027-01-02T03:15:00Z"),
                reason = "wrong_item",
                staffName = "Budi Santoso",
                kind = "bank_transfer",
                tenderName = "Transfer BCA",
                referenceNumber = "TRF-0042",
                totalAmount = 21_267,
                lines = listOf(RefundLine("Kopi Tubruk", 1, 11_267), RefundLine("Teh Melati", 2, 10_000)),
            ),
        )

        val receipt = detail(PLAIN_SALE.copy(refunds = listOf(SaleRefund("f57"), SaleRefund("f58"))), refunds::getValue)

        val expected = listOf(
            ReceiptRefund(
                madeAt = Instant.parse("2026-12-31T08:00:00Z"),
                reason = RefundReason.CashierError,
                staffName = "Rina Wijaya",
                tender = Payment(isCash = true, "Cash"),
                reference = null,
                totalAmount = 10_633,
                lines = listOf(RefundedLine("Kopi Tubruk", 1, 10_633)),
            ),
            ReceiptRefund(
                madeAt = Instant.parse("2027-01-02T03:15:00Z"),
                reason = RefundReason.WrongItem,
                staffName = "Budi Santoso",
                tender = Payment(isCash = false, "Transfer BCA"),
                reference = "TRF-0042",
                totalAmount = 21_267,
                lines = listOf(RefundedLine("Kopi Tubruk", 1, 11_267), RefundedLine("Teh Melati", 2, 10_000)),
            ),
        )
        assertEquals(expected, receipt.refunds)
    }

    @Test
    fun `the refunds are read side by side`() = runBlocking {
        val lastAnswered = CompletableDeferred<Unit>()
        val repository = repository(
            sale = { ApiResult.Success(PLAIN_SALE.copy(refunds = listOf(SaleRefund("f57"), SaleRefund("f58")))) },
            refund = {
                if (it == "f58") lastAnswered.complete(Unit) else lastAnswered.await()
                ApiResult.Success(PLAIN_REFUND.copy(staffName = it))
            },
        )

        val result = withTimeout(5.seconds) { repository.receipt("a3d") }

        val receipt = (result as SaleResult.Success).value
        assertEquals(listOf("f57", "f58"), receipt?.refunds?.map { it.staffName })
    }

    @Test
    fun `a blank reference counts as none`() {
        val sale = PLAIN_SALE.copy(
            tenders = listOf(SalePayment("edc_card", "EDC BCA", 18_000, referenceNumber = " ")),
            refunds = listOf(SaleRefund("f57")),
        )

        val receipt = detail(sale) { PLAIN_REFUND.copy(referenceNumber = "") }

        assertEquals(listOf(null, null), receipt.payments.map { it.reference } + receipt.refunds.map { it.reference })
    }

    @Test
    fun `the net amount takes off every refund and can be below zero`() {
        fun net(vararg refunds: Long): Long {
            val ids = refunds.indices.map { SaleRefund("$it") }
            return detail(PLAIN_SALE.copy(totalAmount = 57_000, refunds = ids)) {
                PLAIN_REFUND.copy(totalAmount = refunds[it.toInt()])
            }.netAmount
        }

        assertEquals(
            listOf(57_000L, 33_000L, 0L, 25_100L, -5_000L),
            listOf(net(), net(24_000), net(57_000), net(10_633, 21_267), net(62_000)),
        )
    }

    @Test
    fun `values that the app does not know do not break the receipt`() {
        val sale = PLAIN_SALE.copy(
            status = "a_later_status",
            flags = listOf("a_later_flag", "totals_mismatch", "another_flag"),
            lines = listOf(
                line("Americano", 36_000).copy(discounts = listOf(SaleDiscount("d1", "Promo Meja", "table", 3_000))),
            ),
            tenders = listOf(SalePayment("voucher", "Voucher Kopi", 33_000)),
            refunds = listOf(SaleRefund("f57")),
        )

        val receipt = detail(sale) { PLAIN_REFUND.copy(reason = "a_later_reason", kind = "voucher") }

        assertEquals(null, receipt.status)
        assertEquals(listOf(ReceiptFlag.Other, ReceiptFlag.TotalsMismatch), receipt.flags)
        assertEquals(listOf(PricedName("Promo Meja", 3_000)), receipt.lines.single().discounts)
        assertEquals(emptyList<String>(), receipt.orderDiscounts)
        assertEquals(Payment(isCash = false, "Voucher Kopi"), receipt.payments.single().tender)
        assertEquals(RefundReason.Other to false, receipt.refunds.single().let { it.reason to it.tender.isCash })
    }

    @Test
    fun `every flag and reason of the contract has its own meaning`() {
        val flags = mapOf(
            "clock_out_of_range" to ReceiptFlag.ClockOutOfRange,
            "receipt_number_reused" to ReceiptFlag.NumberReused,
            "staff_lacked_permission" to ReceiptFlag.LackedPermission,
            "totals_mismatch" to ReceiptFlag.TotalsMismatch,
            "unknown_reference" to ReceiptFlag.UnknownReference,
        )
        val reasons = mapOf(
            "customer_returned" to RefundReason.CustomerReturned,
            "wrong_item" to RefundReason.WrongItem,
            "quality_issue" to RefundReason.QualityIssue,
            "cashier_error" to RefundReason.CashierError,
            "other" to RefundReason.Other,
        )

        assertEquals(flags.values.toList(), detail(PLAIN_SALE.copy(flags = flags.keys.toList())).flags)
        val refunded = PLAIN_SALE.copy(refunds = reasons.keys.map(::SaleRefund))
        assertEquals(
            reasons.values.toList(),
            detail(refunded) { PLAIN_REFUND.copy(reason = it) }.refunds.map { it.reason },
        )
    }

    @Test
    fun `a sale that the API does not find is no failure`() {
        assertEquals(SaleResult.Success(null), receipt(rejected("E-400001")))
    }

    @Test
    fun `a receipt fails as a whole when its sale or one refund cannot be read`() {
        val refunded = ApiResult.Success(PLAIN_SALE.copy(refunds = listOf(SaleRefund("f57"), SaleRefund("f58"))))
        val answers = mapOf(
            rejected("E-110011") to SaleResult.NoAccess,
            rejected("E-400002") to SaleResult.Failed(),
            ApiResult.NoConnection to SaleResult.NoConnection,
            ApiResult.NoAnswer to SaleResult.Failed(),
            ApiResult.Unreadable(502) to SaleResult.Failed(),
            ApiResult.SignedOut to SaleResult.Failed(),
        )

        for ((answer, result) in answers) {
            assertEquals("sale: $answer", result, receipt(answer))
            val second = receipt(refunded) { if (it == "f58") answer else ApiResult.Success(PLAIN_REFUND) }
            assertEquals("refund: $answer", result, second)
        }
        assertEquals("a refund that is gone", SaleResult.Failed(), receipt(refunded) { rejected("E-400001") })
    }

    private fun detail(sale: Sale, refund: (String) -> Refund = { error("No refund is read") }) =
        (receipt(ApiResult.Success(sale)) { ApiResult.Success(refund(it)) } as SaleResult.Success).value!!

    private fun receipt(sale: ApiResult<Sale>, refund: (String) -> ApiResult<Refund> = { error("No refund is read") }) =
        runBlocking {
            repository(
                sale = {
                    assertEquals("a3d", it)
                    sale
                },
                refund = { refund(it) },
            ).receipt("a3d")
        }

    private fun line(name: String, amount: Long) = SaleLine(name, 1, amount, emptyList(), emptyList(), 0)

    private fun mapped(sales: List<SaleSummary>) =
        (receipts(ApiResult.Success(Page(sales, null))) as SaleResult.Success).value.receipts

    private fun receipts(answer: ApiResult<Page<SaleSummary>>) = runBlocking {
        repository(list = { _, _, _, _, _ -> answer }).receipts("ca0", sunday..sunday, null, null)
    }

    private fun repository(
        list: suspend (String, LocalDate?, LocalDate?, String?, String?) -> ApiResult<Page<SaleSummary>> =
            { _, _, _, _, _ -> error("No list is read") },
        sale: suspend (String) -> ApiResult<Sale> = { error("No sale is read") },
        refund: suspend (String) -> ApiResult<Refund> = { error("No refund is read") },
    ) = ApiSaleRepository(list, sale, refund)

    private companion object {
        val PLAIN_SALE = Sale(
            receiptNumber = "A-000046",
            orderNumber = "A-021",
            soldAt = ApiInstant.parse("2026-12-24T03:30:00Z"),
            totalAmount = 18_000,
            discountAmount = 0,
            taxAmount = 1_636,
            isTaxInclusive = true,
            status = "paid",
            flags = emptyList(),
            lines = emptyList(),
            tenders = emptyList(),
            refunds = emptyList(),
        )
        val PLAIN_REFUND = Refund(
            createdAt = ApiInstant.parse("2026-12-31T08:00:00Z"),
            reason = "cashier_error",
            staffName = "Rina Wijaya",
            kind = "cash",
            tenderName = "Cash",
            referenceNumber = null,
            totalAmount = 10_633,
            lines = listOf(RefundLine("Kopi Tubruk", 1, 10_633)),
        )
    }
}
