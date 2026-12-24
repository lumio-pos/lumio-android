package com.app.lumio.designsystem

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MenuTest {
    @get:Rule
    val component = ComponentRule()

    private val periods = listOf("Hari ini", "Kemarin", "7 hari terakhir", "Pilih tanggal")
    private val picked = mutableListOf<String>()
    private var open by mutableStateOf(false)
    private var dismissed = 0

    /** Where the field and the space inside the margins of the screen are, in dp on the screen. */
    private lateinit var field: Rect
    private lateinit var area: Rect

    @Test
    fun theMenuOpensUnderItsField() {
        openMenu(Modifier.width(128.dp), Alignment.TopEnd)
        val narrow = menu()
        assertEquals(field.bottom + 4, narrow.top, TOLERANCE)
        assertEquals(field.right, narrow.right, TOLERANCE)
        assertEquals(208f, narrow.width, TOLERANCE)
        assertInsideTheArea(narrow)

        openMenu(Modifier.fillMaxWidth())
        val wide = menu()
        assertEquals(field.bottom + 4, wide.top, TOLERANCE)
        assertEquals(field.left, wide.left, TOLERANCE)
        assertEquals(field.width, wide.width, TOLERANCE)
        assertInsideTheArea(wide)
    }

    @Test
    fun aLongLabelWidensTheMenuUpToTheScreen() {
        val label = "Kopi Lumio Senopati Raya, lantai dasar gedung parkir sebelah timur"
        openMenu(Modifier.width(128.dp), labels = listOf(label))

        val menu = menu()
        assertEquals(area.left, menu.left, TOLERANCE)
        assertEquals(area.right, menu.right, TOLERANCE)
        component.nodes { nodes ->
            val text = nodes.item(label).textLayout()
            assertFalse(text.isCut())
            assertTrue(text.lineCount > 1)
        }
    }

    @Test
    fun atTheBottomOfTheScreenItOpensAbove() {
        openMenu(Modifier.width(128.dp), Alignment.BottomStart)

        val menu = menu()
        assertEquals(field.top - 4, menu.bottom, TOLERANCE)
        assertEquals(field.left, menu.left, TOLERANCE)
        assertInsideTheArea(menu)
    }

    /** The keyboard closes when the menu takes the focus, so a menu that made room for it would jump. */
    @Test
    fun theMenuDoesNotMakeRoomForTheKeyboard() {
        component.show {}
        addKeyboardInsets(320)
        openMenu(Modifier.width(128.dp), Alignment.BottomStart)

        val menu = menu()
        assertEquals(field.bottom + 4, menu.top, TOLERANCE)
        // The area ends above the keyboard, so this fails when the insets did not arrive.
        assertTrue("$menu in $area", menu.bottom > area.bottom + TOLERANCE)
    }

    /** Nothing else on this screen reads the insets, so the menu has to have them by itself, from its first frame. */
    @Test
    fun aLongMenuStaysBelowTheStatusBar() {
        val tops = mutableSetOf<Float>()
        val firstItem = Modifier.onGloballyPositioned { tops += it.positionInRoot().y }
        component.show {
            Box(Modifier.fillMaxSize(), Alignment.BottomStart) {
                FieldWithMenu(Modifier.fillMaxWidth(), List(20) { "Outlet ${it + 1}" }, firstItem = firstItem)
            }
        }
        // The insets reach the content some frames after it is shown.
        repeat(30) { component.nodes { } }
        component.tap { it.buttons().single() }

        component.nodes { nodes ->
            val insets = checkNotNull(ViewCompat.getRootWindowInsets((nodes.first().root as ViewRootForTest).view))
            val statusBar = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            assertTrue(statusBar > 0)
            val item = nodes.items().first()
            // The margin of the screen and the padding of the menu.
            assertEquals(item.inDp(statusBar.toFloat()) + 16 + 4, item.inDp(tops.first()), TOLERANCE)
            assertEquals("$tops", 1, tops.size)
        }
    }

    @Test
    fun aPickCallsTheActionAndClosesTheMenu() {
        openMenu()
        component.tap { it.item("Kemarin") }
        assertEquals(listOf("Kemarin"), picked)
        assertClosed(dismissals = 1)

        component.tap { it.buttons().single() }
        component.tap { it.item("Hari ini") }
        assertEquals(listOf("Kemarin", "Hari ini"), picked)
        assertClosed(dismissals = 2)
    }

    @Test
    fun aDisabledItemDoesNothingAndSaysSo() {
        openMenu(disabled = "Kemarin")

        component.tap { it.item("Kemarin") }

        assertStillOpen()
        component.nodes { nodes ->
            val disabled = nodes.items().filter { SemanticsProperties.Disabled in it.config }
            assertEquals(listOf("Kemarin"), disabled.map { it.label() })
        }
    }

    @Test
    fun theMenuSaysWhichItemIsSelected() {
        openMenu()

        component.nodes { nodes ->
            assertEquals(
                periods.map { it to (it == "Hari ini") },
                nodes.items().map { it.label() to it.config[SemanticsProperties.Selected] },
            )
            assertEquals(periods.size, nodes.count { SemanticsProperties.Text in it.config })
            assertTrue(nodes.none { SemanticsProperties.ContentDescription in it.config })
        }
    }

    @Test
    fun aTapOutsideClosesTheMenu() {
        openMenu()

        component.tapAt(Offset(10f, 10f))

        assertEquals(emptyList<String>(), picked)
        assertClosed(dismissals = 1)
    }

    @Test
    fun backClosesTheMenu() {
        openMenu()

        component.back()

        assertEquals(emptyList<String>(), picked)
        assertClosed(dismissals = 1)
    }

    @Test
    fun aTapOnTheEdgeOfTheMenuKeepsItOpen() {
        openMenu()

        // Half of the 4 between the edge of the menu and its first item.
        component.tapAt(
            component.nodes { nodes ->
                val menu = nodes.menu()
                menu.boundsInRoot.topCenter + Offset(0f, 2 * menu.layoutInfo.density.density)
            },
        )

        assertStillOpen()
    }

    @Test
    fun aLongMenuScrollsToItsEnd() {
        val outlets = List(20) { "Outlet ${it + 1}" }
        openMenu(labels = outlets)
        assertInsideTheArea(menu())

        component.nodes { nodes ->
            val menu = nodes.menu()
            menu.config[SemanticsActions.ScrollBy].action?.invoke(0f, menu.scrollRange().maxValue())
        }
        component.waitUntil("The menu did not scroll to its end") {
            component.nodes { nodes -> nodes.menu().scrollRange().run { maxValue() > 0 && value() == maxValue() } }
        }
        component.tap { it.item("Outlet 20") }

        assertEquals(listOf("Outlet 20"), picked)
        assertClosed(dismissals = 1)
    }

    @Test
    fun theItemTakesTheKeyboardFocus() {
        openMenu()

        for (label in periods) component.focus { it.item(label) }
    }

    @Test
    fun withLargeTextNoLabelIsCut() {
        val labels = periods + "Kopi Lumio Senopati Raya"
        component.show(fontScale = 2f) {
            Box(Modifier.width(208.dp)) {
                MenuPanel({}) {
                    for (label in labels) MenuItem(label, selected = label == labels.last(), onClick = {})
                }
            }
        }

        component.nodes { nodes ->
            assertEquals(labels, nodes.items().map { it.label() })
            for (item in nodes.items()) {
                val text = item.textLayout()
                assertFalse(item.label(), text.isCut())
                assertTrue(item.label(), text.size.width <= item.size.width)
                assertTrue(item.label(), text.size.height <= item.size.height)
            }
            assertTrue(nodes.items().last().textLayout().lineCount > 1)
        }
    }

    /** Shows a field with a menu and opens it with a touch. The first of the [labels] is selected. */
    private fun openMenu(
        fieldModifier: Modifier = Modifier.fillMaxWidth(),
        alignment: Alignment = Alignment.TopStart,
        labels: List<String> = periods,
        disabled: String? = null,
    ) {
        open = false
        component.show {
            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp).testTag(AREA), alignment) {
                FieldWithMenu(fieldModifier, labels, disabled)
            }
        }
        // The insets reach the content some frames after it is shown, and the field moves with them.
        component.waitUntil("The insets did not arrive") {
            component.nodes { it.tagged(AREA).onScreen().top > 16 + TOLERANCE }
        }
        component.nodes { nodes ->
            field = nodes.buttons().single().onScreen()
            area = nodes.tagged(AREA).onScreen()
        }
        component.tap { it.buttons().single() }
    }

    @Composable
    private fun FieldWithMenu(
        modifier: Modifier,
        labels: List<String>,
        disabled: String? = null,
        firstItem: Modifier = Modifier,
    ) {
        Box(modifier) {
            TextFieldPicker(labels.first(), "Pilihan", { open = true }, labelVisible = false)
            Menu(
                expanded = open,
                onDismissRequest = {
                    open = false
                    dismissed++
                },
            ) {
                for (label in labels) {
                    val selected = label == labels.first()
                    val item = if (selected) firstItem else Modifier
                    MenuItem(label, selected, { picked += label }, item, enabled = label != disabled)
                }
            }
        }
    }

    /** Tells the activity that a keyboard of [height] dp is open. A real one depends on the settings of the device. */
    private fun addKeyboardInsets(height: Int) = component.nodes { nodes ->
        val root = nodes.first()
        val pixels = (height * root.layoutInfo.density.density).toInt()
        val content = (root.root as ViewRootForTest).view.rootView.findViewById<View>(android.R.id.content)
        ViewCompat.setOnApplyWindowInsetsListener(content) { _, insets ->
            WindowInsetsCompat.Builder(insets)
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, pixels))
                .setVisible(WindowInsetsCompat.Type.ime(), true)
                .build()
        }
        ViewCompat.requestApplyInsets(content)
    }

    private fun menu() = component.nodes { it.menu().onScreen() }

    private fun assertInsideTheArea(menu: Rect) {
        assertTrue("$menu in $area", menu.left >= area.left - TOLERANCE && menu.right <= area.right + TOLERANCE)
        assertTrue("$menu in $area", menu.top >= area.top - TOLERANCE && menu.bottom <= area.bottom + TOLERANCE)
    }

    private fun assertClosed(dismissals: Int) {
        assertEquals(dismissals, dismissed)
        assertTrue(component.nodes { it.items().isEmpty() })
    }

    private fun assertStillOpen() {
        assertEquals(emptyList<String>(), picked)
        assertEquals(0, dismissed)
        assertEquals(periods, component.nodes { nodes -> nodes.items().map { it.label() } })
    }

    private fun List<SemanticsNode>.menu() = single { SemanticsProperties.SelectableGroup in it.config }

    private fun List<SemanticsNode>.items() =
        filter { it.config.getOrNull(SemanticsProperties.Role) == Role.RadioButton }

    private fun List<SemanticsNode>.item(label: String) = items().single { it.label() == label }

    private fun SemanticsNode.scrollRange() = config[SemanticsProperties.VerticalScrollAxisRange]

    private fun SemanticsNode.onScreen(): Rect {
        val pixels = Rect(positionOnScreen, size.toSize())
        return Rect(inDp(pixels.left), inDp(pixels.top), inDp(pixels.right), inDp(pixels.bottom))
    }

    private companion object {
        const val AREA = "area"

        /** Each padding is rounded to whole pixels, so an edge can be off by almost 1 dp. */
        const val TOLERANCE = 1f
    }
}
