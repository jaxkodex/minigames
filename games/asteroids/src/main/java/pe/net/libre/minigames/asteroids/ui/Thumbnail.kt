package pe.net.libre.minigames.asteroids.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import pe.net.libre.minigames.core.ui.theme.Arcade

/** Static picker preview: a ship, a few rocks and a shot, on the arcade ground. Drawn on a 92 x 92 grid. */
@Composable
fun AsteroidsThumbnail(modifier: Modifier) {
    Canvas(modifier.clip(RoundedCornerShape(percent = 24)).background(Arcade.Ground)) {
        val s = size.minDimension / 92f
        val stroke = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun poly(vararg p: Float) = Path().apply {
            moveTo(p[0] * s, p[1] * s)
            for (i in 1 until p.size / 2) lineTo(p[i * 2] * s, p[i * 2 + 1] * s)
            close()
        }
        drawPath(poly(46f, 38f, 52f, 54f, 46f, 51f, 40f, 54f), Arcade.Vector, style = stroke)
        drawPath(poly(12f, 16f, 24f, 12f, 32f, 22f, 28f, 34f, 16f, 34f, 8f, 26f), Arcade.Vector, style = stroke)
        drawPath(poly(66f, 62f, 78f, 60f, 84f, 70f, 78f, 82f, 66f, 80f, 62f, 70f), Arcade.Vector, style = stroke)
        drawPath(poly(70f, 14f, 76f, 12f, 78f, 18f, 73f, 21f), Arcade.Vector, style = stroke)
        drawLine(Arcade.Vector, Offset(46f * s, 30f * s), Offset(46f * s, 22f * s), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
    }
}
