package com.app.lumio.owner.feature.account.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.Tenant
import com.app.lumio.owner.feature.account.domain.Account
import com.app.lumio.owner.feature.account.domain.AccountResult
import com.app.lumio.owner.feature.account.domain.Role
import com.app.lumio.owner.feature.signin.domain.AccessRefresh
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import com.app.lumio.owner.feature.signin.domain.Profile
import com.app.lumio.owner.rejected
import com.app.lumio.owner.shared.subscription.Subscription
import java.time.LocalDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class ApiAccountRepositoryTest {
    private var tenant: ApiResult<Tenant> = ApiResult.Success(Tenant("1", "Kedai Kopi Senja"))
    private val access = FakeAccess()
    private val accounts = ApiAccountRepository({ tenant }, access)

    @Test
    fun `the account joins the business with the answer of the session`() = runBlocking {
        val expected = Account(
            businessName = "Kedai Kopi Senja",
            email = "dewi@kedaikopisenja.example",
            role = Role.Owner,
            outletCount = 4,
            subscription = Subscription.Trial(LocalDate.of(2027, 1, 10)),
            managesBilling = true,
        )

        assertEquals(AccountResult.Loaded(expected), accounts.load())
    }

    @Test
    fun `only the exact names of the templates are translated`() = runBlocking {
        val roles = mapOf(
            "Owner" to Role.Owner,
            "Manager" to Role.Manager,
            "Cashier" to Role.Cashier,
            "Supervisor" to Role.Named("Supervisor"),
            "owner kedai" to Role.Named("owner kedai"),
            "manager" to Role.Named("manager"),
        )

        for ((name, role) in roles) {
            access.answer = access.answer.copy(role = name)
            assertEquals(role, loaded().role)
        }
    }

    @Test
    fun `every outlet of the user counts`() = runBlocking {
        for (count in 0..2) {
            access.answer = access.answer.copy(outletCount = count)
            assertEquals(count, loaded().outletCount)
        }
    }

    @Test
    fun `the permission says who manages the billing, not the role`() = runBlocking {
        access.answer = access.answer.copy(role = "Supervisor")
        assertEquals(true, loaded().managesBilling)

        access.answer = access.answer.copy(role = "Owner")
        access.permissions.value = setOf("sales.view")
        assertEquals(false, loaded().managesBilling)
    }

    @Test
    fun `an unknown subscription leaves the rest as it is`() = runBlocking {
        access.subscription.value = null

        assertEquals(null, loaded().subscription)
        assertEquals("Kedai Kopi Senja", loaded().businessName)
    }

    @Test
    fun `one request without a connection is enough for no connection`() = runBlocking {
        val business = tenant
        tenant = ApiResult.NoConnection
        for (refresh in listOf(AccessRefresh.Done, AccessRefresh.NoConnection, AccessRefresh.Failed())) {
            access.refresh = refresh
            assertEquals(AccountResult.NoConnection, accounts.load())
        }

        access.refresh = AccessRefresh.NoConnection
        for (answer in listOf(business, ApiResult.NoAnswer)) {
            tenant = answer
            assertEquals(AccountResult.NoConnection, accounts.load())
        }
    }

    @Test
    fun `every other failure of one request fails the load`() = runBlocking {
        access.refresh = AccessRefresh.Failed()
        assertEquals(AccountResult.Failed(), accounts.load())

        access.refresh = AccessRefresh.Done
        val failures = listOf(
            ApiResult.NoAnswer,
            ApiResult.SignedOut,
            ApiResult.Unreadable(524),
            rejected("E-100004"),
        )
        for (failure in failures) {
            tenant = failure
            assertEquals("$failure", AccountResult.Failed(), accounts.load())
        }
    }

    @Test
    fun `the longer pause that the API asks for counts`() = runBlocking {
        val business = tenant
        val pauses = listOf(
            Triple(rejected("E-100004", 30.seconds), AccessRefresh.Failed(10.seconds), 30.seconds),
            Triple(rejected("E-100004", 10.seconds), AccessRefresh.Failed(30.seconds), 30.seconds),
            Triple(rejected("E-100004", 10.seconds), AccessRefresh.Done, 10.seconds),
            Triple(business, AccessRefresh.Failed(10.seconds), 10.seconds),
            Triple(ApiResult.NoAnswer, AccessRefresh.Done, Duration.ZERO),
        )

        for ((answer, refresh, pause) in pauses) {
            tenant = answer
            access.refresh = refresh
            assertEquals(AccountResult.Failed(pause), accounts.load())
        }
    }

    @Test
    fun `a user who signed out in the meantime has no account`() = runBlocking {
        access.signedOut = true

        assertEquals(AccountResult.Failed(), accounts.load())
    }

    @Test
    fun `both requests run at once`() = runBlocking {
        val apiAnswers = CompletableDeferred<Unit>()
        val slow = ApiAccountRepository({ apiAnswers.await(); tenant }, access)

        val load = async { slow.load() }
        yield()
        yield()
        assertEquals(1, access.refreshes)

        apiAnswers.complete(Unit)
        assertEquals(Role.Owner, (load.await() as AccountResult.Loaded).account.role)
    }

    private suspend fun loaded() = (accounts.load() as AccountResult.Loaded).account

    private class FakeAccess : AccessRepository {
        var answer = Profile("dewi@kedaikopisenja.example", "Owner", outletCount = 4)
        var refresh: AccessRefresh = AccessRefresh.Done
        var signedOut = false
        var refreshes = 0

        override val permissions = MutableStateFlow<Set<String>?>(setOf("billing.view"))
        override val profile = MutableStateFlow<Profile?>(null)
        override val subscription =
            MutableStateFlow<Subscription?>(Subscription.Trial(LocalDate.of(2027, 1, 10)))

        override suspend fun load() = Unit

        override suspend fun refresh(): AccessRefresh {
            refreshes++
            if (refresh == AccessRefresh.Done && !signedOut) profile.value = answer
            return refresh
        }

        override suspend fun clear() = Unit
    }
}
