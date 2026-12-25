package com.app.lumio.owner.feature.signin.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.feature.signin.domain.SignInResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

data class SignInState(
    val fieldsChecked: Boolean = false,
    val loading: Boolean = false,
    val sessionEnded: Boolean = false,
    val failure: SignInResult.Failure? = null,
)

class SignInViewModel(
    private val session: SessionRepository,
    scope: CoroutineScope = MainScope(),
) : ViewModel(scope) {
    // Not in the saved state of the screen, because Android writes that to the disk.
    val email = TextFieldState()
    val password = TextFieldState()

    var state by mutableStateOf(SignInState(sessionEnded = session.endedByApi))
        private set

    // They follow the fields, so an error goes away as soon as its field is right.
    val emailInvalid by derivedStateOf { state.fieldsChecked && !EMAIL.matches(email.text.trim()) }
    val passwordMissing by derivedStateOf { state.fieldsChecked && password.text.isEmpty() }

    fun signIn() {
        if (state.loading) return
        state = SignInState(fieldsChecked = true)
        if (emailInvalid || passwordMissing) return
        state = SignInState(loading = true)
        viewModelScope.launch {
            val result = session.signIn(email.text.trim().toString(), password.text.toString())
            // After a sign-in the screen goes away, so it stays as it is until then.
            if (result !is SignInResult.Failure) return@launch
            if (result is SignInResult.Refused || result is SignInResult.TooManyAttempts) {
                password.clearText()
                // Ctrl+Z on a hardware keyboard would bring the password back, and the eye would show it.
                password.undoState.clearHistory()
            }
            state = SignInState(failure = result)
        }
    }

    fun forgetMissingConnection() {
        if (state.failure == SignInResult.NoConnection) state = SignInState()
    }
}

/** Looser than the API, which has the last word. The back office checks the same. */
private val EMAIL = Regex("""[^\s@]+@[^\s@]+\.[^\s@]+""")
