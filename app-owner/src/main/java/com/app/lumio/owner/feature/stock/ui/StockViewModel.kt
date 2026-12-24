package com.app.lumio.owner.feature.stock.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.lumio.owner.feature.stock.domain.OutletAlerts
import com.app.lumio.owner.feature.stock.domain.OutletStock
import com.app.lumio.owner.feature.stock.domain.StockFilter
import com.app.lumio.owner.feature.stock.domain.StockRepository
import com.app.lumio.owner.feature.stock.domain.StockResult
import com.app.lumio.owner.shared.connection.retryWithPauses
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface StockState {
    data object Loading : StockState

    /**
     * [readAt] is when the read of [content] started. [stale] says why a later read brought no newer one,
     * and is null when it is the newest.
     */
    data class Loaded(val content: StockContent, val readAt: Instant, val stale: StaleReason?) : StockState

    data object Failed : StockState

    data object NoAccess : StockState
}

sealed interface StockContent {
    /** The low items of [outlets], which is empty when nothing is low. */
    data class EveryOutlet(val outlets: List<OutletAlerts>) : StockContent

    data class OneOutlet(val stock: OutletStock) : StockContent
}

/**
 * [outlets] are those to pick from, without the archived ones, by name. [picked] is null for all outlets.
 * [filter] counts only while an outlet is picked.
 */
data class StockUiState(
    val outlets: List<Outlet>,
    val picked: Outlet?,
    val filter: StockFilter,
    val stock: StockState,
)

class StockViewModel(
    private val repository: StockRepository,
    private val outlets: OutletRepository,
    private val now: () -> Instant = Instant::now,
    scope: CoroutineScope = MainScope(),
    private val wait: suspend (Duration) -> Unit = { delay(it) },
) : ViewModel(scope) {
    private val shown = MutableStateFlow(
        StockUiState(outlets = emptyList(), picked = null, filter = StockFilter.All, stock = StockState.Loading),
    )
    private var stockRead: Job? = null
    private var outletsRead: Job? = null

    val state: StateFlow<StockUiState> = shown.asStateFlow()

    /**
     * Reads again, in place of a read that is under way, and sends nothing when the phone is not [online].
     * When it fails, old rows stay, and it tries again with growing pauses.
     */
    fun refresh(online: Boolean) {
        onHidden()
        if (!online) {
            keepRows(StaleReason.Offline)
            return
        }
        shown.update { if (it.stock is StockState.Loaded) it else it.copy(stock = StockState.Loading) }
        // The menu needs the outlets also when the stock loads at once, so they have retries of their own.
        outletsRead = viewModelScope.launch { retryWithPauses(wait) { readOutlets() } }
        startStockRead()
    }

    /** The screen calls this when it leaves the front, so that nothing is asked in the background. */
    fun onHidden() {
        stockRead?.cancel()
        outletsRead?.cancel()
    }

    /** Null is all outlets. The outlet that is picked already is not read again. */
    fun chooseOutlet(id: String?, online: Boolean) {
        val before = shown.value
        if (id == before.picked?.id) return
        val outlet = before.outlets.find { it.id == id }
        // The list changed under the open menu.
        if (id != null && outlet == null) return
        stockRead?.cancel()
        show(outlet, if (online) StockState.Loading else StockState.Failed)
        if (online) startStockRead()
    }

    fun chooseFilter(filter: StockFilter) {
        shown.update { it.copy(filter = filter) }
    }

    private fun startStockRead() {
        stockRead = viewModelScope.launch {
            // Without rows the page has a button for the next try.
            retryWithPauses(wait) { readStock().takeIf { shown.value.stock is StockState.Loaded } }
        }
    }

    /** Returns as [readStock] does. Without a new list the last one stays. */
    private suspend fun readOutlets(): Duration? {
        val result = outlets.outlets()
        // A cancelled read can still return, and must not write an older list over a newer one.
        currentCoroutineContext().ensureActive()
        when (result) {
            is OutletsResult.Loaded -> shown.update { state ->
                state.copy(
                    outlets = result.outlets.filter { it.isActive },
                    picked = result.outlets.find { it.id == state.picked?.id } ?: state.picked,
                )
            }
            OutletsResult.NoAccess -> Unit
            OutletsResult.NoConnection -> return Duration.ZERO
            is OutletsResult.Failed -> return result.retryAfter
        }
        return null
    }

    /** Returns null when another read would not help, else how long the API asks to wait. */
    private suspend fun readStock(): Duration? {
        val readAt = now()
        val outlet = shown.value.picked
        val result = if (outlet == null) {
            repository.lowStock().map { StockContent.EveryOutlet(it) }
        } else {
            repository.stock(outlet.id).map { StockContent.OneOutlet(OutletStock(it)) }
        }
        // A cancelled read can still return, and must not write over a newer one or over another outlet.
        currentCoroutineContext().ensureActive()
        when (result) {
            is StockResult.Success ->
                shown.update { it.copy(stock = StockState.Loaded(result.value, readAt, stale = null)) }
            StockResult.Failure.NoAccess -> shown.update { it.copy(stock = StockState.NoAccess) }
            StockResult.Failure.OutletLost -> {
                show(outlet = null, StockState.Loading)
                refresh(online = true)
            }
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

    /** In one update, so that no rows of one outlet show under the name of another. */
    private fun show(outlet: Outlet?, stock: StockState) {
        shown.update { it.copy(picked = outlet, filter = StockFilter.All, stock = stock) }
    }

    private fun keepRows(reason: StaleReason) = shown.update {
        it.copy(stock = (it.stock as? StockState.Loaded)?.copy(stale = reason) ?: StockState.Failed)
    }
}

private inline fun <T> StockResult<T>.map(content: (T) -> StockContent): StockResult<StockContent> = when (this) {
    is StockResult.Success -> StockResult.Success(content(value))
    is StockResult.Failure -> this
}
