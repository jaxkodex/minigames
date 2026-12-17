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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import pe.net.libre.minigames.sinkingmine.R
import kotlin.math.roundToInt

/** Every bitmap the game draws, decoded once. [load] turns a drawable id into its bitmap. */
@Immutable
class Sprites(load: (Int) -> ImageBitmap) {
    val idle = load(R.drawable.moth_idle)
    val run = load(R.drawable.moth_run)
    val jump = load(R.drawable.moth_jump)
    val wallSlide = load(R.drawable.moth_wall_slide)
    val dash = load(R.drawable.moth_dash)
    val flipped = load(R.drawable.moth_flipped)
    val dead = load(R.drawable.moth_dead)
    val platform = load(R.drawable.platform_trim)
    val wall = load(R.drawable.wall_tile)
    val hazard = load(R.drawable.hazard_trim)
    val bg = load(R.drawable.bg_shaft)
    val bgFlipped = load(R.drawable.bg_shaft_flipped)
    val iconJump = load(R.drawable.icon_jump)
    val iconGhost = load(R.drawable.icon_ghost)
    val iconFlip = load(R.drawable.icon_flip)
    val iconPause = load(R.drawable.icon_pause)
    val iconDash = load(R.drawable.icon_dash)
    val dashStreak = load(R.drawable.vfx_dash_streak)
    val dustPuff = load(R.drawable.vfx_dust_puff)
    val flipRing = load(R.drawable.vfx_flip_ring)
    val deathShards = load(R.drawable.vfx_death_shards)
    val sparkle = load(R.drawable.vfx_pickup_sparkle)
    val swirl = load(R.drawable.vfx_spawn_swirl)
    val logo = load(R.drawable.logo_trim)
}

@Composable
fun rememberSprites(): Sprites {
    val resources = LocalContext.current.resources
    return remember(resources) { Sprites { ImageBitmap.imageResource(resources, it) } }
}

/** Draws [image] into the box at ([x], [y]) of [w] x [h] pixels. Mirrors [DrawScope.drawImage]'s own long list. */
@Suppress("LongParameterList")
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
