package com.app.lumio.owner.feature.account.ui.signout

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.feature.signin.domain.SignOutResult
import com.app.lumio.owner.shared.connection.Connection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** The question, or why the last try failed. */
enum class SignOutStep { Confirm, Offline, NoAnswer }

/** While [loading], the [step] stays, so that the texts do not jump. [failures] counts the tries that failed. */
data class SignOutState(val step: SignOutStep, val loading: Boolean = false, val failures: Int = 0)

class SignOutViewModel(
    private val session: SessionRepository,
    private val connection: Connection,
    scope: CoroutineScope = MainScope(),
) : ViewModel(scope) {
    /** Null while no dialog shows. */
    var state by mutableStateOf<SignOutState?>(null)
        private set

    fun ask() {
        if (state == null) state = SignOutState(SignOutStep.Confirm)
    }

    /** Sends without asking [connection] first, because a wrong "offline" of the phone would lock the owner in. */
    fun confirm() {
        val shown = state
        if (shown == null || shown.loading) return
        state = shown.copy(loading = true)
        viewModelScope.launch {
            val failure = when (session.signOut()) {
                // The screen goes away, so the dialog stays as it is until then.
                SignOutResult.SignedOut -> return@launch
                SignOutResult.NoConnection -> SignOutStep.Offline
                SignOutResult.NoAnswer -> if (connection.isOnline()) SignOutStep.NoAnswer else SignOutStep.Offline
            }
            state = SignOutState(failure, failures = shown.failures + 1)
        }
    }

    fun dismiss() {
        if (state?.loading != true) state = null
    }
}
