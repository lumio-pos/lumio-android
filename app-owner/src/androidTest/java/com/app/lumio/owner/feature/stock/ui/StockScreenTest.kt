package com.app.lumio.owner.feature.stock.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.LumioTheme
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.feature.stock.domain.OutletAlerts
import com.app.lumio.owner.feature.stock.domain.StockBadge
import com.app.lumio.owner.feature.stock.domain.StockFilter
import com.app.lumio.owner.feature.stock.domain.StockItem
import com.app.lumio.owner.shared.stale.StaleReason
import com.app.lumio.owner.texts
import com.app.lumio.owner.waitUntil
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class StockScreenTest {
    @get:Rule
    val screen = ScreenRule()

    private var state by mutableStateOf<StockState>(LOW)
    private var retries = 0

    @Test
    fun eachRowIsOneNodeWithItsStatusInWords() = runBlocking(Dispatchers.Main) {
        for (fontScale in listOf(1f, 2f)) {
            show(fontScale)

            waitForText("Kopi Senja · Bintaro")
            assertTrue("3 barang" in screen.texts())
            assertTrue(INTRO in screen.texts())
            assertEquals(
                listOf("Susu UHT Full Cream", "\u22121.200\u00A0ml", "Batas 2.000\u00A0ml", "Minus"),
                row("Susu UHT Full Cream"),
            )
            assertEquals(listOf("Aqua 600 ml", "0\u00A0pcs", "Batas belum diatur", "Habis"), row("Aqua 600 ml"))
        }
    }

    @Test
    fun oneItemCanBeLowInTwoOutletsAndHaveNoUnit() = runBlocking(Dispatchers.Main) {
        show()

        waitForText("Kopi Senja · Kemang")
        assertTrue("1 barang" in screen.texts())
        val rows = screen.nodes().map { it.texts() }.filter { "Gula Aren" in it }
        assertEquals(
            listOf(
                listOf("Gula Aren", "2,35\u00A0kg", "Batas 5\u00A0kg", "Menipis"),
                listOf("Gula Aren", "1", "Batas 5", "Menipis"),
            ),
            rows,
        )
    }

    @Test
    fun theLongestQuantityStandsBelowTheName() = runBlocking(Dispatchers.Main) {
        val item = StockItem("i1", LONG_NAME, "-999999999999.999", "karung besar 5kg", "5", StockBadge.Minus)
        val outlet = OutletAlerts("o1", "Kopi Senja · Bintaro", listOf(item))
        state = LOW.copy(content = StockContent.EveryOutlet(listOf(outlet)))
        show()
        waitForText(LONG_NAME)

        val name = textNode(LONG_NAME)
        val quantity = textNode(LONGEST_NUMBER)
        assertEquals("lines of the name", 1, name.textLayout().lineCount)
        assertTrue(quantity.positionInRoot.y >= name.positionInRoot.y + name.size.height)
        assertEquals(name.positionInRoot.x, quantity.positionInRoot.x)

        val layout = quantity.textLayout()
        assertTrue("the number breaks", layout.getLineEnd(0) >= LONGEST_NUMBER.length)
        assertFalse(layout.didOverflowHeight)
        for (line in 0 until layout.lineCount) {
            assertFalse(layout.isLineEllipsized(line))
            assertTrue(layout.getLineRight(line) - layout.getLineLeft(line) <= layout.size.width + 1)
        }
    }

    @Test
    fun aShortQuantityStandsBesideTheName() = runBlocking(Dispatchers.Main) {
        show()
        waitForText("Aqua 600 ml")

        val name = textNode("Aqua 600 ml")
        val quantity = textNode("0\u00A0pcs")
        assertEquals(name.positionInRoot.y, quantity.positionInRoot.y)
        assertTrue(quantity.positionInRoot.x >= name.positionInRoot.x + name.size.width)
    }

    @Test
    fun withoutLowItemsItSaysThatAllIsGood() = runBlocking(Dispatchers.Main) {
        state = LOW.copy(content = StockContent.EveryOutlet(emptyList()))
        show()

        waitForText("Stok aman semua")
        assertTrue("Belum ada barang yang sampai batas stok di outlet mana pun." in screen.texts())
        assertTrue(PICKED in screen.texts())
        assertFalse(INTRO in screen.texts())
    }

    @Test
    fun aBannerSaysWhyTheRowsAreOld() = runBlocking(Dispatchers.Main) {
        show()
        waitForText("Kopi Senja · Bintaro")
        assertFalse(screen.texts().any { "Angka dari" in it })

        state = LOW.copy(stale = StaleReason.Offline)
        waitUntil(true) { screen.texts().any { it.startsWith("Offline. Angka dari") } }
        assertTrue("Kopi Senja · Bintaro" in screen.texts())

        state = LOW.copy(stale = StaleReason.NoAnswer)
        waitUntil(true) { screen.texts().any { it.startsWith("Lumio belum merespons. Angka dari") } }
        assertTrue(PICKED in screen.texts())
    }

    @Test
    fun aFailureOffersToTryAgain() = runBlocking(Dispatchers.Main) {
        state = StockState.Failed
        show()

        waitForText("Gagal memuat")
        assertTrue(PICKED in screen.texts())
        screen.nodes().single { "Coba lagi" in it.texts() }.config[SemanticsActions.OnClick].action!!.invoke()
        assertEquals(1, retries)

        state = StockState.Loading
        waitForText(INTRO)
        assertTrue(PICKED in screen.texts())
        assertFalse("Gagal memuat" in screen.texts())
    }

    @Test
    fun withoutAccessThereIsOnlyAMessage() = runBlocking(Dispatchers.Main) {
        state = StockState.NoAccess
        show()

        waitForText("Stok tidak bisa dibuka")
        assertTrue("Stok" in screen.texts())
        assertFalse(PICKED in screen.texts())
        assertFalse(screen.nodes().any { SemanticsActions.OnClick in it.config })
    }

    private fun show(fontScale: Float = 1f) = screen.show {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            LumioTheme {
                Box(Modifier.widthIn(max = 360.dp)) {
                    StockScreen(
                        state = StockUiState(emptyList(), picked = null, filter = StockFilter.All, stock = state),
                        contentPadding = PaddingValues(),
                        onOutlet = {},
                        onFilter = {},
                        onRetry = { retries++ },
                    )
                }
            }
        }
    }

    private suspend fun waitForText(text: String) = waitUntil(true) { text in screen.texts() }

    private fun row(name: String) = screen.nodes().single { name in it.texts() }.texts()

    private fun textNode(start: String) = screen.nodes(merged = false)
        .single { node -> node.texts().any { it.startsWith(start) } }

    private fun SemanticsNode.textLayout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        return layouts.single()
    }

    private companion object {
        const val LONG_NAME = "Biji Kopi Arabika Gayo"
        const val LONGEST_NUMBER = "\u2212999.999.999.999,999"
        const val PICKED = "Semua outlet"
        const val INTRO =
            "Barang yang sudah sampai batas stok di semua outlet. Pilih outlet untuk lihat semua stoknya."

        val LOW = StockState.Loaded(
            content = StockContent.EveryOutlet(
                listOf(
                    OutletAlerts(
                        outletId = "o1",
                        outletName = "Kopi Senja · Bintaro",
                        items = listOf(
                            StockItem("i1", "Susu UHT Full Cream", "-1200", "ml", "2000", StockBadge.Minus),
                            StockItem("i2", "Aqua 600 ml", "0", "pcs", null, StockBadge.Empty),
                            StockItem("i3", "Gula Aren", "2.35", "kg", "5", StockBadge.Low),
                        ),
                    ),
                    OutletAlerts(
                        outletId = "o2",
                        outletName = "Kopi Senja · Kemang",
                        items = listOf(StockItem("i3", "Gula Aren", "1", null, "5", StockBadge.Low)),
                    ),
                ),
            ),
            readAt = Instant.parse("2026-12-20T06:58:00Z"),
            stale = null,
        )
    }
}
