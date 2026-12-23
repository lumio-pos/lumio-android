package com.app.lumio.network

import kotlin.time.Instant
import kotlinx.serialization.Serializable

// Plain classes, because the toString of a data class would put the password or the tokens in a log.

@Serializable
internal class AppSessionCreate(val email: String, val password: String)

/** The tokens of a signed-in user of the owner app. */
@Serializable
class AppTokens(
    val accessToken: String,
    val accessExpiresAt: Instant,
    val refreshToken: String,
    val refreshExpiresAt: Instant,
)
