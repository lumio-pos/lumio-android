package com.app.lumio.owner.feature.dashboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.model.formatNumber
import com.app.lumio.owner.R
import com.app.lumio.owner.shared.ui.CardRow
import com.app.lumio.owner.shared.ui.IconChip
import com.app.lumio.owner.shared.ui.SectionHead
import com.app.lumio.owner.shared.ui.SkeletonBlock
import com.app.lumio.owner.shared.ui.Tappable
import com.app.lumio.owner.shared.ui.card
import com.app.lumio.designsystem.R as DesignR

/** What the owner should look at. Low stock is its only row so far. */
@Composable
internal fun LowStockSection(state: LowStockState, onOpenStock: () -> Unit) {
    when (state) {
        LowStockState.Hidden -> Unit
        LowStockState.Loading -> Section(loaded = false) { LowStockSkeleton() }
        is LowStockState.Shown -> Section(loaded = true) { LowStockRow(state, onOpenStock) }
    }
}

@Composable
private fun Section(loaded: Boolean, row: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionHead(stringResource(R.string.dashboard_attention), note = null, Modifier.weight(1f))
            if (loaded) RowCount()
        }
        Box(Modifier.card().padding(LumioSpace.space4)) { row() }
    }
}

@Composable
private fun RowCount() {
    val count = formatNumber(1)
    // A number alone says nothing to somebody who does not see the title beside it.
    val description = stringResource(R.string.dashboard_attention_count, count)
    Text(
        text = count,
        modifier = Modifier.semantics { contentDescription = description },
        color = LumioColors.textSecondary,
        style = LumioTypography.caption,
    )
}

@Composable
private fun LowStockRow(stock: LowStockState.Shown, onOpen: () -> Unit) {
    Tappable(onOpen) { focused ->
        CardRow(
            divided = false,
            focused = focused,
            chip = {
                IconChip(LumioColors.statusWarningBg, DesignR.drawable.ic_package, LumioColors.statusWarningFg)
            },
        ) {
            Text(stringResource(R.string.dashboard_low_stock), style = LumioTypography.titleS)
            Text(
                text = stringResource(
                    R.string.dashboard_low_stock_detail,
                    formatNumber(stock.items.toLong()),
                    formatNumber(stock.outlets.toLong()),
                ),
                color = LumioColors.textSecondary,
                style = LumioTypography.caption,
            )
        }
    }
}

@Composable
private fun LowStockSkeleton() {
    CardRow(divided = false, chip = { IconChip(LumioColors.bgSubtle) }) {
        SkeletonBlock(136.dp, LumioSpace.space12, Modifier.padding(vertical = LumioSpace.space4))
        SkeletonBlock(104.dp, LumioSpace.space8, Modifier.padding(vertical = LumioSpace.space4))
    }
}
