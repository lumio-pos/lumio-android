package com.app.lumio.owner.feature.alert.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.PaddingValues
import androidx.lifecycle.Lifecycle
import androidx.test.platform.app.InstrumentationRegistry
import com.app.lumio.designsystem.LumioTheme
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.feature.alert.domain.NotificationAccess
import com.app.lumio.owner.feature.alert.domain.NotificationState
import com.app.lumio.owner.feature.alert.ui.NotificationsPage
import com.app.lumio.owner.feature.alert.ui.NotificationsViewModel
import com.app.lumio.owner.shell
import com.app.lumio.owner.waitUntil
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runners.MethodSorters

/**
 * Uses the real permission and its real dialog. In the order of the names, because Android takes a permission
 * back only by ending the process: the test that starts without it has to be the first.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class DeviceNotificationAccessTest {
    @get:Rule
    val screen = ScreenRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val refusal = File(context.noBackupFilesDir, "notifications-refused")
    private val hasQuestion = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    private val access = CountingAccess(DeviceNotificationAccess(context, LOW_STOCK_CHANNEL))
    private val viewModel = NotificationsViewModel(access)

    @Before
    fun forgetTheRefusal() {
        refusal.delete()
    }

    @Test
    fun aSecondRefusalIsFinalUntilTheSettingsAllowIt() = runBlocking(Dispatchers.Main) {
        assumeTrue("Android asks since version 13", hasQuestion)
        assertFalse(
            "The permission is granted already. Before this test: adb shell pm revoke ${context.packageName} $PERMISSION",
            manager.areNotificationsEnabled(),
        )
        for (flag in listOf("user-set", "user-fixed")) {
            shell("pm clear-permission-flags ${context.packageName} $PERMISSION $flag")
        }
        showPage()
        waitUntil(true) { OFF in screen.texts() }

        // Only left, which is no refusal.
        screen.tap(TURN_ON)
        waitForQuestion()
        readAfter { withContext(Dispatchers.IO) { shell("input keyevent BACK") } }
        assertEquals(NotificationState.Off, viewModel.state)
        assertFalse(refusal.exists())

        screen.tap(TURN_ON)
        val refuse = waitForQuestion()
        readAfter { press(refuse) }
        assertEquals(NotificationState.Off, viewModel.state)
        assertTrue(refusal.exists())

        screen.tap(TURN_ON)
        val refuseForGood = waitForQuestion()
        readAfter { press(refuseForGood) }
        assertEquals(NotificationState.Blocked, viewModel.state)
        waitUntil(true) { BLOCKED in screen.texts() }

        screen.activity.moveTaskToBack(true)
        waitUntil(Lifecycle.State.CREATED) { screen.activity.lifecycle.currentState }
        allow()
        screen.bringToFront()
        waitUntil(true) { ON in screen.texts() }
        assertTrue("Android 13 keeps the refusal when notifications go off again", refusal.exists())
    }

    @Test
    fun theChannelOfTheAlertsCanBeBlockedOnItsOwn() = runBlocking {
        allow()
        waitUntil(true) { manager.areNotificationsEnabled() }
        manager.createNotificationChannel(
            NotificationChannel(BLOCKED_CHANNEL, BLOCKED_CHANNEL, NotificationManager.IMPORTANCE_NONE),
        )
        try {
            assertEquals(NotificationState.Blocked, state(BLOCKED_CHANNEL))
            assertEquals("the channel of the app", NotificationState.On, state(LOW_STOCK_CHANNEL))
            assertEquals("a channel that is not there", NotificationState.On, state("unknown"))
        } finally {
            manager.deleteNotificationChannel(BLOCKED_CHANNEL)
        }
    }

    @Test
    fun theSettingsListTheChannelBeforeTheFirstAlert() {
        val channel = manager.getNotificationChannel(LOW_STOCK_CHANNEL)

        assertEquals("Stok menipis", channel.name.toString())
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
    }

    private suspend fun state(channel: String) = DeviceNotificationAccess(context, channel).state(rationale = false)

    private fun showPage() = screen.show {
        LumioTheme { NotificationsPage(viewModel, onBack = {}, contentPadding = PaddingValues()) }
    }

    private suspend fun allow() {
        if (hasQuestion) {
            withContext(Dispatchers.IO) {
                instrumentation.uiAutomation.grantRuntimePermission(context.packageName, PERMISSION)
            }
        }
    }

    /** Returns the button that refuses. */
    private suspend fun waitForQuestion(): AccessibilityNodeInfo = withContext(Dispatchers.IO) {
        withTimeout(30.seconds) {
            var button = refuseButton()
            while (button == null) {
                delay(100.milliseconds)
                button = refuseButton()
            }
            button
        }
    }

    /** The second question has a refuse button of its own. */
    private fun refuseButton(): AccessibilityNodeInfo? {
        val window = instrumentation.uiAutomation.rootInActiveWindow ?: return null
        return listOf("permission_deny_button", "permission_deny_and_dont_ask_again_button")
            .flatMap { window.findAccessibilityNodeInfosByViewId("com.android.permissioncontroller:id/$it") }
            .firstOrNull()
    }

    private suspend fun press(button: AccessibilityNodeInfo) = withContext(Dispatchers.IO) {
        button.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    /** The text can be the one from before the question, so this waits for the read at the resume. */
    private suspend fun readAfter(answer: suspend () -> Unit) {
        val before = access.reads
        answer()
        waitUntil(true) { access.reads > before }
    }

    private class CountingAccess(private val device: NotificationAccess) : NotificationAccess {
        var reads = 0

        override suspend fun state(rationale: Boolean) = device.state(rationale).also { reads++ }
    }

    private companion object {
        const val PERMISSION = Manifest.permission.POST_NOTIFICATIONS
        const val BLOCKED_CHANNEL = "blocked-by-the-test"
        const val TURN_ON = "Nyalakan notifikasi"
        const val ON = "Kabar dari outlet kamu masuk ke HP ini."
        const val OFF = "Kabar stok tidak masuk."
        const val BLOCKED = "Diblokir di pengaturan Android. Izinkan Lumio dan \"Stok menipis\" di sana."
    }
}
