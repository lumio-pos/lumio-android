package com.app.lumio.owner.di

import com.app.lumio.network.LumioApi
import com.app.lumio.owner.shared.outlet.ApiOutletRepository
import com.app.lumio.owner.shared.outlet.OutletRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The repositories of the signed-in part. None is a singleton, so that no data outlives its sign-in. */
@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    @Provides
    fun outletRepository(api: LumioApi): OutletRepository = ApiOutletRepository(api)
}
