package pe.net.libre.minigames.sinkingmine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import pe.net.libre.minigames.sinkingmine.data.MineSettings
import pe.net.libre.minigames.sinkingmine.data.Store
import pe.net.libre.minigames.sinkingmine.logic.Daily
import pe.net.libre.minigames.sinkingmine.logic.DailyStatus
import java.time.ZonedDateTime

/** The screens that sit in front of a run. */
enum class MineScreen { MENU, SETTINGS, ONBOARDING }

/**
 * Everything outside active play: which menu screen is up, the settings, the best height, the daily
 * shaft and the onboarding. [launch] starts a run, daily or normal.
 */
class MenuModel(
    private val store: Store,
    private val clock: () -> ZonedDateTime,
    private val launch: (daily: Boolean) -> Unit,
) {
    var screen by mutableStateOf(MineScreen.MENU)
        private set

    var settings by mutableStateOf(store.settings)
        private set

    var best by mutableStateOf(store.best)
        private set

    private var dailyDone by mutableIntStateOf(store.dailyDone)

    /** The run that starts when the onboarding ends: null for none (How to play), else true for the daily shaft. */
    private var pendingRun: Boolean? = null

    /** True while the onboarding leads into a run, so the last step reads "Start" rather than "Done". */
    val onboardingStartsRun: Boolean get() = pendingRun != null

    fun now(): ZonedDateTime = clock()

    fun dailyStatus(now: ZonedDateTime = clock()): DailyStatus = Daily.status(now, dailyDone)

    /** Starts a run, after the onboarding if the player hasn't seen it. The daily shaft can be played once a day. */
    fun play(daily: Boolean) {
        if (daily && dailyStatus().done) return
        if (store.onboardingSeen) {
            launch(daily)
        } else {
            pendingRun = daily
            screen = MineScreen.ONBOARDING
        }
    }

    fun openSettings() {
        screen = MineScreen.SETTINGS
    }

    /** How to play: the onboarding, leading nowhere. */
    fun openHowToPlay() {
        pendingRun = null
        screen = MineScreen.ONBOARDING
    }

    /** Settings and onboarding go back to the menu. */
    fun toMenu() {
        pendingRun = null
        screen = MineScreen.MENU
    }

    /** Skip or Done on the last step. Marks the onboarding seen and starts the run that was waiting. */
    fun finishOnboarding() {
        store.markOnboardingSeen()
        val daily = pendingRun
        toMenu()
        if (daily != null) launch(daily)
    }

    fun update(next: MineSettings) {
        val clamped = next.clamped()
        store.settings = clamped
        settings = clamped
    }

    fun resetBest() {
        store.resetBest()
        best = null
    }

    /** Reads the saved bests and the daily record again, after a run has changed them. */
    fun refresh() {
        best = store.best
        dailyDone = store.dailyDone
    }
}
