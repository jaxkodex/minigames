package pe.net.libre.minigames.sinkingmine.ui

import pe.net.libre.minigames.sinkingmine.fx.MineFx
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld

/**
 * World-to-screen mapping for one frame. World y grows upward, screen y downward.
 * [a] is how far this frame sits between the last two steps; moving things blend by it.
 */
internal class View(
    val world: SinkingMineWorld,
    val fx: MineFx,
    val a: Float,
    val width: Float,
    val height: Float,
    /** Pixels per dp, for things the design sizes in dp rather than world units. */
    val dp: Float,
) {
    val scale = width / SinkingMineWorld.WIDTH
    val cam = lerp(world.prevCameraY, world.cameraY, a) + fx.shakeY()
    val shakeX = fx.shakeX() * scale
    fun sx(wx: Float) = wx * scale
    fun sy(wy: Float) = (cam + world.viewHeight - wy) * scale
}

internal fun lerp(from: Float, to: Float, t: Float) = from + (to - from) * t

internal fun easeOutCubic(t: Float): Float {
    val u = 1f - t
    return 1f - u * u * u
}

internal fun easeInOut(t: Float): Float = t * t * (3f - 2f * t)

/** Overshoots a little past 1 and settles back. */
internal fun easeOutBack(t: Float): Float {
    val c = 1.7f
    val u = t - 1f
    return 1f + (c + 1f) * u * u * u + c * u * u
}
