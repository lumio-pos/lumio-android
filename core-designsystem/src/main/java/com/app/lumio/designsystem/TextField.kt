package com.app.lumio.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

enum class TextFieldSize(internal val height: Dp, internal val iconSize: Dp) {
    Medium(LumioSize.control48, LumioSize.icon20),
    Large(LumioSize.control56, LumioSize.icon24),
}

/**
 * A single-line field with its label always above it. It is as wide as the space it gets.
 *
 * An [error] takes the place of the [helper], and says what is wrong and how to fix it. A [password] is
 * masked on the screen and for accessibility services.
 *
 * With [passwordToggle] an eye takes the place of the [trailingIcon] and shows or hides the [password].
 * Accessibility services get the masked text in both cases. The screen has to set `FLAG_SECURE` on its window,
 * because the field cannot keep a shown password out of screenshots and the recent apps.
 *
 * Without [labelVisible] the [label] is not drawn, and TalkBack still reads it.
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
    labelVisible: Boolean = true,
    passwordToggle: Boolean = false,
) {
    val hasToggle = password && passwordToggle
    // Not saveable, so a password is hidden again after a rotation. A field that was disabled starts hidden too.
    var passwordShown by remember(state, hasToggle && enabled) { mutableStateOf(false) }
    // Hidden before the first frame of the return, so nobody finds an open password on a phone left behind.
    if (hasToggle) LifecycleEventEffect(Lifecycle.Event.ON_STOP) { passwordShown = false }

    // The library has no field that is disabled and in error.
    val shownError = error.takeIf { enabled }
    val fieldModifier = modifier.semantics { if (shownError != null) error(shownError) }
    val textStyle = LumioTypography.bodyL.copy(
        color = if (enabled) LumioColors.textPrimary else LumioColors.textDisabled,
    )
    val cursorBrush = SolidColor(LumioColors.borderFocus)
    val decorator = TextFieldDecorator { innerTextField ->
        FieldFrame(
            label = label,
            labelVisible = labelVisible,
            size = size,
            enabled = enabled,
            helper = helper,
            error = shownError,
            leadingIcon = leadingIcon,
            interactionSource = interactionSource,
            trailing = {
                if (hasToggle) {
                    PasswordToggle(passwordShown, { passwordShown = !passwordShown }, size, enabled)
                } else {
                    FieldIcon(trailingIcon, size, enabled)
                }
            },
        ) {
            if (placeholder != null) Placeholder(placeholder, state, secondaryColor(enabled))
            innerTextField()
        }
    }

    CompositionLocalProvider(LocalTextSelectionColors provides FieldSelectionColors) {
        if (password) {
            BasicSecureTextField(
                state = state,
                // Compose 1.13 masks only what it draws, and gives accessibility services the plain text.
                // It also stops calling a shown password a password.
                modifier = fieldModifier.semantics {
                    password()
                    editableText = AnnotatedString(PASSWORD_MASK.repeat(state.text.length))
                },
                enabled = enabled,
                textStyle = textStyle,
                keyboardOptions = PasswordKeyboardOptions.merge(keyboardOptions),
                onKeyboardAction = onKeyboardAction,
                interactionSource = interactionSource,
                cursorBrush = cursorBrush,
                decorator = decorator,
                textObfuscationMode =
                    if (passwordShown) TextObfuscationMode.Visible else TextObfuscationMode.System,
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

/**
 * Shows a chosen [value] in the look of a [TextField]. A tap anywhere on it calls [onClick], which opens the
 * choices. TalkBack reads it as a button with its label and its value.
 */
@Composable
fun TextFieldPicker(
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: TextFieldSize = TextFieldSize.Medium,
    enabled: Boolean = true,
    error: String? = null,
    leadingIcon: Painter? = null,
    labelVisible: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val shownError = error.takeIf { enabled }
    val focused by interactionSource.collectIsFocusedAsState()
    FieldFrame(
        label = label,
        labelVisible = labelVisible,
        size = size,
        enabled = enabled,
        helper = null,
        error = shownError,
        leadingIcon = leadingIcon,
        interactionSource = interactionSource,
        trailing = {
            FieldIcon(painterResource(R.drawable.ic_caret_down), size, enabled)
        },
        modifier = modifier
            .semantics { if (shownError != null) error(shownError) }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        // The border of an error stays the same with focus, and the picker has no cursor to show it.
        focusRingVisible = focused && shownError != null,
    ) {
        Text(
            text = value,
            // With two lines of large text the field grows, and this keeps the text off its border.
            modifier = Modifier.padding(vertical = LumioSpace.space8),
            color = if (enabled) LumioColors.textPrimary else LumioColors.textDisabled,
            overflow = TextOverflow.Ellipsis,
            maxLines = if (LocalDensity.current.fontScale >= LARGE_FONT_SCALE) 2 else 1,
            style = LumioTypography.bodyL,
        )
    }
}

/** From this font scale on, a short value such as "Hari ini" no longer fits on one line of a filter. */
private const val LARGE_FONT_SCALE = 1.3f

private const val PASSWORD_MASK = "\u2022"

/** Without these, a keyboard may suggest and remember a password when the caller sets only the action. */
private val PasswordKeyboardOptions =
    KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password)

/** The library names no selection color. Material mixes its selection from the cursor color in the same way. */
private val FieldSelectionColors = TextSelectionColors(
    handleColor = LumioColors.borderFocus,
    backgroundColor = LumioColors.borderFocus.copy(alpha = 0.4f),
)

/** The label, the box with its icons, and the text under it. */
@Composable
private fun FieldFrame(
    label: String,
    labelVisible: Boolean,
    size: TextFieldSize,
    enabled: Boolean,
    helper: String?,
    error: String?,
    leadingIcon: Painter?,
    interactionSource: InteractionSource,
    trailing: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    focusRingVisible: Boolean = false,
    content: @Composable () -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
        if (labelVisible) {
            Text(
                text = label,
                color = if (enabled) LumioColors.textPrimary else LumioColors.textSecondary,
                style = LumioTypography.bodyM,
            )
        }
        Box(Modifier.focusRing(visible = focusRingVisible)) {
            FieldContainer(
                enabled = enabled,
                isError = error != null,
                interactionSource = interactionSource,
                // A content description on the field itself would replace the typed text for TalkBack.
                modifier = Modifier
                    .matchParentSize()
                    .semantics { if (!labelVisible) text = AnnotatedString(label) },
            )
            Row(
                modifier = Modifier
                    .heightIn(min = size.height)
                    .padding(horizontal = LumioSpace.space16),
                horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FieldIcon(leadingIcon, size, enabled)
                Box(Modifier.weight(1f)) { content() }
                trailing()
            }
        }
        when {
            error != null -> ErrorText(error)
            helper != null -> Text(
                text = helper,
                color = secondaryColor(enabled),
                style = LumioTypography.bodyM,
            )
        }
    }
}

@Composable
private fun PasswordToggle(shown: Boolean, onClick: () -> Unit, size: TextFieldSize, enabled: Boolean) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsVisiblyPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val focusManager = LocalFocusManager.current
    val action = stringResource(
        if (shown) R.string.text_field_hide_password else R.string.text_field_show_password,
    )
    Box(
        modifier = Modifier
            // Takes only the room of the icon, as in the library. The touch area reaches out of it.
            .size(size.iconSize)
            .requiredSize(LumioSize.control48)
            .onKeyEvent { it.stopBeforeField(focusManager) }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = action },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .focusRing(visible = focused)
                .size(LumioSize.control40)
                .background(
                    color = if (enabled && pressed) LumioColors.actionNeutralPressed else Color.Transparent,
                    shape = RoundedCornerShape(LumioRadius.radius12),
                ),
            contentAlignment = Alignment.Center,
        ) {
            FieldIcon(painterResource(R.drawable.ic_eye), size, enabled)
        }
    }
}

/**
 * The eye lies inside the text field, which would type, delete or submit with every key that the eye leaves.
 * The field would also move its cursor with the arrow keys, so they move the focus from here.
 */
private fun KeyEvent.stopBeforeField(focusManager: FocusManager): Boolean {
    if (key == Key.Tab || key == Key.Escape || nativeKeyEvent.isSystem) return false
    val direction = when (key) {
        Key.DirectionUp -> FocusDirection.Up
        Key.DirectionDown -> FocusDirection.Down
        // The field is the parent of the eye in the focus order, and a search to the left skips a parent.
        Key.DirectionLeft -> FocusDirection.Exit
        Key.DirectionRight -> FocusDirection.Right
        else -> null
    }
    if (direction != null && type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
    return true
}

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
private fun FieldIcon(icon: Painter?, size: TextFieldSize, enabled: Boolean) {
    if (icon == null) return
    Icon(
        painter = icon,
        contentDescription = null,
        modifier = Modifier.size(size.iconSize),
        tint = secondaryColor(enabled),
    )
}

private fun secondaryColor(enabled: Boolean) =
    if (enabled) LumioColors.textSecondary else LumioColors.textDisabled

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

@Preview(name = "Font 100%", showBackground = true, widthDp = 1100)
@Preview(name = "Font 200%", showBackground = true, widthDp = 1100, fontScale = 2f)
@Composable
private fun TextFieldPasswordTogglePreview() {
    Column(Modifier.padding(LumioSpace.space16), Arrangement.spacedBy(LumioSpace.space16)) {
        for (size in TextFieldSize.entries) {
            PasswordToggleStatesPreview(size, value = "", labelVisible = true)
            PasswordToggleStatesPreview(size, value = "rahasia", labelVisible = true)
            PasswordToggleStatesPreview(size, value = "rahasia", labelVisible = false)
        }
    }
}

/** Default, Focused, Error, Disabled. A tap on the eye shows the password. */
@Composable
private fun PasswordToggleStatesPreview(size: TextFieldSize, value: String, labelVisible: Boolean) {
    val state = rememberTextFieldState(value)
    val focused = remember { FixedInteractionSource(FocusInteraction.Focus()) }
    val default = remember { MutableInteractionSource() }

    @Composable
    fun Field(interactionSource: MutableInteractionSource, enabled: Boolean = true, error: String? = null) =
        TextField(
            state = state,
            label = "Kata sandi",
            modifier = Modifier.width(240.dp),
            size = size,
            enabled = enabled,
            placeholder = "Kata sandi kamu",
            error = error,
            password = true,
            interactionSource = interactionSource,
            labelVisible = labelVisible,
            passwordToggle = true,
        )
    Row(horizontalArrangement = Arrangement.spacedBy(LumioSpace.space24)) {
        Field(default)
        Field(focused)
        Field(default, error = "Kata sandi salah")
        Field(default, enabled = false)
    }
}

@Preview(name = "Font 100%", showBackground = true, widthDp = 1600)
@Preview(name = "Font 200%", showBackground = true, widthDp = 1600, fontScale = 2f)
@Composable
private fun TextFieldPickerPreview() {
    Column(Modifier.padding(LumioSpace.space16), Arrangement.spacedBy(LumioSpace.space16)) {
        for (size in TextFieldSize.entries) {
            PickerStatesPreview(size, labelVisible = true)
            PickerStatesPreview(size, labelVisible = false)
            FiltersPreview(size)
        }
    }
}

/** Default, Focused, Error, Error with focus, Disabled, and Default with an icon. */
@Composable
private fun PickerStatesPreview(size: TextFieldSize, labelVisible: Boolean) {
    val icon = painterResource(R.drawable.ic_info)
    val focused = remember { FixedInteractionSource(FocusInteraction.Focus()) }
    val field = Modifier.width(240.dp)
    val value = "Bintaro"
    val label = "Outlet"
    val error = "Pilih outlet lain"
    Row(horizontalArrangement = Arrangement.spacedBy(LumioSpace.space24)) {
        TextFieldPicker(value, label, {}, field, size, labelVisible = labelVisible)
        TextFieldPicker(value, label, {}, field, size, labelVisible = labelVisible, interactionSource = focused)
        TextFieldPicker(value, label, {}, field, size, error = error, labelVisible = labelVisible)
        TextFieldPicker(
            value, label, {}, field, size,
            error = error, labelVisible = labelVisible, interactionSource = focused,
        )
        TextFieldPicker(value, label, {}, field, size, enabled = false, labelVisible = labelVisible)
        TextFieldPicker(value, label, {}, field, size, leadingIcon = icon, labelVisible = labelVisible)
    }
}

/** The two filters of a list in their widths, a value that is too long, and a field to type in. */
@Composable
private fun FiltersPreview(size: TextFieldSize) {
    val icon = painterResource(R.drawable.ic_info)
    val filter = Modifier.width(192.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
        TextFieldPicker("Bintaro", "Outlet", {}, filter, size, leadingIcon = icon, labelVisible = false)
        TextFieldPicker("Hari ini", "Tanggal", {}, Modifier.width(128.dp), size, labelVisible = false)
        TextFieldPicker("Kopi Lumio Bintaro Sektor 9", "Outlet", {}, filter, size, labelVisible = false)
        TextField(rememberTextFieldState("kopi@lumio.id"), "Email", filter, size, labelVisible = false)
    }
}
