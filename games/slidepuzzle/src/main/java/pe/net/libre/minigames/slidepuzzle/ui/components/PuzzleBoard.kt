package pe.net.libre.minigames.slidepuzzle.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pe.net.libre.minigames.slidepuzzle.logic.Board
import pe.net.libre.minigames.slidepuzzle.logic.Direction
import pe.net.libre.minigames.core.ui.theme.Ink as BoardColor
import kotlin.math.abs

private const val NO_TILE = -1

/**
 * Lays out the board tray and moves tiles between cells. What a tile looks like is
 * decided by [tile], so the layout does not depend on tile content.
 *
 * Feel: tiles dip when pressed, follow the finger during a swipe, spring into place
 * with a small overshoot, tick on every slide, and the tray shakes on a move that
 * can't happen.
 */
@Composable
fun PuzzleBoard(
    board: Board,
    onTap: (Int) -> Unit,
    onSwipe: (Direction) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    celebrating: Boolean = false,
    tile: @Composable (number: Int, size: Dp) -> Unit = { number, size ->
        Tile(number, size, hue = TileHue.forTile(number, board.width, board.height))
    },
) {
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnSwipe by rememberUpdatedState(onSwipe)
    val currentBoard by rememberUpdatedState(board)
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var pressedIndex by remember { mutableIntStateOf(NO_TILE) }
    // Live swipe: the tile at dragIndex trails the finger by dragPx along dragDir.
    var dragIndex by remember { mutableIntStateOf(NO_TILE) }
    var dragDir by remember { mutableIntStateOf(0) }
    var dragPx by remember { mutableFloatStateOf(0f) }
    val shake = remember { Animatable(0f) }

    LaunchedEffect(celebrating) {
        if (celebrating) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    fun rejectFeedback() {
        view.performHapticFeedback(HapticFeedbackConstants.REJECT)
        scope.launch {
            for (target in listOf(-1f, 1f, -0.6f, 0.6f, 0f)) {
                shake.animateTo(target, tween(40))
            }
        }
    }

    BoxWithConstraints(
        modifier
            .aspectRatio(1f)
            .graphicsLayer { translationX = shake.value * 8.dp.toPx() }
            .background(BoardColor, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp)),
    ) {
        val side = minOf(maxWidth, maxHeight)
        val n = board.width
        val pad = side * 0.03f
        val gap = side * 0.018f
        val cell = (side - pad * 2 - gap * (n - 1)) / n
        val pitchPx = with(density) { (cell + gap).toPx() }
        val padPx = with(density) { pad.toPx() }
        val swipeThresholdPx = pitchPx * 0.3f

        fun origin(index: Int): IntOffset = with(density) {
            IntOffset(
                (pad + (cell + gap) * board.colOf(index)).roundToPx(),
                (pad + (cell + gap) * board.rowOf(index)).roundToPx(),
            )
        }

        fun dirVector(d: Int) = when (Direction.entries[d]) {
            Direction.LEFT -> -1f to 0f
            Direction.RIGHT -> 1f to 0f
            Direction.UP -> 0f to -1f
            Direction.DOWN -> 0f to 1f
        }

        Box(
            Modifier
                .size(side)
                .pointerInput(enabled, n) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onPress = { p ->
                            val col = ((p.x - padPx) / pitchPx).toInt().coerceIn(0, n - 1)
                            val row = ((p.y - padPx) / pitchPx).toInt().coerceIn(0, n - 1)
                            val index = currentBoard.indexOf(row, col)
                            if (currentBoard.canMove(index)) pressedIndex = index
                            tryAwaitRelease()
                            pressedIndex = NO_TILE
                        },
                        onTap = { p ->
                            val col = ((p.x - padPx) / pitchPx).toInt().coerceIn(0, n - 1)
                            val row = ((p.y - padPx) / pitchPx).toInt().coerceIn(0, n - 1)
                            val index = currentBoard.indexOf(row, col)
                            if (currentBoard.canMove(index)) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                currentOnTap(index)
                            } else {
                                rejectFeedback()
                            }
                        },
                    )
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    var dx = 0f
                    var dy = 0f
                    var locked: Direction? = null // direction locks once the finger commits, and never flips
                    val lockPx = 10.dp.toPx()
                    fun reset() {
                        dragIndex = NO_TILE; dragPx = 0f
                    }
                    detectDragGestures(
                        onDragStart = { dx = 0f; dy = 0f; locked = null; pressedIndex = NO_TILE },
                        onDragCancel = { reset() },
                        onDragEnd = {
                            val dir = if (dragIndex == NO_TILE) null else Direction.entries[dragDir]
                            val committed = dir != null && dragPx >= swipeThresholdPx
                            reset()
                            if (committed) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                currentOnSwipe(dir!!)
                            } else if (dir == null && maxOf(abs(dx), abs(dy)) >= swipeThresholdPx) {
                                rejectFeedback() // swiped toward a wall or away from the blank
                            }
                        },
                    ) { change, drag ->
                        change.consume()
                        dx += drag.x
                        dy += drag.y
                        if (locked == null) {
                            if (maxOf(abs(dx), abs(dy)) < lockPx) return@detectDragGestures
                            locked = when {
                                abs(dx) > abs(dy) -> if (dx < 0) Direction.LEFT else Direction.RIGHT
                                else -> if (dy < 0) Direction.UP else Direction.DOWN
                            }
                        }
                        val dir = locked!!
                        val target = currentBoard.swipeTarget(dir)
                        if (target == NO_TILE) {
                            reset()
                        } else {
                            val (vx, vy) = dirVector(dir.ordinal)
                            dragIndex = target
                            dragDir = dir.ordinal
                            dragPx = (dx * vx + dy * vy).coerceIn(0f, pitchPx)
                        }
                    }
                },
        ) {
            // Empty slots under the tiles, so a sliding tile never reveals the tray.
            for (i in 0 until board.cellCount) {
                Box(
                    Modifier
                        .offset { origin(i) }
                        .size(cell)
                        .background(Color.White.copy(alpha = 0.07f), RoundedCornerShape(percent = 24)),
                )
            }
            for (i in 0 until board.cellCount) {
                val number = board[i]
                if (number == Board.BLANK) continue
                key(number) {
                    val dragging = dragIndex == i
                    val base = origin(i)
                    val target = if (dragging) {
                        val (vx, vy) = dirVector(dragDir)
                        IntOffset(base.x + (vx * dragPx).toInt(), base.y + (vy * dragPx).toInt())
                    } else base
                    val offset by animateIntOffsetAsState(
                        target,
                        // Follow the finger exactly, then spring into the final cell.
                        if (dragging) snap() else spring(dampingRatio = 0.62f, stiffness = 520f),
                        label = "tile",
                    )
                    val lifted = pressedIndex == i || dragging
                    val scale by animateFloatAsState(
                        if (lifted) 0.93f else 1f,
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        label = "press",
                    )
                    val movable = board.canMove(i)
                    // Win: every tile hops in a diagonal wave from the top-left.
                    val hop = remember { Animatable(0f) }
                    LaunchedEffect(celebrating) {
                        if (celebrating) {
                            delay((board.rowOf(i) + board.colOf(i)) * 70L)
                            hop.animateTo(1f, tween(120))
                            hop.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 380f))
                        }
                    }
                    Box(
                        Modifier
                            .offset { offset }
                            .graphicsLayer {
                                scaleX = scale * (1f + 0.12f * hop.value)
                                scaleY = scale * (1f + 0.12f * hop.value)
                                translationY = -hop.value * pitchPx * 0.3f
                            }
                            .clearAndSetSemantics {
                                contentDescription =
                                    "Tile $number, " + if (movable) "can move" else "cannot move"
                                role = Role.Button
                                if (enabled) onClick { currentOnTap(currentBoard.tiles.indexOf(number)); true }
                            },
                    ) { tile(number, cell) }
                }
            }
        }
    }
}
