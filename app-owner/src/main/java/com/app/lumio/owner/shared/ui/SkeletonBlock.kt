package com.app.lumio.owner.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioRadius

/** Stands for a text that is still loading. The padding that fills up the line of that text comes in [modifier]. */
@Composable
fun SkeletonBlock(width: Dp, height: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(width, height)
            .background(LumioColors.bgSubtle, RoundedCornerShape(LumioRadius.radiusFull)),
    )
}
