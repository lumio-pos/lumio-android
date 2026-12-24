package com.app.lumio.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class StatusBannerTest {
    @get:Rule
    val component = ComponentRule()

    private val title = "Langganan belum dibayar"
    private val closed = mutableListOf<StatusBannerTone>()

    /** TalkBack reads a polite live region on its own, without the focus on it. */
    @Test
    fun theMessageIsAPoliteLiveRegion() {
        component.show { StatusBanner("Offline.") }

        val liveRegion = component.nodes { it.message().config.getOrNull(SemanticsProperties.LiveRegion) }

        assertEquals(LiveRegionMode.Polite, liveRegion)
    }

    @Test
    fun aShortMessageHasTheHeightOfTheLibrary() {
        component.show { StatusBanner("Offline.", Modifier.testTag("banner")) }

        val height = component.nodes { it.tagged("banner").heightInDp() }

        // Each padding is rounded to whole pixels, so the height is not exactly 48 dp at every density.
        assertEquals(48f, height, 1f)
    }

    @Test
    fun aLongMessageIsNotCutOffWithLargeText() {
        val message = "Offline. Transaksi tetap tersimpan dan dikirim saat tersambung lagi."
        component.show(fontScale = 2f) { StatusBanner(message, Modifier.width(320.dp)) }

        component.nodes { nodes ->
            val text = nodes.message().textLayout()
            assertFalse(text.hasVisualOverflow)
            assertTrue(text.lineCount > 1)
        }
    }

    @Test
    fun theTitleAndTheMessageAreReadTogether() {
        component.show { StatusBanner("Offline.", title = title, onClose = {}) }

        component.nodes { nodes ->
            val text = nodes.message()
            assertEquals(listOf(title, "Offline."), text.config[SemanticsProperties.Text].map { it.text })
            assertEquals(LiveRegionMode.Polite, text.config.getOrNull(SemanticsProperties.LiveRegion))
        }
    }

    @Test
    fun theCloseButtonStandsBesideTheText() {
        component.show { StatusBanner("Offline.", title = title, onClose = {}) }

        component.nodes { nodes ->
            val close = nodes.buttons().single()
            assertEquals(listOf("Tutup"), close.config.getOrNull(SemanticsProperties.ContentDescription))
            assertFalse(SemanticsProperties.LiveRegion in close.config)
            assertEquals(48f, close.inDp(close.size.width.toFloat()), 1f)
            assertEquals(48f, close.heightInDp(), 1f)
            assertTrue(nodes.message().boundsInRoot.right <= close.boundsInRoot.left)
        }
    }

    @Test
    fun aTapOnCloseCallsOnCloseOnceInEveryTone() {
        component.show {
            Column {
                for (tone in StatusBannerTone.entries) {
                    StatusBanner("Offline.", tone = tone, title = title, onClose = { closed += tone })
                }
            }
        }

        for (index in StatusBannerTone.entries.indices) component.tap { it.buttons()[index] }

        assertEquals(StatusBannerTone.entries, closed)
    }

    @Test
    fun withoutATitleAndOnCloseThereIsOnlyTheMessage() {
        component.show { StatusBanner("Offline.") }

        component.nodes { nodes ->
            assertEquals("Offline.", nodes.message().label())
            assertEquals(emptyList<SemanticsNode>(), nodes.buttons())
        }
    }

    @Test
    fun theTitleAndTheCloseButtonMakeTheBannerHigher() {
        component.show {
            Column {
                StatusBanner("Offline.", Modifier.testTag("title"), title = title)
                StatusBanner("Offline.", Modifier.testTag("close"), onClose = {})
                StatusBanner("Offline.", Modifier.testTag("both"), title = title, onClose = {})
            }
        }

        component.nodes { nodes ->
            assertEquals(56f, nodes.tagged("title").heightInDp(), 1f)
            assertEquals(64f, nodes.tagged("close").heightInDp(), 1f)
            assertEquals(64f, nodes.tagged("both").heightInDp(), 1f)
        }
    }

    @Test
    fun besideTheCloseButtonNoTextIsCutOffWithLargeText() {
        val message = "Kasir berhenti jualan mulai 3 Jan 2027."
        component.show(fontScale = 2f) {
            StatusBanner(message, Modifier.width(320.dp), title = title, onClose = {})
        }

        component.nodes(merged = false) { nodes ->
            val texts = nodes.filter { SemanticsProperties.Text in it.config }
            assertEquals(listOf(title, message), texts.map { it.label() })
            for (text in texts) assertFalse(text.label(), text.textLayout().isCut())
            assertTrue(texts.last().textLayout().lineCount > 1)
        }
    }

    private fun List<SemanticsNode>.message() = single { SemanticsProperties.Text in it.config }
}
