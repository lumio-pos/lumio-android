package com.app.lumio.designsystem

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TextFieldTest {
    @get:Rule
    val component = ComponentRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun aPasswordIsMaskedForAccessibilityServices() {
        component.show { TextField(TextFieldState("rahasia"), "Kata sandi", password = true) }

        component.nodes { nodes ->
            assertEquals("•••••••", nodes.field().config[SemanticsProperties.EditableText].text)
            assertTrue(SemanticsProperties.Password in nodes.field().config)
        }
    }

    @Test
    fun aPasswordIsMaskedOnTheScreen() {
        component.show { TextField(TextFieldState("rahasia"), "Kata sandi", password = true) }

        assertEquals("•••••••", component.nodes { it.field().textLayout().layoutInput.text.text })
    }

    @Test
    fun aTapFocusesAFieldThatTakesInput() {
        component.show { TextField(TextFieldState(), "Email") }

        component.tap { it.field() }

        component.nodes { nodes ->
            assertTrue(nodes.field().config[SemanticsProperties.Focused])
            assertTrue(SemanticsActions.SetText in nodes.field().config)
        }
    }

    @Test
    fun aDisabledFieldTakesNoInput() {
        component.show { TextField(TextFieldState(), "Email", enabled = false) }

        component.tap { it.field() }

        component.nodes { nodes ->
            assertTrue(SemanticsProperties.Disabled in nodes.field().config)
            assertFalse(nodes.field().config.getOrNull(SemanticsProperties.Focused) == true)
            assertFalse(SemanticsActions.SetText in nodes.field().config)
        }
    }

    @Test
    fun theFieldCarriesItsLabelAndItsError() {
        component.show { TextField(TextFieldState(), "Email", helper = "Bantuan", error = "Email belum lengkap") }

        component.nodes { nodes ->
            assertEquals(listOf("Email"), nodes.field().config[SemanticsProperties.Text].map { it.text })
            assertEquals("Email belum lengkap", nodes.field().config[SemanticsProperties.Error])
        }
    }

    @Test
    fun theFieldKeepsItsHeightWhenAnErrorReplacesTheHelper() {
        var error by mutableStateOf<String?>(null)
        component.show { TextField(TextFieldState("kopi"), "Email", helper = "Bantuan", error = error) }
        val before = component.nodes { it.field().size }

        instrumentation.runOnMainSync { error = "Salah" }

        component.nodes { nodes ->
            assertTrue(SemanticsProperties.Error in nodes.field().config)
            assertEquals(before, nodes.field().size)
        }
    }

    @Test
    fun theTextIsNotCutOffWithLargeText() {
        component.show {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                TextField(TextFieldState("kopi"), "Email", Modifier.width(240.dp))
            }
        }

        assertFalse(component.nodes { it.field().textLayout().hasVisualOverflow })
    }

    private fun List<SemanticsNode>.field() = single { SemanticsProperties.EditableText in it.config }

    private fun SemanticsNode.textLayout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }
}
