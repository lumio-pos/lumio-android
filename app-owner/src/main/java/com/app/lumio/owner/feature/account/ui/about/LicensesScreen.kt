package com.app.lumio.owner.feature.account.ui.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.TopBar
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.account.data.License
import com.app.lumio.owner.shared.ui.cardSlice

/** The page is empty while [licenses] are null, which lasts a moment. */
@Composable
fun LicensesScreen(licenses: List<License>?, onBack: () -> Unit, contentPadding: PaddingValues) {
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.about_licenses), onBack = onBack)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = contentPadding + PaddingValues(vertical = LumioSpace.space16),
        ) {
            licenses?.forEachIndexed { index, license -> license(license, first = index == 0) }
        }
    }
}

/** One card. Each name and paragraph is an item of its own, because a licence can have more than a hundred. */
private fun LazyListScope.license(license: License, first: Boolean) {
    item {
        Head(
            text = stringResource(R.string.about_licenses_parts),
            space = LumioSpace.space12,
            modifier = Modifier
                .padding(top = if (first) LumioSpace.space0 else LumioSpace.space12)
                .cardSlice(first = true, last = false),
        )
    }
    items(license.parts.size) {
        Text(
            text = license.parts[it],
            modifier = Modifier.cardSlice(first = false, last = false).then(Sides),
            style = LumioTypography.bodyM,
        )
    }
    item {
        Head(
            text = stringResource(R.string.about_licenses_text),
            space = LumioSpace.space8,
            modifier = Modifier.cardSlice(first = false, last = false),
        )
    }
    itemsIndexed(license.paragraphs) { index, paragraph ->
        val last = index == license.paragraphs.lastIndex
        Text(
            text = paragraph,
            modifier = Modifier
                .cardSlice(first = false, last = last)
                .then(Sides)
                .padding(
                    top = if (index == 0) LumioSpace.space0 else LumioSpace.space4,
                    bottom = if (last) LumioSpace.space12 else LumioSpace.space0,
                ),
            color = LumioColors.textSecondary,
            style = LumioTypography.bodyM,
        )
    }
}

/** With the padding of a slice, the text of a card stands 16 from its edges. */
private val Sides = Modifier.padding(horizontal = LumioSpace.space12)

/** [space] is above the text, inside the slice of the card. */
@Composable
private fun Head(text: String, space: Dp, modifier: Modifier) {
    Text(
        text = text,
        modifier = modifier
            .then(Sides)
            .padding(top = space)
            .semantics { heading() },
        style = LumioTypography.titleS,
    )
}
