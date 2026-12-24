package com.app.lumio.owner.shared.stale

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.app.lumio.designsystem.StatusBanner
import com.app.lumio.model.formatDate
import com.app.lumio.model.formatTime
import com.app.lumio.model.unbroken
import com.app.lumio.owner.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import com.app.lumio.designsystem.R as DesignR

/** Says why the figures on the screen are old, and that they were read at [readAt]. */
@Composable
fun StaleBanner(reason: StaleReason, readAt: Instant, modifier: Modifier = Modifier) {
    val time = staleTime(readAt)
    when (reason) {
        StaleReason.Offline -> StatusBanner(
            message = stringResource(R.string.stale_offline, time),
            modifier = modifier,
            icon = painterResource(DesignR.drawable.ic_wifi_slash),
        )
        StaleReason.NoAnswer -> StatusBanner(stringResource(R.string.stale_no_answer, time), modifier)
    }
}

/**
 * `pukul 13.58` in the time zone of the phone, or `19 Des pukul 13.58` when that was not today.
 * No-break spaces keep the date and the time whole at the end of a line.
 */
@Composable
fun staleTime(readAt: Instant): String {
    var now by remember(readAt) { mutableStateOf(ZonedDateTime.now()) }
    // An app that comes back the next morning has the same readAt, so nothing else would add the date.
    LifecycleResumeEffect(readAt) {
        now = ZonedDateTime.now()
        onPauseOrDispose {}
    }
    val read = readAt.atZone(now.zone)
    val time = formatTime(read.toLocalTime())
    return if (isOtherDay(readAt, now.toLocalDate(), now.zone)) {
        stringResource(R.string.stale_time_other_day, formatDate(read.toLocalDate()).unbroken(), time)
    } else {
        stringResource(R.string.stale_time, time)
    }
}

internal fun isOtherDay(readAt: Instant, today: LocalDate, zone: ZoneId): Boolean =
    readAt.atZone(zone).toLocalDate() != today
