package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip

/** Static picker preview: Moth on a slab in the shaft, with the hazard strip at the bottom. */
@Composable
fun SinkingMineThumbnail(modifier: Modifier) {
    val s = rememberSprites()
    Canvas(modifier.clip(RoundedCornerShape(percent = 24))) {
        val bgH = s.bg.height * size.width / s.bg.width
        drawSprite(s.bg, 0f, (size.height - bgH) / 2, size.width, bgH)
        val moth = size.minDimension * 0.62f
        val mothTop = size.height * 0.2f
        val w = size.width * 0.72f
        val h = w * s.platform.height / s.platform.width
        // Feet (row 242 of 256) on the slab's walking line (row 20 of its art).
        val feet = mothTop + moth * 242f / 256f
        drawSprite(s.platform, (size.width - w) / 2, feet - h * 20f / s.platform.height, w, h)
        drawSprite(s.idle, (size.width - moth) / 2, mothTop, moth, moth)
        // The tide along the bottom, so the card shows what the game is about.
        val tide = size.width * s.hazard.height / s.hazard.width
        drawSprite(s.hazard, 0f, size.height - tide, size.width, tide)
    }
}
