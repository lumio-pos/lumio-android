package com.app.lumio.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ButtonTest {
    @get:Rule
    val component = ComponentRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var taps = 0

    @Test
    fun aTapTriggersTheAction() {
        component.show { Button("Simpan", { taps++ }) }

        component.tap { it.button("Simpan") }

        assertEquals(1, taps)
    }

    @Test
    fun aDisabledButtonIgnoresATapAndSaysSo() {
        component.show { Button("Simpan", { taps++ }, enabled = false) }

        component.tap { it.button("Simpan") }

        assertEquals(0, taps)
        assertTrue(component.nodes { SemanticsProperties.Disabled in it.button("Simpan").config })
    }

    @Test
    fun aLoadingButtonIgnoresATapAndSaysSo() {
        component.show { Button("Simpan", { taps++ }, loading = true) }

        component.tap { it.button("Simpan") }

        assertEquals(0, taps)
        assertTrue(component.nodes { SemanticsProperties.Disabled in it.button("Simpan").config })
    }

    @Test
    fun aButtonSaysThatItLoadsOnlyWhileItDoes() {
        var loading by mutableStateOf(false)
        component.show { Button("Simpan", {}, loading = loading) }
        assertNull(state())

        instrumentation.runOnMainSync { loading = true }
        assertEquals("Memuat", state())

        instrumentation.runOnMainSync { loading = false }
        assertNull(state())
    }

    @Test
    fun aDisabledButtonDoesNotSayThatItLoads() {
        component.show { Button("Simpan", {}, enabled = false) }

        assertNull(state())
    }

    /** As when the connection drops while the button loads. */
    @Test
    fun aLoadingButtonStaysTheSameWhenItIsDisabledToo() {
        var enabled by mutableStateOf(true)
        component.show { Button("Simpan", { taps++ }, enabled = enabled, loading = true) }
        component.focus { it.button("Simpan") }

        instrumentation.runOnMainSync { enabled = false }

        assertTrue(component.nodes { it.button("Simpan").config[SemanticsProperties.Focused] })
        assertEquals("Memuat", state())
        component.tap { it.button("Simpan") }
        assertEquals(0, taps)
    }

    @Test
    fun aButtonKeepsTheKeyboardFocusWhenItStartsLoading() {
        var loading by mutableStateOf(false)
        component.show { Button("Simpan", {}, loading = loading) }
        component.focus { it.button("Simpan") }

        instrumentation.runOnMainSync { loading = true }

        assertTrue(component.nodes { it.button("Simpan").config[SemanticsProperties.Focused] })
    }

    @Test
    fun theSizesAreThoseOfTheLibrary() {
        component.show {
            Column {
                Button("Tombol", {}, size = ButtonSize.Medium)
                Button("Tombol", {}, size = ButtonSize.Large)
            }
        }

        val heights = component.nodes { nodes -> nodes.buttons().map { it.heightInDp() } }

        // Each padding is rounded to whole pixels, so a height can be off by almost 1 dp.
        assertEquals(2, heights.size)
        assertEquals(48f, heights[0], 1f)
        assertEquals(56f, heights[1], 1f)
    }

    @Test
    fun aLongLabelIsNotCutOffWithLargeText() {
        component.show(fontScale = 2f) { Button("Simpan dan cetak struk", {}, Modifier.width(200.dp)) }

        component.nodes { nodes ->
            val button = nodes.button("Simpan dan cetak struk")
            val label = button.textLayout()
            assertFalse(label.hasVisualOverflow)
            assertTrue(label.lineCount > 1)
            assertTrue(label.size.height < button.size.height)
        }
    }

    private fun state(): String? =
        component.nodes { it.button("Simpan").config.getOrNull(SemanticsProperties.StateDescription) }

    private fun List<SemanticsNode>.button(label: String) =
        buttons().single { it.label() == label }
}
