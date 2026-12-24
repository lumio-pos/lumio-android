package com.app.lumio.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CategoryTabTest {
    @get:Rule
    val component = ComponentRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    /** Together wider than the 360 dp of the row, so the last one starts out of view. */
    private var labels by mutableStateOf(listOf("Semua", "Lunas", "Refund sebagian", "Direfund"))
    private val picked = mutableListOf<Int>()
    private var selected by mutableIntStateOf(0)

    @After
    fun backToTouch() = instrumentation.setInTouchMode(true)

    @Test
    fun aTapSelectsOneTab() {
        showRow()
        assertEquals(labels.map { it to (it == "Semua") }, component.nodes { it.labelsAndSelection() })

        component.tap { it.tab("Lunas") }

        assertEquals(listOf(1), picked)
        assertEquals(labels.map { it to (it == "Lunas") }, component.nodes { it.labelsAndSelection() })
        assertEquals(1, component.nodes { nodes -> nodes.count { SemanticsProperties.SelectableGroup in it.config } })
    }

    @Test
    fun aTabTakesTheKeyboardFocus() {
        instrumentation.setInTouchMode(false)
        showRow()

        for (label in labels) {
            component.nodes { it.tab(label).config[SemanticsActions.RequestFocus].action?.invoke() }

            assertTrue(label, component.nodes { it.tab(label).config[SemanticsProperties.Focused] })
        }
    }

    @Test
    fun theSelectedTabIsBroughtIntoView() {
        showRow()
        assertFalse(isWhole("Direfund"))

        select(3)
        waitUntilWhole("Direfund")
        assertFalse(isWhole("Semua"))

        select(0)
        waitUntilWhole("Semua")
    }

    @Test
    fun aRowThatOpensWithTheLastTabSelectedShowsIt() {
        selected = 3
        showRow()

        waitUntilWhole("Direfund")
    }

    @Test
    fun aTabInViewStaysWhereItIs() {
        showRow()
        val left = component.nodes { it.tab("Lunas").positionInRoot.x }

        component.tap { it.tab("Lunas") }

        // A scroll would be an animation, so one look right after the tap would miss it.
        repeat(30) {
            assertEquals(left, component.nodes { it.tab("Lunas").positionInRoot.x }, 0f)
        }
    }

    @Test
    fun aLabelThatChangesDoesNotMoveTheRow() {
        showRow()
        component.nodes { it.row().config[SemanticsActions.ScrollBy].action?.invoke(10_000f, 0f) }
        waitUntilWhole("Direfund")
        // The scroll above is an animation, and it has to end before its end point is read.
        repeat(30) { component.nodes { } }
        val offset = component.nodes { it.scrollOffset() }

        component.nodes { labels = listOf("Semua 10") + labels.drop(1) }

        repeat(30) {
            assertEquals(offset, component.nodes { it.scrollOffset() }, 0f)
        }
        assertEquals(labels, component.nodes { nodes -> nodes.tabs().map { it.label() } })
    }

    @Test
    fun aSelectedTabInViewStaysInViewWhenTheLabelsGrow() {
        selected = 3
        showRow()
        waitUntilWhole("Direfund")

        component.nodes { labels = labels.map { "$it 10" } }

        waitUntilWhole("Direfund 10")
    }

    @Test
    fun theSelectedTabIsBroughtIntoViewFromRightToLeft() {
        component.show {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Row() }
        }
        repeat(30) { assertTrue(isWhole("Semua")) }

        select(3)
        waitUntilWhole("Direfund")

        select(0)
        waitUntilWhole("Semua")
    }

    @Test
    fun aSelectedTabKeepsItsSize() {
        showRow()
        val sizes = component.nodes { nodes -> nodes.tabs().map { it.size } }

        for (index in labels.indices) {
            select(index)

            assertEquals(labels[index], sizes, component.nodes { nodes -> nodes.tabs().map { it.size } })
        }

        component.nodes { nodes ->
            for (tab in nodes.tabs()) {
                val height = with(tab.layoutInfo.density) { tab.size.height.toDp().value }
                assertEquals(tab.label(), 48f, height, 1f)
            }
        }
    }

    @Test
    fun theLabelFitsWithLargeText() {
        showRow(fontScale = 2f)

        component.nodes { nodes ->
            for (label in labels) {
                val layout = nodes.tab(label).textLayout()
                assertFalse(label, layout.didOverflowHeight)
                assertEquals(label, 1, layout.lineCount)
                assertTrue(label, layout.getLineRight(0) <= layout.size.width)
            }
        }
    }

    private fun showRow(fontScale: Float = 1f) = component.show(fontScale) { Row() }

    @Composable
    private fun Row() {
        Box(Modifier.width(360.dp)) {
            CategoryRow(
                labels = labels,
                selectedIndex = selected,
                onSelect = {
                    selected = it
                    picked += it
                },
            )
        }
    }

    private fun select(index: Int) = component.nodes { selected = index }

    /** The bounds are cut at the edge of the row, the size is not. */
    private fun isWhole(label: String) = component.nodes { nodes ->
        val tab = nodes.tab(label)
        tab.boundsInRoot.width >= tab.size.width
    }

    private fun waitUntilWhole(label: String) {
        val end = System.nanoTime() + 5_000_000_000
        while (!isWhole(label)) {
            assertTrue("$label is not in view", System.nanoTime() < end)
        }
    }

    private fun List<SemanticsNode>.tabs() =
        filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab }

    private fun List<SemanticsNode>.tab(label: String) = tabs().single { it.label() == label }

    private fun List<SemanticsNode>.row() = single { SemanticsActions.ScrollBy in it.config }

    private fun List<SemanticsNode>.scrollOffset() =
        row().config[SemanticsProperties.HorizontalScrollAxisRange].value()

    private fun List<SemanticsNode>.labelsAndSelection() =
        tabs().map { it.label() to it.config[SemanticsProperties.Selected] }

    private fun SemanticsNode.label() = config[SemanticsProperties.Text].single().text
}
