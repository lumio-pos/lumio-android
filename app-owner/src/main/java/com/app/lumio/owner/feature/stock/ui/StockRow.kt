package com.app.lumio.owner.feature.stock.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.lumio.designsystem.Badge
import com.app.lumio.designsystem.BadgeTone
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.model.formatQuantity
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.stock.domain.StockBadge
import com.app.lumio.owner.feature.stock.domain.StockItem
import com.app.lumio.owner.shared.ui.CardRow
import com.app.lumio.owner.shared.ui.IconChip
import com.app.lumio.owner.shared.ui.NameAndValue
import com.app.lumio.owner.shared.ui.SkeletonBlock
import com.app.lumio.owner.shared.ui.cardSlice
import com.app.lumio.designsystem.R as DesignR

/** One item in the card of its outlet. Each row is its own item of the list and draws its part of the card. */
@Composable
internal fun StockRow(item: StockItem, first: Boolean, last: Boolean) {
    val look = item.badge?.look
    CardRow(
        divided = !first,
        modifier = Modifier.cardSlice(first, last).semantics(mergeDescendants = true) {},
        chip = {
            IconChip(
                fill = look?.fill ?: LumioColors.bgSubtle,
                icon = look?.icon ?: DesignR.drawable.ic_package,
                tint = look?.tint ?: LumioColors.textSecondary,
            )
        },
    ) {
        NameAndValue(
            name = { Text(item.name, style = LumioTypography.titleS) },
            value = { Text(quantityText(item.onHand, item.unit), style = LumioTypography.titleS) },
        )
        if (look == null) {
            Threshold(item)
        } else {
            NameAndValue(
                name = { Threshold(item) },
                value = { Badge(stringResource(look.label), tone = look.tone) },
                verticalAlignment = Alignment.CenterVertically,
            )
        }
    }
}

@Composable
private fun Threshold(item: StockItem) {
    Text(
        text = item.threshold?.let { stringResource(R.string.stock_threshold, quantityText(it, item.unit)) }
            ?: stringResource(R.string.stock_threshold_missing),
        color = LumioColors.textSecondary,
        style = LumioTypography.caption,
    )
}

/** Without a [unit] the number stands alone, and [trimEnd] takes the space after it away. */
private fun quantityText(quantity: String, unit: String?): String =
    formatQuantity(quantity, unit.orEmpty()).trimEnd()

/** The place of a [StockRow] that is still loading, with the widths of its two lines. */
@Composable
internal fun StockRowSkeleton(name: Dp, onHand: Dp, first: Boolean, last: Boolean) {
    CardRow(
        divided = !first,
        modifier = Modifier.cardSlice(first, last),
        chip = { IconChip(LumioColors.bgSubtle) },
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = LumioSpace.space2), Arrangement.SpaceBetween) {
            SkeletonBlock(name, LumioSpace.space16)
            SkeletonBlock(onHand, LumioSpace.space16)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            SkeletonBlock(72.dp, LumioSpace.space12)
            SkeletonBlock(72.dp, LumioSpace.space24)
        }
    }
}

internal class BadgeLook(
    @StringRes val label: Int,
    val tone: BadgeTone,
    @DrawableRes val icon: Int,
    val fill: Color,
    val tint: Color,
)

internal val StockBadge.look: BadgeLook
    get() = when (this) {
        StockBadge.Minus -> errorLook(R.string.stock_minus)
        StockBadge.Empty -> errorLook(R.string.stock_empty)
        StockBadge.Low -> BadgeLook(
            label = R.string.stock_low,
            tone = BadgeTone.Warning,
            icon = DesignR.drawable.ic_warning,
            fill = LumioColors.statusWarningBg,
            tint = LumioColors.statusWarningFg,
        )
    }

private fun errorLook(@StringRes label: Int) = BadgeLook(
    label = label,
    tone = BadgeTone.Error,
    icon = DesignR.drawable.ic_warning_circle,
    fill = LumioColors.statusErrorBg,
    tint = LumioColors.statusErrorFg,
)
