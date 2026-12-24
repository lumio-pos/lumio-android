package com.app.lumio.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class StockApiTest {
    @Test
    fun `an alert has all its facts, and may have no threshold`() = runBlocking {
        val negative = """{"outletId":"o1","itemId":"i2","itemName":"Daun Mint","onHand":"-3",
            "lowStockThreshold":null,"isLow":false,"isNegative":true}"""
        val engine = MockEngine { respond(page(listOf(alert("o1", "i1"), negative), total = 2)) }

        val expected = listOf(
            StockAlert("o1", "i1", "Item i1", "2.35", "5", isLow = true, isNegative = false),
            StockAlert("o1", "i2", "Daun Mint", "-3", null, isLow = false, isNegative = true),
        )
        assertEquals(ApiResult.Success(expected), signedInApi(engine).listStockAlerts())
        assertEquals(
            "https://api.lumiopos.com/stock-alerts?page=1&pageSize=200",
            engine.requestHistory.single().url.toString(),
        )
    }

    @Test
    fun `an item that is low in two outlets shows twice, and a row that moves to the next page once`() = runBlocking {
        val first = (1..199).map { alert("o1", "i$it") } + alert("o1", "same")
        val engine = twoPages(first, listOf(alert("o1", "same"), alert("o2", "same")))

        val alerts = (signedInApi(engine).listStockAlerts() as ApiResult.Success).value

        assertEquals(201, alerts.size)
        assertEquals(listOf("o1", "o2"), alerts.filter { it.itemId == "same" }.map { it.outletId })
    }

    @Test
    fun `the levels of an outlet are read in the asked status, page by page`() = runBlocking {
        val engine = twoPages((1..200).map { level("i$it") }, listOf(level("i200"), level("i201")))

        val levels = (signedInApi(engine).listStockLevels("o1", "all") as ApiResult.Success).value

        assertEquals((1..201).map { "i$it" }, levels.map { it.itemId })
        assertEquals(
            StockLevel("i201", "Item i201", "kg", "2.35", "5", isLow = true, isNegative = false),
            levels.last(),
        )
        assertEquals(
            listOf(1, 2).map { "https://api.lumiopos.com/outlets/o1/stock-levels?status=all&page=$it&pageSize=200" },
            engine.requestHistory.map { it.url.toString() },
        )
    }

    @Test
    fun `a page that fails leaves no half list`() = runBlocking {
        val alerts = twoPages((1..200).map { alert("o1", "i$it") }, second = null)
        val levels = twoPages((1..200).map(Int::toString).map(::level), second = null)

        assertEquals(ApiResult.Unreadable(502), signedInApi(alerts).listStockAlerts())
        assertEquals(ApiResult.Unreadable(502), signedInApi(levels).listStockLevels("o1", "all"))
    }

    /** The second page fails when it is null. */
    private fun twoPages(first: List<String>, second: List<String>?) = MockEngine { request ->
        when {
            request.url.parameters["page"] == "1" -> respond(page(first, total = 202))
            second != null -> respond(page(second, total = 202))
            else -> respond("<html></html>", HttpStatusCode.BadGateway)
        }
    }

    private fun page(rows: List<String>, total: Int) =
        """{"result":[${rows.joinToString()}],"meta":{"page":1,"pageSize":200,"total":$total}}"""

    private fun alert(outletId: String, itemId: String) =
        """{"outletId":"$outletId","itemId":"$itemId","itemName":"Item $itemId","onHand":"2.35",
            "lowStockThreshold":"5","isLow":true,"isNegative":false}"""

    private fun level(itemId: String) =
        """{"outletId":"o1","itemId":"$itemId","itemName":"Item $itemId","unit":"kg","onHand":"2.35",
            "averageCostAmount":null,"lowStockThreshold":"5","isLow":true,"isNegative":false,
            "updatedAt":"2026-12-24T06:58:00.000Z"}"""
}
