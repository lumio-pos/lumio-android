package com.app.lumio.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BadgeTest {
    @get:Rule
    val component = ComponentRule()

    @Test
    fun everyToneReadsItsLabelOnceAndNothingElse() {
        showEveryTone()

        component.nodes { nodes ->
            val texts = nodes.mapNotNull { it.config.getOrNull(SemanticsProperties.Text) }.flatten().map { it.text }
            assertEquals(BadgeTone.entries.map { it.name }, texts)
            assertTrue(nodes.none { SemanticsProperties.ContentDescription in it.config })
        }
    }

    @Test
    fun everyToneHasTheHeightOfTheLibrary() {
        showEveryTone()

        for (tone in BadgeTone.entries) {
            val height = component.nodes { nodes ->
                val badge = nodes.single { it.config.getOrNull(SemanticsProperties.TestTag) == tone.name }
                with(badge.layoutInfo.density) { badge.size.height.toDp().value }
            }
            // Each padding rounds to whole pixels, so the height is not exactly 24 dp at every density.
            assertEquals(tone.name, 24f, height, 1f)
        }
    }

    @Test
    fun theLabelIsNotCutOffWithLargeText() {
        showEveryTone(fontScale = 2f)

        component.nodes { nodes ->
            for (tone in BadgeTone.entries) {
                val label = nodes.label(tone).textLayout()
                // hasVisualOverflow is true for every text narrower than the space it was offered.
                assertFalse(tone.name, label.didOverflowHeight)
                assertTrue(tone.name, (0 until label.lineCount).all { label.getLineRight(it) <= label.size.width })
            }
        }
    }

    private fun showEveryTone(fontScale: Float = 1f) = component.show(fontScale) {
        Column {
            for (tone in BadgeTone.entries) {
                Badge(tone.name, Modifier.testTag(tone.name), tone)
            }
        }
    }

    private fun List<SemanticsNode>.label(tone: BadgeTone) = single { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.map { it.text } == listOf(tone.name)
    }
}
