package com.app.lumio.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout

class LumioApiTest {
    // A rule, because runBlocking waits for a child that ignores its cancellation, also after withTimeout.
    @get:Rule
    val timeLimit: Timeout = Timeout.seconds(60)

    @Test
    fun `sign-in sends the credentials and stores the tokens`() = runBlocking {
        val engine = answer(HttpStatusCode.OK, TOKENS)
        val storage = FakeStorage()

        val result = LumioApi(engine, storage).createAppSession("siti@warungsiti.example", "kopi-tubruk-pagi")

        val request = engine.requestHistory.single()
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("https://api.lumiopos.com/auth/app/sign-in", request.url.toString())
        assertEquals(ContentType.Application.Json, request.body.contentType)
        assertEquals(
            Json.parseToJsonElement("""{"email":"siti@warungsiti.example","password":"kopi-tubruk-pagi"}"""),
            Json.parseToJsonElement(request.body.toByteArray().decodeToString()),
        )
        assertEquals(ApiResult.Success(Unit), result)
        val tokens = storage.tokens!!
        assertEquals("access", tokens.accessToken)
        assertEquals(Instant.parse("2026-12-19T09:15:00Z"), tokens.accessExpiresAt)
        assertEquals("refresh", tokens.refreshToken)
        assertEquals(Instant.parse("2027-01-18T09:00:00Z"), tokens.refreshExpiresAt)
    }

    @Test
    fun `an API error is rejected with its codes`() = runBlocking {
        val body = """
            {"success":false,"message":"Wrong.","meta":{},"result":null,
             "errors":[{"code":"E-110005","field":"_root","message":"Wrong."}]}
        """

        assertEquals(
            ApiResult.Rejected(listOf(ApiError("E-110005", "_root"))),
            signIn(answer(HttpStatusCode.Unauthorized, body)),
        )
    }

    @Test
    fun `a request over the limit says when to try again`() = runBlocking {
        val body = """
            {"success":false,"message":"Too many.","meta":{"retryAfterSeconds":30},"result":null,
             "errors":[{"code":"E-100007","field":"_root","message":"Too many."}]}
        """

        assertEquals(
            ApiResult.Rejected(listOf(ApiError("E-100007", "_root")), retryAfter = 30.seconds),
            signIn(answer(HttpStatusCode.TooManyRequests, body)),
        )
    }

    @Test
    fun `an answer from a proxy is unreadable, whatever its content type`() = runBlocking {
        for (type in listOf("text/html", "html")) {
            assertEquals(ApiResult.Unreadable(502), signIn(answer(HttpStatusCode.BadGateway, "<html></html>", type)))
        }
    }

    @Test
    fun `a success without the promised data is unreadable`() = runBlocking {
        for (body in listOf("""{"result":{}}""", TOKENS.replace("2026-12-19T09:15:00.000Z", "soon"))) {
            assertEquals(ApiResult.Unreadable(200), signIn(answer(HttpStatusCode.OK, body)))
        }
    }

    @Test
    fun `a request that never left the device is no connection`() = runBlocking {
        for (failure in listOf(UnknownHostException(), ConnectTimeoutException("connect timed out"))) {
            assertEquals(ApiResult.NoConnection, signIn(MockEngine { throw failure }))
        }
        val closedPort = localServer().use { it.localPort }
        assertEquals(ApiResult.NoConnection, api(closedPort).createAppSession("", ""))
    }

    @Test
    fun `a server that stays silent is no answer`() = runBlocking {
        localServer().use {
            assertEquals(ApiResult.NoAnswer, api(it.localPort, 300.milliseconds).createAppSession("", ""))
        }
    }

    @Test
    fun `the read timeout of OkHttp ends a silent call before the request timeout`() = runBlocking {
        val engine = OkHttp.create { config { readTimeout(200, TimeUnit.MILLISECONDS) } }
        localServer().use {
            // Longer than the limit of the test, so that only the read timeout can end the call in time.
            val api = LumioApi(engine, FakeStorage(), "http://127.0.0.1:${it.localPort}", requestTimeout = 60.seconds)
            assertEquals(ApiResult.NoAnswer, withTimeout(30.seconds) { api.createAppSession("", "") })
        }
    }

    @Test
    fun `an answer that stops halfway is no answer`() = runBlocking {
        val server = serve { socket ->
            socket.getInputStream().readRequest()
            socket.send("HTTP/1.1 200 OK\r\nContent-Length: 500\r\n\r\n{")
            socket.getInputStream().read()
        }
        server.use {
            assertEquals(ApiResult.NoAnswer, api(it.localPort, 300.milliseconds).createAppSession("", ""))
        }
        val tooShort = MockEngine { respond("{", HttpStatusCode.OK, headersOf(HttpHeaders.ContentLength, "500")) }
        assertEquals(ApiResult.NoAnswer, signIn(tooShort))
    }

    @Test
    fun `a request is not sent again when the connection drops`() = runBlocking {
        val requests = AtomicInteger()
        val server = serve { socket ->
            while (socket.getInputStream().readRequest() && requests.incrementAndGet() == 1) {
                socket.send("HTTP/1.1 200 OK\r\nContent-Length: ${TOKENS.length}\r\n\r\n$TOKENS")
            }
        }
        server.use {
            val api = api(it.localPort)

            assertTrue(api.createAppSession("", "") is ApiResult.Success)
            assertEquals(ApiResult.NoAnswer, api.createAppSession("", ""))
            assertEquals(2, requests.get())
        }
    }

    @Test
    fun `a cancelled call returns nothing`() = runBlocking(Dispatchers.Default) {
        val sent = CompletableDeferred<Unit>()
        var result: ApiResult<Unit>? = null
        val call = launch {
            result = signIn(MockEngine {
                sent.complete(Unit)
                awaitCancellation()
            })
        }
        sent.await()

        call.cancelAndJoin()

        assertEquals(null, result)
    }

    private suspend fun signIn(engine: MockEngine) = LumioApi(engine, FakeStorage()).createAppSession("", "")

    private fun api(port: Int, timeout: Duration = 30.seconds) =
        LumioApi(OkHttp.create(), FakeStorage(), "http://127.0.0.1:$port", timeout)

    private fun answer(status: HttpStatusCode, body: String, type: String = "application/json") =
        MockEngine { respond(body, status, headersOf(HttpHeaders.ContentType, type)) }

    private fun localServer() = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))

    private fun serve(handle: (Socket) -> Unit) = localServer().also { server ->
        thread(isDaemon = true) {
            while (!server.isClosed) {
                try {
                    server.accept().use(handle)
                } catch (_: IOException) {
                    // The client or the test closed the socket.
                }
            }
        }
    }

    /** Returns false when the client closed the connection. */
    private fun InputStream.readRequest(): Boolean {
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) {
            val next = read()
            if (next == -1) return false
            head.append(next.toChar())
        }
        val length = Regex("content-length: (\\d+)", RegexOption.IGNORE_CASE).find(head)!!.groupValues[1].toInt()
        repeat(length) { read() }
        return true
    }

    private fun Socket.send(answer: String) = getOutputStream().run {
        write(answer.toByteArray())
        flush()
    }

    private companion object {
        const val TOKENS = """
            {"success":true,"message":"OK.","meta":{},"errors":[],"added":"later","result":{
             "accessToken":"access","accessExpiresAt":"2026-12-19T09:15:00.000Z",
             "refreshToken":"refresh","refreshExpiresAt":"2027-01-18T09:00:00.000Z","added":"later"}}
        """
    }
}
