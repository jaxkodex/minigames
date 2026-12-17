package pe.net.libre.minigames.sinkingmine

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import pe.net.libre.minigames.core.ui.ForegroundEffect
import pe.net.libre.minigames.core.ui.GameHost
import pe.net.libre.minigames.core.ui.LightSystemBarIcons
import pe.net.libre.minigames.core.ui.MiniGame
import pe.net.libre.minigames.sinkingmine.data.Store
import pe.net.libre.minigames.sinkingmine.ui.GameOverScreen
import pe.net.libre.minigames.sinkingmine.ui.PlayScreen
import pe.net.libre.minigames.sinkingmine.ui.SinkingMineThumbnail
import pe.net.libre.minigames.sinkingmine.ui.StartScreen

object SinkingMineGame : MiniGame {
    override val id = "sinkingmine"
    override val title = "Sinking Mine"
    override val tagline = "Climb. Flip. Outrun the slime."

    @Composable
    override fun Thumbnail(modifier: Modifier) = SinkingMineThumbnail(modifier)

    @Composable
    override fun Content(host: GameHost) {
        val vm = viewModel(key = id) { SinkingMineViewModel(Store(host.storage)) }
        ForegroundEffect(onForeground = {}, onBackground = vm::pause)
        LightSystemBarIcons()

        // Leave with a fresh run waiting on the start screen.
        val leave = { vm.newGame(autoStart = false); host.exit() }

        val result = vm.result
        when {
            result != null -> {
                BackHandler(onBack = leave)
                GameOverScreen(result = result, onPlayAgain = vm::newGame, onQuit = leave)
            }
            !vm.started -> {
                BackHandler(onBack = leave)
                StartScreen(best = vm.best, onPlay = vm::start, onQuit = leave)
            }
            else -> {
                BackHandler(onBack = { if (vm.paused) vm.resume() else vm.pause() })
                PlayScreen(vm = vm, onQuit = leave)
            }
        }
    }
}
