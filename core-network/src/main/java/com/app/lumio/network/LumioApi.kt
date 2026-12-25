package com.app.lumio.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.timeout
import io.ktor.client.request.accept
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.prepareGet
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.content.ChannelWriterContent
import io.ktor.http.content.OutgoingContent
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readLine
import io.ktor.utils.io.writeFully
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

/** An app keeps one instance, because each one has its own threads and nothing closes them. */
class LumioApi internal constructor(
    engine: HttpClientEngine,
    storage: TokenStorage,
    baseUrl: String = "https://api.lumiopos.com",
    requestTimeout: Duration = 30.seconds,
    private val streamSilence: Duration = 40.seconds,
    private val signOutPatience: Duration = 20.seconds,
) {
    constructor(storage: TokenStorage) : this(OkHttp.create(), storage)

    private val json = Json { ignoreUnknownKeys = true }

    private val client = HttpClient(engine) {
        install(HttpTimeout) {
            requestTimeoutMillis = requestTimeout.inWholeMilliseconds
            // No socket timeout here. OkHttp drops a dead HTTP/2 connection only after its own read
            // timeout of 10 seconds. Without it, every later call would use that connection again.
        }
        defaultRequest { url(baseUrl) }
    }

    private val session = AppSession(storage) { post("/auth/refresh-token", jsonOf(it)) }

    /** Starts with what the device has stored. Turns false when the user signs out or the session ends. */
    val signedIn: Flow<Boolean> = session.signedIn

    /** True after the API ended the session, until the next sign-in or the next start of the app. */
    val sessionEndedByApi: Boolean get() = session.endedByApi

    /**
     * Signs in to the owner app. The API answers `E-110005` for a wrong email, a wrong password and
     * a locked account alike.
     */
    suspend fun createAppSession(email: String, password: String): ApiResult<Unit> =
        post<AppTokens>("/auth/app/sign-in", jsonOf(AppSessionCreate(email, password))).map { session.start(it) }

    /**
     * Signs out of the owner app, first at the API and then on the device. After a failure the user
     * is still signed in and can try again, also when the API ended the session and its answer got lost.
     */
    suspend fun deleteSession(): ApiResult<Unit> = withContext(NonCancellable) {
        val signIn = session.current() ?: return@withContext ApiResult.Success(Unit)
        signIn.isSigningOut = true
        // A refresh inside it can take minutes. It goes on after this time and stores its tokens for the next try.
        val result = withTimeoutOrNull(signOutPatience) {
            signIn.authorized { post<Unit?>("/auth/sign-out", sentOnce(byteArrayOf()), it) }
        } ?: ApiResult.NoAnswer
        // The session is over too when the API refuses a new token, or when a refresh found its end meanwhile.
        val isOver = result !is ApiResult.Failure || result.isRejectedWith(NOT_SIGNED_IN) ||
            session.current() !== signIn
        if (isOver) {
            signIn.end()
            ApiResult.Success(Unit)
        } else {
            signIn.isSigningOut = false
            result
        }
    }

    internal suspend fun <T> get(path: String, result: KSerializer<T>): ApiResult<T> {
        val signIn = session.current() ?: return ApiResult.SignedOut
        return signIn.getBody(path, SuccessBody.serializer(result)).map { it.result }
    }

    /**
     * Reads every page of an offset list. All pages belong to one sign-in, so no list mixes two
     * accounts. When the list changes between two pages, a row can be missing.
     */
    internal suspend fun <T> getAll(
        path: String,
        row: KSerializer<T>,
        key: (T) -> Any,
        vararg query: Pair<String, String>,
    ): ApiResult<List<T>> {
        val signIn = session.current() ?: return ApiResult.SignedOut
        val rows = mutableListOf<T>()
        var page = 1
        while (true) {
            val result = signIn.getBody(
                path,
                PageBody.serializer(row),
                *query,
                "page" to page.toString(),
                "pageSize" to PAGE_SIZE.toString(),
            )
            when (result) {
                is ApiResult.Failure -> return result
                is ApiResult.Success -> {
                    val body = result.value
                    rows += body.result
                    if (body.result.isEmpty() || page * PAGE_SIZE >= body.meta.total) {
                        return ApiResult.Success(rows.distinctBy(key))
                    }
                }
            }
            page++
        }
    }

    /** Reads one page of a cursor list. The caller asks for the next one. A null value is left out of the query. */
    internal suspend fun <T> getPage(
        path: String,
        row: KSerializer<T>,
        vararg query: Pair<String, String?>,
    ): ApiResult<Page<T>> {
        val signIn = session.current() ?: return ApiResult.SignedOut
        return signIn.getBody(path, CursorBody.serializer(row), *query).map { Page(it.result, it.meta.nextCursor) }
    }

    private suspend fun <T> AppSession.SignIn.getBody(
        path: String,
        body: KSerializer<T>,
        vararg query: Pair<String, String?>,
    ): ApiResult<T> = authorized { accessToken ->
        exchange {
            client.get(path) {
                bearerAuth(accessToken)
                for ((name, value) in query) parameter(name, value)
            }.read(body)
        }
    }

    /**
     * Holds one connection to a stream of server-sent events and hands over the data of each
     * [event]. A success means that the API ended the stream. A connection that breaks or falls
     * silent is no answer. It does not connect again by itself.
     */
    internal suspend fun <T> stream(
        path: String,
        event: String,
        data: KSerializer<T>,
        onEvent: suspend (T) -> Unit,
    ): ApiResult<Unit> {
        val signIn = session.current() ?: return ApiResult.SignedOut
        return signIn.authorized { accessToken ->
            exchange {
                client.prepareGet(path) {
                    bearerAuth(accessToken)
                    accept(ContentType.Text.EventStream)
                    timeout {
                        requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                        // The API sends a comment every 15 seconds. The read timeout of OkHttp is shorter.
                        socketTimeoutMillis = streamSilence.inWholeMilliseconds
                    }
                }.execute { it.readEvents(event, data, onEvent) }
            }
        }
    }

    private suspend fun <T> HttpResponse.readEvents(
        event: String,
        data: KSerializer<T>,
        onEvent: suspend (T) -> Unit,
    ): ApiResult<Unit> {
        if (!status.isSuccess()) return refusal()
        // Not contentType(), because it throws when the header is malformed.
        if (headers[HttpHeaders.ContentType]?.startsWith("text/event-stream") != true) {
            return ApiResult.Unreadable(status.value)
        }
        val channel = bodyAsChannel()
        while (true) {
            val next = channel.readEvent()
            if (next == null) {
                // When the connection breaks at the wrong moment, readLine returns null and does not throw.
                channel.closedCause?.let { throw it }
                return ApiResult.Success(Unit)
            }
            if (next.name != event) continue
            when (val body = decode(data, next.data)) {
                is ApiResult.Success -> onEvent(body.value)
                is ApiResult.Failure -> return body
            }
        }
    }

    /** Sends a request with the access token, and once more with a new one when it has expired. */
    private suspend fun <T> AppSession.SignIn.authorized(
        send: suspend (accessToken: String) -> ApiResult<T>,
    ): ApiResult<T> {
        val tokens = tokens()
        val result = send(tokens.accessToken)
        if (!result.isRejectedWith(NOT_SIGNED_IN)) return result
        return when (val refreshed = refresh(tokens)) {
            is ApiResult.Success -> send(refreshed.value.accessToken)
            is ApiResult.Failure -> refreshed
        }
    }

    private suspend inline fun <reified T> post(
        path: String,
        body: OutgoingContent,
        accessToken: String? = null,
    ): ApiResult<T> = exchange {
        client.post(path) {
            accessToken?.let { bearerAuth(it) }
            setBody(body)
        }.read(serializer<SuccessBody<T>>())
    }.map { it.result }

    /** Says why no complete answer came back when [send] throws. */
    private suspend fun <T> exchange(send: suspend () -> ApiResult<T>): ApiResult<T> =
        withContext(Dispatchers.Default) {
            try {
                send()
            } catch (e: Exception) {
                // Not only an IOException: a broken answer makes Ktor throw other types too.
                ensureActive()
                when (e) {
                    is ConnectException, is NoRouteToHostException, is UnknownHostException -> ApiResult.NoConnection
                    else -> ApiResult.NoAnswer
                }
            }
        }

    private suspend fun <T> HttpResponse.read(body: KSerializer<T>): ApiResult<T> =
        if (status.isSuccess()) decode(body, bodyAsBytes().decodeToString()) else refusal()

    private suspend fun HttpResponse.refusal(): ApiResult.Failure =
        when (val body = decode(ErrorBody.serializer(), bodyAsBytes().decodeToString())) {
            is ApiResult.Success -> {
                val retryAfter = body.value.meta.retryAfterSeconds ?: headers[HttpHeaders.RetryAfter]?.toIntOrNull()
                ApiResult.Rejected(body.value.errors, retryAfter?.seconds)
            }
            is ApiResult.Failure -> body
        }

    private fun <T> HttpResponse.decode(body: KSerializer<T>, answer: String): ApiResult<T> =
        try {
            ApiResult.Success(json.decodeFromString(body, answer))
        } catch (_: IllegalArgumentException) {
            ApiResult.Unreadable(status.value)
        }

    private inline fun <reified T> jsonOf(value: T) =
        sentOnce(json.encodeToString(value).encodeToByteArray(), ContentType.Application.Json)

    /**
     * A body that OkHttp cannot read twice. OkHttp sends any other body again when a reused
     * connection drops, although the API may have carried out the first request.
     */
    private fun sentOnce(content: ByteArray, type: ContentType? = null) = ChannelWriterContent(
        body = { writeFully(content) },
        contentType = type,
        contentLength = content.size.toLong(),
    )
}

/** [nextCursor] is null on the last page. */
class Page<T>(val rows: List<T>, val nextCursor: String?)

private const val NOT_SIGNED_IN = "E-110006"

/** The most rows the API puts on a page. */
private const val PAGE_SIZE = 200

internal inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(value))
    is ApiResult.Failure -> this
}

private class ServerSentEvent(val name: String?, val data: String)

/** Returns null at the end of the stream. An event that the end cuts off is dropped. */
private suspend fun ByteReadChannel.readEvent(): ServerSentEvent? {
    var name: String? = null
    val data = mutableListOf<String>()
    while (true) {
        val line = readLine() ?: return null
        val value = line.substringAfter(':', "").removePrefix(" ")
        when (line.substringBefore(':')) {
            "event" -> name = value
            "data" -> data += value
            // A line that starts with a colon is a comment, so only an empty line ends the event.
            "" -> if (line.isEmpty()) return ServerSentEvent(name, data.joinToString("\n"))
        }
    }
}

@Serializable
private class SuccessBody<T>(val result: T)

@Serializable
private class ErrorBody(val errors: List<ApiError>, val meta: ErrorMeta = ErrorMeta())

@Serializable
private class ErrorMeta(val retryAfterSeconds: Int? = null)

@Serializable
private class PageBody<T>(val result: List<T>, val meta: PageMeta)

@Serializable
private class PageMeta(val total: Int)

@Serializable
private class CursorBody<T>(val result: List<T>, val meta: CursorMeta)

@Serializable
private class CursorMeta(val nextCursor: String? = null)
