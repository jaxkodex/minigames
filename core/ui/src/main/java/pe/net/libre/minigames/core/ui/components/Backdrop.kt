package pe.net.libre.minigames.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import pe.net.libre.minigames.core.ui.theme.BlobPink
import pe.net.libre.minigames.core.ui.theme.BlobYellow
import pe.net.libre.minigames.core.ui.theme.Ground

/** Mint ground with two soft blobs, shared by every screen. */
@Composable
fun Backdrop(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Ground)
            blob(BlobYellow, 130.dp.toPx(), Offset(size.width * 0.0f, size.height * 0.62f))
            blob(BlobPink, 110.dp.toPx(), Offset(size.width, size.height * 0.04f))
        }
        content()
    }
}

private fun DrawScope.blob(color: androidx.compose.ui.graphics.Color, radius: Float, center: Offset) {
    drawCircle(color.copy(alpha = 0.55f), radius, center)
}
