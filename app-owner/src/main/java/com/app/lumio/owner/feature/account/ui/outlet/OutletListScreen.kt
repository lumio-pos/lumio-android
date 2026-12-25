package com.app.lumio.owner.feature.account.ui.outlet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.TopBar
import com.app.lumio.model.formatNumber
import com.app.lumio.model.zoneAbbreviation
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.account.ui.StaleData
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.ui.CardRow
import com.app.lumio.owner.shared.ui.CardSection
import com.app.lumio.owner.shared.ui.IconChip
import com.app.lumio.owner.shared.ui.LoadFailed
import com.app.lumio.owner.shared.ui.Message
import com.app.lumio.owner.shared.ui.NoAccess
import com.app.lumio.owner.shared.ui.SkeletonBlock
import com.app.lumio.owner.shared.ui.Tappable
import com.app.lumio.designsystem.R as DesignR

/** The widths of a name and its address. */
private val SkeletonRows = listOf(152.dp to 208.dp, 164.dp to 184.dp, 144.dp to 196.dp, 156.dp to 208.dp)

@Composable
fun OutletListScreen(
    state: OutletsState,
    onOutlet: (Outlet) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    Column(Modifier.fillMaxSize().background(LumioColors.bgApp)) {
        TopBar(stringResource(R.string.outlet_title), onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding + PaddingValues(LumioSpace.space16)),
            verticalArrangement = Arrangement.spacedBy(LumioSpace.space12),
        ) {
            when (state) {
                OutletsState.Loading -> LoadingOutlets()
                OutletsState.Failed -> LoadFailed(onRetry)
                OutletsState.NoAccess -> NoAccess(stringResource(R.string.outlet_no_access), body = null)
                is OutletsState.Loaded -> LoadedOutlets(state, onOutlet)
            }
        }
    }
}

@Composable
private fun LoadedOutlets(state: OutletsState.Loaded, onOutlet: (Outlet) -> Unit) {
    if (state.stale != null) StaleData(state.stale, state.readAt)
    if (state.active.isEmpty() && state.archived.isEmpty()) {
        Message(
            title = stringResource(R.string.outlet_empty_title),
            body = stringResource(R.string.outlet_empty_body),
            modifier = Modifier.padding(top = LumioSpace.space24),
        )
        return
    }
    OutletSection(stringResource(R.string.outlet_active), state.active, onOutlet)
    OutletSection(stringResource(R.string.outlet_archived), state.archived, onOutlet)
    SecondaryText(stringResource(R.string.outlet_list_note))
}

@Composable
private fun OutletSection(title: String, outlets: List<Outlet>, onOutlet: (Outlet) -> Unit) {
    if (outlets.isEmpty()) return
    CardSection(title, note = formatNumber(outlets.size.toLong())) {
        for (outlet in outlets) key(outlet.id) { OutletRow(outlet, onClick = { onOutlet(outlet) }) }
    }
}

@Composable
private fun OutletRow(outlet: Outlet, onClick: () -> Unit) {
    val (fill, tint) = if (outlet.isActive) {
        LumioColors.bgSelected to LumioColors.textBrand
    } else {
        LumioColors.bgSubtle to LumioColors.textSecondary
    }
    Tappable(onClick) { focused ->
        CardRow(
            divided = false,
            focused = focused,
            chip = { IconChip(fill, DesignR.drawable.ic_storefront, tint) },
        ) {
            Row(
                // Makes the side padding of the row 12 at the end too.
                modifier = Modifier.padding(end = LumioSpace.space4),
                horizontalArrangement = Arrangement.spacedBy(LumioSpace.space12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(LumioSpace.space4)) {
                    Text(outlet.name, style = LumioTypography.titleS)
                    if (outlet.address != null) SecondaryText(outlet.address)
                }
                SecondaryText(zoneAbbreviation(outlet.zone))
            }
        }
    }
}

@Composable
private fun SecondaryText(text: String) {
    Text(text, color = LumioColors.textSecondary, style = LumioTypography.caption)
}

@Composable
private fun LoadingOutlets() {
    CardSection(stringResource(R.string.outlet_active), note = null) {
        for ((name, address) in SkeletonRows) {
            CardRow(divided = false, chip = { IconChip(LumioColors.bgSubtle) }) {
                Column(verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
                    SkeletonBlock(name, LumioSpace.space16)
                    SkeletonBlock(address, LumioSpace.space12)
                }
            }
        }
    }
}
