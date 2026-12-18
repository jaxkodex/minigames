package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import pe.net.libre.minigames.sinkingmine.fx.DashTrail
import pe.net.libre.minigames.sinkingmine.fx.MineCues
import pe.net.libre.minigames.sinkingmine.fx.MineFx
import pe.net.libre.minigames.sinkingmine.fx.STEP_MS
import pe.net.libre.minigames.sinkingmine.fx.UNITS_PER_DP
import pe.net.libre.minigames.sinkingmine.fx.WallSpark
import pe.net.libre.minigames.sinkingmine.logic.Phase
import pe.net.libre.minigames.sinkingmine.logic.Platform
import pe.net.libre.minigames.sinkingmine.logic.PlatformKind
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import pe.net.libre.minigames.sinkingmine.logic.SparkKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The shaft is [SinkingMineWorld.WIDTH] units wide and fills the canvas width. */
fun DrawScope.drawMine(
    world: SinkingMineWorld,
    fx: MineFx,
    cues: MineCues,
    alpha: Float,
    sprites: Sprites,
    style: MineStyle,
    flipFade: Float,
) {
    val flip = easeInOut(flipFade)
    val a = alpha.coerceIn(0f, 1f)
    val v = View(world, fx, a, size.width, size.height, density)
    // The camera pushes in on Moth as it dies. Everything in the shaft zooms; the overlays and HUD don't.
    val zoom = if (fx.dying) fx.death.zoom(v.deathMs) else 1f
    val pivot = Offset(v.sx(fx.deathX), v.sy(fx.deathY))
    scale(zoom, zoom, pivot) {
        // The far background doesn't shake, so the shake never shows an empty edge.
        drawBackground(v, sprites, flipFade)
        translate(left = v.shakeX) {
            drawWalls(v, sprites, style)
            drawGhosts(v, sprites, style, cues.ghosts, dying = false)
            for (p in world.platforms) drawPlatform(v, sprites, style, p, flip)
            // A dead Moth is drawn first, so the rising tide covers the lower part of it.
            if (fx.dying) drawPlayer(v, sprites)
            drawHazard(v, sprites, style)
            drawGhosts(v, sprites, style, cues.ghosts, dying = true)
            drawTrail(v, sprites, style)
            if (!fx.dying) drawPlayer(v, sprites)
            drawWallSpark(v, style)
            drawSparks(v, sprites)
            drawFlipArrow(v, style, cues.flipArrow)
        }
    }
    // Over the world, under the HUD.
    drawFlipOverlay(v, style, flip)
    drawFlash(fx, style)
    drawGauge(v, style)
    drawDeathOverlay(v, style)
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

private fun DrawScope.drawPlatform(v: View, s: Sprites, style: MineStyle, p: Platform, flip: Float) {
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
        if (flip > 0f) drawFlippedLips(v, style, left, top, w, top + lip * v.scale, flip)
        return
    }
    // A broken slab tips over as it falls, away from the middle of the shaft.
    val side = if (p.x + p.width / 2f < SinkingMineWorld.WIDTH / 2f) -1f else 1f
    val tip = min(p.fallSpeed * BREAK_TIP, BREAK_TIP_MAX) * side
    rotate(tip, Offset(left + w / 2f, top + h / 2f)) { drawSprite(s.platform, left, top, w, h, alpha) }
}

private fun DrawScope.drawHazard(v: View, s: Sprites, style: MineStyle) {
    val w = v.world
    val tileW = 540f * v.scale
    val tileH = tileW * s.hazard.height / s.hazard.width
    val top = v.sy(w.lavaY + v.tideLift) + sin(w.steps * 0.06f) * 4f * v.scale
    // The visible edge of the slime sits a little below the top of its picture.
    val edge = top + SURFACE_INSET * v.dp
    if (style.palette.stripedHazard) drawStripedTide(v, style, edge) else drawSlime(v, s, style, top, tileW, tileH)
    drawSurgeWarning(v, style, edge)
    drawSurgeChevrons(v, style, edge)
}

private fun DrawScope.drawSlime(v: View, s: Sprites, style: MineStyle, top: Float, tileW: Float, tileH: Float) {
    val w = v.world
    val body = top + tileH * 0.85f
    if (body < v.height) {
        drawRect(
            Brush.verticalGradient(listOf(style.slimeDeep, style.slimeDark), startY = body, endY = v.height),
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
        drawCircle(style.slimeBubble.copy(alpha = (1f - phase) * 0.8f), (3f + i % 3 * 2f) * v.scale, Offset(bx, by))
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

/**
 * Three copies of Moth behind a dash at 0.5, 0.3 and 0.15 opacity, 14 dp apart, fading over 180 ms after the
 * dash ends. With reduced motion, one 2 px cyan streak that fades in 120 ms.
 */
private fun DrawScope.drawTrail(v: View, s: Sprites, style: MineStyle) {
    val trail = v.fx.dashTrail
    if (!trail.visible) return
    if (v.fx.reducedMotion) {
        val line = style.palette.cyan.copy(alpha = trail.streakOpacity())
        val from = Offset(v.sx(trail.startX), v.sy(trail.y))
        drawLine(line, from, Offset(v.sx(trail.x), from.y), strokeWidth = 2f * v.dp)
    } else {
        drawTrailCopies(v, s, style)
    }
}

private fun DrawScope.drawTrailCopies(v: View, s: Sprites, style: MineStyle) {
    val trail = v.fx.dashTrail
    val cy = v.sy(trail.y + trail.gravity * pictureLift(FOOT_PAD))
    val h = PLAYER_DRAW * v.scale
    val wide = h * s.dash.width / s.dash.height
    for (k in 0 until DashTrail.COPIES) {
        val alpha = trail.copyOpacity(k)
        if (alpha <= 0f) continue
        val cx = v.sx(trail.x) - trail.facing * (k + 1) * DashTrail.SPACING_DP * v.dp
        scale(if (trail.facing < 0) -1f else 1f, 1f, pivot = Offset(cx, cy)) {
            drawSprite(s.dash, cx - wide / 2, cy - h / 2, wide, h, alpha, tint(style.palette.cyan), BlendMode.Plus)
        }
    }
}

/** Four amber lines bursting 10 dp from the wall contact in 140 ms, or a static amber chevron for 100 ms. */
private fun DrawScope.drawWallSpark(v: View, style: MineStyle) {
    val spark = v.fx.wallSpark
    if (!spark.active) return
    val amber = style.palette.grip
    val origin = Offset(v.sx(spark.x), v.sy(spark.y))
    // Away from the wall: right from the left wall, left from the right one.
    val out = -spark.side.toFloat()
    if (v.fx.reducedMotion) {
        val arm = CHEVRON_ARM_DP * v.dp
        val tip = Offset(origin.x + out * arm, origin.y)
        val stroke = 3f * v.dp
        drawLine(amber, tip, Offset(tip.x - out * arm, tip.y - arm), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(amber, tip, Offset(tip.x - out * arm, tip.y + arm), strokeWidth = stroke, cap = StrokeCap.Round)
        return
    }
    val far = spark.distanceDp * v.dp
    val length = SPARK_LENGTH_DP * v.dp
    for (angle in WallSpark.ANGLES) {
        val rad = angle * PI.toFloat() / 180f
        val dir = Offset(out * cos(rad), sin(rad))
        val from = Offset(origin.x + dir.x * far, origin.y + dir.y * far)
        val to = Offset(from.x + dir.x * length, from.y + dir.y * length)
        val line = amber.copy(alpha = spark.opacity.coerceIn(0f, 1f))
        drawLine(line, from, to, strokeWidth = 2f * v.dp, cap = StrokeCap.Round)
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
internal fun pictureLift(pad: Float) = PLAYER_DRAW / 2f - PLAYER_DRAW * pad - SinkingMineWorld.HEIGHT / 2f

/**
 * Where the middle of the picture is on screen: the death fall, or the blended position plus the run bob. A new
 * run's Moth starts above its place and drops in.
 */
private fun pictureCentre(v: View, pad: Float, dead: Boolean): Offset {
    val w = v.world
    if (dead) {
        val sink = v.fx.death.sinkDp(v.deathMs) * UNITS_PER_DP
        return Offset(v.sx(v.fx.deathX), v.sy(v.fx.deathY + pictureLift(FOOT_PAD) - sink))
    }
    val drop = v.fx.runStart.dropDp(v.fx.runMs + v.a * STEP_MS) * v.dp
    val body = lerp(w.prevCenterY, w.centerY, v.a) + w.gravity * (v.fx.bob + pictureLift(pad))
    return Offset(v.sx(lerp(w.prevX, w.x, v.a)), v.sy(body) - drop)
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
        // Moth tips over onto its face, 70 degrees, and sinks as the tide covers it.
        val tip = fx.death.tipDegrees(v.deathMs) * w.facing
        rotate(tip, c) { drawSprite(sprite, c.x - wide / 2, c.y - h / 2, wide, h) }
        drawDeathShards(s, c, h, fx.burst)
        return
    }
    val opacity = fx.runStart.opacity(fx.runMs + v.a * STEP_MS)
    // Squash pivots on the feet so the moth stays planted. Upside down the feet are on top.
    val feet = Offset(c.x, c.y + w.gravity * (h / 2f - h * pad))
    // The flip turns the body over about its middle: the new pose starts mirrored and unfolds with the spring.
    val wobble = if (fx.flipMs >= 0f) fx.flipLean * FLIP_WOBBLE * w.facing else 0f
    // Poses face right. The wall pose hugs the left wall as drawn.
    val mirror = if (sprite === s.wallSlide) w.wallSide > 0 else w.facing < 0
    rotate(fx.tilt + wobble, c) {
        scale(1f, fx.flipMirror, pivot = c) {
            scale(fx.scaleX * (if (mirror) -1f else 1f), fx.scaleY, pivot = feet) {
                drawSprite(sprite, c.x - wide / 2, c.y - h / 2, wide, h, opacity)
            }
        }
    }
}

private fun DrawScope.drawDeathShards(s: Sprites, c: Offset, h: Float, burst: Float) {
    if (burst <= 0f) return
    val sw = h * (2.2f + (1f - burst) * 1.4f)
    drawSprite(s.deathShards, c.x - sw / 2, c.y - sw / 2, sw, sw, burst, blend = BlendMode.Plus)
}

private fun DrawScope.drawSparks(v: View, s: Sprites) {
    for (p in v.world.sparks) {
        val f = p.life / p.maxLife.toFloat()
        val (image, size) = when (p.kind) {
            SparkKind.DUST -> s.dustPuff to (40f + (1f - f) * 50f)
            SparkKind.DASH -> s.dashStreak to 110f
            SparkKind.SPLASH -> s.deathShards to (50f + (1f - f) * 60f)
            SparkKind.FLIP -> s.flipRing to (60f + (1f - f) * 220f)
        }
        val px = size * v.scale
        drawSprite(image, v.sx(p.x) - px / 2, v.sy(p.y) - px / 2, px, px, f, blend = BlendMode.Plus)
    }
}

/** The coral flash at the moment of death: 20% for 80 ms, once. */
private fun DrawScope.drawFlash(fx: MineFx, style: MineStyle) {
    if (fx.flash <= 0f) return
    drawRect(style.palette.hazard.copy(alpha = fx.flash))
}

/** The dark overlay that takes the screen to 85% as the summary comes in. */
private fun DrawScope.drawDeathOverlay(v: View, style: MineStyle) {
    if (!v.fx.dying) return
    val alpha = v.fx.death.overlay(v.deathMs)
    if (alpha > 0f) drawRect(style.palette.world.copy(alpha = alpha))
}

private const val SURFACE_INSET = 10f
private const val PARALLAX = 0.33f
internal const val PLAYER_DRAW = 150f
private const val CHEVRON_ARM_DP = 8f
private const val SPARK_LENGTH_DP = 6f
private const val BUBBLES = 9

// Measured from the art: the moth's feet are on row 242 of 256, the flipped pose's on row 19.
internal const val FOOT_PAD = 14f / 256f
private const val FLIPPED_FOOT_PAD = 19f / 256f

// Measured from platform_trim.png: the walking line on the top face, and the bottom edge.
internal const val SLAB_TOP_ROW = 20f
private const val SLAB_BOTTOM_ROW = 120f
private const val FLIP_WOBBLE = 22f
private const val BREAK_TIP = 0.04f
private const val BREAK_TIP_MAX = 35f
