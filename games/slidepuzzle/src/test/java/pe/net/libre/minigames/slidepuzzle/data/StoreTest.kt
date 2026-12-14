package pe.net.libre.minigames.slidepuzzle.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.net.libre.minigames.core.data.InMemoryGameStorage
import pe.net.libre.minigames.slidepuzzle.logic.Direction
import pe.net.libre.minigames.slidepuzzle.logic.GameState
import pe.net.libre.minigames.slidepuzzle.logic.PuzzleSpec

class StoreTest {
    private val store = Store(InMemoryGameStorage())

    @Test
    fun firstWinSetsBothRecords() {
        val result = store.record(side = 3, timeMillis = 40_000, moves = 30)
        assertTrue(result.newBestTime)
        assertTrue(result.newBestMoves)
        assertEquals(BestScore(40_000, 30), store.best(3))
    }

    @Test
    fun recordsAreTrackedSeparately() {
        store.record(3, timeMillis = 40_000, moves = 30)
        val faster = store.record(3, timeMillis = 35_000, moves = 50)
        assertTrue(faster.newBestTime)
        assertFalse(faster.newBestMoves)
        assertEquals(BestScore(35_000, 30), faster.best)
    }

    @Test
    fun matchingTheBestIsNotANewBest() {
        store.record(4, 10_000, 20)
        val again = store.record(4, 10_000, 20)
        assertFalse(again.newBestTime)
        assertFalse(again.newBestMoves)
    }

    @Test
    fun sizesDoNotShareRecords() {
        store.record(3, 10_000, 20)
        assertEquals(BestScore(), store.best(4))
    }

    @Test
    fun gameRoundTripsThroughSave() {
        val played = GameState.new(PuzzleSpec.square(4, seed = 99))
            .let { s -> Direction.entries.fold(s) { acc, d -> acc.swipe(d) } }
            .tick(1_234)
        store.saveGame(played)
        assertEquals(played, store.loadGame())
        store.saveGame(null)
        assertNull(store.loadGame())
    }

    @Test
    fun corruptSaveLoadsAsNothing() {
        assertNull(Store.decode("not;a;game"))
    }

    @Test
    fun lastSideIsClampedToValidSizes() {
        store.lastSide = 99
        assertEquals(PuzzleSpec.MAX_SIDE, store.lastSide)
    }
}
