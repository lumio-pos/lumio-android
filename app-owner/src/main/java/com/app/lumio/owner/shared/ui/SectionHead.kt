package com.app.lumio.owner.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography

/** Stands above a card. The [note] goes below the [title] when there is no room beside it. */
@Composable
fun SectionHead(title: String, note: String?, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            // The arrangement alone would let the note touch the title.
            modifier = Modifier.padding(end = LumioSpace.space8).semantics { heading() },
            style = LumioTypography.titleS,
        )
        if (note != null) Text(note, color = LumioColors.textSecondary, style = LumioTypography.caption)
    }
}
