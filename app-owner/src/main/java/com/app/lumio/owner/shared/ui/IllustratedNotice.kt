package com.app.lumio.owner.shared.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.LumioSpace

/** Below this window height the illustration is smaller, so that what follows it stays in view. */
private val TallWindow = 700.dp

/** Takes the place of content that is not there. The page around it scrolls and has the side margin. */
@Composable
fun IllustratedNotice(
    @DrawableRes illustration: Int,
    title: String,
    body: String?,
    modifier: Modifier = Modifier,
) {
    val tall = LocalWindowInfo.current.containerDpSize.height >= TallWindow
    Column(
        modifier = modifier.fillMaxWidth().padding(top = LumioSpace.space24),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(illustration),
            contentDescription = null,
            modifier = Modifier.size(if (tall) 160.dp else 112.dp),
        )
        Message(title, body)
    }
}
