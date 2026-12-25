package com.app.lumio.owner.feature.alert.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.app.lumio.owner.feature.alert.domain.NotificationState

/** The screen with the question and the settings of Android behind its button. */
@Composable
fun NotificationsPage(viewModel: NotificationsViewModel, onBack: () -> Unit, contentPadding: PaddingValues) {
    val context = LocalContext.current
    // The answer is read at the resume that follows it.
    val question = rememberLauncherForActivityResult(RequestPermission()) {}
    NotificationsScreen(
        state = rememberNotificationState(viewModel),
        onTurnOn = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                question.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onOpenSettings = { openNotificationSettings(context) },
        onBack = onBack,
        contentPadding = contentPadding,
    )
}

/** Reads the state again at every resume: the settings of Android and the permission dialog both end in one. */
@Composable
fun rememberNotificationState(viewModel: NotificationsViewModel): NotificationState? {
    val activity = LocalActivity.current
    LifecycleResumeEffect(viewModel, activity) {
        viewModel.refresh(
            rationale = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true,
        )
        onPauseOrDispose {}
    }
    return viewModel.state
}

/** Returns false when the phone has no such page. */
private fun openNotificationSettings(context: Context): Boolean = try {
    context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )
    true
} catch (_: ActivityNotFoundException) {
    false
}
