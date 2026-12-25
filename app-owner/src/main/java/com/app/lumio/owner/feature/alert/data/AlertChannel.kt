package com.app.lumio.owner.feature.alert.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.app.lumio.owner.R

const val LOW_STOCK_CHANNEL = "low_stock"

/** Makes the channel before the first alert, so that the settings of Android list it. A second call changes nothing. */
fun createAlertChannel(context: Context) {
    // The app cannot raise the importance of a channel that exists.
    val channel = NotificationChannel(
        LOW_STOCK_CHANNEL,
        context.getString(R.string.notification_low_stock),
        NotificationManager.IMPORTANCE_DEFAULT,
    )
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}
