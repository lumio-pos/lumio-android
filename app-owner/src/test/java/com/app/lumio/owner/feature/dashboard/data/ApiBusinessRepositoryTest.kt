package com.app.lumio.owner.feature.dashboard.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.Tenant
import com.app.lumio.owner.rejected
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApiBusinessRepositoryTest {
    @Test
    fun `the name is the one of the tenant`() {
        assertEquals("Kedai Kopi Senja", name(ApiResult.Success(Tenant("1", "Kedai Kopi Senja"))))
    }

    @Test
    fun `no failure gives a name`() {
        val failures = listOf(
            ApiResult.NoConnection,
            ApiResult.NoAnswer,
            ApiResult.SignedOut,
            ApiResult.Unreadable(502),
            rejected("E-100004"),
        )
        for (failure in failures) assertNull("$failure", name(failure))
    }

    private fun name(answer: ApiResult<Tenant>) = runBlocking { ApiBusinessRepository { answer }.name() }
}
