package com.app.lumio.owner.feature.sale.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.lumio.designsystem.Button
import com.app.lumio.designsystem.ButtonVariant
import com.app.lumio.designsystem.CategoryRow
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.Menu
import com.app.lumio.designsystem.MenuItem
import com.app.lumio.designsystem.TextFieldPicker
import com.app.lumio.designsystem.TopBar
import com.app.lumio.model.businessDate
import com.app.lumio.model.formatDay
import com.app.lumio.model.formatNumber
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.sale.domain.Receipt
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.stale.StaleBanner
import com.app.lumio.owner.shared.ui.LoadFailed
import com.app.lumio.owner.shared.ui.NoAccess
import com.app.lumio.owner.shared.ui.SkeletonBlock
import com.app.lumio.designsystem.R as DesignR

/** From this font scale on, the two pickers do not fit beside each other. */
private const val LargeFontScale = 1.3f

/** Below this window height the illustration of an empty page is smaller. */
private val TallWindow = 700.dp

/** With fewer receipts than this below the screen, the next page loads. */
private const val ReceiptsAhead = 15

/** The status filters in the order of their tabs. Null shows every receipt. */
private val statusFilters = listOf(null, ReceiptStatus.Paid, ReceiptStatus.PartiallyRefunded, ReceiptStatus.Refunded)

/** The widths of the title and the payments in each row while the first page loads. */
private val SkeletonRows = listOf(136.dp to 104.dp, 152.dp to 120.dp, 128.dp to 96.dp, 144.dp to 112.dp)

/** [contentPadding] is the room that the bar with the tabs takes. The rows cannot be tapped without [onOpen]. */
@Composable
fun ReceiptListScreen(
    viewModel: ReceiptListViewModel,
    online: Boolean,
    contentPadding: PaddingValues,
    onOpen: ((Receipt) -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val todayCount by viewModel.todayCount.collectAsStateWithLifecycle()
    // A new list starts at the top. The same one keeps its place over a rotation and a change of tab.
    val listState = key(state.listId) { rememberLazyListState() }
    val atTop by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex == 0 } }

    // The effect outlives the list it started with, so it must not keep that one's position.
    val atTopNow by rememberUpdatedState(atTop)

    LifecycleResumeEffect(viewModel, online) {
        viewModel.onShown(atTopNow, online)
        onPauseOrDispose { viewModel.onHidden() }
    }
    LaunchedEffect(viewModel, atTop) { viewModel.onScrolled(atTop) }

    ReceiptListContent(
        state = state,
        todayCount = todayCount,
        listState = listState,
        contentPadding = contentPadding,
        // A tab and a menu item also report a tap on the one that is selected.
        onShow = { if (it != state.filter) viewModel.show(it) },
        onLoadMore = viewModel::loadMore,
        onRetry = viewModel::retry,
        onOpen = onOpen,
    )
}

/** [todayCount] is null when the list is not that of all receipts of today. */
@Composable
internal fun ReceiptListContent(
    state: ReceiptListState,
    todayCount: Int?,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onShow: (SalesFilter) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onOpen: ((Receipt) -> Unit)?,
) {
    val content = state.content
    LoadMoreNearEnd(content, listState, onLoadMore)

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.tab_sales))
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = contentPadding + PaddingValues(vertical = LumioSpace.space16),
        ) {
            if (state.outlets.isNotEmpty() || content is ReceiptContent.Loading) {
                // One item, because the list holds on to its first one: a banner of its own would come above
                // the edge, where nobody sees it.
                item(key = "filters") { BannerAndFilters(state, onShow) }
            }
            when (content) {
                ReceiptContent.Loading -> item { LoadingReceipts() }
                ReceiptContent.Failed -> item { LoadFailed(onRetry, Modifier.padding(horizontal = LumioSpace.space16)) }
                ReceiptContent.NoAccess -> item {
                    NoAccess(
                        title = stringResource(R.string.sales_no_access_title),
                        body = stringResource(R.string.sales_no_access_body),
                        modifier = Modifier.padding(horizontal = LumioSpace.space16),
                    )
                }
                ReceiptContent.NoOutlet -> item { Notice(stringResource(R.string.sales_no_outlet)) }
                is ReceiptContent.Loaded -> when {
                    content.receipts.isEmpty() -> item { NoReceipts(state.filter) }
                    state.outlet != null -> receipts(content, state.outlet, todayCount, onRetry, onOpen)
                }
            }
        }
    }
}

@Composable
private fun LoadMoreNearEnd(content: ReceiptContent, listState: LazyListState, onLoadMore: () -> Unit) {
    if (content !is ReceiptContent.Loaded || content.more != More.Ready) return
    // Counted from the content. The layout still has the old number of items when a page arrives, so each page
    // would load the next one at once.
    val nearEnd by remember(listState, content) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            content.receipts.size - lastVisible < ReceiptsAhead
        }
    }
    LaunchedEffect(nearEnd, content) { if (nearEnd) onLoadMore() }
}

@Composable
private fun BannerAndFilters(state: ReceiptListState, onShow: (SalesFilter) -> Unit) {
    val margin = Modifier.padding(horizontal = LumioSpace.space16)
    Column(Modifier.padding(bottom = LumioSpace.space16), Arrangement.spacedBy(LumioSpace.space16)) {
        val content = state.content
        if (content is ReceiptContent.Loaded && content.stale != null) {
            StaleBanner(content.stale, content.readAt, margin)
        }
        if (LocalDensity.current.fontScale < LargeFontScale) {
            Row(margin, Arrangement.spacedBy(LumioSpace.space8)) {
                OutletPicker(state, onShow, Modifier.weight(1f))
                // As wide as its value, so that "7 hari terakhir" is not cut. The outlet takes the rest.
                PeriodPicker(state, onShow, Modifier.widthIn(min = 128.dp).width(IntrinsicSize.Max))
            }
        } else {
            Column(margin, Arrangement.spacedBy(LumioSpace.space8)) {
                OutletPicker(state, onShow, Modifier.fillMaxWidth())
                PeriodPicker(state, onShow, Modifier.fillMaxWidth())
            }
        }
        CategoryRow(
            labels = statusFilters.map { stringResource(it.label) },
            selectedIndex = statusFilters.indexOf(state.filter.status),
            onSelect = { onShow(state.filter.copy(status = statusFilters[it])) },
        )
    }
}

@Composable
private fun OutletPicker(state: ReceiptListState, onShow: (SalesFilter) -> Unit, modifier: Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        TextFieldPicker(
            value = state.outlet?.name.orEmpty(),
            label = stringResource(R.string.sales_outlet),
            onClick = { open = true },
            enabled = state.outlets.isNotEmpty(),
            leadingIcon = painterResource(DesignR.drawable.ic_storefront),
            labelVisible = false,
        )
        Menu(expanded = open, onDismissRequest = { open = false }) {
            for (outlet in state.outlets) {
                val selected = outlet.id == state.outlet?.id
                if (outlet.isActive || selected) {
                    MenuItem(outlet.name, selected, onClick = { onShow(state.filter.copy(outletId = outlet.id)) })
                }
            }
        }
    }
}

@Composable
private fun PeriodPicker(state: ReceiptListState, onShow: (SalesFilter) -> Unit, modifier: Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        TextFieldPicker(
            value = stringResource(state.filter.period.label),
            label = stringResource(R.string.sales_period),
            onClick = { open = true },
            enabled = state.outlets.isNotEmpty(),
            labelVisible = false,
        )
        Menu(expanded = open, onDismissRequest = { open = false }) {
            for (period in Period.entries) {
                // The sales of an archived outlet lie further back than the other periods reach.
                if (period != Period.All || state.outlet?.isActive == false) {
                    MenuItem(
                        label = stringResource(period.label),
                        selected = period == state.filter.period,
                        onClick = { onShow(state.filter.copy(period = period)) },
                    )
                }
            }
        }
    }
}

private val Period.label: Int
    get() = when (this) {
        Period.Today -> R.string.sales_today
        Period.Yesterday -> R.string.sales_yesterday
        Period.Last7Days -> R.string.sales_last_7_days
        Period.All -> R.string.sales_all_dates
    }

private val ReceiptStatus?.label: Int
    get() = when (this) {
        null -> R.string.sales_status_all
        ReceiptStatus.Paid -> R.string.sales_status_paid
        ReceiptStatus.PartiallyRefunded -> R.string.sales_status_partially_refunded
        ReceiptStatus.Refunded -> R.string.sales_status_refunded
    }

private fun LazyListScope.receipts(
    content: ReceiptContent.Loaded,
    outlet: Outlet,
    todayCount: Int?,
    onRetry: () -> Unit,
    onOpen: ((Receipt) -> Unit)?,
) {
    val receipts = content.receipts
    val thisYear = businessDate(content.readAt, outlet.zone, outlet.cutoff).year
    itemsIndexed(receipts, key = { _, receipt -> receipt.id }) { index, receipt ->
        val date = receipt.businessDate
        val first = date != receipts.getOrNull(index - 1)?.businessDate
        val next = receipts.getOrNull(index + 1)
        Column(Modifier.padding(top = if (first && index > 0) LumioSpace.space16 else LumioSpace.space0)) {
            if (first) DayHead(formatDay(date, withYear = date.year != thisYear), todayCount)
            ReceiptRow(
                receipt = receipt,
                zone = outlet.zone,
                first = first,
                last = if (next == null) content.more == More.None else next.businessDate != date,
                onOpen = onOpen,
            )
        }
    }
    when (content.more) {
        More.None -> Unit
        More.Ready, More.Loading -> item(key = "more") {
            val (title, payments) = SkeletonRows.first()
            ReceiptSkeleton(title, payments, first = false, last = true)
        }
        More.Failed -> item(key = "more") {
            CardRow(first = false, last = true) {
                Button(
                    label = stringResource(R.string.try_again),
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                    variant = ButtonVariant.Secondary,
                )
            }
        }
    }
}

@Composable
private fun DayHead(day: String, count: Int?) {
    Row(
        modifier = Modifier.padding(
            start = LumioSpace.space16,
            end = LumioSpace.space16,
            bottom = LumioSpace.space8,
        ),
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(day, Modifier.weight(1f).semantics { heading() }, style = LumioTypography.titleS)
        if (count != null) {
            Text(
                text = stringResource(R.string.sales_count, formatNumber(count.toLong())),
                color = LumioColors.textSecondary,
                style = LumioTypography.caption,
            )
        }
    }
}

@Composable
private fun LoadingReceipts() {
    Column {
        SkeletonBlock(
            width = 80.dp,
            height = LumioSpace.space12,
            modifier = Modifier.padding(
                start = LumioSpace.space16,
                top = LumioSpace.space4,
                bottom = LumioSpace.space12,
            ),
        )
        SkeletonRows.forEachIndexed { index, (title, payments) ->
            ReceiptSkeleton(title, payments, first = index == 0, last = index == SkeletonRows.lastIndex)
        }
    }
}

@Composable
private fun NoReceipts(filter: SalesFilter) {
    val (title, body) = when {
        filter.status != null -> R.string.sales_empty_status to R.string.sales_empty_status_body
        filter.period == Period.Today -> R.string.sales_empty_today to R.string.sales_empty_today_body
        filter.period == Period.Yesterday -> R.string.sales_empty_yesterday to null
        filter.period == Period.Last7Days -> R.string.sales_empty_last_7_days to null
        else -> R.string.sales_empty_all_dates to null
    }
    Notice(stringResource(title), body?.let { stringResource(it) }, illustrated = true)
}

/** Takes the place of the receipts when there are none to show. */
@Composable
private fun Notice(title: String, body: String? = null, illustrated: Boolean = false) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = LumioSpace.space16, top = LumioSpace.space24, end = LumioSpace.space16),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (illustrated) {
            val tall = LocalWindowInfo.current.containerDpSize.height >= TallWindow
            Image(
                painter = painterResource(DesignR.drawable.illustration_empty_transactions),
                contentDescription = null,
                modifier = Modifier.size(if (tall) 160.dp else 112.dp),
            )
        }
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            textAlign = TextAlign.Center,
            style = LumioTypography.titleL,
        )
        if (body != null) {
            Text(
                text = body,
                color = LumioColors.textSecondary,
                textAlign = TextAlign.Center,
                style = LumioTypography.bodyM,
            )
        }
    }
}
