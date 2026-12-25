package com.app.lumio.owner.feature.stock.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.app.lumio.designsystem.CategoryRow
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.model.formatNumber
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.stock.domain.OutletStock
import com.app.lumio.owner.feature.stock.domain.StockFilter
import com.app.lumio.owner.feature.stock.domain.StockItem
import com.app.lumio.owner.shared.ui.IllustratedNotice
import com.app.lumio.owner.shared.ui.LoadFailed
import com.app.lumio.owner.shared.ui.SectionHead
import com.app.lumio.designsystem.R as DesignR

/** What stands under the picker when one outlet is picked. */
internal fun LazyListScope.outletStock(
    stock: StockState,
    filter: StockFilter,
    onFilter: (StockFilter) -> Unit,
    onRetry: () -> Unit,
) {
    val loaded = ((stock as? StockState.Loaded)?.content as? StockContent.OneOutlet)?.stock
    if (loaded != null && loaded.rows(StockFilter.All).isEmpty()) {
        item { NoRows(StockFilter.All) }
        return
    }
    item { Filters(loaded, filter, onFilter) }
    when {
        loaded != null -> {
            val rows = loaded.rows(filter)
            if (rows.isEmpty()) item { NoRows(filter) } else stockRows(rows, filter)
        }
        stock == StockState.Failed -> item { LoadFailed(onRetry, BelowItem) }
        else -> skeletonCard(SkeletonSections.flatten())
    }
}

/** The tabs have no number until every row of the outlet is there. */
@Composable
private fun Filters(stock: OutletStock?, selected: StockFilter, onFilter: (StockFilter) -> Unit) {
    CategoryRow(
        labels = StockFilter.entries.map { filter ->
            val label = stringResource(filter.badge?.look?.label ?: R.string.stock_tab_all)
            if (stock == null || filter == StockFilter.All) {
                label
            } else {
                stringResource(R.string.stock_tab_count, label, formatNumber(stock.rows(filter).size.toLong()))
            }
        },
        selectedIndex = selected.ordinal,
        onSelect = { onFilter(StockFilter.entries[it]) },
        modifier = Modifier.padding(top = LumioSpace.space16),
    )
}

private fun LazyListScope.stockRows(rows: List<StockItem>, filter: StockFilter) {
    item { RowsHead(rows, filter) }
    itemsIndexed(
        items = rows,
        key = { _, item -> item.id },
        contentType = { _, item -> item.badge == null },
    ) { index, item ->
        StockRow(item, first = index == 0, last = index == rows.lastIndex)
    }
    item {
        Text(
            text = stringResource(R.string.stock_back_office_note),
            modifier = BelowItem,
            color = LumioColors.textSecondary,
            style = LumioTypography.caption,
        )
    }
}

@Composable
private fun RowsHead(rows: List<StockItem>, filter: StockFilter) {
    val order = when {
        filter != StockFilter.All -> R.string.stock_order_name
        // The rows with a badge stand first.
        rows.first().badge != null -> R.string.stock_order_attention
        else -> null
    }
    SectionHead(
        title = stringResource(R.string.stock_item_count, formatNumber(rows.size.toLong())),
        note = order?.let { stringResource(it) },
        modifier = BelowItem.padding(bottom = LumioSpace.space8),
    )
}

/** With [StockFilter.All] the outlet has no stock at all. */
@Composable
private fun NoRows(filter: StockFilter) {
    val (title, body) = when (filter) {
        StockFilter.All -> R.string.stock_outlet_empty_title to R.string.stock_outlet_empty_body
        StockFilter.Minus -> R.string.stock_none_minus_title to R.string.stock_none_minus_body
        StockFilter.Empty -> R.string.stock_none_empty_title to R.string.stock_none_empty_body
        StockFilter.Low -> R.string.stock_none_low_title to R.string.stock_none_low_body
    }
    IllustratedNotice(
        illustration = when (filter) {
            StockFilter.All -> DesignR.drawable.illustration_no_products
            else -> DesignR.drawable.illustration_stock_all_good
        },
        title = stringResource(title),
        body = stringResource(body),
        modifier = BelowItem,
    )
}
