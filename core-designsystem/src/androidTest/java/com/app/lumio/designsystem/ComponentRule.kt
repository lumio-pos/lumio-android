package com.app.lumio.designsystem

import android.content.Intent
import android.os.SystemClock
import android.view.Choreographer
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalDensity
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
    private lateinit var activity: ComponentActivity

    override fun before() {
        val intent = Intent(instrumentation.targetContext, ComponentActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = instrumentation.startActivitySync(intent) as ComponentActivity
    }

    override fun after() = instrumentation.runOnMainSync { activity.finish() }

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
            val owner = (composeView() as RootForTest).semanticsOwner
            result = runCatching { block(owner.getAllSemanticsNodes(mergingEnabled = true)) }
        }
        return checkNotNull(result).getOrThrow()
    }

    /** Sends a real touch, because the click action of the semantics would skip the pressed state. */
    fun tap(find: (List<SemanticsNode>) -> SemanticsNode) {
        val target = nodes { find(it).boundsInRoot.center }
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            instrumentation.runOnMainSync {
                val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, target.x, target.y, 0)
                composeView().dispatchTouchEvent(event)
                event.recycle()
            }
        }
        instrumentation.waitForIdleSync()
    }

    /** Compose shows a changed state on the next frame, and an idle main thread does not wait for that one. */
    private fun waitForFrame() {
        val frame = CountDownLatch(1)
        instrumentation.waitForIdleSync()
        instrumentation.runOnMainSync { Choreographer.getInstance().postFrameCallback { frame.countDown() } }
        check(frame.await(10, TimeUnit.SECONDS)) { "No frame was drawn" }
        instrumentation.waitForIdleSync()
    }

    private fun composeView(): ViewGroup {
        val content = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup
        return content.getChildAt(0) as ViewGroup
    }
}

fun SemanticsNode.textLayout(): TextLayoutResult {
    val layouts = mutableListOf<TextLayoutResult>()
    config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
    return layouts.single()
}
