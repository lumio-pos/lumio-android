package com.app.lumio.network

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

// Plain classes, because the toString of a data class would put the password or the tokens in a log.

@Serializable
internal class AppSessionCreate(val email: String, val password: String)

@Serializable
internal class AppSessionRefresh(val refreshToken: String)

/** The tokens of a signed-in user of the owner app. */
@Serializable
class AppTokens(
    val accessToken: String,
    val accessExpiresAt: Instant,
    val refreshToken: String,
    val refreshExpiresAt: Instant,
)

/** Keeps the tokens on the device, so that the user is still signed in after a restart of the app. */
interface TokenStorage {
    /** Returns null when no tokens are stored or when they cannot be read. */
    suspend fun read(): AppTokens?

    /**
     * Replaces the stored tokens. When the device cannot store the new ones, nothing stays stored,
     * because the old refresh token is spent.
     */
    suspend fun save(tokens: AppTokens)

    suspend fun clear()
}

/**
 * Knows who is signed in. The lock is never held during a request, so a slow API does not hold up
 * those who ask.
 */
internal class AppSession(
    private val storage: TokenStorage,
    private val retryFor: Duration = 50.seconds,
    private val requestTokens: suspend (AppSessionRefresh) -> ApiResult<AppTokens>,
) {
    private val lock = Mutex()
    private val inUse = MutableStateFlow<SignIn?>(null)
    private var isLoaded = false

    /**
     * Never cancelled: the app keeps one session until its process ends. A supervisor, so that a
     * crash in one refresh does not block all later ones.
     */
    private val scope = CoroutineScope(SupervisorJob())

    @Volatile
    var endedByApi = false
        private set

    val signedIn: Flow<Boolean> = inUse.map { it != null }.distinctUntilChanged().onStart { current() }

    suspend fun current(): SignIn? = locked { inUse.value }

    suspend fun start(tokens: AppTokens) = locked {
        // When the device cannot store them, the user stays signed in until the app stops.
        storage.save(tokens)
        endedByApi = false
        inUse.value = SignIn(tokens)
    }

    private suspend fun remove() {
        storage.clear()
        inUse.value = null
    }

    /** Not cancellable once it runs, so that the device and this class know the same tokens. */
    private suspend fun <T> locked(block: suspend () -> T): T = lock.withLock {
        withContext(NonCancellable) {
            if (!isLoaded) {
                inUse.value = storage.read()?.let { SignIn(it) }
                isLoaded = true
            }
            block()
        }
    }

    /**
     * One sign-in of one user. A request keeps the one it started with, so it never goes out with
     * the tokens of the next user. After its end, a refresh changes nothing on the device.
     */
    inner class SignIn(private var tokens: AppTokens) {
        private val refreshLock = Mutex()

        @Volatile
        private var lastFailure: FailedRefresh? = null

        /** While true, a refused refresh is the end that the user asked for, whichever request finds it. */
        @Volatile
        var isSigningOut = false

        /** Forgets the tokens on the device. Does nothing when this sign-in is over already. */
        suspend fun end() = locked { if (inUse.value === this) remove() }

        /** Waits for a running refresh, because that ends the access token in use. */
        suspend fun tokens(): AppTokens = refreshLock.withLock { tokens }

        /**
         * Returns new tokens in place of [expired]. Callers that wait for a running refresh take its
         * result, a failure too: the API ends the session when it gets a refresh token a third time.
         */
        suspend fun refresh(expired: AppTokens): ApiResult<AppTokens> {
            val failureBefore = lastFailure
            // In its own scope, because a closed screen must not lose tokens that the API has issued.
            // The lock is taken in there: a cancelled caller would free it, and the spent token would
            // be sent again.
            return scope.async(currentCoroutineContext().minusKey(Job)) {
                refreshLock.withLock {
                    val failure = lastFailure
                    when {
                        tokens !== expired -> ApiResult.Success(tokens)
                        failure != null && failure !== failureBefore -> failure.result
                        else -> replaceTokens()
                    }
                }
            }.await()
        }

        private suspend fun replaceTokens(): ApiResult<AppTokens> = when (val result = requestNewTokens()) {
            is ApiResult.Success -> {
                locked { if (inUse.value === this) storage.save(result.value) }
                tokens = result.value
                result
            }
            is ApiResult.Failure -> {
                val isRefused = result.isRejectedWith(REFRESH_TOKEN_REFUSED)
                if (isRefused) {
                    locked {
                        if (inUse.value === this) {
                            endedByApi = !isSigningOut
                            remove()
                        }
                    }
                }
                val failure = if (isRefused) ApiResult.SignedOut else result
                lastFailure = FailedRefresh(failure)
                failure
            }
        }

        /**
         * When an answer gets lost, the API may have spent the refresh token. It takes it once more
         * within 60 seconds and ends the session when it comes later. The next call would often be
         * too late, so this asks again until that time is almost over.
         */
        private suspend fun requestNewTokens(): ApiResult<AppTokens> {
            val request = AppSessionRefresh(tokens.refreshToken)
            val started = TimeSource.Monotonic.markNow()
            var result = requestTokens(request)
            if (result is ApiResult.NoAnswer || result is ApiResult.Unreadable) {
                do {
                    // OkHttp needs a second to find out that a connection is dead and to open a new one.
                    delay(2.seconds)
                    result = requestTokens(request)
                    val isFinal = result is ApiResult.Success || result.isRejectedWith(REFRESH_TOKEN_REFUSED)
                } while (!isFinal && started.elapsedNow() < retryFor)
            }
            return result
        }
    }

    /** A new object for each failure, because two failures can be equal. */
    private class FailedRefresh(val result: ApiResult.Failure)
}

private const val REFRESH_TOKEN_REFUSED = "E-110012"
