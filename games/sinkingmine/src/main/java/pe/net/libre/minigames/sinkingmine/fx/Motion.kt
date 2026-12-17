package pe.net.libre.minigames.sinkingmine.fx

import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import kotlin.math.cos
import kotlin.math.sin

/**
 * The timings of the motion and feedback table in DESIGN.md, as plain functions of time so they can
 * be tested on the JVM. The renderer asks them what to draw at a moment; nothing here draws.
 * Time is in milliseconds. One simulation step is [STEP_MS].
 */
const val STEP_MS = 1000f / 60f

/** Easing curves. Each takes 0..1 and returns about 0..1. */
object Ease {
    fun outQuad(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return 1f - (1f - c) * (1f - c)
    }

    fun inQuad(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c
    }

    fun outCubic(t: Float): Float {
        val u = 1f - t.coerceIn(0f, 1f)
        return 1f - u * u * u
    }

    /** Overshoots a little past 1 on the way in, then settles. */
    fun outBack(t: Float): Float {
        val c = t.coerceIn(0f, 1f) - 1f
        return 1f + (BACK + 1f) * c * c * c + BACK * c * c
    }

    /** The spring curve of the design, cubic-bezier(.3, 1.4, .5, 1). Overshoots, then settles at 1. */
    fun spring(t: Float): Float = SPRING.at(t)

    private const val BACK = 1.70158f
    private val SPRING = CubicBezier(0.3f, 1.4f, 0.5f, 1f)
}

/** A CSS cubic-bezier easing: the curve from (0,0) to (1,1) with control points (x1,y1) and (x2,y2). */
class CubicBezier(private val x1: Float, private val y1: Float, private val x2: Float, private val y2: Float) {
    fun at(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        if (x == 0f || x == 1f) return x
        // Find the curve parameter whose x is [x], then read y there.
        var lo = 0f
        var hi = 1f
        repeat(ITERATIONS) {
            val mid = (lo + hi) / 2f
            if (sample(mid, x1, x2) < x) lo = mid else hi = mid
        }
        return sample((lo + hi) / 2f, y1, y2)
    }

    private fun sample(t: Float, p1: Float, p2: Float): Float {
        val u = 1f - t
        return 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t
    }

    private companion object {
        const val ITERATIONS = 24
    }
}

/**
 * From the tide touching Moth to the run summary, 1.4 s. Every function takes the time since death
 * in ms. With [reduced] motion there is no flash, zoom, tilt or sink: the summary takes over at
 * once with a 200 ms fade.
 */
class DeathTimeline(val reduced: Boolean) {
    /** When the summary (the result) takes over from the play screen. Taps before this are ignored. */
    val handoffMs: Int get() = if (reduced) 0 else HANDOFF_MS

    /** When the summary starts taking taps. */
    val tapsMs: Int get() = if (reduced) FADE_REDUCED_MS else HANDOFF_MS

    /** When the sequence has run its course. */
    val totalMs: Int get() = if (reduced) FADE_REDUCED_MS else TOTAL_MS

    /** Strength of the coral flash, 0 or [FLASH_ALPHA]. 20% for the first 80 ms, once. */
    fun flash(ms: Float): Float = if (!reduced && ms in 0f..FLASH_MS) FLASH_ALPHA else 0f

    /** 0 to 1 over the first 300 ms while the world stands still: the share of the tide's rise and the zoom. */
    private fun freeze(ms: Float) = Ease.outQuad(ms / FREEZE_MS)

    /** Extra rise of the tide in dp while the world is frozen. */
    fun tideRiseDp(ms: Float): Float = if (reduced) 0f else TIDE_RISE_DP * freeze(ms)

    /** Camera zoom, 1 to 1.05 over the first 300 ms. It holds afterwards. */
    fun zoom(ms: Float): Float = if (reduced) 1f else 1f + (ZOOM - 1f) * Ease.outCubic(ms / FREEZE_MS)

    /** 0 to 1 over 300 to 700 ms, eased in. */
    private fun fall(ms: Float) = Ease.inQuad((ms - FREEZE_MS) / (SINK_END_MS - FREEZE_MS))

    /** How far Moth has tipped, 0 to 70 degrees. */
    fun tipDegrees(ms: Float): Float = if (reduced) 0f else TIP_DEGREES * fall(ms)

    /** How far Moth has sunk, in dp. */
    fun sinkDp(ms: Float): Float = if (reduced) 0f else SINK_DP * fall(ms)

    /** 1 down to 0 over 300 to 700 ms, or over the 200 ms fade in reduced motion. */
    fun hudAlpha(ms: Float): Float {
        val t = if (reduced) ms / FADE_REDUCED_MS else (ms - FREEZE_MS) / (SINK_END_MS - FREEZE_MS)
        return 1f - t.coerceIn(0f, 1f)
    }

    /** The dark overlay: 0 to 85% over 700 to 1100 ms, or over 200 ms in reduced motion. */
    fun overlay(ms: Float): Float {
        val t = if (reduced) ms / FADE_REDUCED_MS else (ms - HANDOFF_MS) / (OVERLAY_END_MS - HANDOFF_MS)
        return OVERLAY_ALPHA * t.coerceIn(0f, 1f)
    }

    companion object {
        const val FLASH_MS = 80f
        const val FLASH_ALPHA = 0.2f
        const val FREEZE_MS = 300f
        const val SINK_END_MS = 700f
        const val HANDOFF_MS = 700
        const val OVERLAY_END_MS = 1100f
        const val TOTAL_MS = 1400
        const val FADE_REDUCED_MS = 200
        const val TIDE_RISE_DP = 40f
        const val ZOOM = 1.05f
        const val TIP_DEGREES = 70f
        const val SINK_DP = 14f
        const val OVERLAY_ALPHA = 0.85f
    }
}

/** Dp to world units: the shaft is 720 units across and 360 dp in the design. */
const val UNITS_PER_DP = SinkingMineWorld.WIDTH / 360f

/** The screen shake of a surge: 3 dp for 200 ms. It is the only shake in the game and never passes 4 dp. */
object Shake {
    const val AMPLITUDE_DP = 3f
    const val LIMIT_DP = 4f
    const val MS = 200f
    const val STEPS = 12

    /** Strength in dp [ageMs] after the surge: full at once, none at 200 ms. */
    fun amplitudeDp(ageMs: Float): Float =
        if (ageMs < 0f || ageMs >= MS) 0f else (AMPLITUDE_DP * (1f - ageMs / MS)).coerceAtMost(LIMIT_DP)

    /** Sideways offset in dp. The two axes share one amplitude, so the offset's length never passes it. */
    fun xDp(ageMs: Float): Float = amplitudeDp(ageMs) * SIDE * sin(ageMs * RATE_X)

    fun yDp(ageMs: Float): Float = amplitudeDp(ageMs) * UP * cos(ageMs * RATE_Y)

    private const val SIDE = 0.8f
    private const val UP = 0.6f
    private const val RATE_X = 0.37f
    private const val RATE_Y = 0.53f
}

/** How the tide's surge is drawn. The rules move the tide in a straight line; the drawn edge eases. */
object SurgeMotion {
    /**
     * How far above the rules' tide the drawn edge sits, in world units, [progress] of the way through the
     * 180 ms jump (0 to 1). Ease-out-back overshoots, and the two meet again at 1. Without an ease the edge is the
     * rules' own.
     */
    fun edgeOffset(progress: Float, eased: Boolean): Float {
        if (!eased) return 0f
        val p = progress.coerceIn(0f, 1f)
        return (Ease.outBack(p) - p) * SinkingMineWorld.SURGE_JUMP
    }

    /**
     * Chevron opacity: 1 during the jump, then it fades over the first 0.4 s of the burst. In reduced motion
     * they stay at full strength for 400 ms from the start of the jump and go at once.
     */
    fun chevrons(jumping: Boolean, burstSeconds: Float, reduced: Boolean): Float = when {
        jumping -> 1f
        reduced -> if (burstSeconds < REDUCED_HOLD_S - JUMP_S) 1f else 0f
        else -> (1f - burstSeconds / CHEVRON_FADE_S).coerceIn(0f, 1f)
    }

    const val CHEVRON_FADE_S = 0.4f
    const val REDUCED_HOLD_S = 0.4f
    const val JUMP_S = SinkingMineWorld.SURGE_JUMP_STEPS / 60f
}

/**
 * Three copies of Moth behind a dash, 14 dp apart at 0.5, 0.3 and 0.15 opacity, fading over 180 ms. With
 * reduced motion, one 2 px cyan streak that lasts 120 ms instead.
 */
class DashTrail {
    /** True while the dash lasts. */
    var dashing = false
        private set

    /** Steps since the dash ended, or [Int.MAX_VALUE] when no trail shows. */
    private var age = Int.MAX_VALUE

    var x = 0f
        private set
    var y = 0f
        private set
    var facing = 1
        private set
    var gravity = 1
        private set

    /** Where the dash began. The reduced-motion streak runs from here. */
    var startX = 0f
        private set

    fun begin(atX: Float) {
        dashing = true
        age = 0
        startX = atX
    }

    /** Follow Moth while it dashes. */
    fun track(atX: Float, atY: Float, face: Int, grav: Int) {
        if (!dashing) return
        x = atX
        y = atY
        facing = face
        gravity = grav
    }

    /** One step. [dashLeft] is the steps of dash the rules have left. */
    fun step(dashLeft: Int) {
        if (dashing && dashLeft <= 0) dashing = false
        if (!dashing && age < Int.MAX_VALUE) age++
        if (!dashing && age * STEP_MS > FADE_MS) age = Int.MAX_VALUE
    }

    fun reset() {
        dashing = false
        age = Int.MAX_VALUE
    }

    /** Opacity of copy [k], 0 for the nearest. 0 once it has faded. */
    fun copyOpacity(k: Int): Float = OPACITY[k] * remaining(FADE_MS)

    /** Opacity of the reduced-motion streak. */
    fun streakOpacity(): Float = remaining(STREAK_MS)

    val visible: Boolean get() = dashing || age != Int.MAX_VALUE

    private fun remaining(duration: Float): Float = when {
        dashing -> 1f
        age == Int.MAX_VALUE -> 0f
        else -> 1f - Ease.outQuad(age * STEP_MS / duration)
    }

    companion object {
        const val COPIES = 3
        val OPACITY = floatArrayOf(0.5f, 0.3f, 0.15f)
        const val SPACING_DP = 14f
        const val FADE_MS = 180f
        const val STREAK_MS = 120f
    }
}

/** Four amber lines bursting 10 dp from the wall over 140 ms. With reduced motion, a static chevron for 100 ms. */
class WallSpark {
    var active = false
        private set

    /** Where Moth touched the wall, in world units. */
    var x = 0f
        private set
    var y = 0f
        private set

    /** -1 or 1: the side of the wall that was touched. */
    var side = 1
        private set
    private var age = 0

    fun fire(atX: Float, atY: Float, wallSide: Int) {
        x = atX
        y = atY
        side = wallSide
        age = 0
        active = true
    }

    fun step(reduced: Boolean) {
        if (!active) return
        age++
        if (age * STEP_MS >= (if (reduced) CHEVRON_MS else BURST_MS)) active = false
    }

    fun reset() {
        active = false
    }

    /** How far the burst has gone, 0 to 1, eased out. */
    val burst: Float get() = Ease.outQuad(age * STEP_MS / BURST_MS)

    /** How far the lines have travelled from the wall, in dp. */
    val distanceDp: Float get() = DISTANCE_DP * burst

    /** Line opacity: fades as the burst runs out. */
    val opacity: Float get() = 1f - age * STEP_MS / BURST_MS

    companion object {
        const val LINES = 4
        const val DISTANCE_DP = 10f
        const val BURST_MS = 140f
        const val CHEVRON_MS = 100f

        /** Angles in degrees from straight out of the wall, for the four lines. */
        val ANGLES = floatArrayOf(-50f, -17f, 17f, 50f)
    }
}

/**
 * What Moth does on a gravity flip: it squashes to 0.9 and mirrors across the horizontal in 120 ms, then settles
 * by 260 ms.
 */
object FlipMotion {
    const val MIRROR_MS = 120f
    const val TOTAL_MS = 260f
    const val SQUASH = 0.9f

    /** Vertical scale of the new pose: it starts mirrored (-1) and unfolds to 1 with the design's spring. */
    fun mirror(ms: Float): Float = if (ms >= MIRROR_MS) 1f else -1f + 2f * Ease.spring(ms / MIRROR_MS)

    /** Uniform scale: 0.9 at the end of the mirror, back to 1 at 260 ms. */
    fun squash(ms: Float): Float = when {
        ms <= 0f || ms >= TOTAL_MS -> 1f
        ms <= MIRROR_MS -> 1f - (1f - SQUASH) * Ease.outQuad(ms / MIRROR_MS)
        else -> SQUASH + (1f - SQUASH) * Ease.spring((ms - MIRROR_MS) / (TOTAL_MS - MIRROR_MS))
    }

    /** Sideways lean at [ms]: peaks mid-mirror. */
    fun lean(ms: Float): Float = if (ms >= MIRROR_MS) 0f else sin((PI * ms / MIRROR_MS).toFloat())

    private const val PI = Math.PI
}

/** Moth drops in from above when a run starts: 240 ms with the spring, in control at once. */
class RunStart(private val reduced: Boolean) {
    /** How far above its place Moth is, in dp. */
    fun dropDp(ms: Float): Float {
        if (reduced || ms >= DROP_MS) return 0f
        return DROP_FROM_DP * (1f - Ease.spring(ms / DROP_MS)).coerceAtLeast(0f)
    }

    /** Opacity: Moth fades in over the first 60 ms of the drop, or over 150 ms in reduced motion. */
    fun opacity(ms: Float): Float = (ms / (if (reduced) REDUCED_FADE_MS else DROP_FADE_MS)).coerceIn(0f, 1f)

    val dropSteps: Int get() = if (reduced) 0 else Math.round(DROP_MS / STEP_MS)

    companion object {
        const val DROP_MS = 240f
        const val DROP_FROM_DP = 64f
        const val DROP_FADE_MS = 60f
        const val REDUCED_FADE_MS = 150f
    }
}

