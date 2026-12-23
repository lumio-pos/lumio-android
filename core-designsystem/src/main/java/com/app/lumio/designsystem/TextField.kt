package com.app.lumio.designsystem

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class TextFieldSize(internal val height: Dp, internal val iconSize: Dp) {
    Medium(LumioSize.control48, LumioSize.icon20),
    Large(LumioSize.control56, LumioSize.icon24),
}

/**
 * A single-line field with its label always above it. It is as wide as the space it gets.
 *
 * An [error] takes the place of the [helper], and says what is wrong and how to fix it. A [password] is
 * masked on the screen and for accessibility services.
 */
@Composable
fun TextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    size: TextFieldSize = TextFieldSize.Medium,
    enabled: Boolean = true,
    placeholder: String? = null,
    helper: String? = null,
    error: String? = null,
    password: Boolean = false,
    leadingIcon: Painter? = null,
    trailingIcon: Painter? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    // The library has no field that is disabled and in error.
    val shownError = error.takeIf { enabled }
    val fieldModifier = modifier.semantics { if (shownError != null) error(shownError) }
    val textStyle = LumioTypography.bodyL.copy(
        color = if (enabled) LumioColors.textPrimary else LumioColors.textDisabled,
    )
    val secondaryColor = if (enabled) LumioColors.textSecondary else LumioColors.textDisabled
    val cursorBrush = SolidColor(LumioColors.borderFocus)
    val decorator = TextFieldDecorator { innerTextField ->
        Column(verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
            Text(
                text = label,
                color = if (enabled) LumioColors.textPrimary else LumioColors.textSecondary,
                style = LumioTypography.bodyM,
            )
            Box {
                FieldContainer(enabled, isError = shownError != null, interactionSource, Modifier.matchParentSize())
                Row(
                    modifier = Modifier
                        .heightIn(min = size.height)
                        .padding(horizontal = LumioSpace.space16),
                    horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FieldIcon(leadingIcon, size, secondaryColor)
                    Box(Modifier.weight(1f)) {
                        if (placeholder != null) Placeholder(placeholder, state, secondaryColor)
                        innerTextField()
                    }
                    FieldIcon(trailingIcon, size, secondaryColor)
                }
            }
            when {
                shownError != null -> ErrorText(shownError)
                helper != null -> Text(
                    text = helper,
                    color = secondaryColor,
                    style = LumioTypography.bodyM,
                )
            }
        }
    }

    CompositionLocalProvider(LocalTextSelectionColors provides FieldSelectionColors) {
        if (password) {
            BasicSecureTextField(
                state = state,
                // Compose 1.13 masks only what it draws, and gives accessibility services the plain text.
                modifier = fieldModifier.semantics {
                    editableText = AnnotatedString(PASSWORD_MASK.repeat(state.text.length))
                },
                enabled = enabled,
                textStyle = textStyle,
                keyboardOptions = PasswordKeyboardOptions.merge(keyboardOptions),
                onKeyboardAction = onKeyboardAction,
                interactionSource = interactionSource,
                cursorBrush = cursorBrush,
                decorator = decorator,
            )
        } else {
            BasicTextField(
                state = state,
                modifier = fieldModifier,
                enabled = enabled,
                textStyle = textStyle,
                keyboardOptions = keyboardOptions,
                onKeyboardAction = onKeyboardAction,
                lineLimits = TextFieldLineLimits.SingleLine,
                interactionSource = interactionSource,
                cursorBrush = cursorBrush,
                decorator = decorator,
            )
        }
    }
}

private const val PASSWORD_MASK = "\u2022"

/** Without these, a keyboard may suggest and remember a password when the caller sets only the action. */
private val PasswordKeyboardOptions =
    KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password)

/** The library names no selection color. Material mixes its selection from the cursor color in the same way. */
private val FieldSelectionColors = TextSelectionColors(
    handleColor = LumioColors.borderFocus,
    backgroundColor = LumioColors.borderFocus.copy(alpha = 0.4f),
)

@Composable
private fun FieldContainer(
    enabled: Boolean,
    isError: Boolean,
    interactionSource: InteractionSource,
    modifier: Modifier = Modifier,
) {
    OutlinedTextFieldDefaults.Container(
        enabled = enabled,
        isError = isError,
        interactionSource = interactionSource,
        modifier = modifier,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = LumioColors.bgSurface,
            unfocusedContainerColor = LumioColors.bgSurface,
            errorContainerColor = LumioColors.bgSurface,
            disabledContainerColor = LumioColors.bgSubtle,
            focusedBorderColor = LumioColors.borderFocus,
            unfocusedBorderColor = LumioColors.borderControl,
            errorBorderColor = LumioColors.borderError,
            disabledBorderColor = LumioColors.borderDefault,
        ),
        shape = RoundedCornerShape(LumioRadius.radius12),
        focusedBorderThickness = 2.dp,
        unfocusedBorderThickness = if (isError) 2.dp else 1.dp,
    )
}

@Composable
private fun FieldIcon(icon: Painter?, size: TextFieldSize, color: Color) {
    if (icon == null) return
    Icon(
        painter = icon,
        contentDescription = null,
        modifier = Modifier.size(size.iconSize),
        tint = color,
    )
}

/** Reads the [state] itself, so typing recomposes only the placeholder and not the whole field. */
@Composable
private fun Placeholder(text: String, state: TextFieldState, color: Color) {
    if (state.text.isNotEmpty()) return
    Text(
        text = text,
        color = color,
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        style = LumioTypography.bodyL,
    )
}

@Composable
private fun ErrorText(text: String) {
    Row(
        // The field itself carries the error, so TalkBack would read it twice.
        modifier = Modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(LumioSpace.space4),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_warning_circle),
            contentDescription = null,
            modifier = Modifier
                .padding(top = LumioSpace.space2)
                .size(LumioSize.icon16),
            tint = LumioColors.statusErrorFg,
        )
        Text(text, color = LumioColors.statusErrorFg, style = LumioTypography.bodyM)
    }
}

@Preview(name = "Font 100%", showBackground = true, widthDp = 1600)
@Preview(name = "Font 200%", showBackground = true, widthDp = 1600, fontScale = 2f)
@Composable
private fun TextFieldPreview() {
    Column(Modifier.padding(LumioSpace.space16), Arrangement.spacedBy(LumioSpace.space16)) {
        for (size in TextFieldSize.entries) {
            TextFieldStatesPreview(size, value = "")
            TextFieldStatesPreview(size, value = "kopi@lumio.id")
        }
    }
}

/** Default, Focused, Error, Disabled, a password, and Default with both icons. */
@Composable
private fun TextFieldStatesPreview(size: TextFieldSize, value: String) {
    val state = rememberTextFieldState(value)
    val icon = painterResource(R.drawable.ic_warning_circle)
    val focused = remember { FixedInteractionSource(FocusInteraction.Focus()) }
    val field = Modifier.width(240.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(LumioSpace.space24)) {
        TextField(state, "Email", field, size, placeholder = "nama@toko.id", helper = "Email akun pemilik")
        TextField(state, "Email", field, size, placeholder = "nama@toko.id", interactionSource = focused)
        TextField(state, "Email", field, size, placeholder = "nama@toko.id", error = "Email belum lengkap")
        TextField(state, "Email", field, size, enabled = false, placeholder = "nama@toko.id")
        TextField(state, "Kata sandi", field, size, placeholder = "Kata sandi", password = true)
        TextField(state, "Email", field, size, placeholder = "nama@toko.id", leadingIcon = icon, trailingIcon = icon)
    }
}
