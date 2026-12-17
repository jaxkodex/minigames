package pe.net.libre.minigames.sinkingmine.fx

import pe.net.libre.minigames.sinkingmine.logic.Ghost
import kotlin.math.abs

/**
 * Which ghosts are drawn. At most [max] at once: a ghost the tide is catching always counts, so its
 * death is seen, then the ones nearest the camera centre. A ghost that
 * drops out fades over [FADE_STEPS] steps (300 ms) instead of vanishing, and one that comes in
 * fades in the same way. The counter in the HUD is the true count, not this one.
 */
class GhostVisibility(private val max: Int = MAX_DRAWN) {
    private val fade = HashMap<Int, Float>()
    private val chosen = HashSet<Int>()

    /** Advance one step. [centreY] is the world height at the screen's middle, [halfView] half the view's height. */
    fun step(ghosts: List<Ghost>, centreY: Float, halfView: Float) {
        chosen.clear()
        ghosts.asSequence()
            .filter { abs(it.y - centreY) <= halfView + MARGIN }
            .sortedWith(compareBy<Ghost>({ it.alive }, { abs(it.y - centreY) }))
            .take(max)
            .forEach { chosen += it.id }
        val live = HashSet<Int>()
        for (g in ghosts) {
            live += g.id
            val now = fade[g.id] ?: 0f
            val next = if (g.id in chosen) now + 1f / FADE_STEPS else now - 1f / FADE_STEPS
            fade[g.id] = next.coerceIn(0f, 1f)
        }
        fade.keys.retainAll(live)
    }

    /** 0 hidden, 1 fully shown. */
    fun visibility(id: Int): Float = fade[id] ?: 0f

    fun reset() {
        fade.clear()
        chosen.clear()
    }

    companion object {
        const val MAX_DRAWN = 6
        const val FADE_STEPS = 18
        private const val MARGIN = 80f
    }
}

/**
 * The violet arrow beside Moth after a gravity flip. It draws in from 120 to 260 ms after the flip,
 * holds, and fades from 1.2 s. It points the way Moth now falls: up on screen when upside down,
 * down on the way back.
 */
class FlipArrow {
    /** Steps since the last flip, or -1 before the first one. */
    var age = -1
        private set

    /** The direction Moth falls on screen after the flip: 1 is down, -1 is up. */
    var down = 1
        private set

    /** With [instant] (reduced motion) the arrow is fully drawn at once and only fades out. */
    fun onFlip(gravity: Int, instant: Boolean = false) {
        age = if (instant) DRAW_TO else 0
        down = gravity
    }

    fun step() {
        if (age >= 0 && age < END_STEPS) age++
    }

    fun reset() {
        age = -1
        down = 1
    }

    /** 0 while it isn't drawn, up to 1 once it has drawn in. Eases out. */
    val draw: Float
        get() {
            if (age < 0) return 0f
            val t = ((age - DRAW_FROM) / (DRAW_TO - DRAW_FROM).toFloat()).coerceIn(0f, 1f)
            val u = 1f - t
            return 1f - u * u * u
        }

    /** 1 until [FADE_FROM], then down to 0 by [END_STEPS]. */
    val opacity: Float
        get() = if (age < 0) 0f else (1f - (age - FADE_FROM) / (END_STEPS - FADE_FROM).toFloat()).coerceIn(0f, 1f)

    val visible: Boolean get() = age in 0 until END_STEPS && draw > 0f

    companion object {
        const val DRAW_FROM = 7
        const val DRAW_TO = 16
        const val FADE_FROM = 72
        const val END_STEPS = 90
    }
}

/** Visual-only state the play screen keeps next to [MineFx]. Reset with each new run. */
class MineCues {
    val ghosts = GhostVisibility()
    val flipArrow = FlipArrow()

    fun reset() {
        ghosts.reset()
        flipArrow.reset()
    }
}
