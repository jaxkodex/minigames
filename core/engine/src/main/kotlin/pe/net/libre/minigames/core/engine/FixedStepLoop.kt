package pe.net.libre.minigames.core.engine

/**
 * Turns uneven frame times into a steady rate of simulation steps, so the rules behave
 * the same on 60, 90, and 120 Hz screens.
 *
 * Feed it the frame timestamp each frame. It calls `step` zero or more times, once per
 * [stepNanos] of elapsed time. A long gap (the app was hidden, a hitch) is capped at
 * [maxStepsPerFrame] steps so the game doesn't race to catch up.
 */
class FixedStepLoop(
    val stepNanos: Long = 16_666_667L,
    private val maxStepsPerFrame: Int = 5,
) {
    private var lastFrame = -1L
    private var pending = 0L

    /**
     * How far the current frame sits between the last step and the next, from 0 to 1. A renderer
     * blends the previous and current positions by this, so motion stays smooth on 90 and 120 Hz
     * screens where several frames share one step.
     */
    val alpha: Float get() = pending.toFloat() / stepNanos

    /** Forget the previous frame. Call when play resumes, so the pause isn't counted. */
    fun reset() {
        lastFrame = -1L
        pending = 0L
    }

    /** Returns how many steps ran. */
    fun advance(frameNanos: Long, step: () -> Unit): Int {
        if (lastFrame < 0) {
            lastFrame = frameNanos
            return 0
        }
        pending += (frameNanos - lastFrame).coerceAtLeast(0L)
        lastFrame = frameNanos
        pending = pending.coerceAtMost(stepNanos * maxStepsPerFrame)
        var ran = 0
        while (pending >= stepNanos) {
            step()
            pending -= stepNanos
            ran++
        }
        return ran
    }
}
