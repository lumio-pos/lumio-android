package com.app.lumio.owner.di

import android.content.Context
import com.app.lumio.network.LumioApi
import com.app.lumio.owner.feature.account.data.ApiAccountRepository
import com.app.lumio.owner.feature.account.domain.AccountRepository
import com.app.lumio.owner.feature.alert.data.DeviceNotificationAccess
import com.app.lumio.owner.feature.alert.data.LOW_STOCK_CHANNEL
import com.app.lumio.owner.feature.alert.domain.NotificationAccess
import com.app.lumio.owner.feature.dashboard.data.ApiBusinessRepository
import com.app.lumio.owner.feature.dashboard.data.LiveDashboardRepository
import com.app.lumio.owner.feature.dashboard.domain.BusinessRepository
import com.app.lumio.owner.feature.dashboard.domain.DashboardRepository
import com.app.lumio.owner.feature.sale.data.ApiSaleRepository
import com.app.lumio.owner.feature.sale.domain.SaleRepository
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import com.app.lumio.owner.feature.stock.data.ApiStockRepository
import com.app.lumio.owner.feature.stock.domain.StockRepository
import com.app.lumio.owner.shared.connection.Connection
import com.app.lumio.owner.shared.outlet.ApiOutletRepository
import com.app.lumio.owner.shared.outlet.OutletRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

/** The repositories of the signed-in part. None is a singleton, so that no data outlives its sign-in. */
@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    @Provides
    fun dashboardRepository(api: LumioApi, connection: Connection): DashboardRepository =
        LiveDashboardRepository(api, connection.online)

    @Provides
    fun businessRepository(api: LumioApi): BusinessRepository = ApiBusinessRepository(api)

    @Provides
    fun saleRepository(api: LumioApi): SaleRepository = ApiSaleRepository(api)

    @Provides
    fun outletRepository(api: LumioApi): OutletRepository = ApiOutletRepository(api)

    @Provides
    fun stockRepository(api: LumioApi, outlets: OutletRepository): StockRepository = ApiStockRepository(api, outlets)

    @Provides
    fun accountRepository(api: LumioApi, access: AccessRepository): AccountRepository =
        ApiAccountRepository(api, access)

    @Provides
    fun notificationAccess(@ApplicationContext context: Context): NotificationAccess =
        DeviceNotificationAccess(context, LOW_STOCK_CHANNEL)
}
