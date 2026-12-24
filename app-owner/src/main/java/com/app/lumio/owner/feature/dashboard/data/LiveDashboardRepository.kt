package com.app.lumio.owner.feature.dashboard.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.LumioApi
import com.app.lumio.network.OwnerDashboard
import com.app.lumio.network.SalesTotals
import com.app.lumio.network.getOwnerDashboard
import com.app.lumio.network.isRejectedWith
import com.app.lumio.network.streamOwnerDashboard
import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.dashboard.domain.LiveStatus
import com.app.lumio.owner.feature.dashboard.domain.OutletSales
import com.app.lumio.owner.feature.dashboard.domain.Sales
import com.app.lumio.owner.feature.dashboard.domain.TodaySales
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaInstant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach

/** Never a singleton: the figures of one account must not reach the next one. */
class LiveDashboardRepository internal constructor(
    private val stream: suspend (suspend (OwnerDashboard) -> Unit) -> ApiResult<Unit>,
    private val read: suspend () -> ApiResult<OwnerDashboard>,
    private val online: Flow<Boolean>,
    private val wait: suspend (Duration) -> Unit = { delay(it) },
) : DashboardRepository {
    constructor(api: LumioApi, online: Flow<Boolean>) :
        this(api::streamOwnerDashboard, api::getOwnerDashboard, online)

    @Volatile
    private var last: TodaySales? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    override val today = channelFlow {
        show(LiveStatus.Connecting)
        online
            // Before mapLatest, because that first waits for a token refresh, which cannot be cancelled.
            .onEach { isOnline -> if (!isOnline) show(LiveStatus.Offline) }
            // A network that returns starts over at once, without the rest of the wait.
            .mapLatest { isOnline ->
                if (isOnline) {
                    follow()
                    true
                } else {
                    // Again, because the cancelled stream may have shown something in between.
                    show(LiveStatus.Offline)
                    false
                }
            }
            .firstOrNull { hasStopped -> hasStopped }
    }.distinctUntilChanged()

    /** Returns when the API must not be asked any more. */
    private suspend fun ProducerScope<TodayState>.follow() {
        var pause = FIRST_PAUSE
        while (true) {
            var hasFigures = false
            val result = stream { dashboard ->
                hasFigures = true
                last = dashboard.toTodaySales()
                show(LiveStatus.Live)
            }
            if (hasFigures) pause = FIRST_PAUSE
            val answer = if (result.isRejectedWith(ALL_STREAMS_TAKEN)) readOnce() else result
            when {
                // The API ends each stream after at most 15 minutes, so the end alone is no failure.
                hasFigures && answer is ApiResult.Success -> Unit
                answer is ApiResult.SignedOut -> return stop(LiveStatus.Failed)
                answer.isRejectedWith(NO_PERMISSION) -> return stop(LiveStatus.NotAllowed)
                answer is ApiResult.NoConnection -> show(LiveStatus.Offline)
                else -> show(LiveStatus.Failed)
            }
            val retryAfter = (result as? ApiResult.Rejected)?.retryAfter ?: pause
            wait(retryAfter.coerceIn(pause, LONGEST_RETRY_AFTER))
            pause = minOf(pause * 2, LONGEST_PAUSE)
        }
    }

    private suspend fun readOnce(): ApiResult<*> =
        read().also { if (it is ApiResult.Success) last = it.value.toTodaySales() }

    private suspend fun ProducerScope<TodayState>.stop(status: LiveStatus) {
        last = null
        show(status)
    }

    private suspend fun ProducerScope<TodayState>.show(status: LiveStatus) = send(TodayState(last, status))
}

private fun OwnerDashboard.toTodaySales() = TodaySales(
    outlets = outlets.map { OutletSales(it.outletId, it.outletName, it.businessDate, it.totals.toSales()) },
    allOutlets = allOutlets.toSales(),
    generatedAt = generatedAt.toJavaInstant(),
)

private fun SalesTotals.toSales() = Sales(salesCount, totalAmount - refundAmount, refundAmount)

private val FIRST_PAUSE = 1.seconds
private val LONGEST_PAUSE = 30.seconds
private val LONGEST_RETRY_AFTER = 5.minutes
private const val NO_PERMISSION = "E-110011"
private const val ALL_STREAMS_TAKEN = "E-600004"
