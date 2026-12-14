package pe.net.libre.minigames.slidepuzzle.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.slidepuzzle.data.BestScore
import pe.net.libre.minigames.slidepuzzle.logic.Board
import pe.net.libre.minigames.slidepuzzle.logic.PuzzleSpec
import pe.net.libre.minigames.core.ui.components.Backdrop
import pe.net.libre.minigames.core.ui.components.ButtonTone
import pe.net.libre.minigames.core.ui.components.GameIconButton
import pe.net.libre.minigames.core.ui.components.IconKind
import pe.net.libre.minigames.slidepuzzle.ui.components.PuzzleBoard
import pe.net.libre.minigames.core.ui.components.GameButton
import pe.net.libre.minigames.slidepuzzle.ui.components.SizeChip
import pe.net.libre.minigames.core.ui.components.Stat
import pe.net.libre.minigames.slidepuzzle.ui.components.TileFace
import pe.net.libre.minigames.slidepuzzle.ui.components.TileHue
import pe.net.libre.minigames.core.ui.formatTimeOrDash
import pe.net.libre.minigames.core.ui.theme.Ink
import pe.net.libre.minigames.core.ui.theme.InkSoft

@Composable
fun SizePicker(
    selected: Int,
    bests: Map<Int, BestScore>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (side in PuzzleSpec.MIN_SIDE..PuzzleSpec.MAX_SIDE) {
            SizeChip(
                side = side,
                best = formatTimeOrDash(bests[side]?.timeMillis),
                selected = side == selected,
                onClick = { onSelect(side) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Logo() {
    Row(Modifier.rotate(-2f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val hues = listOf(TileHue.CORAL, TileHue.ORANGE, TileHue.GREEN, TileHue.BLUE, TileHue.VIOLET)
        "SLIDE".forEachIndexed { i, c -> TileFace(c.toString(), 54.dp, hue = hues[i]) }
    }
}

@Composable
fun StartScreen(
    selected: Int,
    bests: Map<Int, BestScore>,
    canResume: Boolean,
    onSelect: (Int) -> Unit,
    onPlay: () -> Unit,
    onResume: () -> Unit,
    onExit: () -> Unit,
) {
    Backdrop {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val landscape = maxWidth > maxHeight
            val best = bests[selected] ?: BestScore()
            val preview: @Composable (Modifier) -> Unit = { m ->
                PuzzleBoard(
                    board = Board.solved(selected, selected),
                    onTap = {}, onSwipe = {}, enabled = false,
                    modifier = m.rotate(1.5f),
                )
            }
            val controls: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "PICK A SIZE", color = InkSoft, fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp,
                    )
                    SizePicker(selected, bests, onSelect)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Stat("Best time", formatTimeOrDash(best.timeMillis), Modifier.weight(1f))
                        Stat("Fewest moves", best.moves?.toString() ?: "—", Modifier.weight(1f))
                    }
                    GameButton("Play $selected×$selected", onPlay, Modifier.fillMaxWidth())
                    if (canResume) {
                        GameButton("Resume game", onResume, Modifier.fillMaxWidth(), ButtonTone.Ghost)
                    }
                }
            }
            if (landscape) {
                Row(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Logo()
                        Box(Modifier.padding(top = 16.dp).weight(1f, fill = false)) {
                            preview(Modifier.size(180.dp))
                        }
                    }
                    Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) { controls() }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        GameIconButton(IconKind.Back, "Back to all games", onExit)
                    }
                    Logo()
                    Text(
                        "one more round?", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp),
                    )
                    Box(Modifier.padding(vertical = 24.dp)) {
                        preview(Modifier.widthIn(max = 240.dp).fillMaxWidth(0.62f))
                    }
                    controls()
                }
            }
            if (landscape) {
                GameIconButton(
                    IconKind.Back, "Back to all games", onExit,
                    Modifier.align(Alignment.TopStart).padding(16.dp),
                )
            }
        }
    }
}
