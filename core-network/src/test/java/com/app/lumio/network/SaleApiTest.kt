package com.app.lumio.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import java.time.LocalDate
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SaleApiTest {
    private val sunday = LocalDate.of(2026, 12, 20)

    @Test
    fun `a page is read with the access token and every filter`() = runBlocking {
        val engine = MockEngine { respond(page(sale, meta = """{"hasMore":true,"nextCursor":"1797665200~a2c"}""")) }

        val result = signedInApi(engine).listSales("ca0", sunday.minusDays(6), sunday, "paid", "1797685800~a0c")

        val expected = SaleSummary(
            id = "a2c",
            receiptNumber = "A01-000444",
            orderNumber = "A-044",
            soldAt = Instant.parse("2026-12-20T07:28:10Z"),
            businessDate = sunday,
            totalAmount = 48_000,
            tenders = listOf(SaleTender("edc_qris", "QRIS di mesin EDC")),
            status = "paid",
            flags = listOf("totals_mismatch", "a_later_flag"),
        )
        val page = (result as ApiResult.Success).value
        assertEquals(listOf(expected) to "1797665200~a2c", page.rows to page.nextCursor)
        val request = engine.requestHistory.single()
        assertEquals("Bearer access-1", request.headers[HttpHeaders.Authorization])
        assertEquals("/sales", request.url.encodedPath)
        assertEquals(
            mapOf(
                "outletId" to listOf("ca0"),
                "businessDateFrom" to listOf("2026-12-14"),
                "businessDateTo" to listOf("2026-12-20"),
                "status" to listOf("paid"),
                "cursor" to listOf("1797685800~a0c"),
            ),
            request.url.parameters.entries().associate { it.key to it.value },
        )
    }

    @Test
    fun `filters that are not set stay out of the request`() = runBlocking {
        val engine = MockEngine { respond(page()) }

        signedInApi(engine).listSales("ca2", from = null, to = null, status = null, cursor = null)

        assertEquals("https://api.lumiopos.com/sales?outletId=ca2", engine.requestHistory.single().url.toString())
    }

    @Test
    fun `the last page has no cursor`() = runBlocking {
        val page = (list(page(sale)) as ApiResult.Success).value

        assertEquals(listOf("a2c") to null, page.rows.map { it.id } to page.nextCursor)
    }

    @Test
    fun `a date that cannot be read makes the answer unreadable`() = runBlocking {
        val answer = page(sale.replace("\"2026-12-20\"", "\"20/12/2026\""))

        assertEquals(ApiResult.Unreadable(200), list(answer))
    }

    @Test
    fun `a refusal keeps its code`() = runBlocking {
        val answer = """{"result":null,"meta":{},"errors":[{"code":"E-180002","field":"_root","message":"x"}]}"""

        assertEquals(
            ApiResult.Rejected(listOf(ApiError("E-180002", "_root"))),
            list(answer, HttpStatusCode.Forbidden),
        )
    }

    @Test
    fun `a sale is read with its options, discounts, payments and refunds`() = runBlocking {
        val engine = MockEngine { respond(one(saleInFull)) }

        val result = signedInApi(engine).getSale("a3d")

        val expected = Sale(
            receiptNumber = "A-000136",
            orderNumber = "A-052",
            soldAt = Instant.parse("2026-12-24T11:13:00Z"),
            totalAmount = 90_000,
            discountAmount = 5_600,
            taxAmount = 8_182,
            isTaxInclusive = true,
            status = "partially_refunded",
            flags = listOf("totals_mismatch"),
            lines = listOf(
                SaleLine(
                    itemName = "Kopi Susu",
                    quantity = 2,
                    lineAmount = 52_000,
                    modifiers = listOf(SaleModifier("Besar", 6_000), SaleModifier("Tanpa susu", -2_000)),
                    discounts = listOf(
                        SaleDiscount("d12", "Promo Kopi", "line", 5_200),
                        SaleDiscount("d06", "Member 5%", "order", 400),
                    ),
                    refundedQuantity = 1,
                ),
            ),
            tenders = listOf(
                SalePayment("cash", "Tunai", 50_000, referenceNumber = null),
                SalePayment("edc_card", "EDC BCA", 40_000, referenceNumber = "616375"),
            ),
            refunds = listOf(SaleRefund("f57"), SaleRefund("f58")),
        )
        assertEquals(ApiResult.Success(expected), result)
        val request = engine.requestHistory.single()
        assertEquals("https://api.lumiopos.com/sales/a3d", request.url.toString())
        assertEquals("Bearer access-1", request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun `a payment may come without the field for its reference`() = runBlocking {
        val answer = one(saleInFull.replace(""","referenceNumber":null""", ""))

        val sale = (signedInApi(MockEngine { respond(answer) }).getSale("a3d") as ApiResult.Success).value

        assertEquals(listOf(null, "616375"), sale.tenders.map { it.referenceNumber })
    }

    @Test
    fun `a refund is read with its items`() = runBlocking {
        val engine = MockEngine { respond(one(refund)) }

        val expected = Refund(
            createdAt = Instant.parse("2026-12-24T13:00:00Z"),
            reason = "quality_issue",
            staffName = "Rina Wijaya",
            kind = "bank_transfer",
            tenderName = "Transfer BCA",
            referenceNumber = "TRF-0042",
            totalAmount = 24_000,
            lines = listOf(RefundLine("Croissant Mentega", 1, 24_000)),
        )
        assertEquals(ApiResult.Success(expected), signedInApi(engine).getRefund("f57"))
        assertEquals("https://api.lumiopos.com/refunds/f57", engine.requestHistory.single().url.toString())
    }

    private suspend fun list(answer: String, status: HttpStatusCode = HttpStatusCode.OK) =
        signedInApi(MockEngine { respond(answer, status) }).listSales("ca0", sunday, sunday, null, null)

    private fun page(vararg sales: String, meta: String = """{"hasMore":false}""") =
        """{"success":true,"message":"OK.","meta":$meta,"errors":[],"result":[${sales.joinToString()}]}"""

    private fun one(result: String) = """{"success":true,"message":"OK.","meta":{},"errors":[],"result":$result}"""

    private val saleInFull =
        """{"id":"a3d","shiftId":"e10","staffId":"c20","soldAt":"2026-12-24T11:13:00.000Z","orderNumber":"A-052",
            "receiptNumber":"A-000136","orderNote":null,"lines":[{"id":"b01","position":1,"itemId":"f01",
            "itemName":"Kopi Susu","barcode":null,"recipeVersionId":null,"quantity":2,"listUnitPrice":22000,
            "modifiers":[{"modifierId":"f31","modifierGroupId":"f41","name":"Besar","priceDelta":6000,
            "ingredientDeltas":[]},{"modifierId":"f32","modifierGroupId":"f42","name":"Tanpa susu",
            "priceDelta":-2000,"ingredientDeltas":[]}],"note":null,"taxRatePercent":"10","lineAmount":52000,
            "discounts":[{"applicationId":"d12","discountId":"d13","name":"Promo Kopi","kind":"percent",
            "scope":"line","origin":"preset","percent":"10","amount":5200,"reason":null},
            {"applicationId":"d06","name":"Member 5%","kind":"percent","scope":"order","origin":"preset",
            "amount":400}],"netAmount":46400,"totalAmount":46401,"costAmount":null,"refundedQuantity":1,
            "refundedAmount":23200,"isPassThrough":false}],"isTaxInclusive":true,"taxes":[{"taxType":"pbjt",
            "ratePercent":"10","baseAmount":81818,"amount":8183}],"itemsAmount":95600,"discountAmount":5600,
            "taxAmount":8182,"totalAmount":90000,"tenders":[{"id":"d01","tenderId":"e01","kind":"cash",
            "name":"Tunai","amount":50000,"tenderedAmount":100000,"referenceNumber":null},{"id":"d02",
            "tenderId":"e02","kind":"edc_card","name":"EDC BCA","amount":40000,"tenderedAmount":null,
            "referenceNumber":"616375"}],"changeAmount":50000,"outletId":"ca0","deviceId":"d10",
            "businessDate":"2026-12-24","receivedAt":"2026-12-24T11:13:02.000Z","status":"partially_refunded",
            "flags":["totals_mismatch"],"refunds":[{"id":"f57","saleId":"a3d","reason":"other"},
            {"id":"f58","saleId":"a3d","reason":"other"}]}"""

    private val refund =
        """{"id":"f57","saleId":"a3d","outletId":"ca0","businessDate":"2026-12-24",
            "createdAt":"2026-12-24T13:00:00.000Z","reason":"quality_issue","kind":"bank_transfer",
            "totalAmount":24000,"taxAmount":2182,"staffId":"c20","shiftId":null,"deviceId":null,
            "staffName":"Rina Wijaya","note":"Gosong","tenderId":"e05","tenderName":"Transfer BCA",
            "referenceNumber":"TRF-0042","flags":[],"lines":[{"saleLineId":"b01","itemName":"Croissant Mentega",
            "quantity":1,"amount":24000,"stockAction":"waste","costAmount":null}]}"""

    private val sale =
        """{"id":"a2c","shiftId":"e10","staffId":"c20","soldAt":"2026-12-20T07:28:10.000Z","orderNumber":"A-044",
            "receiptNumber":"A01-000444","discountAmount":0,"taxAmount":4364,"totalAmount":48000,
            "tenders":[{"tenderId":"e02","kind":"edc_qris","name":"QRIS di mesin EDC","amount":48000}],
            "outletId":"ca0","deviceId":"d10","businessDate":"2026-12-20","status":"paid",
            "flags":["totals_mismatch","a_later_flag"]}"""
}
