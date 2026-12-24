package com.app.lumio.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow

/** Draws a level of [LumioElevation], which has more than one shadow, behind a [shape]. */
internal fun Modifier.dropShadows(shape: Shape, shadows: List<Shadow>): Modifier =
    shadows.fold(this) { modifier, shadow -> modifier.dropShadow(shape, shadow) }
