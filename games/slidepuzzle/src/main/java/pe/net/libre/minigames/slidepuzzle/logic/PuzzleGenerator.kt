package pe.net.libre.minigames.slidepuzzle.logic

import kotlin.random.Random

/** Turns a [PuzzleSpec] into a starting board. Must be deterministic for a given spec. */
fun interface PuzzleGenerator {
    fun generate(spec: PuzzleSpec): Board

    companion object {
        fun forVariant(variant: PuzzleSpec.Variant): PuzzleGenerator = when (variant) {
            PuzzleSpec.Variant.CLASSIC -> ShuffleGenerator
        }
    }
}

/**
 * Uniformly random solvable, unsolved board.
 *
 * Shuffles with Fisher-Yates. If the result is unsolvable, swapping two numbered tiles
 * flips inversion parity without moving the blank, which makes it solvable.
 */
object ShuffleGenerator : PuzzleGenerator {
    override fun generate(spec: PuzzleSpec): Board {
        val random = Random(spec.seed)
        val n = spec.width * spec.height
        val cells = IntArray(n) { it }
        while (true) {
            for (i in n - 1 downTo 1) {
                val j = random.nextInt(i + 1)
                cells.swap(i, j)
            }
            if (!Board.isSolvable(spec.width, spec.height, cells)) {
                val (a, b) = firstTwoNumberedCells(cells)
                cells.swap(a, b)
            }
            val board = Board.of(spec.width, spec.height, cells)
            if (!board.isSolved) return board
        }
    }

    private fun firstTwoNumberedCells(cells: IntArray): Pair<Int, Int> {
        val picks = cells.indices.filter { cells[it] != Board.BLANK }.take(2)
        return picks[0] to picks[1]
    }

    private fun IntArray.swap(i: Int, j: Int) {
        val t = this[i]; this[i] = this[j]; this[j] = t
    }
}
