package com.app.lumio.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class IconButtonTest {
    @get:Rule
    val component = ComponentRule()

    private val labels = IconButtonVariant.entries.flatMap { variant ->
        IconButtonSize.entries.map { size -> label(variant, size) }
    }
    private val tapped = mutableListOf<String>()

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
        showEveryVariantAndSize()

        for (label in labels) component.focus { it.button(label) }
    }

    @Test
    fun theSizesAreThoseOfTheLibrary() {
        showEveryVariantAndSize()

        for (variant in IconButtonVariant.entries) {
            assertSize(48f, label(variant, IconButtonSize.Medium))
            assertSize(56f, label(variant, IconButtonSize.Large))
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

    /** A size is rounded to whole pixels, so it is not exact at every density. */
    private fun assertSize(expected: Float, label: String) = component.nodes { nodes ->
        val button = nodes.button(label)
        assertEquals(label, expected, button.inDp(button.size.width.toFloat()), 1f)
        assertEquals(label, expected, button.heightInDp(), 1f)
    }

    private fun List<SemanticsNode>.button(label: String) = single { node ->
        node.config.getOrNull(SemanticsProperties.Role) == Role.Button &&
            node.config.getOrNull(SemanticsProperties.ContentDescription) == listOf(label)
    }
}
