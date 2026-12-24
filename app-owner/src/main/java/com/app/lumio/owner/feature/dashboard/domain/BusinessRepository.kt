package com.app.lumio.owner.feature.dashboard.domain

/** The business of the signed-in user. */
interface BusinessRepository {
    /** Null when it could not be read. */
    suspend fun name(): String?
}
