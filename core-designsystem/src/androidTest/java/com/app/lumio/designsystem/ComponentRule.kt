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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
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

    /** Runs [block] on the main thread with the nodes that TalkBack sees. */
    fun <T> nodes(block: (List<SemanticsNode>) -> T): T {
        var result: Result<T>? = null
        waitForFrame()
        instrumentation.runOnMainSync {
            result = runCatching { block(root().semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)) }
        }
        return checkNotNull(result).getOrThrow()
    }

    /** Sends a real touch, because the click action of the semantics would skip the pressed state. */
    fun tap(find: (List<SemanticsNode>) -> SemanticsNode) = tapAt(nodes { find(it).boundsInRoot.center })

    /** The [position] is in pixels, from the top left of the window that [nodes] reads. */
    fun tapAt(position: Offset) {
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            instrumentation.runOnMainSync {
                val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, position.x, position.y, 0)
                root().view.dispatchTouchEvent(event)
                event.recycle()
            }
        }
        instrumentation.waitForIdleSync()
    }

    fun back() {
        waitForFocus()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        instrumentation.waitForIdleSync()
    }

    /** The system sends a key to the window with the focus, and a new window gets it a moment after it is drawn. */
    private fun waitForFocus() {
        val deadline = SystemClock.uptimeMillis() + 10_000
        var focused = false
        while (!focused) {
            check(SystemClock.uptimeMillis() < deadline) { "The window did not get the focus" }
            waitForFrame()
            instrumentation.runOnMainSync { focused = root().view.hasWindowFocus() }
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
