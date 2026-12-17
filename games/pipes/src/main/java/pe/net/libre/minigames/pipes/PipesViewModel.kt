package pe.net.libre.minigames.pipes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pe.net.libre.minigames.pipes.data.Store
import pe.net.libre.minigames.pipes.logic.GameState
import pe.net.libre.minigames.pipes.logic.LevelGenerator
import pe.net.libre.minigames.pipes.logic.sizeForLevel
import java.time.LocalDate

enum class Screen { SELECT, GAME }

/** What the player picked: a numbered level or the daily challenge. */
sealed interface Pick {
    data class Numbered(val n: Int) : Pick
    data class Daily(val epochDay: Long) : Pick
}

class PipesViewModel(
    private val store: Store,
    private val today: () -> Long = { LocalDate.now().toEpochDay() },
) : ViewModel() {

    var screen by mutableStateOf(Screen.SELECT)
        private set
    var pick by mutableStateOf<Pick?>(null)
        private set
    var game by mutableStateOf<GameState?>(null)
        private set
    var hint by mutableStateOf<Int?>(null)
        private set

    /** Bumped when stars change so the select screen redraws. */
    var progressVersion by mutableStateOf(0)
        private set

    private var hintJob: Job? = null

    val totalLevels = 60

    fun stars(n: Int): Int = store.stars(n).also { progressVersion }
    fun nextOpen(): Int = store.nextOpen().also { progressVersion }
    fun dailyStars(): Int = store.dailyStars(today()).also { progressVersion }
    fun streak(): Int = store.streak(today()).also { progressVersion }
    fun todayDay(): Long = today()

    fun play(p: Pick) {
        pick = p
        game = start(p)
        hint = null
        screen = Screen.GAME
    }

    private fun start(p: Pick): GameState = when (p) {
        is Pick.Numbered -> GameState(LevelGenerator.generate(p.n * 7919L, sizeForLevel(p.n)))
        is Pick.Daily -> GameState(LevelGenerator.generate(p.epochDay, DAILY_SIZE))
    }

    fun tap(index: Int) {
        val g = game ?: return
        val next = g.tap(index)
        if (next === g) return
        hint = null
        game = next
        if (next.solved) record(next)
    }

    private fun record(g: GameState) {
        when (val p = pick) {
            is Pick.Numbered -> store.recordStars(p.n, g.stars)
            is Pick.Daily -> store.recordDaily(p.epochDay, g.stars)
            null -> Unit
        }
        progressVersion++
    }

    fun undo() { game = game?.undo(); hint = null }

    fun reset() { game = game?.reset(); hint = null }

    fun replay() { pick?.let { game = start(it) } }

    fun next() {
        val p = pick
        if (p is Pick.Numbered && p.n < totalLevels) play(Pick.Numbered(p.n + 1)) else leave()
    }

    fun showHint() {
        val g = game ?: return
        hint = g.hint()
        hintJob?.cancel()
        hintJob = viewModelScope.launch { delay(HINT_MILLIS); hint = null }
    }

    fun leave() {
        screen = Screen.SELECT
        game = null
        hint = null
    }

    private companion object {
        const val DAILY_SIZE = 7
        const val HINT_MILLIS = 1600L
    }
}
