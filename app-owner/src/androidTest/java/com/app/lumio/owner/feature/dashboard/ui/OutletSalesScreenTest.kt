package com.app.lumio.owner.feature.dashboard.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.app.lumio.designsystem.LumioTheme
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.shared.stale.StaleReason
import com.app.lumio.owner.texts
import com.app.lumio.owner.waitUntil
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OutletSalesScreenTest {
    @get:Rule
    val screen = ScreenRule()

    private var state by mutableStateOf<OutletSalesState>(SHOWN)
    private var stale by mutableStateOf<HomeBanner.Stale?>(null)
    private var isReadOnly by mutableStateOf(false)
    private var canOpenReceipts by mutableStateOf(true)
    private val taps = mutableListOf<String>()

    @Test
    fun theFiguresAreThoseOfTheOutletWithItsBusinessDate() = runBlocking(Dispatchers.Main) {
        show()

        val expected = listOf(
            "Penjualan bersih · 20 Des", "Rp 1.120.000", "44", "Rp 25.455", "Rp 28.000", RECEIPTS,
        )
        assertEquals(emptyList<String>(), expected - texts().toSet())
        assertTrue(texts().any { it.startsWith("Langsung · ") })
        assertEquals("the bar and the card", 2, texts().count { it == NAME })

        state = SHOWN.copy(isLive = false)
        waitUntil(false) { texts().any { it.startsWith("Langsung") } }
        assertTrue("Rp 1.120.000" in texts())
    }

    @Test
    fun aNewNameOfTheOutletReplacesTheOldOne() = runBlocking(Dispatchers.Main) {
        show()

        state = SHOWN.copy(outlet = BINTARO.copy(name = "Kopi Senja · Bintaro Jaya"))

        waitUntil(2) { texts().count { it == "Kopi Senja · Bintaro Jaya" } }
        assertFalse(NAME in texts())
    }

    @Test
    fun anOutletThatLeavesTakesItsFiguresAlongAndIsAnnounced() = runBlocking(Dispatchers.Main) {
        show()
        assertEquals(emptyList<SemanticsNode>(), speaking())

        stale = STALE
        state = OutletSalesState.Gone

        waitUntil(true) { GONE in texts() }
        waitUntil(false) { hasAmount() }
        assertFalse(RECEIPTS in texts())
        assertFalse(texts().any { it.startsWith("Offline") })
        assertTrue(NAME in texts())
        val message = speaking().single()
        assertTrue(GONE in message.texts())
        assertEquals(LiveRegionMode.Polite, message.config[SemanticsProperties.LiveRegion])

        back()
        assertEquals(listOf("back"), taps)
    }

    @Test
    fun theBannerSaysWhyTheFiguresAreOld() = runBlocking(Dispatchers.Main) {
        state = SHOWN.copy(isLive = false)
        show()

        val banners = mapOf(
            StaleReason.Offline to "Offline. Angka dari ",
            StaleReason.NoAnswer to "Lumio belum merespons. Angka dari ",
        )
        for ((reason, text) in banners) {
            stale = STALE.copy(reason = reason)
            waitUntil(true) { texts().any { it.startsWith(text) } }
            assertTrue(hasAmount())
            assertTrue(RECEIPTS in texts())
        }

        stale = null
        waitUntil(false) { texts().any { "Angka dari " in it } }
    }

    @Test
    fun aDayWithoutSalesSaysSoAndKeepsTheWayToTheReceipts() = runBlocking(Dispatchers.Main) {
        state = SHOWN.copy(outlet = BINTARO.copy(netSales = 0, salesCount = 0, refund = 0))
        show()

        waitUntil(true) { NO_SALES in texts() }
        assertFalse("Refund" in texts())
        assertTrue(RECEIPTS in texts())

        isReadOnly = true
        waitUntil(true) { NO_SALES_READ_ONLY in texts() }
        assertFalse(NO_SALES in texts())
    }

    @Test
    fun aRefundWithoutASaleHasNoAverage() = runBlocking(Dispatchers.Main) {
        state = SHOWN.copy(outlet = BINTARO.copy(netSales = -28_000, salesCount = 0, refund = 28_000))
        show()

        assertTrue("\u2212Rp 28.000" in texts())
        assertTrue("Refund" in texts())
        assertFalse("Rata-rata" in texts())
    }

    @Test
    fun theWayToTheReceiptsIsOneButtonAndNeedsThePermission() = runBlocking(Dispatchers.Main) {
        show()

        val row = screen.nodes().single { RECEIPTS in it.texts() }
        assertEquals(Role.Button, row.config[SemanticsProperties.Role])
        screen.tap(RECEIPTS)
        assertEquals(listOf("receipts"), taps)

        canOpenReceipts = false
        waitUntil(false) { RECEIPTS in texts() }
        assertTrue(hasAmount())
    }

    @Test
    fun withoutFiguresThePageSaysWhyUnderTheNameOfTheOutlet() = runBlocking(Dispatchers.Main) {
        show()

        val messages = mapOf(
            OutletSalesState.Loading to "Penjualan bersih",
            OutletSalesState.NoPermission to "Angka penjualan tidak bisa dibuka",
            OutletSalesState.Failed to "Gagal memuat",
        )
        for ((other, message) in messages) {
            state = other
            waitUntil(true) { message in texts() }
            assertFalse("$other", hasAmount())
            assertFalse("$other", RECEIPTS in texts())
            assertTrue("$other", NAME in texts())
        }

        screen.tap("Coba lagi")
        assertEquals(listOf("retry"), taps)
    }

    private suspend fun show() {
        screen.show {
            LumioTheme {
                OutletSalesScreen(
                    state = state,
                    stale = stale,
                    isReadOnly = isReadOnly,
                    fallbackName = NAME,
                    canOpenReceipts = canOpenReceipts,
                    onBack = { taps += "back" },
                    onOpenReceipts = { taps += "receipts" },
                    onRetry = { taps += "retry" },
                    contentPadding = PaddingValues(),
                )
            }
        }
        waitUntil(true) { NAME in texts() }
    }

    /** With plain spaces, because dates and amounts hold no-break ones. */
    private fun texts() = screen.texts().map { it.replace('\u00A0', ' ') }

    private fun hasAmount() = texts().any { "Rp" in it }

    private fun speaking() = screen.nodes().filter { SemanticsProperties.LiveRegion in it.config }

    private fun back() = screen.nodes()
        .single { "Kembali" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
        .config[SemanticsActions.OnClick].action!!.invoke()

    private companion object {
        const val NAME = "Kopi Senja · Bintaro"
        const val RECEIPTS = "Lihat transaksi hari ini"
        const val GONE = "Penjualan outlet ini tidak bisa dilihat lagi."
        const val NO_SALES = "Angka muncul setelah transaksi pertama dari kasir masuk."
        const val NO_SALES_READ_ONLY = "Kasir tidak bisa jualan selama langganan berhenti."
        val STALE = HomeBanner.Stale(StaleReason.Offline, Instant.parse("2026-12-20T06:58:00Z"))
        val BINTARO = OutletFigures(
            id = "bintaro",
            name = NAME,
            netSales = 1_120_000,
            salesCount = 44,
            refund = 28_000,
            share = 23,
            zone = null,
            businessDate = LocalDate.of(2026, 12, 20),
        )
        val SHOWN =
            OutletSalesState.Shown(BINTARO, readAt = Instant.parse("2026-12-20T07:32:00Z"), isLive = true)
    }
}
