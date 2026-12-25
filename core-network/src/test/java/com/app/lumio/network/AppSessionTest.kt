package com.app.lumio.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import java.io.IOException
import java.net.UnknownHostException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout

class AppSessionTest {
    // A rule, because runBlocking waits for a child that ignores its cancellation, also after withTimeout.
    @get:Rule
    val timeLimit: Timeout = Timeout.seconds(60)

    private val storage = FakeStorage(tokens(1))
    private val refreshes = mutableListOf<String>()

    /** Not the history of the engine, because that leaves out a request whose connection breaks. */
    private val requests = mutableListOf<HttpRequestData>()

    @Test
    fun `the user is signed in when the device has tokens`() = runBlocking {
        assertEquals(true, session().signedIn.first())
        assertEquals(false, AppSession(FakeStorage()) { error("no refresh") }.signedIn.first())
    }

    @Test
    fun `printing a result does not show the tokens`() {
        val text = ApiResult.Success(tokens(1)).toString()

        assertFalse(text, text.contains("access-1") || text.contains("refresh-1"))
    }

    @Test
    fun `several calls with the same expired token share one refresh`() = runBlocking {
        val signIn = session(ApiResult.Success(tokens(2))).current()!!
        val expired = signIn.tokens()

        val results = List(5) { async { signIn.refresh(expired) } }.awaitAll()

        assertEquals(listOf("refresh-1"), refreshes)
        assertEquals(List(5) { "access-2" }, results.map { (it as ApiResult.Success).value.accessToken })
        assertEquals("refresh-2", storage.tokens?.refreshToken)
    }

    @Test
    fun `calls that wait for a refresh share its failure, and a later call tries again`() = runBlocking {
        val signIn = session(ApiResult.NoConnection, ApiResult.Success(tokens(2))).current()!!
        val expired = signIn.tokens()

        val results = List(5) { async { signIn.refresh(expired) } }.awaitAll()

        assertEquals(List(5) { ApiResult.NoConnection }, results)
        assertEquals(listOf("refresh-1"), refreshes)
        assertEquals("access-2", (signIn.refresh(expired) as ApiResult.Success).value.accessToken)
    }

    @Test
    fun `a refused refresh signs the user out`() = runBlocking {
        for (answers in listOf(arrayOf(REFUSED), arrayOf(ApiResult.NoAnswer, REFUSED))) {
            storage.tokens = tokens(1)
            val session = session(*answers)
            val changes = async { session.signedIn.take(2).toList() }
            yield()

            assertEquals(ApiResult.SignedOut, session.current()!!.refreshNow())

            assertEquals(listOf(true, false), withTimeout(30.seconds) { changes.await() })
            assertNull(storage.tokens)
        }
    }

    @Test
    fun `only an end by the API counts as one, until the next sign-in`() = runBlocking {
        val session = session(REFUSED)
        val signIn = session.current()!!
        assertEquals(false, session.endedByApi)

        signIn.refreshNow()
        assertEquals(true, session.endedByApi)

        session.start(tokens(2))
        assertEquals(false, session.endedByApi)

        session.current()!!.end()
        assertEquals(false, session.endedByApi)
    }

    @Test
    fun `any other failure keeps the user signed in`() = runBlocking {
        for (failure in listOf(ApiResult.NoConnection, BUSY)) {
            val session = session(failure)

            assertEquals(failure, session.current()!!.refreshNow())

            assertEquals(true, session.signedIn.first())
            assertEquals("refresh-1", storage.tokens?.refreshToken)
        }
    }

    @Test
    fun `a refresh whose answer got lost is sent until the API answers`() = runBlocking {
        val noAnswer = ApiResult.NoAnswer
        val badGateway = ApiResult.Unreadable(502)
        val cases = listOf(
            listOf(noAnswer),
            listOf(badGateway),
            listOf(noAnswer, noAnswer),
            listOf(noAnswer, badGateway),
            listOf(noAnswer, ApiResult.NoConnection),
            listOf(noAnswer, BUSY),
        )

        cases.map { lost ->
            async {
                val storage = FakeStorage(tokens(1))
                val session = session(*lost.toTypedArray(), ApiResult.Success(tokens(2)), storage = storage)

                session.current()!!.refreshNow()

                assertEquals("$lost", "refresh-2", storage.tokens?.refreshToken)
            }
        }.awaitAll()

        assertEquals(setOf("refresh-1"), refreshes.toSet())
    }

    @Test
    fun `a refresh whose answer got lost stops when its time is over`() = runBlocking {
        val session = session(ApiResult.NoAnswer, ApiResult.NoConnection, retryFor = Duration.ZERO)

        assertEquals(ApiResult.NoConnection, session.current()!!.refreshNow())

        assertEquals(true, session.signedIn.first())
    }

    @Test
    fun `a refresh finishes when its caller is cancelled`() = runBlocking {
        val sent = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<ApiResult<AppTokens>>()
        val signIn = AppSession(storage) { sent.complete(Unit); answer.await() }.current()!!
        val caller = launch { signIn.refreshNow() }
        sent.await()

        caller.cancel()
        answer.complete(ApiResult.Success(tokens(2)))
        caller.join()

        assertEquals("access-2", signIn.tokens().accessToken)
        assertEquals("refresh-2", storage.tokens?.refreshToken)
    }

    @Test
    fun `a caller that is cancelled during a refresh ends at once`() = runBlocking {
        val sent = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<ApiResult<AppTokens>>()
        val signIn = AppSession(storage) { sent.complete(Unit); answer.await() }.current()!!
        val caller = launch { signIn.refreshNow() }
        try {
            withTimeout(30.seconds) {
                sent.await()
                caller.cancelAndJoin()
            }
        } finally {
            // Also when the caller hangs, because the test could not end then.
            answer.complete(ApiResult.Success(tokens(2)))
        }

        assertEquals("access-2", withTimeout(30.seconds) { signIn.tokens() }.accessToken)
        assertEquals("refresh-2", storage.tokens?.refreshToken)
    }

    @Test
    fun `a cancelled caller gets no result from a refresh that fails`() = runBlocking {
        for (failure in listOf(ApiResult.NoConnection, REFUSED)) {
            storage.tokens = tokens(1)
            val sent = CompletableDeferred<Unit>()
            val answer = CompletableDeferred<ApiResult<AppTokens>>()
            val session = AppSession(storage) { sent.complete(Unit); answer.await() }
            val signIn = session.current()!!
            var result: ApiResult<AppTokens>? = null
            val caller = launch { result = signIn.refreshNow() }
            withTimeout(30.seconds) { sent.await() }

            caller.cancel()
            answer.complete(failure)
            withTimeout(30.seconds) {
                caller.join()
                // Waits until the refresh is over.
                signIn.tokens()
            }

            assertNull("$failure", result)
            assertEquals(failure == REFUSED, session.endedByApi)
            assertEquals(if (failure == REFUSED) null else "refresh-1", storage.tokens?.refreshToken)
        }
    }

    @Test
    fun `callers still share a refresh when the first one is cancelled`() = runBlocking {
        val sent = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<ApiResult<AppTokens>>()
        val signIn = AppSession(storage) {
            refreshes += it.refreshToken
            sent.complete(Unit)
            answer.await()
        }.current()!!
        val expired = signIn.tokens()
        val first = launch { signIn.refresh(expired) }
        // Undispatched, so that the second caller waits for the refresh before the first one is cancelled.
        val second = try {
            withTimeout(30.seconds) { sent.await() }
            async(start = CoroutineStart.UNDISPATCHED) { signIn.refresh(expired) }
                .also { withTimeout(30.seconds) { first.cancelAndJoin() } }
        } finally {
            answer.complete(ApiResult.Success(tokens(2)))
        }

        val result = withTimeout(30.seconds) { second.await() }

        assertEquals("access-2", (result as ApiResult.Success).value.accessToken)
        assertEquals(listOf("refresh-1"), refreshes)
    }

    @Test
    fun `a refresh that crashes does not block the next one`() = runBlocking {
        var isBroken = true
        val signIn = AppSession(storage) {
            if (isBroken) throw OutOfMemoryError()
            ApiResult.Success(tokens(2))
        }.current()!!

        val crash = runCatching { signIn.refreshNow() }.exceptionOrNull()
        isBroken = false
        val result = signIn.refreshNow()

        assertTrue("$crash", crash is OutOfMemoryError)
        assertEquals("access-2", (result as ApiResult.Success).value.accessToken)
        assertEquals("refresh-2", storage.tokens?.refreshToken)
    }

    @Test
    fun `a refresh that ends after its sign-in stores nothing`() = runBlocking {
        val sent = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<ApiResult<AppTokens>>()
        val session = AppSession(storage) { sent.complete(Unit); answer.await() }
        val signIn = session.current()!!
        val refresh = async { signIn.refreshNow() }
        sent.await()

        withTimeout(30.seconds) { signIn.end() }

        assertNull(storage.tokens)
        assertEquals(false, session.signedIn.first())
        answer.complete(ApiResult.Success(tokens(2)))
        refresh.await()
        assertNull(storage.tokens)
        assertEquals(false, session.signedIn.first())
    }

    @Test
    fun `a refresh of the last user leaves the next one signed in`() = runBlocking {
        for (answer in listOf(ApiResult.Success(tokens(2)), REFUSED)) {
            storage.tokens = tokens(1)
            val session = session(answer)
            val last = session.current()!!
            last.end()
            session.start(tokens(3))

            val result = last.refreshNow()
            last.end()

            assertEquals(if (answer == REFUSED) ApiResult.SignedOut else answer, result)
            assertEquals("refresh-3", storage.tokens?.refreshToken)
            assertEquals("access-3", session.current()?.tokens()?.accessToken)
        }
    }

    @Test
    fun `sign-out ends the session at the API and then on the device`() = runBlocking {
        val engine = answering(SIGNED_OUT)
        val api = LumioApi(engine, storage)

        assertEquals(DONE, api.deleteSession())

        assertEquals(listOf("/auth/sign-out"), engine.requestHistory.paths())
        assertGone(api)
    }

    @Test
    fun `sign-out with an expired token refreshes first`() = runBlocking {
        val engine = expiredTokenEngine()
        val api = LumioApi(engine, storage)

        assertEquals(DONE, api.deleteSession())

        assertEquals(SIGN_OUT_WITH_REFRESH, engine.requestHistory.paths())
        assertEquals("""{"refreshToken":"refresh-1"}""", engine.requestHistory[1].text())
        assertEquals("", engine.requestHistory[2].text())
        assertGone(api)
    }

    @Test
    fun `a failed sign-out keeps the user signed in`() = runBlocking {
        val failures = mapOf<ApiResult<Unit>, Answer>(
            ApiResult.NoConnection to { throw UnknownHostException() },
            ApiResult.NoAnswer to { throw IOException() },
            BUSY to { respond(errorBody("E-100004"), HttpStatusCode.ServiceUnavailable) },
            ApiResult.Unreadable(502) to { respond("<html>", HttpStatusCode.BadGateway) },
            ApiResult.Unreadable(200) to { respond("<html>") },
        )
        for ((failure, answer) in failures) {
            requests.clear()
            val api = LumioApi(answering(answer), storage)

            assertEquals(failure, api.deleteSession())

            assertEquals("$failure", listOf("/auth/sign-out"), requests.paths())
            assertEquals("refresh-1", storage.tokens?.refreshToken)
            assertEquals(true, api.signedIn.first())
        }
    }

    @Test
    fun `a repeat ends the session on the device when the first answer got lost`() = runBlocking {
        // The API ended the session at the first request.
        val api = LumioApi(answering({ throw IOException() }, NOT_SIGNED_IN, REFRESH_REFUSED), storage)
        assertEquals(ApiResult.NoAnswer, api.deleteSession())

        assertEquals(DONE, api.deleteSession())

        assertEquals(listOf("/auth/sign-out") + SIGN_OUT_WITH_REFRESH.take(2), requests.paths())
        assertGone(api)
    }

    @Test
    fun `a sign-out whose new token is refused too is done`() = runBlocking {
        val engine = answering(NOT_SIGNED_IN, { respond(result(tokens(2))) }, NOT_SIGNED_IN)
        val api = LumioApi(engine, storage)

        assertEquals(DONE, api.deleteSession())

        assertEquals(SIGN_OUT_WITH_REFRESH, engine.requestHistory.paths())
        assertGone(api)
    }

    @Test
    fun `a sign-out that fails after its refresh keeps the new tokens`() = runBlocking {
        val engine = answering(NOT_SIGNED_IN, { respond(result(tokens(2))) }, { throw IOException() }, SIGNED_OUT)
        val api = LumioApi(engine, storage)

        assertEquals(ApiResult.NoAnswer, api.deleteSession())
        assertEquals("refresh-2", storage.tokens?.refreshToken)

        assertEquals(DONE, api.deleteSession())
        assertEquals("Bearer access-2", engine.requestHistory.last().headers[HttpHeaders.Authorization])
        assertGone(api)
    }

    @Test
    fun `a sign-out whose refresh fails keeps the user signed in`() = runBlocking {
        val api = LumioApi(answering(NOT_SIGNED_IN, { throw UnknownHostException() }), storage)

        assertEquals(ApiResult.NoConnection, api.deleteSession())

        assertEquals("refresh-1", storage.tokens?.refreshToken)
        assertEquals(true, api.signedIn.first())
    }

    @Test
    fun `an end that another request finds after a failed sign-out counts as one by the API`() = runBlocking {
        val api = LumioApi(answering({ throw IOException() }, NOT_SIGNED_IN, REFRESH_REFUSED), storage)
        assertEquals(ApiResult.NoAnswer, api.deleteSession())

        assertEquals(ApiResult.SignedOut, api.getSession())

        assertNull(storage.tokens)
        assertEquals(true, api.sessionEndedByApi)
    }

    @Test
    fun `an end that another request finds during the sign-out is the sign-out`() = runBlocking {
        val sent = CompletableDeferred<Unit>()
        val connectionBreaks = CompletableDeferred<Unit>()
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/auth/sign-out" -> {
                    sent.complete(Unit)
                    connectionBreaks.await()
                    throw IOException()
                }
                "/auth/refresh-token" -> REFRESH_REFUSED(this)
                else -> NOT_SIGNED_IN(this)
            }
        }
        val api = LumioApi(engine, storage)
        val signOut = async { api.deleteSession() }
        sent.await()

        assertEquals(ApiResult.SignedOut, api.getSession())
        assertGone(api)

        connectionBreaks.complete(Unit)
        assertEquals("nobody is left to try again", DONE, signOut.await())
        assertGone(api)
    }

    @Test
    fun `a sign-out waits for a running refresh and uses its token`() = runBlocking {
        val refreshSent = CompletableDeferred<Unit>()
        val refreshAnswer = CompletableDeferred<Unit>()
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/auth/refresh-token" -> {
                    refreshSent.complete(Unit)
                    refreshAnswer.await()
                    respond(result(tokens(2)))
                }
                "/auth/sign-out" -> SIGNED_OUT(this)
                else -> NOT_SIGNED_IN(this)
            }
        }
        val api = LumioApi(engine, storage)
        val read = launch { api.getSession() }
        refreshSent.await()

        // Undispatched, so that it waits for the refresh before that is answered.
        val signOut = async(start = CoroutineStart.UNDISPATCHED) { api.deleteSession() }
        refreshAnswer.complete(Unit)

        assertEquals(DONE, signOut.await())
        read.join()
        val sent = engine.requestHistory.filter { it.url.encodedPath == "/auth/sign-out" }
        assertEquals(listOf("Bearer access-2"), sent.map { it.headers[HttpHeaders.Authorization] })
        assertGone(api)
    }

    @Test
    fun `a sign-out does not wait long for its refresh, and the next try uses the late tokens`() = runBlocking {
        val refreshSent = CompletableDeferred<Unit>()
        val refreshAnswer = CompletableDeferred<Unit>()
        val engine = MockEngine { request ->
            requests += request
            when (request.url.encodedPath to request.headers[HttpHeaders.Authorization]) {
                "/auth/refresh-token" to null -> {
                    refreshSent.complete(Unit)
                    refreshAnswer.await()
                    respond(result(tokens(2)))
                }
                "/auth/sign-out" to "Bearer access-2" -> SIGNED_OUT(this)
                else -> NOT_SIGNED_IN(this)
            }
        }
        val api = LumioApi(engine, storage, signOutPatience = 2.seconds)

        // On a slow computer the time can be over before the refresh is sent.
        while (!refreshSent.isCompleted) assertEquals(ApiResult.NoAnswer, api.deleteSession())
        assertEquals("refresh-1", storage.tokens?.refreshToken)
        assertEquals(true, api.signedIn.first())

        refreshAnswer.complete(Unit)
        withTimeout(30.seconds) { while (storage.tokens?.refreshToken != "refresh-2") delay(10.milliseconds) }

        assertEquals(DONE, api.deleteSession())
        assertEquals(1, requests.paths().count { it == "/auth/refresh-token" })
        assertEquals("Bearer access-2", requests.last().headers[HttpHeaders.Authorization])
        assertGone(api)
    }

    @Test
    fun `the user stays signed in until the API has answered`() = runBlocking {
        val sent = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<Unit>()
        val api = LumioApi(expiredTokenEngine { sent.complete(Unit); answer.await() }, storage)
        val signOut = async { api.deleteSession() }
        sent.await()

        assertEquals("refresh-1", storage.tokens?.refreshToken)
        assertEquals(true, api.signedIn.first())

        answer.complete(Unit)
        assertEquals(DONE, signOut.await())
        assertGone(api)
    }

    @Test
    fun `a slow sign-out leaves the next user signed in`() = runBlocking {
        for (lateAnswer in listOf<Answer>(SIGNED_OUT, NOT_SIGNED_IN, { throw IOException() })) {
            storage.tokens = tokens(1)
            val sent = CompletableDeferred<Unit>()
            val answer = CompletableDeferred<Unit>()
            val signOuts = mutableListOf<String?>()
            val engine = MockEngine { request ->
                when (request.url.encodedPath) {
                    "/auth/sign-out" -> {
                        signOuts += request.headers[HttpHeaders.Authorization]
                        sent.complete(Unit)
                        answer.await()
                        lateAnswer(this)
                    }
                    "/auth/app/sign-in" -> respond(result(tokens(3)))
                    "/auth/refresh-token" -> REFRESH_REFUSED(this)
                    else -> NOT_SIGNED_IN(this)
                }
            }
            val api = LumioApi(engine, storage)
            val signOut = async { api.deleteSession() }
            sent.await()
            // Another request finds that the session is over, and the next user signs in.
            api.getSession()
            api.createAppSession("budi@warungbudi.example", "kopi-tubruk-pagi")

            answer.complete(Unit)

            assertEquals(DONE, signOut.await())
            assertEquals("refresh-3", storage.tokens?.refreshToken)
            assertEquals(true, api.signedIn.first())
            assertEquals(listOf("Bearer access-1"), signOuts)
        }
    }

    @Test
    fun `sign-out finishes when its caller is cancelled`() = runBlocking {
        val sent = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<Unit>()
        val engine = expiredTokenEngine { sent.complete(Unit); answer.await() }
        val api = LumioApi(engine, storage)
        val caller = launch { api.deleteSession() }
        sent.await()

        caller.cancel()
        answer.complete(Unit)
        caller.join()

        assertEquals(SIGN_OUT_WITH_REFRESH, engine.requestHistory.paths())
        assertGone(api)
    }

    /** Signed out because the user wanted it, so the form does not say that the session ended. */
    private suspend fun assertGone(api: LumioApi) {
        assertNull(storage.tokens)
        assertEquals(false, api.signedIn.first())
        assertEquals(false, api.sessionEndedByApi)
    }

    /** Gives [answers] to the refreshes, in this order. */
    private fun session(
        vararg answers: ApiResult<AppTokens>,
        storage: FakeStorage = this.storage,
        retryFor: Duration = 50.seconds,
    ): AppSession {
        val next = answers.iterator()
        return AppSession(storage, retryFor) {
            refreshes += it.refreshToken
            yield()
            next.next()
        }
    }

    private suspend fun AppSession.SignIn.refreshNow() = refresh(tokens())

    /** An API for which the first tokens have expired. */
    private fun expiredTokenEngine(beforeFirstAnswer: suspend () -> Unit = {}) = MockEngine { request ->
        when (request.url.encodedPath to request.headers[HttpHeaders.Authorization]) {
            "/auth/sign-out" to "Bearer access-1" -> {
                beforeFirstAnswer()
                NOT_SIGNED_IN(this)
            }
            "/auth/refresh-token" to null -> respond(result(tokens(2)))
            "/auth/sign-out" to "Bearer access-2" -> SIGNED_OUT(this)
            else -> respond("", HttpStatusCode.NotFound)
        }
    }

    /** Gives [answers] to the requests, in this order. */
    private fun answering(vararg answers: Answer): MockEngine {
        val next = answers.iterator()
        return MockEngine { request ->
            requests += request
            next.next()(this)
        }
    }

    private fun List<HttpRequestData>.paths() = map { it.url.encodedPath }

    private suspend fun HttpRequestData.text() = body.toByteArray().decodeToString()

    private companion object {
        val BUSY = ApiResult.Rejected(listOf(ApiError("E-100004", "_root")))
        val REFUSED = ApiResult.Rejected(listOf(ApiError("E-110012", "_root")))
        val SIGN_OUT_WITH_REFRESH = listOf("/auth/sign-out", "/auth/refresh-token", "/auth/sign-out")
        val DONE = ApiResult.Success(Unit)
        val SIGNED_OUT: Answer = { respond("""{"result":null}""") }
        val NOT_SIGNED_IN: Answer = { respond(errorBody("E-110006"), HttpStatusCode.Unauthorized) }
        val REFRESH_REFUSED: Answer = { respond(errorBody("E-110012"), HttpStatusCode.Unauthorized) }

        fun errorBody(code: String) = """{"errors":[{"code":"$code","field":"_root","message":"No."}]}"""
    }
}

private typealias Answer = MockRequestHandleScope.() -> HttpResponseData
