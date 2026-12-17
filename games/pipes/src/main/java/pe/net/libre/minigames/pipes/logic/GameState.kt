package pe.net.libre.minigames.pipes.logic

/** One play of a [Level]. A tap turns a tile a quarter turn clockwise. */
data class GameState(
    val level: Level,
    val board: Board = level.start,
    val turns: Int = 0,
    /** Tapped cell indices, most recent last. Undo turns the last one back. */
    val history: List<Int> = emptyList(),
) {
    val flow: Flow by lazy(LazyThreadSafetyMode.NONE) { board.flow() }
    val solved: Boolean by lazy(LazyThreadSafetyMode.NONE) { board.isSolved() }
    val stars: Int get() = if (solved) starsFor(turns, level.par) else 0

    fun tap(index: Int): GameState = if (solved || !board.tiles[index].kind.rotatable) {
        this
    } else {
        copy(board = board.rotate(index), turns = turns + 1, history = history + index)
    }

    fun undo(): GameState {
        val last = history.lastOrNull()
        return if (last == null || solved) {
            this
        } else {
            copy(board = board.rotate(last, -1), turns = turns - 1, history = history.dropLast(1))
        }
    }

    fun reset(): GameState = GameState(level)

    /** First tile on the solution path that is not yet in its solved pose, for the hint. */
    fun hint(): Int? = level.path.sorted().firstOrNull { board.tiles[it].tapsTo(level.solution.tiles[it]) != 0 }
}
