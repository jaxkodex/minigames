package pe.net.libre.minigames.asteroids.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import pe.net.libre.minigames.asteroids.logic.AsteroidsWorld
import pe.net.libre.minigames.core.ui.theme.Arcade
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Ship outline in a 28-unit-tall box centred on the origin, pointing up. */
private val ShipPoints = floatArrayOf(0f, -14f, 10f, 12f, 0f, 7f, -10f, 12f)
private const val SHIP_SCALE = 2.5f

/** Scales the world to fit the canvas, centred. Everything inside draws in world units. */
fun DrawScope.drawWorld(world: AsteroidsWorld) {
    val scale = min(size.width / world.width, size.height / world.height)
    val ox = (size.width - world.width * scale) / 2
    val oy = (size.height - world.height * scale) / 2
    val line = 2.dp.toPx() / scale
    val stroke = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round)

    withTransform({
        translate(ox, oy)
        scale(scale, scale, pivot = Offset.Zero)
    }) {
        for (rock in world.rocks) {
            val r = rock.size.radius
            val path = Path()
            val n = rock.shape.size
            for (i in 0 until n) {
                val a = rock.angle + i * 2 * PI.toFloat() / n
                val d = r * rock.shape[i]
                val px = cos(a) * d
                val py = sin(a) * d
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            atWrapped(world, rock.x, rock.y, r) { x, y ->
                withTransform({ translate(x, y) }) { drawPath(path, Arcade.Vector, style = stroke) }
            }
        }

        for (b in world.bullets) {
            atWrapped(world, b.x, b.y, 6f) { x, y -> drawCircle(Arcade.Vector, radius = 6f, center = Offset(x, y)) }
        }

        for (d in world.debris) {
            val fade = (d.life / AsteroidsWorld.DEBRIS_LIFE_STEPS.toFloat()).coerceIn(0f, 1f)
            val dx = cos(d.angle) * 14f
            val dy = sin(d.angle) * 14f
            drawLine(
                Arcade.Vector.copy(alpha = fade), Offset(d.x - dx, d.y - dy), Offset(d.x + dx, d.y + dy),
                strokeWidth = line, cap = StrokeCap.Round,
            )
        }

        // Blink while protected, so the player can see they are safe and still need to move.
        val visible = world.protection == 0 || (world.protection / 5) % 2 == 0
        if (world.shipAlive && visible) {
            atWrapped(world, world.shipX, world.shipY, AsteroidsWorld.SHIP_RADIUS) { x, y ->
                withTransform({
                    translate(x, y)
                    rotate(Math.toDegrees(world.shipAngle.toDouble()).toFloat(), Offset.Zero)
                }) {
                    drawPath(shipPath(SHIP_SCALE), Arcade.Vector, style = stroke)
                    if (world.thrusting && world.protection % 4 < 2) {
                        val flame = Path().apply {
                            moveTo(-5f * SHIP_SCALE, 9.5f * SHIP_SCALE)
                            lineTo(0f, 20f * SHIP_SCALE)
                            lineTo(5f * SHIP_SCALE, 9.5f * SHIP_SCALE)
                        }
                        drawPath(flame, Arcade.Vector, style = stroke)
                    }
                }
            }
        }
    }
}

/** Draws at the position and at any wrapped copy that pokes into the board, so shapes cross the seam whole. */
private inline fun atWrapped(world: AsteroidsWorld, x: Float, y: Float, radius: Float, draw: (Float, Float) -> Unit) {
    for (dx in -1..1) {
        val px = x + dx * world.width
        if (px < -radius || px > world.width + radius) continue
        for (dy in -1..1) {
            val py = y + dy * world.height
            if (py < -radius || py > world.height + radius) continue
            draw(px, py)
        }
    }
}

fun shipPath(scale: Float): Path = Path().apply {
    moveTo(ShipPoints[0] * scale, ShipPoints[1] * scale)
    for (i in 1 until ShipPoints.size / 2) lineTo(ShipPoints[i * 2] * scale, ShipPoints[i * 2 + 1] * scale)
    close()
}
