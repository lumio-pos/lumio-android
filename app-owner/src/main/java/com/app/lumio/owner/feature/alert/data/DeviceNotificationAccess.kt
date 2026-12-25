package com.app.lumio.owner.feature.alert.data

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.app.lumio.owner.feature.alert.domain.NotificationAccess
import com.app.lumio.owner.feature.alert.domain.NotificationState
import com.app.lumio.owner.feature.alert.domain.notificationState
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads the state from Android, and keeps on the phone for good that the user has refused once. */
class DeviceNotificationAccess(private val context: Context, private val channelId: String) : NotificationAccess {
    override suspend fun state(rationale: Boolean): NotificationState = withContext(Dispatchers.IO) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // A new phone asks again, so the refusal must not get there with a backup.
        val refusal = File(context.noBackupFilesDir, "notifications-refused")
        if (rationale) remember(refusal)
        notificationState(
            enabled = manager.areNotificationsEnabled(),
            channelBlocked = manager.getNotificationChannel(channelId)?.importance ==
                NotificationManager.IMPORTANCE_NONE,
            asksPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
            rationale = rationale,
            refusedBefore = refusal.exists(),
        )
    }

    private fun remember(refusal: File) {
        try {
            refusal.createNewFile()
        } catch (_: IOException) {
            // A full phone. The state is still right now, and the next read tries again.
        }
    }
}
