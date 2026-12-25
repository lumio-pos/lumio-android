package com.app.lumio.owner.shared.stale

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.waitUntil
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class StaleBannerTest {
    @get:Rule
    val screen = ScreenRule()

    private val zoneOfThePhone = TimeZone.getDefault()
    private val owner = Owner()

    @Before
    fun goToWit() = TimeZone.setDefault(TimeZone.getTimeZone(WIT))

    @After
    fun goBack() = TimeZone.setDefault(zoneOfThePhone)

    @Test
    fun figuresOfTodayShowTheTimeInTheZoneOfThePhone() = runBlocking(Dispatchers.Main) {
        show(StaleReason.Offline, today())
        waitUntil("Offline. Angka dari pukul\u00A013.58.") { message() }

        show(StaleReason.NoAnswer, today())
        waitUntil("Lumio belum merespons. Angka dari pukul\u00A013.58.") { message() }
    }

    @Test
    fun figuresOfAnotherDayShowTheDateToo() = runBlocking(Dispatchers.Main) {
        show(StaleReason.Offline, ANOTHER_DAY)
        waitUntil("Offline. Angka dari 19\u00A0Des pukul\u00A013.58.") { message() }

        show(StaleReason.NoAnswer, ANOTHER_DAY)
        waitUntil("Lumio belum merespons. Angka dari 19\u00A0Des pukul\u00A013.58.") { message() }
    }

    /** The zone changes here, because a test cannot move the clock of the phone to the next day. */
    @Test
    fun theTimeIsWorkedOutAgainWhenTheAppComesBack() = runBlocking(Dispatchers.Main) {
        show(StaleReason.Offline, ANOTHER_DAY)
        waitUntil("Offline. Angka dari 19\u00A0Des pukul\u00A013.58.") { message() }

        owner.lifecycle.currentState = Lifecycle.State.STARTED
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"))
        owner.lifecycle.currentState = Lifecycle.State.RESUMED

        waitUntil("Offline. Angka dari 19\u00A0Des pukul\u00A011.58.") { message() }
    }

    /** TalkBack reads a polite live region on its own, without the focus on it. */
    @Test
    fun theBannerIsAPoliteLiveRegion() = runBlocking(Dispatchers.Main) {
        show(StaleReason.Offline, today())

        waitUntil(LiveRegionMode.Polite) { textNode()?.config?.getOrNull(SemanticsProperties.LiveRegion) }
    }

    @Test
    fun theLongestTextIsNotCutOffWithLargeText() = runBlocking(Dispatchers.Main) {
        show(StaleReason.NoAnswer, ANOTHER_DAY, fontScale = 2f)
        waitUntil("Lumio belum merespons. Angka dari 19\u00A0Des pukul\u00A013.58.") { message() }

        // The text is there one frame before its layout.
        waitUntil(1) { textLayouts().size }
        val layout = textLayouts().single()

        assertFalse(layout.didOverflowHeight)
        assertTrue(layout.lineCount > 1)
        for (line in 0 until layout.lineCount) {
            assertTrue("line $line", layout.getLineRight(line) - layout.getLineLeft(line) <= layout.size.width + 1)
        }
    }

    /** As wide as on a phone of 360 dp. */
    private fun show(reason: StaleReason, readAt: Instant, fontScale: Float = 1f) = screen.show {
        CompositionLocalProvider(
            LocalLifecycleOwner provides owner,
            LocalDensity provides Density(LocalDensity.current.density, fontScale),
        ) {
            StaleBanner(reason, readAt, Modifier.width(328.dp))
        }
    }

    private fun today(): Instant = LocalDate.now(ZoneId.of(WIT)).atTime(13, 58).atZone(ZoneId.of(WIT)).toInstant()

    private fun message() = textNode()?.config?.get(SemanticsProperties.Text)?.single()?.text

    private fun textLayouts() = buildList<TextLayoutResult> {
        textNode()!!.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(this)
    }

    /** Null until the first frame. */
    private fun textNode() = screen.nodes().singleOrNull { SemanticsProperties.Text in it.config }

    /** Stands for the screen, so that a test can send it to the background and bring it back. */
    private class Owner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply {
            currentState = Lifecycle.State.RESUMED
        }
    }

    private companion object {
        const val WIT = "Asia/Jayapura"
        val ANOTHER_DAY: Instant = Instant.parse("2026-12-19T04:58:00Z")
    }
}
