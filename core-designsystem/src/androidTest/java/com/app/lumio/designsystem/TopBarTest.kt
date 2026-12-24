package com.app.lumio.designsystem

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TopBarTest {
    @get:Rule
    val component = ComponentRule()

    private var topInset = 0
    private var leftInset = 0
    private var rightInset = 0
    private var backs = 0

    @Test
    fun withoutBackTheTitleStartsAt16() {
        show("Transaksi")

        component.nodes { nodes ->
            assertEquals(emptyList<SemanticsNode>(), nodes.buttons())
            assertEquals(16f, nodes.titleStart(), TOLERANCE)
        }
    }

    @Test
    fun withBackTheTitleStartsAt68() {
        show("Transaksi", onBack = {})

        component.nodes { nodes ->
            assertEquals("Transaksi", nodes.title().config[SemanticsProperties.Text].single().text)
            assertEquals(
                listOf("Kembali"),
                nodes.buttons().single().config.getOrNull(SemanticsProperties.ContentDescription),
            )
            assertEquals(68f, nodes.titleStart(), TOLERANCE)
        }
    }

    @Test
    fun aTapOnBackCallsOnBack() {
        show("Transaksi", onBack = { backs++ })

        component.tap { it.buttons().single() }

        assertEquals(1, backs)
    }

    @Test
    fun aTitleThatIsTooLongEndsInAnEllipsis() {
        show("Laporan penjualan per produk dan kategori bulan ini", onBack = {})

        component.nodes { nodes ->
            val bar = nodes.bar()
            val title = nodes.title()
            val layout = title.textLayout()
            assertEquals(1, layout.lineCount)
            assertTrue(layout.isLineEllipsized(0))
            val barEnd = bar.positionInRoot.x + bar.size.width - rightInset
            assertEquals(16f, bar.inDp(barEnd - (title.positionInRoot.x + title.size.width)), TOLERANCE)
        }
    }

    @Test
    fun theTitleIsNotCutOffWithLargeText() {
        show("Transaksi", onBack = {}, fontScale = 2f)

        component.nodes { nodes ->
            val bar = nodes.bar()
            val title = nodes.title()
            assertFalse(title.textLayout().didOverflowHeight)
            assertTrue(title.positionInRoot.y >= bar.positionInRoot.y + topInset)
            assertTrue(title.positionInRoot.y + title.size.height <= bar.positionInRoot.y + bar.size.height)
            // A parent that clips makes the bounds smaller than the size.
            assertEquals(title.size.height.toFloat(), title.boundsInRoot.height, TOLERANCE)
        }
    }

    @Test
    fun theBarIs56HighBelowTheStatusBar() {
        show("Transaksi")

        component.nodes { nodes ->
            val bar = nodes.bar()
            assertEquals(56f, bar.inDp(bar.size.height.toFloat() - topInset), TOLERANCE)
        }
    }

    private fun show(title: String, onBack: (() -> Unit)? = null, fontScale: Float = 1f) =
        component.show(fontScale) {
            val density = LocalDensity.current
            val direction = LocalLayoutDirection.current
            topInset = WindowInsets.safeDrawing.getTop(density)
            leftInset = WindowInsets.safeDrawing.getLeft(density, direction)
            rightInset = WindowInsets.safeDrawing.getRight(density, direction)
            TopBar(title, Modifier.testTag(BAR).width(360.dp), onBack)
        }

    private fun List<SemanticsNode>.bar() =
        single { it.config.getOrNull(SemanticsProperties.TestTag) == BAR }

    private fun List<SemanticsNode>.title() = single { SemanticsProperties.Heading in it.config }

    private fun List<SemanticsNode>.buttons() =
        filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }

    /** The left edge of the title in dp, from the edge of the bar and without the inset of the screen. */
    private fun List<SemanticsNode>.titleStart(): Float {
        val bar = bar()
        return bar.inDp(title().positionInRoot.x - bar.positionInRoot.x - leftInset)
    }

    private fun SemanticsNode.inDp(pixels: Float) = with(layoutInfo.density) { pixels.toDp().value }

    private companion object {
        const val BAR = "bar"

        /** Each padding is rounded to whole pixels, so the sum can be off by almost 1 dp. */
        const val TOLERANCE = 1f
    }
}
