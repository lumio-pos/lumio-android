package com.app.lumio.owner.feature.dashboard.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.lumio.owner.shared.subscription.Subscription
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    contentPadding: PaddingValues,
    onOutlet: (OutletFigures) -> Unit,
    onOpenStock: () -> Unit,
) {
    // Without the lifecycle the stream would stay open in the background.
    val state by viewModel.state.collectAsStateWithLifecycle()
    val businessName by viewModel.businessName.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val lowStock by viewModel.lowStock.collectAsStateWithLifecycle()
    val subscription by viewModel.subscription.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(currentHour()) }
    // The greeting and the date follow the clock when the app comes back and with each new answer.
    LifecycleResumeEffect(state) {
        now = currentHour()
        onPauseOrDispose {}
    }
    DashboardContent(
        state = state,
        businessName = businessName,
        now = now,
        banner = banner,
        lowStock = lowStock,
        isReadOnly = subscription is Subscription.ReadOnly,
        onRetry = viewModel::retry,
        onCloseBanner = viewModel::closeBanner,
        onOutlet = onOutlet,
        onOpenStock = onOpenStock,
        contentPadding = contentPadding,
    )
}

/** Without the minutes, so that the greeting is not drawn again with each answer. */
private fun currentHour() = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS)
