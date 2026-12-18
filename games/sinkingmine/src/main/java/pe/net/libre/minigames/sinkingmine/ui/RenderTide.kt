package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
    val stripe = STRIPE_DP * v.dp
    // Stripes are 8 dp wide across their own axis, so along the screen's x axis they repeat every 16 dp * sqrt(2).
    val pitch = 2f * stripe * SQRT_2
    val shift = if (v.fx.reducedMotion) 0f else (v.world.steps * STRIPE_DRIFT * v.scale) % pitch
    drawStripes(
        edge, abs(v.shakeX), stripe, shift, style.palette.hazard, style.palette.hazardStripe, EDGE_LINE_DP * v.dp,
    )
}

/**
 * A band of 45 degree [stripe] stripes, [stripePx] wide, over a [fill] background, from [edge] down to the bottom of
 * the canvas and across its width plus [overscan] pixels on each side. A line of [edgeLinePx] in the stripe color
 * runs along the edge. [shift] slides the stripes sideways, and is taken modulo the stripe pitch by the caller.
 */
internal fun DrawScope.drawStripes(
    edge: Float,
    overscan: Float,
    stripePx: Float,
    shift: Float,
    fill: Color,
    stripe: Color,
    edgeLinePx: Float,
) {
    val left = -overscan
    val right = size.width + overscan
    val top = edge.coerceIn(0f, size.height)
    val bottom = size.height
    if (top >= bottom) return
    drawRect(fill, Offset(left, edge), Size(right - left, bottom - edge))
    val pitch = 2f * stripePx * SQRT_2
    clipRect(left, top, right, bottom) {
        // Each stripe is the line x + y = c. Anchoring c to the screen keeps the pattern still while the edge moves.
        // The ends reach one stripe past the clip so the butt caps never leave a corner bare.
        var c = ((left + top) / pitch).toInt() * pitch - pitch + shift
        while (c < right + bottom + pitch) {
            drawLine(
                stripe,
                Offset(c - bottom - stripePx, bottom + stripePx), Offset(c - top + stripePx, top - stripePx),
                strokeWidth = stripePx,
            )
            c += pitch
        }
    }
    drawRect(stripe, Offset(left, edge), Size(right - left, edgeLinePx))
}

/**
 * The stripes of the menu, onboarding and summary scenes, which stand still, from [edge] down to [bottom] at [alpha].
 * The scene's own ground shows below [bottom].
 */
internal fun DrawScope.drawSceneStripes(p: MinePalette, edge: Float, bottom: Float, alpha: Float = 1f) {
    clipRect(0f, 0f, size.width, bottom) {
        drawStripes(
            edge, 0f, STRIPE_DP * density, 0f, p.hazard.copy(alpha = alpha), p.hazardStripe.copy(alpha = alpha),
            EDGE_LINE_DP * density,
        )
    }
}

private val SQRT_2 = sqrt(2f)
private const val STRIPE_DP = 8f
private const val EDGE_LINE_DP = 2f
private const val STRIPE_DRIFT = 0.6f
