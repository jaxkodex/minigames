package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import pe.net.libre.minigames.sinkingmine.logic.WallSpan
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** What every span of one frame shares: tile size, the visible height range, all in the units noted. */
private class WallFrame(val v: View, s: Sprites) {
    /** Drawn tile width in pixels. The tile is wider than the wall, so its notches stick out. */
    val tileWidth = SinkingMineWorld.WALL * WALL_DRAW * v.scale

    /** Tile height in world units. */
    val tileWorld = SinkingMineWorld.WALL * WALL_DRAW * s.wall.height / s.wall.width

    /** The wall's own width in pixels. */
    val physical = SinkingMineWorld.WALL * v.scale
    val lo = v.cam
    val hi = v.cam + v.world.viewHeight
}

/**
 * Each side is a column of spans. Grip spans are the notched amber tile, or in colorblind mode the
 * same tile tinted to the grip blue. Plain spans are the same tile in grayscale, cut off at the
 * wall's edge so the notches that stick out are gone. A bright line marks each end of a grip span.
 */
internal fun DrawScope.drawWalls(v: View, s: Sprites, style: MineStyle) {
    val frame = WallFrame(v, s)
    // Notches face right as drawn, so the right wall is the mirror image.
    for (side in intArrayOf(-1, 1)) {
        val spans = if (side < 0) v.world.leftSpans else v.world.rightSpans
        scale(-side.toFloat(), 1f, pivot = Offset(v.width / 2f, 0f)) {
            spans.forEachIndexed { i, span -> drawSpan(frame, s, style, span, i == 0, i == spans.lastIndex) }
        }
    }
}

private fun DrawScope.drawSpan(
    f: WallFrame,
    s: Sprites,
    style: MineStyle,
    span: WallSpan,
    first: Boolean,
    last: Boolean,
) {
    // The first span also holds the floor below it, the last one whatever isn't built yet.
    val y0 = if (first) f.lo - f.tileWorld else span.y0
    val y1 = if (last) f.hi + f.tileWorld else span.y1
    if (y1 < f.lo || y0 > f.hi) return
    val from = max(y0, f.lo - f.tileWorld)
    val to = min(y1, f.hi + f.tileWorld)
    val reach = if (span.grip) f.tileWidth else f.physical
    val filter = if (span.grip) style.gripWall else style.plainWall
    clipRect(0f, f.v.sy(to), reach, f.v.sy(from)) {
        for (k in floor(from / f.tileWorld).toInt()..ceil(to / f.tileWorld).toInt()) {
            val top = f.v.sy((k + 1) * f.tileWorld)
            drawSprite(s.wall, 0f, top, f.tileWidth, f.tileWorld * f.v.scale + 1f, filter = filter)
        }
    }
    if (span.grip) drawGripEnds(f.v, style, span, !first, !last, reach)
}

private fun DrawScope.drawGripEnds(
    v: View,
    style: MineStyle,
    span: WallSpan,
    bottom: Boolean,
    top: Boolean,
    reach: Float,
) {
    val thick = 2f * v.dp
    val color = style.palette.grip
    if (bottom) drawRect(color, Offset(0f, v.sy(span.y0) - thick / 2f), Size(reach, thick))
    if (top) drawRect(color, Offset(0f, v.sy(span.y1) - thick / 2f), Size(reach, thick))
}

internal const val WALL_DRAW = 1.3f
