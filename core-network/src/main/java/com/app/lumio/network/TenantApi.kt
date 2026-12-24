package com.app.lumio.network

import kotlinx.serialization.Serializable

/** Reads the business of the signed-in user. */
suspend fun LumioApi.getTenant(): ApiResult<Tenant> = get("/tenant", Tenant.serializer())

@Serializable
data class Tenant(val id: String, val name: String)
