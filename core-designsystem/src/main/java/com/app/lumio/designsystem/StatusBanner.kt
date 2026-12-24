package com.app.lumio.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

enum class StatusBannerTone(internal val fill: Color, internal val icon: Int, internal val iconColor: Color) {
    Neutral(LumioColors.bgSubtle, R.drawable.ic_info, LumioColors.textSecondary),
    Success(LumioColors.statusSuccessBg, R.drawable.ic_check_circle, LumioColors.statusSuccessFg),
    Warning(LumioColors.statusWarningBg, R.drawable.ic_warning, LumioColors.statusWarningFg),
    Error(LumioColors.statusErrorBg, R.drawable.ic_warning_circle, LumioColors.statusErrorFg),
}

/**
 * A message that stays while a condition lasts. It says what happened and what it means. It is as wide as
 * the space it gets. [icon] replaces the icon of the tone when another one says more.
 */
@Composable
fun StatusBanner(
    message: String,
    modifier: Modifier = Modifier,
    tone: StatusBannerTone = StatusBannerTone.Neutral,
    icon: Painter = painterResource(tone.icon),
) {
    Surface(
        modifier = modifier.heightIn(min = LumioSize.control48),
        shape = RoundedCornerShape(LumioRadius.radius12),
        color = tone.fill,
        contentColor = LumioColors.textPrimary,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = LumioSpace.space16, vertical = LumioSpace.space8),
            horizontalArrangement = Arrangement.spacedBy(LumioSpace.space12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(LumioSize.icon24),
                tint = tone.iconColor,
            )
            Text(
                text = message,
                modifier = Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                style = LumioTypography.bodyM,
            )
        }
    }
}

@Preview(name = "Font 100%", showBackground = true)
@Preview(name = "Font 200%", showBackground = true, fontScale = 2f)
@Composable
private fun StatusBannerPreview() {
    Column(Modifier.width(360.dp).padding(LumioSpace.space16), Arrangement.spacedBy(LumioSpace.space16)) {
        for (tone in StatusBannerTone.entries) {
            StatusBanner("Semua transaksi sudah terkirim.", tone = tone)
            StatusBanner("Offline. Transaksi tetap tersimpan dan dikirim saat tersambung lagi.", tone = tone)
        }
        StatusBanner("Sambungkan ke internet untuk masuk.", icon = painterResource(R.drawable.ic_wifi_slash))
    }
}
