package com.app.lumio.owner

import com.app.lumio.network.ApiError
import com.app.lumio.network.ApiResult
import kotlin.time.Duration

internal fun rejected(code: String, retryAfter: Duration? = null) =
    ApiResult.Rejected(listOf(ApiError(code, "_root")), retryAfter)
