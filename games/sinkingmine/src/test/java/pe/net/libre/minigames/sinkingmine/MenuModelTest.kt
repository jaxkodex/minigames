package pe.net.libre.minigames.sinkingmine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.net.libre.minigames.core.data.InMemoryGameStorage
import pe.net.libre.minigames.sinkingmine.data.MineSettings
import pe.net.libre.minigames.sinkingmine.data.Store
import java.time.ZoneId
import java.time.ZonedDateTime

class MenuModelTest {
    private val utc = ZoneId.of("UTC")
    private val evening = ZonedDateTime.of(2026, 12, 16, 18, 0, 0, 0, utc)

    private class Launches {
        val log = mutableListOf<Boolean>()
    }

    private fun model(storage: InMemoryGameStorage, launches: Launches) =
        MenuModel(Store(storage), { evening }) { launches.log += it }

    @Test
    fun firstPlayShowsTheOnboardingThenStartsTheRun() {
        val launches = Launches()
        val menu = model(InMemoryGameStorage(), launches)
        menu.play(daily = false)
        assertEquals(MineScreen.ONBOARDING, menu.screen)
        assertTrue(menu.onboardingStartsRun)
        assertTrue(launches.log.isEmpty())
        menu.finishOnboarding()
        assertEquals(MineScreen.MENU, menu.screen)
        assertEquals(listOf(false), launches.log)
    }

    @Test
    fun onboardingIsOnlyShownOnceBeforeARun() {
        val storage = InMemoryGameStorage()
        val launches = Launches()
        val first = model(storage, launches)
        first.play(daily = false)
        first.finishOnboarding()
        val again = model(storage, launches)
        again.play(daily = true)
        assertEquals(MineScreen.MENU, again.screen)
        assertEquals(listOf(false, true), launches.log)
    }

    @Test
    fun howToPlayReturnsToTheMenuWithoutStartingARun() {
        val launches = Launches()
        val menu = model(InMemoryGameStorage(), launches)
        menu.openHowToPlay()
        assertEquals(MineScreen.ONBOARDING, menu.screen)
        assertFalse(menu.onboardingStartsRun)
        menu.finishOnboarding()
        assertEquals(MineScreen.MENU, menu.screen)
        assertTrue(launches.log.isEmpty())
    }

    @Test
    fun backFromOnboardingDropsTheWaitingRunAndDoesNotMarkItSeen() {
        val storage = InMemoryGameStorage()
        val launches = Launches()
        val menu = model(storage, launches)
        menu.play(daily = false)
        menu.toMenu()
        assertEquals(MineScreen.MENU, menu.screen)
        assertFalse(Store(storage).onboardingSeen)
        assertTrue(launches.log.isEmpty())
    }

    @Test
    fun theDailyShaftIsClosedOnceItsRunIsDone() {
        val storage = InMemoryGameStorage()
        Store(storage).markOnboardingSeen()
        Store(storage).recordDaily(20261216, 50)
        val launches = Launches()
        val menu = model(storage, launches)
        assertTrue(menu.dailyStatus().done)
        menu.play(daily = true)
        assertTrue(launches.log.isEmpty())
        menu.play(daily = false)
        assertEquals(listOf(false), launches.log)
    }

    @Test
    fun settingsChangesAreSavedAndSurviveANewModel() {
        val storage = InMemoryGameStorage()
        val menu = model(storage, Launches())
        menu.update(menu.settings.copy(haptics = false, music = 20))
        assertEquals(MineSettings(music = 20, haptics = false), menu.settings)
        assertEquals(MineSettings(music = 20, haptics = false), model(storage, Launches()).settings)
    }

    @Test
    fun resetBestClearsTheBestAndKeepsTheSettings() {
        val storage = InMemoryGameStorage()
        val store = Store(storage)
        store.finishRun(120, 3)
        store.settings = MineSettings(colorblind = true)
        val menu = MenuModel(store, { evening }) {}
        assertEquals(120L, menu.best)
        menu.resetBest()
        assertNull(menu.best)
        assertNull(store.best)
        assertTrue(menu.settings.colorblind)
    }

    @Test
    fun aFinishedDailyRunMarksTheDayAndKeepsItsBest() {
        val storage = InMemoryGameStorage()
        val store = Store(storage)
        store.markOnboardingSeen()
        val vm = SinkingMineViewModel(store) { evening }
        vm.menu.play(daily = true)
        assertTrue(vm.daily)
        assertFalse(vm.menu.dailyStatus().done)
        var steps = 0
        while (vm.result == null && steps < MAX_STEPS) {
            vm.step()
            steps++
        }
        assertNotNull(vm.result)
        val result = vm.result!!
        assertTrue(result.daily)
        assertTrue(vm.menu.dailyStatus().done)
        assertEquals(20261216, store.dailyDone)
        assertEquals(result.meters, store.dailyBest(20261216))
    }

    @Test
    fun theDailyRunAlwaysBuildsTheSameShaft() {
        val a = SinkingMineViewModel(Store(InMemoryGameStorage())) { evening }
        val b = SinkingMineViewModel(Store(InMemoryGameStorage())) { evening }
        a.newGame(daily = true)
        b.newGame(daily = true)
        val shaft = { vm: SinkingMineViewModel -> vm.world.platforms.map { it.x to it.y }.take(PLATFORMS_CHECKED) }
        assertEquals(shaft(a), shaft(b))
        b.newGame(daily = false)
        assertFalse(b.daily)
    }

    private companion object {
        const val MAX_STEPS = 60 * 600
        const val PLATFORMS_CHECKED = 8
    }
}
