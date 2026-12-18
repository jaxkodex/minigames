package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Every color the play screen draws, from the design tokens. One object so the colorblind pass can
 * hand the screen a different set: [Colorblind] holds the design's replacements, and the play screen
 * uses it while the Colorblind setting is on.
 */
@Immutable
data class MinePalette(
    /** world.deep. The shaft ground and the base of every HUD chip. */
    val world: Color,
    /** surface.1. Cards and rows. */
    val surface: Color,
    /** wall.normal. */
    val wall: Color,
    /** platform.fill. Anything standable. */
    val platform: Color,
    /** accent.cyan. Platform lip, Moth's lamp, primary actions. */
    val cyan: Color,
    /** grip.amber. Wall-jumpable walls. */
    val grip: Color,
    /** The color of the surge warning line. Amber by default. */
    val surge: Color,
    /** hazard.coral. */
    val hazard: Color,
    /** The stripe color on the hazard band in the colorblind set, otherwise the same as [hazard]. */
    val hazardStripe: Color,
    /** flip.violet. */
    val flip: Color,
    /** ghost.gray. */
    val ghost: Color,
    val text: Color,
    val textSecondary: Color,
    val textDisabled: Color,
    val chipBorder: Color,
    /** Outline of a spent flip pip. */
    val spent: Color,
) {
    /** True when the tide is drawn as a flat band with [hazardStripe] stripes instead of the slime picture. */
    val stripedHazard: Boolean get() = hazardStripe != hazard

    /** True in the colorblind set, where wall-jumpable walls are [grip] blue instead of the tile's amber. */
    val recolorsGrip: Boolean get() = grip != Default.grip

    companion object {
        val Default = MinePalette(
            world = Color(0xFF0A0E1F),
            surface = Color(0xFF131A33),
            wall = Color(0xFF222C55),
            platform = Color(0xFFDDE6FF),
            cyan = Color(0xFF7DF9FF),
            grip = Color(0xFFFFB547),
            surge = Color(0xFFFFB547),
            hazard = Color(0xFFFF4D6D),
            hazardStripe = Color(0xFFFF4D6D),
            flip = Color(0xFFB58CFF),
            ghost = Color(0xFF9AA3B8),
            text = Color(0xFFF2F6FF),
            textSecondary = Color(0xFFB9C4F0),
            textDisabled = Color(0xFF8E9BCB),
            chipBorder = Color(0xFF2F3B72),
            spent = Color(0xFF4A557F),
        )

        /** The design's colorblind-safe replacements. The hazard is a white band with black stripes. */
        val Colorblind = Default.copy(
            grip = Color(0xFF0072B2),
            surge = Color(0xFFE69F00),
            hazard = Color(0xFFFFFFFF),
            hazardStripe = Color(0xFF000000),
            flip = Color(0xFFCC79A7),
        )
    }
}

val LocalMinePalette = staticCompositionLocalOf { MinePalette.Default }
