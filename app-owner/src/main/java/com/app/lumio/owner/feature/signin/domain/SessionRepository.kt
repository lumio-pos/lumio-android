package com.app.lumio.owner.feature.signin.domain

import kotlin.time.Duration
import kotlinx.coroutines.flow.Flow

/** The session of the one user who is signed in to the owner app. */
interface SessionRepository {
    /** Starts with what the device has stored. */
    val signedIn: Flow<Boolean>

    /** True after the API ended the session, until the next sign-in or the next start of the app. */
    val endedByApi: Boolean

    suspend fun signIn(email: String, password: String): SignInResult

    /** Needs a connection. The user stays signed in unless the result is [SignOutResult.SignedOut]. */
    suspend fun signOut(): SignOutResult
}

enum class SignOutResult {
    SignedOut,
    NoConnection,

    /** The API did not answer in time or has an outage. It may have ended the session all the same. */
    NoAnswer,
}

sealed interface SignInResult {
    data object SignedIn : SignInResult

    sealed interface Failure : SignInResult

    /** A wrong email, a wrong password and a locked account look the same, so that nobody can probe for accounts. */
    data object Refused : Failure

    data class TooManyAttempts(val retryAfter: Duration) : Failure

    data object NoConnection : Failure

    /** The API did not answer in time, is busy or has an outage. */
    data object NoAnswer : Failure
}
