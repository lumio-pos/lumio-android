package com.app.lumio.owner.feature.account.ui

import com.app.lumio.owner.feature.account.domain.Account
import com.app.lumio.owner.feature.account.domain.AccountRepository
import com.app.lumio.owner.feature.account.domain.AccountResult
import com.app.lumio.owner.feature.account.domain.Role
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.feature.signin.domain.SignInResult
import com.app.lumio.owner.shared.connection.Connection
import com.app.lumio.owner.shared.stale.StaleReason
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountViewModelTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val accounts = FakeAccounts()
    private val connection = FakeConnection()
    private val session = FakeSession()
    private var time = MORNING
    private val pauses = mutableListOf<Duration>()
    private val pauseEnds = Channel<Unit>(Channel.UNLIMITED)
    private val viewModel = viewModel()

    @After
    fun stop() = scope.cancel()

    @Test
    fun `the page loads until the account is there`() {
        follow()
        assertEquals(AccountState.Loading, viewModel.state)

        answer(LOADED)

        assertEquals(AccountState.Loaded(ACCOUNT, readAt = MORNING, now = MORNING, stale = null), viewModel.state)
    }

    @Test
    fun `without data a failure shows as one`() {
        for (failure in listOf(AccountResult.NoConnection, AccountResult.Failed())) {
            val fresh = viewModel()
            val shown = scope.launch { fresh.follow() }
            answer(failure)
            assertEquals(AccountState.Failed, fresh.state)
            assertEquals("the page has a button for it", emptyList<Duration>(), pauses)
            shown.cancel()
        }
    }

    @Test
    fun `a start without a connection loads by itself once it is back`() {
        connection.online.value = false
        follow()
        assertEquals(AccountState.Failed, viewModel.state)
        viewModel.retry()
        assertEquals(AccountState.Failed, viewModel.state)
        assertEquals("offline nothing is sent", 0, accounts.requests.size)

        connection.online.value = true
        answer(LOADED)

        assertEquals(AccountState.Loaded(ACCOUNT, MORNING, MORNING, stale = null), viewModel.state)
    }

    @Test
    fun `data stays while offline and is new again once the connection is back`() {
        follow()
        answer(LOADED)

        time = NOON
        connection.online.value = false
        assertEquals(1, accounts.requests.size)
        assertEquals(AccountState.Loaded(ACCOUNT, MORNING, NOON, StaleReason.Offline), viewModel.state)

        connection.online.value = true
        assertEquals(AccountState.Loaded(ACCOUNT, MORNING, NOON, StaleReason.Offline), viewModel.state)
        time = EVENING
        answer(LOADED)
        assertEquals(AccountState.Loaded(ACCOUNT, EVENING, EVENING, stale = null), viewModel.state)
    }

    @Test
    fun `a failed reload keeps the data and says why it is old`() {
        val reasons = mapOf(
            AccountResult.NoConnection to StaleReason.Offline,
            AccountResult.Failed() to StaleReason.NoAnswer,
        )
        var shown = follow()
        answer(LOADED)

        for ((failure, reason) in reasons) {
            // The app goes to the background and comes back.
            shown.cancel()
            shown = follow()
            answer(failure)
            assertEquals(AccountState.Loaded(ACCOUNT, MORNING, MORNING, reason), viewModel.state)
        }
    }

    @Test
    fun `each return to the page loads again`() {
        follow().cancel()
        assertEquals(1, accounts.requests.size)

        follow()

        assertEquals(2, accounts.requests.size)
    }

    @Test
    fun `a failed reload tries again with growing pauses until it succeeds`() {
        follow()
        answer(LOADED)
        connection.online.value = false
        connection.online.value = true

        answer(AccountResult.Failed(retryAfter = 30.seconds))
        for (failure in listOf(AccountResult.NoConnection, AccountResult.Failed())) {
            pauseEnds.trySend(Unit)
            answer(failure)
        }
        assertEquals(listOf(30, 4, 8).map { it.seconds }, pauses)
        assertEquals(AccountState.Loaded(ACCOUNT, MORNING, MORNING, StaleReason.NoAnswer), viewModel.state)

        time = NOON
        pauseEnds.trySend(Unit)
        answer(LOADED)
        assertEquals(AccountState.Loaded(ACCOUNT, NOON, NOON, stale = null), viewModel.state)
        assertEquals(3, pauses.size)
    }

    @Test
    fun `nothing is tried again offline or while the page is away`() {
        var shown = follow()
        answer(LOADED)
        val waysOut = listOf({ shown.cancel() }, { connection.online.value = false })
        for (leave in waysOut) {
            shown.cancel()
            shown = follow()
            answer(AccountResult.Failed())
            leave()
            val sent = accounts.requests.size

            pauseEnds.trySend(Unit)

            assertEquals(sent, accounts.requests.size)
            assertTrue("nobody waits", pauseEnds.tryReceive().isSuccess)
        }
    }

    @Test
    fun `the late answer of an older load is dropped`() {
        follow()
        val older = accounts.requests.last()
        connection.online.value = false

        older.complete(LOADED)

        assertEquals(AccountState.Failed, viewModel.state)
    }

    @Test
    fun `a double tap on retry sends one request`() {
        follow()
        answer(AccountResult.Failed())

        viewModel.retry()
        viewModel.retry()
        assertEquals(AccountState.Loading, viewModel.state)
        assertEquals(2, accounts.requests.size)

        answer(LOADED)
        assertEquals(AccountState.Loaded(ACCOUNT, MORNING, MORNING, stale = null), viewModel.state)
        viewModel.retry()
        assertEquals(2, accounts.requests.size)
    }

    @Test
    fun `signing out does not wait for the account`() {
        follow()

        viewModel.signOut()

        assertEquals(1, session.signOuts)
    }

    private fun viewModel() = AccountViewModel(accounts, connection, session, now = { time }, scope = scope) {
        pauses += it
        pauseEnds.receive()
    }

    private fun follow() = scope.launch { viewModel.follow() }

    private fun answer(result: AccountResult) {
        accounts.requests.last().complete(result)
    }

    private class FakeAccounts : AccountRepository {
        val requests = mutableListOf<CompletableDeferred<AccountResult>>()

        override suspend fun load(): AccountResult =
            CompletableDeferred<AccountResult>().also { requests += it }.await()
    }

    private class FakeConnection : Connection {
        override val online = MutableStateFlow(true)

        override fun isOnline() = online.value
    }

    private class FakeSession : SessionRepository {
        var signOuts = 0

        override val signedIn = flowOf(true)
        override val endedByApi = false

        override suspend fun signIn(email: String, password: String) = SignInResult.SignedIn

        override suspend fun signOut() {
            signOuts++
        }
    }

    private companion object {
        val MORNING: Instant = Instant.parse("2026-12-20T01:00:00Z")
        val NOON: Instant = Instant.parse("2026-12-20T05:00:00Z")
        val EVENING: Instant = Instant.parse("2026-12-20T11:00:00Z")
        val ACCOUNT = Account(
            businessName = "Kedai Kopi Senja",
            email = "dewi@kedaikopisenja.example",
            role = Role.Owner,
            outletCount = 4,
            subscription = null,
            managesBilling = true,
        )
        val LOADED = AccountResult.Loaded(ACCOUNT)
    }
}
