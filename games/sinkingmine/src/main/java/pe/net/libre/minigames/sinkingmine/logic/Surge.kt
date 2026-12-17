package pe.net.libre.minigames.sinkingmine.logic

import kotlin.random.Random

/**
 * The tide's surge schedule: a 2 s warning, a short jump, then a stretch at double speed, and the
 * next surge picked from the seeded run. The world asks it how far to move the tide each step.
 */
class Surge(seed: Long) {
    private val random = Random(seed)

    var stage = SurgeStage.IDLE
        private set

    /** The step the next surge hits. Tests move it to reach a surge quickly. */
    internal var nextSurgeStep = FIRST_SURGE_STEP.toLong()

    private var stageStep = 0

    /** Steps until the next surge while IDLE or WARNING, else 0. */
    fun stepsToSurge(steps: Long): Int =
        if (stage == SurgeStage.IDLE || stage == SurgeStage.WARNING) {
            (nextSurgeStep - steps).toInt().coerceAtLeast(0)
        } else {
            0
        }

    /** 0 to 1 through the current stage, for the stage's own length. */
    fun progress(of: SurgeStage): Float = if (stage != of) 0f else stageStep / lengthOf(of).toFloat()

    /**
     * Moves the schedule on to [steps] and returns the event this step starts, if any:
     * SURGE_WARNING when the warning begins, SURGE when the tide jumps.
     */
    fun advance(steps: Long): EventKind? = when {
        stage == SurgeStage.IDLE && nextSurgeStep - steps <= SURGE_WARNING_STEPS -> {
            enter(SurgeStage.WARNING)
            EventKind.SURGE_WARNING
        }
        stage == SurgeStage.WARNING && steps >= nextSurgeStep -> {
            enter(SurgeStage.JUMP)
            nextSurgeStep = steps + SURGE_EVERY_MIN + random.nextInt(SURGE_EVERY_MAX - SURGE_EVERY_MIN + 1)
            EventKind.SURGE
        }
        else -> null
    }

    /** How far the tide rises this step on top of its [speed], in world units per step. */
    fun rise(speed: Float, dt: Float): Float = when (stage) {
        SurgeStage.JUMP -> {
            if (++stageStep >= SURGE_JUMP_STEPS) enter(SurgeStage.BURST)
            SURGE_JUMP / SURGE_JUMP_STEPS + speed * dt
        }
        SurgeStage.BURST -> {
            if (++stageStep >= SURGE_BURST_STEPS) enter(SurgeStage.IDLE)
            speed * SURGE_BURST_FACTOR * dt
        }
        else -> speed * dt
    }

    private fun enter(next: SurgeStage) {
        stage = next
        stageStep = 0
    }

    private fun lengthOf(stage: SurgeStage): Int = when (stage) {
        SurgeStage.JUMP -> SURGE_JUMP_STEPS
        SurgeStage.BURST -> SURGE_BURST_STEPS
        else -> SURGE_WARNING_STEPS
    }

    companion object {
        /** First surge at 15 s, then one every 12 to 20 s, each after a 2.0 s warning. */
        const val FIRST_SURGE_STEP = 15 * 60
        const val SURGE_EVERY_MIN = 12 * 60
        const val SURGE_EVERY_MAX = 20 * 60
        const val SURGE_WARNING_STEPS = 2 * 60
        const val SURGE_FINAL_STEPS = 30

        /** 10 dp on a 360 dp design width, in world units at 720 wide, over 180 ms. */
        const val SURGE_JUMP = 20f
        const val SURGE_JUMP_STEPS = 11

        /** Tuning addition, not in the design: the tide rises at double speed for a second after the jump. */
        const val SURGE_BURST_FACTOR = 2f
        const val SURGE_BURST_STEPS = 60
    }
}
