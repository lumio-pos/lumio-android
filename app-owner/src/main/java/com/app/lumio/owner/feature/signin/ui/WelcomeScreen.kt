package com.app.lumio.owner.feature.signin.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.Button
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioRadius
import com.app.lumio.designsystem.LumioSize
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.StatusBanner
import com.app.lumio.owner.R
import com.app.lumio.designsystem.R as DesignR

/** From this window height the large illustration, the value rows and the offline banner all fit. */
private val TallWindow = 800.dp

/** Below this window height, a phone in landscape, an illustration would leave no room for the text. */
private val ShortWindow = 480.dp

private val SmallIllustrationHeight = 120.dp

@Composable
fun WelcomeScreen(online: Boolean, onSignIn: () -> Unit) {
    val windowHeight = LocalWindowInfo.current.containerDpSize.height
    Column(
        Modifier
            .fillMaxSize()
            .background(LumioColors.bgSelected)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
    ) {
        Hero(windowHeight)
        Column(
            modifier = Modifier
                .weight(1f)
                .background(
                    LumioColors.bgSurface,
                    RoundedCornerShape(topStart = LumioRadius.radius24, topEnd = LumioRadius.radius24),
                )
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LumioSpace.space16),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Pitch(showValues = online || windowHeight >= TallWindow)
            Actions(online, onSignIn)
        }
    }
}

@Composable
private fun Hero(windowHeight: Dp) {
    val illustrated = windowHeight >= ShortWindow
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(
                start = LumioSpace.space16,
                top = LumioSpace.space8,
                end = LumioSpace.space16,
                bottom = if (illustrated) LumioSpace.space0 else LumioSpace.space16,
            ),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space8),
    ) {
        Brand()
        if (illustrated) {
            Image(
                painter = painterResource(DesignR.drawable.illustration_owner_login),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .then(if (windowHeight < TallWindow) Modifier.height(SmallIllustrationHeight) else Modifier),
            )
        }
    }
}

@Composable
private fun Brand() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(DesignR.drawable.logo_32),
            contentDescription = null,
            modifier = Modifier.size(LumioSpace.space40),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
            Text(
                text = stringResource(R.string.app_name),
                modifier = Modifier.alignByBaseline(),
                color = LumioColors.textBrand,
                style = LumioTypography.headline,
            )
            Text(
                text = stringResource(R.string.app_mode),
                modifier = Modifier.alignByBaseline(),
                color = LumioColors.textSecondary,
                style = LumioTypography.bodyM,
            )
        }
    }
}

/** The bottom padding keeps the actions off the text when the sheet scrolls. */
@Composable
private fun Pitch(showValues: Boolean) {
    Column(
        modifier = Modifier.padding(vertical = LumioSpace.space24),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space24),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
            Text(
                text = stringResource(R.string.welcome_title),
                modifier = Modifier.semantics { heading() },
                style = LumioTypography.headline,
            )
            Text(
                text = stringResource(R.string.welcome_body),
                color = LumioColors.textSecondary,
                style = LumioTypography.bodyM,
            )
        }
        if (showValues) {
            Column(verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
                Value(DesignR.drawable.ic_receipt, stringResource(R.string.welcome_sales))
                Value(DesignR.drawable.ic_storefront, stringResource(R.string.welcome_outlets))
                Value(DesignR.drawable.ic_clock_counter_clockwise, stringResource(R.string.welcome_history))
            }
        }
    }
}

@Composable
private fun Value(@DrawableRes icon: Int, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(LumioSpace.space32)
                .background(LumioColors.bgSelected, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(LumioSize.icon20),
                tint = LumioColors.textBrand,
            )
        }
        Text(text, style = LumioTypography.bodyM)
    }
}

@Composable
private fun Actions(online: Boolean, onSignIn: () -> Unit) {
    Column(
        modifier = Modifier.padding(bottom = LumioSpace.space12),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space12),
    ) {
        if (!online) {
            StatusBanner(
                message = stringResource(R.string.sign_in_no_connection),
                icon = painterResource(DesignR.drawable.ic_wifi_slash),
            )
        }
        Button(
            label = stringResource(R.string.welcome_sign_in),
            onClick = onSignIn,
            modifier = Modifier.fillMaxWidth(),
            enabled = online,
        )
        Text(
            text = stringResource(R.string.sign_in_no_account),
            modifier = Modifier.fillMaxWidth(),
            color = LumioColors.textSecondary,
            textAlign = TextAlign.Center,
            style = LumioTypography.caption,
        )
    }
}
