package com.app.lumio.owner.feature.account.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.owner.R
import com.app.lumio.owner.shared.ui.CardRow
import com.app.lumio.owner.shared.ui.IconChip
import com.app.lumio.owner.shared.ui.SectionHead
import com.app.lumio.owner.shared.ui.Tappable
import com.app.lumio.owner.shared.ui.card

@Composable
fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
        SectionHead(stringResource(R.string.account_settings), note = null)
        SettingsRows(content)
    }
}

/** The card alone, for a page whose title says what the rows are. */
@Composable
fun SettingsRows(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.card().padding(LumioSpace.space4),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space4),
        content = content,
    )
}

@Composable
fun SettingsRow(@DrawableRes icon: Int?, title: String, detail: String?, onClick: () -> Unit) {
    Tappable(onClick) { focused ->
        CardRow(
            divided = false,
            focused = focused,
            chip = icon?.let { { IconChip(LumioColors.bgSubtle, it, LumioColors.textPrimary) } },
        ) {
            Text(title, style = LumioTypography.titleS)
            if (detail != null) Text(detail, color = LumioColors.textSecondary, style = LumioTypography.caption)
        }
    }
}
