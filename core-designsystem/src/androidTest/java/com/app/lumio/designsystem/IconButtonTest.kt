package com.app.lumio.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class IconButtonTest {
    @get:Rule
    val component = ComponentRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val labels = IconButtonVariant.entries.flatMap { variant ->
        IconButtonSize.entries.map { size -> label(variant, size) }
    }
    private val tapped = mutableListOf<String>()

    @After
    fun backToTouch() = instrumentation.setInTouchMode(true)

    @Test
    fun aTapTriggersTheActionInEveryVariantAndSize() {
        showEveryVariantAndSize()

        for (label in labels) component.tap { it.button(label) }

        assertEquals(labels, tapped)
    }

    @Test
    fun aDisabledButtonIgnoresATapAndSaysSo() {
        showEveryVariantAndSize(enabled = false)

        for (label in labels) {
            component.tap { it.button(label) }
            assertTrue(label, component.nodes { SemanticsProperties.Disabled in it.button(label).config })
        }

        assertEquals(emptyList<String>(), tapped)
    }

    @Test
    fun theButtonCarriesItsLabel() {
        showEveryVariantAndSize()

        val described = component.nodes { nodes ->
            nodes.mapNotNull { node ->
                node.config.getOrNull(SemanticsProperties.ContentDescription)
                    ?.let { it to node.config.getOrNull(SemanticsProperties.Role) }
            }
        }

        assertEquals(labels.map { listOf(it) to Role.Button }.toSet(), described.toSet())
        assertEquals(labels.size, described.size)
    }

    @Test
    fun theButtonTakesTheKeyboardFocus() {
        instrumentation.setInTouchMode(false)
        showEveryVariantAndSize()

        for (label in labels) {
            component.nodes { it.button(label).config[SemanticsActions.RequestFocus].action?.invoke() }

            assertTrue(label, component.nodes { it.button(label).config[SemanticsProperties.Focused] })
        }
    }

    @Test
    fun theSizesAreThoseOfTheLibrary() {
        showEveryVariantAndSize()

        for (variant in IconButtonVariant.entries) {
            assertEquals(48f to 48f, sizeInDp(label(variant, IconButtonSize.Medium)))
            assertEquals(56f to 56f, sizeInDp(label(variant, IconButtonSize.Large)))
        }
    }

    private fun showEveryVariantAndSize(enabled: Boolean = true) = component.show {
        Column {
            for (variant in IconButtonVariant.entries) {
                for (size in IconButtonSize.entries) {
                    val label = label(variant, size)
                    IconButton(
                        icon = painterResource(R.drawable.ic_arrow_left),
                        contentDescription = label,
                        onClick = { tapped += label },
                        variant = variant,
                        size = size,
                        enabled = enabled,
                    )
                }
            }
        }
    }

    private fun label(variant: IconButtonVariant, size: IconButtonSize) = "$variant $size"

    private fun sizeInDp(label: String) = component.nodes { nodes ->
        val button = nodes.button(label)
        with(button.layoutInfo.density) { button.size.width.toDp().value to button.size.height.toDp().value }
    }

    private fun List<SemanticsNode>.button(label: String) = single { node ->
        node.config.getOrNull(SemanticsProperties.Role) == Role.Button &&
            node.config.getOrNull(SemanticsProperties.ContentDescription) == listOf(label)
    }
}
