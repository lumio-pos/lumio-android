package com.app.lumio.owner.feature.dashboard.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.LumioApi
import com.app.lumio.network.Tenant
import com.app.lumio.network.getTenant
import com.app.lumio.owner.feature.dashboard.domain.BusinessRepository

class ApiBusinessRepository internal constructor(
    private val read: suspend () -> ApiResult<Tenant>,
) : BusinessRepository {
    constructor(api: LumioApi) : this(api::getTenant)

    override suspend fun name(): String? = (read() as? ApiResult.Success)?.value?.name
}
