package com.app.lumio.owner.shared.outlet

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Duration

/**
 * [zone] and [cutoff] are the values saved last. They apply from [scheduleFrom] on, which can be in
 * the future, and is null when they never changed.
 */
data class Outlet(
    val id: String,
    val name: String,
    val address: String?,
    val phone: String?,
    val zone: ZoneId,
    val cutoff: LocalTime,
    val scheduleFrom: Instant?,
    val isActive: Boolean,
)

interface OutletRepository {
    /** Every outlet the user works in, archived ones too, by name. */
    suspend fun outlets(): OutletsResult
}

sealed interface OutletsResult {
    data class Loaded(val outlets: List<Outlet>) : OutletsResult

    /** The role of the user does not have the permission for outlets. */
    data object NoAccess : OutletsResult

    data object NoConnection : OutletsResult

    /** The next try may come after [retryAfter] at the earliest. */
    data class Failed(val retryAfter: Duration = Duration.ZERO) : OutletsResult
}
