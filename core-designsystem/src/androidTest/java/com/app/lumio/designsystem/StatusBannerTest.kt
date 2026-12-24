package com.app.lumio.designsystem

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

        val height = component.nodes { nodes ->
            val banner = nodes.single { it.config.getOrNull(SemanticsProperties.TestTag) == "banner" }
            with(banner.layoutInfo.density) { banner.size.height.toDp().value }
        }

        assertEquals(48f, height)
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

    private fun List<SemanticsNode>.message() = single { SemanticsProperties.Text in it.config }
}
