package com.app.lumio.owner.feature.stock.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.Menu
import com.app.lumio.designsystem.MenuItem
import com.app.lumio.designsystem.TextFieldPicker
import com.app.lumio.designsystem.TopBar
import com.app.lumio.model.formatNumber
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.stock.domain.OutletAlerts
import com.app.lumio.owner.shared.stale.StaleBanner
import com.app.lumio.owner.shared.ui.IllustratedNotice
import com.app.lumio.owner.shared.ui.LoadFailed
import com.app.lumio.owner.shared.ui.NoAccess
import com.app.lumio.owner.shared.ui.SectionHead
import com.app.lumio.owner.shared.ui.SkeletonBlock
import com.app.lumio.designsystem.R as DesignR

/** The widths of the name and the quantity in each row while the stock loads, one list for each outlet. */
private val SkeletonSections = listOf(
    listOf(152.dp to 64.dp, 112.dp to 48.dp, 168.dp to 48.dp, 184.dp to 40.dp),
    listOf(104.dp to 56.dp, 88.dp to 40.dp),
)

/** [contentPadding] is the room that the bar with the tabs and the sides of the screen take. */
@Composable
fun StockScreen(state: StockState, contentPadding: PaddingValues, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.tab_stock))
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = contentPadding + PaddingValues(vertical = LumioSpace.space16),
        ) {
            if (state == StockState.NoAccess) {
                item {
                    NoAccess(
                        title = stringResource(R.string.stock_no_access_title),
                        body = stringResource(R.string.stock_no_access_body),
                        modifier = Modifier.padding(horizontal = LumioSpace.space16),
                    )
                }
                return@LazyColumn
            }
            // One item, because the list would keep the picker at the top and a new banner out of view.
            item {
                Column(
                    modifier = Modifier.padding(horizontal = LumioSpace.space16),
                    verticalArrangement = Arrangement.spacedBy(LumioSpace.space16),
                ) {
                    if (state is StockState.Loaded && state.stale != null) {
                        StaleBanner(state.stale, state.readAt)
                    }
                    OutletPicker()
                }
            }
            when (state) {
                StockState.Loading -> loadingStock()
                StockState.Failed -> item { LoadFailed(onRetry, BelowItem) }
                is StockState.Loaded ->
                    if (state.outlets.isEmpty()) item { AllGood() } else lowStock(state.outlets)
            }
        }
    }
}

private val BelowItem = Modifier.padding(
    start = LumioSpace.space16,
    top = LumioSpace.space16,
    end = LumioSpace.space16,
)

@Composable
private fun OutletPicker() {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        TextFieldPicker(
            value = stringResource(R.string.stock_all_outlets),
            label = stringResource(R.string.stock_outlet_label),
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = painterResource(DesignR.drawable.ic_storefront),
            labelVisible = false,
        )
        Menu(open, onDismissRequest = { open = false }) {
            MenuItem(stringResource(R.string.stock_all_outlets), selected = true, onClick = {})
        }
    }
}

private fun LazyListScope.lowStock(outlets: List<OutletAlerts>) {
    item { Intro() }
    for (outlet in outlets) {
        item(key = outlet.outletId, contentType = "head") {
            SectionHead(
                title = outlet.outletName,
                note = stringResource(R.string.stock_item_count, formatNumber(outlet.items.size.toLong())),
                modifier = BelowItem.padding(bottom = LumioSpace.space8),
            )
        }
        itemsIndexed(
            items = outlet.items,
            // An item can be low in two outlets.
            key = { _, item -> outlet.outletId + item.id },
            contentType = { _, _ -> "row" },
        ) { index, item ->
            StockRow(item, first = index == 0, last = index == outlet.items.lastIndex)
        }
    }
}

/** What the app knows by itself is real text. Only what the server sends is a block. */
private fun LazyListScope.loadingStock() {
    item { Intro() }
    for (rows in SkeletonSections) {
        item { HeadSkeleton() }
        itemsIndexed(rows) { index, (name, onHand) ->
            StockRowSkeleton(name, onHand, first = index == 0, last = index == rows.lastIndex)
        }
    }
}

@Composable
private fun Intro() {
    Text(
        text = stringResource(R.string.stock_all_outlets_intro),
        modifier = BelowItem,
        color = LumioColors.textSecondary,
        style = LumioTypography.bodyM,
    )
}

@Composable
private fun HeadSkeleton() {
    Row(
        modifier = BelowItem.fillMaxWidth().padding(bottom = LumioSpace.space8),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBlock(144.dp, LumioSpace.space16, Modifier.padding(vertical = LumioSpace.space2))
        SkeletonBlock(56.dp, LumioSpace.space12)
    }
}

@Composable
private fun AllGood() {
    IllustratedNotice(
        illustration = DesignR.drawable.illustration_stock_all_good,
        title = stringResource(R.string.stock_all_good_title),
        body = stringResource(R.string.stock_all_good_body),
        modifier = BelowItem,
    )
}
