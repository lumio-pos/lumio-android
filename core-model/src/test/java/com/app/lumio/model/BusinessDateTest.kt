package com.app.lumio.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class BusinessDateTest {
    private val jakarta = ZoneId.of("Asia/Jakarta")
    private val jayapura = ZoneId.of("Asia/Jayapura")
    private val fourInTheMorning = LocalTime.of(4, 0)

    @Test
    fun `without a cut-off the date changes at midnight in the zone of the outlet`() {
        assertEquals("2026-12-24", date("2026-12-24T16:59:59.999Z", jakarta, LocalTime.MIDNIGHT))
        assertEquals("2026-12-25", date("2026-12-24T17:00:00Z", jakarta, LocalTime.MIDNIGHT))
    }

    @Test
    fun `an instant before the cut-off belongs to the previous date`() {
        assertEquals("2026-12-24", date("2026-12-24T20:59:59.999Z", jakarta, fourInTheMorning))
        assertEquals("2026-12-25", date("2026-12-24T21:00:00Z", jakarta, fourInTheMorning))
    }

    @Test
    fun `one instant can have two dates in two zones`() {
        assertEquals("2026-12-24", date("2026-12-24T20:00:00Z", jakarta, fourInTheMorning))
        assertEquals("2026-12-25", date("2026-12-24T20:00:00Z", jayapura, fourInTheMorning))
    }

    private fun date(instant: String, zone: ZoneId, cutoff: LocalTime) =
        businessDate(Instant.parse(instant), zone, cutoff).toString()
}
