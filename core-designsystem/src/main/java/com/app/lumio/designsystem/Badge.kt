package com.app.lumio.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview

enum class BadgeTone(internal val fill: Color, internal val content: Color, internal val icon: Int?) {
    Neutral(LumioColors.bgSubtle, LumioColors.textSecondary, null),
    Success(LumioColors.statusSuccessBg, LumioColors.statusSuccessFg, R.drawable.ic_check_circle),
    Warning(LumioColors.statusWarningBg, LumioColors.statusWarningFg, R.drawable.ic_warning),
    Error(LumioColors.statusErrorBg, LumioColors.statusErrorFg, R.drawable.ic_x_circle),
}

/** Marks the status of one item in one or two words. It cannot be pressed. */
@Composable
fun Badge(
    label: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.Neutral,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(LumioRadius.radiusFull),
        color = tone.fill,
        contentColor = tone.content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = LumioSpace.space8, vertical = LumioSpace.space4),
            horizontalArrangement = Arrangement.spacedBy(LumioSpace.space4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tone.icon?.let {
                Icon(
                    painter = painterResource(it),
                    contentDescription = null,
                    modifier = Modifier.size(LumioSize.icon16),
                )
            }
            Text(text = label, style = LumioTypography.caption)
        }
    }
}

@Preview(name = "Font 100%", showBackground = true)
@Preview(name = "Font 200%", showBackground = true, fontScale = 2f)
@Composable
private fun BadgePreview() {
    Column(Modifier.padding(LumioSpace.space16), Arrangement.spacedBy(LumioSpace.space8)) {
        Badge("Draf")
        Badge("Lunas", tone = BadgeTone.Success)
        Badge("Stok menipis", tone = BadgeTone.Warning)
        Badge("Dibatalkan", tone = BadgeTone.Error)
    }
}
