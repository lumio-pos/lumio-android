package com.app.lumio.owner.feature.signin.data

import com.app.lumio.network.ApiError
import com.app.lumio.network.ApiResult
import com.app.lumio.owner.feature.signin.domain.SignInResult
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Test

/** The answers of `createAppSession` in the contract of the API. */
class SignInResultTest {
    @Test
    fun `every answer of the API has a meaning for the user`() {
        val answers = mapOf(
            ApiResult.Success(Unit) to SignInResult.SignedIn,
            rejected("E-110005") to SignInResult.Refused,
            rejected("E-100007", retryAfter = 8.minutes) to SignInResult.TooManyAttempts(8.minutes),
            ApiResult.NoConnection to SignInResult.NoConnection,
            // Too many passwords are being checked at once, or the database is down.
            rejected("E-110009") to SignInResult.NoAnswer,
            rejected("E-100004") to SignInResult.NoAnswer,
            ApiResult.NoAnswer to SignInResult.NoAnswer,
            ApiResult.Unreadable(502) to SignInResult.NoAnswer,
        )

        for ((answer, result) in answers) assertEquals("$answer", result, answer.toSignInResult())
    }

    private fun rejected(code: String, retryAfter: Duration? = null) =
        ApiResult.Rejected(listOf(ApiError(code, "_root")), retryAfter)
}
