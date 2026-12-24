package com.app.lumio.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/**
 * Every app wraps its content in this. It gives Material 3 the Lumio tokens, so what a component does not
 * set itself still looks like Lumio. Product code reads the tokens, never `MaterialTheme`.
 */
@Composable
fun LumioTheme(content: @Composable () -> Unit) {
    MaterialTheme(LumioColorScheme, LumioShapes, LumioTextStyles) {
        // Material text is pure black where no Surface is around it.
        CompositionLocalProvider(LocalContentColor provides LumioColors.textPrimary, content = content)
    }
}

internal val LumioColorScheme = lightColorScheme(
    // Material also writes links in this color, and `actionPrimary` is too light for text.
    primary = LumioColors.textBrand,
    onPrimary = LumioColors.textOnInverse,
    primaryContainer = LumioColors.bgSelected,
    onPrimaryContainer = LumioColors.textBrand,
    // The action of a Toast, which the library draws in the color of its text.
    inversePrimary = LumioColors.textOnInverse,
    secondary = LumioColors.textBrand,
    onSecondary = LumioColors.textOnInverse,
    secondaryContainer = LumioColors.bgSelected,
    onSecondaryContainer = LumioColors.textBrand,
    // Lumio has no third accent.
    tertiary = LumioColors.textBrand,
    onTertiary = LumioColors.textOnInverse,
    tertiaryContainer = LumioColors.bgSelected,
    onTertiaryContainer = LumioColors.textBrand,
    background = LumioColors.bgApp,
    onBackground = LumioColors.textPrimary,
    surface = LumioColors.bgSurface,
    onSurface = LumioColors.textPrimary,
    // Not `bgSubtle`: a Surface in this color gets `textSecondary` as its text color.
    surfaceVariant = LumioColors.bgSurface,
    onSurfaceVariant = LumioColors.textSecondary,
    // The same as the surface, so a raised surface keeps its color.
    surfaceTint = LumioColors.bgSurface,
    inverseSurface = LumioColors.bgInverse,
    inverseOnSurface = LumioColors.textOnInverse,
    error = LumioColors.actionDanger,
    onError = LumioColors.textOnDanger,
    errorContainer = LumioColors.statusErrorBg,
    onErrorContainer = LumioColors.statusErrorFg,
    outline = LumioColors.borderControl,
    outlineVariant = LumioColors.borderDefault,
    // Material replaces the alpha with its own, so a sheet still has to pass `overlayScrim` itself.
    scrim = LumioColors.overlayScrim,
    surfaceBright = LumioColors.bgSurface,
    surfaceDim = LumioColors.bgSubtle,
    // Cards, menus, bars, sheets and dialogs. The library draws all of them on the same surface.
    surfaceContainerLowest = LumioColors.bgSurface,
    surfaceContainerLow = LumioColors.bgSurface,
    surfaceContainer = LumioColors.bgSurface,
    surfaceContainerHigh = LumioColors.bgSurface,
    surfaceContainerHighest = LumioColors.bgSurface,
    primaryFixed = LumioColors.bgSelected,
    primaryFixedDim = LumioColors.bgSelected,
    onPrimaryFixed = LumioColors.textBrand,
    onPrimaryFixedVariant = LumioColors.textBrand,
    secondaryFixed = LumioColors.bgSelected,
    secondaryFixedDim = LumioColors.bgSelected,
    onSecondaryFixed = LumioColors.textBrand,
    onSecondaryFixedVariant = LumioColors.textBrand,
    tertiaryFixed = LumioColors.bgSelected,
    tertiaryFixedDim = LumioColors.bgSelected,
    onTertiaryFixed = LumioColors.textBrand,
    onTertiaryFixedVariant = LumioColors.textBrand,
)

internal val LumioShapes = Shapes(
    extraSmall = RoundedCornerShape(LumioRadius.radius12),
    small = RoundedCornerShape(LumioRadius.radius12),
    medium = RoundedCornerShape(LumioRadius.radius16),
    large = RoundedCornerShape(LumioRadius.radius16),
    largeIncreased = RoundedCornerShape(LumioRadius.radius16),
    extraLarge = RoundedCornerShape(LumioRadius.radius24),
    extraLargeIncreased = RoundedCornerShape(LumioRadius.radius24),
    extraExtraLarge = RoundedCornerShape(LumioRadius.radius24),
)

/** Lumio has one weight for each text style, so an emphasized style is the same as the plain one. */
internal val LumioTextStyles = Typography(
    displayLarge = LumioTypography.display,
    displayMedium = LumioTypography.display,
    displaySmall = LumioTypography.display,
    headlineLarge = LumioTypography.headline,
    headlineMedium = LumioTypography.headline,
    headlineSmall = LumioTypography.titleL,
    titleLarge = LumioTypography.titleL,
    titleMedium = LumioTypography.titleM,
    titleSmall = LumioTypography.titleS,
    bodyLarge = LumioTypography.bodyL,
    bodyMedium = LumioTypography.bodyM,
    bodySmall = LumioTypography.bodyM,
    labelLarge = LumioTypography.label,
    labelMedium = LumioTypography.caption,
    labelSmall = LumioTypography.caption,
    displayLargeEmphasized = LumioTypography.display,
    displayMediumEmphasized = LumioTypography.display,
    displaySmallEmphasized = LumioTypography.display,
    headlineLargeEmphasized = LumioTypography.headline,
    headlineMediumEmphasized = LumioTypography.headline,
    headlineSmallEmphasized = LumioTypography.titleL,
    titleLargeEmphasized = LumioTypography.titleL,
    titleMediumEmphasized = LumioTypography.titleM,
    titleSmallEmphasized = LumioTypography.titleS,
    bodyLargeEmphasized = LumioTypography.bodyL,
    bodyMediumEmphasized = LumioTypography.bodyM,
    bodySmallEmphasized = LumioTypography.bodyM,
    labelLargeEmphasized = LumioTypography.label,
    labelMediumEmphasized = LumioTypography.caption,
    labelSmallEmphasized = LumioTypography.caption,
)
