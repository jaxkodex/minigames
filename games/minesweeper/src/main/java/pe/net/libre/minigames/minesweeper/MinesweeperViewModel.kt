package pe.net.libre.minigames.minesweeper

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pe.net.libre.minigames.core.engine.GameClock
import pe.net.libre.minigames.minesweeper.data.Store
import pe.net.libre.minigames.minesweeper.logic.Difficulty
import pe.net.libre.minigames.minesweeper.logic.GameState
import pe.net.libre.minigames.minesweeper.logic.Status
import kotlin.random.Random

enum class Screen { START, GAME }

/** What a plain tap does. A long press does the other one. */
enum class TapMode { REVEAL, FLAG }

class MinesweeperViewModel(
    private val store: Store,
    private val clock: GameClock = GameClock(SystemClock::elapsedRealtime),
) : ViewModel() {

    var screen by mutableStateOf(Screen.START)
        private set
    var difficulty by mutableStateOf(store.lastDifficulty)
        private set
    var game by mutableStateOf<GameState?>(null)
        private set
    var mode by mutableStateOf(TapMode.REVEAL)
        private set

    /** The player paused, or the app left the foreground. */
    var paused by mutableStateOf(false)
        private set

    /** The finished game beat the stored best time. */
    var newBest by mutableStateOf(false)
        private set
    var bests by mutableStateOf(loadBests())
        private set

    init {
        viewModelScope.launch {
            while (true) {
                delay(TICK_MILLIS)
                addTime(clock.lap())
            }
        }
    }

    private fun loadBests() = Difficulty.entries.associateWith { store.best(it) }

    fun selectDifficulty(value: Difficulty) {
        difficulty = value
        store.lastDifficulty = value
    }

    fun newGame(value: Difficulty = difficulty) {
        selectDifficulty(value)
        game = GameState.new(value, Random.nextLong())
        paused = false
        newBest = false
        screen = Screen.GAME
    }

    /** Drops the board and goes back to the start screen. Games are not kept. */
    fun leaveGame() {
        game = null
        paused = false
        screen = Screen.START
    }

    fun selectMode(value: TapMode) {
        mode = value
    }

    fun pause() {
        if (game?.status == Status.PLAYING) paused = true
    }

    fun resume() {
        paused = false
    }

    fun tap(index: Int) {
        val current = game ?: return
        // On an open number both modes chord, so one-handed play never needs a long press.
        when {
            current.isOpen(index) -> play { it.reveal(index) }
            mode == TapMode.REVEAL -> play { it.reveal(index) }
            else -> play { it.toggleFlag(index) }
        }
    }

    fun longPress(index: Int) {
        val current = game ?: return
        when {
            current.isOpen(index) -> play { it.reveal(index) }
            mode == TapMode.REVEAL -> play { it.toggleFlag(index) }
            else -> play { it.reveal(index) }
        }
    }

    private fun play(move: (GameState) -> GameState) {
        val before = game ?: return
        if (screen != Screen.GAME || paused) return
        val after = move(before)
        if (after === before) return
        game = after
        if (before.status != Status.WON && after.status == Status.WON) onWon(after)
    }

    private fun onWon(state: GameState) {
        newBest = store.record(state.difficulty, state.elapsedMillis)
        bests = loadBests()
    }

    /** The timer runs only while the game is in front. */
    fun onForeground() = clock.start()

    fun onBackground() {
        addTime(clock.stop())
        // Coming back to a running clock is a surprise, so the player resumes by hand.
        pause()
    }

    private fun addTime(deltaMillis: Long) {
        val current = game ?: return
        if (deltaMillis > 0 && !paused) game = current.tick(deltaMillis)
    }

    companion object {
        private const val TICK_MILLIS = 250L
    }
}
