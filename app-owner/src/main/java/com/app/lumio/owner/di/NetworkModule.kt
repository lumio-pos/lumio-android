package com.app.lumio.owner.di

import android.content.Context
import com.app.lumio.network.LumioApi
import com.app.lumio.owner.feature.signin.data.ApiAccessRepository
import com.app.lumio.owner.feature.signin.data.ApiSessionRepository
import com.app.lumio.owner.feature.signin.data.TokenStore
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.shared.connection.Connection
import com.app.lumio.owner.shared.connection.DeviceConnection
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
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

    /** Its file is in the folder that Android never copies to a backup or to a new device. */
    @Provides
    @Singleton
    fun accessRepository(api: LumioApi, @ApplicationContext context: Context): AccessRepository =
        ApiAccessRepository(api, File(context.noBackupFilesDir, "permissions"))

    @Provides
    @Singleton
    fun connection(@ApplicationContext context: Context): Connection = DeviceConnection(context)
}
