package pe.net.libre.minigames.slidepuzzle.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import pe.net.libre.minigames.core.ui.components.ConfettiBurst
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import pe.net.libre.minigames.core.ui.components.Confetti
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.slidepuzzle.WinResult
import pe.net.libre.minigames.slidepuzzle.logic.Board
import pe.net.libre.minigames.core.ui.components.Backdrop
import pe.net.libre.minigames.core.ui.components.ButtonTone
import pe.net.libre.minigames.slidepuzzle.ui.components.PuzzleBoard
import pe.net.libre.minigames.core.ui.components.GameButton
import pe.net.libre.minigames.core.ui.components.Stat
import pe.net.libre.minigames.core.ui.formatTime
import pe.net.libre.minigames.core.ui.formatTimeOrDash
import pe.net.libre.minigames.core.ui.theme.Ink
import pe.net.libre.minigames.core.ui.theme.InkSoft

@Composable
fun WinScreen(result: WinResult, onPlayAgain: () -> Unit, onChangeSize: () -> Unit) {
    val side = result.side
    var trophyCenter by remember { mutableStateOf(Offset.Unspecified) }
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 220f)) }
    Backdrop {
        Confetti(Modifier.fillMaxSize())
        ConfettiBurst(trophyCenter, Modifier.fillMaxSize())
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val landscape = maxWidth > maxHeight
            val trophy: @Composable () -> Unit = {
                PuzzleBoard(
                    Board.solved(side, side), {}, {},
                    Modifier.size(if (landscape) 150.dp else 170.dp).rotate(-3f)
                        .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                        .onGloballyPositioned { trophyCenter = it.boundsInRoot().center },
                    enabled = false,
                )
            }
            val body: @Composable () -> Unit = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        "Solved!", color = Ink, fontSize = 52.sp, fontWeight = FontWeight.Black,
                        modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                    )
                    Text(
                        "$side×$side done.", color = InkSoft, fontSize = 18.sp,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Stat("Time", formatTime(result.timeMillis), Modifier.weight(1f), result.newBestTime)
                        Stat("Moves", result.moves.toString(), Modifier.weight(1f), result.newBestMoves)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Stat("Best time", formatTimeOrDash(result.best.timeMillis), Modifier.weight(1f))
                        Stat("Fewest moves", result.best.moves?.toString() ?: "—", Modifier.weight(1f))
                    }
                    GameButton("Play again", onPlayAgain, Modifier.fillMaxWidth().padding(top = 8.dp))
                    GameButton("Change size", onChangeSize, Modifier.fillMaxWidth(), ButtonTone.Ghost)
                }
            }
            if (landscape) {
                Row(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    trophy()
                    Column(Modifier.weight(1f).widthIn(max = 420.dp).verticalScroll(rememberScrollState())) { body() }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                ) {
                    trophy()
                    body()
                }
            }
        }
    }
}
