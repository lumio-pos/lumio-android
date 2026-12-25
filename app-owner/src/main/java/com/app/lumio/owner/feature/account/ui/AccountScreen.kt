package com.app.lumio.owner.feature.account.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.app.lumio.designsystem.Button
import com.app.lumio.designsystem.ButtonVariant
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioRadius
import com.app.lumio.designsystem.LumioSize
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.StatusBanner
import com.app.lumio.designsystem.StatusBannerTone
import com.app.lumio.designsystem.TopBar
import com.app.lumio.model.formatDate
import com.app.lumio.model.formatNumber
import com.app.lumio.model.unbroken
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.account.domain.Account
import com.app.lumio.owner.feature.account.domain.Role
import com.app.lumio.owner.feature.account.domain.daysLeft
import com.app.lumio.owner.feature.account.ui.outlet.OutletsState
import com.app.lumio.owner.shared.subscription.Subscription
import com.app.lumio.owner.shared.subscription.billingZone
import com.app.lumio.owner.shared.ui.LoadFailed
import com.app.lumio.owner.shared.ui.SectionHead
import com.app.lumio.owner.shared.ui.SkeletonBlock
import com.app.lumio.owner.shared.ui.card
import java.time.LocalDate
import com.app.lumio.designsystem.R as DesignR

/**
 * [contentPadding] is the room that the bar with the tabs and the sides of the phone take. [outlets] is null
 * when the user may not see them, and [notificationsOn] until the phone has answered.
 */
@Composable
fun AccountScreen(
    viewModel: AccountViewModel,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    notificationsOn: Boolean?,
    onNotifications: () -> Unit,
    version: String,
    onAbout: () -> Unit,
    outlets: OutletsState?,
    onOutlets: () -> Unit,
    contentPadding: PaddingValues,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.follow() }
    }
    AccountContent(
        state = viewModel.state,
        onRetry = onRetry,
        onSignOut = onSignOut,
        notificationsOn = notificationsOn,
        onNotifications = onNotifications,
        version = version,
        onAbout = onAbout,
        outlets = outlets,
        onOutlets = onOutlets,
        contentPadding = contentPadding,
    )
}

@Composable
internal fun AccountContent(
    state: AccountState,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    notificationsOn: Boolean?,
    onNotifications: () -> Unit,
    version: String,
    onAbout: () -> Unit,
    outlets: OutletsState?,
    onOutlets: () -> Unit,
    contentPadding: PaddingValues,
) {
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.tab_account))
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                // Gives its own height to the content as the least, which keeps the button at the bottom.
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(LumioSpace.space16),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.padding(bottom = LumioSpace.space12),
                verticalArrangement = Arrangement.spacedBy(LumioSpace.space12),
            ) {
                when (state) {
                    AccountState.Loading -> LoadingAccount()
                    AccountState.Failed -> LoadFailed(onRetry)
                    is AccountState.Loaded -> LoadedAccount(state)
                }
                // No row needs the account, so the card does not wait for it.
                SettingsCard(Modifier.ignoreTapsRightAfter(state::class)) {
                    if (outlets != null) {
                        SettingsRow(
                            icon = DesignR.drawable.ic_storefront,
                            title = stringResource(R.string.outlet_title),
                            detail = outletCounts(outlets),
                            onClick = onOutlets,
                        )
                    }
                    SettingsRow(
                        icon = when (notificationsOn) {
                            false -> DesignR.drawable.ic_bell_slash
                            else -> DesignR.drawable.ic_bell
                        },
                        title = stringResource(R.string.notification_title),
                        detail = when (notificationsOn) {
                            true -> stringResource(R.string.notification_on)
                            false -> stringResource(R.string.notification_off)
                            null -> null
                        },
                        onClick = onNotifications,
                        warning = notificationsOn == false,
                    )
                    SettingsRow(
                        icon = DesignR.drawable.ic_info,
                        title = stringResource(R.string.about_title),
                        detail = stringResource(R.string.about_row_detail, version),
                        onClick = onAbout,
                    )
                }
                if (state is AccountState.Loaded) BackOfficeNote(state.account.managesBilling)
            }
            Button(
                label = stringResource(R.string.sign_out),
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth(),
                variant = ButtonVariant.Secondary,
                leadingIcon = painterResource(DesignR.drawable.ic_sign_out),
            )
        }
    }
}

/**
 * A new [pageKind] moves the card, and the second tap of a double tap on "Coba lagi" would land on one of its
 * rows. So a finger that comes down within the time of a double tap does nothing.
 */
@Composable
private fun Modifier.ignoreTapsRightAfter(pageKind: Any): Modifier {
    val changedAt = remember(pageKind) { SystemClock.uptimeMillis() }
    return pointerInput(changedAt) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.uptimeMillis - changedAt < viewConfiguration.doubleTapTimeoutMillis) down.consume()
        }
    }
}

@Composable
private fun LoadedAccount(state: AccountState.Loaded) {
    val account = state.account
    if (state.stale != null) StaleData(state.stale, state.readAt)
    ProfileCard(account)
    if (account.subscription != null) {
        SubscriptionSection {
            SubscriptionBanner(
                subscription = account.subscription,
                managesBilling = account.managesBilling,
                today = state.now.atZone(billingZone).toLocalDate(),
            )
        }
    }
}

/** Null until the outlets are read. */
@Composable
private fun outletCounts(outlets: OutletsState): String? {
    if (outlets !is OutletsState.Loaded) return null
    val active = formatNumber(outlets.active.size.toLong())
    return when {
        outlets.archived.isNotEmpty() ->
            stringResource(R.string.outlet_count_both, active, formatNumber(outlets.archived.size.toLong()))
        outlets.active.isNotEmpty() -> stringResource(R.string.outlet_count_active, active)
        else -> stringResource(R.string.outlet_empty_title)
    }
}

@Composable
private fun BackOfficeNote(managesBilling: Boolean) {
    Text(
        text = stringResource(if (managesBilling) R.string.account_note_owner else R.string.account_note_staff),
        color = LumioColors.textSecondary,
        style = LumioTypography.caption,
    )
}

@Composable
private fun ProfileCard(account: Account) {
    CardWithChip(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        chip = {
            Box(
                modifier = Modifier
                    .size(LumioSize.control48)
                    .background(LumioColors.bgSelected, RoundedCornerShape(LumioRadius.radius12)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(DesignR.drawable.ic_storefront_fill),
                    contentDescription = null,
                    modifier = Modifier.size(LumioSize.icon24),
                    tint = LumioColors.textBrand,
                )
            }
        },
    ) {
        Text(account.businessName, style = LumioTypography.titleM)
        Text(account.email, color = LumioColors.textSecondary, style = LumioTypography.bodyM)
        Text(
            text = stringResource(R.string.account_role_line, roleName(account.role), outlets(account)),
            color = LumioColors.textSecondary,
            style = LumioTypography.caption,
        )
    }
}

@Composable
private fun roleName(role: Role): String = when (role) {
    Role.Owner -> stringResource(R.string.account_role_owner)
    Role.Manager -> stringResource(R.string.account_role_manager)
    Role.Cashier -> stringResource(R.string.account_role_cashier)
    is Role.Named -> role.name
}

@Composable
private fun outlets(account: Account): String =
    if (account.role == Role.Owner) {
        stringResource(R.string.account_all_outlets)
    } else {
        stringResource(R.string.account_outlets, formatNumber(account.outletCount.toLong()))
    }

@Composable
private fun SubscriptionBanner(subscription: Subscription, managesBilling: Boolean, today: LocalDate) {
    val inBackOffice = stringResource(R.string.account_in_back_office)
    val whoPays = if (managesBilling) inBackOffice else stringResource(R.string.account_ask_owner)
    when (subscription) {
        is Subscription.Trial -> SubscriptionBanner(
            StatusBannerTone.Neutral,
            stringResource(R.string.account_trial, formatDate(subscription.lastDay, withYear = true).unbroken()),
            daysLeftText(subscription.lastDay, today),
            inBackOffice,
        )
        is Subscription.Active -> SubscriptionBanner(
            StatusBannerTone.Success,
            stringResource(R.string.account_active, formatDate(subscription.lastDay, withYear = true).unbroken()),
            inBackOffice,
        )
        is Subscription.Grace -> SubscriptionBanner(
            StatusBannerTone.Warning,
            stringResource(R.string.account_grace),
            stringResource(R.string.account_grace_effect, formatDate(subscription.stopsOn, withYear = true).unbroken()),
            whoPays,
        )
        is Subscription.ReadOnly -> SubscriptionBanner(
            StatusBannerTone.Error,
            stringResource(R.string.account_read_only, formatDate(subscription.since).unbroken()),
            stringResource(R.string.account_read_only_effect),
            whoPays,
        )
    }
}

@Composable
private fun SubscriptionBanner(tone: StatusBannerTone, title: String, vararg sentences: String?) {
    StatusBanner(
        message = sentences.filterNotNull().joinToString(" "),
        tone = tone,
        title = title,
    )
}

/** Null when the trial is over, because old data can still say that it runs. */
@Composable
private fun daysLeftText(lastDay: LocalDate, today: LocalDate): String? =
    when (val days = daysLeft(lastDay, today)) {
        null -> null
        0 -> stringResource(R.string.account_last_day)
        else -> stringResource(R.string.account_days_left, formatNumber(days.toLong()))
    }

@Composable
private fun LoadingAccount() {
    CardWithChip(chip = { Block(Modifier.size(LumioSize.control48)) }) {
        SkeletonBlock(152.dp, LumioSpace.space16, Modifier.padding(vertical = LumioSpace.space4))
        SkeletonBlock(184.dp, LumioSpace.space12, Modifier.padding(vertical = LumioSpace.space4))
        SkeletonBlock(128.dp, LumioSpace.space8, Modifier.padding(vertical = LumioSpace.space4))
    }
    SubscriptionSection { Block(Modifier.fillMaxWidth().height(LumioSize.control56)) }
}

/** Stands for a shape that is still loading. */
@Composable
private fun Block(modifier: Modifier) {
    Box(modifier.background(LumioColors.bgSubtle, RoundedCornerShape(LumioRadius.radius12)))
}

@Composable
private fun SubscriptionSection(banner: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
        SectionHead(stringResource(R.string.account_subscription), note = null)
        banner()
    }
}

@Composable
internal fun CardWithChip(
    chip: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    lines: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier = modifier.card().padding(LumioSpace.space16),
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chip()
        Column(Modifier.weight(1f), Arrangement.spacedBy(LumioSpace.space4), content = lines)
    }
}
