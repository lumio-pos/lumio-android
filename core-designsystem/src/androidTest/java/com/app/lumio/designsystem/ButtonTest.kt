package com.app.lumio.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ButtonTest {
    @get:Rule
    val component = ComponentRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var taps = 0

    @After
    fun backToTouch() = instrumentation.setInTouchMode(true)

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
    fun aButtonKeepsTheKeyboardFocusWhenItStartsLoading() {
        var loading by mutableStateOf(false)
        instrumentation.setInTouchMode(false)
        component.show { Button("Simpan", {}, loading = loading) }
        component.nodes { it.button("Simpan").config[SemanticsActions.RequestFocus].action?.invoke() }
        assertTrue(component.nodes { it.button("Simpan").config[SemanticsProperties.Focused] })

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

        assertEquals(listOf(48f, 56f), heights)
    }

    @Test
    fun aLongLabelIsNotCutOffWithLargeText() {
        component.show {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                Button("Simpan dan cetak struk", {}, Modifier.width(200.dp))
            }
        }

        component.nodes { nodes ->
            val button = nodes.button("Simpan dan cetak struk")
            val layouts = mutableListOf<TextLayoutResult>()
            button.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            assertFalse(layouts.single().hasVisualOverflow)
            assertTrue(layouts.single().lineCount > 1)
            assertTrue(layouts.single().size.height < button.size.height)
        }
    }

    private fun List<SemanticsNode>.buttons() =
        filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }

    private fun List<SemanticsNode>.button(label: String) =
        buttons().single { node -> node.config[SemanticsProperties.Text].single().text == label }

    private fun SemanticsNode.heightInDp() = with(layoutInfo.density) { size.height.toDp().value }
}
