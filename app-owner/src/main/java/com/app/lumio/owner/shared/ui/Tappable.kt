package com.app.lumio.owner.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioRadius
import com.app.lumio.designsystem.collectIsVisiblyPressedAsState

/**
 * A row or a link that fills while it is pressed. [content] draws the focus ring, because a row of a card has
 * it inside its edge and a link around it.
 */
@Composable
fun Tappable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable (focused: Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsVisiblyPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    Box(
        modifier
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
            ),
    ) {
        content(focused)
    }
}
