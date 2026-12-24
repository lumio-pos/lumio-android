package com.app.lumio.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * The business date of an outlet at [instant]. It starts at [cutoff], a local time in the [zone] of
 * the outlet, so an instant before the cut-off belongs to the previous date.
 */
fun businessDate(instant: Instant, zone: ZoneId, cutoff: LocalTime): LocalDate =
    instant.atZone(zone).toLocalDateTime().minusNanos(cutoff.toNanoOfDay()).toLocalDate()
