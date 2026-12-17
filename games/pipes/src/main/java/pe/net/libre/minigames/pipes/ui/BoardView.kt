package pe.net.libre.minigames.pipes.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pe.net.libre.minigames.pipes.logic.Dir
import pe.net.libre.minigames.pipes.logic.Flow
import pe.net.libre.minigames.pipes.logic.GameState
import pe.net.libre.minigames.pipes.logic.Kind
import pe.net.libre.minigames.pipes.logic.Pass
import pe.net.libre.minigames.pipes.logic.Tile
import kotlin.math.abs

private val SnapEasing = CubicBezierEasing(0.3f, 0.7f, 0.2f, 1f)
private val FlowEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/** Minimum tile for a 48 dp touch target. Bigger boards scroll instead of shrinking tiles. */
val MinTile = 48.dp
private val ScrollTile = 56.dp
private const val ROTATE_MS = 150
private const val WAVE_CAP_MS = 700
private const val MAX_STAGGER_MS = 70

/** Tile size for a board [cols] wide in [available] width. */
fun tileSizeFor(cols: Int, available: Dp): Dp {
    val fit = available / cols
    return if (fit >= MinTile) fit else ScrollTile
}

/** What every tile of one board shares. */
private class BoardEnv(
    val flow: Flow,
    val supply: Double,
    val stepMs: Int,
    val colors: PipeColors,
    val text: TextMeasurer,
)

@Composable
fun BoardView(
    state: GameState,
    tile: Dp,
    colors: PipeColors,
    hint: Int?,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
) {
    val board = state.board
    val flow = state.flow
    val text = rememberTextMeasurer()
    val supply = board.sources.sumOf { board.tiles[it].amount }.toDouble().coerceAtLeast(1.0)
    val stepMs = if (flow.maxDepth > 0) minOf(MAX_STAGGER_MS, WAVE_CAP_MS / flow.maxDepth) else MAX_STAGGER_MS
    val env = BoardEnv(flow, supply, stepMs, colors, text)
    val shape = RoundedCornerShape(24.dp)
    val frame = modifier.clip(shape).border(2.dp, colors.line, shape)
    val grid: @Composable () -> Unit = {
        Column {
            for (r in 0 until board.rows) {
                Row {
                    for (c in 0 until board.cols) {
                        val i = board.index(r, c)
                        TileView(
                            tile = board.tiles[i], index = i, env = env, hint = hint == i,
                            label = "Row ${r + 1}, column ${c + 1}", onTap = { onTap(i) },
                            modifier = Modifier.size(tile),
                        )
                    }
                }
            }
        }
    }
    if (scrollable) {
        Box(frame.horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState())) { grid() }
    } else {
        Box(frame) { grid() }
    }
}

/** Keeps a running angle so undo turns back instead of spinning three quarters forward. */
private class Angle(var turns: Int, var last: Int)

private class Turn(val angle: Float, val turning: Boolean)

@Composable
private fun rememberTurn(rot: Int): Turn {
    val a = remember { Angle(rot, rot) }
    if (rot != a.last) {
        val d = Math.floorMod(rot - a.last, 4)
        a.turns += if (d == 3) -1 else d
        a.last = rot
    }
    val target = a.turns * 90f
    val angle by animateFloatAsState(target, tween(ROTATE_MS, easing = SnapEasing), label = "rot")
    return Turn(angle, abs(angle - target) > 0.5f)
}

@Composable
private fun rememberWaterAlpha(wet: Boolean, depth: Int, stepMs: Int): Float {
    val alpha by animateFloatAsState(
        targetValue = if (wet) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (wet) 120 else 80,
            delayMillis = if (wet) (depth - 1) * stepMs else 0,
            easing = FlowEasing,
        ),
        label = "water",
    )
    return alpha
}

@Composable
private fun rememberRing(tile: Tile, received: Double): Float {
    val frac = if (tile.kind == Kind.HOUSE) (received / tile.amount).toFloat().coerceIn(0f, 1f) else 0f
    val ring by animateFloatAsState(frac, tween(240, easing = FlowEasing), label = "ring")
    return ring
}

/** Everything the canvas needs to paint one tile. */
private class TileLook(
    val tile: Tile,
    val passes: List<Pass>,
    val leaks: List<Dir>,
    val received: Double,
    val ring: Float,
    val angle: Float,
    val waterAlpha: Float,
    val hint: Boolean,
)

@Composable
private fun TileView(
    tile: Tile,
    index: Int,
    env: BoardEnv,
    hint: Boolean,
    label: String,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val turn = rememberTurn(tile.rot)
    val passes = env.flow.passes[index].orEmpty()
    val wet = passes.isNotEmpty() && !turn.turning
    val waterAlpha = rememberWaterAlpha(wet, passes.minOfOrNull { it.depth } ?: 1, env.stepMs)
    val received = env.flow.received(index)
    val look = TileLook(
        tile, passes, env.flow.leaks.filter { it.index == index }.map { it.dir }, received,
        rememberRing(tile, received), turn.angle, waterAlpha, hint,
    )
    val rotatable = tile.kind.rotatable && tile.kind != Kind.EMPTY
    val desc = describe(label, look, rotatable)
    Canvas(
        modifier
            .semantics {
                contentDescription = desc
                if (rotatable) role = Role.Button
            }
            .clickable(enabled = rotatable, indication = null, interactionSource = null) {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onTap()
            },
    ) { drawTile(look, env) }
}

private fun describe(label: String, look: TileLook, rotatable: Boolean): String {
    val what = look.tile.kind.describe()
    val detail = when (look.tile.kind) {
        Kind.HOUSE -> ", ${formatAmount(look.received)} of ${look.tile.amount}"
        Kind.SOURCE -> ", supplies ${look.tile.amount}"
        else -> if (look.passes.isEmpty()) "" else ", carrying ${formatAmount(look.passes.sumOf { it.amount })}"
    }
    return "$label, $what$detail" + if (rotatable) ". Double tap to rotate." else ""
}

private fun DrawScope.drawTile(look: TileLook, env: BoardEnv) {
    val c = env.colors
    withTileSpace {
        drawTileBackground(c)
        when (look.tile.kind) {
            Kind.EMPTY -> drawEmpty(c)
            Kind.SOURCE -> drawSource(look.tile, c, env.text)
            Kind.HOUSE -> drawHouse(look.tile, look.received, look.ring, c, env.text)
            else -> drawPipe(look, env)
        }
        look.leaks.forEach { drawLeak(it, c) }
        if (look.hint) drawHint(c)
    }
}

private fun DrawScope.drawPipe(look: TileLook, env: BoardEnv) {
    drawRotatedBody(look.tile, look.angle, env.colors)
    if (look.waterAlpha <= 0f) return
    look.passes.forEach { drawWater(it, env.supply, look.waterAlpha, env.colors) }
    val chip = look.passes.firstOrNull { (look.tile.kind == Kind.TEE && it.outs.size > 1) || it.afterSplit }
    if (chip != null && look.waterAlpha > 0.5f) drawChip(chip.amount, env.colors, env.text)
}
