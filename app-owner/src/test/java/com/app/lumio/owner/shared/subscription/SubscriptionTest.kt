package com.app.lumio.owner.shared.subscription

import com.app.lumio.network.SubscriptionStatus
import com.app.lumio.owner.shared.subscription.Subscription.Active
import com.app.lumio.owner.shared.subscription.Subscription.Grace
import com.app.lumio.owner.shared.subscription.Subscription.ReadOnly
import com.app.lumio.owner.shared.subscription.Subscription.Trial
import java.time.LocalDate
import java.util.TimeZone
import kotlin.time.Instant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class SubscriptionTest {
    private val phoneZone = TimeZone.getDefault()

    /** Two hours ahead of WIB, so a day of the phone's zone would show. */
    @Before
    fun putThePhoneInWit() = TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jayapura"))

    @After
    fun putThePhoneBack() = TimeZone.setDefault(phoneZone)

    @Test
    fun aTrialNamesItsLastDay() {
        assertEquals(Trial(day("2027-01-10")), ending("trial", "2027-01-10T09:00:00Z"))
        assertEquals(Trial(day("2027-01-23")), ending("trial", "2027-01-23T12:59:51.142Z"))
        assertEquals(Trial(day("2027-01-10")), ending("trial", "2027-01-10T17:00:00Z"))
        assertEquals(Trial(day("2027-01-11")), ending("trial", "2027-01-10T17:00:00.001Z"))
    }

    @Test
    fun aPaidPeriodNamesItsLastDay() {
        assertEquals(Active(day("2027-01-31")), ending("active", "2027-01-31T16:59:59.999Z"))
        assertEquals(Active(day("2027-01-31")), ending("active", "2027-01-31T17:00:00Z"))
        assertEquals(Active(day("2027-02-01")), ending("active", "2027-01-31T17:00:00.001Z"))
        assertEquals(Active(day("2026-12-31")), ending("active", "2026-12-31T17:00:00Z"))
        assertEquals(Active(day("2028-02-29")), ending("active", "2028-02-29T17:00:00Z"))
        assertEquals(Active(day("2027-01-31")), ending("active", "2027-01-31T15:30:00Z"))
    }

    @Test
    fun aGracePeriodNamesTheFirstDayWithoutSales() {
        assertEquals(Grace(day("2027-01-02")), ending("grace", "2027-01-02T16:59:59.999Z"))
        assertEquals(Grace(day("2027-01-03")), ending("grace", "2027-01-02T17:00:00Z"))
        assertEquals(Grace(day("2027-02-01")), ending("grace", "2027-01-31T17:00:00Z"))
        assertEquals(Grace(day("2026-12-31")), ending("grace", "2026-12-31T16:59:59.999Z"))
        assertEquals(Grace(day("2027-01-01")), ending("grace", "2026-12-31T17:00:00Z"))
        assertEquals(Grace(day("2027-01-02")), ending("grace", "2027-01-02T15:30:00Z"))
    }

    @Test
    fun readOnlyNamesTheDayItBegan() {
        assertEquals(ReadOnly(day("2026-12-18")), readOnlySince("2026-12-18T16:59:59.999Z"))
        assertEquals(ReadOnly(day("2026-12-19")), readOnlySince("2026-12-18T17:00:00Z"))
        assertEquals(ReadOnly(day("2027-01-01")), readOnlySince("2026-12-31T17:00:00Z"))
    }

    @Test
    fun aStateWithoutTheEndItNeedsIsUnknown() {
        for (state in listOf("trial", "active", "grace")) assertNull(state, ending(state, null))
    }

    @Test
    fun aStateOfANewerApiIsUnknown() {
        assertNull(ending("paused", "2027-01-10T09:00:00Z"))
    }

    private fun day(text: String) = LocalDate.parse(text)

    private fun ending(state: String, end: String?) =
        SubscriptionStatus(state, end?.let(Instant::parse), Instant.parse("2026-12-01T00:00:00Z")).toSubscription()

    private fun readOnlySince(instant: String) =
        SubscriptionStatus("read_only", null, Instant.parse(instant)).toSubscription()
}
