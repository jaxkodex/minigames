package pe.net.libre.minigames.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LeaderboardTest {
    private val storage = InMemoryGameStorage()

    @Test
    fun lowerIsBetterKeepsAscendingOrder() {
        val times = storage.leaderboard("time", Order.LOWER_IS_BETTER)
        assertEquals(0, times.submit(50))
        assertEquals(0, times.submit(30))
        assertEquals(2, times.submit(70))
        assertEquals(listOf(30L, 50L, 70L), times.entries)
        assertEquals(30L, times.best)
    }

    @Test
    fun higherIsBetterKeepsDescendingOrder() {
        val scores = storage.leaderboard("score", Order.HIGHER_IS_BETTER)
        scores.submit(100)
        assertEquals(0, scores.submit(900))
        assertEquals(listOf(900L, 100L), scores.entries)
    }

    @Test
    fun tieIsNotANewBest() {
        val times = storage.leaderboard("time", Order.LOWER_IS_BETTER)
        times.submit(40)
        assertEquals(1, times.submit(40))
    }

    @Test
    fun fullBoardDropsTheWorstAndRejectsWorseResults() {
        val board = storage.leaderboard("score", Order.HIGHER_IS_BETTER, capacity = 3)
        listOf(10L, 20L, 30L).forEach { board.submit(it) }
        assertNull(board.submit(5))
        assertEquals(1, board.submit(25))
        assertEquals(listOf(30L, 25L, 20L), board.entries)
    }

    @Test
    fun boardsAreIndependentByName() {
        storage.leaderboard("time_3", Order.LOWER_IS_BETTER).submit(1)
        assertNull(storage.leaderboard("time_4", Order.LOWER_IS_BETTER).best)
    }

    @Test
    fun corruptValuesAreSkipped() {
        storage.putString("leaderboard.time", "12,oops,15")
        assertEquals(listOf(12L, 15L), storage.leaderboard("time", Order.LOWER_IS_BETTER).entries)
    }
}
