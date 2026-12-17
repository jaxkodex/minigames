package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import pe.net.libre.minigames.sinkingmine.R
import kotlin.math.roundToInt

/** Every bitmap the game draws, decoded once. */
@Immutable
class Sprites(
    val idle: ImageBitmap, val run: ImageBitmap, val jump: ImageBitmap, val wallSlide: ImageBitmap,
    val dash: ImageBitmap, val flipped: ImageBitmap, val dead: ImageBitmap,
    val platform: ImageBitmap, val wall: ImageBitmap, val hazard: ImageBitmap,
    val bg: ImageBitmap, val bgFlipped: ImageBitmap,
    val iconJump: ImageBitmap, val iconGhost: ImageBitmap, val iconFlip: ImageBitmap, val iconPause: ImageBitmap,
    val iconDash: ImageBitmap,
    val dashStreak: ImageBitmap, val dustPuff: ImageBitmap, val flipRing: ImageBitmap,
    val deathShards: ImageBitmap, val sparkle: ImageBitmap, val swirl: ImageBitmap,
    val logo: ImageBitmap,
)

@Composable
fun rememberSprites(): Sprites {
    val a = ImageBitmap.imageResource(R.drawable.moth_idle)
    val b = ImageBitmap.imageResource(R.drawable.moth_run)
    val c = ImageBitmap.imageResource(R.drawable.moth_jump)
    val d = ImageBitmap.imageResource(R.drawable.moth_wall_slide)
    val e = ImageBitmap.imageResource(R.drawable.moth_dash)
    val f = ImageBitmap.imageResource(R.drawable.moth_flipped)
    val g = ImageBitmap.imageResource(R.drawable.moth_dead)
    val h = ImageBitmap.imageResource(R.drawable.platform_trim)
    val i = ImageBitmap.imageResource(R.drawable.wall_tile)
    val j = ImageBitmap.imageResource(R.drawable.hazard_trim)
    val k = ImageBitmap.imageResource(R.drawable.bg_shaft)
    val l = ImageBitmap.imageResource(R.drawable.bg_shaft_flipped)
    val icons = listOf(
        R.drawable.icon_jump, R.drawable.icon_ghost, R.drawable.icon_flip, R.drawable.icon_pause, R.drawable.icon_dash,
    ).map { ImageBitmap.imageResource(it) }
    val fx = listOf(
        R.drawable.vfx_dash_streak, R.drawable.vfx_dust_puff, R.drawable.vfx_flip_ring,
        R.drawable.vfx_death_shards, R.drawable.vfx_pickup_sparkle, R.drawable.vfx_spawn_swirl,
    ).map { ImageBitmap.imageResource(it) }
    val logo = ImageBitmap.imageResource(R.drawable.logo_trim)
    return remember(a) {
        Sprites(
            a, b, c, d, e, f, g, h, i, j, k, l,
            icons[0], icons[1], icons[2], icons[3], icons[4],
            fx[0], fx[1], fx[2], fx[3], fx[4], fx[5], logo,
        )
    }
}

/** Draws [image] into the box at ([x], [y]) of [w] x [h] pixels. */
fun DrawScope.drawSprite(
    image: ImageBitmap,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    alpha: Float = 1f,
    filter: ColorFilter? = null,
    blend: BlendMode = BlendMode.SrcOver,
) = drawImage(
    image,
    srcOffset = IntOffset.Zero,
    srcSize = IntSize(image.width, image.height),
    dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
    dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
    alpha = alpha,
    colorFilter = filter,
    blendMode = blend,
    filterQuality = FilterQuality.Medium,
)

/**
 * White glyphs become [color]. Only for pictures with a transparent background (icons, poses):
 * every opaque pixel takes the color, so an effect picture would turn into a solid square.
 */
fun tint(color: Color) = ColorFilter.tint(color, BlendMode.SrcIn)

/**
 * Colors a `vfx_*` picture. Those are light on an opaque black square and drawn with
 * [BlendMode.Plus], so the tint multiplies: black stays black and only the light takes [color].
 */
fun glow(color: Color) = ColorFilter.tint(color, BlendMode.Modulate)

val Grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
