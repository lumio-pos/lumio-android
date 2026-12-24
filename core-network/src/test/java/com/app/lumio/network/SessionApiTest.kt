package com.app.lumio.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionApiTest {
    @Test
    fun `the signed-in user is read with the access token`() = runBlocking {
        val engine = MockEngine { respond(SESSION) }

        val expected = UserSession(
            email = "siti@warungsiti.example",
            role = SessionRole("Owner"),
            permissions = setOf("sales.view", "stock.view"),
            outletIds = listOf("0196a3f0-7b3c-7d2e-9c1a-5e4f6a7b8ca0"),
            subscriptionStatus = SubscriptionStatus(
                state = "trial",
                stateEndsAt = Instant.parse("2027-01-18T09:00:00Z"),
                changedAt = Instant.parse("2026-12-19T09:00:00Z"),
            ),
        )
        assertEquals(ApiResult.Success(expected), session(engine))
        val request = engine.requestHistory.single()
        assertEquals("https://api.lumiopos.com/auth/get-session", request.url.toString())
        assertEquals("Bearer access-1", request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun `after the access token ran out the user is read with a new one`() = runBlocking {
        val engine = MockEngine { request ->
            when {
                request.url.encodedPath == "/auth/refresh-token" -> respond(result(tokens(2)))
                request.headers[HttpHeaders.Authorization] == "Bearer access-2" -> respond(SESSION)
                else -> respond(EXPIRED, HttpStatusCode.Unauthorized)
            }
        }

        val session = session(engine) as ApiResult.Success

        assertEquals("siti@warungsiti.example", session.value.email)
        assertEquals(
            listOf("Bearer access-1", null, "Bearer access-2"),
            engine.requestHistory.map { it.headers[HttpHeaders.Authorization] },
        )
    }

    @Test
    fun `a permission and a state that the app does not know are read too`() = runBlocking {
        val newer = SESSION.replace("stock.view", "tables.view").replace("trial", "paused")

        val session = session(MockEngine { respond(newer) }) as ApiResult.Success

        assertEquals(setOf("sales.view", "tables.view"), session.value.permissions)
        assertEquals("paused", session.value.subscriptionStatus.state)
    }

    @Test
    fun `a read-only tenant has no end of its state`() = runBlocking {
        val readOnly = SESSION.replace("\"trial\"", "\"read_only\"")
            .replace("\"stateEndsAt\":\"2027-01-18T09:00:00.000Z\"", "\"stateEndsAt\":null")

        val session = session(MockEngine { respond(readOnly) }) as ApiResult.Success

        assertEquals(
            SubscriptionStatus("read_only", null, Instant.parse("2026-12-19T09:00:00Z")),
            session.value.subscriptionStatus,
        )
    }

    private suspend fun session(engine: MockEngine) = LumioApi(engine, FakeStorage(tokens(1))).getSession()

    private companion object {
        const val EXPIRED = """{"errors":[{"code":"E-110006","field":"_root","message":"No."}]}"""
        const val SESSION = """{"success":true,"message":"OK.","meta":{},"errors":[],"result":{
            "accountId":"0196a3f0-7b3c-7d2e-9c1a-5e4f6a7b8c9d",
            "tenantId":"0196a3f0-7b3c-7d2e-9c1a-5e4f6a7b8c9e",
            "staffId":"0196a3f0-7b3c-7d2e-9c1a-5e4f6a7b8c9f",
            "email":"siti@warungsiti.example","csrfToken":null,
            "idleExpiresAt":"2026-12-19T09:15:00.000Z","expiresAt":"2026-12-19T09:15:00.000Z",
            "role":{"id":"0196a3f0-7b3c-7d2e-9c1a-5e4f6a7b8ca1","name":"Owner"},
            "permissions":["sales.view","stock.view"],
            "outletIds":["0196a3f0-7b3c-7d2e-9c1a-5e4f6a7b8ca0"],
            "subscriptionStatus":{"state":"trial","sellingAllowed":true,
                "stateEndsAt":"2027-01-18T09:00:00.000Z","changedAt":"2026-12-19T09:00:00.000Z"}}}"""
    }
}
