package pe.net.libre.minigames.minesweeper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pe.net.libre.minigames.core.ui.theme.Accent
import pe.net.libre.minigames.core.ui.theme.Hues
import pe.net.libre.minigames.core.ui.theme.Ink
import pe.net.libre.minigames.core.ui.theme.InkSoft
import pe.net.libre.minigames.minesweeper.logic.GameState
import pe.net.libre.minigames.minesweeper.logic.Status
import kotlin.math.min

private val ClosedFace = Color.White
private val ClosedLip = Color(0xFFDEE2E3)
private val OpenFace = Color(0xFFC4E6E1)
private val TrayLip = Color(0x3816323A)
private val TrayRadius = 24.dp
private val TrayLipHeight = 8.dp
private const val MAX_ZOOM = 4f

private val NumberColors = listOf(
    Color.Unspecified,
    Hues.Blue, Color(0xFF1C9C7F), Hues.Coral, Hues.Violet,
    Color(0xFFC47400), Color(0xFF0E8FA6), Ink, InkSoft,
)

/** Where cells sit inside a board of a given pixel size. */
private data class Geometry(
    /** Size of everything drawn, tray included. Taller than [viewHeight] when the board scrolls. */
    val width: Float,
    val height: Float,
    /** The window onto the board. */
    val viewHeight: Float,
    val rows: Int,
    val cols: Int,
    val pad: Float,
    val stride: Float,
) {
    val left = pad
    val top = pad

    /** The cell under a point in unzoomed board pixels, or -1 for the tray around the cells. */
    fun cellAt(x: Float, y: Float): Int {
        val c = ((x - left) / stride).toInt().takeIf { x >= left && it < cols } ?: return -1
        val r = ((y - top) / stride).toInt().takeIf { y >= top && it < rows } ?: return -1
        return r * cols + c
    }
}

/**
 * The board. Drawn on one canvas, so a 16 x 30 board costs a single draw pass.
 *
 * It fits itself inside the space it is given, then pinch zooms and pans within its own bounds.
 * With [interactive] false it is a still picture, used for the picker card and the start screen.
 */
@Composable
fun Minefield(
    game: GameState,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    onTap: (Int) -> Unit = {},
    onLongPress: (Int) -> Unit = {},
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.TopCenter) {
        val lip = if (interactive) TrayLipHeight else 0.dp
        val availW = constraints.maxWidth.toFloat()
        val availH = constraints.maxHeight.toFloat() - with(density) { lip.toPx() }
        val pad = min(with(density) { 10.dp.toPx() }, availW * 0.045f)
        val fitWidth = (availW - 2 * pad) / game.cols
        val fitHeight = (availH - 2 * pad) / game.rows
        // Portrait fills the width, so a tall board gets readable cells and scrolls.
        // Landscape and square spaces fit the whole board instead.
        val stride = if (availW >= availH) min(fitWidth, fitHeight) else fitWidth
        val widthPx = stride * game.cols + 2 * pad
        val heightPx = stride * game.rows + 2 * pad
        val viewHeightPx = min(heightPx, availH)
        val geometry = Geometry(widthPx, heightPx, viewHeightPx, game.rows, game.cols, pad, stride)
        val width = with(density) { widthPx.toDp() }
        val height = with(density) { viewHeightPx.toDp() }
        val contentHeight = with(density) { heightPx.toDp() }
        val radius = if (interactive) TrayRadius else width * 0.12f

        Box(Modifier.size(width, height + lip)) {
            if (interactive) {
                Box(
                    Modifier.offset(y = lip).size(width, height).background(TrayLip, RoundedCornerShape(radius)),
                )
            }
            ZoomLayer(
                game, geometry, width, contentHeight, interactive, onTap, onLongPress,
                Modifier.size(width, height).clip(RoundedCornerShape(radius)).background(Ink),
            )
        }
    }
}

@Composable
private fun ZoomLayer(
    game: GameState,
    geometry: Geometry,
    contentWidth: Dp,
    contentHeight: Dp,
    interactive: Boolean,
    onTap: (Int) -> Unit,
    onLongPress: (Int) -> Unit,
    modifier: Modifier,
) {
    var scale by remember(game.seed) { mutableFloatStateOf(1f) }
    var offset by remember(game.seed) { mutableStateOf(Offset.Zero) }
    val tap by rememberUpdatedState(onTap)
    val longPress by rememberUpdatedState(onLongPress)
    val haptics = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val numbers = remember(geometry.stride, measurer) {
        val style = TextStyle(fontSize = with(density) { (geometry.stride * 0.56f).toSp() }, fontWeight = FontWeight.Black)
        List(9) { n -> if (n == 0) null else measurer.measure(n.toString(), style) }
    }
    val description = "Minefield, ${game.rows} rows by ${game.cols} columns, ${game.minesLeft} mines left"

    val gestures = if (!interactive) Modifier else Modifier
        .pointerInput(geometry) {
            detectTransformGestures { centroid, pan, zoom, _ ->
                val next = (scale * zoom).coerceIn(1f, MAX_ZOOM)
                val moved = centroid - (centroid - offset) * (next / scale) + pan
                scale = next
                // Keep the board covering the viewport: no empty margins when zoomed in.
                offset = Offset(
                    moved.x.coerceIn(geometry.width - geometry.width * next, 0f),
                    moved.y.coerceIn(geometry.viewHeight - geometry.height * next, 0f),
                )
            }
        }
        .pointerInput(geometry) {
            detectTapGestures(
                onTap = { p ->
                    val local = (p - offset) / scale
                    val cell = geometry.cellAt(local.x, local.y)
                    if (cell >= 0) tap(cell)
                },
                onLongPress = { p ->
                    val local = (p - offset) / scale
                    val cell = geometry.cellAt(local.x, local.y)
                    if (cell >= 0) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        longPress(cell)
                    }
                },
            )
        }

    Box(modifier.then(gestures).semantics { contentDescription = description }) {
        Canvas(
            Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .size(contentWidth, contentHeight)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        ) {
            drawField(game, geometry, numbers)
        }
    }
}

private fun DrawScope.drawField(game: GameState, g: Geometry, numbers: List<TextLayoutResult?>) {
    val gap = g.stride * 0.1f
    val cell = g.stride - gap
    val corner = CornerRadius(cell * 0.22f)
    val lipHeight = cell * 0.1f
    val lost = game.status == Status.LOST
    for (index in 0 until game.rows * game.cols) {
        val x = g.left + (index % game.cols) * g.stride + gap / 2
        val y = g.top + (index / game.cols) * g.stride + gap / 2
        val topLeft = Offset(x, y)
        val center = Offset(x + cell / 2, y + cell / 2)
        val open = game.isOpen(index)
        when {
            open && game.isMine(index) -> {
                drawRoundRect(Accent, topLeft, Size(cell, cell), corner)
                drawMine(center, cell * 0.3f, Color.White, Accent)
            }
            open -> {
                drawRoundRect(OpenFace, topLeft, Size(cell, cell), corner)
                val n = game.adjacentMines(index)
                numbers.getOrNull(n)?.let { text ->
                    drawText(
                        text, NumberColors[n],
                        Offset(center.x - text.size.width / 2f, center.y - text.size.height / 2f),
                    )
                }
            }
            else -> {
                drawRoundRect(ClosedLip, topLeft, Size(cell, cell), corner)
                drawRoundRect(ClosedFace, topLeft, Size(cell, cell - lipHeight), corner)
                val faceCenter = Offset(center.x, center.y - lipHeight / 2)
                when {
                    game.isFlagged(index) -> drawFlag(faceCenter, cell * 0.58f, Accent)
                    lost && game.isMine(index) -> drawMine(faceCenter, cell * 0.3f, Ink, Color.White)
                }
            }
        }
    }
}

/** A mine: a disc with eight spokes and a small highlight. [radius] is the disc's. */
internal fun DrawScope.drawMine(center: Offset, radius: Float, color: Color, highlight: Color) {
    val spoke = radius * 1.65f
    val width = radius * 0.36f
    for (i in 0 until 4) {
        val angle = Math.PI / 4 * i
        val dx = (Math.cos(angle) * spoke).toFloat()
        val dy = (Math.sin(angle) * spoke).toFloat()
        drawLine(color, Offset(center.x - dx, center.y - dy), Offset(center.x + dx, center.y + dy), width, StrokeCap.Round)
    }
    drawCircle(color, radius, center)
    drawCircle(highlight, radius * 0.28f, Offset(center.x - radius * 0.35f, center.y - radius * 0.35f))
}

/** A pennant on a pole, in a square of side [size] centered on [center]. */
internal fun DrawScope.drawFlag(center: Offset, size: Float, color: Color) {
    val f = size / 20f
    val ox = center.x - size / 2
    val oy = center.y - size / 2
    drawRect(color, Offset(ox + 5 * f, oy + 2 * f), Size(2 * f, 16 * f))
    drawPath(
        Path().apply {
            moveTo(ox + 7 * f, oy + 3 * f)
            lineTo(ox + 16 * f, oy + 6.5f * f)
            lineTo(ox + 7 * f, oy + 10 * f)
            close()
        },
        color,
    )
}
