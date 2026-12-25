package com.app.lumio.owner.feature.alert.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationStateTest {
    @Test
    fun `allowed notifications are on, whatever was refused before`() {
        for (asksPermission in listOf(true, false)) {
            for (refusedBefore in listOf(true, false)) {
                assertEquals(
                    NotificationState.On,
                    state(enabled = true, asksPermission = asksPermission, refusedBefore = refusedBefore),
                )
            }
        }
    }

    @Test
    fun `a blocked channel blocks although the app is allowed`() {
        assertEquals(NotificationState.Blocked, state(enabled = true, channelBlocked = true))
    }

    @Test
    fun `before the first question, or after it was only swiped away, the app can ask`() {
        assertEquals(NotificationState.Off, state())
    }

    @Test
    fun `after one refusal the app can ask again`() {
        for (refusedBefore in listOf(true, false)) {
            assertEquals(NotificationState.Off, state(rationale = true, refusedBefore = refusedBefore))
        }
    }

    @Test
    fun `after the second refusal only the settings help`() {
        assertEquals(NotificationState.Blocked, state(refusedBefore = true))
    }

    @Test
    fun `switched on and off again in the settings, a final refusal still blocks`() {
        assertEquals(NotificationState.On, state(enabled = true, refusedBefore = true))
        assertEquals(NotificationState.Blocked, state(enabled = false, refusedBefore = true))
    }

    @Test
    fun `a blocked channel does not hide that the app can still ask`() {
        assertEquals(NotificationState.Off, state(channelBlocked = true))
    }

    @Test
    fun `below Android 13 there is no question, so off is blocked`() {
        assertEquals(NotificationState.Blocked, state(asksPermission = false))
    }

    private fun state(
        enabled: Boolean = false,
        channelBlocked: Boolean = false,
        asksPermission: Boolean = true,
        rationale: Boolean = false,
        refusedBefore: Boolean = false,
    ) = notificationState(enabled, channelBlocked, asksPermission, rationale, refusedBefore)
}
