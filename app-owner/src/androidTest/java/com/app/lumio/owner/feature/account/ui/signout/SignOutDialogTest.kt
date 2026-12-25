package com.app.lumio.owner.feature.account.ui.signout

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import com.app.lumio.designsystem.LumioTheme
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.texts
import com.app.lumio.owner.waitUntil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class SignOutDialogTest {
    @get:Rule
    val screen = ScreenRule()

    /** The dialog has a window of its own, which [ScreenRule] does not read. */
    private val roots = mutableListOf<ViewRootForTest>()
    private var state by mutableStateOf(SignOutState(SignOutStep.Confirm))
    private var confirmed = 0
    private var dismissed = 0

    @Before
    fun collectWindows() {
        ViewRootForTest.onViewCreatedCallback = { roots += it }
    }

    @After
    fun stopCollecting() {
        ViewRootForTest.onViewCreatedCallback = null
    }

    @Test
    fun theButtonsConfirmAndCancelInEveryStep() = runBlocking(Dispatchers.Main) {
        show()
        for ((index, step) in SignOutStep.entries.withIndex()) {
            state = SignOutState(step)
            waitUntil(TEXTS.getValue(step)) { texts() }

            tap(TEXTS.getValue(step).last())
            waitUntil(index + 1) { confirmed }
            tap("Batal")
            waitUntil(index + 1) { dismissed }
        }
    }

    @Test
    fun whileItSignsOutTheTextsStayAndTheButtonsAreOff() = runBlocking(Dispatchers.Main) {
        show()
        for ((step, texts) in TEXTS) {
            state = SignOutState(step)
            waitUntil(texts) { texts() }

            state = SignOutState(step, loading = true)

            waitUntil(true) { texts.takeLast(2).all(::isOff) }
            assertEquals(texts, texts())
        }
    }

    /** TalkBack reads a new window by itself, and nothing else tells its user that the sign-out failed. */
    @Test
    fun everyFailureOpensANewWindow() = runBlocking(Dispatchers.Main) {
        show()
        // The same failure again counts too: offline, "Coba lagi" and still offline.
        val steps = listOf(SignOutStep.Offline, SignOutStep.Offline, SignOutStep.NoAnswer)
        waitUntil(TEXTS.getValue(SignOutStep.Confirm)) { texts() }
        for (failure in steps) {
            val last = dialog()

            state = state.copy(loading = true)
            waitUntil(true) { isOff("Batal") }
            assertSame(last, dialog())

            state = SignOutState(failure, failures = state.failures + 1)
            waitUntil(true) { dialog() !== last && texts() == TEXTS.getValue(failure) }
        }
    }

    private fun show() = screen.show {
        LumioTheme {
            SignOutDialog(state, onConfirm = { confirmed++ }, onDismiss = { dismissed++ })
        }
    }

    /** The newest window that shows, or null before the first one. */
    private fun dialog() = roots.lastOrNull { it.view.isAttachedToWindow && it.view.height > 0 }

    private fun nodes(): List<SemanticsNode> =
        dialog()?.semanticsOwner?.getAllSemanticsNodes(mergingEnabled = true).orEmpty()

    private fun texts() = nodes().flatMap { it.texts() }

    private fun button(label: String) =
        nodes().single { label in it.texts() && SemanticsActions.OnClick in it.config }

    private fun isOff(label: String) = SemanticsProperties.Disabled in button(label).config

    private fun tap(label: String) = button(label).config[SemanticsActions.OnClick].action!!.invoke()

    private companion object {
        val TEXTS = mapOf(
            SignOutStep.Confirm to listOf(
                "Keluar dari Lumio Owner?",
                "Notifikasi berhenti di HP ini. Penjualan, stok, dan perangkat kasir tidak berubah.",
                "Batal",
                "Keluar",
            ),
            SignOutStep.Offline to listOf(
                "Belum bisa keluar",
                "Kamu sedang offline. Sambungkan ke internet, supaya notifikasi di HP ini ikut berhenti.",
                "Batal",
                "Coba lagi",
            ),
            SignOutStep.NoAnswer to listOf(
                "Belum bisa keluar",
                "Lumio belum merespons. Coba lagi.",
                "Batal",
                "Coba lagi",
            ),
        )
    }
}
