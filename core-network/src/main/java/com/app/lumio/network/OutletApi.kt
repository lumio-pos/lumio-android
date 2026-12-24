package com.app.lumio.network

import kotlin.time.Instant
import kotlinx.serialization.Serializable

/** Reads every outlet the user works in, archived ones too, by name. */
suspend fun LumioApi.listOutlets(): ApiResult<List<Outlet>> =
    getAll("/outlets", Outlet.serializer(), key = { it.id }, "sort" to "name")

/**
 * [timeZone] and [businessDayCutoff] are the values saved last. They apply from
 * [businessDayEffectiveFrom] on, which can be in the future, and is null when they never changed.
 */
@Serializable
data class Outlet(
    val id: String,
    val name: String,
    val address: String?,
    val phone: String?,
    val timeZone: String,
    val businessDayCutoff: String,
    val businessDayEffectiveFrom: Instant?,
    val isActive: Boolean,
)
