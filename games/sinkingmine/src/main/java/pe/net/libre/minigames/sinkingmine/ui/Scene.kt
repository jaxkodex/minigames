package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.max

/** Row of the platform art (of 126) that feet rest on, and the feet row of Moth's sprite (of 256). */
private const val SLAB_WALK_ROW = 20f
private const val MOTH_FEET_ROW = 242f
private const val MOTH_SPRITE = 256f

/** Ghosts on the menu and onboarding scenes are fainter than a Moth, like in the shaft. */
internal const val SCENE_GHOST_ALPHA = 0.3f

/** The shaft picture covering the whole canvas, anchored at the bottom, with [dim] over it. */
internal fun DrawScope.drawShaftCover(s: Sprites, dim: Color) {
    val k = max(size.width / s.bg.width, size.height / s.bg.height)
    val w = s.bg.width * k
    val h = s.bg.height * k
    drawSprite(s.bg, (size.width - w) / 2f, size.height - h, w, h)
    drawRect(dim)
}

/** A platform whose walking line is at [walkY], from [left] for [width] pixels. */
internal fun DrawScope.drawSlab(s: Sprites, left: Float, walkY: Float, width: Float) {
    val h = width * s.platform.height / s.platform.width
    drawSprite(s.platform, left, walkY - h * SLAB_WALK_ROW / s.platform.height, width, h)
}

/** A Moth pose of [size] pixels with its feet at ([cx], [feetY]). [mirror] turns it to face left. */
internal fun DrawScope.drawMoth(
    sprite: ImageBitmap,
    cx: Float,
    feetY: Float,
    size: Float,
    mirror: Boolean = false,
    alpha: Float = 1f,
) {
    val top = feetY - size * MOTH_FEET_ROW / MOTH_SPRITE
    scale(if (mirror) -1f else 1f, 1f, pivot = Offset(cx, feetY)) {
        drawSprite(sprite, cx - size / 2f, top, size, size, alpha)
    }
}

/** The faded grayscale echo of Moth that stands in for a ghost, centred on ([cx], [cy]). */
internal fun DrawScope.drawEcho(sprite: ImageBitmap, cx: Float, cy: Float, size: Float, mirror: Boolean = false) {
    val filter: ColorFilter = Grayscale
    scale(if (mirror) -1f else 1f, 1f, pivot = Offset(cx, cy)) {
        drawSprite(sprite, cx - size / 2f, cy - size / 2f, size, size, SCENE_GHOST_ALPHA, filter)
    }
}

/** The tide and its striped band across the full width from [top], dark ground below it. */
internal fun DrawScope.drawHazardStrip(s: Sprites, top: Float, ground: Color, alpha: Float = 1f) {
    val h = size.width * s.hazard.height / s.hazard.width
    val solidFrom = top + h * HAZARD_SOLID_FROM
    val rest = (size.height - solidFrom).coerceAtLeast(0f)
    drawRect(ground.copy(alpha = alpha), Offset(0f, solidFrom), Size(size.width, rest))
    drawSprite(s.hazard, 0f, top, size.width, h, alpha)
}

private const val HAZARD_SOLID_FROM = 0.75f
