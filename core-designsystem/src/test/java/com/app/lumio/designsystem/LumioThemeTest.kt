package com.app.lumio.designsystem

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class LumioThemeTest {
    @Test
    fun everyColorRoleHasALumioColor() =
        assertRoles(count = 48, LumioColorScheme.values<Long>(), LumioColors.values<Long>().values)

    @Test
    fun everyTextRoleHasALumioTextStyle() =
        assertRoles(count = 30, LumioTextStyles.values<TextStyle>(), LumioTypography.values<TextStyle>().values)

    @Test
    fun everyShapeRoleHasALumioRadius() = assertRoles(
        count = 8,
        LumioShapes.values<CornerBasedShape>(),
        LumioRadius.values<Float>().values.map { RoundedCornerShape(Dp(it)) },
    )

    @Test
    fun theCornersAreThoseOfTheLibrary() {
        val fieldsAndMenus = LumioShapes.extraSmall
        val buttons = LumioShapes.small
        val cards = LumioShapes.medium
        val dialogsAndSheets = LumioShapes.extraLarge

        assertEquals(
            listOf(12.dp, 12.dp, 16.dp, 24.dp).map { RoundedCornerShape(it) },
            listOf(fieldsAndMenus, buttons, cards, dialogsAndSheets),
        )
    }

    @Test
    fun aRaisedSurfaceKeepsItsColor() {
        assertEquals(LumioColors.bgSurface, LumioColorScheme.surfaceColorAtElevation(6.dp))
    }

    @Test
    fun textOnEveryLightBackgroundIsPrimary() {
        for (background in listOf(LumioColors.bgApp, LumioColors.bgSurface, LumioColors.bgSubtle)) {
            assertEquals(LumioColors.textPrimary, LumioColorScheme.contentColorFor(background))
        }
    }

    @Test
    fun textIsReadableOnTheColorItIsMadeFor() {
        val ratios = with(LumioColorScheme) {
            mapOf(
                "primary" to contrast(onPrimary, primary),
                "link on background" to contrast(primary, background),
                "link on surface" to contrast(primary, surface),
                "primaryContainer" to contrast(onPrimaryContainer, primaryContainer),
                "secondary" to contrast(onSecondary, secondary),
                "secondaryContainer" to contrast(onSecondaryContainer, secondaryContainer),
                "tertiary" to contrast(onTertiary, tertiary),
                "tertiaryContainer" to contrast(onTertiaryContainer, tertiaryContainer),
                "background" to contrast(onBackground, background),
                "surface" to contrast(onSurface, surface),
                "surfaceVariant" to contrast(onSurfaceVariant, surfaceVariant),
                "surfaceDim" to contrast(onSurfaceVariant, surfaceDim),
                "inverseSurface" to contrast(inverseOnSurface, inverseSurface),
                "inversePrimary" to contrast(inversePrimary, inverseSurface),
                "error" to contrast(onError, error),
                "errorContainer" to contrast(onErrorContainer, errorContainer),
            )
        }

        assertEquals(emptyMap<String, Float>(), ratios.filterValues { it < WCAG_AA_TEXT })
    }

    /** The exact [count] makes a role that a new Material version adds fail here, whatever its default is. */
    private fun <T> assertRoles(count: Int, roles: Map<String, T>, lumio: Collection<T>) {
        assertEquals(count, roles.size)
        assertEquals(emptySet<String>(), roles.filterValues { it !in lumio }.keys)
    }

    private fun contrast(text: Color, background: Color): Float {
        val (dark, light) = listOf(text.luminance(), background.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    /** The public properties of type [T]. Kotlin compiles a [Color] to a `Long` and a [Dp] to a `Float`. */
    private inline fun <reified T : Any> Any.values(): Map<String, T> = javaClass.methods
        .filter { it.name.startsWith("get") && it.parameterCount == 0 }
        .mapNotNull { getter -> (getter.invoke(this) as? T)?.let { getter.name to it } }
        .toMap()

    private companion object {
        const val WCAG_AA_TEXT = 4.5f
    }
}
