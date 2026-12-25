package com.app.lumio.owner.feature.account.ui.outlet

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.app.lumio.owner.shared.connection.Connection
import com.app.lumio.owner.shared.connection.retryWithPauses
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import com.app.lumio.owner.shared.stale.StaleReason
import java.time.Instant
import kotlin.time.Duration
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine

/** The outlets for the row on Akun, the list and the page of one outlet. */
class OutletsViewModel(
    private val outlets: OutletRepository,
    private val connection: Connection,
    private val now: () -> Instant = Instant::now,
    private val wait: suspend (Duration) -> Unit = { delay(it) },
) : ViewModel() {
    var state by mutableStateOf<OutletsState>(OutletsState.Loading)
        private set

    private val retries = MutableStateFlow(0)

    /**
     * Reads at once and whenever the connection returns, for as long as a page is in front. When a read
     * fails, old outlets stay, and it tries again with growing pauses. Offline it sends nothing.
     */
    suspend fun follow() {
        // Retries run through the same flow, so that no older read can overwrite a newer one.
        combine(connection.online, retries) { online, _ -> online }.collectLatest { online ->
            if (online) {
                // Without outlets the page has a button for the next try.
                retryWithPauses(wait) { read().takeIf { state is OutletsState.Loaded } }
            } else {
                fail(StaleReason.Offline)
            }
        }
    }

    fun retry() {
        if (state != OutletsState.Failed) return
        state = OutletsState.Loading
        retries.value++
    }

    /** Returns null when another read would not help, else how long the API asks to wait. */
    private suspend fun read(): Duration? {
        val result = outlets.outlets()
        // A cancelled read can still return, and must not write over a newer one.
        currentCoroutineContext().ensureActive()
        when (result) {
            is OutletsResult.Loaded -> {
                val (active, archived) = result.outlets.partition { it.isActive }
                state = OutletsState.Loaded(active, archived, readAt = now(), stale = null)
            }
            OutletsResult.NoAccess -> state = OutletsState.NoAccess
            OutletsResult.NoConnection -> {
                fail(StaleReason.Offline)
                return Duration.ZERO
            }
            is OutletsResult.Failed -> {
                fail(StaleReason.NoAnswer)
                return result.retryAfter
            }
        }
        return null
    }

    private fun fail(reason: StaleReason) {
        state = (state as? OutletsState.Loaded)?.copy(stale = reason) ?: OutletsState.Failed
    }
}
