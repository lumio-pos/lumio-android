package com.app.lumio.owner.shared.outlet

import com.app.lumio.network.ApiResult
import com.app.lumio.network.LumioApi
import com.app.lumio.network.NO_PERMISSION
import com.app.lumio.network.Outlet as ApiOutlet
import com.app.lumio.network.askedPause
import com.app.lumio.network.isRejectedWith
import com.app.lumio.network.listOutlets
import java.time.DateTimeException
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.toJavaInstant

class ApiOutletRepository internal constructor(
    private val list: suspend () -> ApiResult<List<ApiOutlet>>,
) : OutletRepository {
    constructor(api: LumioApi) : this(api::listOutlets)

    override suspend fun outlets(): OutletsResult {
        val result = list()
        return when {
            result is ApiResult.Success -> result.value.toOutletsResult()
            result is ApiResult.NoConnection -> OutletsResult.NoConnection
            result.isRejectedWith(NO_PERMISSION) -> OutletsResult.NoAccess
            else -> OutletsResult.Failed(result.askedPause)
        }
    }
}

private fun List<ApiOutlet>.toOutletsResult() = try {
    OutletsResult.Loaded(map { it.toOutlet() })
} catch (_: DateTimeException) {
    // A zone or a time that this phone does not know.
    OutletsResult.Failed()
}

private fun ApiOutlet.toOutlet() = Outlet(
    id = id,
    name = name,
    address = address,
    phone = phone,
    zone = ZoneId.of(timeZone),
    cutoff = LocalTime.parse(businessDayCutoff),
    scheduleFrom = businessDayEffectiveFrom?.toJavaInstant(),
    isActive = isActive,
)
