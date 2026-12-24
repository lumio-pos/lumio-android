package com.app.lumio.owner.feature.signin.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.LumioApi
import com.app.lumio.network.UserSession
import com.app.lumio.network.getSession
import com.app.lumio.owner.feature.signin.domain.AccessRefresh
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import com.app.lumio.owner.feature.signin.domain.Profile
import com.app.lumio.owner.shared.subscription.Subscription
import com.app.lumio.owner.shared.subscription.toSubscription
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Keeps the permissions in a file, so that the tabs are right from the first frame and without a
 * connection. The file is not encrypted, because it holds only names of permissions.
 */
class ApiAccessRepository internal constructor(
    private val read: suspend () -> ApiResult<UserSession>,
    private val file: File,
    private val patience: Duration = 5.seconds,
) : AccessRepository {
    constructor(api: LumioApi, file: File) : this(api::getSession, file)

    /**
     * Whatever changes the user runs here. A cancelled caller does not start, and one that has started
     * is through before [clear], so nothing lands after it.
     */
    private val oneAtATime = Dispatchers.IO.limitedParallelism(1)
    private val new = File("${file.path}.new")
    private val heldPermissions = MutableStateFlow<Set<String>?>(null)
    private val heldProfile = MutableStateFlow<Profile?>(null)
    private val heldSubscription = MutableStateFlow<Subscription?>(null)

    override val permissions = heldPermissions.asStateFlow()
    override val profile = heldProfile.asStateFlow()
    override val subscription = heldSubscription.asStateFlow()

    override suspend fun load() = withContext(oneAtATime) {
        if (heldPermissions.value == null) heldPermissions.value = stored()
    }

    override suspend fun refresh(): AccessRefresh = coroutineScope {
        val slowAnswer = launch {
            delay(patience)
            settleForNone()
        }
        val answer = read()
        slowAnswer.cancel()
        when (answer) {
            is ApiResult.Success -> store(answer.value)
            is ApiResult.Failure -> settleForNone()
        }
        when (answer) {
            is ApiResult.Success -> AccessRefresh.Done
            is ApiResult.NoConnection -> AccessRefresh.NoConnection
            is ApiResult.Rejected -> AccessRefresh.Failed(answer.retryAfter ?: Duration.ZERO)
            is ApiResult.Failure -> AccessRefresh.Failed()
        }
    }

    override suspend fun clear() = withContext(NonCancellable + oneAtATime) {
        deleteStored()
        heldProfile.value = null
        heldSubscription.value = null
        heldPermissions.value = null
    }

    /** Without an answer the user still gets the tabs that need no permission, and with them the way to sign out. */
    private suspend fun settleForNone() = withContext(oneAtATime) {
        if (heldPermissions.value == null) heldPermissions.value = emptySet()
    }

    private suspend fun store(user: UserSession) = withContext(oneAtATime) {
        try {
            write(Json.encodeToString(user.permissions))
        } catch (_: IOException) {
            // The next start asks the API again, which is better than old permissions.
            deleteStored()
        }
        heldProfile.value = Profile(user.email, user.role.name, user.outletIds.size)
        heldSubscription.value = user.subscriptionStatus.toSubscription()
        heldPermissions.value = user.permissions
    }

    /** Replaces the file in one step, so an app that ends halfway leaves the last permissions whole. */
    private fun write(json: String) {
        // Not AtomicFile, because on Windows it cannot replace a file, and the unit tests run there too.
        new.writeText(json)
        Files.move(new.toPath(), file.toPath(), ATOMIC_MOVE)
    }

    private fun deleteStored() {
        file.delete()
        // Left by an app that ended halfway.
        new.delete()
    }

    /** A damaged file counts as one that was never written. */
    private fun stored(): Set<String>? = try {
        Json.decodeFromString<Set<String>>(file.readText())
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
