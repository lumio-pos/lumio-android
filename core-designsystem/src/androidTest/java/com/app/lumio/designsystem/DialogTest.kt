package com.app.lumio.designsystem

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DialogTest {
    @get:Rule
    val component = ComponentRule()

    private val outside = Offset(10f, 10f)
    private var confirmed = 0
    private var dismissed = 0

    @Test
    fun theConfirmButtonConfirmsInBothTypes() {
        for (type in DialogType.entries) {
            confirmed = 0
            showDialog(type = type)

            component.tap { it.button(CONFIRM) }

            assertEquals("$type", 1, confirmed)
        }
        assertEquals(0, dismissed)
    }

    @Test
    fun theCancelButtonCancelsInBothTypes() {
        for (type in DialogType.entries) {
            dismissed = 0
            showDialog(type = type)

            component.tap { it.button(CANCEL) }

            assertEquals("$type", 1, dismissed)
        }
        assertEquals(0, confirmed)
    }

    @Test
    fun withoutACancelLabelThereIsOneButtonAndATapOutsideStillCancels() {
        showDialog(cancelLabel = null)

        assertEquals(listOf(CONFIRM), component.nodes { nodes -> nodes.buttons().map { it.text() } })
        component.tapAt(outside)

        assertEquals(1, dismissed)
    }

    @Test
    fun theBackGestureCancels() {
        showDialog()

        component.back()

        assertEquals(1, dismissed)
        assertEquals(0, confirmed)
    }

    @Test
    fun aTapOutsideCancels() {
        showDialog()

        component.tapAt(outside)

        assertEquals(1, dismissed)
        assertEquals(0, confirmed)
    }

    @Test
    fun aTapOnTheCardDoesNotCancel() {
        showDialog()

        component.tap { nodes -> nodes.single { it.text() == TITLE } }

        assertEquals(0, dismissed)
    }

    @Test
    fun whileLoadingNothingConfirmsOrCancels() {
        showDialog(loading = true)

        for (label in listOf(CANCEL, CONFIRM)) {
            assertTrue(label, component.nodes { SemanticsProperties.Disabled in it.button(label).config })
            component.tap { it.button(label) }
        }
        component.tapAt(outside)
        component.back()

        assertEquals(0, confirmed)
        assertEquals(0, dismissed)
    }

    @Test
    fun theButtonsDoNotMoveWhenLoadingStarts() {
        var loading by mutableStateOf(false)
        component.show {
            // The confirm label fits its half of this width without the spinner, but not with it.
            Box(Modifier.width(312.dp)) {
                DialogCard(TITLE, BODY, CONFIRM, {}, {}, cancelLabel = CANCEL, loading = loading)
            }
        }
        val idle = component.nodes { nodes -> nodes.buttons().map { it.boundsInRoot } }

        component.nodes { loading = true }

        component.nodes { nodes ->
            assertTrue(SemanticsProperties.Disabled in nodes.button(CONFIRM).config)
            val tolerance = nodes.first().layoutInfo.density.density
            for ((before, button) in idle.zip(nodes.buttons())) {
                val after = button.boundsInRoot
                assertEquals("${button.text()} left", before.left, after.left, tolerance)
                assertEquals("${button.text()} top", before.top, after.top, tolerance)
                assertEquals("${button.text()} right", before.right, after.right, tolerance)
                assertEquals("${button.text()} bottom", before.bottom, after.bottom, tolerance)
            }
        }
    }

    @Test
    fun theTitleIsAHeadingAndComesFirst() {
        showDialog()

        component.nodes { nodes ->
            assertTrue(nodes.any { SemanticsProperties.IsDialog in it.config })
            val first = nodes.first { it.text() != null }
            assertEquals(TITLE, first.text())
            assertTrue(SemanticsProperties.Heading in first.config)
        }
    }

    @Test
    fun withLargeTextEveryTextAndButtonCanBeReached() {
        component.show(fontScale = 2f) {
            Box(Modifier.size(width = 312.dp, height = 300.dp)) {
                DialogCard(TITLE, BODY, CONFIRM, {}, {}, cancelLabel = CANCEL)
            }
        }

        component.nodes { nodes ->
            for (node in nodes.filter { it.text() != null }) {
                val text = node.textLayout()
                // hasVisualOverflow is true for every text narrower than the space it was offered.
                assertFalse(node.text(), text.didOverflowHeight)
                // A centered line does not start at 0, so its width counts and not its right edge. Its edges are
                // rounded outwards to whole pixels, which adds up to one.
                val widest = (0 until text.lineCount).maxOf { text.getLineRight(it) - text.getLineLeft(it) }
                assertTrue(node.text(), widest <= text.size.width + 1)
            }
            // Both labels are one word, so a second line would be a break inside it.
            for (button in nodes.buttons()) assertEquals(button.text(), 1, button.textLayout().lineCount)
        }
        scrollToTheEnd()
        component.nodes { nodes ->
            val confirm = nodes.button(CONFIRM)
            assertEquals(confirm.size.height.toFloat(), confirm.boundsInRoot.height, 1f)
        }
    }

    private fun showDialog(
        type: DialogType = DialogType.Default,
        cancelLabel: String? = CANCEL,
        loading: Boolean = false,
    ) = component.show {
        Dialog(TITLE, BODY, CONFIRM, { confirmed++ }, { dismissed++ }, type, cancelLabel, loading)
    }

    /** The scroll action is animated, so the end is reached some frames later. */
    private fun scrollToTheEnd() {
        component.nodes { nodes ->
            val card = nodes.scrollable()
            card.config[SemanticsActions.ScrollBy].action?.invoke(0f, card.scrollRange().maxValue())
        }
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (component.nodes { nodes -> nodes.scrollable().scrollRange().run { value() < maxValue() } }) {
            check(SystemClock.uptimeMillis() < deadline) { "The card did not scroll to its end" }
        }
    }

    private fun List<SemanticsNode>.scrollable() = single { SemanticsActions.ScrollBy in it.config }

    private fun SemanticsNode.scrollRange() = config[SemanticsProperties.VerticalScrollAxisRange]

    private fun List<SemanticsNode>.buttons() =
        filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }

    private fun List<SemanticsNode>.button(label: String) = buttons().single { it.text() == label }

    private fun SemanticsNode.text() = config.getOrNull(SemanticsProperties.Text)?.single()?.text

    private companion object {
        const val TITLE = "Keluar dari akun?"
        const val BODY = "Anda perlu masuk lagi untuk melihat laporan."
        const val CONFIRM = "Lanjutkan"
        const val CANCEL = "Batal"
    }
}
