package com.app.lumio.owner.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.app.lumio.designsystem.Button
import com.app.lumio.designsystem.ButtonSize
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.owner.R
import com.app.lumio.designsystem.R as DesignR

/** Takes the place of content that never arrived. The page around it scrolls and has the side margin. */
@Composable
fun LoadFailed(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, Arrangement.spacedBy(LumioSpace.space24)) {
        IllustratedNotice(
            illustration = DesignR.drawable.illustration_something_went_wrong,
            title = stringResource(R.string.load_failed_title),
            body = stringResource(R.string.load_failed_body),
        )
        Button(
            label = stringResource(R.string.try_again),
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth(),
            size = ButtonSize.Large,
        )
    }
}
