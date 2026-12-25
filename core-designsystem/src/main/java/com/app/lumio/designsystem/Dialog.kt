package com.app.lumio.designsystem

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog as WindowDialog

enum class DialogType(internal val confirmVariant: ButtonVariant) {
    Default(ButtonVariant.Primary),
    Danger(ButtonVariant.Danger),
}

/**
 * Asks before an action, on top of the screen. [DialogType.Danger] is only for actions that cannot be undone.
 * The caller shows it while its own state says so.
 *
 * [onDismiss] runs on the cancel button, on back and on a tap outside. Without a [cancelLabel] there is no
 * cancel button, and the other two still work. A tap outside counts only when the dialog has been open for the
 * time of a double tap, because the second tap on the button that opened it would close it at once.
 *
 * While [loading], nothing confirms or cancels, because the action has started and closing would hide its
 * result. The caller ends the loading when the action succeeds and when it fails.
 */
@Composable
fun Dialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    type: DialogType = DialogType.Default,
    cancelLabel: String? = null,
    loading: Boolean = false,
) {
    WindowDialog(
        onDismissRequest = onDismiss,
        // The dim of the system is always black, so the scrim is drawn here. It fills the window, which
        // leaves no outside for the system to detect a tap on.
        properties = DialogProperties(
            dismissOnBackPress = !loading,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            scrimAlpha = 0f,
        ),
    ) {
        val openedAt = remember { SystemClock.uptimeMillis() }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(LumioColors.overlayScrim)
                    // Not `clickable`, which TalkBack would read as a button without a name.
                    .pointerInput(loading, onDismiss) {
                        awaitEachGesture {
                            // The time of the touch itself, because a busy phone handles it later.
                            val openFor = awaitFirstDown().uptimeMillis - openedAt
                            val isTap = waitForUpOrCancellation() != null
                            if (isTap && !loading && openFor >= viewConfiguration.doubleTapTimeoutMillis) onDismiss()
                        }
                    },
            )
            DialogCard(
                title = title,
                body = body,
                confirmLabel = confirmLabel,
                onConfirm = onConfirm,
                onDismiss = onDismiss,
                modifier = Modifier.safeDrawingPadding().padding(LumioSpace.space24),
                type = type,
                cancelLabel = cancelLabel,
                loading = loading,
            )
        }
    }
}

/** The dialog without its window, for previews and tests. */
@Composable
internal fun DialogCard(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    type: DialogType = DialogType.Default,
    cancelLabel: String? = null,
    loading: Boolean = false,
) {
    val shape = RoundedCornerShape(LumioRadius.radius24)
    Surface(
        modifier = modifier
            .widthIn(max = 400.dp)
            .fillMaxWidth()
            .dropShadows(shape, LumioElevation.overlay),
        shape = shape,
        color = LumioColors.bgSurface,
    ) {
        // The buttons scroll too, so a large font on a low screen still reaches them.
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(LumioSpace.space24),
            verticalArrangement = Arrangement.spacedBy(LumioSpace.space24),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    color = LumioColors.textPrimary,
                    style = LumioTypography.titleL,
                )
                Text(text = body, color = LumioColors.textSecondary, style = LumioTypography.bodyL)
            }
            DialogActions(loading) {
                if (cancelLabel != null) {
                    Button(cancelLabel, onDismiss, variant = ButtonVariant.Secondary, enabled = !loading)
                }
                Button(confirmLabel, onConfirm, variant = type.confirmVariant, loading = loading)
            }
        }
    }
}

/**
 * Two equal halves, or one button below the other when a word of a label is too long for its half. The last
 * button is the one that loads. Its spinner always counts, so nothing moves when the loading starts.
 */
@Composable
private fun DialogActions(loading: Boolean, content: @Composable () -> Unit) {
    Layout(content) { buttons, constraints ->
        val gap = LumioSpace.space12.roundToPx()
        val half = (constraints.maxWidth - gap) / 2
        val spinner = if (loading) 0 else (ButtonSize.Medium.iconSize + LumioSpace.space8).roundToPx()
        fun spaceFor(button: IntrinsicMeasurable) = if (button == buttons.last()) spinner else 0
        val sideBySide = buttons.size == 2 &&
            buttons.all { it.minIntrinsicWidth(Constraints.Infinity) + spaceFor(it) <= half }
        val width = if (sideBySide) half else constraints.maxWidth
        // The same height for both, also when only one label takes two lines.
        val height = buttons.maxOf { it.minIntrinsicHeight(width - spaceFor(it)) }
        val placeables = buttons.map { it.measure(Constraints(width, width, minHeight = height)) }
        val totalHeight =
            if (sideBySide) placeables.maxOf { it.height } else placeables.sumOf { it.height } + gap * (placeables.size - 1)
        layout(constraints.maxWidth, totalHeight) {
            var x = 0
            var y = 0
            for (button in placeables) {
                button.placeRelative(x, y)
                if (sideBySide) x += button.width + gap else y += button.height + gap
            }
        }
    }
}

@Preview(name = "Font 100%", showBackground = true, widthDp = 360)
@Preview(name = "Font 200%", showBackground = true, widthDp = 360, fontScale = 2f)
@Composable
private fun DialogPreview() {
    Column(Modifier.padding(LumioSpace.space24), Arrangement.spacedBy(LumioSpace.space48)) {
        for (type in DialogType.entries) {
            DialogCardPreview(type, cancelLabel = "Batal")
            DialogCardPreview(type, cancelLabel = null)
        }
        DialogCardPreview(DialogType.Default, cancelLabel = "Batal", loading = true)
    }
}

@Composable
private fun DialogCardPreview(type: DialogType, cancelLabel: String?, loading: Boolean = false) {
    DialogCard(
        title = "Judul dialog",
        body = "Penjelasan singkat tentang apa yang akan terjadi.",
        confirmLabel = if (type == DialogType.Danger) "Hapus" else "Lanjutkan",
        onConfirm = {},
        onDismiss = {},
        type = type,
        cancelLabel = cancelLabel,
        loading = loading,
    )
}
