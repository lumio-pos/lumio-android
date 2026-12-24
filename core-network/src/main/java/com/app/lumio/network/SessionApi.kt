package com.app.lumio.network

import kotlin.time.Instant
import kotlinx.serialization.Serializable

/** Reads the signed-in user with the permissions of the role, as they are now. */
suspend fun LumioApi.getSession(): ApiResult<UserSession> = get("/auth/get-session", UserSession.serializer())

/** [permissions] are names and no enum, because a new one comes with a release of the API. */
@Serializable
data class UserSession(
    val email: String,
    val role: SessionRole,
    val permissions: Set<String>,
    val outletIds: List<String>,
    val subscriptionStatus: SubscriptionStatus,
)

@Serializable
data class SessionRole(val name: String)

/** [state] is `trial`, `active`, `grace` or `read_only`. [stateEndsAt] is null in `read_only`. */
@Serializable
data class SubscriptionStatus(val state: String, val stateEndsAt: Instant?, val changedAt: Instant)
