package pe.net.libre.minigames.minesweeper

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import pe.net.libre.minigames.core.ui.ForegroundEffect
import pe.net.libre.minigames.core.ui.GameHost
import pe.net.libre.minigames.core.ui.MiniGame
import pe.net.libre.minigames.minesweeper.data.Store
import pe.net.libre.minigames.minesweeper.ui.GameScreen
import pe.net.libre.minigames.minesweeper.ui.Minefield
import pe.net.libre.minigames.minesweeper.ui.StartScreen
import pe.net.libre.minigames.minesweeper.ui.previewGame

object MinesweeperGame : MiniGame {
    override val id = "minesweeper"
    override val title = "Minesweeper"
    override val tagline = "Clear the board, skip the mines."

    @Composable
    override fun Thumbnail(modifier: Modifier) {
        val game = remember { previewGame() }
        Minefield(game, modifier, interactive = false)
    }

    @Composable
    override fun Content(host: GameHost) {
        val vm = viewModel(key = id) { MinesweeperViewModel(Store(host.storage)) }
        ForegroundEffect(onForeground = vm::onForeground, onBackground = vm::onBackground)

        val game = vm.game
        when {
            // No BackHandler here: back on the start screen falls through to the app and closes the game.
            vm.screen == Screen.START || game == null -> StartScreen(
                selected = vm.difficulty,
                bests = vm.bests,
                onSelect = vm::selectDifficulty,
                onPlay = { vm.newGame() },
                onExit = host::exit,
            )

            else -> {
                BackHandler(onBack = { if (vm.paused) vm.resume() else vm.leaveGame() })
                GameScreen(
                    game = game,
                    best = vm.bests[game.difficulty],
                    newBest = vm.newBest,
                    mode = vm.mode,
                    paused = vm.paused,
                    onMode = vm::selectMode,
                    onTap = vm::tap,
                    onLongPress = vm::longPress,
                    onPause = vm::pause,
                    onResume = vm::resume,
                    onBack = vm::leaveGame,
                    onNewGame = { vm.newGame(game.difficulty) },
                    onChangeDifficulty = vm::leaveGame,
                    onQuit = { vm.leaveGame(); host.exit() },
                )
            }
        }
    }
}
