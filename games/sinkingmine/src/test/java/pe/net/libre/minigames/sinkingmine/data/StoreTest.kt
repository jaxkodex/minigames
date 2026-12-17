package pe.net.libre.minigames.sinkingmine.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.net.libre.minigames.core.data.InMemoryGameStorage

class StoreTest {
    @Test
    fun hintsShowForTheFirstThreeRunsOnly() {
        val store = Store(InMemoryGameStorage())
        assertEquals(0, store.runsStarted)
        val shown = (1..5).map { Store.showHints(store.noteRunStarted()) }
        assertEquals(listOf(true, true, true, false, false), shown)
        assertEquals(5, store.runsStarted)
    }

    @Test
    fun theCountSurvivesANewStoreOnTheSameStorage() {
        val storage = InMemoryGameStorage()
        Store(storage).noteRunStarted()
        Store(storage).noteRunStarted()
        val third = Store(storage).noteRunStarted()
        assertEquals(3, third)
        assertTrue(Store.showHints(third))
        assertFalse(Store.showHints(Store(storage).noteRunStarted()))
    }

    @Test
    fun noRunMeansNoHints() {
        assertFalse(Store.showHints(0))
    }
}
