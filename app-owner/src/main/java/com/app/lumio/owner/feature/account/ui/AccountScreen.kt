package com.app.lumio.owner.feature.account.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.app.lumio.designsystem.Button
import com.app.lumio.designsystem.ButtonVariant
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.TopBar
import com.app.lumio.owner.R
import com.app.lumio.designsystem.R as DesignR

/**
 * [contentPadding] is the room that the system takes at the sides and the bar with the tabs at the bottom.
 * [isShown] is false as soon as the user leaves, while the screen still fades out and takes taps.
 */
@Composable
fun AccountScreen(viewModel: AccountViewModel, contentPadding: PaddingValues, isShown: () -> Boolean) {
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.tab_account))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(contentPadding)
                .padding(LumioSpace.space16),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Button(
                label = stringResource(R.string.sign_out),
                onClick = { if (isShown()) viewModel.signOut() },
                modifier = Modifier.fillMaxWidth(),
                variant = ButtonVariant.Secondary,
                leadingIcon = painterResource(DesignR.drawable.ic_sign_out),
            )
        }
    }
}
