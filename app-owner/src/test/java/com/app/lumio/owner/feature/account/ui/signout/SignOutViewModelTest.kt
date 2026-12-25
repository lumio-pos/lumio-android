package com.app.lumio.owner.feature.account.ui.signout

import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.feature.signin.domain.SignInResult
import com.app.lumio.owner.feature.signin.domain.SignOutResult
import com.app.lumio.owner.shared.connection.Connection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SignOutViewModelTest {
    private val session = FakeSession()
    private val connection = FakeConnection()
    private val viewModel = SignOutViewModel(session, connection, CoroutineScope(Dispatchers.Unconfined))

    @Test
    fun `the question comes first, offline too, and sends nothing`() {
        for (online in listOf(true, false)) {
            connection.online.value = online
            assertNull(viewModel.state)

            viewModel.ask()

            assertEquals(SignOutState(SignOutStep.Confirm), viewModel.state)
            viewModel.dismiss()
        }
        assertNull(viewModel.state)
        assertEquals(0, session.requests.size)
    }

    @Test
    fun `without a dialog nothing is sent`() {
        viewModel.confirm()

        assertNull(viewModel.state)
        assertEquals(0, session.requests.size)
    }

    @Test
    fun `while the sign-out runs, no tap changes anything`() {
        viewModel.ask()
        viewModel.confirm()

        viewModel.confirm()
        viewModel.ask()
        viewModel.dismiss()

        assertEquals(SignOutState(SignOutStep.Confirm, loading = true), viewModel.state)
        assertEquals(1, session.requests.size)
    }

    @Test
    fun `after the sign-out the dialog stays as it is until the screen goes`() {
        viewModel.ask()
        viewModel.confirm()

        answer(SignOutResult.SignedOut)

        assertEquals(SignOutState(SignOutStep.Confirm, loading = true), viewModel.state)
    }

    @Test
    fun `a failure says why, and the phone knows best whether it is offline`() {
        val cases = listOf(
            Triple(SignOutResult.NoConnection, false, SignOutStep.Offline),
            Triple(SignOutResult.NoConnection, true, SignOutStep.Offline),
            Triple(SignOutResult.NoAnswer, false, SignOutStep.Offline),
            Triple(SignOutResult.NoAnswer, true, SignOutStep.NoAnswer),
        )
        for ((result, online, step) in cases) {
            connection.online.value = true
            viewModel.ask()
            viewModel.confirm()

            connection.online.value = online
            answer(result)

            assertEquals("$result, online: $online", SignOutState(step, failures = 1), viewModel.state)
            viewModel.dismiss()
            assertNull(viewModel.state)
        }
    }

    @Test
    fun `trying again sends without asking, keeps the text and counts the failures`() {
        connection.online.value = false
        viewModel.ask()
        viewModel.confirm()
        answer(SignOutResult.NoConnection)

        viewModel.ask()
        assertEquals(SignOutState(SignOutStep.Offline, failures = 1), viewModel.state)
        viewModel.confirm()

        assertEquals("the phone may be wrong about the connection", 2, session.requests.size)
        assertEquals(SignOutState(SignOutStep.Offline, loading = true, failures = 1), viewModel.state)

        answer(SignOutResult.NoConnection)
        assertEquals(SignOutState(SignOutStep.Offline, failures = 2), viewModel.state)
    }

    private fun answer(result: SignOutResult) {
        session.requests.last().complete(result)
    }

    private class FakeSession : SessionRepository {
        val requests = mutableListOf<CompletableDeferred<SignOutResult>>()

        override val signedIn = flowOf(true)
        override val endedByApi = false

        override suspend fun signIn(email: String, password: String) = SignInResult.SignedIn

        override suspend fun signOut(): SignOutResult =
            CompletableDeferred<SignOutResult>().also { requests += it }.await()
    }

    private class FakeConnection : Connection {
        override val online = MutableStateFlow(true)

        override fun isOnline() = online.value
    }
}
