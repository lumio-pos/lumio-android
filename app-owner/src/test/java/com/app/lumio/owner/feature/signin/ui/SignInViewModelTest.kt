package com.app.lumio.owner.feature.signin.ui

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.feature.signin.domain.SignInResult
import com.app.lumio.owner.feature.signin.domain.SignOutResult
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SignInViewModelTest {
    private val session = FakeSession()

    @Test
    fun `the button sends the email and the password once and waits`() {
        val viewModel = viewModel(email = " siti@warungsiti.example ", password = " kopi tubruk ")

        viewModel.signIn()
        viewModel.signIn()

        assertEquals(listOf("siti@warungsiti.example" to " kopi tubruk "), session.requests)
        assertEquals(SignInState(loading = true), viewModel.state)
    }

    @Test
    fun `the screen keeps waiting after a sign-in, until it goes away`() {
        val viewModel = viewModel()

        viewModel.signIn()
        session.answer.complete(SignInResult.SignedIn)

        assertEquals(SignInState(loading = true), viewModel.state)
    }

    @Test
    fun `fields that cannot be right are not sent`() {
        val emails = listOf("", "siti", "siti@", "siti@warungsiti", "@warungsiti.example", "siti @warungsiti.example")
        for (email in emails) {
            val viewModel = viewModel(email = email)
            viewModel.signIn()
            assertEquals(email, true to false, viewModel.emailInvalid to viewModel.passwordMissing)
        }
        val viewModel = viewModel(password = "")
        viewModel.signIn()

        assertEquals(false to true, viewModel.emailInvalid to viewModel.passwordMissing)
        assertEquals(emptyList<Any>(), session.requests)
    }

    @Test
    fun `the fields are checked at the first try, and from then on while the user types`() {
        val viewModel = viewModel(email = "siti", password = "")
        assertEquals(false to false, viewModel.emailInvalid to viewModel.passwordMissing)

        viewModel.signIn()
        assertEquals(true to true, viewModel.emailInvalid to viewModel.passwordMissing)

        viewModel.email.setTextAndPlaceCursorAtEnd("siti@warungsiti.example")
        assertEquals(false to true, viewModel.emailInvalid to viewModel.passwordMissing)

        viewModel.password.setTextAndPlaceCursorAtEnd("k")
        assertEquals(false to false, viewModel.emailInvalid to viewModel.passwordMissing)
    }

    @Test
    fun `the password has to be typed again after a refusal`() {
        for (failure in listOf(SignInResult.Refused, SignInResult.TooManyAttempts(8.minutes))) {
            assertAfter(failure, password = "")
        }
    }

    @Test
    fun `an undo does not bring a refused password back`() {
        for (failure in listOf(SignInResult.Refused, SignInResult.TooManyAttempts(8.minutes))) {
            session.answer = CompletableDeferred(failure)
            val viewModel = viewModel()

            viewModel.signIn()

            assertFalse("$failure", viewModel.password.undoState.canUndo)
        }
    }

    @Test
    fun `both fields stay when the API could not decide`() {
        for (failure in listOf(SignInResult.NoConnection, SignInResult.NoAnswer)) {
            assertAfter(failure, password = "kopi-tubruk-pagi")
        }
    }

    @Test
    fun `only a missing connection can be forgotten`() {
        for (failure in listOf(SignInResult.NoConnection, SignInResult.NoAnswer, SignInResult.Refused)) {
            session.answer = CompletableDeferred(failure)
            val viewModel = viewModel()
            viewModel.signIn()

            viewModel.forgetMissingConnection()

            assertEquals(failure.takeIf { it != SignInResult.NoConnection }, viewModel.state.failure)
        }
    }

    @Test
    fun `an ended session is told until the next try`() {
        session.endedByApi = true
        val viewModel = viewModel()
        assertEquals(SignInState(sessionEnded = true), viewModel.state)

        viewModel.signIn()
        session.answer.complete(SignInResult.Refused)

        assertEquals(SignInState(failure = SignInResult.Refused), viewModel.state)
    }

    private fun assertAfter(failure: SignInResult.Failure, password: String) {
        session.answer = CompletableDeferred(failure)
        val viewModel = viewModel()

        viewModel.signIn()

        assertEquals(SignInState(failure = failure), viewModel.state)
        assertEquals("siti@warungsiti.example", viewModel.email.text.toString())
        assertEquals("$failure", password, viewModel.password.text.toString())
        assertEquals(false, viewModel.passwordMissing)
    }

    private fun viewModel(email: String = "siti@warungsiti.example", password: String = "kopi-tubruk-pagi") =
        SignInViewModel(session, CoroutineScope(Dispatchers.Unconfined)).also {
            it.email.setTextAndPlaceCursorAtEnd(email)
            it.password.setTextAndPlaceCursorAtEnd(password)
        }

    private class FakeSession : SessionRepository {
        val requests = mutableListOf<Pair<String, String>>()
        var answer = CompletableDeferred<SignInResult>()

        override val signedIn = flowOf(false)
        override var endedByApi = false

        override suspend fun signIn(email: String, password: String): SignInResult {
            requests += email to password
            return answer.await()
        }

        override suspend fun signOut() = SignOutResult.SignedOut
    }
}
