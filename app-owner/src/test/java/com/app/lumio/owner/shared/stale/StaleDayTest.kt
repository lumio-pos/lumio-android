package com.app.lumio.owner.shared.stale

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaleDayTest {
    private val wib = ZoneId.of("Asia/Jakarta")
    private val wit = ZoneId.of("Asia/Jayapura")
    private val today = LocalDate.of(2026, 12, 20)

    @Test
    fun aTimeOfTodayIsTheSameDay() {
        assertFalse(isOtherDay(Instant.parse("2026-12-20T06:58:00Z"), today, wib))
    }

    @Test
    fun theDayChangesAtMidnightOfTheZone() {
        assertTrue(isOtherDay(Instant.parse("2026-12-19T16:59:59Z"), today, wib))
        assertFalse(isOtherDay(Instant.parse("2026-12-19T17:00:00Z"), today, wib))
    }

    @Test
    fun oneInstantCanBeTodayInOneZoneAndYesterdayInAnother() {
        val readAt = Instant.parse("2026-12-19T15:30:00Z")

        assertTrue(isOtherDay(readAt, today, wib))
        assertFalse(isOtherDay(readAt, today, wit))
    }

    @Test
    fun aTimeAfterTodayIsAnotherDayBecauseThePhoneClockCanBeBehind() {
        assertTrue(isOtherDay(Instant.parse("2026-12-21T06:58:00Z"), today, wib))
    }
}
