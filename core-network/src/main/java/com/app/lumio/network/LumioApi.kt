package com.app.lumio.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.ContentType
import io.ktor.http.content.ChannelWriterContent
import io.ktor.http.isSuccess
import io.ktor.utils.io.writeFully
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** An app keeps one instance, because each one has its own threads and nothing closes them. */
class LumioApi internal constructor(
    engine: HttpClientEngine,
    baseUrl: String = "https://api.lumiopos.com",
    requestTimeout: Duration = 30.seconds,
) {
    constructor() : this(OkHttp.create())

    private val json = Json { ignoreUnknownKeys = true }

    private val client = HttpClient(engine) {
        install(HttpTimeout) {
            requestTimeoutMillis = requestTimeout.inWholeMilliseconds
            // No socket timeout here. OkHttp drops a dead HTTP/2 connection only after its own read
            // timeout of 10 seconds. Without it, every later call would use that connection again.
        }
        defaultRequest { url(baseUrl) }
    }

    /**
     * Signs in to the owner app. The API answers `E-110005` for a wrong email, a wrong password and
     * a locked account alike.
     */
    suspend fun createAppSession(email: String, password: String): ApiResult<AppTokens> =
        post("/auth/app/sign-in", AppSessionCreate(email, password))

    private suspend inline fun <reified B, reified T> post(path: String, body: B): ApiResult<T> =
        withContext(Dispatchers.Default) {
            val content = json.encodeToString(body).encodeToByteArray()
            val (status, answer) = try {
                val response = client.post(path) { setBody(sentOnce(content)) }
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
                    ApiResult.Rejected(json.decodeFromString<ErrorBody>(answer).errors)
                }
            } catch (_: IllegalArgumentException) {
                ApiResult.Unreadable(status.value)
            }
        }

    /**
     * A body that OkHttp cannot read twice. OkHttp sends any other body again when a reused
     * connection drops, although the API may have carried out the first request.
     */
    private fun sentOnce(json: ByteArray) = ChannelWriterContent(
        body = { writeFully(json) },
        contentType = ContentType.Application.Json,
        contentLength = json.size.toLong(),
    )
}

@Serializable
private class SuccessBody<T>(val result: T)

@Serializable
private class ErrorBody(val errors: List<ApiError>)
