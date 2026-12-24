package com.app.lumio.owner.feature.account.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.lumio.owner.feature.account.domain.Account
import com.app.lumio.owner.feature.account.domain.AccountRepository
import com.app.lumio.owner.feature.account.domain.AccountResult
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.shared.connection.Connection
import com.app.lumio.owner.shared.connection.retryWithPauses
import com.app.lumio.owner.shared.stale.StaleReason
import java.time.Instant
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

sealed interface AccountState {
    data object Loading : AccountState

    data object Failed : AccountState

    /** [readAt] is when [account] came from the API, and [now] is when the page last got it or found that it cannot. */
    data class Loaded(
        val account: Account,
        val readAt: Instant,
        val now: Instant,
        val stale: StaleReason?,
    ) : AccountState
}

class AccountViewModel(
    private val accounts: AccountRepository,
    private val connection: Connection,
    private val session: SessionRepository,
    private val now: () -> Instant = { Instant.now() },
    scope: CoroutineScope = MainScope(),
    private val wait: suspend (Duration) -> Unit = { delay(it) },
) : ViewModel(scope) {
    var state by mutableStateOf<AccountState>(AccountState.Loading)
        private set

    private val retries = MutableStateFlow(0)

    /**
     * Loads at once and whenever the connection returns, for as long as the screen shows. When a load fails,
     * old data stays, and it tries again with growing pauses. Offline it sends nothing.
     */
    suspend fun follow() {
        // Retries run through the same flow, so that no older load can overwrite a newer one.
        combine(connection.online, retries) { online, _ -> online }.collectLatest { online ->
            if (online) {
                // Without data the page has a button for the next try.
                retryWithPauses(wait) { load().takeIf { state is AccountState.Loaded } }
            } else {
                fail(StaleReason.Offline)
            }
        }
    }

    fun retry() {
        if (state != AccountState.Failed) return
        state = AccountState.Loading
        retries.value++
    }

    fun signOut() {
        viewModelScope.launch { session.signOut() }
    }

    /** Returns null after a success, else how long the API asks to wait. */
    private suspend fun load(): Duration? {
        when (val result = accounts.load()) {
            is AccountResult.Loaded -> {
                val readAt = now()
                state = AccountState.Loaded(result.account, readAt = readAt, now = readAt, stale = null)
                return null
            }
            AccountResult.NoConnection -> {
                fail(StaleReason.Offline)
                return Duration.ZERO
            }
            is AccountResult.Failed -> {
                fail(StaleReason.NoAnswer)
                return result.retryAfter
            }
        }
    }

    private fun fail(reason: StaleReason) {
        val shown = state
        state = if (shown is AccountState.Loaded) shown.copy(now = now(), stale = reason) else AccountState.Failed
    }
}
