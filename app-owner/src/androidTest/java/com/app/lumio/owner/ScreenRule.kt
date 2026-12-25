package com.app.lumio.owner

import android.content.Intent
import android.os.ParcelFileDescriptor
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.rules.ExternalResource

/** Shows one screen in the activity of the app, in place of its own content. Use it on the main thread. */
class ScreenRule : ExternalResource() {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    lateinit var activity: MainActivity
        private set

    private val intent
        get() = Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    override fun before() {
        activity = instrumentation.startActivitySync(intent) as MainActivity
    }

    override fun after() = instrumentation.runOnMainSync { activity.finish() }

    fun show(content: @Composable () -> Unit) =
        activity.setContentView(ComposeView(activity).apply { setContent(content) })

    fun bringToFront() = instrumentation.targetContext.startActivity(intent)

    /** What a rotation does. The new activity shows the content of the app until the next [show]. */
    suspend fun recreate() {
        val old = activity
        old.recreate()
        waitUntil(true) { resumed().any { it !== old } }
        activity = resumed().first { it !== old }
    }

    private fun resumed() = ActivityLifecycleMonitorRegistry.getInstance()
        .getActivitiesInStage(Stage.RESUMED).filterIsInstance<MainActivity>()

    /**
     * With [merged] they are the nodes as TalkBack gets them. None before the first layout, because the
     * texts are there one frame earlier, without a size or a place.
     */
    fun nodes(merged: Boolean = true): List<SemanticsNode> {
        val composeView = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup
        val root = composeView.getChildAt(0)
        if (root == null || root.height == 0) return emptyList()
        return (root as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = merged)
    }

    fun texts() = nodes().flatMap { it.texts() }

    /** Taps the only button with this text. */
    fun tap(label: String) = nodes()
        .single { label in it.texts() && SemanticsActions.OnClick in it.config }
        .config[SemanticsActions.OnClick].action!!.invoke()
}

internal fun SemanticsNode.texts() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

/** `hasVisualOverflow` is also true for a whole text whose width is not fixed. */
internal fun TextLayoutResult.isCut() = didOverflowHeight || (0 until lineCount).any {
    isLineEllipsized(it) || getLineRight(it) - getLineLeft(it) > size.width + 1
}

/** Fails with both values when [actual] does not become [expected] within 30 seconds. */
internal suspend fun <T> waitUntil(expected: T, actual: () -> T) {
    withTimeoutOrNull(30.seconds) { while (actual() != expected) delay(20.milliseconds) }
    assertEquals(expected, actual())
}

/** Returns what [command] prints, once it has ended. */
internal fun shell(command: String): String {
    val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
    return ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes().decodeToString() }
}
