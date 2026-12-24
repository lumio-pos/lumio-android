package com.app.lumio.owner.shared.connection

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Runs [attempt] until it returns null, with a pause that doubles from 2 seconds up to a minute. Else
 * [attempt] returns how long the API asks to wait at least. The caller cancels it when the page no longer
 * shows or the connection is gone.
 */
suspend fun retryWithPauses(wait: suspend (Duration) -> Unit, attempt: suspend () -> Duration?) {
    var pause = FIRST_PAUSE
    while (true) {
        val atLeast = attempt() ?: return
        wait(maxOf(pause, atLeast))
        pause = minOf(pause * 2, LONGEST_PAUSE)
    }
}

private val FIRST_PAUSE = 2.seconds
private val LONGEST_PAUSE = 60.seconds
