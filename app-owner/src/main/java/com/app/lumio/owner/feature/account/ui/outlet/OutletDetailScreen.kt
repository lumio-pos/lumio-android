package com.app.lumio.owner.feature.account.ui.outlet

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.Badge
import com.app.lumio.designsystem.BadgeTone
import com.app.lumio.designsystem.Button
import com.app.lumio.designsystem.ButtonVariant
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.TopBar
import com.app.lumio.model.formatDate
import com.app.lumio.model.formatTime
import com.app.lumio.model.unbroken
import com.app.lumio.model.zoneAbbreviation
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.account.ui.StaleData
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.ui.LoadFailed
import com.app.lumio.owner.shared.ui.NoAccess
import com.app.lumio.owner.shared.ui.SkeletonBlock
import com.app.lumio.owner.shared.ui.card
import java.time.Instant
import java.time.ZoneId

/** [fallbackName] names the outlet while its data is not there. */
@Composable
fun OutletDetailScreen(
    state: OutletsState,
    outletId: String,
    fallbackName: String,
    now: Instant,
    canOpenReceipts: Boolean,
    onSales: (Outlet) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val outlet = (state as? OutletsState.Loaded)?.run { (active + archived).find { it.id == outletId } }
    Column(Modifier.fillMaxSize().background(LumioColors.bgApp)) {
        TopBar(outlet?.name ?: fallbackName, onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding + PaddingValues(LumioSpace.space16)),
            verticalArrangement = Arrangement.spacedBy(LumioSpace.space12),
        ) {
            when (state) {
                OutletsState.Loading -> LoadingOutlet(fallbackName)
                OutletsState.Failed -> LoadFailed(onRetry)
                OutletsState.NoAccess -> NoAccess(stringResource(R.string.outlet_no_access), body = null)
                is OutletsState.Loaded -> {
                    if (state.stale != null) StaleData(state.stale, state.readAt)
                    if (outlet == null) {
                        NoAccess(
                            title = stringResource(R.string.outlet_gone),
                            body = null,
                            // The data goes away without a tap.
                            modifier = Modifier.semantics(mergeDescendants = true) {
                                liveRegion = LiveRegionMode.Polite
                            },
                        )
                    } else {
                        OutletFacts(outlet, now)
                        // The sales of an archived outlet are only in its receipts.
                        if (outlet.isActive || canOpenReceipts) SalesButton(onClick = { onSales(outlet) })
                        BackOfficeNote(outlet.isActive)
                    }
                }
            }
        }
    }
}

@Composable
private fun OutletFacts(outlet: Outlet, now: Instant) {
    FactsCard(outlet.name) {
        Field(R.string.outlet_status) {
            if (outlet.isActive) {
                Badge(stringResource(R.string.outlet_active), tone = BadgeTone.Success)
            } else {
                Badge(stringResource(R.string.outlet_archived))
            }
        }
        Field(R.string.outlet_address) { Value(outlet.address ?: stringResource(R.string.outlet_missing_value)) }
        Field(R.string.outlet_phone) { Value(outlet.phone ?: stringResource(R.string.outlet_missing_value)) }
        Field(R.string.outlet_zone) {
            val zone = outlet.zone
            Value(stringResource(R.string.outlet_zone_value, zoneAbbreviation(zone), utcOffset(zone, now)))
        }
        Field(R.string.outlet_day_start) {
            Value(formatTime(outlet.cutoff))
            SecondaryText(dayHintText(dayHint(outlet, now)))
        }
    }
}

/** `+8` for a zone that is eight hours ahead. */
private fun utcOffset(zone: ZoneId, now: Instant): String =
    zone.rules.getOffset(now).id.removeSuffix(":00").replace("+0", "+")

@Composable
private fun dayHintText(hint: DayHint): String = when (hint) {
    is DayHint.Before -> stringResource(R.string.outlet_day_before, formatTime(hint.cutoff))
    DayHint.CalendarDay -> stringResource(R.string.outlet_day_calendar)
    is DayHint.ChangesOn -> stringResource(R.string.outlet_day_change, formatDate(hint.date).unbroken())
}

@Composable
private fun SalesButton(onClick: () -> Unit) {
    Button(
        label = stringResource(R.string.outlet_sales),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        variant = ButtonVariant.Secondary,
    )
}

@Composable
private fun BackOfficeNote(isActive: Boolean) {
    SecondaryText(stringResource(if (isActive) R.string.outlet_active_note else R.string.outlet_archived_note))
}

/** The labels and the name are known, so only the values are missing. */
@Composable
private fun LoadingOutlet(name: String) {
    FactsCard(name) {
        Field(R.string.outlet_status) { SkeletonBlock(LumioSpace.space64, LumioSpace.space24) }
        Field(R.string.outlet_address) { LoadingValue(208.dp) }
        Field(R.string.outlet_phone) { LoadingValue(152.dp) }
        Field(R.string.outlet_zone) { LoadingValue(104.dp) }
        Field(R.string.outlet_day_start) { LoadingValue(LumioSpace.space48) }
    }
}

@Composable
private fun LoadingValue(width: Dp) {
    SkeletonBlock(width, LumioSpace.space16, Modifier.padding(vertical = LumioSpace.space4))
}

@Composable
private fun FactsCard(name: String, fields: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.card().padding(LumioSpace.space16),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space16),
    ) {
        // The bar cuts a long name.
        Text(name, style = LumioTypography.titleS)
        fields()
    }
}

@Composable
private fun Field(@StringRes label: Int, value: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space4),
    ) {
        SecondaryText(stringResource(label))
        value()
    }
}

@Composable
private fun Value(text: String) {
    Text(text, style = LumioTypography.bodyL)
}

@Composable
private fun SecondaryText(text: String) {
    Text(text, color = LumioColors.textSecondary, style = LumioTypography.caption)
}
