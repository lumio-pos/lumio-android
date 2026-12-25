package com.app.lumio.owner.feature.account.ui.outlet

import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.stale.StaleReason
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

sealed interface OutletsState {
    data object Loading : OutletsState

    data object Failed : OutletsState

    data object NoAccess : OutletsState

    /** Both lists are by name. [stale] says why a read after [readAt] brought nothing newer. */
    data class Loaded(
        val active: List<Outlet>,
        val archived: List<Outlet>,
        val readAt: Instant,
        val stale: StaleReason?,
    ) : OutletsState
}

/** What the page says about the start of the business day. */
sealed interface DayHint {
    /** Sales before [cutoff] count for the day before. */
    data class Before(val cutoff: LocalTime) : DayHint

    data object CalendarDay : DayHint

    /** The zone and the time on the page apply only from [date] on. */
    data class ChangesOn(val date: LocalDate) : DayHint
}

fun dayHint(outlet: Outlet, now: Instant): DayHint {
    val from = outlet.scheduleFrom
    return when {
        // The API does not send the old values, so nothing can be said about the days until then.
        from != null && now.isBefore(from) -> DayHint.ChangesOn(from.atZone(outlet.zone).toLocalDate())
        outlet.cutoff == LocalTime.MIDNIGHT -> DayHint.CalendarDay
        else -> DayHint.Before(outlet.cutoff)
    }
}
