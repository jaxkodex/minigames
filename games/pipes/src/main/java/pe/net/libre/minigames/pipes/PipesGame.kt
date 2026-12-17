package pe.net.libre.minigames.pipes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import pe.net.libre.minigames.core.ui.GameHost
import pe.net.libre.minigames.core.ui.MiniGame
import pe.net.libre.minigames.pipes.data.Store
import pe.net.libre.minigames.pipes.ui.GameActions
import pe.net.libre.minigames.pipes.ui.GameScreen
import pe.net.libre.minigames.pipes.ui.SelectScreen
import pe.net.libre.minigames.pipes.ui.SelectState
import pe.net.libre.minigames.pipes.ui.WinActions
import pe.net.libre.minigames.pipes.ui.WinOverlay
import pe.net.libre.minigames.pipes.ui.WinResult
import pe.net.libre.minigames.pipes.ui.DarkPipeColors
import pe.net.libre.minigames.pipes.ui.pipeColors

private val DailyFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

object PipesGame : MiniGame {
    override val id = "pipes"
    override val title = "Pipes"
    override val tagline = "Turn pipes, split the flow."

    @Composable
    override fun Thumbnail(modifier: Modifier) {
        val c = DarkPipeColors
        Canvas(modifier.clip(RoundedCornerShape(16)).background(c.card)) {
            val s = size.minDimension
            val path = Path().apply {
                moveTo(0f, s * .5f); lineTo(s, s * .5f)
                moveTo(s * .5f, s * .5f); lineTo(s * .5f, s)
            }
            drawPath(path, c.rim, style = Stroke(s * .30f, join = StrokeJoin.Round))
            drawPath(path, c.groove, style = Stroke(s * .26f, join = StrokeJoin.Round))
            drawPath(path, c.water, style = Stroke(s * .12f, join = StrokeJoin.Round))
            drawCircle(c.warm, s * .17f, Offset(s * .17f, s * .5f))
        }
    }

    @Composable
    override fun Content(host: GameHost) {
        val vm = viewModel(key = id) { PipesViewModel(Store(host.storage)) }
        val colors = pipeColors()
        Box(Modifier.fillMaxSize().background(colors.ground)) {
            val game = vm.game
            if (vm.screen == Screen.SELECT || game == null) {
                val version = vm.progressVersion
                val day = vm.todayDay()
                SelectScreen(
                    s = SelectState(
                        stars = { n -> vm.stars(n) }, nextOpen = vm.nextOpen(), totalLevels = vm.totalLevels,
                        dailyLabel = LocalDate.ofEpochDay(day).format(DailyFormat),
                        dailyStars = vm.dailyStars(), streak = vm.streak(),
                    ).also { version.hashCode() },
                    colors = colors,
                    onBack = host::exit,
                    onLevel = { vm.play(Pick.Numbered(it)) },
                    onDaily = { vm.play(Pick.Daily(day)) },
                )
            } else {
                BackHandler(onBack = vm::leave)
                val p = vm.pick
                val label = when (p) {
                    is Pick.Numbered -> "Level ${p.n}"
                    is Pick.Daily -> "Daily challenge"
                    null -> ""
                }
                val actions = GameActions(vm::leave, vm::tap, vm::undo, vm::reset, vm::showHint)
                GameScreen(state = game, title = label, colors = colors, hint = vm.hint, actions = actions)
                if (game.solved) {
                    val isLast = p !is Pick.Numbered || p.n >= vm.totalLevels
                    val result = WinResult(label, game.turns, game.level.par, game.stars, isLast)
                    WinOverlay(result, colors, WinActions(vm::next, vm::replay, vm::leave))
                }
            }
        }
    }
}
