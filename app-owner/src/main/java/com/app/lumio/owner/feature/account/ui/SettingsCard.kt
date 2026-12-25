package com.app.lumio.owner.feature.account.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.owner.R
import com.app.lumio.owner.shared.ui.CardRow
import com.app.lumio.owner.shared.ui.CardSection
import com.app.lumio.owner.shared.ui.IconChip
import com.app.lumio.owner.shared.ui.Tappable

@Composable
fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    CardSection(stringResource(R.string.account_settings), note = null, modifier = modifier, rows = content)
}

/** [warning] colors the chip, for a setting that needs attention. */
@Composable
fun SettingsRow(
    @DrawableRes icon: Int?,
    title: String,
    detail: String?,
    onClick: () -> Unit,
    warning: Boolean = false,
) {
    val chipFill = if (warning) LumioColors.statusWarningBg else LumioColors.bgSubtle
    val iconColor = if (warning) LumioColors.statusWarningFg else LumioColors.textPrimary
    Tappable(onClick) { focused ->
        CardRow(
            divided = false,
            focused = focused,
            chip = icon?.let { { IconChip(chipFill, it, iconColor) } },
        ) {
            Text(title, style = LumioTypography.titleS)
            if (detail != null) Text(detail, color = LumioColors.textSecondary, style = LumioTypography.caption)
        }
    }
}
