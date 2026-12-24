package com.app.lumio.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnerDashboardApiTest {
    private val received = mutableListOf<OwnerDashboard>()

    @Test
    fun `the dashboard is read with the access token`() = runBlocking {
        val engine = answers({ json("""{"result":${dashboard(5_280_000)},"meta":{}}""") })

        val result = LumioApi(engine, FakeStorage(tokens(1))).getOwnerDashboard()

        val totals = SalesTotals(salesCount = 120, totalAmount = 5_280_000, refundAmount = 44_000)
        val expected = OwnerDashboard(
            outlets = listOf(OwnerDashboardOutlet("1", "Kedai Pusat", LocalDate.of(2026, 12, 21), totals)),
            allOutlets = totals,
            generatedAt = Instant.parse("2026-12-21T02:00:00Z"),
        )
        assertEquals(ApiResult.Success(expected), result)
        val request = engine.requestHistory.single()
        assertEquals("https://api.lumiopos.com/owner-dashboard", request.url.toString())
        assertEquals("Bearer access-1", request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun `a date that cannot be read is unreadable and does not crash`() = runBlocking {
        val body = dashboard(1).replace("2026-12-21\"", "2026-02-30\"")

        val result = LumioApi(answers({ json("""{"result":$body}""") }), FakeStorage(tokens(1))).getOwnerDashboard()

        assertEquals(ApiResult.Unreadable(200), result)
    }

    @Test
    fun `the stream hands over each dashboard and skips everything else`() = runBlocking {
        val engine = answers({
            events(
                "event: dashboard\nid: 1\ndata: ${dashboard(1)}\n\n",
                ": keep-alive\n\n",
                "event: added-later\nid: 2\ndata: {}\n\n",
                "id:3\nevent:dashboard\ndata:${dashboard(2)}\n\n",
                "event: dashboard\r\ndata: ${dashboard(3).replaceFirst(",", ",\r\ndata: ")}\r\n\r\n",
                "event: dashboard\ndata: ${dashboard(4)}\n",
            )
        })

        assertEquals(ApiResult.Success(Unit), stream(engine))

        assertEquals(listOf(1L, 2L, 3L), received.map { it.allOutlets.totalAmount })
        val request = engine.requestHistory.single()
        assertEquals("https://api.lumiopos.com/owner-dashboard/events", request.url.toString())
        assertEquals("text/event-stream", request.headers[HttpHeaders.Accept])
    }

    @Test
    fun `after the token ran out the next stream opens with a new one`() = runBlocking {
        val engine = answers(
            {
                events(
                    "event: dashboard\ndata: ${dashboard(1)}\n\n",
                    "event: closing\ndata: {\"reason\":\"token_expired\"}\n\n",
                )
            },
            { refused(HttpStatusCode.Unauthorized, "E-110006") },
            { json(result(tokens(2))) },
            { events("event: dashboard\ndata: ${dashboard(2)}\n\n") },
        )
        val api = LumioApi(engine, FakeStorage(tokens(1)))

        assertEquals(ApiResult.Success(Unit), stream(api))
        assertEquals(ApiResult.Success(Unit), stream(api))

        assertEquals(listOf(1L, 2L), received.map { it.allOutlets.totalAmount })
        assertEquals(
            listOf("Bearer access-1", "Bearer access-1", null, "Bearer access-2"),
            engine.requestHistory.map { it.headers[HttpHeaders.Authorization] },
        )
    }

    @Test
    fun `a stream never goes on with the token of the next user`() = runBlocking {
        val storage = FakeStorage(tokens(1))
        lateinit var api: LumioApi
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/owner-dashboard/events" -> {
                    api.deleteSession()
                    api.createAppSession("", "")
                    refused(HttpStatusCode.Unauthorized, "E-110006")
                }
                "/auth/sign-out" -> json("""{"result":null}""")
                "/auth/app/sign-in" -> json(result(tokens(2)))
                else -> refused(HttpStatusCode.Unauthorized, "E-110012")
            }
        }
        api = LumioApi(engine, storage)

        assertEquals(ApiResult.SignedOut, stream(api))

        val streams = engine.requestHistory.filter { it.url.encodedPath == "/owner-dashboard/events" }
        assertEquals(listOf("Bearer access-1"), streams.map { it.headers[HttpHeaders.Authorization] })
        assertEquals("access-2", storage.tokens?.accessToken)
    }

    @Test
    fun `when all streams are taken the header says how long to wait`() = runBlocking {
        val engine = answers({
            respond(
                errorBody("E-600004"),
                HttpStatusCode.ServiceUnavailable,
                headersOf(HttpHeaders.RetryAfter, "30"),
            )
        })

        assertEquals(
            ApiResult.Rejected(listOf(ApiError("E-600004", "_root")), retryAfter = 30.seconds),
            stream(engine),
        )
    }

    @Test
    fun `an answer that is no stream of dashboards is unreadable`() = runBlocking {
        val page = "<html></html>"
        assertEquals(
            ApiResult.Unreadable(200),
            stream(answers({ respond(page, headers = headersOf(HttpHeaders.ContentType, "html")) })),
        )
        assertEquals(ApiResult.Unreadable(502), stream(answers({ respond(page, HttpStatusCode.BadGateway) })))
        assertEquals(
            ApiResult.Unreadable(200),
            stream(answers({ events("event: dashboard\ndata: {\"outlets\":\n\n") })),
        )
        assertTrue(received.isEmpty())
    }

    @Test
    fun `nobody signed in sends nothing`() = runBlocking {
        val engine = answers()
        val api = LumioApi(engine, FakeStorage())

        assertEquals(ApiResult.SignedOut, api.getOwnerDashboard())
        assertEquals(ApiResult.SignedOut, stream(api))
        assertTrue(engine.requestHistory.isEmpty())
    }

    private suspend fun stream(engine: MockEngine) = stream(LumioApi(engine, FakeStorage(tokens(1))))

    private suspend fun stream(api: LumioApi) = api.streamOwnerDashboard { received += it }

    /** Answers the requests in this order. */
    private fun answers(vararg handlers: MockRequestHandler): MockEngine {
        val next = handlers.iterator()
        return MockEngine { next.next()(it) }
    }

    private fun MockRequestHandleScope.json(body: String): HttpResponseData =
        respond(body, headers = headersOf(HttpHeaders.ContentType, "application/json"))

    private fun MockRequestHandleScope.refused(status: HttpStatusCode, code: String) = respond(errorBody(code), status)

    private fun MockRequestHandleScope.events(vararg frames: String) = respond(
        frames.joinToString(""),
        headers = headersOf(HttpHeaders.ContentType, "text/event-stream; charset=utf-8"),
    )

    private fun errorBody(code: String) =
        """{"success":false,"message":"No.","meta":{},"result":null,
            "errors":[{"code":"$code","field":"_root","message":"No."}]}"""

    private fun dashboard(total: Long): String {
        val totals = """{"salesCount":120,"itemsAmount":0,"totalAmount":$total,"refundAmount":44000}"""
        return """{"outlets":[{"outletId":"1","outletName":"Kedai Pusat","businessDate":"2026-12-21",""" +
            """"totals":$totals}],"allOutlets":$totals,"generatedAt":"2026-12-21T02:00:00.000Z"}"""
    }
}
