package com.app.lumio.owner.feature.account.ui

import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.app.lumio.designsystem.LumioTheme
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.feature.account.domain.Account
import com.app.lumio.owner.feature.account.domain.Role
import com.app.lumio.owner.feature.account.ui.outlet.OutletsState
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.stale.StaleReason
import com.app.lumio.owner.shared.subscription.Subscription
import com.app.lumio.owner.isCut
import com.app.lumio.owner.texts
import com.app.lumio.owner.waitUntil
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.TimeZone
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource

/** The phone stands in WIT, two hours ahead of the days of the subscription. */
class AccountContentTest {
    /** Before the activity starts, because it reads the zone. */
    @get:Rule(order = 0)
    val phoneInWit = object : ExternalResource() {
        private val zoneOfThePhone = TimeZone.getDefault()

        override fun before() = TimeZone.setDefault(TimeZone.getTimeZone(WIT))

        override fun after() = TimeZone.setDefault(zoneOfThePhone)
    }

    @get:Rule(order = 1)
    val screen = ScreenRule()

    private var retries = 0
    private var signOuts = 0
    private var abouts = 0
    private var outletTaps = 0
    private var notificationPages = 0

    @Test
    fun eachStateSaysWhatItMeansAndWhoCanChangeIt() = runBlocking(Dispatchers.Main) {
        for (state in STATES) {
            show(loaded(OWNER.copy(subscription = state.subscription)))
            waitForTexts(state.title, state.ownerMessage)

            show(loaded(MANAGER.copy(subscription = state.subscription)))
            waitForTexts(state.title, state.staffMessage)
        }
    }

    @Test
    fun aDateDoesNotBreakAtTheEndOfALine() = runBlocking(Dispatchers.Main) {
        for (state in STATES) {
            show(loaded(OWNER.copy(subscription = state.subscription)))
            waitForTexts(state.title, state.ownerMessage)
            for (text in screen.texts()) assertFalse(text, Regex("\\d (Jan|Des)|(Jan|Des) \\d").containsMatchIn(text))
        }
    }

    @Test
    fun aStateTheAppDoesNotKnowLeavesTheSectionOut() = runBlocking(Dispatchers.Main) {
        show(loaded(OWNER))
        waitForTexts("Langganan")

        show(loaded(OWNER.copy(subscription = null)))

        waitForTexts(OWNER.businessName, "Keluar")
        assertFalse("Langganan" in texts())
    }

    @Test
    fun theDaysLeftFollowTheDayInWib() = runBlocking(Dispatchers.Main) {
        val messages = mapOf(
            "2027-01-09T16:59:59Z" to "1 hari lagi. Diatur di back office.",
            "2027-01-09T17:00:00Z" to "Hari ini hari terakhir. Diatur di back office.",
            "2027-01-10T16:59:59Z" to "Hari ini hari terakhir. Diatur di back office.",
            "2027-01-10T17:00:00Z" to "Diatur di back office.",
        )
        for ((now, message) in messages) {
            show(loaded(OWNER, now = Instant.parse(now)))
            waitForTexts("Masa coba sampai 10 Jan 2027", message)
        }
    }

    @Test
    fun theCardNamesTheUserAndTheRole() = runBlocking(Dispatchers.Main) {
        val roles = mapOf(
            OWNER to "Pemilik · semua outlet",
            MANAGER to "Manajer · 2 outlet",
            MANAGER.copy(role = Role.Cashier, outletCount = 1) to "Kasir · 1 outlet",
            MANAGER.copy(role = Role.Named("Supervisor"), outletCount = 0) to "Supervisor · 0 outlet",
        )
        for ((account, role) in roles) {
            show(loaded(account))
            waitForTexts(account.businessName, account.email, role)
        }
    }

    @Test
    fun theNoteNamesOnlyWhatTheUserCanChange() = runBlocking(Dispatchers.Main) {
        show(loaded(OWNER))
        waitForTexts("Kata sandi, staf, dan langganan diubah di back office.")

        show(loaded(MANAGER))
        waitForTexts("Kata sandi dan staf diubah di back office.")
    }

    @Test
    fun oldDataSaysWhyAndFromWhenInTheZoneOfThePhone() = runBlocking(Dispatchers.Main) {
        val today = LocalDate.now(ZoneId.of(WIT)).atTime(13, 58).atZone(ZoneId.of(WIT)).toInstant()
        val reasons = mapOf(
            StaleReason.Offline to "Offline. Data dari",
            StaleReason.NoAnswer to "Lumio belum merespons. Data dari",
        )
        for ((reason, text) in reasons) {
            show(loaded(OWNER, readAt = today, stale = reason))
            waitForTexts("$text pukul 13.58.", OWNER.businessName)

            show(loaded(OWNER, readAt = ANOTHER_DAY, stale = reason))
            waitForTexts("$text 19 Des pukul 13.58.", OWNER.businessName)
        }
    }

    @Test
    fun theUserCanSignOutInEveryState() = runBlocking(Dispatchers.Main) {
        val states = listOf(AccountState.Loading, AccountState.Failed, loaded(OWNER))
        for ((index, state) in states.withIndex()) {
            show(state)
            waitForTexts("Keluar")
            screen.tap("Keluar")
            waitUntil(index + 1) { signOuts }
        }
    }

    /** Offline and after a failure too, because the licences must stay within reach. */
    @Test
    fun theAppAndItsVersionCanBeOpenedInEveryState() = runBlocking(Dispatchers.Main) {
        val states = listOf(AccountState.Loading, AccountState.Failed, loaded(OWNER))
        for ((index, state) in states.withIndex()) {
            show(state)
            waitForTexts("Pengaturan", "Tentang aplikasi", "Lumio Owner 1.2.3")
            screen.tap("Tentang aplikasi")
            waitUntil(index + 1) { abouts }
        }
    }

    /** The state is on the phone, so the row does not wait for the account either. */
    @Test
    fun theRowSaysWhetherNotificationsReachThePhoneAndOpensThePage() = runBlocking(Dispatchers.Main) {
        val rows = mapOf(
            null to listOf(NOTIFICATIONS),
            true to listOf(NOTIFICATIONS, "Aktif di HP ini"),
            false to listOf(NOTIFICATIONS, "Mati di HP ini"),
        )
        var opened = 0
        for (state in listOf(AccountState.Loading, AccountState.Failed, loaded(OWNER))) {
            for ((on, row) in rows) {
                show(state, notificationsOn = on)
                waitUntil(row) { screen.nodes().map { it.texts() }.firstOrNull { NOTIFICATIONS in it } }
                screen.tap(NOTIFICATIONS)
                waitUntil(++opened) { notificationPages }
            }
        }
    }

    @Test
    fun theRowOfTheOutletsCountsThem() = runBlocking(Dispatchers.Main) {
        val counts = mapOf(
            outlets(active = 4, archived = 1) to "4 aktif · 1 diarsipkan",
            outlets(active = 4, archived = 0) to "4 aktif",
            outlets(active = 0, archived = 1) to "0 aktif · 1 diarsipkan",
            outlets(active = 0, archived = 0) to "Belum ada outlet",
        )
        for ((outlets, count) in counts) {
            show(loaded(OWNER), outlets = outlets)
            waitUntil(listOf("Outlet", count)) { outletRow() }
        }
    }

    @Test
    fun theOutletsCanBeOpenedBeforeTheyAreCounted() = runBlocking(Dispatchers.Main) {
        val states = listOf(OutletsState.Loading, OutletsState.Failed, OutletsState.NoAccess)
        for ((index, outlets) in states.withIndex()) {
            show(AccountState.Failed, outlets = outlets)
            waitUntil(listOf("Outlet")) { outletRow() }
            screen.tap("Outlet")
            waitUntil(index + 1) { outletTaps }
        }
    }

    @Test
    fun aRoleThatMayNotSeeOutletsGetsNoRow() = runBlocking(Dispatchers.Main) {
        show(loaded(MANAGER), outlets = outlets(active = 2, archived = 0))
        waitForTexts("Outlet")

        show(loaded(MANAGER), outlets = null)

        waitForTexts("Tentang aplikasi")
        assertFalse("Outlet" in texts())
    }

    @Test
    fun aFailedPageCanBeLoadedAgain() = runBlocking(Dispatchers.Main) {
        show(AccountState.Failed)
        waitForTexts("Gagal memuat", "Coba lagi")

        screen.tap("Coba lagi")

        waitUntil(1) { retries }
    }

    @Test
    fun theSecondTapOnRetryDoesNotOpenTheRowThatMovedThere() = runBlocking(Dispatchers.Main) {
        val doubleTapTime = ViewConfiguration.getDoubleTapTimeout().milliseconds
        var state by mutableStateOf<AccountState>(AccountState.Failed)
        screen.show { LumioTheme { Content(state) } }
        waitForTexts("Coba lagi", "Tentang aplikasi")
        val oldPlace = aboutRow()
        // The first showing ignores taps for a moment too, and this test is about the change.
        delay(doubleTapTime * 2)

        state = AccountState.Loading
        val changedAt = SystemClock.uptimeMillis()
        waitUntil(true) { aboutRow() != oldPlace }
        tapAt(aboutRow(), changedAt)
        assertEquals(0, abouts)

        delay(doubleTapTime * 2)
        tapAt(aboutRow(), SystemClock.uptimeMillis())
        waitUntil(1) { abouts }
    }

    /** The apps show no prices and no way to buy. */
    @Test
    fun noStateShowsAPriceOrALink() = runBlocking(Dispatchers.Main) {
        for (state in STATES) {
            for (account in listOf(OWNER, MANAGER)) {
                show(loaded(account.copy(subscription = state.subscription)))
                waitForTexts(state.title)
                for (word in listOf("Rp", "harga", "http", "www", "transfer")) {
                    assertFalse("$word in ${texts()}", texts().any { it.contains(word, ignoreCase = true) })
                }
            }
        }
    }

    @Test
    fun theLongestTextsAreNotCutOffWithLargeText() = runBlocking(Dispatchers.Main) {
        val name = "Kedai Kopi Senja ".repeat(6).take(100)
        val account = MANAGER.copy(
            businessName = name,
            subscription = Subscription.ReadOnly(LocalDate.of(2026, 12, 19)),
        )

        show(loaded(account, stale = StaleReason.NoAnswer), fontScale = 2f)
        waitForTexts(name, "Keluar")

        for (node in screen.nodes(merged = false)) {
            val layoutOf = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: continue
            val layouts = mutableListOf<TextLayoutResult>()
            layoutOf(layouts)
            for (layout in layouts) assertFalse(layout.layoutInput.text.text, layout.isCut())
        }
    }

    private fun loaded(
        account: Account,
        readAt: Instant = ANOTHER_DAY,
        now: Instant = NOW,
        stale: StaleReason? = null,
    ) = AccountState.Loaded(account, readAt, now, stale)

    private fun outlets(active: Int, archived: Int) = OutletsState.Loaded(
        active = List(active) { OUTLET },
        archived = List(archived) { OUTLET.copy(isActive = false) },
        readAt = NOW,
        stale = null,
    )

    private fun outletRow() = screen.nodes().map { it.texts() }.find { "Outlet" in it }

    private fun show(
        state: AccountState,
        fontScale: Float = 1f,
        outlets: OutletsState? = outlets(active = 4, archived = 1),
        notificationsOn: Boolean? = false,
    ) = screen.show {
        LumioTheme {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                Content(state, outlets, notificationsOn)
            }
        }
    }

    @Composable
    private fun Content(
        state: AccountState,
        outlets: OutletsState? = null,
        notificationsOn: Boolean? = null,
    ) = AccountContent(
        state = state,
        onRetry = { retries++ },
        onSignOut = { signOuts++ },
        notificationsOn = notificationsOn,
        onNotifications = { notificationPages++ },
        version = "1.2.3",
        onAbout = { abouts++ },
        outlets = outlets,
        onOutlets = { outletTaps++ },
        contentPadding = PaddingValues(),
    )

    private fun aboutRow() = screen.nodes().single { "Tentang aplikasi" in it.texts() }.boundsInWindow.center

    /** A real touch that starts at [time], because the click action of the semantics would skip the finger. */
    private fun tapAt(place: Offset, time: Long) {
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(time, time, action, place.x, place.y, 0)
            screen.activity.dispatchTouchEvent(event)
            event.recycle()
        }
    }

    /** All of [expected] show, each as a whole text. */
    private suspend fun waitForTexts(vararg expected: String) =
        waitUntil(emptyList()) { expected.filter { it !in texts() } }

    /** A no-break space keeps a date together and reads the same. */
    private fun texts() = screen.texts().map { it.replace('\u00A0', ' ') }

    private class Case(
        val subscription: Subscription,
        val title: String,
        val ownerMessage: String,
        val staffMessage: String,
    )

    private companion object {
        const val WIT = "Asia/Jayapura"
        const val NOTIFICATIONS = "Notifikasi"
        val NOW: Instant = Instant.parse("2026-12-20T07:32:00Z")
        val ANOTHER_DAY: Instant = Instant.parse("2026-12-19T04:58:00Z")
        val OUTLET = Outlet(
            id = "bintaro",
            name = "Bintaro",
            address = null,
            phone = null,
            zone = ZoneId.of("Asia/Jakarta"),
            cutoff = LocalTime.of(4, 0),
            scheduleFrom = null,
            isActive = true,
        )
        val OWNER = Account(
            businessName = "Kedai Kopi Senja",
            email = "dewi@kedaikopisenja.example",
            role = Role.Owner,
            outletCount = 5,
            subscription = Subscription.Trial(LocalDate.of(2027, 1, 10)),
            managesBilling = true,
        )
        val MANAGER = OWNER.copy(
            email = "dewi.anggraini@kedaikopisenja.example",
            role = Role.Manager,
            outletCount = 2,
            managesBilling = false,
        )
        val STATES = listOf(
            Case(
                Subscription.Trial(LocalDate.of(2027, 1, 10)),
                "Masa coba sampai 10 Jan 2027",
                "21 hari lagi. Diatur di back office.",
                "21 hari lagi. Diatur di back office.",
            ),
            Case(
                Subscription.Active(LocalDate.of(2027, 1, 31)),
                "Aktif sampai 31 Jan 2027",
                "Diatur di back office.",
                "Diatur di back office.",
            ),
            Case(
                Subscription.Grace(LocalDate.of(2027, 1, 3)),
                "Belum dibayar · masa tenggang",
                "Kasir berhenti jualan mulai 3 Jan 2027. Diatur di back office.",
                "Kasir berhenti jualan mulai 3 Jan 2027. Minta pemilik membayar langganan.",
            ),
            Case(
                Subscription.ReadOnly(LocalDate.of(2026, 12, 19)),
                "Langganan berhenti sejak 19 Des",
                "Kasir tidak bisa jualan. Laporan tetap bisa dibuka. Diatur di back office.",
                "Kasir tidak bisa jualan. Laporan tetap bisa dibuka. Minta pemilik membayar langganan.",
            ),
        )
    }
}
