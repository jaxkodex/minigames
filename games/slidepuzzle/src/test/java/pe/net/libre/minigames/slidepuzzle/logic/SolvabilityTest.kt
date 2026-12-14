package pe.net.libre.minigames.slidepuzzle.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class SolvabilityTest {

    /** Every board reachable from the solved board by legal moves. */
    private fun reachable(width: Int, height: Int): Set<List<Int>> {
        val start = Board.solved(width, height)
        val seen = HashSet<Board>()
        val queue = ArrayDeque<Board>()
        seen += start
        queue += start
        while (queue.isNotEmpty()) {
            for (next in queue.removeFirst().neighbors()) {
                if (seen.add(next)) queue += next
            }
        }
        return seen.map { it.tiles }.toSet()
    }

    private fun permutations(items: List<Int>): List<List<Int>> =
        if (items.size <= 1) listOf(items)
        else items.flatMap { x -> permutations(items - x).map { listOf(x) + it } }

    private fun check(width: Int, height: Int) {
        val solvable = reachable(width, height)
        val all = permutations((0 until width * height).toList())
        for (p in all) {
            assertEquals(
                "${width}x$height $p",
                p in solvable,
                Board.isSolvable(width, height, p.toIntArray()),
            )
        }
        assertEquals(all.size / 2, solvable.size)
    }

    @Test fun matchesBfsOn2x3() = check(2, 3)
    @Test fun matchesBfsOn3x2() = check(3, 2)
    @Test fun matchesBfsOn3x3() = check(3, 3)
}
