package pe.net.libre.minigames.sinkingmine

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import pe.net.libre.minigames.core.ui.ForegroundEffect
import pe.net.libre.minigames.core.ui.GameHost
import pe.net.libre.minigames.core.ui.LightSystemBarIcons
import pe.net.libre.minigames.core.ui.MiniGame
import pe.net.libre.minigames.sinkingmine.data.Store
import pe.net.libre.minigames.sinkingmine.fx.musicMomentFor
import pe.net.libre.minigames.sinkingmine.ui.LocalMinePalette
import pe.net.libre.minigames.sinkingmine.ui.MenuActions
import pe.net.libre.minigames.sinkingmine.ui.MenuScreen
import pe.net.libre.minigames.sinkingmine.ui.MinePalette
import pe.net.libre.minigames.sinkingmine.ui.MusicSync
import pe.net.libre.minigames.sinkingmine.ui.OnboardingScreen
import pe.net.libre.minigames.sinkingmine.ui.PlayScreen
import pe.net.libre.minigames.sinkingmine.ui.SettingsScreen
import pe.net.libre.minigames.sinkingmine.ui.SinkingMineThumbnail
import pe.net.libre.minigames.sinkingmine.ui.SummaryScreen
import pe.net.libre.minigames.sinkingmine.ui.rememberMineMusic

object SinkingMineGame : MiniGame {
    override val id = "sinkingmine"
    override val title = "Sinking Mine"
    override val tagline = "Climb. Flip. Outrun the slime."

    /** The menu's daily card reads the clock again this often, so "6h left" stays right. */
    private const val CLOCK_TICK_MS = 60_000L

    @Composable
    override fun Thumbnail(modifier: Modifier) = SinkingMineThumbnail(modifier)

    @Composable
    override fun Content(host: GameHost) {
        val vm = viewModel(key = id) { SinkingMineViewModel(Store(host.storage)) }
        val music = rememberMineMusic()
        MusicSync(music, musicMomentFor(vm.started, vm.paused, vm.dying, vm.result != null), vm.settings.music)
        ForegroundEffect(
            onForeground = music::resumeAll,
            onBackground = {
                vm.pause()
                music.pauseAll()
            },
        )
        LightSystemBarIcons()

        // Leave for the picker with the menu waiting for next time.
        val leave = { vm.toMenu(); host.exit() }
        val menu = vm.menu
        val result = vm.result

        BackHandler { back(vm, leave) }
        val palette = if (vm.settings.colorblind) MinePalette.Colorblind else MinePalette.Default
        CompositionLocalProvider(LocalMinePalette provides palette) {
            Box(Modifier.fillMaxSize()) {
                if (vm.started) {
                    PlayScreen(
                        vm = vm,
                        onQuit = leave,
                        reducedMotion = vm.settings.reducedMotion,
                        hapticsEnabled = vm.settings.haptics,
                    )
                    // The summary arrives over the frozen play screen.
                    if (result != null) {
                        SummaryScreen(
                            result = result,
                            onRetry = vm::retry,
                            onMenu = vm::toMenu,
                            reducedMotion = vm.settings.reducedMotion,
                        )
                    }
                } else {
                    MenuFlow(menu)
                }
            }
        }
    }

    /** System back: summary to menu, play to pause and back, a menu page to the menu, the menu to the picker. */
    private fun back(vm: SinkingMineViewModel, leave: () -> Unit) {
        when {
            vm.result != null -> vm.toMenu()
            vm.started -> if (vm.paused) vm.resume() else vm.pause()
            vm.menu.screen != MineScreen.MENU -> vm.menu.toMenu()
            else -> leave()
        }
    }

    @Composable
    private fun MenuFlow(menu: MenuModel) {
        when (menu.screen) {
            MineScreen.MENU -> {
                val now by produceState(menu.now(), menu) {
                    while (true) {
                        delay(CLOCK_TICK_MS)
                        value = menu.now()
                    }
                }
                MenuScreen(
                    best = menu.best,
                    daily = menu.dailyStatus(now),
                    actions = MenuActions(
                        onPlay = { menu.play(daily = false) },
                        onDaily = { menu.play(daily = true) },
                        onSettings = menu::openSettings,
                        onHowToPlay = menu::openHowToPlay,
                    ),
                    reducedMotion = menu.settings.reducedMotion,
                )
            }
            MineScreen.SETTINGS -> SettingsScreen(
                settings = menu.settings,
                best = menu.best,
                onChange = menu::update,
                onResetBest = menu::resetBest,
                onBack = menu::toMenu,
            )
            MineScreen.ONBOARDING -> OnboardingScreen(
                lastLabel = if (menu.onboardingStartsRun) "Play" else "Done",
                onFinish = menu::finishOnboarding,
                reducedMotion = menu.settings.reducedMotion,
            )
        }
    }
}
