package com.app.lumio.owner.feature.account.ui.outlet

import com.app.lumio.owner.shared.outlet.Outlet
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class OutletsStateTest {
    @Test
    fun `only a day that starts at midnight is the calendar day`() {
        val hints = mapOf(
            LocalTime.of(0, 0) to DayHint.CalendarDay,
            LocalTime.of(0, 1) to DayHint.Before(LocalTime.of(0, 1)),
            LocalTime.of(4, 0) to DayHint.Before(LocalTime.of(4, 0)),
        )
        for ((cutoff, hint) in hints) assertEquals(hint, dayHint(outlet(cutoff = cutoff), NOW))
    }

    @Test
    fun `a change that is still to come wins until the moment it applies`() {
        for (cutoff in listOf(LocalTime.of(0, 0), LocalTime.of(4, 0))) {
            val usual = dayHint(outlet(cutoff = cutoff), NOW)
            val hints = mapOf(
                NOW.plusSeconds(1) to DayHint.ChangesOn(LocalDate.of(2026, 12, 25)),
                NOW to usual,
                NOW.minusSeconds(1) to usual,
            )
            for ((from, hint) in hints) {
                assertEquals("$from", hint, dayHint(outlet(cutoff = cutoff, scheduleFrom = from), NOW))
            }
        }
    }

    @Test
    fun `the date of a change is that of the outlet and not that of the phone`() {
        val zoneOfThePhone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"))
        try {
            // 01.00 on 26 December in WIT, still 23.00 on the 25th in WIB.
            val from = Instant.parse("2026-12-25T16:00:00Z")
            val outlet = outlet(LocalTime.of(1, 0), from, ZoneId.of("Asia/Jayapura"))

            assertEquals(DayHint.ChangesOn(LocalDate.of(2026, 12, 26)), dayHint(outlet, NOW))
        } finally {
            TimeZone.setDefault(zoneOfThePhone)
        }
    }

    private fun outlet(
        cutoff: LocalTime,
        scheduleFrom: Instant? = null,
        zone: ZoneId = ZoneId.of("Asia/Jakarta"),
    ) = Outlet("bintaro", "Bintaro", address = null, phone = null, zone, cutoff, scheduleFrom, isActive = true)

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-25T05:00:00Z")
    }
}
