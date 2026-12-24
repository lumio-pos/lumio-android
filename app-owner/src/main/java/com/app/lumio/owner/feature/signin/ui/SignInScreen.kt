package com.app.lumio.owner.feature.signin.ui

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.Button
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioRadius
import com.app.lumio.designsystem.LumioSize
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.StatusBanner
import com.app.lumio.designsystem.StatusBannerTone
import com.app.lumio.designsystem.TextField
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.signin.domain.SignInResult
import kotlin.math.ceil
import kotlin.time.DurationUnit
import com.app.lumio.designsystem.R as DesignR

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SignInScreen(viewModel: SignInViewModel) {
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
        if (!typing || LocalWindowInfo.current.containerDpSize.height >= 480.dp) Brand()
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
            Form(viewModel, typing, overflow = scroll.maxValue)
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
private fun Brand() {
    Row(
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(start = LumioSpace.space16, top = LumioSpace.space8, end = LumioSpace.space16, bottom = LumioSpace.space16)
            .heightIn(min = LumioSize.control48),
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(DesignR.drawable.logo_32),
            contentDescription = null,
            modifier = Modifier.padding(end = LumioSpace.space4),
        )
        Text(stringResource(R.string.app_name), color = LumioColors.textBrand, style = LumioTypography.titleL)
        Text(stringResource(R.string.app_mode), color = LumioColors.textSecondary, style = LumioTypography.bodyM)
    }
}

/** [overflow] is the height of what does not fit on the screen. It changes with the keyboard and with each message. */
@Composable
private fun Form(viewModel: SignInViewModel, typing: Boolean, overflow: Int) {
    val state = viewModel.state
    val message = remember { BringIntoViewRequester() }
    LaunchedEffect(typing, overflow, state.failure) {
        if (!typing && state.failure != null) message.bringIntoView()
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
        if (state.failure != SignInResult.NoConnection) FailureBanner(state.failure, message)
        Fields(viewModel, typing, overflow)
        if (state.failure == SignInResult.NoConnection) FailureBanner(state.failure, message)
    }
}

@Composable
private fun FailureBanner(failure: SignInResult.Failure?, requester: BringIntoViewRequester) {
    val (message, tone) = when (failure) {
        null -> return
        SignInResult.Refused -> stringResource(R.string.sign_in_refused) to StatusBannerTone.Error
        is SignInResult.TooManyAttempts -> {
            val minutes = ceil(failure.retryAfter.toDouble(DurationUnit.MINUTES)).toInt()
            stringResource(R.string.sign_in_too_many_attempts, minutes) to StatusBannerTone.Warning
        }
        SignInResult.NoConnection -> stringResource(R.string.sign_in_no_connection) to StatusBannerTone.Neutral
        SignInResult.NoAnswer -> stringResource(R.string.sign_in_no_answer) to StatusBannerTone.Error
    }
    StatusBanner(message, Modifier.bringIntoViewRequester(requester), tone)
}

@Composable
private fun Fields(viewModel: SignInViewModel, typing: Boolean, overflow: Int) {
    val loading = viewModel.state.loading
    val email = remember { FieldRequesters() }
    val password = remember { FieldRequesters() }
    val button = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf<FieldRequesters?>(null) }
    LaunchedEffect(typing, overflow, focused) {
        if (typing) {
            // The keyboard may cover them. The field comes last, because it matters more when only one fits.
            button.bringIntoView()
            focused?.view?.bringIntoView()
        }
    }
    val keyboard = LocalSoftwareKeyboardController.current
    fun submit() {
        viewModel.signIn()
        when {
            viewModel.emailInvalid -> email.focus.requestFocus()
            viewModel.passwordMissing -> password.focus.requestFocus()
            // Without a connection the answer comes at once, and the keyboard would cover it.
            else -> keyboard?.hide()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(LumioSpace.space16)) {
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
            )
        }
        Button(
            label = stringResource(R.string.sign_in_submit),
            onClick = ::submit,
            modifier = Modifier
                .bringIntoViewRequester(button)
                .padding(bottom = LumioSpace.space8)
                .fillMaxWidth(),
            loading = loading,
        )
    }
}

private class FieldRequesters {
    val view = BringIntoViewRequester()
    val focus = FocusRequester()
}
