package com.app.lumio.cashier.feature.sale.domain

import com.app.lumio.model.businessDate
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DiscountPeriodTest {
    private val christmas = DiscountPeriod(LocalDate.parse("2026-12-24"), LocalDate.parse("2026-12-26"))

    @Test
    fun `the first and the last day are included`() {
        val days = listOf("2026-12-23", "2026-12-24", "2026-12-25", "2026-12-26", "2026-12-27")

        assertEquals(
            listOf("2026-12-24", "2026-12-25", "2026-12-26"),
            days.filter { LocalDate.parse(it) in christmas },
        )
    }

    @Test
    fun `a first day that is null has no limit`() {
        val period = christmas.copy(startsOn = null)

        assertEquals(true, LocalDate.parse("2020-01-01") in period)
        assertEquals(false, LocalDate.parse("2026-12-27") in period)
    }

    @Test
    fun `a last day that is null has no limit`() {
        val period = christmas.copy(endsOn = null)

        assertEquals(false, LocalDate.parse("2026-12-23") in period)
        assertEquals(true, LocalDate.parse("2030-01-01") in period)
    }

    @Test
    fun `the first day starts and the last day ends at the cut-off of the outlet`() {
        assertEquals(false, isOfferedAt("2026-12-24T03:59:59"))
        assertEquals(true, isOfferedAt("2026-12-24T04:00:00"))
        assertEquals(true, isOfferedAt("2026-12-27T03:59:59"))
        assertEquals(false, isOfferedAt("2026-12-27T04:00:00"))
    }

    /** The outlet is in WITA, UTC+8, and its cut-off is 04:00. */
    private fun isOfferedAt(localTime: String) =
        businessDate(Instant.parse("$localTime+08:00"), ZoneId.of("Asia/Makassar"), LocalTime.of(4, 0)) in christmas
}
