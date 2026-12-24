package com.app.lumio.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * The bar at the top of a screen, with its title. [onBack] adds the back button, for a screen that was opened from
 * another one.
 *
 * The bar keeps clear of the status bar and the cutout by itself, and the status bar shows the color of the screen
 * behind it. The content below adds only the insets of the sides and the bottom.
 */
@Composable
fun TopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
        color = LumioColors.bgSurface,
        contentColor = LumioColors.textPrimary,
    ) {
        Row(
            modifier = Modifier
                // Before the insets of the sides, so that the line reaches both edges in landscape.
                .drawBehind {
                    val line = 1.dp.toPx()
                    drawRect(LumioColors.borderDefault, Offset(0f, size.height - line), Size(size.width, line))
                }
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .heightIn(min = LumioSize.control56)
                .padding(horizontal = LumioSpace.space8),
            horizontalArrangement = Arrangement.spacedBy(LumioSpace.space4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(
                    icon = painterResource(R.drawable.ic_arrow_left),
                    contentDescription = stringResource(R.string.top_bar_back),
                    onClick = onBack,
                )
            }
            Text(
                text = title,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = LumioSpace.space8)
                    .semantics { heading() },
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                style = LumioTypography.titleM,
            )
        }
    }
}

@Preview(name = "Font 100%", showBackground = true)
@Preview(name = "Font 200%", showBackground = true, fontScale = 2f)
@Composable
private fun TopBarPreview() {
    Column(Modifier.width(360.dp), Arrangement.spacedBy(LumioSpace.space16)) {
        TopBar("Transaksi")
        TopBar("Struk BTR-B-000470", onBack = {})
        TopBar("Struk BTR-B-000470 dari Toko Berkah Utama Bandung", onBack = {})
    }
}
