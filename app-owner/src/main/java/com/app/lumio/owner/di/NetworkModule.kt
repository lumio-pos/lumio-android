package com.app.lumio.owner.di

import android.content.Context
import com.app.lumio.network.LumioApi
import com.app.lumio.owner.feature.signin.data.ApiSessionRepository
import com.app.lumio.owner.feature.signin.data.TokenStore
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.shared.connection.Connection
import com.app.lumio.owner.shared.connection.DeviceConnection
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun lumioApi(@ApplicationContext context: Context) = LumioApi(TokenStore(context))

    @Provides
    @Singleton
    fun sessionRepository(api: LumioApi): SessionRepository = ApiSessionRepository(api)

    @Provides
    @Singleton
    fun connection(@ApplicationContext context: Context): Connection = DeviceConnection(context)
}
