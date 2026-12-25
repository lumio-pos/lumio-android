package com.app.lumio.owner.feature.sale.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.lumio.owner.feature.sale.domain.ReceiptDetail
import com.app.lumio.owner.feature.sale.domain.SaleRepository
import com.app.lumio.owner.feature.sale.domain.SaleResult
import com.app.lumio.owner.shared.stale.StaleReason
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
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

/** [saleId] is the sale that [content] belongs to, null until the first one opens. */
data class ReceiptDetailState(val saleId: String?, val content: ReceiptDetailContent)

sealed interface ReceiptDetailContent {
    data object Loading : ReceiptDetailContent

    /** The sale does not exist, or it is in an outlet that the user does not work in. The API does not say which. */
    data object NotThere : ReceiptDetailContent

    /** The role of the user does not have the permission for sales. */
    data object NoAccess : ReceiptDetailContent

    data object Failed : ReceiptDetailContent

    /** [stale] says why the last try to read the receipt again failed. */
    data class Loaded(val receipt: ReceiptDetail, val readAt: Instant, val stale: StaleReason?) : ReceiptDetailContent
}

/** One for all receipts of the signed-in part. It holds the one that was opened last. */
class ReceiptDetailViewModel(
    private val sales: SaleRepository,
    private val now: () -> Instant = Instant::now,
    scope: CoroutineScope = MainScope(),
    private val wait: suspend (Duration) -> Unit = { delay(it) },
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(ReceiptDetailState(saleId = null, ReceiptDetailContent.Loading))
    val state: StateFlow<ReceiptDetailState> = mutableState.asStateFlow()

    private var load: Job? = null

    /** The page shows and the phone has a connection, so a failed reload may try again. */
    private var connected = false

    /** The page calls this each time it starts to show and each time the connection changes. */
    fun onShown(saleId: String, online: Boolean) {
        connected = online
        // A read that began on a lost connection would end in a failure although the phone is online again.
        load?.cancel()
        open(saleId)
    }

    /** The page calls this when it no longer shows, so that no receipt is read again in the background. */
    fun onHidden(saleId: String) {
        // A page that fades out ends after the next one has started.
        if (saleId != state.value.saleId) return
        connected = false
        if (state.value.content is ReceiptDetailContent.Loaded) load?.cancel()
    }

    /**
     * Reads the receipt, also again after a failure. When it is the one that shows, it stays until the
     * new answer is there. When that fails, it tries again with growing pauses.
     */
    fun open(saleId: String) {
        val shown = state.value.takeIf { it.saleId == saleId }?.content
        if (shown is ReceiptDetailContent.Loading && load?.isActive == true) return
        load?.cancel()
        if (shown !is ReceiptDetailContent.Loaded) {
            mutableState.value = ReceiptDetailState(saleId, ReceiptDetailContent.Loading)
        }
        load = viewModelScope.launch {
            read(saleId)
            var pause = FIRST_PAUSE
            while (connected && isStale()) {
                wait(pause)
                pause = minOf(pause * 2, LONGEST_PAUSE)
                read(saleId)
            }
        }
    }

    private suspend fun read(saleId: String) {
        val result = sales.receipt(saleId)
        // A late answer must not land on the receipt that opened since.
        currentCoroutineContext().ensureActive()
        when (result) {
            is SaleResult.Success -> show(
                result.value?.let { ReceiptDetailContent.Loaded(it, now(), stale = null) }
                    ?: ReceiptDetailContent.NotThere,
            )
            SaleResult.NoAccess -> show(ReceiptDetailContent.NoAccess)
            SaleResult.NoConnection -> fail(StaleReason.Offline)
            // Only a list answers the first two.
            SaleResult.OutletLost, SaleResult.CursorRefused, SaleResult.Failed -> fail(StaleReason.NoAnswer)
        }
    }

    private fun isStale() = (state.value.content as? ReceiptDetailContent.Loaded)?.stale != null

    private fun fail(reason: StaleReason) {
        val shown = state.value.content
        show(if (shown is ReceiptDetailContent.Loaded) shown.copy(stale = reason) else ReceiptDetailContent.Failed)
    }

    private fun show(content: ReceiptDetailContent) {
        mutableState.value = state.value.copy(content = content)
    }
}

private val FIRST_PAUSE = 2.seconds
private val LONGEST_PAUSE = 60.seconds
