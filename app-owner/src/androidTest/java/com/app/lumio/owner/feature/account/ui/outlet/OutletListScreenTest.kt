package com.app.lumio.owner.feature.account.ui.outlet

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import com.app.lumio.designsystem.LumioTheme
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.stale.StaleReason
import com.app.lumio.owner.texts
import com.app.lumio.owner.waitUntil
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OutletListScreenTest {
    @get:Rule
    val screen = ScreenRule()

    private var state by mutableStateOf<OutletsState>(SHOWN)
    private val opened = mutableListOf<Outlet>()
    private var retries = 0

    @Test
    fun archivedOutletsStandApartWithTheirCount() = runBlocking(Dispatchers.Main) {
        show()

        assertEquals(listOf("Outlet", "Aktif", "Diarsipkan"), headings())
        val heads = screen.nodes().map { it.texts() }
        assertTrue("$heads", listOf("Aktif", "2") in heads && listOf("Diarsipkan", "1") in heads)
        assertEquals(listOf("Bintaro", "Denpasar", "Depok"), rows().map { it.texts().first() })
        assertTrue(NOTE in screen.texts())
    }

    @Test
    fun aSectionWithoutOutletsIsLeftOut() = runBlocking(Dispatchers.Main) {
        show()

        state = SHOWN.copy(archived = emptyList())
        waitUntil(listOf("Outlet", "Aktif")) { headings() }

        state = SHOWN.copy(active = emptyList())
        waitUntil(listOf("Outlet", "Diarsipkan")) { headings() }
    }

    @Test
    fun aRowIsOneButtonThatOpensItsOutlet() = runBlocking(Dispatchers.Main) {
        show()

        val (bintaro, denpasar, depok) = rows()
        assertEquals(listOf("Bintaro", ADDRESS, "WIB"), bintaro.texts())
        // Without an address there is no second line.
        assertEquals(listOf("Denpasar", "WITA"), denpasar.texts())
        for (row in listOf(bintaro, denpasar, depok)) {
            assertEquals(Role.Button, row.config[SemanticsProperties.Role])
            row.config[SemanticsActions.OnClick].action!!.invoke()
        }
        assertEquals(listOf(BINTARO, DENPASAR, DEPOK), opened)
    }

    @Test
    fun oldOutletsStayUnderTheReason() = runBlocking(Dispatchers.Main) {
        show()

        val reasons = mapOf(
            StaleReason.Offline to "Offline. Data dari ",
            StaleReason.NoAnswer to "Lumio belum merespons. Data dari ",
        )
        for ((reason, text) in reasons) {
            state = SHOWN.copy(stale = reason)
            waitUntil(true) { screen.texts().any { it.startsWith(text) } }
            assertEquals(3, rows().size)
        }
    }

    @Test
    fun withoutOutletsThePageSaysWhy() = runBlocking(Dispatchers.Main) {
        show()

        val messages = mapOf(
            OutletsState.Loaded(emptyList(), emptyList(), READ_AT, stale = null) to "Belum ada outlet",
            OutletsState.NoAccess to "Peranmu tidak bisa melihat outlet.",
            OutletsState.Failed to "Gagal memuat",
        )
        for ((other, message) in messages) {
            state = other
            waitUntil(true) { message in screen.texts() }
            assertFalse("$other", "Bintaro" in screen.texts())
            assertFalse("$other", NOTE in screen.texts())
            assertEquals("$other", other == OutletsState.Failed, "Coba lagi" in screen.texts())
        }

        screen.tap("Coba lagi")
        assertEquals(1, retries)
    }

    @Test
    fun theFirstReadShowsNoCountAndNothingToTap() = runBlocking(Dispatchers.Main) {
        show()

        state = OutletsState.Loading

        waitUntil(listOf("Outlet", "Aktif")) { screen.texts() }
        assertEquals(0, rows().size)
    }

    private suspend fun show() {
        screen.show {
            LumioTheme {
                OutletListScreen(
                    state = state,
                    onOutlet = { opened += it },
                    onRetry = { retries++ },
                    onBack = {},
                    contentPadding = PaddingValues(),
                )
            }
        }
        waitUntil(3) { rows().size }
    }

    /** The back button has a description and no text. */
    private fun rows() = screen.nodes().filter { SemanticsActions.OnClick in it.config && it.texts().size > 1 }

    /** A head holds its count too. */
    private fun headings() =
        screen.nodes().filter { SemanticsProperties.Heading in it.config }.map { it.texts().first() }

    private companion object {
        const val ADDRESS = "Jl. Bintaro Utama 3A No. 12, Tangerang Selatan"
        const val NOTE = "Outlet ditambah, diubah, dan diarsipkan di back office."
        val READ_AT: Instant = Instant.parse("2026-12-20T06:58:00Z")
        val BINTARO = Outlet(
            id = "bintaro",
            name = "Bintaro",
            address = ADDRESS,
            phone = null,
            zone = ZoneId.of("Asia/Jakarta"),
            cutoff = LocalTime.of(4, 0),
            scheduleFrom = null,
            isActive = true,
        )
        val DENPASAR =
            BINTARO.copy(id = "denpasar", name = "Denpasar", address = null, zone = ZoneId.of("Asia/Makassar"))
        val DEPOK = BINTARO.copy(id = "depok", name = "Depok", isActive = false)
        val SHOWN = OutletsState.Loaded(listOf(BINTARO, DENPASAR), listOf(DEPOK), READ_AT, stale = null)
    }
}
