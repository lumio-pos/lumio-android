package com.app.lumio.owner.feature.dashboard.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.lumio.owner.feature.dashboard.domain.BusinessRepository
import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.dashboard.domain.LiveStatus
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DashboardViewModel(
    private val dashboard: DashboardRepository,
    private val business: BusinessRepository,
    private val outlets: OutletRepository,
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

    /** Null until it is read. */
    val businessName: StateFlow<String?> = name.asStateFlow()

    /** Asks again at once, also after [today] has ended. */
    fun retry() = retries.update { it + 1 }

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
            OutletsResult.NoConnection, OutletsResult.Failed -> Unit
        }
    }
}
