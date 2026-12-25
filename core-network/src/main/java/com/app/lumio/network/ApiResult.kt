package com.app.lumio.network

import kotlin.time.Duration
import kotlinx.serialization.Serializable

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>

    sealed interface Failure : ApiResult<Nothing>

    /** The API refused the request. [retryAfter] is there when it says how long to wait before the next try. */
    data class Rejected(val errors: List<ApiError>, val retryAfter: Duration? = null) : Failure

    /** Nobody is signed in, or the session has ended. */
    data object SignedOut : Failure

    /** The device could not connect, so the API did not get the request. */
    data object NoConnection : Failure

    /** No complete answer came back, or a stream broke. The API may have carried out the request. */
    data object NoAnswer : Failure

    /**
     * The answer does not follow the contract. A proxy in front of the API can answer by itself,
     * so only [status] says what happened.
     */
    data class Unreadable(val status: Int) : Failure
}

/** [field] is `_root` when no single field is at fault. */
@Serializable
data class ApiError(val code: String, val field: String)

/** The role of the user does not have the permission that the route needs. */
const val NO_PERMISSION = "E-110011"

fun ApiResult<*>.isRejectedWith(code: String) =
    this is ApiResult.Rejected && errors.any { it.code == code }

/** How long the API asks to wait before the next try. Zero when it does not say. */
val ApiResult<*>.askedPause: Duration
    get() = (this as? ApiResult.Rejected)?.retryAfter ?: Duration.ZERO
