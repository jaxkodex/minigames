package pe.net.libre.minigames.pipes.logic

/** A puzzle: the scrambled start, the solution it came from, and the par for turns. */
data class Level(
    val seed: Long,
    val start: Board,
    val solution: Board,
    val par: Int,
) {
    /** Cells that carry water in the solution. Only these count for par and hints. */
    val path: Set<Int> get() = solution.flow().passes.keys
}

/** Where a numbered level sits on the difficulty ladder. */
fun sizeForLevel(number: Int): Int = when {
    number <= 10 -> 5
    number <= 20 -> 6
    number <= 30 -> 7
    number <= 40 -> 8
    else -> 10
}

fun starsFor(turns: Int, par: Int): Int = when {
    turns <= par -> 3
    turns <= par + maxOf(2, par / 3) -> 2
    else -> 1
}
