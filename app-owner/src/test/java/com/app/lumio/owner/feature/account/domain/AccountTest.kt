package com.app.lumio.owner.feature.account.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountTest {
    @Test
    fun `the days left count down to 0 on the last day and end there`() {
        val lastDay = LocalDate.of(2027, 1, 10)
        val expected = mapOf(
            LocalDate.of(2026, 12, 20) to 21,
            LocalDate.of(2027, 1, 9) to 1,
            LocalDate.of(2027, 1, 10) to 0,
            LocalDate.of(2027, 1, 11) to null,
        )

        for ((today, days) in expected) assertEquals("$today", days, daysLeft(lastDay, today))
    }
}
