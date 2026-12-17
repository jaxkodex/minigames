package pe.net.libre.minigames.sinkingmine.ui

import kotlin.math.abs

/**
 * Decides whether a touch is a sideways flick, from the pointer's recent path instead of a fixed
 * time since touch-down. Speed is measured over the stretches of the path that end now and lie
 * inside the last [windowMillis], so a finger that rests first and then flicks still dashes, and a
 * slow drag never does, however far it goes.
 *
 * Distances are in pixels, speeds in pixels per second. Plain Kotlin so it can be tested.
 */
class FlickDetector(
    /** Slowest sideways speed that counts as a flick. */
    private val minSpeed: Float,
    /** The finger must also have moved this far inside the window, so a jittery tap can't spike. */
    private val minTravel: Float,
    private val windowMillis: Long = WINDOW_MILLIS,
    /** Sideways speed must beat vertical speed by this factor. */
    private val horizontalBias: Float = HORIZONTAL_BIAS,
) {
    private val times = LongArray(CAPACITY)
    private val xs = FloatArray(CAPACITY)
    private val ys = FloatArray(CAPACITY)
    private var count = 0
    private var head = 0

    /** Forget the path. Call on touch-down. */
    fun reset() {
        count = 0
        head = 0
    }

    /** Adds a sample. Returns -1 or 1 if the path so far is a flick that way, else 0. */
    fun add(timeMillis: Long, x: Float, y: Float): Int {
        times[head] = timeMillis
        xs[head] = x
        ys[head] = y
        head = (head + 1) % CAPACITY
        if (count < CAPACITY) count++
        return judge()
    }

    /** Checks every stretch of the path that ends now and lasts [MIN_SPAN_MILLIS] to [windowMillis]. */
    private fun judge(): Int {
        val newest = (head - 1 + CAPACITY) % CAPACITY
        for (i in 1 until count) {
            val idx = (newest - i + CAPACITY) % CAPACITY
            val dt = times[newest] - times[idx]
            if (dt > windowMillis) break
            val dir = if (dt < MIN_SPAN_MILLIS) 0 else verdict(dt, xs[newest] - xs[idx], ys[newest] - ys[idx])
            if (dir != 0) return dir
        }
        return 0
    }

    private fun verdict(dt: Long, dx: Float, dy: Float): Int {
        val vx = dx / dt * MILLIS
        val vy = dy / dt * MILLIS
        val flick = abs(dx) >= minTravel && abs(vx) >= minSpeed && abs(vx) >= abs(vy) * horizontalBias
        return if (flick) (if (dx > 0) 1 else -1) else 0
    }

    companion object {
        const val WINDOW_MILLIS = 100L

        /** Shorter spans are one or two events apart, too noisy to give a speed. */
        const val MIN_SPAN_MILLIS = 24L
        const val HORIZONTAL_BIAS = 1.5f
        private const val CAPACITY = 32
        private const val MILLIS = 1000f
    }
}
