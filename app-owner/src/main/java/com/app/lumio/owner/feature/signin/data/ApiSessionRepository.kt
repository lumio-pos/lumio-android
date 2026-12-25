package com.app.lumio.owner.feature.signin.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.LumioApi
import com.app.lumio.network.isRejectedWith
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.feature.signin.domain.SignInResult
import com.app.lumio.owner.feature.signin.domain.SignOutResult

class ApiSessionRepository(private val api: LumioApi) : SessionRepository {
    override val signedIn = api.signedIn

    override val endedByApi get() = api.sessionEndedByApi

    override suspend fun signIn(email: String, password: String) =
        api.createAppSession(email, password).toSignInResult()

    override suspend fun signOut() = api.deleteSession().toSignOutResult()
}

internal fun ApiResult<Unit>.toSignInResult(): SignInResult {
    val retryAfter = (this as? ApiResult.Rejected)?.retryAfter
    return when {
        this is ApiResult.Success -> SignInResult.SignedIn
        this is ApiResult.NoConnection -> SignInResult.NoConnection
        isRejectedWith(WRONG_CREDENTIALS) -> SignInResult.Refused
        isRejectedWith(TOO_MANY_REQUESTS) && retryAfter != null -> SignInResult.TooManyAttempts(retryAfter)
        else -> SignInResult.NoAnswer
    }
}

internal fun ApiResult<Unit>.toSignOutResult(): SignOutResult = when (this) {
    is ApiResult.Success -> SignOutResult.SignedOut
    is ApiResult.NoConnection -> SignOutResult.NoConnection
    is ApiResult.Failure -> SignOutResult.NoAnswer
}

private const val WRONG_CREDENTIALS = "E-110005"
private const val TOO_MANY_REQUESTS = "E-100007"
