package pe.net.libre.minigames.sinkingmine.fx

import pe.net.libre.minigames.sinkingmine.logic.EventKind

/**
 * One vibration as a list of segments, each a length in ms and an amplitude from 0 (a gap) to 255.
 * The phone side turns it into a one-shot or a waveform. Nothing here touches Android, so the
 * durations of the motion table can be tested.
 */
class HapticPattern(val timings: LongArray, val amplitudes: IntArray) {
    init {
        require(timings.size == amplitudes.size && timings.isNotEmpty())
    }

    val totalMs: Long get() = timings.sum()

    /** One buzz, no gaps: a one-shot will do. */
    val single: Boolean get() = timings.size == 1

    /** Which patterns may cut which: a stronger one is never dropped for a weaker one that is playing. */
    var rank = 0
        private set

    fun ranked(value: Int): HapticPattern {
        rank = value
        return this
    }
}

/** The haptic of each moment, from the motion and feedback table. Jump, landing and ghost loss have none. */
object HapticPatterns {
    const val LIGHT = 0
    const val MEDIUM = 1
    const val STRONG = 2

    /** Dash: a short click, 20 ms. */
    val DASH = one(20, 180, MEDIUM)

    /** Wall jump: a light tick, 10 ms. */
    val WALL_JUMP = one(10, 120, LIGHT)

    /** Flip: a double tick, 15 ms and 15 ms with a 40 ms gap. */
    val FLIP = HapticPattern(longArrayOf(15, 40, 15), intArrayOf(150, 0, 150)).ranked(MEDIUM)

    /** One soft pulse of the surge warning, 30 ms. */
    val SURGE_WARNING = one(30, 70, LIGHT)

    /** The surge: a strong thump, 40 ms. */
    val SURGE = one(40, 255, STRONG)

    /** Death: a long buzz, 80 ms. */
    val DEATH = one(80, 255, STRONG + 1)

    /** Retry: a single tick, 10 ms. */
    val RETRY = one(10, 110, LIGHT)

    /** An ability is ready again (dash, or a flip charge back): a tick, 8 ms. */
    val READY = one(8, 90, LIGHT)

    private fun one(ms: Long, amplitude: Int, rank: Int) =
        HapticPattern(longArrayOf(ms), intArrayOf(amplitude)).ranked(rank)

    fun forEvent(kind: EventKind): HapticPattern? = when (kind) {
        EventKind.DASH -> DASH
        EventKind.WALL_JUMP -> WALL_JUMP
        EventKind.FLIP -> FLIP
        EventKind.SURGE -> SURGE
        EventKind.DEATH -> DEATH
        EventKind.DASH_READY, EventKind.FLIP_REGAINED -> READY
        // The warning pulses on a schedule (see [surgeWarningPulse]), not once.
        EventKind.SURGE_WARNING,
        EventKind.JUMP,
        EventKind.LAND,
        EventKind.GHOST_LOST,
        -> null
    }

    private const val WARNING_STEPS = 120
    private const val FINAL_STEPS = 30
    private const val SLOW_EVERY = 30
    private const val FAST_EVERY = 15

    /**
     * True on the steps at which the surge warning pulses, given the steps left before the surge (120 when
     * the warning starts, 0 when the tide jumps): every 500 ms, and every 250 ms in the last 500 ms.
     */
    fun surgeWarningPulse(stepsToSurge: Int): Boolean = when {
        stepsToSurge <= 0 || stepsToSurge > WARNING_STEPS -> false
        stepsToSurge > FINAL_STEPS -> stepsToSurge % SLOW_EVERY == 0
        else -> stepsToSurge % FAST_EVERY == 0
    }
}
