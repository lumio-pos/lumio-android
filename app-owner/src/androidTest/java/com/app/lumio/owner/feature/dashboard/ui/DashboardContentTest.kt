package com.app.lumio.owner.feature.dashboard.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.LumioTheme
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.texts
import com.app.lumio.owner.waitUntil
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DashboardContentTest {
    @get:Rule
    val screen = ScreenRule()

    private var state by mutableStateOf<DashboardUiState>(DRAWN)
    private var retries = 0

    @Test
    fun theFiguresAreWrittenInIndonesian() = runBlocking(Dispatchers.Main) {
        show()

        waitUntil(true) { "Rp\u00A04.865.000" in screen.texts() }
        val expected = listOf(
            "Kedai Kopi Senja", "Selamat siang · Minggu, 20 Des",
            "186", "Rp\u00A026.156", "Rp\u00A054.000",
            "2 outlet",
            "Kopi Senja · Bintaro", "Rp\u00A01.120.000", "44 transaksi · 23%",
            "Kopi Senja · Denpasar", "Rp\u00A0865.000", "31 transaksi · 18% · WITA",
        )
        assertEquals(emptyList<String>(), expected - screen.texts().toSet())
        assertTrue(screen.texts().any { it.startsWith("Langsung · ") })

        state = DRAWN.copy(isLive = false)
        waitUntil(false) { screen.texts().any { it.startsWith("Langsung") } }
        assertTrue("Rp\u00A04.865.000" in screen.texts())
    }

    @Test
    fun aDayWithoutSalesSaysSoInsteadOfTheStats() = runBlocking(Dispatchers.Main) {
        state = DRAWN.copy(
            netSales = 0,
            salesCount = 0,
            average = null,
            refund = 0,
            hasActivity = false,
            outlets = listOf(BINTARO.copy(netSales = 0, salesCount = 0, share = null)),
        )
        show()

        waitUntil(true) { "Belum ada penjualan hari ini" in screen.texts() }
        assertTrue("0 transaksi" in screen.texts())
        assertFalse("Refund" in screen.texts())
    }

    @Test
    fun aRefundWithoutASaleHasNoAverage() = runBlocking(Dispatchers.Main) {
        state = DRAWN.copy(netSales = -28_000, salesCount = 0, average = null, refund = 28_000)
        show()

        waitUntil(true) { "\u2212Rp\u00A028.000" in screen.texts() }
        assertTrue("Refund" in screen.texts())
        assertFalse("Rata-rata" in screen.texts())
        assertFalse("Belum ada penjualan hari ini" in screen.texts())
    }

    @Test
    fun withoutThePermissionThereIsAMessageAndNoFigure() = runBlocking(Dispatchers.Main) {
        show()
        waitUntil(true) { hasAmount() }

        state = DashboardUiState.NoPermission

        waitUntil(true) { "Angka penjualan tidak bisa dibuka" in screen.texts() }
        waitUntil(false) { hasAmount() }
        assertTrue("Kedai Kopi Senja" in screen.texts())
        assertFalse(screen.nodes().any { SemanticsActions.OnClick in it.config })
    }

    @Test
    fun aFailureOffersToTryAgain() = runBlocking(Dispatchers.Main) {
        state = DashboardUiState.Failed
        show()

        waitUntil(true) { "Gagal memuat" in screen.texts() }
        assertFalse(hasAmount())
        screen.nodes().single { "Coba lagi" in it.texts() }.config[SemanticsActions.OnClick].action!!.invoke()
        assertEquals(1, retries)

        state = DashboardUiState.Loading
        waitUntil(false) { "Gagal memuat" in screen.texts() }
        assertFalse(hasAmount())
        assertTrue("Kedai Kopi Senja" in screen.texts())
    }

    @Test
    fun aNewSaleChangesTheRowInPlaceAndSaysNothing() = runBlocking(Dispatchers.Main) {
        show()
        waitUntil(true) { hasAmount() }
        val row = row(DENPASAR.name).id

        // Bintaro leaves, so the row also moves up.
        state = DRAWN.copy(
            netSales = 4_913_000,
            salesCount = 187,
            outlets = listOf(DENPASAR.copy(netSales = 913_000, salesCount = 32, share = 19)),
        )

        waitUntil(true) { "Rp\u00A04.913.000" in screen.texts() }
        val changed = row(DENPASAR.name)
        assertTrue("Rp\u00A0913.000" in changed.texts())
        assertTrue("32 transaksi · 19% · WITA" in changed.texts())
        assertEquals(row, changed.id)
        val speaking = screen.nodes(merged = false).filter { SemanticsProperties.LiveRegion in it.config }
        assertEquals(emptyList<SemanticsNode>(), speaking)
    }

    @Test
    fun theLongestValuesFitAtEveryFontSize() = runBlocking(Dispatchers.Main) {
        val most = 9_999_999_999_999
        val words = "Kopi Senja cabang ".repeat(6).take(100)
        val oneWord = "K".repeat(100)
        state = DRAWN.copy(
            netSales = -most,
            salesCount = Int.MAX_VALUE,
            average = -most,
            refund = most,
            outlets = listOf(
                DENPASAR.copy(id = "1", name = words, netSales = -most, salesCount = Int.MAX_VALUE),
                DENPASAR.copy(id = "2", name = oneWord, netSales = most, share = 100),
            ),
        )
        val problems = mutableListOf<String>()
        for (fontScale in listOf(1f, 1.3f, 1.5f, 2f)) {
            show(businessName = oneWord, fontScale)
            waitUntil(2) { screen.texts().count { it == oneWord } }

            val texts = screen.nodes(merged = false).filter { SemanticsActions.GetTextLayoutResult in it.config }
            assertEquals(fontScale.toString(), 5, texts.count { "Rp" in it.texts().single() })
            for (text in texts) {
                val layout = text.textLayout()
                val right = text.positionInRoot.x + text.size.width
                val problem = when {
                    layout.isCut() -> "is cut"
                    "Rp" in text.texts().single() && layout.lineCount != 1 -> "breaks"
                    right > WIDTH * text.layoutInfo.density.density + 1 -> "leaves the screen"
                    else -> continue
                }
                problems += "${text.texts()} at $fontScale $problem: ${layout.size}, ${layout.lineCount} lines"
            }
        }
        assertEquals(emptyList<String>(), problems)
    }

    private fun show(businessName: String = "Kedai Kopi Senja", fontScale: Float = 1f) = screen.show {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            LumioTheme {
                // The root gives its child the whole window, so the width needs a box around it.
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.width(WIDTH.dp)) {
                        DashboardContent(
                            state = state,
                            businessName = businessName,
                            now = LocalDateTime.of(2026, 12, 20, 14, 32),
                            onRetry = { retries++ },
                            contentPadding = PaddingValues(),
                        )
                    }
                }
            }
        }
    }

    private fun hasAmount() = screen.texts().any { "Rp" in it }

    /** The whole row is one node, or TalkBack would read it in parts. */
    private fun row(outlet: String) = screen.nodes().single { outlet in it.texts() }

    private fun SemanticsNode.textLayout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        return layouts.single()
    }

    /** `hasVisualOverflow` is also true for a whole text whose width is not fixed. */
    private fun TextLayoutResult.isCut() = didOverflowHeight || (0 until lineCount).any {
        isLineEllipsized(it) || getLineRight(it) - getLineLeft(it) > size.width + 1
    }

    private companion object {
        /** The narrowest phone in Figma. */
        const val WIDTH = 360

        val BINTARO = OutletFigures("a0", "Kopi Senja · Bintaro", 1_120_000, 44, share = 23, zone = null)
        val DENPASAR =
            OutletFigures("a1", "Kopi Senja · Denpasar", 865_000, 31, share = 18, ZoneId.of("Asia/Makassar"))
        val DRAWN = DashboardUiState.Figures(
            netSales = 4_865_000,
            salesCount = 186,
            average = 26_156,
            refund = 54_000,
            hasActivity = true,
            readAt = Instant.parse("2026-12-20T07:32:00Z"),
            isLive = true,
            outlets = listOf(BINTARO, DENPASAR),
        )
    }
}
