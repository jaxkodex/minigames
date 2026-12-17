package pe.net.libre.minigames.pipes.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The three in-game sizes from the type scale, plus the display size for menu titles.
val LabelSize = 12.sp
val BodySize = 16.sp
val NumSize = 28.sp
val DisplaySize = 40.sp

private const val STAR_PATH = "M12 2.6l2.9 6.2 6.8.8-5 4.7 1.3 6.7L12 17.6 6 21l1.3-6.7-5-4.7 6.8-.8z"

enum class Glyph(val path: String) {
    Back("M15 5l-7 7 7 7"),
    Undo("M9 14L4 9l5-5 M4 9h10a6 6 0 0 1 0 12h-3"),
    Reset("M20 12a8 8 0 1 1-2.6-5.9 M20 4v5h-5"),
    Hint("M9 18h6M10 21h4M12 3a6 6 0 0 0-3.5 10.9c.6.5 1 1.2 1 2.1h5c0-.9.4-1.6 1-2.1A6 6 0 0 0 12 3z"),
    Check("M6 12.5l4 4 8-9"),
    Lock("M5 11h14v10H5z M8 11V8a4 4 0 0 1 8 0v3"),
    Next("M9 5l7 7-7 7"),
}

@Composable
fun GlyphIcon(glyph: Glyph, color: Color, size: Dp = 24.dp, strokeWidth: Float = 2.6f) {
    Canvas(Modifier.size(size)) {
        val path = PathParser().parsePathString(glyph.path).toPath()
        scale(this.size.width / 24f, Offset.Zero) {
            drawPath(path, color, style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun PipeText(
    text: String,
    color: Color,
    size: TextUnit = BodySize,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Black,
    align: TextAlign? = null,
) = Text(
    text, modifier, color = color, fontSize = size, fontWeight = weight,
    textAlign = align, lineHeight = size * 1.1f,
)

@Composable
fun SquareButton(glyph: Glyph, label: String, colors: PipeColors, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .size(48.dp)
            .clip(shape)
            .background(colors.surface)
            .border(1.5.dp, colors.line, shape)
            .semantics { contentDescription = label; role = Role.Button }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, colors.text) }
}

/** Bottom-bar action: 60 dp tall, icon over a 12 sp label. */
@Composable
fun ActionButton(glyph: Glyph, label: String, colors: PipeColors, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .height(60.dp)
            .clip(shape)
            .background(colors.surface)
            .border(1.5.dp, colors.line, shape)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        GlyphIcon(glyph, colors.text)
        PipeText(label, colors.text, LabelSize, weight = FontWeight.ExtraBold)
    }
}

enum class Tone { Primary, Soft, Ghost }

@Composable
fun PipeButton(label: String, tone: Tone, colors: PipeColors, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val base = modifier.height(56.dp).clip(shape)
    val styled = when (tone) {
        Tone.Primary -> base.background(colors.water)
        Tone.Soft -> base.background(colors.surface).border(1.5.dp, colors.line, shape)
        Tone.Ghost -> base
    }
    Box(styled.clickable(onClick = onClick).padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
        val ink = when (tone) { Tone.Primary -> colors.onWater; Tone.Soft -> colors.text; Tone.Ghost -> colors.dim }
        PipeText(label, ink, BodySize)
    }
}

private class GoalLook(
    val padding: Dp,
    val gap: Dp,
    val ring: Dp,
    val value: TextUnit,
    val of: TextUnit,
    val showName: Boolean,
)

private val RoomyGoal = GoalLook(12.dp, 10.dp, 30.dp, NumSize, BodySize, showName = true)
private val CompactGoal = GoalLook(8.dp, 6.dp, 22.dp, BodySize, LabelSize, showName = false)

/** One house in the goal row: ring and tick or dash, name, received over needed. */
@Composable
fun GoalCard(
    name: String,
    got: Double,
    need: Int,
    colors: PipeColors,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val done = got >= need - 1e-9
    val look = if (compact) CompactGoal else RoomyGoal
    val shape = RoundedCornerShape(18.dp)
    val edge = if (done) colors.ok else colors.line
    val desc = "$name, ${formatAmount(got)} of $need" + if (done) ", satisfied" else ""
    Row(
        modifier
            .clip(shape)
            .background(colors.surface)
            .border(if (done) 2.dp else 1.5.dp, edge, shape)
            .padding(horizontal = look.padding, vertical = 10.dp)
            .semantics { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(look.gap),
    ) {
        GoalRing(done, got, colors, look.ring)
        Column {
            if (look.showName) PipeText(name, colors.dim, LabelSize, weight = FontWeight.ExtraBold)
            Row(verticalAlignment = Alignment.Bottom) {
                PipeText(formatAmount(got), colors.text, look.value)
                PipeText("/$need", colors.dim, look.of)
            }
        }
    }
}

/** Dashed when empty, water-colored when filling, green with a tick when satisfied. */
@Composable
private fun GoalRing(done: Boolean, got: Double, colors: PipeColors, size: Dp) {
    val ring = when {
        done -> colors.ok
        got > 0 -> colors.water
        else -> colors.warmEdge
    }
    Canvas(Modifier.size(size)) {
        val w = 3.dp.toPx()
        val dashes = if (got <= 0) PathEffect.dashPathEffect(floatArrayOf(w * 1.6f, w * 1.4f)) else null
        drawCircle(ring, this.size.minDimension / 2 - w / 2, style = Stroke(w, pathEffect = dashes))
        if (done) {
            val tick = PathParser().parsePathString("M6 12.5l4 4 8-9").toPath()
            scale(this.size.width / 24f, Offset.Zero) {
                drawPath(tick, colors.ok, style = Stroke(3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** One star: filled and outlined when earned, outline only when not. */
@Composable
fun Star(earned: Boolean, colors: PipeColors, size: Dp) {
    Canvas(Modifier.size(size)) {
        val star = PathParser().parsePathString(STAR_PATH).toPath()
        scale(this.size.width / 24f, Offset.Zero) {
            if (earned) drawPath(star, colors.warm)
            drawPath(star, if (earned) colors.warmEdge else colors.dim, style = Stroke(1.8f, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun Stars(count: Int, colors: PipeColors, size: Dp, gap: Dp = 4.dp) {
    val desc = "$count of 3 stars"
    Row(Modifier.semantics { contentDescription = desc }, horizontalArrangement = Arrangement.spacedBy(gap)) {
        for (i in 1..3) Star(i <= count, colors, size)
    }
}

@Composable
fun Panel(colors: PipeColors, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(modifier.clip(shape).background(colors.surface).border(1.5.dp, colors.line, shape)) { content() }
}

@Composable
fun Pill(colors: PipeColors, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.clip(CircleShape).background(colors.surface), contentAlignment = Alignment.Center) { content() }
}
