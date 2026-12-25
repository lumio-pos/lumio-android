package com.app.lumio.owner.feature.alert.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.app.lumio.designsystem.Button
import com.app.lumio.designsystem.ButtonVariant
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSize
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.StatusBanner
import com.app.lumio.designsystem.StatusBannerTone
import com.app.lumio.designsystem.TopBar
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.alert.domain.NotificationState
import com.app.lumio.owner.shared.ui.SectionHead
import kotlinx.coroutines.launch
import com.app.lumio.designsystem.R as DesignR

/**
 * Without a [state], which the phone has not answered yet, the banner and the button are left out.
 * [onOpenSettings] returns false when the phone does not open the page of the app in its settings.
 * [contentPadding] is the room that the bar with the tabs and the sides of the phone take.
 */
@Composable
fun NotificationsScreen(
    state: NotificationState?,
    onTurnOn: () -> Unit,
    onOpenSettings: () -> Boolean,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    // A new state shows that the settings were reached after all.
    var notOpened by rememberSaveable(state) { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    fun openSettings() {
        notOpened = !onOpenSettings()
        // The banner is at the top, and with large text the button is below the first screen.
        if (notOpened) scope.launch { scroll.animateScrollTo(0) }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.notification_title), onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                // Gives its own height to the content as the least, which keeps the button at the bottom.
                .verticalScroll(scroll)
                .padding(contentPadding + PaddingValues(LumioSpace.space16)),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.padding(bottom = LumioSpace.space12),
                verticalArrangement = Arrangement.spacedBy(LumioSpace.space12),
            ) {
                if (notOpened) {
                    StatusBanner(stringResource(R.string.notification_settings_not_opened), Modifier.fillMaxWidth())
                }
                if (state != null) NotificationBanner(state)
                Column(verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
                    SectionHead(stringResource(R.string.notification_types), note = null)
                    LowStockRow()
                }
                Text(
                    text = stringResource(R.string.notification_note),
                    color = LumioColors.textSecondary,
                    style = LumioTypography.caption,
                )
            }
            if (state != null) NotificationButton(state, onTurnOn, ::openSettings)
        }
    }
}

@Composable
private fun NotificationBanner(state: NotificationState) {
    val on = state == NotificationState.On
    StatusBanner(
        message = stringResource(
            when (state) {
                NotificationState.On -> R.string.notification_on_detail
                NotificationState.Off -> R.string.notification_off_detail
                NotificationState.Blocked -> R.string.notification_blocked_detail
            },
        ),
        modifier = Modifier.fillMaxWidth(),
        tone = if (on) StatusBannerTone.Success else StatusBannerTone.Warning,
        title = stringResource(if (on) R.string.notification_on else R.string.notification_off),
    )
}

@Composable
private fun LowStockRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(vertical = LumioSpace.space8),
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space12),
    ) {
        Icon(
            painter = painterResource(DesignR.drawable.ic_package),
            contentDescription = null,
            modifier = Modifier.size(LumioSize.icon20),
            tint = LumioColors.textPrimary,
        )
        Column(Modifier.weight(1f), Arrangement.spacedBy(LumioSpace.space4)) {
            Text(
                text = stringResource(R.string.notification_low_stock),
                color = LumioColors.textPrimary,
                style = LumioTypography.titleS,
            )
            Text(
                text = stringResource(R.string.notification_low_stock_detail),
                color = LumioColors.textSecondary,
                style = LumioTypography.caption,
            )
        }
    }
}

@Composable
private fun NotificationButton(state: NotificationState, onTurnOn: () -> Unit, onOpenSettings: () -> Unit) {
    val asks = state == NotificationState.Off
    Button(
        label = stringResource(if (asks) R.string.notification_turn_on else R.string.notification_open_settings),
        onClick = if (asks) onTurnOn else onOpenSettings,
        modifier = Modifier.fillMaxWidth(),
        variant = if (state == NotificationState.On) ButtonVariant.Secondary else ButtonVariant.Primary,
    )
}
