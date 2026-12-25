package com.app.lumio.owner.feature.signin.ui

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.app.lumio.designsystem.Button
import com.app.lumio.designsystem.IconButton
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioRadius
import com.app.lumio.designsystem.LumioSize
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.StatusBanner
import com.app.lumio.designsystem.StatusBannerTone
import com.app.lumio.designsystem.TextField
import com.app.lumio.designsystem.collectIsVisiblyPressedAsState
import com.app.lumio.designsystem.focusRing
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.signin.domain.SignInResult
import kotlin.math.ceil
import kotlin.time.DurationUnit
import com.app.lumio.designsystem.R as DesignR

private const val FORGOT_PASSWORD_URL = "https://app.lumiopos.com/forgot-password"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SignInScreen(viewModel: SignInViewModel, online: Boolean, onBack: () -> Unit) {
    val scroll = rememberScrollState()
    val typing = WindowInsets.isImeVisible
    SecureWindow()
    Column(
        Modifier
            .fillMaxSize()
            .background(LumioColors.bgSelected)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
    ) {
        // Below 480 dp, a phone in landscape, the brand and a field do not both fit above the keyboard.
        if (!typing || LocalWindowInfo.current.containerDpSize.height >= 480.dp) Brand(onBack)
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
                .verticalScroll(scroll)
                .padding(horizontal = LumioSpace.space16),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Form(viewModel, online, typing, overflow = scroll.maxValue)
            if (!typing) {
                Text(
                    text = stringResource(R.string.sign_in_no_account),
                    modifier = Modifier.fillMaxWidth(),
                    color = LumioColors.textSecondary,
                    textAlign = TextAlign.Center,
                    style = LumioTypography.caption,
                )
            }
        }
    }
}

/** Keeps the email and the password out of screenshots, recordings and the list of recent apps. */
@Composable
private fun SecureWindow() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

@Composable
private fun Brand(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = LumioSpace.space8)
            .padding(top = LumioSpace.space8, bottom = LumioSpace.space16)
            .heightIn(min = LumioSize.control48),
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(painterResource(DesignR.drawable.ic_arrow_left), stringResource(DesignR.string.top_bar_back), onBack)
        Image(
            painter = painterResource(DesignR.drawable.logo_32),
            contentDescription = null,
            modifier = Modifier.padding(end = LumioSpace.space4),
        )
        Text(stringResource(R.string.app_name), color = LumioColors.textBrand, style = LumioTypography.titleL)
        Text(
            text = stringResource(R.string.app_mode),
            color = LumioColors.textSecondary,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            style = LumioTypography.bodyM,
        )
    }
}

/** [overflow] is the height of what does not fit on the screen. It changes with the keyboard and with each message. */
@Composable
private fun Form(viewModel: SignInViewModel, online: Boolean, typing: Boolean, overflow: Int) {
    val state = viewModel.state
    val offline = !online || state.failure == SignInResult.NoConnection
    var noBrowser by remember(online) { mutableStateOf(false) }
    val failureView = remember { BringIntoViewRequester() }
    val noticeView = remember { BringIntoViewRequester() }
    // The phone itself says that it is offline, and the failure would outlast the return of the connection.
    LaunchedEffect(online, state.failure) { if (!online) viewModel.forgetMissingConnection() }
    LaunchedEffect(typing, overflow, state.failure, offline, noBrowser) {
        if (!typing) {
            // A requester whose banner is not shown does nothing.
            failureView.bringIntoView()
            noticeView.bringIntoView()
        }
    }
    Column(
        modifier = Modifier.padding(vertical = LumioSpace.space24),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space24),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
            Text(
                text = stringResource(R.string.sign_in_title),
                modifier = Modifier.semantics { heading() },
                style = LumioTypography.headline,
            )
            Text(
                text = stringResource(R.string.sign_in_body),
                color = LumioColors.textSecondary,
                style = LumioTypography.bodyM,
            )
        }
        if (state.sessionEnded) {
            StatusBanner(stringResource(R.string.sign_in_session_ended), tone = StatusBannerTone.Warning)
        }
        FailureBanner(state.failure, Modifier.bringIntoViewRequester(failureView))
        Fields(viewModel, online, typing, overflow, onNoBrowser = { noBrowser = it })
        if (offline) {
            StatusBanner(
                message = stringResource(R.string.sign_in_no_connection),
                modifier = Modifier.bringIntoViewRequester(noticeView),
                icon = painterResource(DesignR.drawable.ic_wifi_slash),
            )
        } else if (noBrowser) {
            StatusBanner(stringResource(R.string.sign_in_no_browser), Modifier.bringIntoViewRequester(noticeView))
        }
    }
}

/** Every failure but a missing connection, which has its banner under the form. */
@Composable
private fun FailureBanner(failure: SignInResult.Failure?, modifier: Modifier) {
    when (failure) {
        null, SignInResult.NoConnection -> Unit
        SignInResult.Refused ->
            StatusBanner(stringResource(R.string.sign_in_refused), modifier, StatusBannerTone.Error)
        is SignInResult.TooManyAttempts -> StatusBanner(
            message = stringResource(
                R.string.sign_in_too_many_attempts,
                ceil(failure.retryAfter.toDouble(DurationUnit.MINUTES)).toInt(),
            ),
            modifier = modifier,
            tone = StatusBannerTone.Warning,
            title = stringResource(R.string.sign_in_too_many_attempts_title),
        )
        SignInResult.NoAnswer ->
            StatusBanner(stringResource(R.string.sign_in_no_answer), modifier, StatusBannerTone.Error)
    }
}

@Composable
private fun Fields(
    viewModel: SignInViewModel,
    online: Boolean,
    typing: Boolean,
    overflow: Int,
    onNoBrowser: (Boolean) -> Unit,
) {
    val loading = viewModel.state.loading
    val email = remember { FieldRequesters() }
    val password = remember { FieldRequesters() }
    val all = remember { BringIntoViewRequester() }
    var allSize by remember { mutableStateOf(IntSize.Zero) }
    val button = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf<FieldRequesters?>(null) }
    val gap = with(LocalDensity.current) { LumioSpace.space8.toPx() }
    LaunchedEffect(typing, overflow, focused) {
        if (typing) {
            // The keyboard may cover them. What matters most comes last, for when not all of it fits.
            // This one stops at the top of the email field when the link does not fit under it.
            all.bringIntoView(allSize.toSize().let { Rect(0f, -gap, it.width, it.height) })
            button.bringIntoView()
            focused?.view?.bringIntoView()
        }
    }
    val keyboard = LocalSoftwareKeyboardController.current
    fun submit() {
        onNoBrowser(false)
        // The keyboard can submit while the button is disabled, and it covers the banner that says why.
        if (!online) {
            keyboard?.hide()
            return
        }
        viewModel.signIn()
        when {
            viewModel.emailInvalid -> email.focus.requestFocus()
            viewModel.passwordMissing -> password.focus.requestFocus()
            // Without a connection the answer comes at once, and the keyboard would cover it.
            else -> keyboard?.hide()
        }
    }
    val uriHandler = LocalUriHandler.current
    fun openForgotPassword() {
        // Its banner has the place of the one about the browser.
        viewModel.forgetMissingConnection()
        val opened = try {
            uriHandler.openUri(FORGOT_PASSWORD_URL)
            true
        } catch (_: IllegalArgumentException) {
            // No app on the phone opens a web address.
            keyboard?.hide()
            false
        }
        onNoBrowser(!opened)
    }
    Column(
        modifier = Modifier
            .bringIntoViewRequester(all)
            .onSizeChanged { allSize = it },
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space16),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
            TextField(
                state = viewModel.email,
                label = stringResource(R.string.sign_in_email),
                modifier = Modifier
                    .bringIntoViewRequester(email.view)
                    .focusRequester(email.focus)
                    .onFocusChanged { if (it.isFocused) focused = email },
                enabled = !loading,
                placeholder = stringResource(R.string.sign_in_email_placeholder),
                error = if (viewModel.emailInvalid) stringResource(R.string.sign_in_email_invalid) else null,
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
            )
            TextField(
                state = viewModel.password,
                label = stringResource(R.string.sign_in_password),
                modifier = Modifier
                    .bringIntoViewRequester(password.view)
                    .focusRequester(password.focus)
                    .onFocusChanged { if (it.isFocused) focused = password },
                enabled = !loading,
                placeholder = stringResource(R.string.sign_in_password_placeholder),
                error = if (viewModel.passwordMissing) stringResource(R.string.sign_in_password_missing) else null,
                password = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = { submit() },
                passwordToggle = true,
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(LumioSpace.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Button(
                label = stringResource(R.string.sign_in_submit),
                onClick = ::submit,
                modifier = Modifier
                    .bringIntoViewRequester(button)
                    .fillMaxWidth(),
                // A disabled button drops the keyboard focus, so a connection lost during a sign-in waits.
                enabled = online || loading,
                loading = loading,
            )
            ForgotPasswordLink(onClick = ::openForgotPassword, enabled = online && !loading)
        }
    }
}

@Composable
private fun ForgotPasswordLink(onClick: () -> Unit, enabled: Boolean) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsVisiblyPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    Box(
        modifier = Modifier
            .focusRing(visible = focused)
            .background(
                color = if (enabled && pressed) LumioColors.actionNeutralPressed else Color.Transparent,
                shape = RoundedCornerShape(LumioRadius.radius12),
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = LumioSize.control48)
            .padding(horizontal = LumioSpace.space20),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.sign_in_forgot_password),
            color = if (enabled) LumioColors.textBrand else LumioColors.textDisabled,
            textAlign = TextAlign.Center,
            style = LumioTypography.label,
        )
    }
}

private class FieldRequesters {
    val view = BringIntoViewRequester()
    val focus = FocusRequester()
}
