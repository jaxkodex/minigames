package pe.net.libre.minigames.core.data

/**
 * Key-value storage owned by one game. Keys are private to that game, so two games can
 * both use "best" without clashing. Everything stays on the device.
 */
interface GameStorage {
    fun getString(key: String): String?

    /** Null removes the key. */
    fun putString(key: String, value: String?)

    fun getInt(key: String, default: Int): Int

    fun putInt(key: String, value: Int)

    fun leaderboard(name: String, order: Order, capacity: Int = Leaderboard.DEFAULT_CAPACITY): Leaderboard =
        Leaderboard(this, name, order, capacity)
}

/** Plain map storage for unit tests and previews. */
class InMemoryGameStorage : GameStorage {
    private val values = mutableMapOf<String, Any>()

    override fun getString(key: String): String? = values[key] as? String

    override fun putString(key: String, value: String?) {
        if (value == null) values.remove(key) else values[key] = value
    }

    override fun getInt(key: String, default: Int): Int = values[key] as? Int ?: default

    override fun putInt(key: String, value: Int) {
        values[key] = value
    }
}
