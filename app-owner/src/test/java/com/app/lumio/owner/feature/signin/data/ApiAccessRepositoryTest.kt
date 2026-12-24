package com.app.lumio.owner.feature.signin.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.SessionRole
import com.app.lumio.network.SubscriptionStatus
import com.app.lumio.network.UserSession
import com.app.lumio.owner.feature.signin.domain.AccessRefresh
import com.app.lumio.owner.feature.signin.domain.Profile
import com.app.lumio.owner.rejected
import com.app.lumio.owner.shared.subscription.Subscription
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ApiAccessRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "permissions") }
    private val user = UserSession(
        email = "dewi@warungsiti.example",
        role = SessionRole("Manager"),
        permissions = setOf("sales.view", "stock.view"),
        outletIds = listOf("1", "2", "3"),
        subscriptionStatus = SubscriptionStatus("active", null, Instant.parse("2026-12-19T09:00:00Z")),
    )
    private var answer: ApiResult<UserSession> = ApiResult.Success(user)
    private val access by lazy { repository() }

    @Test
    fun `an answer is there at once and after the next start`() = runBlocking {
        assertNull(access.permissions.value)

        assertEquals(AccessRefresh.Done, access.refresh())

        assertEquals(user.permissions, access.permissions.value)
        assertEquals(Profile("dewi@warungsiti.example", "Manager", outletCount = 3), access.profile.value)
        val restarted = repository()
        restarted.load()
        assertEquals(user.permissions, restarted.permissions.value)
        assertNull(restarted.profile.value)
    }

    @Test
    fun `without a stored answer the permissions stay unknown until the API was asked`() = runBlocking {
        access.load()
        assertNull(access.permissions.value)

        answer = ApiResult.NoConnection
        access.refresh()
        assertEquals(emptySet<String>(), access.permissions.value)
    }

    @Test
    fun `a damaged file counts as no answer`() = runBlocking {
        for (content in listOf("", "[\"sales.view\"", "{}")) {
            file.writeText(content)
            val restarted = repository()
            restarted.load()
            assertNull(content, restarted.permissions.value)
        }
    }

    @Test
    fun `a failure says what happened and keeps the last answer`() = runBlocking {
        access.refresh()
        val failures = mapOf(
            ApiResult.NoConnection to AccessRefresh.NoConnection,
            ApiResult.NoAnswer to AccessRefresh.Failed(),
            ApiResult.SignedOut to AccessRefresh.Failed(),
            ApiResult.Unreadable(502) to AccessRefresh.Failed(),
            rejected("E-100004") to AccessRefresh.Failed(),
            rejected("E-100007", retryAfter = 90.seconds) to AccessRefresh.Failed(90.seconds),
        )

        for ((failure, expected) in failures) {
            answer = failure
            assertEquals(expected, access.refresh())
            assertEquals(user.permissions, access.permissions.value)
            assertEquals("Manager", access.profile.value?.role)
        }
        val restarted = repository()
        restarted.load()
        assertEquals(user.permissions, restarted.permissions.value)
    }

    @Test
    fun `a slow request counts as no permission until its answer lands`() = runBlocking {
        val apiAnswers = CompletableDeferred<Unit>()
        val slow = ApiAccessRepository({ apiAnswers.await().let { answer } }, file, patience = 20.milliseconds)
        val refresh = launch { slow.refresh() }

        assertEquals(emptySet<String>(), withTimeout(10.seconds) { slow.permissions.filterNotNull().first() })

        apiAnswers.complete(Unit)
        refresh.join()
        assertEquals(user.permissions, slow.permissions.value)
    }

    @Test
    fun `a request that never answers changes nothing after clear`() = runBlocking {
        val silent = ApiAccessRepository({ awaitCancellation() }, file, patience = 100.milliseconds)
        val refresh = launch { silent.refresh() }
        yield()

        refresh.cancel()
        silent.clear()
        delay(300.milliseconds)

        assertNull(silent.permissions.value)
    }

    @Test
    fun `an answer that cannot be stored counts until the app ends`() = runBlocking {
        val lost = ApiAccessRepository({ answer }, File(folder.newFile(), "permissions"))

        assertEquals(AccessRefresh.Done, lost.refresh())
        lost.load()

        assertEquals(user.permissions, lost.permissions.value)
    }

    @Test
    fun `a new answer replaces the file and never empties it`() = runBlocking {
        access.refresh()
        val old = Files.createLink(File(folder.root, "old").toPath(), file.toPath())

        answer = ApiResult.Success(user.copy(permissions = setOf("sales.view")))
        access.refresh()

        assertEquals("""["sales.view","stock.view"]""", Files.readString(old))
        assertEquals("""["sales.view"]""", file.readText())
    }

    @Test
    fun `clear forgets the user on the phone too`() = runBlocking {
        access.refresh()
        File("${file.path}.new").writeText("[]")

        access.clear()

        assertNull(access.permissions.value)
        assertNull(access.profile.value)
        assertEquals(emptyList<String>(), folder.root.list().orEmpty().toList())
    }

    @Test
    fun `an answer that comes after its caller was cancelled is dropped`() = runBlocking {
        for (late in listOf(ApiResult.Success(user), ApiResult.NoAnswer)) assertDropped(late)
    }

    private suspend fun assertDropped(late: ApiResult<UserSession>) = coroutineScope {
        val apiAnswers = CompletableDeferred<Unit>()
        val slow = ApiAccessRepository(
            // The answer can be complete at the moment of the cancellation.
            read = { withContext(NonCancellable) { apiAnswers.await() }.let { late } },
            file = file,
        )
        val refresh = launch { slow.refresh() }
        yield()

        refresh.cancel()
        slow.clear()
        apiAnswers.complete(Unit)
        refresh.join()

        assertNull(slow.permissions.value)
        assertNull(slow.profile.value)
        assertFalse(file.exists())
    }

    @Test
    fun `the subscription is the last one the API gave and is not stored`() = runBlocking {
        assertNull(access.subscription.value)
        val grace = SubscriptionStatus(
            state = "grace",
            stateEndsAt = Instant.parse("2027-01-02T17:00:00Z"),
            changedAt = Instant.parse("2026-12-26T17:00:00Z"),
        )

        answer = ApiResult.Success(user.copy(subscriptionStatus = grace))
        access.refresh()
        answer = ApiResult.NoConnection
        access.refresh()
        assertEquals(Subscription.Grace(LocalDate.of(2027, 1, 3)), access.subscription.value)

        val restarted = repository()
        restarted.load()
        assertNull(restarted.subscription.value)

        access.clear()
        assertNull(access.subscription.value)
    }

    @Test
    fun `an unknown state replaces the subscription that was there`() = runBlocking {
        val since = Instant.parse("2026-12-18T17:00:00Z")
        answer = ApiResult.Success(user.copy(subscriptionStatus = SubscriptionStatus("read_only", null, since)))
        access.refresh()
        assertEquals(Subscription.ReadOnly(LocalDate.of(2026, 12, 19)), access.subscription.value)

        answer = ApiResult.Success(user.copy(subscriptionStatus = SubscriptionStatus("paused", null, since)))
        assertEquals(AccessRefresh.Done, access.refresh())

        assertNull(access.subscription.value)
    }

    private fun repository() = ApiAccessRepository({ answer }, file)
}
