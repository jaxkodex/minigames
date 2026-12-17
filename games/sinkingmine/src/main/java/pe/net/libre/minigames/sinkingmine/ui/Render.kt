package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import pe.net.libre.minigames.sinkingmine.fx.FlashKind
import pe.net.libre.minigames.sinkingmine.fx.MineFx
import pe.net.libre.minigames.sinkingmine.fx.PopKind
import pe.net.libre.minigames.sinkingmine.logic.Phase
import pe.net.libre.minigames.sinkingmine.logic.Pickup
import pe.net.libre.minigames.sinkingmine.logic.PickupKind
import pe.net.libre.minigames.sinkingmine.logic.Platform
import pe.net.libre.minigames.sinkingmine.logic.PlatformKind
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import pe.net.libre.minigames.sinkingmine.logic.SparkKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

val GemColor = Color(0xFF5BE3FF)
val GhostColor = Color(0xFFD9D2FF)
private val SlimeDeep = Color(0xFF3A0B1A)
private val SlimeBubble = Color(0xFFFF8A8A)
private val TrailColor = Color(0xFF7DF9FF)
private val DangerColor = Color(0xFFFF3B5C)
private val DeathFlash = Color(0xFFFF3B5C)

/**
 * World-to-screen mapping for one frame. World y grows upward, screen y downward.
 * [a] is how far this frame sits between the last two steps; moving things blend by it.
 */
private class View(val world: SinkingMineWorld, val fx: MineFx, val a: Float, val width: Float, val height: Float) {
    val scale = width / SinkingMineWorld.WIDTH
    val cam = lerp(world.prevCameraY, world.cameraY, a) + fx.shakeY()
    val shakeX = fx.shakeX() * scale
    fun sx(wx: Float) = wx * scale
    fun sy(wy: Float) = (cam + world.viewHeight - wy) * scale
}

private fun lerp(from: Float, to: Float, t: Float) = from + (to - from) * t

/** The shaft is [SinkingMineWorld.WIDTH] units wide and fills the canvas width. */
fun DrawScope.drawMine(world: SinkingMineWorld, fx: MineFx, alpha: Float, sprites: Sprites, flipFade: Float) {
    val v = View(world, fx, alpha.coerceIn(0f, 1f), size.width, size.height)
    // The far background doesn't shake, so the shake never shows an empty edge.
    drawBackground(v, sprites, flipFade)
    translate(left = v.shakeX) {
        drawWalls(v, sprites)
        for (p in world.platforms) drawPlatform(v, sprites, p)
        drawPickups(v, sprites)
        drawHazard(v, sprites)
        drawTrail(v, sprites)
        drawPlayer(v, sprites)
        drawSparks(v, sprites)
        drawPops(v, sprites)
    }
    drawDanger(v)
    drawFlash(fx)
}

private fun DrawScope.drawBackground(v: View, s: Sprites, fade: Float) {
    drawLoop(v, s.bg, 1f)
    if (fade > 0f) drawLoop(v, s.bgFlipped, fade)
}

/** One looping picture that scrolls at a third of the camera speed. */
private fun DrawScope.drawLoop(v: View, image: ImageBitmap, alpha: Float) {
    val tileH = image.height * v.width / image.width
    val offset = (v.cam * v.scale * PARALLAX) % tileH
    var y = offset - tileH
    while (y < v.height) {
        drawSprite(image, 0f, y, v.width, tileH + 1f, alpha)
        y += tileH
    }
}

private fun DrawScope.drawWalls(v: View, s: Sprites) {
    val tw = SinkingMineWorld.WALL * WALL_DRAW * v.scale
    val tileWorld = SinkingMineWorld.WALL * WALL_DRAW * s.wall.height / s.wall.width
    val first = floor(v.cam / tileWorld).toInt()
    val last = ceil((v.cam + v.world.viewHeight) / tileWorld).toInt()
    for (k in first..last) {
        val top = v.sy((k + 1) * tileWorld)
        drawSprite(s.wall, 0f, top, tw, tileWorld * v.scale + 1f)
    }
    // Notches face right as drawn, so the right wall is the mirror image.
    scale(-1f, 1f, pivot = Offset(v.width / 2f, 0f)) {
        for (k in first..last) {
            drawSprite(s.wall, 0f, v.sy((k + 1) * tileWorld), tw, tileWorld * v.scale + 1f)
        }
    }
}

private fun DrawScope.drawPlatform(v: View, s: Sprites, p: Platform) {
    val w = p.width * v.scale
    // Every slab is drawn at the same thickness, so the art's top face sits on the walking
    // surface and its bottom edge on the underside the flipped moth walks on.
    val px = s.platform.height / (SLAB_BOTTOM_ROW - SLAB_TOP_ROW) * Platform.THICKNESS
    val h = px * v.scale
    val lip = SLAB_TOP_ROW / s.platform.height * px
    val shake = if (p.crumbleLeft > 0) sin(v.world.steps * 1.7f) * 3f * v.scale else 0f
    val dip = if (p === v.fx.dipPlatform) v.fx.dip else 0f
    val left = v.sx(lerp(p.prevX, p.x, v.a)) + shake
    val top = v.sy(lerp(p.prevY, p.y, v.a) - dip + lip)
    val alpha = when {
        p.broken -> 0.55f
        p.kind == PlatformKind.CRUMBLE -> 0.88f
        else -> 1f
    }
    if (!p.broken) {
        drawSprite(s.platform, left, top, w, h, alpha)
        return
    }
    // A broken slab tips over as it falls, away from the middle of the shaft.
    val side = if (p.x + p.width / 2f < SinkingMineWorld.WIDTH / 2f) -1f else 1f
    val tip = min(p.fallSpeed * BREAK_TIP, BREAK_TIP_MAX) * side
    rotate(tip, Offset(left + w / 2f, top + h / 2f)) { drawSprite(s.platform, left, top, w, h, alpha) }
}

private fun DrawScope.drawPickups(v: View, s: Sprites) {
    val t = v.world.steps
    for (p in v.world.pickups) {
        if (p.taken) continue
        if (p.kind == PickupKind.GHOST) {
            drawGhostPickup(v, s, p)
            continue
        }
        val cx = v.sx(p.x)
        val cy = v.sy(p.y + sin(t * 0.08f + p.x) * 5f)
        when (p.kind) {
            PickupKind.GEM -> {
                val glow = 80f * v.scale * (1f + sin(t * 0.1f + p.x) * 0.12f)
                drawSprite(s.sparkle, cx - glow / 2, cy - glow / 2, glow, glow, 0.55f, blend = BlendMode.Plus)
                // A flat glyph turning on its axis reads as a spinning gem.
                val g = 54f * v.scale
                val turn = 0.25f + 0.75f * abs(cos(t * GEM_SPIN + p.x * 0.01f))
                drawSprite(s.iconGem, cx - g * turn / 2, cy - g / 2, g * turn, g, filter = tint(GemColor))
            }
            PickupKind.GHOST -> Unit
        }
    }
}

/**
 * A ghost waiting to be caught: a bright bobbing ghost in a soft halo, with a ring pulsing out
 * of it. It swells and brightens as the moth comes close. While the moth already holds the most
 * ghosts it can, it dims and stops pulsing, since touching it does nothing.
 */
private fun DrawScope.drawGhostPickup(v: View, s: Sprites, p: Pickup) {
    val t = v.world.steps
    val full = v.world.ghostsFull
    val wx = p.x
    val wy = p.y + sin(t * 0.06f + p.x) * GHOST_BOB
    val dist = hypot(v.world.x - wx, v.world.centerY - wy)
    val near = if (full) 0f else (1f - dist / GHOST_NOTICE).coerceIn(0f, 1f)
    val cx = v.sx(wx)
    val cy = v.sy(wy)
    val bright = if (full) 0.35f else 1f
    val halo = 160f * v.scale * (1f + sin(t * 0.09f) * 0.1f + near * 0.35f)
    val haloAlpha = (0.55f + 0.4f * near) * bright
    drawSprite(s.sparkle, cx - halo / 2, cy - halo / 2, halo, halo, haloAlpha, glow(GhostColor), BlendMode.Plus)
    if (!full) {
        val f = (t % GHOST_PULSE) / GHOST_PULSE.toFloat()
        val r = (70f + f * 150f) * v.scale
        drawSprite(s.flipRing, cx - r / 2, cy - r / 2, r, r, (1f - f) * 0.6f, glow(GhostColor), BlendMode.Plus)
    }
    val g = 74f * v.scale * (1f + near * 0.2f)
    rotate(sin(t * 0.05f + p.x) * 10f, Offset(cx, cy)) {
        drawSprite(s.iconGhost, cx - g / 2, cy - g / 2, g, g, 0.95f * bright, tint(GhostColor))
    }
}

private fun DrawScope.drawHazard(v: View, s: Sprites) {
    val w = v.world
    val tileW = 540f * v.scale
    val tileH = tileW * s.hazard.height / s.hazard.width
    val top = v.sy(w.lavaY) + sin(w.steps * 0.06f) * 4f * v.scale
    val body = top + tileH * 0.85f
    if (body < v.height) {
        drawRect(
            Brush.verticalGradient(listOf(SlimeDeep, Color(0xFF14040B)), startY = body, endY = v.height),
            topLeft = Offset(-v.shakeX, body),
            size = Size(v.width + abs(v.shakeX) * 2, v.height - body),
        )
    }
    // Two layers drifting opposite ways make the surface churn.
    drawSurface(s.hazard, v, top + tileH * 0.08f, tileW * 1.2f, tileH, -w.steps * 0.35f, 0.5f)
    drawSurface(s.hazard, v, top, tileW, tileH, w.steps * 0.6f, 1f)
    for (i in 0 until BUBBLES) {
        val phase = ((w.steps * 0.8f + i * 37f) % 90f) / 90f
        val bx = ((i * 97 + 40) % 640 + 40) * v.scale
        val by = top + tileH * 0.35f - phase * 70f * v.scale
        drawCircle(SlimeBubble.copy(alpha = (1f - phase) * 0.8f), (3f + i % 3 * 2f) * v.scale, Offset(bx, by))
    }
}

private fun DrawScope.drawSurface(
    image: ImageBitmap,
    v: View,
    top: Float,
    tileW: Float,
    tileH: Float,
    drift: Float,
    alpha: Float,
) {
    val shift = (drift * v.scale) % tileW
    var x = -tileW + shift - (if (shift > 0) tileW else 0f)
    while (x < v.width + tileW) {
        drawSprite(image, x, top, tileW + 1f, tileH, alpha)
        x += tileW
    }
}

/** Fading cyan copies of the moth along a dash. */
private fun DrawScope.drawTrail(v: View, s: Sprites) {
    val h = PLAYER_DRAW * v.scale
    val wide = h * s.dash.width / s.dash.height
    for (p in v.fx.trail) {
        if (p.age >= MineFx.TRAIL) continue
        val f = 1f - p.age / MineFx.TRAIL.toFloat()
        val cx = v.sx(p.x)
        val cy = v.sy(p.y + p.gravity * pictureLift(FOOT_PAD))
        scale(if (p.facing < 0) -1f else 1f, 1f, pivot = Offset(cx, cy)) {
            drawSprite(s.dash, cx - wide / 2, cy - h / 2, wide, h, f * 0.45f, tint(TrailColor), BlendMode.Plus)
        }
    }
}

private fun pose(v: View, s: Sprites, dead: Boolean): ImageBitmap {
    val w = v.world
    return when {
        dead -> s.dead
        w.dashLeft > 0 -> s.dash
        w.gravity < 0 -> s.flipped
        w.wallSide != 0 -> s.wallSlide
        !w.onGround -> s.jump
        v.fx.running && v.fx.runFrame -> s.run
        else -> s.idle
    }
}

/**
 * Empty rows between the feet and the picture's edge, as a share of its height. Upright poses
 * stand at the bottom of the picture, the flipped pose hangs from the top.
 */
private fun footPad(sprite: ImageBitmap, s: Sprites) = if (sprite === s.flipped) FLIPPED_FOOT_PAD else FOOT_PAD

/**
 * How far the middle of the picture sits from the middle of the hitbox, in world units, toward
 * the head. The picture is much taller than the hitbox, so centring it on the hitbox would sink
 * the feet into the slab.
 */
private fun pictureLift(pad: Float) = PLAYER_DRAW / 2f - PLAYER_DRAW * pad - SinkingMineWorld.HEIGHT / 2f

/** Where the middle of the picture is on screen: the death fall, or the blended position plus the run bob. */
private fun pictureCentre(v: View, pad: Float, dead: Boolean): Offset {
    val w = v.world
    if (dead) return Offset(v.sx(v.fx.deathX), v.sy(v.fx.deathY + pictureLift(FOOT_PAD)))
    val body = lerp(w.prevCenterY, w.centerY, v.a) + w.gravity * (v.fx.bob + pictureLift(pad))
    return Offset(v.sx(lerp(w.prevX, w.x, v.a)), v.sy(body))
}

private fun DrawScope.drawPlayer(v: View, s: Sprites) {
    val w = v.world
    val fx = v.fx
    val dead = fx.dying || w.phase == Phase.GAME_OVER
    val sprite = pose(v, s, dead)
    val h = PLAYER_DRAW * v.scale
    val wide = if (sprite === s.dash) h * sprite.width / sprite.height else h
    val pad = footPad(sprite, s)
    val c = pictureCentre(v, pad, dead)
    if (dead) {
        rotate(fx.deathSpin, c) { drawSprite(sprite, c.x - wide / 2, c.y - h / 2, wide, h) }
        drawDeathShards(s, c, h, fx.flash)
        return
    }
    if (w.shield) drawShieldGhosts(v, s, c, h)
    val grow = if (w.steps < SPAWN_STEPS) drawSpawn(v, s, c, h) else 1f
    // Squash pivots on the feet so the moth stays planted. Upside down the feet are on top.
    val feet = Offset(c.x, c.y + w.gravity * (h / 2f - h * pad))
    // The flip turns the body over about its middle: the new pose starts mirrored and unfolds.
    val turn = 1f - fx.flip
    val flipY = if (fx.flip > 0f) unfold(turn) else 1f
    val wobble = if (fx.flip > 0f) sin(PI.toFloat() * turn) * FLIP_WOBBLE * w.facing else 0f
    // Poses face right. The wall pose hugs the left wall as drawn.
    val mirror = if (sprite === s.wallSlide) w.wallSide > 0 else w.facing < 0
    val alpha = if (w.invulnerable > 0 && (w.invulnerable / 4) % 2 == 0) 0.5f else 1f
    rotate(fx.tilt + wobble, c) {
        scale(1f, flipY, pivot = c) {
            scale(fx.scaleX * grow * (if (mirror) -1f else 1f), fx.scaleY * grow, pivot = feet) {
                drawSprite(sprite, c.x - wide / 2, c.y - h / 2, wide, h, alpha)
            }
        }
    }
}

/** The ghosts the moth holds trail behind its shoulder, one after another, each bobbing on its own beat. */
private fun DrawScope.drawShieldGhosts(v: View, s: Sprites, c: Offset, h: Float) {
    val w = v.world
    val g = 58f * v.scale
    for (i in 0 until w.ghosts) {
        val back = -w.facing * (72f + i * 48f) * v.scale
        val lift = -w.gravity * (h * 0.36f + i * 14f * v.scale)
        val float = sin(v.fx.t * 0.07f + i * 1.7f) * 7f * v.scale
        val gx = c.x + back
        val gy = c.y + lift + float
        val halo = g * 2.2f
        drawSprite(s.sparkle, gx - halo / 2, gy - halo / 2, halo, halo, 0.45f, glow(GhostColor), BlendMode.Plus)
        drawSprite(s.iconGhost, gx - g / 2, gy - g / 2, g, g, 0.85f, tint(GhostColor))
    }
}

/** The swirl the moth appears from. Returns how big the moth is so far, overshooting a little. */
private fun DrawScope.drawSpawn(v: View, s: Sprites, c: Offset, h: Float): Float {
    val steps = v.world.steps
    val f = steps / SPAWN_STEPS.toFloat()
    val sw = h * 1.8f
    rotate(steps * 12f, c) {
        drawSprite(s.swirl, c.x - sw / 2, c.y - sw / 2, sw, sw, 1f - f, blend = BlendMode.Plus)
    }
    return easeOutBack(f)
}

private fun DrawScope.drawDeathShards(s: Sprites, c: Offset, h: Float, flash: Float) {
    if (flash <= 0f) return
    val sw = h * (2.2f + (1f - flash) * 1.4f)
    drawSprite(s.deathShards, c.x - sw / 2, c.y - sw / 2, sw, sw, flash, blend = BlendMode.Plus)
}

private fun DrawScope.drawSparks(v: View, s: Sprites) {
    for (p in v.world.sparks) {
        val f = p.life / p.maxLife.toFloat()
        val (image, size) = when (p.kind) {
            SparkKind.DUST -> s.dustPuff to (40f + (1f - f) * 50f)
            SparkKind.GEM -> s.sparkle to (34f + f * 30f)
            SparkKind.DASH -> s.dashStreak to 110f
            SparkKind.SPLASH -> s.deathShards to (50f + (1f - f) * 60f)
            SparkKind.FLIP -> s.flipRing to (60f + (1f - f) * 220f)
        }
        val px = size * v.scale
        drawSprite(image, v.sx(p.x) - px / 2, v.sy(p.y) - px / 2, px, px, f, blend = BlendMode.Plus)
    }
}

private fun DrawScope.drawPops(v: View, s: Sprites) {
    for (p in v.fx.pops) {
        val f = p.progress
        val cx = v.sx(p.x)
        when (p.kind) {
            PopKind.GEM -> {
                // The gem jumps up, swells and fades.
                val cy = v.sy(p.y + easeOutCubic(f) * 60f)
                val g = 54f * v.scale * (1f + f * 0.9f)
                drawSprite(s.iconGem, cx - g / 2, cy - g / 2, g, g, 1f - f, tint(GemColor), BlendMode.Plus)
            }
            PopKind.GHOST -> {
                val cy = v.sy(p.y)
                val g = 74f * v.scale * (1f + f * 1.5f)
                drawSprite(s.iconGhost, cx - g / 2, cy - g / 2, g, g, (1f - f) * 0.8f, tint(GhostColor), BlendMode.Plus)
                val r = g * 1.6f
                drawSprite(s.flipRing, cx - r / 2, cy - r / 2, r, r, 1f - f, glow(GhostColor), BlendMode.Plus)
            }
            PopKind.RESCUE -> {
                val cy = v.sy(p.y)
                val g = PLAYER_DRAW * v.scale * (1f + easeOutCubic(f) * 2.2f)
                drawSprite(s.iconGhost, cx - g * 0.3f, cy - g * 0.3f, g * 0.6f, g * 0.6f, (1f - f) * 0.8f, tint(GhostColor), BlendMode.Plus)
                val r = g * 1.3f
                drawSprite(s.flipRing, cx - r / 2, cy - r / 2, r, r, 1f - f, glow(GhostColor), BlendMode.Plus)
            }
        }
    }
}

/** A red glow from the bottom edge that pulses harder as the slime closes in. */
private fun DrawScope.drawDanger(v: View) {
    val w = v.world
    if (v.fx.dying || w.phase != Phase.PLAYING) return
    val danger = w.danger
    if (danger <= 0f) return
    val pulse = 0.7f + 0.3f * sin(v.fx.t * (0.12f + danger * 0.18f))
    val top = v.height * 0.55f
    val glow = DangerColor.copy(alpha = danger * pulse * 0.4f)
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, glow), startY = top, endY = v.height),
        topLeft = Offset(0f, top),
        size = Size(v.width, v.height - top),
    )
}

private fun DrawScope.drawFlash(fx: MineFx) {
    if (fx.flash <= 0f) return
    if (fx.flashKind == FlashKind.DEATH) {
        drawRect(DeathFlash.copy(alpha = fx.flash * 0.4f))
    } else {
        drawRect(Color.White.copy(alpha = fx.flash * 0.45f), blendMode = BlendMode.Plus)
    }
}

/** Vertical scale from -1 to 1 over a flip. Never exactly 0, which would collapse the drawing. */
private fun unfold(t: Float): Float {
    val y = cos(PI.toFloat() * (1f - easeOutCubic(t)))
    return if (abs(y) < 0.05f) 0.05f else y
}

private fun easeOutCubic(t: Float): Float {
    val u = 1f - t
    return 1f - u * u * u
}

/** Overshoots a little past 1 and settles back. */
private fun easeOutBack(t: Float): Float {
    val c = 1.7f
    val u = t - 1f
    return 1f + (c + 1f) * u * u * u + c * u * u
}

private const val PARALLAX = 0.33f
private const val WALL_DRAW = 1.3f
private const val PLAYER_DRAW = 150f
private const val SPAWN_STEPS = 40
private const val BUBBLES = 9

// Measured from the art: the moth's feet are on row 242 of 256, the flipped pose's on row 19.
private const val FOOT_PAD = 14f / 256f
private const val FLIPPED_FOOT_PAD = 19f / 256f

// Measured from platform_trim.png: the walking line on the top face, and the bottom edge.
private const val SLAB_TOP_ROW = 20f
private const val SLAB_BOTTOM_ROW = 120f
private const val FLIP_WOBBLE = 22f
private const val GEM_SPIN = 0.06f
private const val BREAK_TIP = 0.04f
private const val BREAK_TIP_MAX = 35f
private const val GHOST_BOB = 10f
private const val GHOST_NOTICE = 260f
private const val GHOST_PULSE = 70L
