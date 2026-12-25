package com.app.lumio.owner.feature.signin.data

import com.app.lumio.network.ApiResult
import com.app.lumio.owner.feature.signin.domain.SignOutResult
import com.app.lumio.owner.rejected
import org.junit.Assert.assertEquals
import org.junit.Test

/** The answers of `deleteSession` in the contract of the API. */
class SignOutResultTest {
    @Test
    fun `only a success signs the user out`() {
        val answers = mapOf(
            ApiResult.Success(Unit) to SignOutResult.SignedOut,
            ApiResult.NoConnection to SignOutResult.NoConnection,
            ApiResult.NoAnswer to SignOutResult.NoAnswer,
            rejected("E-100004") to SignOutResult.NoAnswer,
            ApiResult.Unreadable(502) to SignOutResult.NoAnswer,
        )

        for ((answer, result) in answers) assertEquals("$answer", result, answer.toSignOutResult())
    }
}
