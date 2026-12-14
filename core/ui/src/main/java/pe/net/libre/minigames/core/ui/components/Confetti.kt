package pe.net.libre.minigames.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import pe.net.libre.minigames.core.ui.theme.Hues
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

private class Piece(
    val x: Float,       // 0..1 across the width
    val delay: Float,   // seconds before it launches
    val speed: Float,   // screen heights per second
    val sway: Float,
    val spin: Float,    // degrees per second
    val color: Color,
    val w: Float,
    val h: Float,
)

/** Confetti that rains once from the top, with a burst up front, then stops. */
@Composable
fun Confetti(modifier: Modifier = Modifier, count: Int = 70, colors: List<Color> = Hues.All) {
    val pieces = remember {
        val r = Random(7)
        List(count) {
            Piece(
                x = r.nextFloat(),
                delay = r.nextFloat() * 1.4f,
                speed = 0.35f + r.nextFloat() * 0.35f,
                sway = 0.02f + r.nextFloat() * 0.04f,
                spin = 120f + r.nextFloat() * 400f,
                color = colors[r.nextInt(colors.size)],
                w = 6f + r.nextFloat() * 6f,
                h = 10f + r.nextFloat() * 8f,
            )
        }
    }
    var nanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) nanos = withFrameNanos { it } - start
    }
    val t = nanos / 1_000_000_000f
    Canvas(modifier) {
        for (p in pieces) {
            val age = t - p.delay
            if (age < 0f) continue
            val y = -0.05f + age * p.speed
            if (y > 1.05f) continue
            val cx = (p.x + sin(age * 3f + p.x * 10f) * p.sway) * size.width
            val cy = y * size.height
            rotate(age * p.spin, Offset(cx, cy)) {
                drawRect(
                    p.color,
                    topLeft = Offset(cx - p.w.dp.toPx() / 2, cy - p.h.dp.toPx() / 2),
                    size = Size(p.w.dp.toPx(), p.h.dp.toPx()),
                )
            }
        }
    }
}

private class Shot(
    val angle: Float,   // radians, 0 = right, negative = up
    val speed: Float,   // dp per second
    val spin: Float,
    val color: Color,
    val w: Float,
    val h: Float,
    val delay: Float,
)

/** Piñata burst: pieces shoot out of [origin] (in pixels), arc up, then fall with gravity. */
@Composable
fun ConfettiBurst(
    origin: Offset,
    modifier: Modifier = Modifier,
    count: Int = 110,
    colors: List<Color> = Hues.All,
) {
    val shots = remember {
        val r = Random(11)
        List(count) {
            // Mostly upward fan, a few go sideways and down so it reads as an explosion.
            val up = r.nextFloat() < 0.8f
            Shot(
                angle = if (up) -(Math.PI.toFloat() * (0.08f + 0.84f * r.nextFloat()))
                else (Math.PI.toFloat() * (r.nextFloat() * 2f - 1f)),
                speed = 350f + r.nextFloat() * 750f,
                spin = 200f + r.nextFloat() * 700f,
                color = colors[r.nextInt(colors.size)],
                w = 6f + r.nextFloat() * 6f,
                h = 10f + r.nextFloat() * 8f,
                delay = r.nextFloat() * 0.12f,
            )
        }
    }
    var nanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) nanos = withFrameNanos { it } - start
    }
    val t = nanos / 1_000_000_000f
    if (origin == Offset.Unspecified) return
    Canvas(modifier) {
        val dp = 1.dp.toPx()
        val gravity = 1500f * dp
        for (s in shots) {
            val age = t - s.delay
            if (age < 0f) continue
            // Air drag on the horizontal motion so pieces don't fly off screen.
            val drag = 1f - kotlin.math.exp(-2.2f * age)
            val vx = kotlin.math.cos(s.angle) * s.speed * dp
            val vy = kotlin.math.sin(s.angle) * s.speed * dp
            val x = origin.x + vx * drag / 2.2f
            val y = origin.y + vy * drag / 2.2f + 0.5f * gravity * age * age
            if (y > size.height + 40f) continue
            rotate(age * s.spin, Offset(x, y)) {
                drawRect(
                    s.color,
                    topLeft = Offset(x - s.w.dp.toPx() / 2, y - s.h.dp.toPx() / 2),
                    size = Size(s.w.dp.toPx(), s.h.dp.toPx()),
                )
            }
        }
    }
}
