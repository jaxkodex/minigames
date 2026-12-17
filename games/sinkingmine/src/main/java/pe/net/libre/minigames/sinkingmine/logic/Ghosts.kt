package pe.net.libre.minigames.sinkingmine.logic

import kotlin.math.abs
import kotlin.random.Random

enum class GhostState {
    /** Waiting on a slab. */
    STANDING,

    /** In the air between two path slabs. */
    HOPPING,

    /** Caught by the tide. Lasts [GhostPack.DYING_STEPS] steps, then the ghost is gone. */
    DYING,
}

/**
 * An AI climber. Ghosts are atmosphere: they never touch Moth, never block it and the rules never
 * read them. [x] and [y] are the feet, [prevX] and [prevY] the feet one step ago.
 */
class Ghost internal constructor(
    val id: Int,
    /** Step at which this ghost gives up climbing. The tide reaches it within a second or two after. */
    internal val resignStep: Int,
    /** How far above the tide this ghost tries to stay at step 0, in world units. It shrinks to 0 at [resignStep]. */
    internal val leadStart: Float,
    /** 0 to 1. How long this ghost rests between hops, against the others. */
    internal val restless: Float,
    internal var pause: Int,
    slab: Platform,
    internal var frac: Float,
) {
    var x = slab.x + frac * slab.width
        internal set
    var y = slab.y
        internal set
    var prevX = x
        internal set
    var prevY = y
        internal set

    /** -1 or 1, the way it last moved. */
    var facing = 1
        internal set
    var state = GhostState.STANDING
        internal set

    /** The slab it stands on, or the one it left while [state] is [GhostState.HOPPING]. Null once dying. */
    internal var slab: Platform? = slab
    internal var target: Platform? = null
    internal var targetFrac = 0.5f
    internal var launchX = x
    internal var launchY = y
    internal var hopStep = 0
    internal var hopSteps = 1
    internal var peak = 0f
    private var dyingStep = 0

    /** 0 when it leaves a slab, 1 when it lands. 0 unless [state] is [GhostState.HOPPING]. */
    val hopProgress: Float get() = if (state == GhostState.HOPPING) hopStep / hopSteps.toFloat() else 0f

    /** 0 when the tide catches it, 1 when it is gone. 0 unless [state] is [GhostState.DYING]. */
    val dyingProgress: Float get() = if (state == GhostState.DYING) dyingStep / GhostPack.DYING_STEPS.toFloat() else 0f

    val alive: Boolean get() = state != GhostState.DYING

    internal fun hold() {
        prevX = x
        prevY = y
    }

    internal fun die() {
        state = GhostState.DYING
        dyingStep = 0
        slab = null
        target = null
    }

    /** Advances the death. True once it has run its course. */
    internal fun fade(): Boolean = ++dyingStep >= GhostPack.DYING_STEPS
}

/**
 * The ghosts of one run. They start staggered on the floor and hop up the path slabs, each keeping a
 * lead over the tide that shrinks to nothing at its own moment, spread over about four minutes. So
 * the tide catches them one by one, whatever Moth does. They use their own random numbers, so the
 * rest of the run is the same with or without them.
 */
class GhostPack(seed: Long, floor: Platform, private val count: Int = GHOST_COUNT) {
    private val random = Random(seed xor GHOST_SEED)

    /** Ghosts standing, hopping or dying. A ghost leaves the list when its death ends. */
    val ghosts = ArrayList<Ghost>()

    /** Ghosts the tide has not caught yet. */
    var left = count
        private set

    /** Lowest slab a live ghost stands on or has left, or infinity. The world keeps everything above it. */
    val lowestSlabY: Float
        get() = ghosts.minOfOrNull { g -> g.slab?.y ?: Float.POSITIVE_INFINITY } ?: Float.POSITIVE_INFINITY

    init {
        // Two shuffles, so which ghost leaves first has nothing to do with which is caught first.
        val doom = (0 until count).shuffled(random)
        val order = (0 until count).shuffled(random)
        for (i in 0 until count) {
            val slot = (doom[i] + random.nextFloat()) / count
            val resign = (RESIGN_FIRST + (RESIGN_LAST - RESIGN_FIRST) * slot) * STEPS_PER_SECOND
            val lane = (order[i] + 0.15f + random.nextFloat() * 0.7f) / count
            val delay = (order[i] * START_SPACING + random.nextFloat() * START_JITTER) * STEPS_PER_SECOND
            ghosts += Ghost(
                id = i,
                resignStep = resign.toInt(),
                leadStart = LEAD_MIN + random.nextFloat() * (LEAD_MAX - LEAD_MIN),
                restless = 0.4f + random.nextFloat() * 0.6f,
                pause = delay.toInt(),
                slab = floor,
                frac = lane,
            )
        }
    }

    fun hold() {
        for (g in ghosts) g.hold()
    }

    /**
     * Moves every ghost one step. [steps] is the run's step count, [tideY] the top of the tide. [onLost]
     * gets each ghost the moment the tide catches it.
     */
    fun step(steps: Long, tideY: Float, platforms: List<Platform>, onLost: (Ghost) -> Unit) {
        val it = ghosts.iterator()
        while (it.hasNext()) {
            val g = it.next()
            if (g.state == GhostState.DYING) {
                if (g.fade()) it.remove()
                continue
            }
            advance(g, steps, tideY, platforms)
            if (tideY >= g.y) {
                g.die()
                left--
                onLost(g)
            }
        }
    }

    private fun advance(g: Ghost, steps: Long, tideY: Float, platforms: List<Platform>) {
        if (g.state == GhostState.HOPPING) hop(g, tideY) else perch(g, steps, tideY, platforms)
    }

    /** Standing: ride the slab, rest, and leave when the tide is closer than the ghost's lead. */
    private fun perch(g: Ghost, steps: Long, tideY: Float, platforms: List<Platform>) {
        val slab = g.slab ?: return
        g.x = slab.x + g.frac * slab.width
        g.y = slab.y
        if (g.pause > 0) {
            g.pause--
            return
        }
        val lead = g.leadStart * (1f - steps / g.resignStep.toFloat())
        if (g.y - tideY < lead) leave(g, slab, platforms, tideY)
    }

    private fun leave(g: Ghost, from: Platform, platforms: List<Platform>, tideY: Float) {
        val relaxed = ((g.y - tideY) / PANIC_GAP).coerceIn(0f, 1f)
        pickSlab(g, from, platforms, relaxed)?.let { takeOff(g, from, it, tideY) }
    }

    /**
     * The path slab [g] leaps to. That is the next one up, unless more than [MAX_ON_SLAB] ghosts would
     * then share it: it goes one or two slabs higher instead, which is always safe because it only
     * leaves the ghost further above the tide. Now and then a ghost skips a slab for no reason at all.
     * A ghost with the tide at its heels takes the next slab whatever the crowd.
     */
    private fun pickSlab(g: Ghost, from: Platform, platforms: List<Platform>, relaxed: Float): Platform? {
        val ahead = nextSlabs(from, platforms)
        val canSkip = relaxed >= SKIP_RELAXED && ahead.size > 1
        return when {
            ahead.isEmpty() -> null
            canSkip && random.nextFloat() < SKIP_CHANCE * g.restless -> crowdFree(g, ahead, 1)
            relaxed < HURRIED || claims(g, ahead[0]) < MAX_ON_SLAB -> ahead[0]
            else -> crowdFree(g, ahead, 0)
        }
    }

    /** The first of [ahead] from index [start] with room for another ghost, else the emptiest of them. */
    private fun crowdFree(g: Ghost, ahead: List<Platform>, start: Int): Platform {
        var best = ahead[start]
        var fewest = claims(g, best)
        for (i in start until ahead.size) {
            val n = claims(g, ahead[i])
            if (n < MAX_ON_SLAB) return ahead[i]
            if (n < fewest) {
                best = ahead[i]
                fewest = n
            }
        }
        return best
    }

    /** Other live ghosts standing on [slab] or leaping to it. */
    private fun claims(self: Ghost, slab: Platform): Int {
        var n = 0
        for (o in ghosts) {
            if (o === self || !o.alive) continue
            if ((if (o.state == GhostState.HOPPING) o.target else o.slab) === slab) n++
        }
        return n
    }

    /** Where on [slab] [g] lands, as a share of its width: the free spot farthest from the other ghosts there. */
    private fun landingFrac(g: Ghost, slab: Platform): Float {
        val others = ghosts.filter { o ->
            o !== g && o.alive && (if (o.state == GhostState.HOPPING) o.target else o.slab) === slab
        }.map { if (it.state == GhostState.HOPPING) it.targetFrac else it.frac }
        var best = 0f
        var bestGap = -1f
        // Candidates start at a different spot for each ghost, so two that choose at once still differ.
        val offset = (g.id * GOLDEN) % 1f
        for (i in 0 until LANDING_SPOTS) {
            val t = ((i + offset + random.nextFloat() * 0.3f) / LANDING_SPOTS).coerceIn(0f, 1f)
            val frac = HOP_FRAC_MIN + t * (HOP_FRAC_MAX - HOP_FRAC_MIN)
            val gap = others.minOfOrNull { abs(it - frac) } ?: 1f
            if (gap > bestGap) {
                best = frac
                bestGap = gap
            }
        }
        return best
    }

    /** The next [LOOK_AHEAD] path slabs above [from], lowest first. */
    private fun nextSlabs(from: Platform, platforms: List<Platform>): List<Platform> =
        platforms.filter { it.onPath && it.solid && it.y > from.y + 1f }.sortedBy { it.y }.take(LOOK_AHEAD)

    private fun takeOff(g: Ghost, from: Platform, to: Platform, tideY: Float) {
        g.state = GhostState.HOPPING
        g.target = to
        g.targetFrac = landingFrac(g, to)
        g.launchX = g.x
        g.launchY = g.y
        g.hopStep = 0
        val across = (to.x + g.targetFrac * to.width) - g.x
        // A ghost with the tide at its heels leaps fast, so even a hard-driven tide doesn't catch it early.
        val hurry = ((g.y - tideY) / PANIC_GAP).coerceIn(0f, 1f)
        val base = HOP_STEPS_FAST + (HOP_STEPS_SLOW - HOP_STEPS_FAST) * hurry
        val rise = to.y - from.y
        g.hopSteps = (base + abs(across) / HOP_STEPS_PER_UNIT + maxOf(0f, rise - TALL_HOP) / TALL_HOP_STEP).toInt()
        // The arc clears the slab it lands on, so the ghost drops onto it from above.
        g.peak = maxOf(HOP_PEAK_MIN, rise * 0.5f + HOP_CLEARANCE)
        if (across != 0f) g.facing = if (across < 0f) -1 else 1
    }

    private fun hop(g: Ghost, tideY: Float) {
        val to = g.target
        if (to == null) {
            g.state = GhostState.STANDING
            return
        }
        g.hopStep++
        val s = (g.hopStep / g.hopSteps.toFloat()).coerceAtMost(1f)
        // The destination is read live, so a moving slab is still under the ghost when it lands.
        val tx = to.x + g.targetFrac * to.width
        g.x = g.launchX + (tx - g.launchX) * s
        g.y = g.launchY + (to.y - g.launchY) * s + 4f * g.peak * s * (1f - s)
        if (s < 1f) return
        g.state = GhostState.STANDING
        g.slab = to
        g.target = null
        g.frac = g.targetFrac
        g.x = tx
        g.y = to.y
        // Resting less when the tide is close keeps a hurried ghost ahead of it.
        val hurry = ((g.y - tideY) / PANIC_GAP).coerceIn(0f, 1f)
        val rest = PAUSE_MIN + (PAUSE_MAX - PAUSE_MIN) * random.nextFloat() * g.restless
        g.pause = (rest * STEPS_PER_SECOND * hurry * hurry).toInt()
    }

    companion object {
        const val GHOST_COUNT = 14
        const val DYING_STEPS = 54

        /** Seconds from the start to the first and last moment a ghost gives up climbing. */
        const val RESIGN_FIRST = 20f
        const val RESIGN_LAST = 250f

        const val LEAD_MIN = 350f
        const val LEAD_MAX = 2100f

        /** Seconds between ghosts leaving the floor, and the extra random wait. */
        const val START_SPACING = 0.28f
        const val START_JITTER = 0.2f

        const val PAUSE_MIN = 0.1f
        const val PAUSE_MAX = 1.2f

        /** Within this distance above the tide a ghost barely rests. */
        const val PANIC_GAP = 450f


        /** Steps for a hop with the tide close, and for one with room to spare, before the sideways share. */
        const val HOP_STEPS_FAST = 10
        const val HOP_STEPS_SLOW = 36
        const val HOP_STEPS_PER_UNIT = 60f
        const val HOP_PEAK_MIN = 60f
        const val HOP_CLEARANCE = 50f
        const val HOP_FRAC_MIN = 0.2f
        const val HOP_FRAC_MAX = 0.8f

        /** Most ghosts that share a slab when another is free. */
        const val MAX_ON_SLAB = 2

        /** Slabs above its own that a ghost considers, and the chance (times its restlessness) that it skips one. */
        const val LOOK_AHEAD = 5
        const val SKIP_CHANCE = 0.3f

        /** Below this share of [PANIC_GAP] to the tide a ghost no longer avoids a crowded slab. */
        const val HURRIED = 0.15f

        /** From this share of [PANIC_GAP] up a ghost has time to skip a slab. */
        const val SKIP_RELAXED = 0.5f
        const val LANDING_SPOTS = 5
        private const val GOLDEN = 0.618034f

        /** A leap taller than this (about a slab and a bit) takes one more step for every [TALL_HOP_STEP] units. */
        const val TALL_HOP = 250f
        const val TALL_HOP_STEP = 20f
        private const val STEPS_PER_SECOND = 60f
        private const val GHOST_SEED = 0x6057L
    }
}
