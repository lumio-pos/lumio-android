package com.app.lumio.owner.feature.dashboard.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.app.lumio.designsystem.Button
import com.app.lumio.designsystem.ButtonVariant
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.owner.R
import com.app.lumio.designsystem.R as DesignR

@Composable
fun DashboardScreen(viewModel: DashboardViewModel) {
    Box(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(LumioSpace.space16),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Button(
            label = stringResource(R.string.sign_out),
            onClick = viewModel::signOut,
            modifier = Modifier.fillMaxWidth(),
            variant = ButtonVariant.Secondary,
            leadingIcon = painterResource(DesignR.drawable.ic_sign_out),
        )
    }
}
