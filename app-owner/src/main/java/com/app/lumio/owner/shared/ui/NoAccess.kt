package com.app.lumio.owner.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography

/** Takes the place of the content that the user may not see. The page around it scrolls and has the side margin. */
@Composable
fun NoAccess(title: String, body: String?, modifier: Modifier = Modifier) {
    Message(title, body, modifier.padding(top = LumioSpace.space24))
}

@Composable
internal fun Message(title: String, body: String?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(LumioSpace.space8)) {
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth().semantics { heading() },
            textAlign = TextAlign.Center,
            style = LumioTypography.titleL,
        )
        if (body != null) {
            Text(
                text = body,
                modifier = Modifier.fillMaxWidth(),
                color = LumioColors.textSecondary,
                textAlign = TextAlign.Center,
                style = LumioTypography.bodyM,
            )
        }
    }
}
