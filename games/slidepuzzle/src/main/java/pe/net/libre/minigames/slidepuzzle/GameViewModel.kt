package pe.net.libre.minigames.slidepuzzle

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pe.net.libre.minigames.core.engine.GameClock
import pe.net.libre.minigames.slidepuzzle.data.BestScore
import pe.net.libre.minigames.slidepuzzle.data.Store
import pe.net.libre.minigames.slidepuzzle.logic.Direction
import pe.net.libre.minigames.slidepuzzle.logic.GameState
import pe.net.libre.minigames.slidepuzzle.logic.PuzzleSpec
import kotlin.random.Random

enum class Screen { START, GAME, WIN }

data class WinResult(
    val side: Int,
    val moves: Int,
    val timeMillis: Long,
    val best: BestScore,
    val newBestTime: Boolean,
    val newBestMoves: Boolean,
)

class GameViewModel(
    private val store: Store,
    private val clock: GameClock = GameClock(SystemClock::elapsedRealtime),
) : ViewModel() {

    var game by mutableStateOf(store.loadGame()?.takeUnless { it.isWon })
        private set
    var screen by mutableStateOf(if (game != null) Screen.GAME else Screen.START)
        private set
    var selectedSide by mutableIntStateOf(game?.spec?.width ?: store.lastSide)
        private set
    var win by mutableStateOf<WinResult?>(null)
        private set
    var bests by mutableStateOf(loadBests())
        private set

    /** The player paused, or the app left the foreground. The timer is stopped and the board ignores taps. */
    var paused by mutableStateOf(false)
        private set

    private var winJob: Job? = null

    init {
        viewModelScope.launch {
            while (true) {
                delay(TICK_MILLIS)
                tickClock()
            }
        }
    }

    private fun loadBests() =
        (PuzzleSpec.MIN_SIDE..PuzzleSpec.MAX_SIDE).associateWith { store.best(it) }

    fun selectSide(side: Int) {
        selectedSide = side.coerceIn(PuzzleSpec.MIN_SIDE, PuzzleSpec.MAX_SIDE)
        store.lastSide = selectedSide
    }

    fun newGame(side: Int = selectedSide) {
        selectSide(side)
        winJob?.cancel()
        win = null
        paused = false
        game = GameState.new(PuzzleSpec.square(selectedSide, Random.nextLong()))
        store.saveGame(game)
        screen = Screen.GAME
    }

    fun restart() {
        val current = game ?: return
        game = current.restart()
        paused = false
        store.saveGame(game)
    }

    fun pause() {
        if (screen == Screen.GAME && game?.isWon == false) paused = true
    }

    fun resume() {
        paused = false
    }

    /** Back to the start screen. An unfinished game stays saved and can be resumed. */
    fun leaveGame() {
        winJob?.cancel()
        paused = false
        if (game?.isWon == true) {
            game = null
            win = null
        }
        screen = Screen.START
    }

    fun resumeGame() {
        if (game != null) screen = Screen.GAME
    }

    fun tap(index: Int) = play { it.tap(index) }

    fun swipe(direction: Direction) = play { it.swipe(direction) }

    private fun play(move: (GameState) -> GameState) {
        val before = game ?: return
        if (screen != Screen.GAME || paused) return
        val after = move(before)
        if (after === before) return
        game = after
        if (after.isWon) onWon(after) else store.saveGame(after)
    }

    private fun onWon(state: GameState) {
        val side = state.spec.width
        val result = store.record(side, state.elapsedMillis, state.moves)
        store.saveGame(null)
        bests = loadBests()
        win = WinResult(
            side, state.moves, state.elapsedMillis,
            result.best, result.newBestTime, result.newBestMoves,
        )
        // Let the last slide finish before the win screen covers the board.
        winJob = viewModelScope.launch {
            delay(WIN_DELAY_MILLIS)
            screen = Screen.WIN
        }
    }

    fun leaveWin() {
        game = null
        win = null
        screen = Screen.START
    }

    /** The timer runs only while the game is in front. */
    fun onForeground() = clock.start()

    fun onBackground() {
        addTime(clock.stop())
        // Coming back to a running clock is a surprise, so the player resumes by hand.
        pause()
        game?.let { if (!it.isWon) store.saveGame(it) }
    }

    private fun tickClock() = addTime(clock.lap())

    private fun addTime(deltaMillis: Long) {
        val current = game ?: return
        if (deltaMillis > 0 && screen == Screen.GAME && !paused) game = current.tick(deltaMillis)
    }

    companion object {
        private const val TICK_MILLIS = 250L
        private const val WIN_DELAY_MILLIS = 1200L
    }
}
