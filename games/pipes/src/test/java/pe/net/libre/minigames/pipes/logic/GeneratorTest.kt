package pe.net.libre.minigames.pipes.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneratorTest {
    @Test
    fun everySeedGivesASolvableScrambledLevel() {
        for (size in listOf(5, 6, 7, 8, 10)) for (seed in 1L..60L) {
            val level = LevelGenerator.generate(seed, size)
            assertTrue("solution not solved: seed $seed size $size", level.solution.isSolved())
            assertFalse("start already solved: seed $seed size $size", level.start.isSolved())
            assertTrue(level.par > 0)
            assertTrue(level.solution.houses.size >= 2)
        }
    }

    @Test
    fun sameSeedGivesSameLevel() {
        assertEquals(LevelGenerator.generate(7, 6), LevelGenerator.generate(7, 6))
    }

    @Test
    fun followingParSolvesTheLevel() {
        val level = LevelGenerator.generate(14, 5)
        var s = GameState(level)
        for (i in level.path) {
            repeat(level.start.tiles[i].tapsTo(level.solution.tiles[i])) { s = s.tap(i) }
        }
        assertTrue(s.solved)
        assertEquals(level.par, s.turns)
        assertEquals(3, s.stars)
        assertTrue(level.path.size >= 3)
    }

    @Test
    fun undoAndResetRestore() {
        val level = LevelGenerator.generate(3, 5)
        val tapIndex = level.start.tiles.indices.first { level.start.tiles[it].kind.rotatable }
        val s = GameState(level).tap(tapIndex)
        assertEquals(1, s.turns)
        assertEquals(level.start, s.undo().board)
        assertEquals(level.start, s.reset().board)
    }

    @Test
    fun starsFollowPar() {
        assertEquals(3, starsFor(10, 10))
        assertEquals(2, starsFor(12, 10))
        assertEquals(1, starsFor(20, 10))
    }
}
