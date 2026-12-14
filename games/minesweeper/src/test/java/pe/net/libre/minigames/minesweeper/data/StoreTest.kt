package pe.net.libre.minigames.minesweeper.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.net.libre.minigames.core.data.InMemoryGameStorage
import pe.net.libre.minigames.minesweeper.logic.Difficulty

class StoreTest {
    private val store = Store(InMemoryGameStorage())

    @Test
    fun bestIsNullUntilAWin() {
        assertNull(store.best(Difficulty.EASY))
    }

    @Test
    fun fasterTimeIsNewBestAndSlowerIsNot() {
        assertTrue(store.record(Difficulty.EASY, 60_000))
        assertFalse(store.record(Difficulty.EASY, 70_000))
        assertTrue(store.record(Difficulty.EASY, 48_000))
        assertEquals(48_000L, store.best(Difficulty.EASY))
    }

    @Test
    fun difficultiesKeepSeparateRecords() {
        store.record(Difficulty.EASY, 48_000)
        assertNull(store.best(Difficulty.HARD))
    }

    @Test
    fun lastDifficultyIsRemembered() {
        store.lastDifficulty = Difficulty.HARD
        assertEquals(Difficulty.HARD, store.lastDifficulty)
    }
}
