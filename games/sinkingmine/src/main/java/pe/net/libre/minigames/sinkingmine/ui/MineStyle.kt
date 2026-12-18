package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.lerp

/**
 * What the renderer needs besides the world: the palette, the status bar height, and the colors
 * and filters derived from the palette, built once so a frame allocates none of them.
 */
class MineStyle(val palette: MinePalette, val topInset: Float) {
    /** The wall tile for spans without grip: grayscale at 0.75 brightness. */
    val plainWall: ColorFilter = ColorFilter.colorMatrix(grayMatrix(PLAIN_WALL_BRIGHTNESS))

    /**
     * The wall tile for grip spans. Null in the default palette, which draws the tile as is with its amber
     * notch lights. In the colorblind palette the tile's luminance is tinted to the grip blue, so the stone stays
     * dark and the notch lights turn blue.
     */
    val gripWall: ColorFilter? =
        if (palette.recolorsGrip) ColorFilter.colorMatrix(lumaTintMatrix(palette.grip, GRIP_WALL_GAIN)) else null

    /** A dying ghost: its grayscale shading pulled toward the hazard color. */
    val dyingGhost: ColorFilter = ColorFilter.colorMatrix(tintedGrayMatrix(palette.hazard))

    val slimeDeep: Color = lerp(palette.hazard, palette.world, SLIME_DEEP_MIX)
    val slimeDark: Color = lerp(palette.world, palette.hazard, SLIME_DARK_MIX)
    val slimeBubble: Color = lerp(palette.hazard, palette.text, BUBBLE_MIX)

    /** The pale triangles on the tide's edge during a surge. */
    val chevron: Color = lerp(palette.hazard, palette.text, CHEVRON_MIX)

    private fun grayMatrix(brightness: Float) = ColorMatrix(
        floatArrayOf(
            LUMA_R * brightness, LUMA_G * brightness, LUMA_B * brightness, 0f, 0f,
            LUMA_R * brightness, LUMA_G * brightness, LUMA_B * brightness, 0f, 0f,
            LUMA_R * brightness, LUMA_G * brightness, LUMA_B * brightness, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )

    /** Output is [color] times the source's luminance times [gain]. Dark stays dark, bright lands on [color]. */
    private fun lumaTintMatrix(color: Color, gain: Float): ColorMatrix {
        fun row(c: Float) = floatArrayOf(c * gain * LUMA_R, c * gain * LUMA_G, c * gain * LUMA_B, 0f, 0f)
        return ColorMatrix(
            row(color.red) + row(color.green) + row(color.blue) + floatArrayOf(0f, 0f, 0f, 1f, 0f),
        )
    }

    /** Output is [color] times a mix of a flat floor and the source's luminance, so the shading survives. */
    private fun tintedGrayMatrix(color: Color): ColorMatrix {
        val floor = TINT_FLOOR
        val k = 1f - floor
        fun row(c: Float) = floatArrayOf(c * k * LUMA_R, c * k * LUMA_G, c * k * LUMA_B, 0f, c * floor * BYTE)
        return ColorMatrix(
            row(color.red) + row(color.green) + row(color.blue) + floatArrayOf(0f, 0f, 0f, 1f, 0f),
        )
    }

    private companion object {
        const val PLAIN_WALL_BRIGHTNESS = 0.75f
        const val LUMA_R = 0.2126f
        const val LUMA_G = 0.7152f
        const val LUMA_B = 0.0722f
        const val GRIP_WALL_GAIN = 1.5f
        const val TINT_FLOOR = 0.35f
        const val BYTE = 255f
        const val SLIME_DEEP_MIX = 0.8f
        const val SLIME_DARK_MIX = 0.08f
        const val BUBBLE_MIX = 0.3f
        const val CHEVRON_MIX = 0.75f
    }
}
