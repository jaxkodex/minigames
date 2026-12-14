package pe.net.libre.minigames.slidepuzzle

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import pe.net.libre.minigames.core.ui.ForegroundEffect
import pe.net.libre.minigames.core.ui.GameHost
import pe.net.libre.minigames.core.ui.MiniGame
import pe.net.libre.minigames.slidepuzzle.data.Store
import pe.net.libre.minigames.slidepuzzle.logic.Board
import pe.net.libre.minigames.slidepuzzle.ui.components.PuzzleBoard
import pe.net.libre.minigames.slidepuzzle.ui.screens.GameScreen
import pe.net.libre.minigames.slidepuzzle.ui.screens.StartScreen
import pe.net.libre.minigames.slidepuzzle.ui.screens.WinScreen

object SlidePuzzleGame : MiniGame {
    override val id = "slidepuzzle"
    override val title = "Slide puzzle"
    override val tagline = "Put the tiles back in order."

    @Composable
    override fun Thumbnail(modifier: Modifier) {
        PuzzleBoard(Board.solved(3, 3), onTap = {}, onSwipe = {}, modifier = modifier, enabled = false)
    }

    @Composable
    override fun Content(host: GameHost) {
        val vm = viewModel(key = id) { GameViewModel(Store(host.storage)) }
        ForegroundEffect(onForeground = vm::onForeground, onBackground = vm::onBackground)

        val game = vm.game
        when (vm.screen) {
            // No BackHandler here: back on the start screen falls through to the app and closes the game.
            Screen.START -> StartScreen(
                selected = vm.selectedSide,
                bests = vm.bests,
                canResume = game != null && !game.isWon,
                onSelect = vm::selectSide,
                onPlay = { vm.newGame() },
                onResume = vm::resumeGame,
                onExit = host::exit,
            )

            Screen.GAME -> if (game != null) {
                BackHandler(onBack = { if (vm.paused) vm.resume() else vm.leaveGame() })
                GameScreen(
                    game = game,
                    paused = vm.paused,
                    onPause = vm::pause,
                    onResume = vm::resume,
                    onQuit = { vm.leaveGame(); host.exit() },
                    bests = vm.bests,
                    selectedSide = vm.selectedSide,
                    onSelectSide = vm::selectSide,
                    onTap = vm::tap,
                    onSwipe = vm::swipe,
                    onBack = vm::leaveGame,
                    onRestart = vm::restart,
                    onNewGame = { vm.newGame(it) },
                )
            }

            Screen.WIN -> vm.win?.let { result ->
                BackHandler(onBack = vm::leaveWin)
                WinScreen(
                    result = result,
                    onPlayAgain = { vm.newGame(result.side) },
                    onChangeSize = vm::leaveWin,
                )
            }
        }
    }
}
