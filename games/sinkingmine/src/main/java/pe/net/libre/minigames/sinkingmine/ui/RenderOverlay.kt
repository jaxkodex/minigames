package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import pe.net.libre.minigames.sinkingmine.fx.FlipArrow
import pe.net.libre.minigames.sinkingmine.fx.SurgeMotion
import pe.net.libre.minigames.sinkingmine.logic.HazardState
import pe.net.libre.minigames.sinkingmine.logic.Phase
import pe.net.libre.minigames.sinkingmine.logic.Platform
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import pe.net.libre.minigames.sinkingmine.logic.SurgeStage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

// Tide surge --------------------------------------------------------------------------------

/**
 * Two seconds before a surge: an amber dashed line 14 dp above the tide pulsing at 1 Hz, and a
 * solid amber line above it. In the last half second the dashed line turns solid and pulses at 2 Hz.
 */
internal fun DrawScope.drawSurgeWarning(v: View, style: MineStyle, surface: Float) {
    val w = v.world
    if (w.surgeStage != SurgeStage.WARNING) return
    val color = style.palette.surge
    val seconds = w.steps / STEPS_PER_SECOND
    val final = w.surgeWarningFinal
    val pulse = 0.5f + 0.5f * sin(2f * PI.toFloat() * seconds * (if (final) 2f else 1f))
    val left = -abs(v.shakeX)
    val right = v.width + abs(v.shakeX)
    val dashY = surface - WARN_DASH_HEIGHT * v.dp
    val effect = if (final) null else PathEffect.dashPathEffect(floatArrayOf(DASH_ON * v.dp, DASH_OFF * v.dp))
    drawLine(
        color.copy(alpha = PULSE_FLOOR + (1f - PULSE_FLOOR) * pulse), Offset(left, dashY), Offset(right, dashY),
        strokeWidth = 2f * v.dp, pathEffect = effect,
    )
    val topY = surface - WARN_TOP_HEIGHT * v.dp
    drawRect(color, Offset(left, topY - 1.5f * v.dp), Size(right - left, 3f * v.dp))
}

/**
 * Pale triangles along the tide's edge while it jumps, and for the first 0.4 s after. With reduced motion they
 * stay at full strength until 400 ms from the start of the jump.
 */
internal fun DrawScope.drawSurgeChevrons(v: View, style: MineStyle, surface: Float) {
    val w = v.world
    val burstSeconds = w.surgeBurstProgress * SURGE_BURST_SECONDS
    val alpha = when (w.surgeStage) {
        SurgeStage.JUMP -> SurgeMotion.chevrons(true, 0f, v.fx.reducedMotion)
        SurgeStage.BURST -> SurgeMotion.chevrons(false, burstSeconds, v.fx.reducedMotion)
        else -> 0f
    }
    if (alpha <= 0f) return
    val base = surface
    var x = CHEVRON_GAP * v.dp / 2f
    val path = Path()
    while (x < v.width) {
        path.moveTo(x - CHEVRON_WIDTH * v.dp / 2f, base)
        path.lineTo(x + CHEVRON_WIDTH * v.dp / 2f, base)
        path.lineTo(x, base - CHEVRON_HEIGHT * v.dp)
        path.close()
        x += CHEVRON_GAP * v.dp
    }
    drawPath(path, style.chevron.copy(alpha = alpha))
}

// Hazard gauge ------------------------------------------------------------------------------

/**
 * The gauge on the left edge. The marker sits near the bottom while the tide is far and climbs as it
 * closes in. Safe is a small diamond, near a larger amber one, danger the largest, coral with "!" on
 * a coral rail and pulsing. Before a surge the marker grows 1.3x and shows "!" too.
 */
internal fun DrawScope.drawGauge(v: View, style: MineStyle) {
    val w = v.world
    if (w.phase != Phase.PLAYING || v.fx.dying) return
    val dp = v.dp
    val p = style.palette
    val x = GAUGE_X * dp
    val top = style.topInset + GAUGE_TOP * dp
    val length = GAUGE_HEIGHT * dp
    val state = w.hazardState
    val danger = state == HazardState.DANGER
    val railWidth = (if (danger) 3f else 2f) * dp
    val rail = if (danger) p.hazard else p.chipBorder
    drawLine(rail, Offset(x, top), Offset(x, top + length), strokeWidth = railWidth, cap = StrokeCap.Round)
    val warning = w.surgeStage == SurgeStage.WARNING
    val centre = Offset(x, top + gaugePosition(w.hazardScreens) * length)
    val size = markerSize(state, warning, v.fx.t) * dp
    val shape = diamond(centre, size / 2f)
    drawPath(shape, p.world, style = Stroke(3f * dp))
    drawPath(shape, if (state == HazardState.NEAR) p.grip else p.hazard)
    if (danger || warning) drawBang(centre, size, p.world)
}

/** Marker size in dp. Larger as the tide nears, 1.3x before a surge, and pulsing at 2 Hz in danger. */
internal fun markerSize(state: HazardState, warning: Boolean, steps: Long): Float {
    var size = when (state) {
        HazardState.SAFE -> SAFE_SIZE
        HazardState.NEAR -> NEAR_SIZE
        HazardState.DANGER -> DANGER_SIZE
    }
    if (warning) size *= WARNING_GROW
    if (state == HazardState.DANGER) size *= 1f + PULSE_DEPTH * sin(2f * PI.toFloat() * steps / STEPS_PER_SECOND * 2f)
    return size
}

/** 0 at the top of the rail (the tide is touching), 1 at the bottom (a third of a screen or more away). */
internal fun gaugePosition(hazardScreens: Float): Float = (hazardScreens / GAUGE_RANGE_SCREENS).coerceIn(0f, 1f)

internal fun diamond(c: Offset, r: Float): Path = Path().apply {
    moveTo(c.x, c.y - r)
    lineTo(c.x + r, c.y)
    lineTo(c.x, c.y + r)
    lineTo(c.x - r, c.y)
    close()
}

/** An exclamation mark made of a bar and a dot, in a box [size] wide. */
private fun DrawScope.drawBang(c: Offset, size: Float, color: Color) {
    val w = size * BANG_WIDTH
    drawRect(color, Offset(c.x - w / 2f, c.y - size * BANG_TOP), Size(w, size * BANG_BAR))
    drawRect(color, Offset(c.x - w / 2f, c.y + size * BANG_DOT), Size(w, w))
}

// Gravity flip ------------------------------------------------------------------------------

/** A violet tint over the world (14%) and 6 dp bars on the top and bottom edges that slide in. */
internal fun DrawScope.drawFlipOverlay(v: View, style: MineStyle, flip: Float) {
    if (flip <= 0f) return
    val violet = style.palette.flip
    drawRect(violet.copy(alpha = FLIP_TINT * flip))
    val bar = FLIP_BAR * v.dp
    val off = (1f - easeOutCubic(flip)) * bar
    drawRect(violet, Offset(0f, -off), Size(v.width, bar))
    drawRect(violet, Offset(0f, v.height - bar + off), Size(v.width, bar))
}

/** While flipped the standable side is the underside: a violet 4 px lip there, and the top lip dimmed. */
internal fun DrawScope.drawFlippedLips(
    v: View,
    style: MineStyle,
    left: Float,
    top: Float,
    width: Float,
    surface: Float,
    flip: Float,
) {
    val under = surface + Platform.THICKNESS * v.scale
    val dim = style.palette.world.copy(alpha = TOP_DIM * flip)
    drawRect(dim, Offset(left, top), Size(width, surface + 2f * v.dp - top))
    val thick = 4f * v.dp
    val lip = style.palette.flip.copy(alpha = flip)
    drawRect(lip, Offset(left + thick, under - thick), Size(width - 2f * thick, thick))
}

/** A violet arrow beside Moth that points the way Moth now falls. */
internal fun DrawScope.drawFlipArrow(v: View, style: MineStyle, arrow: FlipArrow) {
    if (!arrow.visible) return
    val w = v.world
    val side = if (w.x < SinkingMineWorld.WIDTH / 2f) 1f else -1f
    val ax = v.sx(lerp(w.prevX, w.x, v.a)) + side * ARROW_OFFSET * v.dp
    val cy = v.sy(lerp(w.prevCenterY, w.centerY, v.a))
    val d = arrow.down.toFloat()
    val len = ARROW_LENGTH * v.dp
    val tail = cy - d * len / 2f
    val tip = tail + d * len * arrow.draw
    val color = style.palette.flip.copy(alpha = arrow.opacity)
    val stroke = 3f * v.dp
    drawLine(color, Offset(ax, tail), Offset(ax, tip), strokeWidth = stroke, cap = StrokeCap.Round)
    val head = ARROW_HEAD * v.dp * arrow.draw
    drawLine(color, Offset(ax, tip), Offset(ax - head, tip - d * head), strokeWidth = stroke, cap = StrokeCap.Round)
    drawLine(color, Offset(ax, tip), Offset(ax + head, tip - d * head), strokeWidth = stroke, cap = StrokeCap.Round)
}

private const val STEPS_PER_SECOND = 60f
private const val WARN_DASH_HEIGHT = 14f
private const val WARN_TOP_HEIGHT = 28f
private const val DASH_ON = 8f
private const val DASH_OFF = 6f
private const val PULSE_FLOOR = 0.45f
private const val SURGE_BURST_SECONDS = SinkingMineWorld.SURGE_BURST_STEPS / 60f
private const val CHEVRON_GAP = 72f
private const val CHEVRON_WIDTH = 18f
private const val CHEVRON_HEIGHT = 12f

private const val GAUGE_X = 34f
private const val GAUGE_TOP = 124f
private const val GAUGE_HEIGHT = 240f
private const val GAUGE_RANGE_SCREENS = 0.35f
private const val SAFE_SIZE = 12f
private const val NEAR_SIZE = 16f
private const val DANGER_SIZE = 22f
private const val WARNING_GROW = 1.3f
private const val PULSE_DEPTH = 0.12f
private const val BANG_WIDTH = 0.14f
private const val BANG_TOP = 0.32f
private const val BANG_BAR = 0.40f
private const val BANG_DOT = 0.14f

private const val FLIP_TINT = 0.14f
private const val FLIP_BAR = 6f
private const val TOP_DIM = 0.55f
private const val ARROW_OFFSET = 40f
private const val ARROW_LENGTH = 36f
private const val ARROW_HEAD = 9f
