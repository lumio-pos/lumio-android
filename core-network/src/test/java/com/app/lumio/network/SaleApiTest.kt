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

    private suspend fun list(answer: String, status: HttpStatusCode = HttpStatusCode.OK) =
        signedInApi(MockEngine { respond(answer, status) }).listSales("ca0", sunday, sunday, null, null)

    private fun page(vararg sales: String, meta: String = """{"hasMore":false}""") =
        """{"success":true,"message":"OK.","meta":$meta,"errors":[],"result":[${sales.joinToString()}]}"""

    private val sale =
        """{"id":"a2c","shiftId":"e10","staffId":"c20","soldAt":"2026-12-20T07:28:10.000Z","orderNumber":"A-044",
            "receiptNumber":"A01-000444","discountAmount":0,"taxAmount":4364,"totalAmount":48000,
            "tenders":[{"tenderId":"e02","kind":"edc_qris","name":"QRIS di mesin EDC","amount":48000}],
            "outletId":"ca0","deviceId":"d10","businessDate":"2026-12-20","status":"paid",
            "flags":["totals_mismatch","a_later_flag"]}"""
}
