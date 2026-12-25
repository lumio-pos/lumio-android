package com.app.lumio.owner.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import com.app.lumio.designsystem.LumioSpace

/** A card of rows under its head. */
@Composable
fun CardSection(title: String, note: String?, modifier: Modifier = Modifier, rows: @Composable ColumnScope.() -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LumioSpace.space8)) {
        // The note alone, often a count, says nothing to TalkBack.
        SectionHead(title, note, Modifier.semantics(mergeDescendants = true) {})
        CardOfRows(rows)
    }
}

/** The card alone, for a page whose title says what the rows are. */
@Composable
fun CardOfRows(rows: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.card().padding(LumioSpace.space4),
        verticalArrangement = Arrangement.spacedBy(LumioSpace.space4),
        content = rows,
    )
}
