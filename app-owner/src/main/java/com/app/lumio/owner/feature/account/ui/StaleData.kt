package com.app.lumio.owner.feature.account.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.app.lumio.designsystem.StatusBanner
import com.app.lumio.owner.R
import com.app.lumio.owner.shared.stale.StaleReason
import com.app.lumio.owner.shared.stale.staleTime
import java.time.Instant
import com.app.lumio.designsystem.R as DesignR

/** The banner over old data on a page without figures. */
@Composable
internal fun StaleData(reason: StaleReason, readAt: Instant) {
    val time = staleTime(readAt)
    when (reason) {
        StaleReason.Offline -> StatusBanner(
            message = stringResource(R.string.account_offline, time),
            icon = painterResource(DesignR.drawable.ic_wifi_slash),
        )
        StaleReason.NoAnswer -> StatusBanner(stringResource(R.string.account_no_answer, time))
    }
}
