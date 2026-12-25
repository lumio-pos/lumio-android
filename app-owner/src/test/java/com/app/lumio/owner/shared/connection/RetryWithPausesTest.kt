package com.app.lumio.owner.shared.connection

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class RetryWithPausesTest {
    @Test
    fun `the pauses double up to a minute, until an attempt needs no other`() {
        val answers = List(7) { Duration.ZERO } + null

        assertEquals(listOf(2, 4, 8, 16, 32, 60, 60).map { it.seconds }, pauses(answers))
        assertEquals(emptyList<Duration>(), pauses(listOf(null)))
    }

    @Test
    fun `a pause is at least as long as the API asks, and the next one grows as before`() {
        val answers = listOf(90.seconds, Duration.ZERO, 5.seconds, null)

        assertEquals(listOf(90, 4, 8).map { it.seconds }, pauses(answers))
    }

    /** What it waits for when the attempts return [answers]. Fails when it does not take all of them. */
    private fun pauses(answers: List<Duration?>): List<Duration> {
        val left = answers.toMutableList()
        val pauses = mutableListOf<Duration>()
        runBlocking { retryWithPauses(wait = { pauses += it }) { left.removeAt(0) } }
        assertEquals(emptyList<Duration?>(), left)
        return pauses
    }
}
