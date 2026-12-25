package com.app.lumio.owner.feature.alert.ui

import com.app.lumio.owner.feature.alert.domain.NotificationAccess
import com.app.lumio.owner.feature.alert.domain.NotificationState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationsViewModelTest {
    private val access = FakeAccess()
    private val viewModel = NotificationsViewModel(access, CoroutineScope(Dispatchers.Unconfined))

    @Test
    fun `nothing is said until the phone has answered`() {
        assertNull(viewModel.state)
        viewModel.refresh(rationale = false)
        assertNull(viewModel.state)

        access.reads[0].answer.complete(NotificationState.Off)

        assertEquals(NotificationState.Off, viewModel.state)
    }

    @Test
    fun `each refresh asks again with what Android says, and the last state stays meanwhile`() {
        viewModel.refresh(rationale = false)
        access.reads[0].answer.complete(NotificationState.Off)

        viewModel.refresh(rationale = true)
        assertEquals(listOf(false, true), access.reads.map { it.rationale })
        assertEquals(NotificationState.Off, viewModel.state)

        access.reads[1].answer.complete(NotificationState.On)
        assertEquals(NotificationState.On, viewModel.state)
    }

    @Test
    fun `the late answer of an older read is dropped`() {
        viewModel.refresh(rationale = false)
        viewModel.refresh(rationale = false)

        access.reads[1].answer.complete(NotificationState.On)
        access.reads[0].answer.complete(NotificationState.Off)

        assertEquals(NotificationState.On, viewModel.state)
    }

    private class Read(val rationale: Boolean) {
        val answer = CompletableDeferred<NotificationState>()
    }

    private class FakeAccess : NotificationAccess {
        val reads = mutableListOf<Read>()

        override suspend fun state(rationale: Boolean): NotificationState {
            val read = Read(rationale)
            reads += read
            return read.answer.await()
        }
    }
}
