package com.app.lumio.owner.feature.signin.domain

import com.app.lumio.owner.shared.subscription.Subscription
import kotlin.time.Duration
import kotlinx.coroutines.flow.StateFlow

/** What the role of the signed-in user may do. The phone keeps the last answer of the API. */
interface AccessRepository {
    /**
     * Null until the phone or the API has given them, so also after a [load] that found nothing. Empty when
     * the first [refresh] failed or takes long.
     */
    val permissions: StateFlow<Set<String>?>

    /** Not stored, so null until the API answers. */
    val profile: StateFlow<Profile?>

    /** Not stored either. Also null for a state that this version does not know. */
    val subscription: StateFlow<Subscription?>

    /** Reads what the phone has stored. */
    suspend fun load()

    /** Asks the API. A failure keeps the last answer. */
    suspend fun refresh(): AccessRefresh

    /** Forgets the user, on the phone too. */
    suspend fun clear()
}

data class Profile(val email: String, val role: String, val outletCount: Int)

sealed interface AccessRefresh {
    data object Done : AccessRefresh

    data object NoConnection : AccessRefresh

    /** The next try may come after [retryAfter] at the earliest. */
    data class Failed(val retryAfter: Duration = Duration.ZERO) : AccessRefresh
}
