package com.app.lumio.owner.feature.account.ui.outlet

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

class OutletDetailScreenTest {
    @get:Rule
    val screen = ScreenRule()

    private var state by mutableStateOf<OutletsState>(loaded(BIAK))
    private var canOpenReceipts by mutableStateOf(true)
    private val opened = mutableListOf<Outlet>()
    private var retries = 0

    @Test
    fun eachFactIsReadWithItsLabel() = runBlocking(Dispatchers.Main) {
        show()

        waitForFacts(
            listOf("Status", "Aktif"),
            listOf("Alamat", "Jl. Imam Bonjol No. 7, Biak"),
            listOf("Telepon", "0812 3456 7801"),
            listOf("Zona waktu", "WIT (UTC+9)"),
            listOf("Hari bisnis mulai", "04.00", "Penjualan sebelum 04.00 masuk ke hari sebelumnya."),
        )
        assertEquals("the bar and the card", 2, texts().count { it == "Biak" })
    }

    @Test
    fun aMissingAddressOrPhoneSaysSo() = runBlocking(Dispatchers.Main) {
        show()

        state = loaded(BIAK.copy(address = null, phone = null))

        waitForFacts(listOf("Alamat", "Belum diisi"), listOf("Telepon", "Belum diisi"))
    }

    @Test
    fun aDayThatStartsAtMidnightNamesNoDayBefore() = runBlocking(Dispatchers.Main) {
        show()

        state = loaded(BIAK.copy(cutoff = LocalTime.MIDNIGHT))

        waitForFacts(listOf("Hari bisnis mulai", "00.00", "Hari bisnis sama dengan tanggal kalender."))
        assertFalse(texts().any { "hari sebelumnya" in it })
    }

    @Test
    fun aChangeThatIsStillToComeNamesItsDateAtTheOutlet() = runBlocking(Dispatchers.Main) {
        show()

        // 04.00 on 21 December in WIT.
        state = loaded(BIAK.copy(scheduleFrom = Instant.parse("2026-12-20T19:00:00Z")))

        waitForFacts(listOf("Hari bisnis mulai", "04.00", "Zona waktu dan jam ini berlaku mulai 21 Des."))
    }

    @Test
    fun anArchivedOutletLeadsToItsSalesOnlyWithThePermissionForReceipts() = runBlocking(Dispatchers.Main) {
        show()
        val archived = BIAK.copy(isActive = false)
        screen.tap(SALES)

        state = OutletsState.Loaded(emptyList(), listOf(archived), READ_AT, stale = null)
        waitForFacts(listOf("Status", "Diarsipkan"))
        assertTrue(ARCHIVED_NOTE in texts())
        screen.tap(SALES)
        assertEquals(listOf(BIAK, archived), opened)

        canOpenReceipts = false
        waitUntil(false) { SALES in texts() }

        // The page of an active outlet does not need it.
        state = loaded(BIAK)
        waitUntil(true) { SALES in texts() }
    }

    @Test
    fun oldFactsStayUnderTheReason() = runBlocking(Dispatchers.Main) {
        show()

        val reasons = mapOf(
            StaleReason.Offline to "Offline. Data dari ",
            StaleReason.NoAnswer to "Lumio belum merespons. Data dari ",
        )
        for ((reason, text) in reasons) {
            state = loaded(BIAK).copy(stale = reason)
            waitUntil(true) { texts().any { it.startsWith(text) } }
            assertTrue(listOf("Status", "Aktif") in facts())
        }
    }

    @Test
    fun withoutFactsThePageSaysWhyUnderTheNameOfTheOutlet() = runBlocking(Dispatchers.Main) {
        show()

        val messages = mapOf(
            loaded(BIAK.copy(id = "another", name = "Another")) to "Outlet ini tidak bisa dilihat lagi.",
            OutletsState.NoAccess to "Peranmu tidak bisa melihat outlet.",
            OutletsState.Failed to "Gagal memuat",
        )
        for ((other, message) in messages) {
            state = other
            waitUntil(true) { message in texts() }
            assertTrue("$other", FALLBACK in texts())
            for (gone in listOf("Biak", "Another", "Status", SALES)) assertFalse("$other", gone in texts())
        }

        screen.tap("Coba lagi")
        assertEquals(1, retries)
    }

    @Test
    fun anOutletThatLeavesTheOpenPageIsAnnounced() = runBlocking(Dispatchers.Main) {
        show()

        state = OutletsState.Loaded(emptyList(), emptyList(), READ_AT, stale = null)

        waitUntil(listOf("Outlet ini tidak bisa dilihat lagi.")) {
            screen.nodes().filter { SemanticsProperties.LiveRegion in it.config }.flatMap { it.texts() }
        }
    }

    @Test
    fun theFirstReadShowsTheNameAndNothingToTap() = runBlocking(Dispatchers.Main) {
        show()

        state = OutletsState.Loading

        waitUntil(true) { FALLBACK in texts() }
        assertFalse(SALES in texts())
        assertFalse("Aktif" in texts())
    }

    private suspend fun show() {
        screen.show {
            LumioTheme {
                OutletDetailScreen(
                    state = state,
                    outletId = BIAK.id,
                    fallbackName = FALLBACK,
                    now = NOW,
                    canOpenReceipts = canOpenReceipts,
                    onSales = { opened += it },
                    onRetry = { retries++ },
                    onBack = {},
                    contentPadding = PaddingValues(),
                )
            }
        }
        waitUntil(true) { SALES in texts() }
    }

    private suspend fun waitForFacts(vararg expected: List<String>) =
        waitUntil(emptyList()) { expected.filter { it !in facts() } }

    /** What TalkBack reads at once. */
    private fun facts() = screen.nodes().map { node -> node.texts().map { it.plain() } }

    private fun texts() = screen.texts().map { it.plain() }

    /** A no-break space keeps a date together and reads the same. */
    private fun String.plain() = replace('\u00A0', ' ')

    private companion object {
        const val SALES = "Lihat penjualan outlet"
        const val FALLBACK = "Biak lama"
        const val ARCHIVED_NOTE = "Outlet ini sudah tidak dipakai. Penjualan lamanya tetap bisa dilihat."
        val NOW: Instant = Instant.parse("2026-12-20T07:32:00Z")
        val READ_AT: Instant = Instant.parse("2026-12-20T06:58:00Z")
        val BIAK = Outlet(
            id = "biak",
            name = "Biak",
            address = "Jl. Imam Bonjol No. 7, Biak",
            phone = "0812 3456 7801",
            zone = ZoneId.of("Asia/Jayapura"),
            cutoff = LocalTime.of(4, 0),
            scheduleFrom = null,
            isActive = true,
        )

        fun loaded(active: Outlet) = OutletsState.Loaded(listOf(active), emptyList(), READ_AT, stale = null)
    }
}
