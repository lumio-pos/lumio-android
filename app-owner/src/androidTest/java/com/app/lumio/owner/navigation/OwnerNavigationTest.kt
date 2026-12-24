package com.app.lumio.owner.navigation

import android.content.Intent
import android.os.ParcelFileDescriptor
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.app.lumio.owner.MainActivity
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.feature.signin.domain.SignInResult
import com.app.lumio.owner.shared.connection.Connection
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Plays the API itself, because a real sign-in needs an account there. */
class OwnerNavigationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val session = FakeSession()
    private val connection = FakeConnection()
    private val viewModels = PartViewModels()
    private lateinit var saved: SaveableStateRegistry
    private lateinit var activity: MainActivity

    @Before
    fun open() {
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = instrumentation.startActivitySync(intent) as MainActivity
        instrumentation.runOnMainSync { show(restored = null) }
    }

    /** With [restored] it shows what a recreated activity would. */
    private fun show(restored: Map<String, List<Any?>>?) {
        saved = SaveableStateRegistry(restored) { true }
        // A view of its own. The content of the activity would stay for one more frame, and a test
        // that is faster than that would talk to the real API.
        val view = ComposeView(activity)
        view.setContent {
            CompositionLocalProvider(LocalSaveableStateRegistry provides saved) {
                OwnerNavigation(session, connection, viewModels)
            }
        }
        activity.setContentView(view)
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
        openForm()
        fillForm()

        tap("Masuk")
        waitUntil("signed-in") { shownPart() }

        tap("Keluar")
        waitUntil("welcome") { shownScreen() }
        tap("Masuk dengan email")
        waitUntil("form") { shownScreen() }
        assertFormIsEmpty()
    }

    @Test
    fun aFailedSignInSaysWhatHappened() = runBlocking(Dispatchers.Main) {
        openForm()
        type("Email", "siti@warungsiti.example")

        val messages = mapOf(
            SignInResult.Refused to "Email atau kata sandi salah. Coba lagi.",
            SignInResult.TooManyAttempts(7.minutes + 1.seconds) to
                "Terlalu banyak percobaan. Coba lagi dalam 8 menit.",
            SignInResult.NoConnection to "Sambungkan ke internet untuk masuk.",
            SignInResult.NoAnswer to NO_ANSWER,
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
        openForm()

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
    fun aSessionThatTheApiEndsLeadsToTheFormWithWelcomeBehindIt() = runBlocking(Dispatchers.Main) {
        session.state.value = true
        waitUntil("signed-in") { shownPart() }

        session.endedByApi = true
        session.state.value = false

        waitUntil("form") { shownScreen() }
        assertTrue("Sesi berakhir. Silakan masuk lagi." in texts())

        goBack()
        waitUntil("welcome") { shownScreen() }
    }

    @Test
    fun onlyTheSignInScreenIsKeptOutOfScreenshots() = runBlocking(Dispatchers.Main) {
        session.state.value = false
        waitUntil("welcome") { shownScreen() }
        assertFalse(isSecure())

        tap("Masuk dengan email")
        waitUntil(true) { isSecure() }

        session.state.value = true
        waitUntil("signed-in") { shownPart() }
        // Navigation 3 disposes a screen a moment after the next one shows.
        waitUntil(false) { isSecure() }
    }

    @Test
    fun welcomeOpensTheFormAndBackReturnsToIt() = runBlocking(Dispatchers.Main) {
        openForm()

        goBack()
        waitUntil("welcome") { shownScreen() }

        tap("Masuk dengan email")
        waitUntil("form") { shownScreen() }
    }

    @Test
    fun theFormOpensEmptyAfterTheUserWentBack() = runBlocking(Dispatchers.Main) {
        openForm()
        fillForm()
        session.answer = SignInResult.NoAnswer
        tap("Masuk")
        waitUntil(true) { NO_ANSWER in texts() }

        goBack()
        waitUntil("welcome") { shownScreen() }
        tap("Masuk dengan email")
        waitUntil("form") { shownScreen() }

        assertFormIsEmpty()
        assertNull(field("Email").error())
        assertNull(field("Kata sandi").error())
        assertFalse(NO_ANSWER in texts())
    }

    @Test
    fun theFormOpensEmptyWhileTheOldOneStillFadesOut() = runBlocking(Dispatchers.Main) {
        openForm()
        fillForm()

        goBack()
        waitUntil(true) { nodes().any { it.opensForm() } }
        tap("Masuk dengan email")
        waitUntil("form") { shownScreen() }

        assertFormIsEmpty()
    }

    @Test
    fun theKeyboardStaysAwayAfterTheUserLeftAFocusedField() = runBlocking(Dispatchers.Main) {
        openForm()
        val email = field("Email").boundsInWindow.center
        shell("input tap ${email.x.toInt()} ${email.y.toInt()}")
        waitUntil(true) { isKeyboardVisible() }
        type("Email", "siti@warungsiti.example")
        // Not with a back, because the stylus toolbar of Gboard does not take it, and the form would close.
        WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            .hide(WindowInsetsCompat.Type.ime())
        waitUntil(false) { isKeyboardVisible() }
        assertEquals(true, field("Email").isFocused())

        goBack()
        waitUntil(true) { nodes().any { it.opensForm() } }

        var keyboardShowed = false
        var fieldHadFocus = false
        // Longer than the form needs to fade out and the keyboard to come up.
        withTimeoutOrNull(2.seconds) {
            while (true) {
                keyboardShowed = keyboardShowed || isKeyboardVisible() == true
                fieldHadFocus = fieldHadFocus || nodes().any { it.isField() && it.isFocused() == true }
                delay(20.milliseconds)
            }
        }
        assertEquals("keyboard, focus", false to false, keyboardShowed to fieldHadFocus)
        assertEquals("welcome", shownScreen())
    }

    @Test
    fun goingBackStopsASignInThatIsStillRunning() = runBlocking(Dispatchers.Main) {
        openForm()
        fillForm()
        val apiAnswers = CompletableDeferred<Unit>()
        session.apiAnswers = apiAnswers
        tap("Masuk")
        waitUntil(1) { session.running }

        goBack()
        waitUntil("welcome") { shownScreen() }
        waitUntil(0) { session.running }
        apiAnswers.complete(Unit)

        tap("Masuk dengan email")
        waitUntil("form") { shownScreen() }
        fillForm()
        tap("Masuk")
        waitUntil("signed-in") { shownPart() }
    }

    @Test
    fun aDoubleTapOpensTheFormOnce() = runBlocking(Dispatchers.Main) {
        session.state.value = false
        waitUntil("welcome") { shownScreen() }

        tap("Masuk dengan email")
        tap("Masuk dengan email")
        waitUntil("form") { shownScreen() }

        goBack()
        waitUntil("welcome") { shownScreen() }
    }

    @Test
    fun welcomeFollowsTheConnection() = runBlocking(Dispatchers.Main) {
        session.state.value = false
        waitUntil("welcome") { shownScreen() }
        assertEquals(true, canOpenForm())
        assertFalse(OFFLINE in texts())

        connection.state.value = false
        waitUntil(false) { canOpenForm() }
        assertTrue(OFFLINE in texts())

        connection.state.value = true
        waitUntil(true) { canOpenForm() }
        assertFalse(OFFLINE in texts())
    }

    @Test
    fun welcomeStartsOfflineBeforeTheFirstUpdateArrives() = runBlocking(Dispatchers.Main) {
        connection.state.value = false
        connection.updates = false

        session.state.value = false

        waitUntil("welcome") { shownScreen() }
        assertEquals(false, canOpenForm())
        assertTrue(OFFLINE in texts())
    }

    @Test
    fun aRestoredFormStillHasWelcomeBehindIt() = runBlocking(Dispatchers.Main) {
        openForm()
        type("Email", "siti@warungsiti.example")

        show(restored = saved.performSave())
        waitUntil("form") { shownScreen() }
        assertEquals("siti@warungsiti.example", field("Email").text())

        goBack()
        waitUntil("welcome") { shownScreen() }
    }

    private suspend fun openForm() {
        session.state.value = false
        waitUntil("welcome") { shownScreen() }
        tap("Masuk dengan email")
        waitUntil("form") { shownScreen() }
    }

    private fun fillForm() {
        type("Email", "siti@warungsiti.example")
        type("Kata sandi", "kopi-tubruk-pagi")
    }

    private fun assertFormIsEmpty() {
        assertEquals("", field("Email").text())
        assertEquals("", field("Kata sandi").text())
    }

    private fun goBack() = activity.onBackPressedDispatcher.onBackPressed()

    /** Not on the main thread, because `input` waits until the app has handled the event. */
    private suspend fun shell(command: String) = withContext(Dispatchers.IO) {
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .use { it.readBytes() }
    }

    private fun isKeyboardVisible() = ViewCompat.getRootWindowInsets(activity.window.decorView)
        ?.isVisible(WindowInsetsCompat.Type.ime())

    private fun isSecure() = activity.window.attributes.flags and FLAG_SECURE != 0

    private suspend fun <T> waitUntil(expected: T, actual: () -> T) {
        withTimeoutOrNull(5.seconds) { while (actual() != expected) delay(20.milliseconds) }
        assertEquals(expected, actual())
    }

    private fun shownPart() = nodes().firstNotNullOfOrNull { it.config.getOrNull(SemanticsProperties.TestTag) }

    /** Null while one screen makes way for the next, because both are there then. */
    private fun shownScreen(): String? {
        val welcome = nodes().any { it.opensForm() }
        val form = nodes().any { it.isField() }
        return if (welcome == form) null else if (welcome) "welcome" else "form"
    }

    private fun canOpenForm() = SemanticsProperties.Disabled !in nodes().single { it.opensForm() }.config

    private fun SemanticsNode.opensForm() = "Masuk dengan email" in label() && SemanticsActions.OnClick in config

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

    private class FakeConnection : Connection {
        val state = MutableStateFlow(true)
        var updates = true

        override val online get() = if (updates) state else emptyFlow()

        override fun isOnline() = state.value
    }

    private class FakeSession : SessionRepository {
        val state = MutableStateFlow<Boolean?>(null)
        var answer: SignInResult = SignInResult.SignedIn
        var apiAnswers = CompletableDeferred(Unit)
        var running = 0

        override val signedIn = state.filterNotNull()
        override var endedByApi = false

        override suspend fun signIn(email: String, password: String): SignInResult {
            running++
            try {
                apiAnswers.await()
            } finally {
                running--
            }
            if (answer == SignInResult.SignedIn) state.value = true
            return answer
        }

        override suspend fun signOut() {
            state.value = false
        }
    }

    private companion object {
        const val OFFLINE = "Sambungkan ke internet untuk masuk."
        const val NO_ANSWER = "Lumio belum merespons. Coba lagi."
    }
}
