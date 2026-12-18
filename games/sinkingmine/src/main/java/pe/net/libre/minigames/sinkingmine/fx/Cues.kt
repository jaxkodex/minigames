package pe.net.libre.minigames.sinkingmine.fx

import pe.net.libre.minigames.sinkingmine.logic.Ghost
import kotlin.math.abs

/**
 * Which ghosts are drawn: never more than [max] with any opacity, fades included. A ghost keeps its slot
 * while it stays in the view band, even if another comes nearer the centre. A slot is free once its ghost
 * has faded out over [FADE_STEPS] steps (300 ms). Free slots go first to a ghost the tide is catching, so
 * its death is seen, then to the nearest to the centre. If every slot is held and a ghost starts dying
 * out of sight, the held living ghost farthest from the centre fades out to make room. The counter in the
 * HUD is the true count, not this one.
 */
class GhostVisibility(private val max: Int = MAX_DRAWN) {
    /** Fade progress per ghost id, 0 hidden to [FADE_STEPS] fully shown. */
    private val progress = HashMap<Int, Int>()

    /** Ids that hold a slot and fade in. Any other id with progress above 0 is fading out and still uses its slot. */
    private val held = LinkedHashSet<Int>()

    /** Advance one step. [centreY] is the world height at the screen's middle, [halfView] half the view's height. */
    fun step(ghosts: List<Ghost>, centreY: Float, halfView: Float) {
        val ids = ghosts.mapTo(HashSet()) { it.id }
        progress.keys.retainAll(ids)
        held.retainAll(ids)
        val inView = ghosts.filter { abs(it.y - centreY) <= halfView + MARGIN }
        held.retainAll(inView.mapTo(HashSet()) { it.id })
        assign(inView, centreY)
        for (id in ids) {
            val now = progress[id] ?: 0
            progress[id] = if (id in held) minOf(now + 1, FADE_STEPS) else maxOf(now - 1, 0)
        }
    }

    private fun assign(inView: List<Ghost>, centreY: Float) {
        val fading = progress.count { (id, n) -> n > 0 && id !in held }
        val free = max - held.size - fading
        val waiting = inView
            .filter { it.id !in held && (progress[it.id] ?: 0) == 0 }
            .sortedWith(compareBy<Ghost>({ it.alive }, { abs(it.y - centreY) }))
        waiting.take(maxOf(free, 0)).forEach { held += it.id }
        // Every slot is held and a ghost is dying out of sight: free the farthest living one, one at a time.
        if (fading == 0 && held.size >= max && waiting.getOrNull(maxOf(free, 0))?.alive == false) {
            inView.filter { it.id in held && it.alive }
                .maxByOrNull { abs(it.y - centreY) }
                ?.let { held -= it.id }
        }
    }

    /** 0 hidden, 1 fully shown. */
    fun visibility(id: Int): Float = (progress[id] ?: 0).toFloat() / FADE_STEPS

    fun reset() {
        progress.clear()
        held.clear()
    }

    companion object {
        const val MAX_DRAWN = 3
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
