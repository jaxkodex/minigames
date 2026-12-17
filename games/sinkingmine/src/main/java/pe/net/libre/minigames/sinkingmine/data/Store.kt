package pe.net.libre.minigames.sinkingmine.data

import pe.net.libre.minigames.core.data.GameStorage
import pe.net.libre.minigames.core.data.Order

/** High scores, best first. Nothing about a run in progress is saved. */
class Store(private val storage: GameStorage) {
    private val board get() = storage.leaderboard("score", Order.HIGHER_IS_BETTER, CAPACITY)

    val scores: List<Long> get() = board.entries

    val best: Long? get() = board.best

    /** Records a finished run. Returns its rank, 0 for a new high score, or null if it didn't place. */
    fun record(meters: Int): Int? = if (meters <= 0) null else board.submit(meters.toLong())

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

        /** True while [runs] is within the first [HINT_RUNS] runs. */
        fun showHints(runs: Int) = runs in 1..HINT_RUNS
    }
}
