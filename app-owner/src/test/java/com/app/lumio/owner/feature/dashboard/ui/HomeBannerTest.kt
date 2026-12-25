package com.app.lumio.owner.feature.dashboard.ui

import com.app.lumio.owner.feature.dashboard.domain.LiveStatus
import com.app.lumio.owner.feature.dashboard.domain.Sales
import com.app.lumio.owner.feature.dashboard.domain.TodaySales
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import com.app.lumio.owner.shared.stale.StaleReason
import com.app.lumio.owner.shared.subscription.Subscription
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeBannerTest {
    private val sales = TodaySales(emptyList(), Sales(0, 0, 0), Instant.parse("2026-12-20T06:58:00Z"))
    private val day = LocalDate.of(2027, 1, 3)
    private val grace = Subscription.Grace(day)
    private val readOnly = Subscription.ReadOnly(day)

    private val offline = HomeBanner.Stale(StaleReason.Offline, sales.generatedAt)
    private val noAnswer = HomeBanner.Stale(StaleReason.NoAnswer, sales.generatedAt)

    @Test
    fun `only grace and read-only have a banner`() {
        assertEquals(HomeBanner.Grace(day), homeBanner(null, grace, null))
        assertEquals(HomeBanner.ReadOnly(day), homeBanner(null, readOnly, null))
        for (quiet in listOf(Subscription.Trial(day), Subscription.Active(day), null)) {
            assertNull("$quiet", homeBanner(null, quiet, null))
        }
    }

    @Test
    fun `old figures come before the subscription`() {
        assertEquals(offline, homeBanner(offline, grace, null))
        assertEquals(offline, homeBanner(offline, readOnly, null))
    }

    @Test
    fun `a closed grace period hides only itself`() {
        assertNull(homeBanner(null, grace, closed = grace))
        val later = Subscription.Grace(day.plusDays(1))
        assertEquals(HomeBanner.Grace(day.plusDays(1)), homeBanner(null, later, closed = grace))
        assertEquals(HomeBanner.ReadOnly(day), homeBanner(null, readOnly, closed = grace))
    }

    @Test
    fun `offline shows at once and the others only after long`() {
        assertStale(LiveStatus.Offline, soon = offline, long = offline)
        assertStale(LiveStatus.Connecting, soon = null, long = noAnswer)
        assertStale(LiveStatus.Failed, soon = null, long = noAnswer)
        assertStale(LiveStatus.Live, soon = null, long = null)
        assertStale(LiveStatus.NotAllowed, soon = null, long = null)
    }

    @Test
    fun `a banner that shows stays until the figures are live or not allowed`() {
        val stays = setOf(LiveStatus.Connecting, LiveStatus.Failed)
        for (status in LiveStatus.entries - LiveStatus.Offline) {
            val expected = noAnswer.takeIf { status in stays }
            assertEquals("$status", expected, staleBanner(TodayState(sales, status), false, before = noAnswer))
        }
        assertEquals(offline, staleBanner(TodayState(sales, LiveStatus.Offline), false, before = noAnswer))
    }

    @Test
    fun `without figures nothing is old`() {
        for (status in LiveStatus.entries) {
            assertNull("$status", staleBanner(TodayState(null, status), notLiveForLong = true, before = offline))
        }
    }

    private fun assertStale(status: LiveStatus, soon: HomeBanner?, long: HomeBanner?) {
        val today = TodayState(sales, status)
        assertEquals("$status", soon, staleBanner(today, notLiveForLong = false, before = null))
        assertEquals("$status", long, staleBanner(today, notLiveForLong = true, before = null))
    }
}
