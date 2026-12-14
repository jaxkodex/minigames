package pe.net.libre.minigames.minesweeper.data

import pe.net.libre.minigames.core.data.GameStorage
import pe.net.libre.minigames.core.data.Order
import pe.net.libre.minigames.minesweeper.logic.Difficulty

/** Best times per difficulty, plus the last difficulty played. Nothing about a game in progress is saved. */
class Store(private val storage: GameStorage) {

    private fun board(difficulty: Difficulty) =
        storage.leaderboard("time_${difficulty.name.lowercase()}", Order.LOWER_IS_BETTER)

    fun best(difficulty: Difficulty): Long? = board(difficulty).best

    /** Records a win and returns true if it is the new best time. */
    fun record(difficulty: Difficulty, timeMillis: Long): Boolean = board(difficulty).submit(timeMillis) == 0

    var lastDifficulty: Difficulty
        get() = Difficulty.entries.getOrElse(storage.getInt("last_difficulty", 0)) { Difficulty.EASY }
        set(value) = storage.putInt("last_difficulty", value.ordinal)
}
