package pe.net.libre.minigames.sinkingmine.data

import pe.net.libre.minigames.core.data.GameStorage
import pe.net.libre.minigames.core.data.Order

/** What a finished run did to the saved bests. */
data class RunRecord(
    /** Place on the board, 0 for a new high score, null if it didn't place. */
    val rank: Int?,
    /** Best height before this run, or null on a first run. */
    val previousBest: Int?,
    /** Ghosts outlasted in the best run before this one, or null if unknown. */
    val previousBestGhosts: Int?,
)

/** High scores (best first), settings and the small flags the menu needs. Nothing about a run in progress is saved. */
class Store(private val storage: GameStorage) {
    private val board get() = storage.leaderboard("score", Order.HIGHER_IS_BETTER, CAPACITY)

    val scores: List<Long> get() = board.entries

    val best: Long? get() = board.best

    /** Records a finished run. Returns its rank, 0 for a new high score, or null if it didn't place. */
    fun record(meters: Int): Int? = if (meters <= 0) null else board.submit(meters.toLong())

    /** Records a finished run and the ghosts it outlasted. A new high score also saves its ghost count. */
    fun finishRun(meters: Int, ghostsOutlasted: Int): RunRecord {
        val previousBest = best?.toInt()
        val previousGhosts = bestRunGhosts
        val rank = record(meters)
        if (rank == 0) storage.putInt(BEST_GHOSTS_KEY, ghostsOutlasted)
        return RunRecord(rank, previousBest, previousGhosts)
    }

    /** Ghosts outlasted in the run that set the best height, or null if there is no such run. */
    val bestRunGhosts: Int? get() = storage.getInt(BEST_GHOSTS_KEY, NONE).takeIf { it >= 0 }

    /** Clears the high scores. Settings and the daily record stay. */
    fun resetBest() {
        board.clear()
        storage.putInt(BEST_GHOSTS_KEY, NONE)
    }

    var settings: MineSettings
        get() = MineSettings(
            music = storage.getInt(MUSIC_KEY, MineSettings.DEFAULT_MUSIC),
            effects = storage.getInt(EFFECTS_KEY, MineSettings.DEFAULT_EFFECTS),
            haptics = storage.getInt(HAPTICS_KEY, 1) != 0,
            colorblind = storage.getInt(COLORBLIND_KEY, 0) != 0,
            reducedMotion = storage.getInt(REDUCED_MOTION_KEY, 0) != 0,
        ).clamped()
        set(value) {
            val v = value.clamped()
            storage.putInt(MUSIC_KEY, v.music)
            storage.putInt(EFFECTS_KEY, v.effects)
            storage.putInt(HAPTICS_KEY, if (v.haptics) 1 else 0)
            storage.putInt(COLORBLIND_KEY, if (v.colorblind) 1 else 0)
            storage.putInt(REDUCED_MOTION_KEY, if (v.reducedMotion) 1 else 0)
        }

    /** The player has been through the onboarding, or has played before it existed. */
    val onboardingSeen: Boolean get() = storage.getInt(ONBOARDING_KEY, 0) != 0 || runsStarted > 0

    fun markOnboardingSeen() = storage.putInt(ONBOARDING_KEY, 1)

    /** Date key (yyyyMMdd) of the last finished daily run, 0 for none. */
    val dailyDone: Int get() = storage.getInt(DAILY_DONE_KEY, 0)

    /** Best height in the daily shaft of [dateKey], or null if it wasn't played. */
    fun dailyBest(dateKey: Int): Int? = storage.getInt(DAILY_BEST_PREFIX + dateKey, NONE).takeIf { it >= 0 }

    /** Marks the daily shaft of [dateKey] as played and keeps the best height of that day. */
    fun recordDaily(dateKey: Int, meters: Int) {
        storage.putInt(DAILY_DONE_KEY, dateKey)
        val key = DAILY_BEST_PREFIX + dateKey
        if (meters > storage.getInt(key, NONE)) storage.putInt(key, meters)
    }

    /** Runs started on this device, for the first-runs hints. */
    val runsStarted: Int get() = storage.getInt(RUNS_KEY, 0)

    /** Counts a run that is starting. Returns the new count. */
    fun noteRunStarted(): Int {
        val next = (runsStarted + 1).coerceAtMost(MAX_RUNS_COUNTED)
        storage.putInt(RUNS_KEY, next)
        return next
    }

    companion object {
        const val CAPACITY = 5

        /** The gesture hints show for this many runs. */
        const val HINT_RUNS = 3
        private const val RUNS_KEY = "runs"
        private const val MAX_RUNS_COUNTED = 1000
        private const val NONE = -1
        private const val BEST_GHOSTS_KEY = "bestGhosts"
        private const val ONBOARDING_KEY = "onboardingSeen"
        private const val DAILY_DONE_KEY = "daily.done"
        private const val DAILY_BEST_PREFIX = "daily.best."
        private const val MUSIC_KEY = "settings.music"
        private const val EFFECTS_KEY = "settings.effects"
        private const val HAPTICS_KEY = "settings.haptics"
        private const val COLORBLIND_KEY = "settings.colorblind"
        private const val REDUCED_MOTION_KEY = "settings.reducedMotion"

        /** True while [runs] is within the first [HINT_RUNS] runs. */
        fun showHints(runs: Int) = runs in 1..HINT_RUNS
    }
}
