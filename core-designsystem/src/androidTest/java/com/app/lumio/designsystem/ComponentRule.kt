package com.app.lumio.designsystem

import android.content.Intent
import android.os.SystemClock
import android.view.Choreographer
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.rules.ExternalResource
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** An empty activity that shows one component, because this module has no screen of its own. */
class ComponentRule : ExternalResource() {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val roots = mutableListOf<ViewRootForTest>()
    private lateinit var activity: ComponentActivity

    override fun before() {
        ViewRootForTest.onViewCreatedCallback = { roots += it }
        val intent = Intent(instrumentation.targetContext, ComponentActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = instrumentation.startActivitySync(intent) as ComponentActivity
    }

    override fun after() {
        ViewRootForTest.onViewCreatedCallback = null
        instrumentation.runOnMainSync { activity.finish() }
        // The touch mode belongs to the device, so without this [focus] would change the next test.
        instrumentation.setInTouchMode(true)
    }

    /** [fontScale] does not reach a dialog or a menu, because their window reads the density from the context. */
    fun show(fontScale: Float = 1f, content: @Composable () -> Unit) {
        instrumentation.runOnMainSync {
            activity.setContent {
                val density = Density(LocalDensity.current.density, fontScale)
                CompositionLocalProvider(LocalDensity provides density, content = content)
            }
        }
        instrumentation.waitForIdleSync()
    }

    /**
     * Runs [block] on the main thread with the nodes that TalkBack sees. A merged node has the layout of its first
     * text only, so a test of the other texts reads the nodes that are not [merged].
     */
    fun <T> nodes(merged: Boolean = true, block: (List<SemanticsNode>) -> T): T {
        var result: Result<T>? = null
        waitForFrame()
        instrumentation.runOnMainSync {
            result = runCatching { block(root().semanticsOwner.getAllSemanticsNodes(mergingEnabled = merged)) }
        }
        return checkNotNull(result).getOrThrow()
    }

    /** Sends a real touch, because the click action of the semantics would skip the pressed state. */
    fun tap(find: (List<SemanticsNode>) -> SemanticsNode) = tapAt(nodes { find(it).boundsInRoot.center })

    /**
     * The [position] is in pixels, from the top left of the window that [nodes] reads. [down] is when the finger
     * touches the screen, as the system counts the time, and now when it is null.
     */
    fun tapAt(position: Offset, down: Long? = null) {
        // A dialog or a menu that was just opened gets its window on the next frame.
        waitForFrame()
        val downAt = down ?: SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            instrumentation.runOnMainSync {
                val at = if (action == MotionEvent.ACTION_DOWN) downAt else SystemClock.uptimeMillis()
                val event = MotionEvent.obtain(downAt, at, action, position.x, position.y, 0)
                root().view.dispatchTouchEvent(event)
                event.recycle()
            }
        }
        instrumentation.waitForIdleSync()
    }

    /** Turns the touch mode off, because a button refuses the focus in it. The window hears of that a moment later. */
    fun focus(find: (List<SemanticsNode>) -> SemanticsNode) {
        instrumentation.setInTouchMode(false)
        waitUntil("The window is still in touch mode") { nodes { !root().view.isInTouchMode } }
        nodes { find(it).config[SemanticsActions.RequestFocus].action?.invoke() }
        nodes {
            val config = find(it).config
            assertTrue("No focus on $config", config[SemanticsProperties.Focused])
        }
    }

    /** The system sends a key to the window with the focus, and a new window gets it a moment after it is drawn. */
    fun back() {
        waitUntil("The window did not get the focus") { nodes { root().view.hasWindowFocus() } }
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        instrumentation.waitForIdleSync()
    }

    /** For an animation or a change of the system. The [condition] reads [nodes], which waits for the next frame. */
    fun waitUntil(message: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (!condition()) {
            check(SystemClock.uptimeMillis() < deadline) { message }
        }
    }

    /** Compose shows a changed state on the next frame, and an idle main thread does not wait for that one. */
    private fun waitForFrame() {
        val frame = CountDownLatch(1)
        instrumentation.waitForIdleSync()
        instrumentation.runOnMainSync { Choreographer.getInstance().postFrameCallback { frame.countDown() } }
        check(frame.await(10, TimeUnit.SECONDS)) { "No frame was drawn" }
        instrumentation.waitForIdleSync()
    }

    /**
     * The newest window: a dialog or a menu while it is open, else the activity. The cursor handle of a text
     * field is a window as well, but never takes the focus.
     */
    private fun root() = roots.last { it.view.isAttachedToWindow && it.canTakeFocus() }

    private fun ViewRootForTest.canTakeFocus(): Boolean {
        val window = view.rootView.layoutParams as WindowManager.LayoutParams
        return window.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE == 0
    }
}

fun SemanticsNode.textLayout(): TextLayoutResult {
    val layouts = mutableListOf<TextLayoutResult>()
    config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
    return layouts.single()
}

/** hasVisualOverflow is true for every text narrower than the space it was offered, so it does not say this. */
fun TextLayoutResult.isCut(): Boolean {
    // A centered line does not start at 0, so its width counts and not its right edge. Its edges are
    // rounded outwards to whole pixels, which adds up to one.
    val widest = (0 until lineCount).maxOf { getLineRight(it) - getLineLeft(it) }
    return didOverflowHeight || widest > size.width + 1
}

/** The only text of the node. */
fun SemanticsNode.label(): String = config[SemanticsProperties.Text].single().text

fun SemanticsNode.heightInDp(): Float = inDp(size.height.toFloat())

fun SemanticsNode.inDp(pixels: Float): Float = pixels / layoutInfo.density.density

fun List<SemanticsNode>.tagged(tag: String): SemanticsNode =
    single { it.config.getOrNull(SemanticsProperties.TestTag) == tag }

fun List<SemanticsNode>.buttons(): List<SemanticsNode> =
    filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
