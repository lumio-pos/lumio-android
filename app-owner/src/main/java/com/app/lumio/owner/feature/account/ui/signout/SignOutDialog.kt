package com.app.lumio.owner.feature.account.ui.signout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.res.stringResource
import com.app.lumio.designsystem.Dialog
import com.app.lumio.owner.R

/** Asks before the sign-out, and says why it failed. */
@Composable
fun SignOutDialog(state: SignOutState, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    // TalkBack reads a new window, but says nothing when an open one changes or the same failure comes again.
    key(state.failures) {
        Dialog(
            title = stringResource(
                when (state.step) {
                    SignOutStep.Confirm -> R.string.sign_out_title
                    SignOutStep.Offline, SignOutStep.NoAnswer -> R.string.sign_out_failed_title
                },
            ),
            body = stringResource(
                when (state.step) {
                    SignOutStep.Confirm -> R.string.sign_out_body
                    SignOutStep.Offline -> R.string.sign_out_offline_body
                    SignOutStep.NoAnswer -> R.string.sign_out_no_answer_body
                },
            ),
            confirmLabel = stringResource(
                when (state.step) {
                    SignOutStep.Confirm -> R.string.sign_out
                    SignOutStep.Offline, SignOutStep.NoAnswer -> R.string.try_again
                },
            ),
            onConfirm = onConfirm,
            onDismiss = onDismiss,
            cancelLabel = stringResource(R.string.sign_out_cancel),
            loading = state.loading,
        )
    }
}
