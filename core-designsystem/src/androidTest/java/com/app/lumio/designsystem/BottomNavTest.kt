package com.app.lumio.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BottomNavTest {
    @get:Rule
    val component = ComponentRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val icons = mapOf(
        "Beranda" to (R.drawable.ic_house to R.drawable.ic_house_fill),
        "Transaksi" to (R.drawable.ic_receipt to R.drawable.ic_receipt_fill),
        "Stok" to (R.drawable.ic_stack to R.drawable.ic_stack_fill),
        "Akun" to (R.drawable.ic_user_circle to R.drawable.ic_user_circle_fill),
    )
    private val labels = icons.keys.toList()
    private val tapped = mutableListOf<String>()
    private var selected by mutableStateOf("Beranda")
    private lateinit var insets: WindowInsets

    @After
    fun backToTouch() = instrumentation.setInTouchMode(true)

    @Test
    fun aTapSelectsTheTabAndCallsItsAction() {
        showBar()

        for (label in labels) {
            component.tap { it.tab(label) }

            assertEquals(labels.map { it to (it == label) }, component.nodes { it.labelsAndSelection() })
        }

        assertEquals(labels, tapped)
    }

    @Test
    fun theItemsAreTabsOfOneGroup() {
        showBar()

        assertEquals(labels.map { it to (it == "Beranda") }, component.nodes { it.labelsAndSelection() })
        assertEquals(1, component.nodes { nodes -> nodes.count { SemanticsProperties.SelectableGroup in it.config } })
    }

    @Test
    fun aTabTakesTheKeyboardFocus() {
        instrumentation.setInTouchMode(false)
        showBar()

        for (label in labels) {
            component.nodes { it.tab(label).config[SemanticsActions.RequestFocus].action?.invoke() }

            assertTrue(label, component.nodes { it.tab(label).config[SemanticsProperties.Focused] })
        }
    }

    @Test
    fun theLabelsStayInsideTheirTabWithLargeText() {
        showBar(fontScale = 2f)

        component.nodes { nodes ->
            for (label in labels) {
                val tab = nodes.tab(label)
                val text = tab.textLayout().size
                val iconAndGap = with(tab.layoutInfo.density) { (24.dp + 4.dp).toPx() }
                assertTrue(label, text.width <= tab.size.width)
                assertTrue(label, iconAndGap + text.height <= tab.size.height)
            }
        }
    }

    @Test
    fun fiveLabelsStayWholeOnANarrowPhoneWithLargeText() {
        component.show(fontScale = 2f) {
            Box(Modifier.width(320.dp)) {
                BottomNav {
                    repeat(5) {
                        val icon = painterResource(R.drawable.ic_receipt)
                        TabItem("Transaksi", icon, icon, selected = false, onClick = {})
                    }
                }
            }
        }

        component.nodes { nodes ->
            assertEquals(5, nodes.tabs().size)
            for (tab in nodes.tabs()) {
                val layout = tab.textLayout()
                assertFalse(layout.hasVisualOverflow)
                assertTrue(layout.size.width <= tab.size.width)
            }
        }
    }

    @Test
    fun theBarTakes80AboveTheNavigationBar() {
        showBar()

        component.nodes { nodes ->
            val bar = nodes.single { it.config.getOrNull(SemanticsProperties.TestTag) == "bar" }
            with(bar.layoutInfo.density) {
                // Each padding and gap is rounded to whole pixels, and a tab carries the sum of that.
                val tolerance = 1.dp.toPx()
                assertEquals(80.dp.toPx() + insets.getBottom(this), bar.size.height.toFloat(), tolerance)
                for (label in labels) {
                    val tab = nodes.tab(label).size
                    assertEquals(label, 56.dp.toPx(), tab.height.toFloat(), tolerance)
                    assertEquals(label, 77.dp.toPx(), tab.width.toFloat(), tolerance)
                }
            }
        }
    }

    private fun showBar(fontScale: Float = 1f) = component.show(fontScale) {
        insets = NavigationBarDefaults.windowInsets
        Box(Modifier.width(360.dp)) {
            BottomNav(Modifier.testTag("bar")) {
                for ((label, drawables) in icons) {
                    TabItem(
                        label = label,
                        icon = painterResource(drawables.first),
                        selectedIcon = painterResource(drawables.second),
                        selected = selected == label,
                        onClick = {
                            selected = label
                            tapped += label
                        },
                    )
                }
            }
        }
    }

    private fun List<SemanticsNode>.tabs() =
        filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab }

    private fun List<SemanticsNode>.tab(label: String) = tabs().single { it.label() == label }

    private fun List<SemanticsNode>.labelsAndSelection() =
        tabs().map { it.label() to it.config[SemanticsProperties.Selected] }

    private fun SemanticsNode.label() = config[SemanticsProperties.Text].single().text
}
