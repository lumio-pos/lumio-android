package com.app.lumio.owner.feature.account.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.LumioApi
import com.app.lumio.network.Tenant
import com.app.lumio.network.askedPause
import com.app.lumio.network.getTenant
import com.app.lumio.owner.feature.account.domain.Account
import com.app.lumio.owner.feature.account.domain.AccountRepository
import com.app.lumio.owner.feature.account.domain.AccountResult
import com.app.lumio.owner.feature.account.domain.Role
import com.app.lumio.owner.feature.signin.domain.AccessRefresh
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class ApiAccountRepository internal constructor(
    private val tenant: suspend () -> ApiResult<Tenant>,
    private val access: AccessRepository,
) : AccountRepository {
    constructor(api: LumioApi, access: AccessRepository) : this(api::getTenant, access)

    override suspend fun load(): AccountResult = coroutineScope {
        val refresh = async { access.refresh() }
        val business = tenant()
        val refreshed = refresh.await()
        when {
            business is ApiResult.NoConnection || refreshed == AccessRefresh.NoConnection -> AccountResult.NoConnection
            business is ApiResult.Success && refreshed == AccessRefresh.Done -> account(business.value)
            refreshed is AccessRefresh.Failed ->
                AccountResult.Failed(maxOf(business.askedPause, refreshed.retryAfter))
            else -> AccountResult.Failed(business.askedPause)
        }
    }

    private fun account(tenant: Tenant): AccountResult {
        // Null when the user signed out in the meantime.
        val profile = access.profile.value ?: return AccountResult.Failed()
        return AccountResult.Loaded(
            Account(
                businessName = tenant.name,
                email = profile.email,
                role = role(profile.role),
                outletCount = profile.outletCount,
                subscription = access.subscription.value,
                managesBilling = BILLING in access.permissions.value.orEmpty(),
            ),
        )
    }
}

/** The names of the templates that every business starts with. The API keeps them unique, ignoring case. */
private fun role(name: String) = when (name) {
    "Owner" -> Role.Owner
    "Manager" -> Role.Manager
    "Cashier" -> Role.Cashier
    else -> Role.Named(name)
}

private const val BILLING = "billing.view"
