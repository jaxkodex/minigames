package pe.net.libre.minigames.core.engine

/**
 * Measures play time that only advances while the game is in front.
 *
 * Call [start] when the game becomes visible and [stop] when it goes to the background.
 * While running, each [lap] returns the milliseconds since the previous lap (or start),
 * so a game can add it to its own elapsed time.
 *
 * @param now monotonic time in milliseconds, for example `SystemClock.elapsedRealtime`.
 */
class GameClock(private val now: () -> Long) {
    private var lastMillis: Long? = null

    val isRunning: Boolean get() = lastMillis != null

    fun start() {
        lastMillis = now()
    }

    /** Milliseconds since the previous lap. Zero while stopped. */
    fun lap(): Long {
        val last = lastMillis ?: return 0L
        val current = now()
        lastMillis = current
        return current - last
    }

    /** Returns the final lap and stops counting. */
    fun stop(): Long {
        val delta = lap()
        lastMillis = null
        return delta
    }
}
