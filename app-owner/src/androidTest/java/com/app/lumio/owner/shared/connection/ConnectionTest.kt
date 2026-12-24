package com.app.lumio.owner.shared.connection

import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Switches the airplane mode of the phone, so it needs a phone that is online without it. */
class ConnectionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val connection = DeviceConnection(instrumentation.targetContext)

    @Before
    @After
    fun goOnline() = airplaneMode(false)

    @Test
    fun theFirstValueIsTheStateOfTheMoment() = runBlocking {
        assertEquals(true, withTimeout(30.seconds) { connection.online.first() })

        airplaneMode(true)

        assertEquals(false, withTimeoutOrNull(30.seconds) { connection.online.first() })
    }

    @Test
    fun aChangeArrivesWhileSomeoneListens() = runBlocking {
        val values = mutableListOf<Boolean>()
        val listener = launch { connection.online.collect { values += it } }
        waitUntil(true) { values.lastOrNull() }

        // Only the last value counts, because a phone with Wi-Fi and a SIM can go from one network to the
        // other before it is offline.
        airplaneMode(true)
        waitUntil(false) { values.last() }

        airplaneMode(false)
        waitUntil(true) { values.last() }
        listener.cancelAndJoin()
    }

    @Test
    fun nothingStaysRegisteredWhenNobodyListens() = runBlocking {
        val before = registeredCallbacks()

        val listener = launch { connection.online.collect {} }
        waitUntil(before + 1) { registeredCallbacks() }

        listener.cancelAndJoin()
        waitUntil(before) { registeredCallbacks() }
    }

    private fun airplaneMode(on: Boolean) = runBlocking {
        shell("cmd connectivity airplane-mode ${if (on) "enable" else "disable"}")
        waitUntil(!on) { connection.isOnline() }
    }

    private suspend fun <T> waitUntil(expected: T, actual: () -> T) {
        withTimeoutOrNull(30.seconds) { while (actual() != expected) delay(50.milliseconds) }
        assertEquals(expected, actual())
    }

    /**
     * In the dump a registered request starts with its owner, and a released one with a time. The type
     * in it does not help, because Android can list a default callback as `REQUEST` or `TRACK_DEFAULT`.
     */
    private fun registeredCallbacks() = shell("dumpsys connectivity").lines()
        .count { it.trim().startsWith("uid/pid:${Process.myUid()}/${Process.myPid()} ") }

    private fun shell(command: String) =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .use { it.readBytes().decodeToString() }
}
