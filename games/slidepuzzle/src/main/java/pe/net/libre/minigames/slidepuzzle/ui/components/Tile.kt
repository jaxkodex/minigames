package pe.net.libre.minigames.slidepuzzle.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import pe.net.libre.minigames.core.ui.theme.Hues
import pe.net.libre.minigames.core.ui.theme.Ink

enum class TileHue(val color: Color, val darkText: Boolean) {
    CORAL(Hues.Coral, false),
    ORANGE(Hues.Orange, true),
    YELLOW(Hues.Yellow, true),
    GREEN(Hues.Green, true),
    BLUE(Hues.Blue, false),
    VIOLET(Hues.Violet, false),
    PINK(Hues.Pink, false);

    companion object {
        private val rows = mapOf(
            3 to listOf(CORAL, YELLOW, BLUE),
            4 to listOf(CORAL, YELLOW, BLUE, PINK),
            5 to listOf(CORAL, ORANGE, YELLOW, BLUE, PINK),
            6 to listOf(CORAL, ORANGE, YELLOW, BLUE, VIOLET, PINK),
        )

        /** Hue by the tile's goal row, so the solved board reads as bands of color. */
        fun forTile(number: Int, width: Int, height: Int): TileHue {
            val palette = rows[height] ?: rows.getValue(4)
            val row = ((number - 1) / width).coerceIn(0, palette.lastIndex)
            return palette[row]
        }
    }
}

/**
 * One puzzle tile. The board lays tiles out and knows nothing about what a tile draws,
 * so a later version can swap the face for an image slice here.
 */
@Composable
fun Tile(
    number: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    hue: TileHue = TileHue.CORAL,
) = TileFace(number.toString(), size, modifier, hue)

@Composable
fun TileFace(
    label: String,
    size: Dp,
    modifier: Modifier = Modifier,
    hue: TileHue = TileHue.CORAL,
) {
    val fontSize = with(LocalDensity.current) { (size * 0.46f).toSp() }
    Box(
        modifier
            .size(size)
            .drawBehind {
                val r = CornerRadius(this.size.minDimension * 0.24f)
                val face = Size(this.size.width, this.size.height * 0.92f)
                // Darker lip under the face gives the pressed-key edge.
                drawRoundRect(hue.color, cornerRadius = r)
                drawRoundRect(Color.Black.copy(alpha = 0.16f), cornerRadius = r)
                drawRoundRect(hue.color, size = face, cornerRadius = r)
                drawRoundRect(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                        endY = face.height * 0.55f,
                    ),
                    size = face,
                    cornerRadius = r,
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (hue.darkText) Ink else Color.White,
            style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.Black),
            maxLines = 1,
            modifier = Modifier.offset(y = -(size * 0.04f)),
        )
    }
}
