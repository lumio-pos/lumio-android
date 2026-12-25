package com.app.lumio.owner.feature.stock.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.lumio.owner.feature.stock.domain.OutletAlerts
import com.app.lumio.owner.feature.stock.domain.StockRepository
import com.app.lumio.owner.feature.stock.domain.StockResult
import com.app.lumio.owner.shared.connection.retryWithPauses
import com.app.lumio.owner.shared.stale.StaleReason
import java.time.Instant
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface StockState {
    data object Loading : StockState

    /**
     * [outlets] is empty when nothing is low. [readAt] is when the read of these rows started. [stale]
     * says why a later read brought no newer ones, and is null when they are the newest.
     */
    data class Loaded(
        val outlets: List<OutletAlerts>,
        val readAt: Instant,
        val stale: StaleReason?,
    ) : StockState

    data object Failed : StockState

    data object NoAccess : StockState
}

class StockViewModel(
    private val repository: StockRepository,
    private val now: () -> Instant = Instant::now,
    scope: CoroutineScope = MainScope(),
    private val wait: suspend (Duration) -> Unit = { delay(it) },
) : ViewModel(scope) {
    private val shown = MutableStateFlow<StockState>(StockState.Loading)
    private var read: Job? = null

    val state: StateFlow<StockState> = shown.asStateFlow()

    /**
     * Reads again, in place of a read that is under way, and sends nothing when the phone is not [online].
     * When it fails, old rows stay, and it tries again with growing pauses.
     */
    fun refresh(online: Boolean) {
        read?.cancel()
        if (!online) {
            keepRows(StaleReason.Offline)
            return
        }
        if (shown.value !is StockState.Loaded) shown.value = StockState.Loading
        read = viewModelScope.launch {
            // Without rows the page has a button for the next try.
            retryWithPauses(wait) { readStock().takeIf { shown.value is StockState.Loaded } }
        }
    }

    /** The screen calls this when it leaves the front, so that nothing is asked in the background. */
    fun onHidden() {
        read?.cancel()
    }

    /** Returns null when another read would not help, else how long the API asks to wait. */
    private suspend fun readStock(): Duration? {
        val readAt = now()
        val result = repository.lowStock()
        // A cancelled read can still return, and must not write over a newer one.
        currentCoroutineContext().ensureActive()
        when (result) {
            is StockResult.Success -> shown.value = StockState.Loaded(result.value, readAt, stale = null)
            StockResult.Failure.NoAccess -> shown.value = StockState.NoAccess
            StockResult.Failure.NoConnection -> {
                keepRows(StaleReason.Offline)
                return Duration.ZERO
            }
            is StockResult.Failure.NoAnswer -> {
                keepRows(StaleReason.NoAnswer)
                return result.retryAfter
            }
        }
        return null
    }

    private fun keepRows(reason: StaleReason) {
        val rows = shown.value as? StockState.Loaded
        shown.value = rows?.copy(stale = reason) ?: StockState.Failed
    }
}
