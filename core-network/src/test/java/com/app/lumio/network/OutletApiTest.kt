package com.app.lumio.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class OutletApiTest {
    @Test
    fun `the tenant is read with the access token`() = runBlocking {
        val engine = MockEngine { respond("""{"result":{"id":"7","name":"Kedai Kopi Senja","createdAt":"x"}}""") }

        assertEquals(ApiResult.Success(Tenant("7", "Kedai Kopi Senja")), api(engine).getTenant())

        val request = engine.requestHistory.single()
        assertEquals("https://api.lumiopos.com/tenant", request.url.toString())
        assertEquals("Bearer access-1", request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun `an outlet has all its facts, and may have no address and no phone`() = runBlocking {
        val changed = outlet(1).replace("\"address\":null", "\"address\":\"Jl. Pahlawan No. 12\"")
            .replace("\"phone\":null", "\"phone\":\"0541 123456\"")
            .replace("\"businessDayEffectiveFrom\":null", "\"businessDayEffectiveFrom\":\"2026-12-20T21:00:00.000Z\"")
        val engine = MockEngine { respond(page(listOf(changed, outlet(2)), total = 2)) }

        val expected = listOf(
            Outlet(
                id = "1",
                name = "Outlet 1",
                address = "Jl. Pahlawan No. 12",
                phone = "0541 123456",
                timeZone = "Asia/Jakarta",
                businessDayCutoff = "04:00",
                businessDayEffectiveFrom = Instant.parse("2026-12-20T21:00:00Z"),
                isActive = true,
            ),
            Outlet("2", "Outlet 2", null, null, "Asia/Jakarta", "04:00", null, isActive = true),
        )
        assertEquals(ApiResult.Success(expected), api(engine).listOutlets())
        assertEquals(
            "https://api.lumiopos.com/outlets?sort=name&page=1&pageSize=200",
            engine.requestHistory.single().url.toString(),
        )
    }

    @Test
    fun `every page is read until the total is reached`() = runBlocking {
        assertEquals((1..200).toList() to 1, idsAndRequests(total = 200, 1..200))
        assertEquals((1..201).toList() to 2, idsAndRequests(total = 201, 1..200, 201..201))
    }

    @Test
    fun `an outlet that moves to the next page shows once`() = runBlocking {
        assertEquals((1..201).toList() to 2, idsAndRequests(total = 202, 1..200, 200..201))
    }

    @Test
    fun `an empty page ends the list, whatever the total`() = runBlocking {
        assertEquals((1..200).toList() to 2, idsAndRequests(total = 900, 1..200, IntRange.EMPTY))
    }

    @Test
    fun `one failed page fails the whole list`() = runBlocking {
        val engine = MockEngine { request ->
            if (request.url.parameters["page"] == "1") {
                respond(page((1..200).map(::outlet), total = 201))
            } else {
                respond("<html></html>", HttpStatusCode.BadGateway)
            }
        }

        assertEquals(ApiResult.Unreadable(502), api(engine).listOutlets())
    }

    @Test
    fun `a list without its total is unreadable`() = runBlocking {
        val engine = MockEngine { respond("""{"result":[${outlet(1)}],"meta":{}}""") }

        assertEquals(ApiResult.Unreadable(200), api(engine).listOutlets())
    }

    private suspend fun idsAndRequests(total: Int, vararg pages: IntRange): Pair<List<Int>, Int> {
        val engine = MockEngine { request ->
            val number = request.url.parameters["page"]!!.toInt()
            respond(page(pages[number - 1].map(::outlet), total))
        }
        val result = api(engine).listOutlets() as ApiResult.Success
        return result.value.map { it.id.toInt() } to engine.requestHistory.size
    }

    private fun api(engine: MockEngine) = LumioApi(engine, FakeStorage(tokens(1)))

    private fun page(outlets: List<String>, total: Int) =
        """{"result":[${outlets.joinToString()}],"meta":{"page":1,"pageSize":200,"total":$total}}"""

    private fun outlet(id: Int) =
        """{"id":"$id","name":"Outlet $id","address":null,"phone":null,"legalEntityId":null,
            "timeZone":"Asia/Jakarta","businessDayCutoff":"04:00","businessDayEffectiveFrom":null,"isActive":true}"""
}
