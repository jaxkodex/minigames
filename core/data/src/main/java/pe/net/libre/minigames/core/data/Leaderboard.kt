package pe.net.libre.minigames.core.data

enum class Order { LOWER_IS_BETTER, HIGHER_IS_BETTER }

/**
 * The best [capacity] results for one board, best first. Used for fastest times,
 * fewest moves, and high scores alike.
 */
class Leaderboard internal constructor(
    private val storage: GameStorage,
    name: String,
    private val order: Order,
    private val capacity: Int,
) {
    private val key = "leaderboard.$name"

    init {
        require(capacity > 0) { "capacity must be positive, got $capacity" }
    }

    val entries: List<Long>
        get() = storage.getString(key)
            ?.split(",")
            ?.mapNotNull { it.toLongOrNull() } // skip anything unreadable instead of crashing
            .orEmpty()

    val best: Long? get() = entries.firstOrNull()

    /**
     * Adds [value] and returns its rank (0 is the new best), or null if it didn't place.
     * A tie ranks after the existing result, so matching the best is not a new best.
     */
    fun submit(value: Long): Int? {
        val current = entries
        val rank = current.indexOfFirst { isBetter(value, it) }.let { if (it < 0) current.size else it }
        if (rank >= capacity) return null
        val updated = (current.take(rank) + value + current.drop(rank)).take(capacity)
        storage.putString(key, updated.joinToString(","))
        return rank
    }

    fun clear() = storage.putString(key, null)

    private fun isBetter(a: Long, b: Long) = when (order) {
        Order.LOWER_IS_BETTER -> a < b
        Order.HIGHER_IS_BETTER -> a > b
    }

    companion object {
        const val DEFAULT_CAPACITY = 10
    }
}
