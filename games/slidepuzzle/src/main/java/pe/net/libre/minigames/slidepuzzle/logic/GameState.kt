package pe.net.libre.minigames.slidepuzzle.logic

/** One play session: the puzzle, the current board, and counters. Pure Kotlin, no Android types. */
data class GameState(
    val spec: PuzzleSpec,
    val board: Board,
    val moves: Int = 0,
    val elapsedMillis: Long = 0L,
    val started: Boolean = false,
) {
    val isWon: Boolean get() = started && board.isSolved

    fun tap(index: Int): GameState = apply(board.move(index), board.tilesMovedBy(index))

    fun swipe(direction: Direction): GameState {
        val next = board.swipe(direction)
        return apply(next, if (next == board) 0 else 1)
    }

    fun tick(deltaMillis: Long): GameState =
        if (started && !isWon) copy(elapsedMillis = elapsedMillis + deltaMillis) else this

    /** Back to the starting board of the same spec, counters cleared. */
    fun restart(): GameState = new(spec)

    private fun apply(next: Board, movedTiles: Int): GameState {
        if (isWon || movedTiles == 0) return this
        // Each tile that slides counts as one move.
        return copy(board = next, moves = moves + movedTiles, started = true)
    }

    companion object {
        fun new(spec: PuzzleSpec): GameState =
            GameState(spec, PuzzleGenerator.forVariant(spec.variant).generate(spec))
    }
}
