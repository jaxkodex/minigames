package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import pe.net.libre.minigames.sinkingmine.fx.GhostVisibility
import pe.net.libre.minigames.sinkingmine.logic.Ghost
import pe.net.libre.minigames.sinkingmine.logic.GhostState
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import kotlin.math.hypot

/**
 * Ghosts are a faded grayscale echo of Moth: the idle sprite (the jump pose while hopping) at
 * 20% opacity, 12% when within 24 dp of Moth. [vis] decides which of them are drawn and fades the rest.
 * A caught ghost turns coral at 50%, sinks and flattens, then dissolves to 8% with five drips. Those are
 * drawn over the tide (call with [dying] true after it), or the slime would hide the whole death.
 */
internal fun DrawScope.drawGhosts(v: View, s: Sprites, style: MineStyle, vis: GhostVisibility, dying: Boolean) {
    for (g in v.world.ghosts) {
        val shown = if ((g.state == GhostState.DYING) == dying) vis.visibility(g.id) else 0f
        if (shown > 0f) drawGhost(v, s, style, g, shown)
    }
}

private fun DrawScope.drawGhost(v: View, s: Sprites, style: MineStyle, g: Ghost, shown: Float) {
    val h = PLAYER_DRAW * v.scale
    val gx = lerp(g.prevX, g.x, v.a)
    val gy = lerp(g.prevY, g.y, v.a)
    val cx = v.sx(gx)
    val centre = v.sy(gy + SinkingMineWorld.HEIGHT / 2f + pictureLift(FOOT_PAD))
    val feet = centre + h / 2f - h * FOOT_PAD
    val sprite = if (g.state == GhostState.HOPPING) s.jump else s.idle
    val mirror = if (g.facing < 0) -1f else 1f
    if (g.state == GhostState.DYING) {
        drawDyingGhost(v, style, g, sprite, Offset(cx, feet), centre, h, mirror, shown)
    } else {
        val alpha = ghostAlpha(hypot(gx - v.world.x, gy + SinkingMineWorld.HEIGHT / 2f - v.world.centerY))
        drawLivingGhost(sprite, Offset(cx, feet), centre, h, mirror, alpha * shown)
    }
}

private fun DrawScope.drawLivingGhost(
    sprite: ImageBitmap,
    feet: Offset,
    centre: Float,
    h: Float,
    mirror: Float,
    alpha: Float,
) {
    scale(mirror, 1f, pivot = feet) {
        drawSprite(sprite, feet.x - h / 2f, centre - h / 2f, h, h, alpha, Grayscale)
    }
}

/** 20% normally, 12% within 24 dp (48 units) of Moth, easing back over the next 24 units. */
internal fun ghostAlpha(distanceToMoth: Float): Float {
    val t = ((distanceToMoth - GHOST_NEAR) / GHOST_NEAR_EASE).coerceIn(0f, 1f)
    return GHOST_NEAR_ALPHA + (GHOST_ALPHA - GHOST_NEAR_ALPHA) * t
}

@Suppress("LongParameterList")
private fun DrawScope.drawDyingGhost(
    v: View,
    style: MineStyle,
    g: Ghost,
    sprite: ImageBitmap,
    feet: Offset,
    centre: Float,
    h: Float,
    mirror: Float,
    shown: Float,
) {
    val p = g.dyingProgress
    if (v.fx.reducedMotion) {
        // No sink, flatten or drips: the coral echo just fades out over 200 ms.
        val fade = 1f - (p * GHOST_DEATH_MS / GHOST_FADE_REDUCED_MS).coerceIn(0f, 1f)
        scale(mirror, 1f, pivot = feet) {
            val alpha = GHOST_DYING_ALPHA * fade * shown
            drawSprite(sprite, feet.x - h / 2f, centre - h / 2f, h, h, alpha, style.dyingGhost)
        }
        return
    }
    val sink = (p / SINK_PHASE).coerceIn(0f, 1f)
    val dissolve = ((p - SINK_PHASE) / (1f - SINK_PHASE)).coerceIn(0f, 1f)
    val alpha = (GHOST_DYING_ALPHA + (GHOST_DYING_END_ALPHA - GHOST_DYING_ALPHA) * dissolve) * shown
    val drop = GHOST_SINK * v.scale * easeOutCubic(sink)
    val flat = 1f - (1f - GHOST_FLAT) * easeOutCubic(sink)
    val base = Offset(feet.x, feet.y + drop)
    translate(top = drop) {
        scale(mirror, flat, pivot = feet) {
            drawSprite(sprite, feet.x - h / 2f, centre - h / 2f, h, h, alpha, style.dyingGhost)
        }
    }
    val coral = style.palette.hazard
    if (dissolve <= 0f) {
        // A small ring of bubbles where it went under.
        val ring = (RING_FROM + RING_GROW * sink) * v.scale
        drawCircle(coral.copy(alpha = (1f - sink) * RING_ALPHA * shown), ring, base, style = Stroke(v.dp))
        return
    }
    for (i in 0 until DRIPS) {
        val x = base.x + (i - DRIPS / 2) * DRIP_GAP * v.scale
        val len = (DRIP_MIN + (i * DRIP_STEP) % DRIP_SPAN) * v.scale * dissolve
        val top = base.y - h * DRIP_RISE
        val color = coral.copy(alpha = (1f - dissolve * 0.5f) * DRIP_ALPHA * shown)
        drawLine(color, Offset(x, top), Offset(x, top + len), strokeWidth = 1.5f * v.dp)
    }
}

private const val GHOST_ALPHA = 0.2f
private const val GHOST_NEAR_ALPHA = 0.12f
private const val GHOST_NEAR = 48f
private const val GHOST_NEAR_EASE = 24f
private const val GHOST_DYING_ALPHA = 0.5f
private const val GHOST_DYING_END_ALPHA = 0.08f

/** The sink lasts 400 ms of the 900 ms death. */
private const val GHOST_DEATH_MS = 900f
private const val GHOST_FADE_REDUCED_MS = 200f
private const val SINK_PHASE = 400f / 900f
private const val GHOST_SINK = 24f
private const val GHOST_FLAT = 0.7f
private const val RING_ALPHA = 0.6f
private const val RING_FROM = 8f
private const val RING_GROW = 24f
private const val DRIPS = 5
private const val DRIP_GAP = 9f
private const val DRIP_MIN = 6f
private const val DRIP_STEP = 7
private const val DRIP_SPAN = 14
private const val DRIP_RISE = 0.35f
private const val DRIP_ALPHA = 0.8f
