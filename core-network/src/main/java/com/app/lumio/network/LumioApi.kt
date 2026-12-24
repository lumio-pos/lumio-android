package com.app.lumio.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.ContentType
import io.ktor.http.content.ChannelWriterContent
import io.ktor.http.content.OutgoingContent
import io.ktor.http.isSuccess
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** An app keeps one instance, because each one has its own threads and nothing closes them. */
class LumioApi internal constructor(
    engine: HttpClientEngine,
    storage: TokenStorage,
    baseUrl: String = "https://api.lumiopos.com",
    requestTimeout: Duration = 30.seconds,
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
        when (val result = post<AppTokens>("/auth/app/sign-in", jsonOf(AppSessionCreate(email, password)))) {
            is ApiResult.Success -> ApiResult.Success(session.start(result.value))
            is ApiResult.Failure -> result
        }

    /**
     * Signs out of the owner app. The device forgets the tokens first, so [signedIn] turns false at
     * once. When the API cannot be reached, the session there ends by itself after at most 30 days.
     */
    suspend fun deleteSession() {
        withContext(NonCancellable) {
            session.end()?.authorized { post<Unit?>("/auth/sign-out", sentOnce(byteArrayOf()), it) }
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
    ): ApiResult<T> =
        withContext(Dispatchers.Default) {
            val (status, answer) = try {
                val response = client.post(path) {
                    accessToken?.let { bearerAuth(it) }
                    setBody(body)
                }
                response.status to response.bodyAsBytes().decodeToString()
            } catch (e: Exception) {
                // Not only an IOException: a broken answer makes Ktor throw other types too.
                ensureActive()
                return@withContext when (e) {
                    is ConnectException, is NoRouteToHostException, is UnknownHostException -> ApiResult.NoConnection
                    else -> ApiResult.NoAnswer
                }
            }
            try {
                if (status.isSuccess()) {
                    ApiResult.Success(json.decodeFromString<SuccessBody<T>>(answer).result)
                } else {
                    val body = json.decodeFromString<ErrorBody>(answer)
                    ApiResult.Rejected(body.errors, body.meta.retryAfterSeconds?.seconds)
                }
            } catch (_: IllegalArgumentException) {
                ApiResult.Unreadable(status.value)
            }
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

private const val NOT_SIGNED_IN = "E-110006"

@Serializable
private class SuccessBody<T>(val result: T)

@Serializable
private class ErrorBody(val errors: List<ApiError>, val meta: ErrorMeta = ErrorMeta())

@Serializable
private class ErrorMeta(val retryAfterSeconds: Int? = null)
