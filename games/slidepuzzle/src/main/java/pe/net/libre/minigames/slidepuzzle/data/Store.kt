package pe.net.libre.minigames.slidepuzzle.data

import pe.net.libre.minigames.core.data.GameStorage
import pe.net.libre.minigames.core.data.Order
import pe.net.libre.minigames.slidepuzzle.logic.Board
import pe.net.libre.minigames.slidepuzzle.logic.GameState
import pe.net.libre.minigames.slidepuzzle.logic.PuzzleSpec

/** Best results for one grid size. Null means never solved. */
data class BestScore(val timeMillis: Long? = null, val moves: Int? = null)

/** Outcome of recording a finished game. */
data class RecordResult(val best: BestScore, val newBestTime: Boolean, val newBestMoves: Boolean)

/** Local persistence for the in-progress game and per-size best scores. No network involved. */
class Store(private val storage: GameStorage) {

    // Best time and fewest moves are separate records: one game can beat either or both.
    private fun timeBoard(side: Int) = storage.leaderboard("time_$side", Order.LOWER_IS_BETTER)
    private fun movesBoard(side: Int) = storage.leaderboard("moves_$side", Order.LOWER_IS_BETTER)

    fun best(side: Int): BestScore = BestScore(timeBoard(side).best, movesBoard(side).best?.toInt())

    /** Records a win and says which records it beat. */
    fun record(side: Int, timeMillis: Long, moves: Int): RecordResult {
        val newTime = timeBoard(side).submit(timeMillis) == 0
        val newMoves = movesBoard(side).submit(moves.toLong()) == 0
        return RecordResult(best(side), newTime, newMoves)
    }

    fun saveGame(state: GameState?) = storage.putString(GAME_KEY, state?.let(::encode))

    fun loadGame(): GameState? = storage.getString(GAME_KEY)?.let(::decode)

    var lastSide: Int
        get() = storage.getInt("last_side", 4).coerceIn(PuzzleSpec.MIN_SIDE, PuzzleSpec.MAX_SIDE)
        set(value) = storage.putInt("last_side", value)

    companion object {
        private const val GAME_KEY = "game"

        internal fun encode(s: GameState): String = listOf(
            s.spec.width, s.spec.height, s.spec.seed, s.spec.variant.name,
            s.moves, s.elapsedMillis, s.started,
            s.board.toIntArray().joinToString(","),
        ).joinToString(";")

        /** Returns null for anything unreadable, so a corrupt save never crashes startup. */
        internal fun decode(text: String): GameState? = runCatching {
            val p = text.split(";")
            val spec = PuzzleSpec(
                p[0].toInt(), p[1].toInt(), p[2].toLong(), PuzzleSpec.Variant.valueOf(p[3]),
            )
            val cells = p[7].split(",").map { it.toInt() }.toIntArray()
            GameState(
                spec = spec,
                board = Board.of(spec.width, spec.height, cells),
                moves = p[4].toInt(),
                elapsedMillis = p[5].toLong(),
                started = p[6].toBooleanStrict(),
            )
        }.getOrNull()
    }
}
