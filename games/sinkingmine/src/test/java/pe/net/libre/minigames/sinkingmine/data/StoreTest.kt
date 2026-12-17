package pe.net.libre.minigames.sinkingmine.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun settingsStartAtTheDefaults() {
        val s = Store(InMemoryGameStorage()).settings
        assertEquals(MineSettings(), s)
        assertEquals(60, s.music)
        assertEquals(80, s.effects)
        assertTrue(s.haptics)
        assertFalse(s.colorblind)
        assertFalse(s.reducedMotion)
    }

    @Test
    fun settingsSurviveANewStoreOnTheSameStorage() {
        val storage = InMemoryGameStorage()
        val changed = MineSettings(music = 10, effects = 0, haptics = false, colorblind = true, reducedMotion = true)
        Store(storage).settings = changed
        assertEquals(changed, Store(storage).settings)
    }

    @Test
    fun oneSettingChangesWithoutTouchingTheOthers() {
        val store = Store(InMemoryGameStorage())
        store.settings = store.settings.copy(haptics = false)
        assertEquals(MineSettings(haptics = false), store.settings)
    }

    @Test
    fun volumesStayInsideTheirRange() {
        val store = Store(InMemoryGameStorage())
        store.settings = MineSettings(music = 250, effects = -4)
        assertEquals(100, store.settings.music)
        assertEquals(0, store.settings.effects)
    }

    @Test
    fun onboardingIsUnseenUntilMarkedOrAfterAnyRun() {
        val storage = InMemoryGameStorage()
        assertFalse(Store(storage).onboardingSeen)
        Store(storage).markOnboardingSeen()
        assertTrue(Store(storage).onboardingSeen)
        val veteran = InMemoryGameStorage().also { Store(it).noteRunStarted() }
        assertTrue(Store(veteran).onboardingSeen)
    }

    @Test
    fun dailyKeepsTheDoneDateAndTheBestPerDate() {
        val store = Store(InMemoryGameStorage())
        assertEquals(0, store.dailyDone)
        assertNull(store.dailyBest(20261216))
        store.recordDaily(20261216, 120)
        store.recordDaily(20261216, 90)
        assertEquals(20261216, store.dailyDone)
        assertEquals(120, store.dailyBest(20261216))
        store.recordDaily(20261217, 40)
        assertEquals(20261217, store.dailyDone)
        assertEquals(120, store.dailyBest(20261216))
        assertEquals(40, store.dailyBest(20261217))
    }

    @Test
    fun aNewBestSavesItsGhostCountAndTheNextRunSeesIt() {
        val store = Store(InMemoryGameStorage())
        val first = store.finishRun(meters = 100, ghostsOutlasted = 3)
        assertEquals(RunRecord(rank = 0, previousBest = null, previousBestGhosts = null), first)
        // Worse height, more ghosts: the best run's count stays.
        val second = store.finishRun(meters = 80, ghostsOutlasted = 9)
        assertEquals(RunRecord(rank = 1, previousBest = 100, previousBestGhosts = 3), second)
        assertEquals(3, store.bestRunGhosts)
        val third = store.finishRun(meters = 150, ghostsOutlasted = 5)
        assertEquals(RunRecord(rank = 0, previousBest = 100, previousBestGhosts = 3), third)
        assertEquals(5, store.bestRunGhosts)
    }

    @Test
    fun resetBestClearsScoresAndTheBestRunButKeepsSettings() {
        val store = Store(InMemoryGameStorage())
        store.settings = MineSettings(haptics = false)
        store.finishRun(100, 4)
        store.resetBest()
        assertNull(store.best)
        assertNull(store.bestRunGhosts)
        assertEquals(false, store.settings.haptics)
        assertEquals(RunRecord(0, null, null), store.finishRun(20, 1))
    }
}
