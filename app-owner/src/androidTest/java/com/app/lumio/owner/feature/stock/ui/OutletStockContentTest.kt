package com.app.lumio.owner.feature.stock.ui

import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.test.filters.SdkSuppress
import com.app.lumio.designsystem.LumioTheme
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.feature.stock.domain.OutletStock
import com.app.lumio.owner.feature.stock.domain.StockBadge
import com.app.lumio.owner.feature.stock.domain.StockFilter
import com.app.lumio.owner.feature.stock.domain.StockItem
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

class OutletStockContentTest {
    @get:Rule
    val screen = ScreenRule()

    private var state by mutableStateOf(outletState(loaded(SOME)))
    private val pickedOutlets = mutableListOf<String?>()
    private val pickedFilters = mutableListOf<StockFilter>()
    private var retries = 0

    @Test
    fun theTabsCountAndEachRowIsOneNode() = runBlocking(Dispatchers.Main) {
        show()

        waitForText("4 barang")
        assertEquals(listOf("Semua", "Minus 1", "Habis 1", "Menipis 1"), tabs())
        assertTrue("Yang perlu dicek di atas" in screen.texts())
        assertEquals(
            listOf("Susu UHT Full Cream", "\u22121.200\u00A0ml", "Batas 2.000\u00A0ml", "Minus"),
            row("Susu UHT Full Cream"),
        )
        assertEquals(listOf("Teh Botol", "24\u00A0pcs", "Batas belum diatur"), row("Teh Botol"))
        assertTrue(NOTE in screen.texts())
    }

    @Test
    fun aTabAsksForItsRows() = runBlocking(Dispatchers.Main) {
        show()
        waitForText("4 barang")

        screen.nodes().single { "Menipis 1" in it.texts() && it.isTab() }.click()
        assertEquals(listOf(StockFilter.Low), pickedFilters)

        state = state.copy(filter = StockFilter.Low)
        waitForText("Urut nama")
        assertTrue("1 barang" in screen.texts())
        assertTrue("Gula Aren" in screen.texts())
        assertFalse("Teh Botol" in screen.texts())
        assertEquals("Menipis 1", screen.nodes().single { it.isTab() && it.isSelected() }.texts().single())
    }

    @Test
    fun aTabWithoutRowsSaysSoAndTheTabsStay() = runBlocking(Dispatchers.Main) {
        state = outletState(loaded(listOf(FINE)), StockFilter.Minus)
        show()

        for ((filter, title) in listOf(
            StockFilter.Minus to "Tidak ada stok minus",
            StockFilter.Empty to "Tidak ada stok habis",
            StockFilter.Low to "Tidak ada stok menipis",
        )) {
            state = state.copy(filter = filter)
            waitForText(title)
            assertEquals(listOf("Semua", "Minus 0", "Habis 0", "Menipis 0"), tabs())
            assertFalse(NOTE in screen.texts())
        }
    }

    @Test
    fun whenNothingNeedsAttentionTheHeadIsOnlyTheCount() = runBlocking(Dispatchers.Main) {
        state = outletState(loaded(listOf(FINE)))
        show()

        waitForText("1 barang")
        assertFalse("Yang perlu dicek di atas" in screen.texts())
        assertFalse("Urut nama" in screen.texts())
    }

    @Test
    fun anOutletWithoutStockHasNoTabs() = runBlocking(Dispatchers.Main) {
        state = outletState(loaded(emptyList()))
        show()

        waitForText("Belum ada stok di outlet ini")
        assertEquals(emptyList<String>(), tabs())
        assertTrue(BINTARO.name in screen.texts())
        assertFalse(NOTE in screen.texts())
    }

    @Test
    fun withoutRowsTheTabsHaveNoNumbers() = runBlocking(Dispatchers.Main) {
        state = outletState(StockState.Loading)
        show()
        waitUntil(listOf("Semua", "Minus", "Habis", "Menipis")) { tabs() }
        assertFalse(screen.texts().any { "di semua outlet" in it })

        state = outletState(StockState.Failed)
        waitForText("Gagal memuat")
        assertEquals(listOf("Semua", "Minus", "Habis", "Menipis"), tabs())
        screen.nodes().single { "Coba lagi" in it.texts() }.click()
        assertEquals(1, retries)
    }

    @Test
    fun aBannerSaysWhyTheRowsAreOld() = runBlocking(Dispatchers.Main) {
        state = outletState(loaded(SOME, StaleReason.Offline))
        show()

        waitUntil(true) { screen.texts().any { it.startsWith("Offline. Angka dari") } }
        assertTrue("4 barang" in screen.texts())
    }

    @Test
    fun ofAThousandItemsOnlyTheVisibleOnesExistAndAnotherOutletStartsAtTheTop() = runBlocking(Dispatchers.Main) {
        state = outletState(loaded(List(1_000) { FINE.copy(id = "$it", name = "Barang $it") }))
        show()
        waitForText("1.000 barang")
        assertTrue(screen.texts().count { it.startsWith("Barang ") } < 50)

        screen.nodes().first { SemanticsActions.ScrollToIndex in it.config }
            .config[SemanticsActions.ScrollToIndex].action!!.invoke(1_000)
        waitForText("Barang 999")
        assertFalse("1.000 barang" in screen.texts())

        state = state.copy(picked = KEMANG)
        waitForText("1.000 barang")
        assertTrue("Barang 0" in screen.texts())
    }

    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun theMenuPicksAnOutletOrAll() = runBlocking(Dispatchers.Main) {
        show()
        for ((label, id) in listOf(KEMANG.name to KEMANG.id, "Semua outlet" to null)) {
            waitForText("4 barang")
            screen.nodes().single { BINTARO.name in it.texts() && SemanticsActions.OnClick in it.config }.click()

            waitUntil(listOf("Semua outlet", BINTARO.name, KEMANG.name)) { menu().flatMap { it.texts() } }
            assertEquals(BINTARO.name, menu().single { it.isSelected() }.texts().single())
            menu().single { label in it.texts() }.click()
            waitUntil(0) { menu().size }
            assertEquals(id, pickedOutlets.last())
        }
    }

    private fun show() = screen.show {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
            LumioTheme {
                StockScreen(
                    state = state,
                    contentPadding = PaddingValues(),
                    onOutlet = { pickedOutlets += it },
                    onFilter = { pickedFilters += it },
                    onRetry = { retries++ },
                )
            }
        }
    }

    private suspend fun waitForText(text: String) = waitUntil(true) { text in screen.texts() }

    private fun row(name: String) = screen.nodes().single { name in it.texts() }.texts()

    private fun tabs() = screen.nodes().filter { it.isTab() }.flatMap { it.texts() }

    /** The choices in the menu, which has a window of its own. */
    private fun menu(): List<SemanticsNode> = WindowInspector.getGlobalWindowViews()
        .filter { it !== screen.activity.window.decorView }
        .mapNotNull { (it as ViewGroup).getChildAt(0) as? RootForTest }
        .flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }
        .filter { it.config.getOrNull(SemanticsProperties.Role) == Role.RadioButton }

    private fun SemanticsNode.isTab() = config.getOrNull(SemanticsProperties.Role) == Role.Tab

    private fun SemanticsNode.isSelected() = config.getOrNull(SemanticsProperties.Selected) == true

    private fun SemanticsNode.click() = config[SemanticsActions.OnClick].action!!.invoke()

    private companion object {
        const val NOTE = "Batas stok, barang masuk, dan koreksi diatur di back office."

        val BINTARO = outlet("b", "Kopi Senja · Bintaro")
        val KEMANG = outlet("k", "Kopi Senja · Kemang")

        val FINE = StockItem("i4", "Teh Botol", "24", "pcs", null, badge = null)
        val SOME = listOf(
            StockItem("i1", "Susu UHT Full Cream", "-1200", "ml", "2000", StockBadge.Minus),
            StockItem("i2", "Aqua 600 ml", "0", "pcs", "12", StockBadge.Empty),
            StockItem("i3", "Gula Aren", "2.35", "kg", "5", StockBadge.Low),
            FINE,
        )

        fun outlet(id: String, name: String) = Outlet(
            id = id,
            name = name,
            address = null,
            phone = null,
            zone = ZoneId.of("Asia/Jakarta"),
            cutoff = LocalTime.MIDNIGHT,
            scheduleFrom = null,
            isActive = true,
        )

        fun loaded(items: List<StockItem>, stale: StaleReason? = null) = StockState.Loaded(
            content = StockContent.OneOutlet(OutletStock(items)),
            readAt = Instant.parse("2026-12-20T06:58:00Z"),
            stale = stale,
        )

        fun outletState(stock: StockState, filter: StockFilter = StockFilter.All) =
            StockUiState(listOf(BINTARO, KEMANG), BINTARO, filter, stock)
    }
}
