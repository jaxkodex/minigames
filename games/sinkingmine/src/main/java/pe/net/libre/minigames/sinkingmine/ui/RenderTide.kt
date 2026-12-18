package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * The colorblind tide: a flat band from [edge] to the bottom of the screen with 45 degree stripes, and a thin line
 * along the edge so it reads against light platforms. The stripes drift sideways with the world steps, and stand
 * still with reduced motion.
 */
internal fun DrawScope.drawStripedTide(v: View, style: MineStyle, edge: Float) {
    val palette = style.palette
    val left = -abs(v.shakeX)
    val right = v.width + abs(v.shakeX)
    val top = edge.coerceIn(0f, v.height)
    val bottom = v.height
    if (top >= bottom) return
    drawRect(palette.hazard, Offset(left, edge), Size(right - left, bottom - edge))
    val stripe = STRIPE_DP * v.dp
    // Stripes are 8 dp wide across their own axis, so along the screen's x axis they repeat every 16 dp * sqrt(2).
    val pitch = 2f * stripe * SQRT_2
    val shift = if (v.fx.reducedMotion) 0f else (v.world.steps * STRIPE_DRIFT * v.scale) % pitch
    clipRect(left, top, right, bottom) {
        // Each stripe is the line x + y = c. Anchoring c to the screen keeps the pattern still while the edge moves.
        // The ends reach one stripe past the clip so the butt caps never leave a corner bare.
        var c = ((left + top) / pitch).toInt() * pitch - pitch + shift
        while (c < right + bottom + pitch) {
            drawLine(
                palette.hazardStripe,
                Offset(c - bottom - stripe, bottom + stripe), Offset(c - top + stripe, top - stripe),
                strokeWidth = stripe,
            )
            c += pitch
        }
    }
    drawRect(palette.hazardStripe, Offset(left, edge), Size(right - left, EDGE_LINE_DP * v.dp))
}

private val SQRT_2 = sqrt(2f)
private const val STRIPE_DP = 8f
private const val EDGE_LINE_DP = 2f
private const val STRIPE_DRIFT = 0.6f
