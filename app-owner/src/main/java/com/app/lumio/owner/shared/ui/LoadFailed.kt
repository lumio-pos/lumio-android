package com.app.lumio.owner.shared.ui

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.Button
import com.app.lumio.designsystem.ButtonSize
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.owner.R
import com.app.lumio.designsystem.R as DesignR

/** Below this window height the illustration is smaller, so that the button stays in view. */
private val TallWindow = 700.dp

/** Takes the place of content that never arrived. The page around it scrolls and has the side margin. */
@Composable
fun LoadFailed(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val tall = LocalWindowInfo.current.containerDpSize.height >= TallWindow
    Column(
        modifier = modifier.fillMaxWidth().padding(top = LumioSpace.space24),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space24),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(LumioSpace.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(DesignR.drawable.illustration_something_went_wrong),
                contentDescription = null,
                modifier = Modifier.size(if (tall) 160.dp else 112.dp),
            )
            Message(stringResource(R.string.load_failed_title), stringResource(R.string.load_failed_body))
        }
        Button(
            label = stringResource(R.string.try_again),
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth(),
            size = ButtonSize.Large,
        )
    }
}
