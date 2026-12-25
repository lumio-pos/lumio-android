package com.app.lumio.owner.feature.alert.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.app.lumio.designsystem.LumioTheme
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.feature.alert.domain.NotificationState
import com.app.lumio.owner.isCut
import com.app.lumio.owner.texts
import com.app.lumio.owner.waitUntil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class NotificationsScreenTest {
    @get:Rule
    val screen = ScreenRule()

    private var state by mutableStateOf<NotificationState?>(null)
    private val taps = mutableListOf<String>()
    private var hasSettings = true

    @Test
    fun eachStateSaysWhatItMeans() = runBlocking(Dispatchers.Main) {
        for ((state, texts) in STATES) {
            show(state)
            waitUntil(texts + ALWAYS) { shownTexts() }
        }
    }

    @Test
    fun theButtonAsksOnlyWhileAndroidWouldStillAsk() = runBlocking(Dispatchers.Main) {
        val buttons = mapOf(
            NotificationState.On to (OPEN_SETTINGS to "settings"),
            NotificationState.Off to (TURN_ON to "ask"),
            NotificationState.Blocked to (OPEN_SETTINGS to "settings"),
        )
        for ((state, button) in buttons) {
            val (label, action) = button
            show(state)
            waitUntil(listOf(label)) { buttons() }

            taps.clear()
            screen.tap(label)

            assertEquals("$state", listOf(action), taps)
        }
    }

    @Test
    fun aPhoneWithoutThatSettingsPageSaysWhereToGoUntilItOpens() = runBlocking(Dispatchers.Main) {
        for (state in listOf(NotificationState.On, NotificationState.Blocked)) {
            show(state)
            waitUntil(listOf(OPEN_SETTINGS)) { buttons() }

            hasSettings = false
            screen.tap(OPEN_SETTINGS)
            waitUntil(true) { NO_SETTINGS in screen.texts() }

            hasSettings = true
            screen.tap(OPEN_SETTINGS)
            waitUntil(false) { NO_SETTINGS in screen.texts() }
        }
    }

    @Test
    fun theHintAboutTheSettingsGoesWhenTheStateChanges() = runBlocking(Dispatchers.Main) {
        show(NotificationState.Blocked)
        waitUntil(listOf(OPEN_SETTINGS)) { buttons() }
        hasSettings = false
        screen.tap(OPEN_SETTINGS)
        waitUntil(true) { NO_SETTINGS in screen.texts() }

        state = NotificationState.On

        waitUntil(false) { NO_SETTINGS in screen.texts() }
    }

    @Test
    fun withoutAStateThePageSaysNothingAboutThePhoneAndCanBeLeft() = runBlocking(Dispatchers.Main) {
        show(null)

        waitUntil(ALWAYS) { shownTexts() }
        assertEquals(emptyList<String>(), buttons())
        screen.nodes()
            .single { "Kembali" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
            .config[SemanticsActions.OnClick].action!!.invoke()
        assertEquals(listOf("back"), taps)
    }

    @Test
    fun noTextIsCutOffWithLargeText() = runBlocking(Dispatchers.Main) {
        for ((state, texts) in STATES) {
            show(state, fontScale = 2f)
            waitUntil(texts + ALWAYS) { shownTexts() }

            for (node in screen.nodes(merged = false)) {
                val layoutOf = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: continue
                val layouts = mutableListOf<TextLayoutResult>()
                layoutOf(layouts)
                for (layout in layouts) assertFalse(layout.layoutInput.text.text, layout.isCut())
            }
        }
    }

    /** The label of the button is left out, because its own test names it. */
    private fun shownTexts() = screen.texts().filter { it != TURN_ON && it != OPEN_SETTINGS }.toSet()

    private fun buttons() =
        screen.nodes().filter { SemanticsActions.OnClick in it.config }.flatMap { it.texts() }

    private fun show(shown: NotificationState?, fontScale: Float = 1f) {
        state = shown
        screen.show {
            LumioTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    NotificationsScreen(
                        state = state,
                        onTurnOn = { taps += "ask" },
                        onOpenSettings = {
                            taps += "settings"
                            hasSettings
                        },
                        onBack = { taps += "back" },
                        contentPadding = PaddingValues(),
                    )
                }
            }
        }
    }

    private companion object {
        const val TURN_ON = "Nyalakan notifikasi"
        const val OPEN_SETTINGS = "Buka pengaturan Android"
        const val NO_SETTINGS =
            "Pengaturan tidak bisa dibuka dari sini. Buka Pengaturan Android, lalu pilih Lumio."
        val ALWAYS = setOf(
            "Notifikasi",
            "Yang dikirim",
            "Stok menipis",
            "Saat barang sampai di batas stok",
            "Jenis notifikasi tidak bisa dipilih satu per satu. Notifikasi berhenti saat kamu keluar dari akun.",
        )
        val STATES = mapOf(
            NotificationState.On to setOf("Aktif di HP ini", "Kabar dari outlet kamu masuk ke HP ini."),
            NotificationState.Off to setOf("Mati di HP ini", "Kabar stok tidak masuk."),
            NotificationState.Blocked to setOf(
                "Mati di HP ini",
                "Diblokir di pengaturan Android. Izinkan Lumio dan \"Stok menipis\" di sana.",
            ),
        )
    }
}
