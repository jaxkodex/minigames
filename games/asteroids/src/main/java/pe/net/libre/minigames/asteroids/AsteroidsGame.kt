package pe.net.libre.minigames.asteroids

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import pe.net.libre.minigames.asteroids.data.Store
import pe.net.libre.minigames.asteroids.ui.AsteroidsThumbnail
import pe.net.libre.minigames.asteroids.ui.GameOverScreen
import pe.net.libre.minigames.asteroids.ui.PlayScreen
import pe.net.libre.minigames.core.ui.ForegroundEffect
import pe.net.libre.minigames.core.ui.GameHost
import pe.net.libre.minigames.core.ui.LightSystemBarIcons
import pe.net.libre.minigames.core.ui.MiniGame

object AsteroidsGame : MiniGame {
    override val id = "asteroids"
    override val title = "Asteroids"
    override val tagline = "Thrust, spin, shoot, survive"

    @Composable
    override fun Thumbnail(modifier: Modifier) = AsteroidsThumbnail(modifier)

    @Composable
    override fun Content(host: GameHost) {
        val vm = viewModel(key = id) { AsteroidsViewModel(Store(host.storage)) }
        // The player pauses by hand or by leaving the app. Coming back never drops them into a live wave.
        ForegroundEffect(onForeground = {}, onBackground = vm::pause)
        LightSystemBarIcons()

        // Leave with a fresh game ready, so the next visit doesn't show the old run.
        val leave = { vm.newGame(); host.exit() }

        val result = vm.result
        if (result != null) {
            BackHandler(onBack = leave)
            GameOverScreen(
                result = result,
                onPlayAgain = vm::newGame,
                onQuit = leave,
            )
        } else {
            BackHandler(onBack = { if (vm.paused) vm.resume() else vm.pause() })
            PlayScreen(vm = vm, onQuit = leave)
        }
    }
}
