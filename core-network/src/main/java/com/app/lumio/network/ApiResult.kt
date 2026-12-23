package com.app.lumio.network

import kotlinx.serialization.Serializable

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>

    sealed interface Failure : ApiResult<Nothing>

    /** The API refused the request. */
    data class Rejected(val errors: List<ApiError>) : Failure

    /** Nobody is signed in, or the session has ended. */
    data object SignedOut : Failure

    /** The device could not connect, so the API did not get the request. */
    data object NoConnection : Failure

    /** No complete answer came back. The API may have carried out the request. */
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
