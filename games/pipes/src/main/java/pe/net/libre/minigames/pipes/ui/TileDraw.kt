package pe.net.libre.minigames.pipes.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import pe.net.libre.minigames.pipes.logic.Dir
import pe.net.libre.minigames.pipes.logic.Kind
import pe.net.libre.minigames.pipes.logic.Pass
import pe.net.libre.minigames.pipes.logic.Tile
import kotlin.math.abs

// Everything here is drawn in a 100 x 100 tile space, the same geometry as the design spec.

private const val CENTER = 50f
private const val RIM_W = 30f
private const val GROOVE_W = 26f
private const val CORNER_R = 22f

private fun pt(d: Dir, r: Float) = Offset(CENTER + d.dc * r, CENTER + d.dr * r)

/** Center lines for a set of arms. Two arms at a right angle get a rounded corner. */
internal fun armsPath(arms: Collection<Dir>): Path {
    val l = arms.toList()
    val p = Path()
    if (l.size == 2 && l[0] != l[1].opposite) {
        val a = pt(l[0], CORNER_R)
        val b = pt(l[1], CORNER_R)
        p.moveTo(pt(l[0], CENTER).x, pt(l[0], CENTER).y)
        p.lineTo(a.x, a.y)
        p.quadraticTo(CENTER, CENTER, b.x, b.y)
        p.lineTo(pt(l[1], CENTER).x, pt(l[1], CENTER).y)
    } else {
        for (d in l) {
            p.moveTo(CENTER, CENTER)
            p.lineTo(pt(d, CENTER).x, pt(d, CENTER).y)
        }
    }
    return p
}

private fun hubNeeded(arms: Collection<Dir>) = arms.size != 2
private val roundJoin = StrokeJoin.Round

private fun DrawScope.stroke(
    path: Path,
    color: Color,
    w: Float,
    effect: PathEffect? = null,
    cap: StrokeCap = StrokeCap.Butt,
) = drawPath(path, color, style = Stroke(w, cap = cap, join = roundJoin, pathEffect = effect))

/** Draws the tile in a scaled frame. Call inside [withTileSpace]. */
internal inline fun DrawScope.withTileSpace(block: DrawScope.() -> Unit) =
    scale(size.width / 100f, Offset.Zero) { block() }

internal fun DrawScope.drawTileBackground(c: PipeColors) {
    drawRect(c.card, Offset.Zero, Size(100f, 100f))
    drawRect(c.grid, Offset(0.5f, 0.5f), Size(99f, 99f), style = Stroke(1f))
}

internal fun DrawScope.drawEmpty(c: PipeColors) = drawCircle(c.grid, 2.5f, Offset(CENTER, CENTER))

/** The empty pipe: rim, then the dark groove. [arms] are in the frame of the current transform. */
internal fun DrawScope.drawBody(arms: Collection<Dir>, c: PipeColors) {
    val p = armsPath(arms)
    stroke(p, c.rim, RIM_W)
    if (hubNeeded(arms)) drawCircle(c.rim, if (arms.size >= 3) 16f else 15f, Offset(CENTER, CENTER))
    stroke(p, c.groove, GROOVE_W)
    if (hubNeeded(arms)) drawCircle(c.groove, if (arms.size >= 3) 14f else 13f, Offset(CENTER, CENTER))
}

internal fun DrawScope.drawRotatedBody(tile: Tile, angleDeg: Float, c: PipeColors) {
    rotate(angleDeg, Offset(CENTER, CENTER)) { drawBody(tile.kind.baseArms, c) }
}

/** Water thickness from its share of the supply: 7, 12 or 17 units. */
internal fun waterWidth(amount: Double, supply: Double): Float {
    val f = if (supply > 0) amount / supply else 0.0
    return if (f > 0.6) 17f else if (f > 0.25) 12f else 7f
}

internal fun DrawScope.drawWater(pass: Pass, supply: Double, alpha: Float, c: PipeColors) {
    val arms = listOf(pass.from) + pass.outs
    val p = armsPath(arms)
    if (pass.starved) {
        stroke(p, c.warn.copy(alpha = alpha), 5f, PathEffect.dashPathEffect(floatArrayOf(7f, 6f)))
        return
    }
    val w = waterWidth(pass.amount, supply)
    stroke(p, c.glow.copy(alpha = c.glow.alpha * alpha), w + 7f)
    stroke(p, c.water.copy(alpha = alpha), w)
    if (hubNeeded(arms)) drawCircle(c.water.copy(alpha = alpha), w / 2 + 2f, Offset(CENTER, CENTER))
}

internal fun DrawScope.drawLeak(dir: Dir, c: PipeColors) {
    val e = pt(dir, 46f)
    val perp = Offset(abs(dir.dr).toFloat(), abs(dir.dc).toFloat())
    val line = Path().apply {
        moveTo(e.x - perp.x * 20, e.y - perp.y * 20)
        lineTo(e.x + perp.x * 20, e.y + perp.y * 20)
    }
    stroke(line, c.warn, 5f, PathEffect.dashPathEffect(floatArrayOf(1f, 9.5f)), StrokeCap.Round)
    val out = Offset(dir.dc.toFloat(), dir.dr.toFloat())
    drawCircle(c.water, 4.5f, Offset(e.x + out.x * 0 + dir.dc * 14 + perp.x * 10, e.y + dir.dr * 14 + perp.y * 10))
    drawCircle(c.water, 3.5f, Offset(e.x + dir.dc * 26 - perp.x * 6, e.y + dir.dr * 26 - perp.y * 6))
}

internal fun DrawScope.drawSource(tile: Tile, c: PipeColors, text: TextMeasurer) {
    val arm = tile.arms.single()
    val p = armsPath(listOf(arm))
    stroke(p, c.rim, RIM_W)
    stroke(p, c.groove, GROOVE_W)
    stroke(p, c.glow, 24f)
    stroke(p, c.water, 17f)
    drawCircle(c.warm, 35f, Offset(CENTER, CENTER))
    drawCircle(c.warmEdge, 35f, Offset(CENTER, CENTER), style = Stroke(3f))
    val drop = PathParser().parsePathString("M50 18c7 9 11 14 11 20a11 11 0 0 1-22 0c0-6 4-11 11-20z").toPath()
    drawPath(drop, c.onWarm)
    drawCentered(text, tile.amount.toString(), Offset(CENTER, 62f), 26f, c.onWarm)
}

internal fun DrawScope.drawHouse(tile: Tile, received: Double, frac: Float, c: PipeColors, text: TextMeasurer) {
    val ok = received >= tile.amount - 1e-9
    val arm = tile.arms.single()
    val p = armsPath(listOf(arm))
    stroke(p, c.rim, RIM_W)
    stroke(p, c.groove, GROOVE_W)
    if (received > 0) {
        stroke(p, c.glow, 19f)
        stroke(p, c.water, 12f)
    }
    drawCircle(c.card, 38f, Offset(CENTER, CENTER))
    drawCircle(c.grid, 38f, Offset(CENTER, CENTER), style = Stroke(7f))
    val ring = if (ok) c.ok else c.water
    drawArc(
        ring, -90f, 360f * frac, false, Offset(CENTER - 38f, CENTER - 38f), Size(76f, 76f),
        style = Stroke(7f, cap = StrokeCap.Round),
    )
    val body = Path().apply {
        moveTo(50f, 26f); lineTo(73f, 44f); lineTo(73f, 66f)
        quadraticTo(73f, 70f, 69f, 70f); lineTo(31f, 70f); quadraticTo(27f, 70f, 27f, 66f)
        lineTo(27f, 44f); close()
    }
    drawPath(body, if (ok) c.okFill else c.warm)
    drawPath(body, if (ok) c.ok else c.warmEdge, style = Stroke(3f, join = roundJoin))
    val label = "${formatAmount(received)}/${tile.amount}"
    drawCentered(text, label, Offset(CENTER, 57f), if (label.length > 3) 17f else 21f, if (ok) c.onOk else c.onWarm)
    if (ok) {
        drawCircle(c.ok, 13f, Offset(82f, 18f))
        drawCircle(c.card, 13f, Offset(82f, 18f), style = Stroke(3f))
        val tick = Path().apply { moveTo(76f, 18f); lineTo(80.5f, 22.5f); lineTo(88f, 14f) }
        stroke(tick, c.card, 3.6f, cap = StrokeCap.Round)
    }
}

internal fun DrawScope.drawChip(amount: Double, c: PipeColors, text: TextMeasurer) {
    val tl = Offset(26f, 35f)
    val sz = Size(48f, 30f)
    drawRoundRect(c.card, tl, sz, CornerRadius(15f))
    drawRoundRect(c.water, tl, sz, CornerRadius(15f), style = Stroke(3f))
    drawCentered(text, formatAmount(amount), Offset(CENTER, CENTER), 22f, c.text)
}

internal fun DrawScope.drawHint(c: PipeColors) {
    drawRoundRect(
        c.warmEdge, Offset(5f, 5f), Size(90f, 90f), CornerRadius(12f),
        style = Stroke(3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
    )
}

internal fun formatAmount(v: Double): String =
    if (abs(v - Math.round(v)) < 0.05) Math.round(v).toString() else "%.1f".format(v)

/** Draws [s] centered on [center] (tile units), [size] tall in tile units. */
private fun DrawScope.drawCentered(m: TextMeasurer, s: String, center: Offset, size: Float, color: Color) {
    val scale = this.size.width / 100f
    // The caller is inside a scaled frame, so the text measures in pixels and is drawn at scale 1.
    val layout = m.measure(s, TextStyle(fontSize = (size * scale).toSp(), fontWeight = FontWeight.Black, color = color))
    scale(1f / scale, Offset.Zero) {
        val topLeft = Offset(center.x * scale - layout.size.width / 2f, center.y * scale - layout.size.height / 2f)
        drawText(layout, topLeft = topLeft)
    }
}

internal fun Kind.describe(): String = when (this) {
    Kind.EMPTY -> "empty"
    Kind.STRAIGHT -> "straight pipe"
    Kind.CORNER -> "corner pipe"
    Kind.TEE -> "T-split"
    Kind.CAP -> "dead end"
    Kind.CROSS -> "cross"
    Kind.SOURCE -> "source"
    Kind.HOUSE -> "house"
}
