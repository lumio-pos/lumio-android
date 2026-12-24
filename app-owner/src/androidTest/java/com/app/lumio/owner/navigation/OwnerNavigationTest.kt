package com.app.lumio.owner.navigation

import android.content.Intent
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.test.platform.app.InstrumentationRegistry
import com.app.lumio.owner.MainActivity
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.feature.signin.domain.SignInResult
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Plays the API itself, because a real sign-in needs an account there. */
class OwnerNavigationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val session = FakeSession()
    private val viewModels = PartViewModels()
    private lateinit var activity: MainActivity

    @Before
    fun open() {
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = instrumentation.startActivitySync(intent) as MainActivity
        instrumentation.runOnMainSync {
            // A view of its own. The content of the activity would stay for one more frame, and a test
            // that is faster than that would talk to the real API.
            val view = ComposeView(activity)
            view.setContent { OwnerNavigation(session, viewModels) }
            activity.setContentView(view)
        }
    }

    @After
    fun close() = instrumentation.runOnMainSync { activity.finish() }

    @Test
    fun nothingShowsUntilTheStoredSessionIsKnown() = runBlocking(Dispatchers.Main) {
        assertNull(shownPart())

        session.state.value = true

        waitUntil("signed-in") { shownPart() }
    }

    @Test
    fun aUserSignsInAndOutAgain() = runBlocking(Dispatchers.Main) {
        session.state.value = false
        waitUntil("signed-out") { shownPart() }
        type("Email", "siti@warungsiti.example")
        type("Kata sandi", "kopi-tubruk-pagi")

        tap("Masuk")
        waitUntil("signed-in") { shownPart() }

        tap("Keluar")
        waitUntil("signed-out") { shownPart() }
        assertEquals("", field("Email").text())
        assertEquals("", field("Kata sandi").text())
    }

    @Test
    fun aFailedSignInSaysWhatHappened() = runBlocking(Dispatchers.Main) {
        session.state.value = false
        waitUntil("signed-out") { shownPart() }
        type("Email", "siti@warungsiti.example")

        val messages = mapOf(
            SignInResult.Refused to "Email atau kata sandi salah. Coba lagi.",
            SignInResult.TooManyAttempts(7.minutes + 1.seconds) to
                "Terlalu banyak percobaan. Coba lagi dalam 8 menit.",
            SignInResult.NoConnection to "Sambungkan ke internet untuk masuk.",
            SignInResult.NoAnswer to "Lumio belum merespons. Coba lagi.",
        )
        for ((failure, message) in messages) {
            session.answer = failure
            type("Kata sandi", "kopi-tubruk-pagi")
            tap("Masuk")
            waitUntil(true) { message in texts() }
        }
    }

    @Test
    fun aFieldSaysWhatIsWrongUntilItIsRight() = runBlocking(Dispatchers.Main) {
        session.state.value = false
        waitUntil("signed-out") { shownPart() }

        tap("Masuk")

        waitUntil("Email belum benar. Cek lagi.") { field("Email").error() }
        assertEquals("Isi kata sandi dulu.", field("Kata sandi").error())
        waitUntil(true) { field("Email").isFocused() }

        type("Email", "siti@warungsiti.example")
        waitUntil(null) { field("Email").error() }
        assertEquals("Isi kata sandi dulu.", field("Kata sandi").error())

        tap("Masuk")
        waitUntil(true) { field("Kata sandi").isFocused() }
    }

    @Test
    fun aSessionThatTheApiEndsLeadsBackToSignIn() = runBlocking(Dispatchers.Main) {
        session.state.value = true
        waitUntil("signed-in") { shownPart() }

        session.endedByApi = true
        session.state.value = false

        waitUntil("signed-out") { shownPart() }
        assertTrue("Sesi berakhir. Silakan masuk lagi." in texts())
    }

    @Test
    fun onlyTheSignInScreenIsKeptOutOfScreenshots() = runBlocking(Dispatchers.Main) {
        for (signedIn in listOf(false, true, false)) {
            session.state.value = signedIn
            waitUntil(if (signedIn) "signed-in" else "signed-out") { shownPart() }
            // Navigation 3 disposes a screen a moment after the next one shows.
            waitUntil(!signedIn) { activity.window.attributes.flags and FLAG_SECURE != 0 }
        }
    }

    private suspend fun <T> waitUntil(expected: T, actual: () -> T) {
        withTimeoutOrNull(5.seconds) { while (actual() != expected) delay(20.milliseconds) }
        assertEquals(expected, actual())
    }

    private fun shownPart() = nodes().firstNotNullOfOrNull { it.config.getOrNull(SemanticsProperties.TestTag) }

    private fun texts() = nodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }

    private fun tap(label: String) = nodes()
        .single { label in it.label() && SemanticsActions.OnClick in it.config && !it.isField() }
        .config[SemanticsActions.OnClick].action!!.invoke()

    private fun type(label: String, text: String) =
        field(label).config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(text))

    private fun field(label: String) = nodes().single { it.isField() && label in it.label() }

    private fun SemanticsNode.isField() = SemanticsProperties.EditableText in config

    private fun SemanticsNode.label() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun SemanticsNode.text() = config[SemanticsProperties.EditableText].text

    private fun SemanticsNode.isFocused() = config.getOrNull(SemanticsProperties.Focused)

    private fun SemanticsNode.error() = config.getOrNull(SemanticsProperties.Error)

    /** The nodes as TalkBack gets them, so a button carries its label. */
    private fun nodes(): List<SemanticsNode> {
        val composeView = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup
        val root = composeView.getChildAt(0) as RootForTest
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    private class FakeSession : SessionRepository {
        val state = MutableStateFlow<Boolean?>(null)
        var answer: SignInResult = SignInResult.SignedIn

        override val signedIn = state.filterNotNull()
        override var endedByApi = false

        override suspend fun signIn(email: String, password: String): SignInResult {
            if (answer == SignInResult.SignedIn) state.value = true
            return answer
        }

        override suspend fun signOut() {
            state.value = false
        }
    }
}
