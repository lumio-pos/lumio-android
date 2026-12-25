package com.app.lumio.owner.feature.dashboard.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.lumio.owner.feature.dashboard.domain.BusinessRepository
import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.dashboard.domain.LiveStatus
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import com.app.lumio.owner.feature.stock.domain.StockRepository
import com.app.lumio.owner.feature.stock.domain.StockResult
import com.app.lumio.owner.shared.connection.retryWithPauses
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import com.app.lumio.owner.shared.subscription.Subscription
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DashboardViewModel(
    private val dashboard: DashboardRepository,
    private val business: BusinessRepository,
    private val outlets: OutletRepository,
    access: AccessRepository,
    private val stock: StockRepository,
    private val wait: suspend (Duration) -> Unit = { delay(it) },
    scope: CoroutineScope = MainScope(),
) : ViewModel(scope) {
    private val retries = MutableStateFlow(0)
    private val name = MutableStateFlow<String?>(null)
    private val nameRead = Mutex()

    /** Null until they are read. */
    private val zones = MutableStateFlow<Map<String, ZoneId>?>(null)
    private val zonesRead = Mutex()
    private var outletIds = emptySet<String>()

    /** The outlets that were there when the zones were read. One of them without a zone stays without it. */
    private val askedIds = mutableSetOf<String>()
    private var mayReadZones = true

    /**
     * The only collector of the repository, because each one opens a stream of its own. It stays open for
     * 5 seconds without a screen, so that a rotation does not close it.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    internal val today: StateFlow<TodayState> = retries
        .flatMapLatest {
            readMissing()
            dashboard.today
        }
        .onEach {
            val ids = it.sales?.outlets?.map { outlet -> outlet.outletId }?.toSet() ?: outletIds
            val hasOtherOutlets = ids != outletIds
            outletIds = ids
            if (hasOtherOutlets || it.status == LiveStatus.Live && !isLive()) readMissing()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState(null, LiveStatus.Connecting))

    // No 5 seconds here, or they would add up with those of `today`.
    val state: StateFlow<DashboardUiState> = combine(today, zones) { today, zones ->
        dashboardUiState(today, zones.orEmpty())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), DashboardUiState.Loading)

    /**
     * A broken stream is often back within a second. The wait goes on while the status changes, and starts
     * again when the app comes back.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val notLiveForLong = today
        .map { it.hasOldFigures() }
        .distinctUntilChanged()
        .transformLatest { isOld ->
            emit(false)
            if (isOld) {
                wait(5.seconds)
                emit(true)
            }
        }

    /** Keeps its value without a screen, so a banner that was there is there on the way back. */
    private val stale: StateFlow<HomeBanner.Stale?> = combine(today, notLiveForLong) { today, notLiveForLong ->
        staleBanner(today, notLiveForLong, before = shownStale())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    /** Only in memory, so the banner is back after the next start of the app. */
    private val closedGrace = MutableStateFlow<Subscription.Grace?>(null)

    /** Null until the API answers, and for a state that this version does not know. */
    val subscription: StateFlow<Subscription?> = access.subscription

    // Not null at the start when the subscription is known, or the banner would push the page down.
    val banner: StateFlow<HomeBanner?> = combine(stale, subscription, closedGrace, ::homeBanner)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), homeBanner(null, subscription.value, null))

    /** Null until it is read. */
    val businessName: StateFlow<String?> = name.asStateFlow()

    private val shownLowStock = MutableStateFlow<LowStockState>(LowStockState.Hidden)
    private var lowStockRead: Job? = null

    /** On its own, so that a failed read of the stock never touches the sales, and the other way round. */
    val lowStock: StateFlow<LowStockState> = shownLowStock.asStateFlow()

    /**
     * Reads the count again, in place of a read that is under way, and after a failure with growing pauses.
     * Sends nothing when the phone is not [online], or for a role that may not see the stock ([canView] is
     * false). Only the first read shows that it loads.
     */
    fun refreshLowStock(canView: Boolean, online: Boolean) {
        stopLowStock()
        if (!canView) {
            shownLowStock.value = LowStockState.Hidden
            return
        }
        if (!online) {
            shownLowStock.update { it.after(StockResult.Failure.NoConnection) }
            return
        }
        if (lowStockRead == null) shownLowStock.value = LowStockState.Loading
        lowStockRead = viewModelScope.launch { retryWithPauses(wait) { readLowStock() } }
    }

    /** Beranda calls this when it leaves the front, so that nothing is asked in the background. */
    fun stopLowStock() {
        lowStockRead?.cancel()
    }

    /** Returns null when another read would not help, else how long the API asks to wait. */
    private suspend fun readLowStock(): Duration? {
        val result = stock.lowStockCount()
        // A cancelled read can still return, and must not write over a newer one.
        currentCoroutineContext().ensureActive()
        shownLowStock.update { it.after(result) }
        return when (result) {
            StockResult.Failure.NoConnection -> Duration.ZERO
            is StockResult.Failure.NoAnswer -> result.retryAfter
            is StockResult.Success, StockResult.Failure.NoAccess, StockResult.Failure.OutletLost -> null
        }
    }

    /** Asks again at once, also after [today] has ended. */
    fun retry() = retries.update { it + 1 }

    /** Hides the banner of this grace period. One that ends on another day shows again. */
    fun closeBanner() {
        closedGrace.value = subscription.value as? Subscription.Grace
    }

    private fun shownStale() = stale.value

    /** Still the status before the one that arrives. */
    private fun isLive() = today.value.status == LiveStatus.Live

    /**
     * A failure leaves the figures alone and is tried again at the next chance. A read waits for the one
     * before it, because that one can still fail.
     */
    private fun readMissing() {
        viewModelScope.launch {
            nameRead.withLock { if (name.value == null) name.value = business.name() }
        }
        viewModelScope.launch {
            zonesRead.withLock { if (isZoneMissing()) readZones() }
        }
    }

    private fun isZoneMissing(): Boolean {
        val known = zones.value ?: return mayReadZones
        return mayReadZones && (outletIds - known.keys - askedIds).isNotEmpty()
    }

    private suspend fun readZones() {
        val ids = outletIds
        when (val result = outlets.outlets()) {
            is OutletsResult.Loaded -> {
                askedIds += ids
                zones.value = result.outlets.associate { it.id to it.zone }
            }
            OutletsResult.NoAccess -> mayReadZones = false
            // The next chance tries again.
            OutletsResult.NoConnection, is OutletsResult.Failed -> Unit
        }
    }
}
