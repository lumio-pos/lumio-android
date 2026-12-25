package com.app.lumio.owner.navigation

import android.app.ActivityManager
import android.app.Instrumentation
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.activity.BackEventCompat
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.test.platform.app.InstrumentationRegistry
import com.app.lumio.designsystem.TopBar
import com.app.lumio.owner.MainActivity
import com.app.lumio.owner.feature.account.domain.Account
import com.app.lumio.owner.feature.account.domain.AccountRepository
import com.app.lumio.owner.feature.account.domain.AccountResult
import com.app.lumio.owner.feature.account.domain.Role
import com.app.lumio.owner.feature.alert.domain.NotificationAccess
import com.app.lumio.owner.feature.alert.domain.NotificationState
import com.app.lumio.owner.feature.dashboard.domain.BusinessRepository
import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.dashboard.domain.LiveStatus
import com.app.lumio.owner.feature.dashboard.domain.OutletSales
import com.app.lumio.owner.feature.dashboard.domain.Sales
import com.app.lumio.owner.feature.dashboard.domain.TodaySales
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import com.app.lumio.owner.feature.sale.domain.Receipt
import com.app.lumio.owner.feature.sale.domain.ReceiptDetail
import com.app.lumio.owner.feature.sale.domain.ReceiptLine
import com.app.lumio.owner.feature.sale.domain.ReceiptPage
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.feature.sale.domain.SaleRepository
import com.app.lumio.owner.feature.sale.domain.SaleResult
import com.app.lumio.owner.feature.sale.ui.Period
import com.app.lumio.owner.feature.sale.ui.ReceiptListViewModel
import com.app.lumio.owner.feature.sale.ui.SalesFilter
import com.app.lumio.owner.feature.signin.domain.AccessRefresh
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import com.app.lumio.owner.feature.signin.domain.Profile
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.feature.signin.domain.SignInResult
import com.app.lumio.owner.feature.signin.domain.SignOutResult
import com.app.lumio.owner.feature.stock.domain.LowStockCount
import com.app.lumio.owner.feature.stock.domain.OutletAlerts
import com.app.lumio.owner.feature.stock.domain.StockItem
import com.app.lumio.owner.feature.stock.domain.StockRepository
import com.app.lumio.owner.feature.stock.domain.StockResult
import com.app.lumio.owner.feature.stock.ui.StockViewModel
import com.app.lumio.owner.shared.connection.Connection
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import com.app.lumio.owner.shared.subscription.Subscription
import com.app.lumio.owner.shell
import com.app.lumio.owner.waitUntil
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import kotlinx.serialization.Serializable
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
    private val access = FakeAccess()
    private val connection = FakeConnection()
    private val stock = FakeStock()
    private val pages = TestPages()
    private val notifications = FakeNotifications()

    private val browser = FakeBrowser()
    private val receipts = FakeSales()
    private val outlets = SalesOutlets()
    private val accounts = FakeAccounts()
    private val accountOutlets = SalesOutlets()
    private val sales = SalesPages({ receipts }, { outlets }, { FakeDashboard(net = 0) }, connection)
    private val stockPages = StockPages({ stock }, { outlets }, connection)

    /** One for each sign-in. The n-th sold n thousand rupiah. */
    private var dashboards = 0

    /** None by default, so that the name of the business is the only heading on Beranda. */
    private var outletsToday = emptyList<OutletSales>()
    private val home = HomePages(
        { FakeDashboard(net = ++dashboards * 1_000L, outletsToday) },
        { FakeBusiness() },
        { FakeOutlets() },
        { access },
        { stock },
        connection,
        sales,
        stockPages,
    )
    private var viewModels = PartViewModels()
    private val motion = object : MotionDurationScale {
        override var scaleFactor = 1f
    }
    private var pagesBuilt = 0
    private lateinit var saved: SaveableStateRegistry
    private lateinit var activity: MainActivity

    /** The back of the system and the arrow in the form do the same. */
    private val waysBack = listOf<() -> Unit>({ goBack() }, { tap(BACK) })

    /** A dialog has a window of its own, which [nodes] does not read. */
    private val roots = mutableListOf<ViewRootForTest>()

    @Before
    fun open() {
        ViewRootForTest.onViewCreatedCallback = { roots += it }
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = instrumentation.startActivitySync(intent) as MainActivity
        instrumentation.addMonitor(browser)
        instrumentation.runOnMainSync { show(restored = null) }
    }

    /** With [restored] it shows what a recreated activity would. */
    private fun show(restored: Map<String, List<Any?>>?) {
        saved = SaveableStateRegistry(restored) { true }
        // A view of its own. The content of the activity would stay for one more frame, and a test
        // that is faster than that would talk to the real API.
        val view = ComposeView(activity)
        view.setParentCompositionContext(view.createLifecycleAwareWindowRecomposer(motion, activity.lifecycle))
        view.setContent {
            CompositionLocalProvider(LocalSaveableStateRegistry provides saved) {
                OwnerNavigation(
                    session = session,
                    access = access,
                    connection = connection,
                    viewModels = viewModels,
                    pages = {
                        pagesBuilt++
                        listOf(
                            home,
                            sales,
                            stockPages,
                            AccountPages(accounts, connection, session, access, accountOutlets, sales, notifications),
                            pages,
                        )
                    },
                )
            }
        }
        activity.setContentView(view)
    }

    @After
    fun close() {
        instrumentation.removeMonitor(browser)
        ViewRootForTest.onViewCreatedCallback = null
        instrumentation.runOnMainSync { activity.finish() }
    }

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

        waitUntil(listOf("Beranda", "Transaksi", "Stok", "Akun")) { tabLabels() }
        openTab("Akun")
        signOut()
        waitUntil("welcome") { shownScreen() }
        waitUntil(null) { dialog() }
        assertFalse("back leaves the app", activity.onBackPressedDispatcher.hasEnabledCallbacks())
        tap("Masuk dengan email")
        waitUntil("form") { shownScreen() }
        assertFormIsEmpty()
    }

    @Test
    fun aFailedSignInSaysWhatHappened() = runBlocking(Dispatchers.Main) {
        openForm()
        type("Email", "siti@warungsiti.example")

        val messages = mapOf(
            SignInResult.Refused to listOf("Email atau kata sandi salah. Coba lagi."),
            SignInResult.TooManyAttempts(7.minutes + 1.seconds) to
                listOf("Terlalu banyak percobaan", "Coba lagi dalam 8 menit."),
            SignInResult.NoConnection to listOf(OFFLINE),
            SignInResult.NoAnswer to listOf(NO_ANSWER),
        )
        for ((failure, message) in messages) {
            session.answer = failure
            type("Kata sandi", "kopi-tubruk-pagi")
            tap("Masuk")
            waitUntil(true) { texts().containsAll(message) }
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
        for (back in waysBack) {
            session.state.value = true
            waitUntil("signed-in") { shownPart() }

            session.endedByApi = true
            session.state.value = false

            waitUntil("form") { shownScreen() }
            assertTrue("Sesi berakhir. Silakan masuk lagi." in texts())

            back()
            waitUntil("welcome") { shownScreen() }
        }
    }

    @Test
    fun onlyTheSignInScreenIsKeptOutOfScreenshots() = runBlocking(Dispatchers.Main) {
        session.state.value = false
        waitUntil("welcome") { shownScreen() }
        assertFalse(isSecure())

        tap("Masuk dengan email")
        waitUntil(true) { isSecure() }
        waitUntil("form") { shownScreen() }
        tap(SHOW_PASSWORD)
        waitUntil(HIDE_PASSWORD) { eye() }
        assertTrue(isSecure())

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
        session.answer = SignInResult.NoAnswer
        for (back in waysBack) {
            fillForm()
            tap("Masuk")
            waitUntil(true) { NO_ANSWER in texts() }

            back()
            waitUntil("welcome") { shownScreen() }
            tap("Masuk dengan email")
            waitUntil("form") { shownScreen() }

            assertFormIsEmpty()
            assertNull(field("Email").error())
            assertNull(field("Kata sandi").error())
            assertFalse(NO_ANSWER in texts())
        }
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
        // Not on the main thread, because `input` waits until the app has handled the event.
        withContext(Dispatchers.IO) { shell("input tap ${email.x.toInt()} ${email.y.toInt()}") }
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
        for (back in waysBack) {
            openForm()
            fillForm()
            val apiAnswers = CompletableDeferred<Unit>()
            session.apiAnswers = apiAnswers
            tap("Masuk")
            waitUntil(1) { session.running }

            back()
            waitUntil("welcome") { shownScreen() }
            waitUntil(0) { session.running }
            apiAnswers.complete(Unit)

            tap("Masuk dengan email")
            waitUntil("form") { shownScreen() }
            fillForm()
            tap("Masuk")
            waitUntil("signed-in") { shownPart() }
        }
    }

    @Test
    fun aDoubleTapOnTheArrowOfTheFormLeadsToWelcome() = runBlocking(Dispatchers.Main) {
        openForm()

        repeat(2) { tap(BACK) }

        waitUntil("welcome") { shownScreen() }
        tap("Masuk dengan email")
        waitUntil("form") { shownScreen() }
    }

    @Test
    fun theEyeShowsAndHidesThePassword() = runBlocking(Dispatchers.Main) {
        openForm()
        fillForm()
        assertEquals(SHOW_PASSWORD, eye())

        tap(SHOW_PASSWORD)
        waitUntil(HIDE_PASSWORD) { eye() }

        tap(HIDE_PASSWORD)
        waitUntil(SHOW_PASSWORD) { eye() }
    }

    @Test
    fun thePasswordHidesAgainAfterTheBackground() = runBlocking(Dispatchers.Main) {
        openForm()
        fillForm()
        tap(SHOW_PASSWORD)
        waitUntil(HIDE_PASSWORD) { eye() }

        activity.moveTaskToBack(true)
        waitUntil(Lifecycle.State.CREATED) { activity.lifecycle.currentState }
        withContext(Dispatchers.IO) { shell("am start -n ${activity.componentName.flattenToString()}") }
        waitUntil(Lifecycle.State.RESUMED) { activity.lifecycle.currentState }

        waitUntil(SHOW_PASSWORD) { eye() }
        assertEquals("siti@warungsiti.example", field("Email").text())
    }

    @Test
    fun aForgottenPasswordOpensTheBackOfficeInTheBrowser() = runBlocking(Dispatchers.Main) {
        openForm()
        type("Email", "siti@warungsiti.example")

        tap(FORGOT_PASSWORD)

        val intent = browser.opened.single()
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://app.lumiopos.com/forgot-password", intent.dataString)
        assertNull(intent.extras)
    }

    @Test
    fun aPhoneWithoutABrowserSaysSoUntilTheLinkWorks() = runBlocking(Dispatchers.Main) {
        openForm()

        browser.installed = false
        tap(FORGOT_PASSWORD)
        waitUntil(true) { NO_BROWSER in texts() }

        browser.installed = true
        tap(FORGOT_PASSWORD)
        waitUntil(false) { NO_BROWSER in texts() }
        assertEquals(1, browser.opened.size)
    }

    @Test
    fun aPhoneWithoutABrowserSaysSoAfterASignInWithoutInternet() = runBlocking(Dispatchers.Main) {
        openForm()
        fillForm()
        session.answer = SignInResult.NoConnection
        tap("Masuk")
        waitUntil(true) { OFFLINE in texts() }

        browser.installed = false
        tap(FORGOT_PASSWORD)
        waitUntil(true to false) { (NO_BROWSER in texts()) to (OFFLINE in texts()) }

        connection.state.value = false
        waitUntil(false to true) { (NO_BROWSER in texts()) to (OFFLINE in texts()) }
        connection.state.value = true
        waitUntil(false to false) { (NO_BROWSER in texts()) to (OFFLINE in texts()) }
    }

    @Test
    fun theFormFollowsTheConnection() = runBlocking(Dispatchers.Main) {
        openForm()
        assertEquals(listOf(true, true), listOf(isEnabled("Masuk"), isEnabled(FORGOT_PASSWORD)))
        assertFalse(OFFLINE in texts())

        connection.state.value = false
        waitUntil(listOf(false, false)) { listOf(isEnabled("Masuk"), isEnabled(FORGOT_PASSWORD)) }
        assertEquals(1, texts().count { it == OFFLINE })
        assertTrue(isEnabled(BACK))

        connection.state.value = true
        waitUntil(listOf(true, true)) { listOf(isEnabled("Masuk"), isEnabled(FORGOT_PASSWORD)) }
        assertFalse(OFFLINE in texts())

        fillForm()
        val apiAnswers = CompletableDeferred<Unit>()
        session.apiAnswers = apiAnswers
        session.answer = SignInResult.NoConnection
        tap("Masuk")
        waitUntil(1) { session.running }
        connection.state.value = false
        waitUntil(true) { OFFLINE in texts() }
        apiAnswers.complete(Unit)
        waitUntil(true) { isEnabled(SHOW_PASSWORD) }
        assertEquals(1, texts().count { it == OFFLINE })

        connection.state.value = true
        waitUntil(false) { OFFLINE in texts() }
    }

    @Test
    fun theKeyboardSendsNothingWithoutAConnection() = runBlocking(Dispatchers.Main) {
        openForm()
        fillForm()
        session.apiAnswers = CompletableDeferred()
        connection.state.value = false
        waitUntil(false) { isEnabled("Masuk") }

        pressDone()
        // Lets a sign-in start, which would then wait for its answer.
        yield()
        assertEquals(0, session.running)

        connection.state.value = true
        waitUntil(true) { isEnabled("Masuk") }
        pressDone()
        waitUntil(1) { session.running }
    }

    @Test
    fun onlyTheWayBackWorksDuringASignIn() = runBlocking(Dispatchers.Main) {
        openForm()
        fillForm()
        val apiAnswers = CompletableDeferred<Unit>()
        session.apiAnswers = apiAnswers
        session.answer = SignInResult.NoAnswer

        tap("Masuk")
        waitUntil(false) { isEnabled(FORGOT_PASSWORD) }
        assertFalse(isEnabled(SHOW_PASSWORD))
        assertTrue(isEnabled(BACK))

        apiAnswers.complete(Unit)
        waitUntil(true) { isEnabled(FORGOT_PASSWORD) }
        assertTrue(isEnabled(SHOW_PASSWORD))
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

    @Test
    fun eachTabShowsItsOwnPage() = runBlocking(Dispatchers.Main) {
        signIn()
        waitUntil(HOME) { title() }

        for (tab in listOf("Transaksi", "Stok", "Akun", "Beranda")) {
            openTab(tab)
            assertEquals(listOf(tab), selectedTabs())
        }
    }

    @Test
    fun backGoesThroughThePagesOfTheTabThenToBerandaThenOut() = runBlocking(Dispatchers.Main) {
        signIn()
        assertFalse(activity.onBackPressedDispatcher.hasEnabledCallbacks())
        openTab("Transaksi")
        openPageInStock()

        goBack()
        waitUntil("Stok") { title() }

        goBack()
        waitUntil(HOME) { title() }
        assertEquals(listOf("Beranda"), selectedTabs())
        assertFalse(activity.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun aTabKeepsItsPageWhileAnotherOneShows() = runBlocking(Dispatchers.Main) {
        signIn()
        openPageInStock()

        openTab("Beranda")
        tap("Stok")

        waitUntil(FIRST) { title() }
    }

    @Test
    fun aDoubleTapOnTheBackOfTheTopBarClosesOnePage() = runBlocking(Dispatchers.Main) {
        signIn()
        openPageInStock()
        pages.tabs.open(SecondPage, from = FirstPage)
        waitUntil(SECOND) { title() }

        repeat(2) { tap(BACK) }
        waitUntil(FIRST) { title() }

        repeat(2) { tap(BACK) }
        waitUntil("Stok") { title() }
        assertEquals(listOf("Stok"), selectedTabs())
    }

    @Test
    fun aRoleSeesOnlyTheTabsItMayRead() = runBlocking(Dispatchers.Main) {
        access.stored = setOf("sales.view")
        signIn(tabs = listOf("Beranda", "Transaksi", "Akun"))

        access.permissions.value = emptySet()
        waitUntil(listOf("Beranda", "Akun")) { tabLabels() }
    }

    @Test
    fun berandaShowsWithoutABarWhileNobodyKnowsThePermissions() = runBlocking(Dispatchers.Main) {
        access.stored = null
        access.phoneReads = CompletableDeferred()
        signIn(tabs = emptyList())
        assertNull(title())

        access.phoneReads.complete(Unit)
        waitUntil(HOME) { title() }
        assertEquals(emptyList<String>(), tabLabels())

        access.permissions.value = setOf("stock.view")
        waitUntil(listOf("Beranda", "Stok", "Akun")) { tabLabels() }
        waitUntil(HOME) { title() }
    }

    @Test
    fun aTabThatLosesItsPermissionMakesWayForBerandaAndComesBackWithItsPage() = runBlocking(Dispatchers.Main) {
        signIn()
        openPageInStock()

        access.permissions.value = setOf("sales.view")
        waitUntil(HOME) { title() }
        assertEquals(listOf("Beranda", "Transaksi", "Akun"), tabLabels())
        assertEquals(listOf("Beranda"), selectedTabs())
        assertFalse(activity.onBackPressedDispatcher.hasEnabledCallbacks())

        access.permissions.value = BOTH
        waitUntil(FIRST) { title() }
    }

    @Test
    fun thePermissionsAreReadAgainWhenTheConnectionReturns() = runBlocking(Dispatchers.Main) {
        connection.state.value = false
        access.answer = AccessRefresh.NoConnection
        signIn()
        waitUntil(1) { access.refreshes.size }
        delay(FIRST_PAUSE_OVER)
        assertEquals("asked again while offline", 1, access.refreshes.size)

        access.answer = AccessRefresh.Done
        connection.state.value = true
        waitUntil(2) { access.refreshes.size }
        delay(FIRST_PAUSE_OVER)
        assertEquals("asked again after an answer", 2, access.refreshes.size)
    }

    @Test
    fun aFailedReadIsTriedAgainAfterGrowingPauses() = runBlocking(Dispatchers.Main) {
        access.answer = AccessRefresh.Failed()
        signIn()

        waitUntil(true) { access.refreshes.size >= 3 }
        val (first, second, third) = access.refreshes
        assertTrue("${second - first}", second - first >= 2.seconds)
        assertTrue("${third - second}", third - second >= 4.seconds)

        // The next pause lasts 8 seconds or more, but a new connection starts over.
        val before = access.refreshes.size
        connection.state.value = false
        waitUntil(before + 1) { access.refreshes.size }
        connection.state.value = true
        waitUntil(true) { access.refreshes.size >= before + 3 }
        val pause = access.refreshes[before + 2] - access.refreshes[before + 1]
        assertTrue("$pause", pause < 8.seconds)
    }

    @Test
    fun aRefusedReadIsTriedAgainWhenTheApiAllowsIt() = runBlocking(Dispatchers.Main) {
        access.answer = AccessRefresh.Failed(retryAfter = 5.seconds)
        signIn()

        waitUntil(true) { access.refreshes.size >= 2 }

        val (first, second) = access.refreshes
        assertTrue("${second - first}", second - first >= 5.seconds)
    }

    @Test
    fun thePermissionsAreReadAgainWhenTheAppComesToTheFront() = runBlocking(Dispatchers.Main) {
        signIn()
        waitUntil(1) { access.refreshes.size }

        activity.moveTaskToBack(true)
        waitUntil(Lifecycle.State.CREATED) { activity.lifecycle.currentState }
        assertEquals(1, access.refreshes.size)
        activity.getSystemService(ActivityManager::class.java).appTasks
            .single { it.taskInfo?.taskId == activity.taskId }.moveToFront()

        waitUntil(2) { access.refreshes.size }
    }

    @Test
    fun aTapOnKeluarWhileAkunFadesOutOpensNoDialog() = runBlocking(Dispatchers.Main) {
        signIn()
        openTab("Akun")

        tap("Beranda")
        waitUntil(listOf("Beranda")) { selectedTabs() }
        var taps = 0
        withTimeoutOrNull(5.seconds) {
            while (nodes().any { "Keluar" in it.label() }) {
                tap("Keluar")
                taps++
                delay(20.milliseconds)
                assertNull(dialog())
            }
        }

        assertTrue("Akun was gone before the first tap", taps > 0)
        waitUntil(HOME) { title() }
        assertNull(dialog())
    }

    @Test
    fun cancelAndBackCloseTheQuestionAndSendNothing() = runBlocking(Dispatchers.Main) {
        signIn()
        openTab("Akun")

        for (close in listOf<suspend () -> Unit>({ tapInDialog("Batal") }, { goBackInDialog() })) {
            askToSignOut()
            close()
            waitUntil(null) { dialog() }
            assertEquals("Akun", title())
        }

        assertEquals("signed-in", shownPart())
        assertEquals(0, session.signOuts)
    }

    @Test
    fun aSignOutThatFailsSaysWhyAndCanBeTriedAgain() = runBlocking(Dispatchers.Main) {
        signIn()
        openTab("Akun")

        connection.state.value = false
        session.signOutAnswer = CompletableDeferred(SignOutResult.NoConnection)
        signOut()
        waitUntil(true) { SIGN_OUT_OFFLINE in dialogTexts() }
        assertEquals("signed-in", shownPart())

        connection.state.value = true
        session.signOutAnswer = CompletableDeferred(SignOutResult.NoAnswer)
        tapInDialog("Coba lagi")
        waitUntil(true) { NO_ANSWER in dialogTexts() }
        assertEquals("signed-in", shownPart())

        session.signOutAnswer = CompletableDeferred(SignOutResult.SignedOut)
        tapInDialog("Coba lagi")
        waitUntil("welcome") { shownScreen() }
        waitUntil(null) { dialog() }
        assertEquals(3, session.signOuts)
    }

    @Test
    fun aRunningSignOutIsSentOnceAndCannotBeLeft() = runBlocking(Dispatchers.Main) {
        session.signOutAnswer = CompletableDeferred()
        signIn()
        openTab("Akun")
        askToSignOut()

        val confirm = inDialog("Keluar").config[SemanticsActions.OnClick].action!!
        repeat(2) { confirm() }
        waitUntil(true) { isOffInDialog("Batal") }
        goBackInDialog()
        // Longer than a dialog needs to close.
        delay(500.milliseconds)

        assertTrue(SIGN_OUT in dialogTexts())
        assertEquals("Akun", title())
        assertEquals(1, session.signOuts)

        session.signOutAnswer.complete(SignOutResult.SignedOut)
        waitUntil("welcome") { shownScreen() }
        waitUntil(null) { dialog() }
    }

    @Test
    fun aRecreatedActivityStillShowsTheRunningSignOut() = runBlocking(Dispatchers.Main) {
        session.signOutAnswer = CompletableDeferred()
        signIn()
        openTab("Akun")
        signOut()
        waitUntil(true) { isOffInDialog("Batal") }
        val before = dialog()

        show(restored = saved.performSave())

        waitUntil(true) { dialog() != before && SIGN_OUT in dialogTexts() }
        assertTrue(isOffInDialog("Batal"))
        session.signOutAnswer.complete(SignOutResult.SignedOut)
        waitUntil("welcome") { shownScreen() }
        assertEquals(1, session.signOuts)
    }

    @Test
    fun theLicencesLeadBackToTheAppAndThenToAkun() = runBlocking(Dispatchers.Main) {
        signIn()
        openTab("Akun")

        for (back in waysBack) {
            repeat(2) { tap(ABOUT) }
            waitUntil(ABOUT) { title() }
            repeat(2) { tap(LICENSES) }
            waitUntil(LICENSES) { title() }
            waitUntil(true) { texts().any { "Plus Jakarta Sans" in it } }
            assertEquals(listOf("Akun"), selectedTabs())

            back()
            waitUntil(ABOUT) { title() }
            back()
            waitUntil("Akun") { title() }
        }
    }

    @Test
    fun aNewProcessShowsTheLicencesWithTheAppBelow() = runBlocking(Dispatchers.Main) {
        openAbout()
        tap(LICENSES)
        waitUntil(LICENSES) { title() }

        viewModels = PartViewModels()
        show(restored = saved.performSave())

        waitUntil(LICENSES) { title() }
        waitUntil(true) { texts().any { "Plus Jakarta Sans" in it } }
        goBack()
        waitUntil(ABOUT) { title() }
    }

    @Test
    fun theNotificationsOpenOnceAndLeadBackToAkun() = runBlocking(Dispatchers.Main) {
        signIn()
        openTab("Akun")

        for (back in waysBack) {
            repeat(2) { tap(NOTIFICATIONS) }
            waitUntil(NOTIFICATIONS) { title() }
            assertEquals(listOf("Akun"), selectedTabs())

            back()
            waitUntil("Akun") { title() }
        }
    }

    @Test
    fun aNewProcessShowsTheNotificationsWithAkunBelow() = runBlocking(Dispatchers.Main) {
        openNotifications()

        viewModels = PartViewModels()
        show(restored = saved.performSave())

        waitUntil(NOTIFICATIONS) { title() }
        waitUntil(true) { NOTIFICATIONS_ON in texts() }
        goBack()
        waitUntil("Akun") { title() }
    }

    @Test
    fun thePageAndTheRowFollowTheSettingsOnTheWayBack() = runBlocking(Dispatchers.Main) {
        openNotifications()
        waitUntil(true) { NOTIFICATIONS_ON in texts() }

        activity.moveTaskToBack(true)
        waitUntil(Lifecycle.State.CREATED) { activity.lifecycle.currentState }
        notifications.answer = NotificationState.Blocked
        activity.getSystemService(ActivityManager::class.java).appTasks
            .single { it.taskInfo?.taskId == activity.taskId }.moveToFront()

        waitUntil(true) { NOTIFICATIONS_OFF in texts() }
        goBack()
        waitUntil("Akun") { title() }
        waitUntil(true) { NOTIFICATIONS_OFF in texts() }
    }

    @Test
    fun theButtonOpensTheNotificationSettingsOfTheApp() = runBlocking(Dispatchers.Main) {
        openNotifications()
        waitUntil(true) { OPEN_SETTINGS in texts() }

        tap(OPEN_SETTINGS)

        val intent = browser.opened.single()
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, intent.action)
        assertEquals(activity.packageName, intent.getStringExtra(Settings.EXTRA_APP_PACKAGE))
    }

    @Test
    fun aPhoneWithoutThatSettingsPageSaysWhereToGo() = runBlocking(Dispatchers.Main) {
        notifications.answer = NotificationState.Blocked
        browser.installed = false
        openNotifications()
        waitUntil(true) { OPEN_SETTINGS in texts() }

        tap(OPEN_SETTINGS)

        waitUntil(true) { NO_SETTINGS in texts() }
    }

    @Test
    fun theAppShowsItsOwnVersion() = runBlocking(Dispatchers.Main) {
        val app = activity.packageManager.getPackageInfo(activity.packageName, 0)
        openAbout()

        waitUntil(true) { "Versi ${app.versionName} (${app.longVersionCode})" in texts() }
    }

    @Test
    fun theTermsOpenInTheBrowserOrThePageSaysWhere() = runBlocking(Dispatchers.Main) {
        openAbout()

        tap(TERMS)
        assertEquals("https://lumiopos.com/syarat-layanan", browser.opened.single().dataString)

        browser.installed = false
        tap(TERMS)
        waitUntil(true) { NO_BROWSER_FOR_TERMS in texts() }
    }

    @Test
    fun theNextUserStartsOnBerandaWithNoPageOfTheLastOne() = runBlocking(Dispatchers.Main) {
        val waysOut = listOf<suspend () -> Unit>(
            { signOut() },
            {
                session.endedByApi = true
                session.state.value = false
            },
        )
        for ((index, leave) in waysOut.withIndex()) {
            signIn()
            openTab("Transaksi")
            pages.tabs.open(FirstPage, from = SalesRoot)
            waitUntil(FIRST) { title() }
            openPageInStock()
            openTab("Akun")
            assertNull("the dialog of the last user", dialog())

            val built = pagesBuilt
            val viewModel = pages.viewModel
            leave()
            waitUntil("signed-out") { shownPart() }
            waitUntil(index + 1) { access.clears }
            assertTrue("the view model outlives its user", viewModel.cleared)

            signIn()
            waitUntil(HOME) { title() }
            assertEquals(built + 1, pagesBuilt)
            for (tab in listOf("Transaksi", "Stok", "Beranda")) openTab(tab)
        }
    }

    @Test
    fun theNextUserDoesNotSeeTheFiguresOfTheLastOne() = runBlocking(Dispatchers.Main) {
        signIn()
        waitUntil(true) { "Rp\u00A01.000" in texts() }
        openTab("Akun")
        signOut()
        waitUntil("signed-out") { shownPart() }
        assertEquals(1, dashboards)

        signIn()

        waitUntil(true) { "Rp\u00A02.000" in texts() }
        assertFalse("Rp\u00A01.000" in texts())
        assertEquals(2, dashboards)
    }

    @Test
    fun aRecreatedActivityShowsTheSamePage() = runBlocking(Dispatchers.Main) {
        signIn()
        openPageInStock()

        show(restored = saved.performSave())

        waitUntil(FIRST) { title() }
        assertEquals(listOf("Stok"), selectedTabs())
        goBack()
        waitUntil("Stok") { title() }
    }

    @Test
    fun aNewProcessShowsTheSamePageOnceThePermissionsAreRead() = runBlocking(Dispatchers.Main) {
        signIn()
        openPageInStock()

        access.permissions.value = null
        access.phoneReads = CompletableDeferred()
        viewModels = PartViewModels()
        show(restored = saved.performSave())
        waitUntil("signed-in") { shownPart() }
        assertEquals(emptyList<String>(), tabLabels() + headings())
        access.phoneReads.complete(Unit)

        val seen = mutableSetOf<String>()
        waitUntil(FIRST) { title().also { seen += headings() } }
        assertEquals("no other page flashes", setOf(FIRST), seen)
        assertEquals(listOf("Stok"), selectedTabs())
    }

    @Test
    fun theStockIsReadAtEachReturnToTheTabAndWhenTheConnectionReturns() = runBlocking(Dispatchers.Main) {
        stock.answer.complete(StockResult.Success(emptyList()))
        signIn()
        assertEquals(0, stock.reads)

        tap("Stok")
        waitUntil(1) { stock.reads }
        tap("Beranda")
        waitUntil(HOME) { title() }
        tap("Stok")
        waitUntil(2) { stock.reads }

        connection.state.value = false
        waitUntil(true) { texts().any { it.startsWith("Offline. Angka dari ") } }
        assertEquals(2, stock.reads)

        connection.state.value = true
        waitUntil(3) { stock.reads }
        waitUntil(false) { texts().any { it.startsWith("Offline. Angka dari ") } }
    }

    @Test
    fun aRowOpensItsReceiptAndBackReturnsToTheList() = runBlocking(Dispatchers.Main) {
        showReceipts()

        tapRow(1)
        waitUntil(listOf("Struk A01-1")) { pageTitles() }
        waitUntil(true) { showsItemsOf(1) }
        assertEquals(listOf("Transaksi"), selectedTabs())

        tap(BACK)
        waitUntil(listOf("Transaksi")) { pageTitles() }
        assertTrue(rows(1).isNotEmpty())
        assertEquals(listOf("s1"), receipts.opened)
    }

    @Test
    fun anotherReceiptNeverShowsTheItemsOfTheLastOne() = runBlocking(Dispatchers.Main) {
        showReceipts()
        tapRow(1)
        waitUntil(true) { showsItemsOf(1) }
        goBack()
        waitUntil(listOf("Transaksi")) { pageTitles() }

        val apiAnswers = CompletableDeferred<Unit>()
        receipts.apiAnswers = apiAnswers
        tapRow(2)
        waitUntil(listOf("Struk A01-2")) {
            assertFalse(showsItemsOf(1))
            pageTitles()
        }

        apiAnswers.complete(Unit)
        waitUntil(true) { showsItemsOf(2) }
        assertFalse(showsItemsOf(1))
    }

    @Test
    fun aDoubleTapOrATapOnTwoRowsOpensOneReceipt() = runBlocking(Dispatchers.Main) {
        showReceipts()

        tapRow(1)
        tapRow(1)
        tapRow(2)
        waitUntil(listOf("Struk A01-1")) { pageTitles() }

        goBack()
        waitUntil(listOf("Transaksi")) { pageTitles() }
        assertEquals(listOf("s1"), receipts.opened)
    }

    @Test
    fun aReceiptStaysOfflineAndIsReadAgainWhenTheConnectionReturns() = runBlocking(Dispatchers.Main) {
        showReceipts()
        tapRow(1)
        waitUntil(true) { showsItemsOf(1) }

        receipts.failure = SaleResult.NoConnection
        connection.state.value = false
        waitUntil(true) { showsOffline() }
        assertTrue(showsItemsOf(1))

        receipts.failure = null
        connection.state.value = true
        waitUntil(false) { showsOffline() }
        assertTrue(showsItemsOf(1))
        assertEquals(List(3) { "s1" }, receipts.opened)
    }

    @Test
    fun aNewProcessReadsTheOpenReceiptAgain() = runBlocking(Dispatchers.Main) {
        showReceipts()
        tapRow(1)
        waitUntil(true) { showsItemsOf(1) }

        viewModels = PartViewModels()
        show(restored = saved.performSave())

        waitUntil(listOf("Struk A01-1")) { pageTitles() }
        waitUntil(true) { showsItemsOf(1) }
        assertEquals(listOf("s1", "s1"), receipts.opened)
        goBack()
        waitUntil(listOf("Transaksi")) { pageTitles() }
    }

    @Test
    fun anOutletLeadsToItsReceiptsOfTodayAndBackThroughItsPageToBeranda() = runBlocking(Dispatchers.Main) {
        showOutletsOnHome()

        tap("Denpasar")
        waitUntil("Denpasar") { title() }
        assertTrue("Rp\u00A0865.000" in texts())
        assertFalse("Rp\u00A01.120.000" in texts())
        assertEquals(listOf("Beranda"), selectedTabs())

        // A double tap must not start the list twice.
        repeat(2) { tap(RECEIPTS_OF_TODAY) }
        waitUntil(false to true) { ("Denpasar" in headings()) to rows(1).isNotEmpty() }
        assertEquals(listOf("Transaksi"), pageTitles())
        assertEquals(listOf("Transaksi"), selectedTabs())
        assertEquals(SalesFilter("denpasar", Period.Today, status = null), receiptList().state.value.filter)
        assertEquals(1, receiptList().state.value.listId)
        assertEquals(setOf("denpasar" to null), receipts.listed.toSet())

        goBack()
        waitUntil("Denpasar") { title() }
        assertEquals(listOf("Beranda"), selectedTabs())
        goBack()
        waitUntil(listOf(HOME, "Per outlet")) { headings() }
    }

    @Test
    fun aDoubleTapOrATapOnTwoOutletsOpensOnePageAndTheNextOneShowsItsOwnFigures() = runBlocking(Dispatchers.Main) {
        showOutletsOnHome()

        tap("Denpasar")
        tap("Denpasar")
        tap("Bintaro")
        waitUntil("Denpasar") { title() }
        repeat(2) { tap(BACK) }
        waitUntil(listOf(HOME, "Per outlet")) { headings() }

        tap("Bintaro")
        waitUntil("Bintaro") { title() }
        assertTrue("Rp\u00A01.120.000" in texts())
        assertFalse("Rp\u00A0865.000" in texts())
    }

    @Test
    fun aTouchRightAfterBackOpensTheNextOutlet() = runBlocking(Dispatchers.Main) {
        showOutletsOnHome()

        for (pause in listOf(0, 200, 400)) {
            tap("Denpasar")
            waitUntil("Denpasar") { title() }
            withSlowFade {
                goBack()
                waitUntil(true) { HOME in headings() }
                delay(pause.milliseconds)
                assertTrue("The page was gone before the touch", BACK in labels())
                touch(centerOf("Bintaro"))
            }

            waitUntil("Bintaro") { title() }
            goBack()
            waitUntil(listOf(HOME, "Per outlet")) { headings() }
        }
    }

    @Test
    fun aDoubleTouchOnTheArrowClosesOnePage() = runBlocking(Dispatchers.Main) {
        openOutlet("Denpasar")

        val arrow = centerOf(BACK)
        val firstAt = SystemClock.uptimeMillis()
        withSlowFade {
            touch(arrow, firstAt)
            waitUntil(true) { "Outlet" in headings() }
            assertTrue("The page was gone before the second touch", "Denpasar" in headings())
            // The arrow of the page below lies at the same place.
            touch(arrow, firstAt + 150)
        }
        waitUntil("Outlet") { title() }

        touch(arrow)
        waitUntil("Akun") { title() }
    }

    @Test
    fun aPageTakesTouchesAfterACancelledBackGestureAndTheOneBelowAfterAFinishedOne() =
        runBlocking(Dispatchers.Main) {
            showOutletsOnHome()
            tap("Denpasar")
            waitUntil("Denpasar") { title() }
            val dispatcher = activity.onBackPressedDispatcher

            withSlowFade {
                swipeBack()
                dispatcher.dispatchOnBackCancelled()
                delay(50.milliseconds)
                assertTrue("The gesture was over before the touch", HOME in headings())
                touch(centerOf(RECEIPTS_OF_TODAY))
            }
            waitUntil(listOf("Transaksi")) { selectedTabs() }

            goBack()
            waitUntil("Denpasar") { title() }
            withSlowFade {
                swipeBack()
                dispatcher.onBackPressed()
                delay(50.milliseconds)
                assertTrue("The page was gone before the touch", BACK in labels())
                touch(centerOf("Bintaro"))
            }
            waitUntil("Bintaro") { title() }
        }

    @Test
    fun theReceiptsOfAnOutletReplaceWhatTransaksiShowed() = runBlocking(Dispatchers.Main) {
        showOutletsOnHome()
        tap("Transaksi")
        waitUntil(true) { rows(1).isNotEmpty() }
        receiptList().show(SalesFilter("bintaro", Period.Yesterday, ReceiptStatus.Paid))
        waitUntil("bintaro" to ReceiptStatus.Paid) { receipts.listed.last() }
        waitUntil(true) { rows(1).isNotEmpty() }
        pages.tabs.open(FirstPage, from = SalesRoot)
        waitUntil(FIRST) { title() }
        tap("Beranda")
        waitUntil(listOf(HOME, "Per outlet")) { headings() }

        tap("Denpasar")
        waitUntil("Denpasar") { title() }
        tap(RECEIPTS_OF_TODAY)

        waitUntil(false to listOf("Transaksi")) { ("Denpasar" in headings()) to pageTitles() }
        assertFalse(FIRST in headings())
        assertEquals(SalesFilter("denpasar", Period.Today, status = null), receiptList().state.value.filter)
        waitUntil("denpasar" to null) { receipts.listed.last() }
        waitUntil(true) { rows(1).isNotEmpty() }
    }

    @Test
    fun onlyARoleThatMaySeeReceiptsGetsTheWayToThem() = runBlocking(Dispatchers.Main) {
        showOutletsOnHome()
        tap("Denpasar")
        waitUntil("Denpasar") { title() }
        assertTrue(RECEIPTS_OF_TODAY in texts())

        access.permissions.value = setOf("stock.view")
        waitUntil(false) { RECEIPTS_OF_TODAY in texts() }
        assertTrue("Rp\u00A0865.000" in texts())

        access.permissions.value = BOTH
        waitUntil(true) { RECEIPTS_OF_TODAY in texts() }
    }

    @Test
    fun aNewProcessShowsTheSameOutlet() = runBlocking(Dispatchers.Main) {
        showOutletsOnHome()
        tap("Denpasar")
        waitUntil("Denpasar") { title() }

        viewModels = PartViewModels()
        show(restored = saved.performSave())

        waitUntil("Denpasar") { title() }
        waitUntil(true) { "Rp\u00A0865.000" in texts() }
        goBack()
        waitUntil(listOf(HOME, "Per outlet")) { headings() }
    }

    @Test
    fun theBannerAboutTheSubscriptionStaysOnBeranda() = runBlocking(Dispatchers.Main) {
        access.subscription.value = Subscription.Grace(stopsOn = LocalDate.of(2027, 1, 3))
        showOutletsOnHome()
        waitUntil(true) { GRACE in texts() }

        tap("Denpasar")
        waitUntil("Denpasar") { title() }
        assertFalse(GRACE in texts())

        goBack()
        waitUntil(true) { GRACE in texts() }
    }

    @Test
    fun anOutletOnAkunLeadsToItsSalesAndBackReturnsStepByStep() = runBlocking(Dispatchers.Main) {
        showOutletsOnAkun()
        waitUntil(true) { "2 aktif · 1 diarsipkan" in texts() }

        repeat(2) { tap("Outlet") }
        waitUntil("Outlet") { title() }
        repeat(2) { tap("Denpasar") }
        tap("Bintaro")
        waitUntil("Denpasar") { title() }
        repeat(2) { tap(SALES_OF_OUTLET) }
        waitUntil(true) { showsSalesOfDenpasar() }
        assertEquals(listOf("Akun"), selectedTabs())

        goBack()
        waitUntil(true) { showsFactsOfDenpasar() }
        repeat(2) { tap(BACK) }
        waitUntil("Outlet") { title() }
        repeat(2) { tap(BACK) }
        waitUntil("Akun") { title() }
    }

    @Test
    fun anotherOutletShowsItsOwnFacts() = runBlocking(Dispatchers.Main) {
        openOutlet("Denpasar")
        waitUntil(true) { showsFactsOfDenpasar() }
        goBack()
        waitUntil("Outlet") { title() }

        tap("Bintaro")

        waitUntil("Bintaro") { title() }
        assertTrue("WIB (UTC+7)" in texts())
        assertFalse("WITA (UTC+8)" in texts())
    }

    @Test
    fun theSalesOfOneOutletCanBeOpenOnBerandaAndOnAkun() = runBlocking(Dispatchers.Main) {
        accountOutlets.answer = ALL_OUTLETS
        access.stored = WITH_OUTLETS
        showOutletsOnHome()
        tap("Denpasar")
        waitUntil(true) { showsSalesOfDenpasar() }

        openTab("Akun")
        tap("Outlet")
        waitUntil("Outlet") { title() }
        tap("Denpasar")
        waitUntil(true) { showsFactsOfDenpasar() }
        tap(SALES_OF_OUTLET)
        waitUntil(true) { showsSalesOfDenpasar() }
        assertEquals(listOf("Akun"), selectedTabs())

        goBack()
        waitUntil(true) { showsFactsOfDenpasar() }
        tap("Beranda")
        waitUntil(true) { showsSalesOfDenpasar() }
        assertEquals(listOf("Beranda"), selectedTabs())
        goBack()
        waitUntil(listOf(HOME, "Per outlet")) { headings() }
    }

    @Test
    fun anArchivedOutletLeadsToAllItsReceiptsAndBackToBeranda() = runBlocking(Dispatchers.Main) {
        openOutlet("Depok")

        repeat(2) { tap(SALES_OF_OUTLET) }

        waitUntil(listOf("Transaksi")) { pageTitles() }
        waitUntil(true) { rows(1).isNotEmpty() }
        assertEquals(listOf("Transaksi"), selectedTabs())
        assertEquals(SalesFilter("depok", Period.All, status = null), receiptList().state.value.filter)
        assertEquals(1, receiptList().state.value.listId)
        assertEquals(setOf("depok" to null), receipts.listed.toSet())

        goBack()
        waitUntil(listOf("Beranda")) { selectedTabs() }
        waitUntil(true) { HOME in headings() }
    }

    @Test
    fun aRoleWithoutThePermissionSeesAndReadsNoOutlets() = runBlocking(Dispatchers.Main) {
        accountOutlets.answer = ALL_OUTLETS
        signIn()
        openTab("Akun")
        waitUntil(true) { ABOUT in texts() }
        assertFalse("Outlet" in texts())
        assertEquals(0, accountOutlets.reads)

        access.permissions.value = WITH_OUTLETS
        waitUntil(true) { "Outlet" in texts() }
        tap("Outlet")
        waitUntil("Outlet") { title() }
        tap("Denpasar")
        waitUntil(true) { showsFactsOfDenpasar() }

        access.permissions.value = BOTH
        waitUntil(true) { "Peranmu tidak bisa melihat outlet." in texts() }
        assertFalse(showsFactsOfDenpasar())
    }

    @Test
    fun theOutletsAreReadOnEachPageAndWhenTheConnectionReturns() = runBlocking(Dispatchers.Main) {
        showOutletsOnAkun()
        waitUntil(1) { accountOutlets.reads }
        tap("Outlet")
        waitUntil(2) { accountOutlets.reads }
        tap("Denpasar")
        waitUntil(3) { accountOutlets.reads }
        waitUntil(true) { showsFactsOfDenpasar() }

        connection.state.value = false
        waitUntil(true) { texts().any { it.startsWith("Offline. Data dari ") } }
        assertTrue(showsFactsOfDenpasar())
        assertEquals(3, accountOutlets.reads)

        connection.state.value = true
        waitUntil(4) { accountOutlets.reads }
        waitUntil(false) { texts().any { it.startsWith("Offline. Data dari ") } }
        goBack()
        waitUntil(5) { accountOutlets.reads }
    }

    @Test
    fun aDoubleTapOnTheRetryOfTheOutletsReadsThemOnce() = runBlocking(Dispatchers.Main) {
        accountOutlets.answer = OutletsResult.Failed()
        access.stored = WITH_OUTLETS
        signIn()
        openTab("Akun")
        waitUntil(1) { accountOutlets.reads }
        tap("Outlet")
        waitUntil(2) { accountOutlets.reads }
        waitUntil(true) { "Gagal memuat" in texts() }

        accountOutlets.answer = ALL_OUTLETS
        repeat(2) { tap("Coba lagi") }

        waitUntil(true) { "Denpasar" in texts() }
        assertEquals(3, accountOutlets.reads)
    }

    @Test
    fun theRetryOnAkunBringsTheCountOfTheOutletsBackToo() = runBlocking(Dispatchers.Main) {
        accounts.fails = true
        accountOutlets.answer = OutletsResult.Failed()
        access.stored = WITH_OUTLETS
        signIn()
        tap("Akun")
        waitUntil(1) { accountOutlets.reads }
        waitUntil(true) { "Gagal memuat" in texts() }

        accounts.fails = false
        accountOutlets.answer = ALL_OUTLETS
        tap("Coba lagi")

        waitUntil(true) { "Warung Siti" in texts() && "2 aktif · 1 diarsipkan" in texts() }
        assertEquals(2, accountOutlets.reads)
    }

    @Test
    fun aNewProcessShowsTheSameOutletOfAkun() = runBlocking(Dispatchers.Main) {
        openOutlet("Denpasar")

        viewModels = PartViewModels()
        show(restored = saved.performSave())

        waitUntil(true) { showsFactsOfDenpasar() }
        assertEquals(listOf("Akun"), selectedTabs())
        goBack()
        waitUntil("Outlet") { title() }
    }

    /** Akun with the active outlets Bintaro and Denpasar and the archived Depok. */
    private suspend fun showOutletsOnAkun() {
        accountOutlets.answer = ALL_OUTLETS
        outlets.answer = ALL_OUTLETS
        access.stored = WITH_OUTLETS
        outletsToday = listOf(SALES_OF_DENPASAR)
        signIn()
        openTab("Akun")
    }

    private suspend fun openOutlet(name: String) {
        showOutletsOnAkun()
        tap("Outlet")
        waitUntil("Outlet") { title() }
        tap(name)
        waitUntil(name) { title() }
    }

    /** False while the page fades in, because the one below has the same title. */
    private fun showsSalesOfDenpasar() =
        title() == "Denpasar" && "Rp\u00A0865.000" in texts() && SALES_OF_OUTLET !in texts()

    private fun showsFactsOfDenpasar() = title() == "Denpasar" && "WITA (UTC+8)" in texts()

    @Test
    fun theLowStockOpensStokWithAllOutletsAndBackLeadsToBeranda() = runBlocking(Dispatchers.Main) {
        stock.count = StockResult.Success(LowStockCount(items = 6, outlets = 2))
        outlets.answer = OutletsResult.Loaded(listOf(BINTARO, DENPASAR))
        signIn()
        openTab("Stok")
        waitUntil(2) { stockList().state.value.outlets.size }
        stockList().chooseOutlet("bintaro", online = true)
        assertEquals("bintaro", stockList().state.value.picked?.id)
        openTab("Beranda")
        waitUntil(true) { SIX_LOW in texts() }

        repeat(2) { tap("Stok menipis") }

        waitUntil("Stok") { title() }
        assertEquals(listOf("Stok"), selectedTabs())
        assertNull(stockList().state.value.picked)

        goBack()
        waitUntil(HOME) { title() }
        assertEquals(listOf("Beranda"), selectedTabs())
    }

    @Test
    fun aPermissionThatArrivesLateBringsTheLowStockToTheOpenBeranda() = runBlocking(Dispatchers.Main) {
        stock.count = StockResult.Success(LowStockCount(items = 6, outlets = 2))
        access.stored = null
        signIn(tabs = emptyList())
        waitUntil(HOME) { title() }

        access.permissions.value = setOf("sales.view")
        waitUntil(listOf("Beranda", "Transaksi", "Akun")) { tabLabels() }
        assertEquals(0, stock.counts)
        assertFalse(LOW_STOCK in headings())

        access.permissions.value = BOTH
        waitUntil(true) { SIX_LOW in texts() }
        assertEquals(1, stock.counts)

        access.permissions.value = setOf("sales.view")
        waitUntil(false) { LOW_STOCK in headings() }
        assertEquals(1, stock.counts)
    }

    @Test
    fun theLowStockIsCountedAtEachReturnToBerandaAndWhenTheConnectionReturns() = runBlocking(Dispatchers.Main) {
        stock.count = StockResult.Success(LowStockCount(items = 5, outlets = 2))
        signIn()
        waitUntil(true) { "5 barang di 2 outlet" in texts() }
        assertEquals(1, stock.counts)

        openTab("Akun")
        stock.count = StockResult.Success(LowStockCount(items = 6, outlets = 2))
        openTab("Beranda")
        waitUntil(true) { SIX_LOW in texts() }
        assertEquals(2, stock.counts)

        connection.state.value = false
        // Longer than the screen needs to follow the connection.
        delay(500.milliseconds)
        assertTrue(SIX_LOW in texts())
        assertEquals("asked while offline", 2, stock.counts)

        stock.count = StockResult.Success(LowStockCount(items = 7, outlets = 2))
        connection.state.value = true
        waitUntil(true) { "7 barang di 2 outlet" in texts() }
        assertEquals(3, stock.counts)
    }

    @Test
    fun aFailedCountIsTriedAgainOnlyWhileBerandaShows() = runBlocking(Dispatchers.Main) {
        stock.count = StockResult.Failure.NoAnswer()
        signIn()
        waitUntil(2) { stock.counts }

        openTab("Akun")
        // Longer than the second pause, which lasts 4 seconds.
        delay(4500.milliseconds)
        assertEquals("asked behind another tab", 2, stock.counts)

        stock.count = StockResult.Success(LowStockCount(items = 6, outlets = 2))
        openTab("Beranda")
        waitUntil(true) { SIX_LOW in texts() }
    }

    /** Beranda and Transaksi with the outlets Bintaro and Denpasar. */
    private suspend fun showOutletsOnHome() {
        outletsToday = listOf(
            OutletSales("bintaro", "Bintaro", TODAY, Sales(count = 44, netAmount = 1_120_000, refundAmount = 28_000)),
            SALES_OF_DENPASAR,
        )
        outlets.answer = OutletsResult.Loaded(listOf(BINTARO, DENPASAR))
        signIn()
        waitUntil(listOf(HOME, "Per outlet")) { headings() }
        // The page has the same headings while it loads.
        waitUntil(true) { "Denpasar" in texts() }
    }

    /** The one that Transaksi uses. */
    private fun receiptList(): ReceiptListViewModel =
        viewModels.get(signedIn = true) { error("Transaksi was never open") }

    /** The one that Stok uses. */
    private fun stockList(): StockViewModel = viewModels.get(signedIn = true) { error("Stok was never open") }

    private suspend fun showReceipts() {
        outlets.answer = OutletsResult.Loaded(listOf(BINTARO))
        signIn()
        tap("Transaksi")
        waitUntil(listOf(1, 1)) { listOf(rows(1).size, rows(2).size) }
    }

    /** The rows of the list. A receipt has the same words, but nothing to tap there. */
    private fun rows(number: Int) = nodes().filter { node ->
        SemanticsActions.OnClick in node.config && node.label().any { it.endsWith("Pesanan A-$number") }
    }

    private fun tapRow(number: Int) {
        rows(number).single().config[SemanticsActions.OnClick].action!!.invoke()
    }

    /** Two while one page makes way for the next. */
    private fun pageTitles() = headings().filter { it == "Transaksi" || it.startsWith("Struk ") }

    private fun showsItemsOf(number: Int) = texts().any { it.endsWith("Kopi $number") }

    private fun showsOffline() = texts().any { it.startsWith("Offline.") }

    private suspend fun signIn(tabs: List<String> = listOf("Beranda", "Transaksi", "Stok", "Akun")) {
        session.state.value = true
        waitUntil("signed-in") { shownPart() }
        waitUntil(tabs) { tabLabels() }
    }

    /** From the page of Akun. */
    private suspend fun signOut() {
        askToSignOut()
        tapInDialog("Keluar")
    }

    private suspend fun askToSignOut() {
        tap("Keluar")
        waitUntil(true) { SIGN_OUT in dialogTexts() }
    }

    private suspend fun openTab(name: String) {
        tap(name)
        waitUntil(if (name == "Beranda") HOME else name) { title() }
    }

    private suspend fun openPageInStock() {
        openTab("Stok")
        pages.tabs.open(FirstPage, from = StockRoot)
        waitUntil(FIRST) { title() }
    }

    private suspend fun openAbout() {
        signIn()
        openTab("Akun")
        tap(ABOUT)
        waitUntil(ABOUT) { title() }
    }

    private suspend fun openNotifications() {
        signIn()
        openTab("Akun")
        tap(NOTIFICATIONS)
        waitUntil(NOTIFICATIONS) { title() }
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

    /** A real key, because the dispatcher of the activity does not reach a dialog. */
    private suspend fun goBackInDialog() {
        waitUntil(true) { dialog()?.view?.hasWindowFocus() }
        // Not on the main thread, because `input` waits until the app has handled the event.
        withContext(Dispatchers.IO) { shell("input keyevent BACK") }
    }

    private fun isKeyboardVisible() = ViewCompat.getRootWindowInsets(activity.window.decorView)
        ?.isVisible(WindowInsetsCompat.Type.ime())

    private fun isSecure() = activity.window.attributes.flags and FLAG_SECURE != 0

    private fun shownPart() = nodes().firstNotNullOfOrNull { it.config.getOrNull(SemanticsProperties.TestTag) }

    /** Null while one screen makes way for the next, because both are there then. */
    private fun shownScreen(): String? {
        val welcome = nodes().any { it.opensForm() }
        val form = nodes().any { it.isField() }
        return if (welcome == form) null else if (welcome) "welcome" else "form"
    }

    private fun canOpenForm() = isEnabled("Masuk dengan email")

    private fun SemanticsNode.opensForm() = "Masuk dengan email" in label() && SemanticsActions.OnClick in config

    /** Null while one page makes way for the next, because both are there then. */
    private fun title() = headings().singleOrNull { it !in SECTIONS }

    /** Without the count that a head can hold too. */
    private fun headings() =
        nodes().filter { SemanticsProperties.Heading in it.config }.mapNotNull { it.label().firstOrNull() }

    private fun tabLabels() = tabNodes().flatMap { it.label() }

    private fun selectedTabs() =
        tabNodes().filter { it.config[SemanticsProperties.Selected] }.flatMap { it.label() }

    /** Not the filters of a page, which can be selected too. */
    private fun tabNodes() =
        nodes().filter { SemanticsProperties.Selected in it.config && it.label().any(TABS::contains) }

    private fun texts() = nodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }

    private fun labels() = nodes().flatMap { it.label() }

    private fun tap(label: String) = button(label).config[SemanticsActions.OnClick].action!!.invoke()

    private fun centerOf(label: String) = button(label).boundsInRoot.center

    /**
     * A real touch. It lands on what lies on top, and [tap] does not. The times in its events do not depend
     * on how fast the emulator is.
     */
    private suspend fun touch(at: Offset, downAt: Long = SystemClock.uptimeMillis()) {
        val view = composeView().getChildAt(0)
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val time = if (action == MotionEvent.ACTION_DOWN) downAt else downAt + 30
            val event = MotionEvent.obtain(downAt, time, action, at.x, at.y, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            view.dispatchTouchEvent(event)
            event.recycle()
            if (action == MotionEvent.ACTION_DOWN) delay(30.milliseconds)
        }
    }

    /** Gives a slow emulator the time to touch the screen while a page still fades out. */
    private inline fun withSlowFade(block: () -> Unit) {
        motion.scaleFactor = 5f
        block()
        motion.scaleFactor = 1f
    }

    /** Halfway through the back gesture, with both pages on the screen. */
    private suspend fun swipeBack() {
        val dispatcher = activity.onBackPressedDispatcher
        dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT))
        dispatcher.dispatchOnBackProgressed(BackEventCompat(0f, 0f, 0.5f, BackEventCompat.EDGE_LEFT))
        waitUntil(true) { HOME in headings() }
    }

    private fun isEnabled(label: String) = SemanticsProperties.Disabled !in button(label).config

    private fun button(label: String) =
        nodes().single { label in it.label() && SemanticsActions.OnClick in it.config && !it.isField() }

    /** What a tap on the eye does, in the words of TalkBack. */
    private fun eye() = nodes().flatMap { it.label() }.single { it == SHOW_PASSWORD || it == HIDE_PASSWORD }

    private fun pressDone() = field("Kata sandi").config[SemanticsActions.OnImeAction].action!!.invoke()

    private fun type(label: String, text: String) =
        field(label).config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(text))

    private fun field(label: String) = nodes().single { it.isField() && label in it.label() }

    private fun SemanticsNode.isField() = SemanticsProperties.EditableText in config

    /** The text of a node, or the description of an icon. */
    private fun SemanticsNode.label() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    private fun SemanticsNode.text() = config[SemanticsProperties.EditableText].text

    private fun SemanticsNode.isFocused() = config.getOrNull(SemanticsProperties.Focused)

    private fun SemanticsNode.error() = config.getOrNull(SemanticsProperties.Error)

    /** Null while no dialog shows. */
    private fun dialog() = roots.lastOrNull {
        it.view.isAttachedToWindow && it.view.height > 0 && it.view.rootView !== activity.window.decorView
    }

    private fun dialogNodes() =
        dialog()?.semanticsOwner?.getAllSemanticsNodes(mergingEnabled = true).orEmpty()

    private fun dialogTexts() = dialogNodes().flatMap { it.label() }

    private fun inDialog(button: String) =
        dialogNodes().single { button in it.label() && SemanticsActions.OnClick in it.config }

    private fun isOffInDialog(button: String) = SemanticsProperties.Disabled in inDialog(button).config

    private fun tapInDialog(button: String) = inDialog(button).config[SemanticsActions.OnClick].action!!.invoke()

    /** The nodes as TalkBack gets them, so a button carries its label. */
    private fun nodes(): List<SemanticsNode> {
        val root = composeView().getChildAt(0) as RootForTest
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    private fun composeView() =
        activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup

    private class FakeConnection : Connection {
        val state = MutableStateFlow(true)
        var updates = true

        override val online get() = if (updates) state else emptyFlow()

        override fun isOnline() = state.value
    }

    private class FakeStock : StockRepository {
        /** Open by default, because the page has more headings than its title once it is loaded. */
        val answer = CompletableDeferred<StockResult<List<OutletAlerts>>>()
        var reads = 0

        override suspend fun lowStock(): StockResult<List<OutletAlerts>> {
            reads++
            return answer.await()
        }

        /** Nothing is low by default, so that Beranda has no section for it. */
        var count: StockResult<LowStockCount> = StockResult.Success(LowStockCount(items = 0, outlets = 0))
        var counts = 0

        override suspend fun lowStockCount(): StockResult<LowStockCount> {
            counts++
            return count
        }

        override suspend fun stock(outletId: String): StockResult<List<StockItem>> = StockResult.Success(emptyList())
    }

    private class FakeAccess : AccessRepository {
        /** What [load] finds on the phone, once [phoneReads] is complete. */
        var stored: Set<String>? = BOTH
        var phoneReads = CompletableDeferred(Unit)
        var answer: AccessRefresh = AccessRefresh.Done
        val refreshes = mutableListOf<TimeSource.Monotonic.ValueTimeMark>()
        var clears = 0

        override val permissions = MutableStateFlow<Set<String>?>(null)
        override val profile = MutableStateFlow<Profile?>(null)
        override val subscription = MutableStateFlow<Subscription?>(null)

        override suspend fun load() {
            phoneReads.await()
            stored?.let { permissions.value = it }
        }

        override suspend fun refresh(): AccessRefresh {
            refreshes += TimeSource.Monotonic.markNow()
            return answer
        }

        override suspend fun clear() {
            clears++
            permissions.value = null
        }
    }

    private class FakeNotifications : NotificationAccess {
        var answer = NotificationState.On

        override suspend fun state(rationale: Boolean) = answer
    }

    private class FakeAccounts : AccountRepository {
        var fails = false

        override suspend fun load() = if (fails) AccountResult.Failed() else AccountResult.Loaded(
            Account(
                businessName = "Warung Siti",
                email = "siti@warungsiti.example",
                role = Role.Owner,
                outletCount = 1,
                subscription = null,
                managesBilling = true,
            ),
        )
    }

    private class FakeSession : SessionRepository {
        val state = MutableStateFlow<Boolean?>(null)
        var answer: SignInResult = SignInResult.SignedIn
        var apiAnswers = CompletableDeferred(Unit)
        var running = 0
        var signOutAnswer = CompletableDeferred(SignOutResult.SignedOut)
        var signOuts = 0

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

        override suspend fun signOut(): SignOutResult {
            signOuts++
            val answer = signOutAnswer.await()
            if (answer == SignOutResult.SignedOut) state.value = false
            return answer
        }
    }

    private class FakeDashboard(net: Long, outlets: List<OutletSales> = emptyList()) : DashboardRepository {
        private val sales = Sales(count = 1, netAmount = net, refundAmount = 0)

        override val today =
            MutableStateFlow(TodayState(TodaySales(outlets, sales, Instant.EPOCH), LiveStatus.Live))
    }

    private class FakeBusiness : BusinessRepository {
        override suspend fun name() = HOME
    }

    private class FakeOutlets : OutletRepository {
        override suspend fun outlets() = OutletsResult.Loaded(emptyList())
    }

    /** Takes every address and settings page that the app opens, so that no test leaves the app. */
    private class FakeBrowser : Instrumentation.ActivityMonitor() {
        var installed = true
        val opened = mutableListOf<Intent>()

        override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
            if (intent.action !in setOf(Intent.ACTION_VIEW, Settings.ACTION_APP_NOTIFICATION_SETTINGS)) return null
            if (!installed) throw ActivityNotFoundException()
            opened += intent
            return Instrumentation.ActivityResult(0, null)
        }
    }

    /** Loads for ever without an [answer], so that the title is the only heading of its page. */
    private class SalesOutlets : OutletRepository {
        var answer: OutletsResult? = null
        var reads = 0

        override suspend fun outlets(): OutletsResult {
            reads++
            return answer ?: awaitCancellation()
        }
    }

    /** Two receipts, `s1` and `s2`. The item of each one names it. */
    private class FakeSales : SaleRepository {
        val opened = mutableListOf<String>()

        /** The outlet and the status of each list. */
        val listed = mutableListOf<Pair<String, ReceiptStatus?>>()
        var failure: SaleResult<Nothing>? = null
        var apiAnswers = CompletableDeferred(Unit)

        override suspend fun receipts(
            outletId: String,
            days: ClosedRange<LocalDate>?,
            status: ReceiptStatus?,
            cursor: String?,
        ): SaleResult<ReceiptPage> {
            listed += outletId to status
            return SaleResult.Success(ReceiptPage(listOf(row(2), row(1)), nextCursor = null))
        }

        override suspend fun receipt(saleId: String): SaleResult<ReceiptDetail?> {
            opened += saleId
            apiAnswers.await()
            return failure ?: SaleResult.Success(detail(saleId.removePrefix("s").toInt()))
        }

        private fun row(number: Int) = Receipt(
            id = "s$number",
            receiptNumber = "A01-$number",
            businessDate = LocalDate.of(2026, 12, 20),
            soldAt = SOLD_AT,
            orderNumber = "A-$number",
            totalAmount = 18_000,
            payments = emptyList(),
            status = ReceiptStatus.Paid,
            flagged = false,
        )

        private fun detail(number: Int) = ReceiptDetail(
            receiptNumber = "A01-$number",
            orderNumber = "A-$number",
            soldAt = SOLD_AT,
            totalAmount = 18_000,
            discountAmount = 0,
            taxAmount = 0,
            taxIncluded = true,
            status = ReceiptStatus.Paid,
            flags = emptyList(),
            lines = listOf(ReceiptLine(1, "Kopi $number", 18_000, emptyList(), emptyList(), refundedQuantity = 0)),
            orderDiscounts = emptyList(),
            payments = emptyList(),
            refunds = emptyList(),
        )
    }

    /** Two pages that stand in for those of later features. */
    private class TestPages : TabPages {
        lateinit var tabs: OwnerTabs
        lateinit var viewModel: PageViewModel

        override fun EntryProviderScope<NavKey>.add(tabs: OwnerTabs, viewModels: PartViewModels) {
            this@TestPages.tabs = tabs
            entry<FirstPage> {
                viewModel = viewModels.get(signedIn = true) { PageViewModel() }
                TopBar(FIRST, onBack = { tabs.close(it) })
            }
            entry<SecondPage> { TopBar(SECOND, onBack = { tabs.close(it) }) }
        }
    }

    private class PageViewModel : ViewModel() {
        var cleared = false

        override fun onCleared() {
            cleared = true
        }
    }

    @Serializable
    private data object FirstPage : NavKey

    @Serializable
    private data object SecondPage : NavKey

    private companion object {
        val BOTH = setOf("sales.view", "stock.view")
        val WITH_OUTLETS = BOTH + "outlets.view"
        /** Headings inside a page, which are not its title. */
        val SECTIONS = setOf("Pengaturan", "Komponen", "Teks lisensi", "Aktif", "Diarsipkan", LOW_STOCK, "Yang dikirim")
        val TABS = setOf("Beranda", "Transaksi", "Stok", "Akun")

        /** Longer than the first pause before a failed read is tried again. */
        val FIRST_PAUSE_OVER = 2500.milliseconds
        const val HOME = "Kedai Kopi Senja"
        val SOLD_AT: Instant = Instant.parse("2026-12-20T07:28:10Z")
        val BINTARO = Outlet(
            id = "bintaro",
            name = "Bintaro",
            address = null,
            phone = null,
            zone = ZoneId.of("Asia/Jakarta"),
            cutoff = LocalTime.of(4, 0),
            scheduleFrom = null,
            isActive = true,
        )
        val DENPASAR = BINTARO.copy(id = "denpasar", name = "Denpasar", zone = ZoneId.of("Asia/Makassar"))
        val DEPOK = BINTARO.copy(id = "depok", name = "Depok", isActive = false)
        const val SALES_OF_OUTLET = "Lihat penjualan outlet"
        val TODAY: LocalDate = LocalDate.of(2026, 12, 20)
        val SALES_OF_DENPASAR =
            OutletSales("denpasar", "Denpasar", TODAY, Sales(count = 31, netAmount = 865_000, refundAmount = 0))
        val ALL_OUTLETS = OutletsResult.Loaded(listOf(BINTARO, DENPASAR, DEPOK))
        const val RECEIPTS_OF_TODAY = "Lihat transaksi hari ini"
        const val LOW_STOCK = "Perlu dicek"
        const val SIX_LOW = "6 barang di 2 outlet"
        const val FIRST = "Halaman pertama"
        const val SECOND = "Halaman kedua"
        const val GRACE = "Langganan belum dibayar"
        const val OFFLINE = "Sambungkan ke internet untuk masuk."
        const val NO_ANSWER = "Lumio belum merespons. Coba lagi."
        const val NO_BROWSER = "Browser tidak ditemukan. Buka app.lumiopos.com lewat perangkat lain."
        const val FORGOT_PASSWORD = "Lupa kata sandi?"
        const val SHOW_PASSWORD = "Tampilkan kata sandi"
        const val HIDE_PASSWORD = "Sembunyikan kata sandi"
        const val NOTIFICATIONS = "Notifikasi"
        const val NOTIFICATIONS_ON = "Aktif di HP ini"
        const val NOTIFICATIONS_OFF = "Mati di HP ini"
        const val OPEN_SETTINGS = "Buka pengaturan Android"
        const val NO_SETTINGS =
            "Pengaturan tidak bisa dibuka dari sini. Buka Pengaturan Android, lalu pilih Lumio."
        const val ABOUT = "Tentang aplikasi"
        const val LICENSES = "Lisensi pihak ketiga"
        const val TERMS = "Syarat layanan"
        const val NO_BROWSER_FOR_TERMS =
            "Browser tidak ditemukan. Buka lumiopos.com/syarat-layanan lewat perangkat lain."
        const val BACK = "Kembali"
        const val SIGN_OUT = "Keluar dari Lumio Owner?"
        const val SIGN_OUT_OFFLINE =
            "Kamu sedang offline. Sambungkan ke internet, supaya notifikasi di HP ini ikut berhenti."
    }
}
