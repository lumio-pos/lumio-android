package com.app.lumio.owner.feature.sale.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.lumio.model.businessDate
import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.dashboard.domain.OutletSales
import com.app.lumio.owner.feature.dashboard.domain.TodaySales
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import com.app.lumio.owner.feature.sale.domain.Receipt
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.feature.sale.domain.SaleRepository
import com.app.lumio.owner.feature.sale.domain.SaleResult
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import com.app.lumio.owner.shared.stale.StaleReason
import java.time.Instant
import java.time.LocalDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [All] is only for an archived outlet, whose sales can all be older than the other periods. */
enum class Period { Today, Yesterday, Last7Days, All }

/** An [outletId] that the user has no outlet for becomes the first active outlet. */
data class SalesFilter(
    val outletId: String? = null,
    val period: Period = Period.Today,
    val status: ReceiptStatus? = null,
)

/**
 * [outlets] holds archived ones too. [outlet] is the picked one, null until the outlets are read.
 * [listId] grows with each new list, which starts at the top.
 */
data class ReceiptListState(
    val filter: SalesFilter,
    val outlets: List<Outlet>,
    val listId: Int,
    val content: ReceiptContent,
) {
    val outlet: Outlet? = outlets.find { it.id == filter.outletId }
}

sealed interface ReceiptContent {
    data object Loading : ReceiptContent

    /** The role of the user does not have the permission for sales or for outlets. */
    data object NoAccess : ReceiptContent

    data object NoOutlet : ReceiptContent

    data object Failed : ReceiptContent

    /** [days] are the business dates of the list, null for all of them. */
    data class Loaded(
        val receipts: List<Receipt>,
        val days: ClosedRange<LocalDate>?,
        val readAt: Instant,
        val stale: StaleReason?,
        val more: More,
    ) : ReceiptContent
}

/** What is below the last row. */
enum class More {
    /** This is the end of the list. */
    None,
    Ready,
    Loading,
    Failed,
}

class ReceiptListViewModel(
    private val sales: SaleRepository,
    private val outlets: OutletRepository,
    dashboard: DashboardRepository,
    private val now: () -> Instant = Instant::now,
    scope: CoroutineScope = MainScope(),
    private val wait: suspend (Duration) -> Unit = { delay(it) },
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(
        ReceiptListState(SalesFilter(), emptyList(), listId = 0, ReceiptContent.Loading),
    )
    val state: StateFlow<ReceiptListState> = mutableState.asStateFlow()

    /**
     * How many sales the outlet has today. Null when the filter shows something else, or when nobody knows.
     * While someone collects it, the list also follows the figures of the dashboard.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val todayCount: StateFlow<Int?> = state
        .map { it.filter.period != Period.Yesterday }
        .distinctUntilChanged()
        // Yesterday holds no stream open, because no sale of today changes it.
        .flatMapLatest { hasToday ->
            if (hasToday) combine(state, dashboard.today.onEach(::follow), ::countOf) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private enum class Request { FirstPage, NextPage }

    /** The one load, or the pause before it. Each new one cancels it, so a late answer never reaches the list. */
    private var load: Job? = null

    /** What [load] asks the API for. Null during a pause and when nothing runs. */
    private var request: Request? = null
    private var nextCursor: String? = null

    /** How long the API asks to wait after the last load. Zero when it does not say. */
    private var askedPause = Duration.ZERO

    private var shown = false
    private var online = true
    private val connected get() = shown && online
    private var atTop = true

    /** The rows can be older than what the API has. Only [settle] acts on it. */
    private var outdated = false
    private var outletsRead = false

    /** The newest figures of the dashboard and when they came. */
    private var figures: Pair<TodaySales, Instant>? = null

    /** The list was held against the first figures. After that only a change of them counts. */
    private var compared = false

    /** Starts a new list at its top, also when [filter] is the one that shows. */
    fun show(filter: SalesFilter) {
        val outlets = state.value.outlets
        // An outlet can be archived since they were read, and only then allows all dates.
        outletsRead = outletsRead && filter.allowedIn(outlets) == filter
        startList(filter, if (outlets.any { it.id == filter.outletId }) outlets else emptyList())
        load(Request.FirstPage)
    }

    fun loadMore() {
        if ((state.value.content as? ReceiptContent.Loaded)?.more == More.Ready) loadNextPage()
    }

    /** Tries again what failed: the next page or the whole list. */
    fun retry() {
        val content = state.value.content
        when {
            content is ReceiptContent.Loading -> Unit
            content !is ReceiptContent.Loaded -> startOver()
            content.more == More.Failed -> if (nextCursor == null) startOver() else loadNextPage()
        }
    }

    /** The screen calls this each time it comes to the front and each time the connection changes. */
    fun onShown(atTop: Boolean, online: Boolean) {
        shown = true
        this.online = online
        this.atTop = atTop
        val content = state.value.content
        when {
            // A connection that was gone took the request with it.
            content is ReceiptContent.Loading && request != null ->
                if (!online) outdated = true else if (outdated) load(Request.FirstPage)
            !online -> {
                stopReload()
                fail(StaleReason.Offline)
            }
            content !is ReceiptContent.Loaded || content.days != daysNow() -> startOver()
            else -> {
                outdated = true
                outletsRead = false
                settle()
            }
        }
    }

    /** The screen calls this when it leaves the front, so that nothing is asked in the background. */
    fun onHidden() {
        shown = false
        stopReload()
    }

    /**
     * The screen calls this when the list leaves its top or comes back to it. A reload would move the
     * rows under the finger, so it waits for the way back.
     */
    fun onScrolled(atTop: Boolean) {
        if (atTop == this.atTop) return
        this.atTop = atTop
        if (!atTop) stopReload()
        settle()
    }

    /** Takes only figures that are newer, because the dashboard starts each time with its last ones. */
    private fun follow(today: TodayState) {
        val sales = today.sales ?: return
        if (figures?.let { sales.generatedAt <= it.first.generatedAt } == true) return
        val before = figuresOfOutlet()
        figures = sales to now()
        val after = figuresOfOutlet()
        val content = state.value.content
        // First, because newer figures can move the date without another difference.
        if (connected && content is ReceiptContent.Loaded && content.days != daysNow()) return startOver()
        // The sales of other outlets must not cut a pause short.
        if (after == before) return
        if (before != null) outdated = true
        settle()
    }

    /**
     * Decides what to load next, after each event and after each load. After a load that failed it waits
     * for [pause] first.
     */
    private fun settle(pause: Duration = Duration.ZERO) {
        val content = state.value.content
        if (content !is ReceiptContent.Loaded || request == Request.FirstPage) return
        if (!compared) compare(content)
        if (request == null) load?.cancel()
        if (!connected) return
        val nextPageMissing = content.more == More.Loading || (content.more == More.Failed && nextCursor != null)
        when {
            outdated && atTop -> load(Request.FirstPage, pause)
            request == null && nextPageMissing -> load(Request.NextPage, pause)
        }
    }

    /** Sales can come between the first page and the first figures. */
    private fun compare(content: ReceiptContent.Loaded) {
        val today = figuresOfOutlet() ?: return
        compared = true
        val isWholeDay = content.more == More.None && content.days == today.days() && state.value.filter.status == null
        val cameLate = figures?.second?.isAfter(content.readAt + FIGURES_MAY_LAG) == true
        if (if (isWholeDay) content.receipts.size != today.sales.count else cameLate) outdated = true
    }

    private fun load(next: Request, pause: Duration = Duration.ZERO) {
        load?.cancel()
        request = next.takeIf { pause == Duration.ZERO }
        // Lazy, so that the job is in its place when it ends at once.
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            if (request == null) wait(pause)
            request = next
            askedPause = Duration.ZERO
            val succeeded = read(next)
            ensureActive()
            request = null
            val nextPause = maxOf((pause * 2).coerceIn(FIRST_PAUSE, LONGEST_PAUSE), askedPause)
            settle(if (succeeded) Duration.ZERO else nextPause)
        }
        load = job
        job.start()
    }

    /** A reload that runs goes first. The page stays marked as loading, and [settle] comes back to it. */
    private fun loadNextPage() {
        updateRows { it.copy(more = More.Loading) }
        if (request != Request.FirstPage) load(Request.NextPage)
    }

    /** Stops a load behind the rows, also one that waits for its next try. */
    private fun stopReload() {
        if (state.value.content !is ReceiptContent.Loaded || request == Request.NextPage) return
        load?.cancel()
        if (request == Request.FirstPage) outdated = true
        request = null
    }

    private fun startOver() {
        outletsRead = false
        startList(state.value.filter, state.value.outlets)
        load(Request.FirstPage)
    }

    private fun startList(filter: SalesFilter, outlets: List<Outlet>) {
        compared = false
        atTop = true
        mutableState.value =
            ReceiptListState(filter, outlets, listId = state.value.listId + 1, ReceiptContent.Loading)
    }

    private suspend fun read(next: Request): Boolean {
        val isFirst = next == Request.FirstPage
        val readsOutlets = isFirst && !outletsRead
        if (isFirst) outdated = false else updateRows { it.copy(more = More.Loading) }
        if (readsOutlets && !readOutlets()) return false

        val filter = state.value.filter
        val days = if (isFirst) daysNow() else (state.value.content as? ReceiptContent.Loaded)?.days
        val cursor = if (isFirst) null else nextCursor
        val result = sales.receipts(filter.outletId.orEmpty(), days, filter.status, cursor)
        currentCoroutineContext().ensureActive()
        when (result) {
            is SaleResult.Success -> {
                nextCursor = result.value.nextCursor
                val receipts = result.value.receipts
                val more = if (nextCursor == null) More.None else More.Ready
                when {
                    !isFirst -> updateRows { it.copy(receipts = it.receipts + receipts, more = more) }
                    // The dashboard can name another business date while the page is on its way.
                    days != daysNow() -> startOver()
                    else -> {
                        val stale = StaleReason.Offline.takeIf { shown && !online }
                        showContent(ReceiptContent.Loaded(receipts, days, now(), stale, more))
                    }
                }
            }
            SaleResult.NoAccess -> showContent(ReceiptContent.NoAccess)
            // Refused right after a read of the outlets, another read would not help.
            SaleResult.OutletLost -> if (readsOutlets) showContent(ReceiptContent.Failed) else startOver()
            SaleResult.NoConnection, SaleResult.CursorRefused, is SaleResult.Failed -> {
                if (result is SaleResult.Failed) askedPause = result.retryAfter
                if (isFirst) {
                    fail(if (result is SaleResult.NoConnection) StaleReason.Offline else StaleReason.NoAnswer)
                } else {
                    if (result is SaleResult.CursorRefused) nextCursor = null
                    updateRows { it.copy(more = More.Failed) }
                }
            }
        }
        return result is SaleResult.Success
    }

    /** Returns false when there is no outlet to load receipts of. The state says why. */
    private suspend fun readOutlets(): Boolean {
        val result = outlets.outlets()
        currentCoroutineContext().ensureActive()
        when (result) {
            is OutletsResult.Loaded -> useOutlets(result.outlets)
            OutletsResult.NoAccess -> showContent(ReceiptContent.NoAccess)
            OutletsResult.NoConnection -> fail(StaleReason.Offline)
            is OutletsResult.Failed -> {
                askedPause = result.retryAfter
                fail(StaleReason.NoAnswer)
            }
        }
        outletsRead = result is OutletsResult.Loaded && state.value.outlet != null
        return outletsRead
    }

    private fun useOutlets(outlets: List<Outlet>) {
        val old = state.value
        val filter = old.filter.allowedIn(outlets)
        mutableState.value = old.copy(filter = filter, outlets = outlets)
        val rows = old.content as? ReceiptContent.Loaded
        // Another outlet or a new cut-off can give other days, and then the rows belong to an old list.
        if (filter != old.filter || (rows != null && rows.days != daysNow())) startList(filter, outlets)
        if (state.value.outlet == null) showContent(ReceiptContent.NoOutlet)
    }

    private fun fail(reason: StaleReason) {
        if (state.value.content is ReceiptContent.Loaded) {
            outdated = true
            updateRows { it.copy(stale = reason) }
        } else {
            showContent(ReceiptContent.Failed)
        }
    }

    private fun showContent(content: ReceiptContent) {
        mutableState.value = state.value.copy(content = content)
    }

    private fun updateRows(change: (ReceiptContent.Loaded) -> ReceiptContent.Loaded) {
        val content = state.value.content
        if (content is ReceiptContent.Loaded) showContent(change(content))
    }

    private fun figuresOfOutlet() = figures?.first?.outlets?.find { it.outletId == state.value.outlet?.id }

    /** The days that the filter means at this moment, in the time zone of the outlet. */
    private fun daysNow(): ClosedRange<LocalDate>? {
        val outlet = state.value.outlet ?: return null
        val computed = businessDate(now(), outlet.zone, outlet.cutoff)
        // The dashboard knows the date also while a new cut-off waits for its first day. What it said before
        // the last change of day says nothing about today.
        val today = figures?.takeIf { (_, cameAt) -> businessDate(cameAt, outlet.zone, outlet.cutoff) == computed }
            ?.let { figuresOfOutlet()?.businessDate }
        return state.value.filter.period.days(today ?: computed)
    }
}

/** Gives the filter an outlet of the list, and [Period.All] only to an archived one. */
private fun SalesFilter.allowedIn(outlets: List<Outlet>): SalesFilter {
    val outlet = outlets.find { it.id == outletId } ?: outlets.find { it.isActive } ?: outlets.firstOrNull()
    val allowsAll = outlet != null && !outlet.isActive
    return copy(outletId = outlet?.id, period = if (period == Period.All && !allowsAll) Period.Today else period)
}

private fun Period.days(today: LocalDate): ClosedRange<LocalDate>? = when (this) {
    Period.Today -> today..today
    Period.Yesterday -> today.minusDays(1)..today.minusDays(1)
    Period.Last7Days -> today.minusDays(6)..today
    Period.All -> null
}

private fun OutletSales.days() = businessDate..businessDate

/** The dashboard can already be on the next business date, or still on the last one. */
private fun countOf(state: ReceiptListState, today: TodayState): Int? {
    val days = (state.content as? ReceiptContent.Loaded)?.days ?: return null
    if (state.filter.status != null) return null
    return today.sales?.outlets?.find { it.outletId == state.outlet?.id && it.days() == days }?.sales?.count
}

/** The first figures come a moment after the first page, because both are asked for together. */
private val FIGURES_MAY_LAG = 5.seconds.toJavaDuration()
private val FIRST_PAUSE = 2.seconds
private val LONGEST_PAUSE = 60.seconds
