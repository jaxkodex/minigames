package pe.net.libre.minigames.sinkingmine.logic

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Builds the shaft one row at a time, from the floor up. Every row has a main slab the player can
 * always reach from the previous row's main slab, so a run is never blocked by bad luck. Extra slabs
 * are optional and may be crumbling. The side walls are built alongside, as spans of plain wall
 * and GRIP wall. No path ever needs a wall.
 */
class LevelGenerator(seed: Long) {
    private val random = Random(seed)

    /** Height of the next row to build. */
    var nextRowY = 0f
        private set

    private var lastCenter = SinkingMineWorld.WIDTH / 2f
    private var lastWidth = SinkingMineWorld.WIDTH
    private var lastReach = 0f

    // Walls get their own random numbers, so they never change where the slabs go.
    private val wallRandom = Random(seed xor WALL_SEED)

    /** Left and right wall spans from the bottom up. Together they cover the shaft up to [wallTop]. */
    val leftSpans = ArrayList<WallSpan>()
    val rightSpans = ArrayList<WallSpan>()

    /** Height up to which both walls are built. */
    var wallTop = 0f
        private set
    private var lastPattern = WallPattern.BOTH_GRIP
    private var leftGrips = 0
    private var rightGrips = 0

    /** Appends rows and wall spans until the shaft is built up to [top]. */
    fun fill(top: Float, platforms: MutableList<Platform>) {
        while (nextRowY < top) addRow(platforms)
        while (wallTop < top) addWallBlock()
    }

    private enum class WallPattern { BOTH_GRIP, LEFT_PLAIN, RIGHT_PLAIN }

    /**
     * Adds one block of wall. The first is grip on both sides, [FIRST_GRIP_MIN] or more tall. After
     * that each block has grip on at least one side and never repeats the last block's pattern, so
     * plain spans stay one block long and there is always something to hold within a block's height.
     */
    private fun addWallBlock() {
        val first = wallTop == 0f
        val length = if (first) wallBetween(FIRST_GRIP_MIN, FIRST_GRIP_MAX) else wallBetween(SPAN_MIN, SPAN_MAX)
        val pattern = if (first) {
            WallPattern.BOTH_GRIP
        } else {
            WallPattern.entries.filter { it != lastPattern }.random(wallRandom)
        }
        val leftGrip = pattern != WallPattern.LEFT_PLAIN
        val rightGrip = pattern != WallPattern.RIGHT_PLAIN
        if (extend(leftSpans, leftGrip, length)) leftGrips++
        if (extend(rightSpans, rightGrip, length)) rightGrips++
        wallTop += length
        lastPattern = pattern
    }

    /** Adds [length] of wall to one side and returns true if that starts a new grip span. */
    private fun extend(spans: MutableList<WallSpan>, grip: Boolean, length: Float): Boolean {
        val last = spans.lastOrNull()
        if (last != null && last.grip == grip) {
            last.y1 += length
            return false
        }
        val ordinal = if (!grip) 0 else (if (spans === leftSpans) leftGrips else rightGrips) + 1
        spans += WallSpan(wallTop, wallTop + length, grip, ordinal)
        return grip
    }

    private fun wallBetween(lo: Float, hi: Float) = lo + wallRandom.nextFloat() * (hi - lo)

    private fun addRow(platforms: MutableList<Platform>) {
        val difficulty = (nextRowY / RAMP_HEIGHT).coerceIn(0f, 1f)
        val gap = lerp(MIN_GAP, MAX_GAP, difficulty) + random.nextFloat() * 20f
        nextRowY += min(gap, MAX_GAP)
        val width = lerp(WIDE, NARROW, difficulty) * (0.85f + random.nextFloat() * 0.3f)
        val main = mainSlab(nextRowY, width, difficulty)
        platforms += main
        lastCenter = main.anchorX + main.width / 2f
        lastWidth = width
        lastReach = main.range
        if (random.nextFloat() < EXTRA_CHANCE) extraSlab(main, nextRowY, width, platforms)
    }

    private fun mainSlab(y: Float, width: Float, difficulty: Float): Platform {
        val minLeft = SinkingMineWorld.WALL + MARGIN
        val maxLeft = SinkingMineWorld.WIDTH - SinkingMineWorld.WALL - MARGIN - width
        val left = nextCenter(width, minLeft + width / 2f, maxLeft + width / 2f) - width / 2f
        val movingChance = if (y < MOVING_FROM) 0f else 0.12f + 0.28f * difficulty
        // A mover swings around the slab's own spot and never leaves the shaft.
        val range = min(MOVE_RANGE, min(left - minLeft, maxLeft - left))
        val moving = random.nextFloat() < movingChance && range >= MIN_MOVE_RANGE
        return if (moving) {
            val phase = random.nextFloat() * 6.28f
            Platform(left, y, width, PlatformKind.MOVING, anchorX = left, range = range, phase = phase, onPath = true)
        } else {
            Platform(left, y, width, PlatformKind.STONE, onPath = true)
        }
    }

    /**
     * Centre of the next path slab, between [lo] and [hi]. It always moves sideways from the last one,
     * by at least [MIN_SHIFT] of the edge-to-edge distance, so a run means steering and not just
     * jumping straight up. It never moves farther than a jump can carry. When the chosen side runs
     * into a wall it tries the other side, so slabs don't pile up against the walls.
     */
    private fun nextCenter(width: Float, lo: Float, hi: Float): Float {
        // The floor spans the shaft, so the first slab can go anywhere.
        if (lastWidth >= SinkingMineWorld.WIDTH) return lo + random.nextFloat() * (hi - lo)
        val touching = lastWidth / 2f + width / 2f
        val far = min(touching + SIDE_REACH - lastReach, MAX_SHIFT)
        val near = min(touching * MIN_SHIFT, far)
        val shift = near + random.nextFloat() * (far - near)
        val side = if (random.nextBoolean()) 1f else -1f
        val first = lastCenter + side * shift
        val other = lastCenter - side * shift
        return when {
            first in lo..hi -> first
            other in lo..hi -> other
            // Neither fits this far: go to the roomier side, as far as it allows. With [WIDE] capped
            // that side always has room for the least shift.
            hi - lastCenter > lastCenter - lo -> min(hi, lastCenter + shift)
            else -> max(lo, lastCenter - shift)
        }
    }

    private fun extraSlab(main: Platform, y: Float, width: Float, platforms: MutableList<Platform>) {
        val w = width * 0.8f
        val minLeft = SinkingMineWorld.WALL + MARGIN
        val maxLeft = SinkingMineWorld.WIDTH - SinkingMineWorld.WALL - MARGIN - w
        val left = minLeft + random.nextFloat() * (maxLeft - minLeft)
        val clear = left + w + MIN_SEPARATION < main.anchorX - main.range ||
            left > main.anchorX + main.range + main.width + MIN_SEPARATION
        if (!clear) return
        val kind = if (random.nextFloat() < 0.65f) PlatformKind.CRUMBLE else PlatformKind.STONE
        // A little above or below the main slab so the rows don't look ruled.
        platforms += Platform(left, y + (random.nextFloat() - 0.5f) * 60f, w, kind)
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    companion object {
        const val RAMP_HEIGHT = 7000f
        const val MIN_GAP = 150f
        const val MAX_GAP = 230f
        /**
         * Widest early slab, before its up-to-15% random stretch. Kept narrow enough that a slab in the
         * middle of the shaft still has room on one side for the next one's least shift.
         */
        const val WIDE = 210f
        const val NARROW = 150f
        const val MARGIN = 8f

        /** Horizontal air between slab edges that a jump can always cross. */
        const val SIDE_REACH = 200f

        /** Least sideways move between path slabs, as a share of the distance at which their edges meet. */
        const val MIN_SHIFT = 0.7f

        /** Most sideways move between path slab centres. Farther than this a jump can't always make it. */
        const val MAX_SHIFT = 270f
        const val MOVING_FROM = 1200f
        const val MOVE_RANGE = 110f
        const val MIN_MOVE_RANGE = 30f
        const val EXTRA_CHANCE = 0.45f
        const val MIN_SEPARATION = 40f

        /** Both walls are GRIP for the first stretch, so the first jumps teach the wall slide. */
        const val FIRST_GRIP_MIN = 1200f
        const val FIRST_GRIP_MAX = 1400f

        /** Height of one wall block. A plain span is exactly one block. */
        const val SPAN_MIN = 500f
        const val SPAN_MAX = 1400f
        private const val WALL_SEED = 0x6A1DL
    }
}
