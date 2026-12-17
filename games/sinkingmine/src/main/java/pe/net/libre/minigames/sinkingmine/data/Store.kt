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

    companion object {
        const val CAPACITY = 5
    }
}
