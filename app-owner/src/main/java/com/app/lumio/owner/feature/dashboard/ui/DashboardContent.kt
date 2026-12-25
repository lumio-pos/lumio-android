package com.app.lumio.owner.feature.dashboard.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioRadius
import com.app.lumio.designsystem.LumioSize
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.StatusBanner
import com.app.lumio.designsystem.StatusBannerTone
import com.app.lumio.model.formatDate
import com.app.lumio.model.formatNumber
import com.app.lumio.model.formatPercent
import com.app.lumio.model.formatRupiah
import com.app.lumio.model.formatTime
import com.app.lumio.model.weekdayName
import com.app.lumio.model.zoneAbbreviation
import com.app.lumio.owner.R
import com.app.lumio.owner.shared.stale.StaleBanner
import com.app.lumio.owner.shared.ui.LoadFailed
import com.app.lumio.owner.shared.ui.NoAccess
import com.app.lumio.owner.shared.ui.SkeletonBlock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import com.app.lumio.designsystem.R as DesignR

/** From this font scale on, the amount of an outlet stands below its name. */
private const val LargeFontScale = 1.5f

/** The widths of the name and the detail in each row while the outlets load. */
private val SkeletonRows = listOf(136.dp to 104.dp, 152.dp to 120.dp, 128.dp to 96.dp, 144.dp to 112.dp)

/** [now] is the clock of the phone, because the greeting is for its reader and not for an outlet. */
@Composable
internal fun DashboardContent(
    state: DashboardUiState,
    businessName: String?,
    now: LocalDateTime,
    banner: HomeBanner?,
    isReadOnly: Boolean,
    onRetry: () -> Unit,
    onCloseBanner: () -> Unit,
    contentPadding: PaddingValues,
) {
    Column(
        Modifier
            .fillMaxSize()
            // Outside the scroll, so that no text runs under the clock.
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        Greeting(businessName, now)
        Column(Modifier.padding(LumioSpace.space16), Arrangement.spacedBy(LumioSpace.space16)) {
            if (banner != null) Banner(banner, onCloseBanner)
            when (state) {
                DashboardUiState.Loading -> LoadingFigures()
                DashboardUiState.Failed -> LoadFailed(onRetry)
                DashboardUiState.NoPermission -> NoAccess(
                    title = stringResource(R.string.dashboard_no_access_title),
                    body = stringResource(R.string.dashboard_no_access_body),
                )
                is DashboardUiState.Figures -> Figures(state, isReadOnly)
            }
        }
    }
}

@Composable
private fun Banner(banner: HomeBanner, onClose: () -> Unit) {
    when (banner) {
        is HomeBanner.Stale -> StaleBanner(banner.reason, banner.readAt)
        is HomeBanner.Grace -> StatusBanner(
            message = stringResource(R.string.dashboard_banner_grace, unbroken(banner.stopsOn, withYear = true)),
            tone = StatusBannerTone.Warning,
            title = stringResource(R.string.dashboard_banner_grace_title),
            onClose = onClose,
        )
        is HomeBanner.ReadOnly -> StatusBanner(
            message = stringResource(R.string.dashboard_banner_read_only),
            tone = StatusBannerTone.Error,
            title = stringResource(R.string.dashboard_banner_read_only_title, unbroken(banner.since)),
        )
    }
}

/** With no-break spaces, so that a date moves to the next line as a whole. */
private fun unbroken(date: LocalDate, withYear: Boolean = false) = formatDate(date, withYear).replace(' ', '\u00A0')

@Composable
private fun Greeting(businessName: String?, now: LocalDateTime) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = LumioSpace.space16, top = LumioSpace.space8, end = LumioSpace.space16),
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(LumioSpace.space4)) {
            Text(
                // Without a name the line keeps its height, so that nothing moves when the name comes.
                text = businessName.orEmpty(),
                modifier = if (businessName == null) Modifier else Modifier.semantics { heading() },
                style = LumioTypography.titleL,
            )
            Text(
                text = stringResource(
                    R.string.dashboard_greeting,
                    stringResource(dayPart(now.toLocalTime()).greeting),
                    weekdayName(now.toLocalDate()),
                    formatDate(now.toLocalDate()),
                ),
                color = LumioColors.textSecondary,
                style = LumioTypography.bodyM,
            )
        }
        Image(painterResource(DesignR.drawable.illustration_sales_report_intro), contentDescription = null)
    }
}

private val DayPart.greeting: Int
    get() = when (this) {
        DayPart.Morning -> R.string.dashboard_morning
        DayPart.Midday -> R.string.dashboard_midday
        DayPart.Afternoon -> R.string.dashboard_afternoon
        DayPart.Night -> R.string.dashboard_night
    }

@Composable
private fun Figures(figures: DashboardUiState.Figures, isReadOnly: Boolean) {
    NetSalesCard(LumioColors.bgSelected, liveSince = figures.readAt.takeIf { figures.isLive }) {
        Amount(figures.netSales, LumioTypography.headline)
        HorizontalDivider(color = LumioColors.borderDefault)
        if (figures.hasActivity) {
            Stats {
                Stat(stringResource(R.string.dashboard_sales_count)) {
                    Text(formatNumber(figures.salesCount.toLong()), style = LumioTypography.titleS)
                }
                if (figures.average != null) {
                    Stat(stringResource(R.string.dashboard_average)) { Amount(figures.average) }
                }
                Stat(stringResource(R.string.dashboard_refund)) { Amount(figures.refund) }
            }
        } else {
            NoSales(isReadOnly)
        }
    }
    if (figures.outlets.isNotEmpty()) {
        OutletSection(count = figures.outlets.size) {
            figures.outlets.forEachIndexed { index, outlet ->
                key(outlet.id) { OutletRow(outlet, divided = index > 0) }
            }
        }
    }
}

/** What the app knows by itself is real text. Only what the server sends is a block. */
@Composable
private fun LoadingFigures() {
    NetSalesCard(LumioColors.bgSurface, liveSince = null) {
        SkeletonBlock(200.dp, 28.dp, Modifier.padding(vertical = LumioSpace.space4))
        HorizontalDivider(color = LumioColors.borderDefault)
        Stats {
            Stat(stringResource(R.string.dashboard_sales_count)) { StatSkeleton(LumioSpace.space32) }
            Stat(stringResource(R.string.dashboard_average)) { StatSkeleton(LumioSpace.space64) }
            Stat(stringResource(R.string.dashboard_refund)) { StatSkeleton(LumioSpace.space64) }
        }
    }
    OutletSection(count = null) {
        SkeletonRows.forEachIndexed { index, (name, detail) ->
            CardRow(icon = null, divided = index > 0) {
                Row(Modifier.fillMaxWidth().padding(vertical = LumioSpace.space4), Arrangement.SpaceBetween) {
                    SkeletonBlock(name, LumioSpace.space12)
                    SkeletonBlock(80.dp, LumioSpace.space12)
                }
                SkeletonBlock(detail, LumioSpace.space8, Modifier.padding(vertical = LumioSpace.space4))
            }
        }
    }
}

@Composable
private fun StatSkeleton(width: Dp) {
    SkeletonBlock(width, 14.dp, Modifier.padding(top = LumioSpace.space2, bottom = LumioSpace.space4))
}

/** [liveSince] is null while the figures do not follow the sales. */
@Composable
private fun NetSalesCard(fill: Color, liveSince: Instant?, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.card(fill).padding(LumioSpace.space16),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space12),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(LumioSpace.space4),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.dashboard_net_sales),
                modifier = Modifier.padding(end = LumioSpace.space8),
                color = LumioColors.textSecondary,
                style = LumioTypography.bodyM,
            )
            if (liveSince != null) Live(liveSince)
        }
        content()
    }
}

@Composable
private fun Live(readAt: Instant) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(LumioSpace.space8).background(LumioColors.statusSuccessFg, CircleShape))
        Text(
            text = stringResource(
                R.string.dashboard_live,
                formatTime(readAt.atZone(ZoneId.systemDefault()).toLocalTime()),
            ),
            color = LumioColors.textSecondary,
            style = LumioTypography.caption,
        )
    }
}

@Composable
private fun Stats(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space24),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space8),
    ) { content() }
}

@Composable
private fun Stat(label: String, value: @Composable () -> Unit) {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space2),
    ) {
        Text(label, color = LumioColors.textSecondary, style = LumioTypography.caption)
        value()
    }
}

@Composable
private fun NoSales(isReadOnly: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(DesignR.drawable.illustration_no_sales), contentDescription = null)
        Column(Modifier.weight(1f), Arrangement.spacedBy(LumioSpace.space4)) {
            Text(stringResource(R.string.dashboard_no_sales_title), style = LumioTypography.titleS)
            Text(
                text = stringResource(
                    if (isReadOnly) R.string.dashboard_no_sales_read_only else R.string.dashboard_no_sales_body,
                ),
                color = LumioColors.textSecondary,
                style = LumioTypography.bodyM,
            )
        }
    }
}

/** [count] is null while the outlets load. */
@Composable
private fun OutletSection(count: Int?, rows: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.dashboard_outlets),
                modifier = Modifier.weight(1f).semantics { heading() },
                style = LumioTypography.titleS,
            )
            if (count != null) {
                Text(
                    text = stringResource(R.string.dashboard_outlet_count, formatNumber(count.toLong())),
                    color = LumioColors.textSecondary,
                    style = LumioTypography.caption,
                )
            }
        }
        Column(
            modifier = Modifier.card(LumioColors.bgSurface).padding(LumioSpace.space4),
            verticalArrangement = Arrangement.spacedBy(LumioSpace.space4),
            content = rows,
        )
    }
}

@Composable
private fun OutletRow(outlet: OutletFigures, divided: Boolean) {
    CardRow(DesignR.drawable.ic_storefront, divided, Modifier.semantics(mergeDescendants = true) {}) {
        if (LocalDensity.current.fontScale < LargeFontScale) {
            Row(horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
                Text(outlet.name, Modifier.weight(1f), style = LumioTypography.titleS)
                Amount(outlet.netSales)
            }
        } else {
            Text(outlet.name, style = LumioTypography.titleS)
            Amount(outlet.netSales)
        }
        Text(
            text = listOfNotNull(
                stringResource(R.string.dashboard_outlet_sales, formatNumber(outlet.salesCount.toLong())),
                outlet.share?.let(::formatPercent),
                outlet.zone?.let(::zoneAbbreviation),
            ).joinToString(" · "),
            color = LumioColors.textSecondary,
            style = LumioTypography.caption,
        )
        if (outlet.share != null) ShareBar(outlet.share)
    }
}

@Composable
private fun ShareBar(percent: Long) {
    val shape = RoundedCornerShape(LumioRadius.radiusFull)
    Box(Modifier.fillMaxWidth().background(LumioColors.bgSubtle, shape)) {
        Box(
            Modifier
                .fillMaxWidth(percent / 100f)
                .height(LumioSpace.space4)
                .background(LumioColors.textDisabled, shape),
        )
    }
}

/** A row of a card with an icon in front. Without an [icon] the chip is a block that loads. */
@Composable
private fun CardRow(
    icon: Int?,
    divided: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier) {
        Row(
            modifier = Modifier.padding(
                start = LumioSpace.space12,
                top = LumioSpace.space12,
                end = LumioSpace.space8,
                bottom = LumioSpace.space12,
            ),
            horizontalArrangement = Arrangement.spacedBy(LumioSpace.space12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(LumioSpace.space40)
                    .background(
                        if (icon == null) LumioColors.bgSubtle else LumioColors.bgSelected,
                        RoundedCornerShape(LumioRadius.radius12),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = null,
                        modifier = Modifier.size(LumioSize.icon20),
                        tint = LumioColors.textBrand,
                    )
                }
            }
            Column(Modifier.weight(1f), Arrangement.spacedBy(LumioSpace.space4), content = content)
        }
        if (divided) HorizontalDivider(color = LumioColors.borderDefault)
    }
}

/** On one line, and smaller when it does not fit, because a number that breaks is read wrongly. */
@Composable
private fun Amount(amount: Long, style: TextStyle = LumioTypography.titleS) {
    // At a large font scale 13 digits do not fit in `caption` either, so the smallest size is that of
    // `caption` without the font scale.
    val smallest = LumioTypography.caption.fontSize / LocalDensity.current.fontScale.coerceAtLeast(1f)
    Text(
        text = formatRupiah(amount),
        autoSize = TextAutoSize.StepBased(minFontSize = smallest, maxFontSize = style.fontSize),
        maxLines = 1,
        style = style,
    )
}

private fun Modifier.card(fill: Color): Modifier {
    val shape = RoundedCornerShape(LumioRadius.radius16)
    return fillMaxWidth().background(fill, shape).border(1.dp, LumioColors.borderDefault, shape)
}
