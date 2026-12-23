package com.app.lumio.owner.navigation

import android.content.Intent
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.test.platform.app.InstrumentationRegistry
import com.app.lumio.owner.MainActivity
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Sets the session by hand, because a real sign-in needs an account on the API. */
class OwnerNavigationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var signedIn by mutableStateOf<Boolean?>(null)
    private lateinit var activity: MainActivity

    @Before
    fun open() {
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = instrumentation.startActivitySync(intent) as MainActivity
        instrumentation.runOnMainSync { activity.setContent { OwnerNavigation(signedIn) } }
    }

    @After
    fun close() = instrumentation.runOnMainSync { activity.finish() }

    @Test
    fun thePartFollowsTheSession() = runBlocking(Dispatchers.Main) {
        assertShows(null)
        for ((session, part) in listOf(false to "signed-out", true to "signed-in", false to "signed-out")) {
            signedIn = session
            assertShows(part)
        }
    }

    private suspend fun assertShows(part: String?) {
        withTimeoutOrNull(5.seconds) { while (shownPart() != part) delay(20.milliseconds) }
        assertEquals(part, shownPart())
    }

    private fun shownPart(): String? {
        val composeView = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup
        val root = composeView.getChildAt(0) as RootForTest
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = false)
            .firstNotNullOfOrNull { it.config.getOrNull(SemanticsProperties.TestTag) }
    }
}
