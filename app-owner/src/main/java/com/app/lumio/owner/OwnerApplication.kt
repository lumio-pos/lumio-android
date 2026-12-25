package com.app.lumio.owner

import android.app.Application
import com.app.lumio.owner.feature.alert.data.createAlertChannel
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class OwnerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createAlertChannel(this)
    }
}
