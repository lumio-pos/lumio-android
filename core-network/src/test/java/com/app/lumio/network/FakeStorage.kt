package com.app.lumio.network

import io.ktor.client.engine.HttpClientEngine
import kotlin.time.Instant
import kotlinx.serialization.json.Json

internal class FakeStorage(var tokens: AppTokens? = null) : TokenStorage {
    override suspend fun read() = tokens

    override suspend fun save(tokens: AppTokens) {
        this.tokens = tokens
    }

    override suspend fun clear() {
        tokens = null
    }
}

internal fun tokens(n: Int) = AppTokens(
    accessToken = "access-$n",
    accessExpiresAt = Instant.parse("2026-12-19T09:15:00Z"),
    refreshToken = "refresh-$n",
    refreshExpiresAt = Instant.parse("2027-01-18T09:00:00Z"),
)

internal fun signedInApi(engine: HttpClientEngine) = LumioApi(engine, FakeStorage(tokens(1)))

/** The answer of the API that hands out [tokens]. */
internal fun result(tokens: AppTokens) = """{"result":${Json.encodeToString(tokens)}}"""
