package com.app.lumio.network

import io.ktor.client.engine.okhttp.OkHttp
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout

/** The stream on a real socket, because the mock engine has no timeouts and no connection to close. */
class OwnerDashboardStreamTest {
    // A rule, because runBlocking waits for a child that ignores its cancellation, also after withTimeout.
    @get:Rule
    val timeLimit: Timeout = Timeout.seconds(60)

    @Test
    fun `comments keep a stream open past the timeouts of other requests`() = runBlocking {
        val server = serve { socket ->
            socket.send(OPENED + frame(salesCount = 1))
            repeat(5) {
                Thread.sleep(400)
                socket.send(": keep-alive\n\n")
            }
            socket.send(frame(salesCount = 2))
        }
        server.use {
            val counts = mutableListOf<Int>()

            val result = withTimeout(20.seconds) {
                api(it, silence = 10.seconds).streamOwnerDashboard { counts += it.allOutlets.salesCount }
            }

            assertEquals(ApiResult.Success(Unit), result)
            assertEquals(listOf(1, 2), counts)
        }
    }

    @Test
    fun `a stream that falls silent is no answer`() = runBlocking {
        val handled = CountDownLatch(1)
        val server = serve { socket ->
            socket.send(OPENED + frame(salesCount = 1))
            // The silence starts only now, because its end drops an event that nobody has read yet.
            while (!handled.await(100, TimeUnit.MILLISECONDS)) socket.send(": keep-alive\n\n")
            socket.awaitClose()
        }
        server.use {
            var events = 0

            val result = withTimeout(20.seconds) {
                api(it, silence = 2.seconds).streamOwnerDashboard {
                    events++
                    handled.countDown()
                }
            }

            assertEquals(ApiResult.NoAnswer, result)
            assertEquals(1, events)
        }
    }

    @Test
    fun `a stream whose connection breaks is no answer`() = runBlocking {
        val handled = CountDownLatch(1)
        val server = serve { socket ->
            val event = frame(salesCount = 1)
            // The last chunk, which marks a clean end, never comes.
            socket.send("$HEAD\r\nTransfer-Encoding: chunked\r\n\r\n${event.length.toString(16)}\r\n$event\r\n")
            // A break drops an event that nobody has read yet.
            handled.await(20, TimeUnit.SECONDS)
        }
        server.use {
            var events = 0

            val result = withTimeout(20.seconds) {
                api(it, silence = 10.seconds).streamOwnerDashboard {
                    events++
                    handled.countDown()
                }
            }

            assertEquals(ApiResult.NoAnswer, result)
            assertEquals(1, events)
        }
    }

    @Test
    fun `a server that never answers is no answer`() = runBlocking {
        serve { it.awaitClose() }.use {
            val result = withTimeout(20.seconds) {
                api(it, silence = 500.milliseconds).streamOwnerDashboard {}
            }

            assertEquals(ApiResult.NoAnswer, result)
        }
    }

    @Test
    fun `cancelling an open stream closes its connection`() = runBlocking(Dispatchers.Default) {
        val closed = CompletableDeferred<Unit>()
        val server = serve { socket ->
            socket.send(OPENED + frame(salesCount = 1))
            socket.awaitClose()
            closed.complete(Unit)
        }
        server.use {
            val opened = CompletableDeferred<Unit>()
            val stream = launch {
                api(it, silence = 60.seconds).streamOwnerDashboard { opened.complete(Unit) }
            }
            withTimeout(20.seconds) { opened.await() }

            withTimeout(20.seconds) { stream.cancelAndJoin() }

            withTimeout(20.seconds) { closed.await() }
        }
    }

    @Test
    fun `cancelling a stream that waits for its answer closes its connection`() = runBlocking(Dispatchers.Default) {
        val asked = CompletableDeferred<Unit>()
        val closed = CompletableDeferred<Unit>()
        val server = serve { socket ->
            asked.complete(Unit)
            socket.awaitClose()
            closed.complete(Unit)
        }
        server.use {
            val stream = launch { api(it, silence = 60.seconds).streamOwnerDashboard {} }
            withTimeout(20.seconds) { asked.await() }

            withTimeout(20.seconds) { stream.cancelAndJoin() }

            withTimeout(20.seconds) { closed.await() }
        }
    }

    /** Its other timeouts are shorter than the pauses of the server, so only [silence] may count. */
    private fun api(server: ServerSocket, silence: Duration) = LumioApi(
        engine = OkHttp.create { config { readTimeout(200, TimeUnit.MILLISECONDS) } },
        storage = FakeStorage(tokens(1)),
        baseUrl = "http://127.0.0.1:${server.localPort}",
        requestTimeout = 1.seconds,
        streamSilence = silence,
    )

    /** Reads the request of each connection, then lets [answer] write to it. */
    private fun serve(answer: (Socket) -> Unit) =
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).also { server ->
            thread(isDaemon = true) {
                while (!server.isClosed) {
                    try {
                        server.accept().use { socket ->
                            socket.readRequest()
                            answer(socket)
                        }
                    } catch (_: IOException) {
                        // The client or the test closed the socket.
                    }
                }
            }
        }

    /** A GET has no body, so its request ends with the blank line. */
    private fun Socket.readRequest() {
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) {
            val next = getInputStream().read()
            if (next == -1) throw IOException("The client closed the connection.")
            head.append(next.toChar())
        }
    }

    private fun Socket.awaitClose() {
        try {
            getInputStream().read()
        } catch (_: IOException) {
            // A reset closes the connection too.
        }
    }

    private fun Socket.send(text: String) = getOutputStream().run {
        write(text.toByteArray())
        flush()
    }

    private fun frame(salesCount: Int) = "event: dashboard\nid: $salesCount\ndata: " +
        """{"outlets":[],"allOutlets":{"salesCount":$salesCount,"totalAmount":22000,"refundAmount":0},""" +
        """"generatedAt":"2026-12-21T02:00:00.000Z"}""" + "\n\n"

    private companion object {
        const val HEAD = "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream"

        /** Without a length, the server ends the answer cleanly when it closes the connection. */
        const val OPENED = "$HEAD\r\nConnection: close\r\n\r\n"
    }
}
