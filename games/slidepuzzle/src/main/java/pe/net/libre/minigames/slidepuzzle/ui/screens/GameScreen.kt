package pe.net.libre.minigames.slidepuzzle.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import pe.net.libre.minigames.core.ui.components.ConfettiBurst
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import pe.net.libre.minigames.core.ui.components.PauseOverlay
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.slidepuzzle.data.BestScore
import pe.net.libre.minigames.slidepuzzle.logic.Direction
import pe.net.libre.minigames.slidepuzzle.logic.GameState
import pe.net.libre.minigames.core.ui.components.Backdrop
import pe.net.libre.minigames.core.ui.components.ButtonTone
import pe.net.libre.minigames.core.ui.components.IconKind
import pe.net.libre.minigames.slidepuzzle.ui.components.PuzzleBoard
import pe.net.libre.minigames.core.ui.components.GameButton
import pe.net.libre.minigames.core.ui.components.GameIconButton
import pe.net.libre.minigames.core.ui.components.Stat
import pe.net.libre.minigames.core.ui.formatTime
import pe.net.libre.minigames.core.ui.theme.Ground
import pe.net.libre.minigames.core.ui.theme.Ink
import pe.net.libre.minigames.core.ui.theme.InkSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(
    game: GameState,
    paused: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onQuit: () -> Unit,
    bests: Map<Int, BestScore>,
    selectedSide: Int,
    onSelectSide: (Int) -> Unit,
    onTap: (Int) -> Unit,
    onSwipe: (Direction) -> Unit,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onNewGame: (Int) -> Unit,
) {
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val side = game.spec.width
    var boardCenter by remember { mutableStateOf(Offset.Unspecified) }

    Backdrop {
        Box(Modifier.fillMaxSize().then(if (paused) Modifier.blur(4.dp) else Modifier)) {
            if (game.isWon) ConfettiBurst(boardCenter, Modifier.fillMaxSize())
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                val landscape = maxWidth > maxHeight
                val board: @Composable (Modifier) -> Unit = { m ->
                    PuzzleBoard(
                        game.board, onTap, onSwipe,
                        m.onGloballyPositioned { boardCenter = it.boundsInRoot().center },
                        celebrating = game.isWon,
                    )
                }
                val header: @Composable () -> Unit = {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GameIconButton(IconKind.Back, "Back to start", onBack)
                        Text("$side×$side", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        GameIconButton(IconKind.Pause, "Pause", onPause)
                    }
                }
                val stats: @Composable () -> Unit = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Stat("Moves", game.moves.toString(), Modifier.weight(1f))
                        Stat("Time", formatTime(game.elapsedMillis), Modifier.weight(1f))
                    }
                }
                val hint: @Composable () -> Unit = {
                    Text(
                        "TAP A TILE OR SWIPE THE BOARD",
                        color = InkSoft, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                val actions: @Composable () -> Unit = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GameButton("Restart", onRestart, Modifier.weight(1f), ButtonTone.Soft)
                        GameButton("New game", { sheetOpen = true }, Modifier.weight(1f), ButtonTone.Soft)
                    }
                }

                if (landscape) {
                    Row(
                        Modifier.fillMaxSize().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        board(Modifier.fillMaxHeight())
                        Column(
                            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                        ) {
                            header(); stats(); hint(); actions()
                        }
                    }
                } else {
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        header()
                        stats()
                        board(Modifier.fillMaxWidth())
                        hint()
                        actions()
                    }
                }
            }
        }
        if (paused) {
          PauseOverlay(
              timeText = formatTime(game.elapsedMillis),
              secondaryLabel = "Restart this board",
              onResume = onResume,
              onSecondary = onRestart,
              onQuit = onQuit,
          )
        }
    }

    if (sheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = androidx.compose.ui.graphics.Color.White,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Start a new game?", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
                Text(
                    if (game.moves > 0) "Your ${game.moves} moves on this board will be lost."
                    else "This board has no moves yet.",
                    color = InkSoft, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                )
                SizePicker(selectedSide, bests, onSelectSide, Modifier.padding(vertical = 8.dp))
                GameButton(
                    "New $selectedSide×$selectedSide game",
                    { sheetOpen = false; onNewGame(selectedSide) },
                    Modifier.fillMaxWidth(),
                )
                GameButton("Keep playing", { sheetOpen = false }, Modifier.fillMaxWidth(), ButtonTone.Ghost)
            }
        }
    }
}
