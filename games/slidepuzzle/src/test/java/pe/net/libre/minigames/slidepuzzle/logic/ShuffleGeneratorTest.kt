package pe.net.libre.minigames.slidepuzzle.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShuffleGeneratorTest {
    @Test
    fun everyBoardIsSolvableAndUnsolved() {
        for (side in PuzzleSpec.MIN_SIDE..PuzzleSpec.MAX_SIDE) {
            for (seed in 0L until 300L) {
                val board = ShuffleGenerator.generate(PuzzleSpec.square(side, seed))
                val cells = board.toIntArray()
                assertTrue("$side seed $seed unsolvable", Board.isSolvable(side, side, cells))
                assertFalse("$side seed $seed already solved", board.isSolved)
            }
        }
    }

    @Test
    fun generatedBoardIsAPermutation() {
        val board = ShuffleGenerator.generate(PuzzleSpec.square(5, 7))
        assertEquals((0 until 25).toList(), board.tiles.sorted())
    }

    @Test
    fun sameSeedGivesSameBoard() {
        val spec = PuzzleSpec.square(4, 1234)
        assertEquals(ShuffleGenerator.generate(spec), ShuffleGenerator.generate(spec))
    }

    @Test
    fun differentSeedsGiveDifferentBoards() {
        val boards = (0L until 20L).map { ShuffleGenerator.generate(PuzzleSpec.square(4, it)) }.toSet()
        assertTrue(boards.size > 15)
    }
}
