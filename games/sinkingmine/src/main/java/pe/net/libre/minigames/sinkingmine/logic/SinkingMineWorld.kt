package pe.net.libre.minigames.sinkingmine.logic

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * The whole game state, mutated in place by [step]. Pure Kotlin, no Android types.
 *
 * World units: [WIDTH] across, and height grows upward from the floor at 0. The player is a box
 * standing on its feet at ([x], [y]). The tide rises from below at [lavaY]. The same seed and the same
 * inputs always give the same run. Score is height. Ghosts climb the shaft as atmosphere and are
 * never read by the rules.
 */
class SinkingMineWorld(seed: Long = 0L) {
    private val generator = LevelGenerator(seed)
    private val surge = Surge(seed xor SURGE_SEED)
    private val ghostPack: GhostPack

    val platforms = ArrayList<Platform>()
    val sparks = Sparks(seed xor SPARK_SEED)

    /** Left and right wall spans, lowest first, built a little above the view. Spans far below it are dropped. */
    val leftSpans: ArrayList<WallSpan> get() = generator.leftSpans
    val rightSpans: ArrayList<WallSpan> get() = generator.rightSpans

    /** What happened in the last step. Cleared at the start of each step. */
    val events = ArrayList<MineEvent>()

    var phase = Phase.PLAYING
        private set
    var steps = 0L
        private set

    // Player.
    var x = WIDTH / 2f
        private set
    var y = 0f
        private set
    var vx = 0f
        private set
    var vy = 0f
        private set
    var facing = 1
        private set
    var onGround = true
        private set
    var dashLeft = 0
        private set
    var dashCooldown = 0
        private set

    /** 1 when gravity pulls down, -1 when flipped. The player then walks on slab undersides. */
    var gravity = 1
        private set
    var flipCooldown = 0
        private set

    /** Flips left. Going upside down costs one, coming back is free. */
    var flipCharges = MAX_FLIP_CHARGES
        private set

    /** Flips spent so far this run. */
    var flips = 0
        private set
    private var nextFlipRegenMeters = FLIP_REGEN_METERS

    /** -1 or 1 while sliding down a wall on that side, else 0. */
    var wallSide = 0
        private set
    private var wallLock = 0

    // Environment.
    var lavaY = START_LAVA
        private set
    var cameraY = 0f
        private set
    var bestFeet = 0f
        private set

    /** Where the tide is in its surge cycle. */
    val surgeStage: SurgeStage get() = surge.stage

    /** The wall span Moth was beside when it died, or null if it wasn't beside a grip span. */
    var deathGrip: WallSpan? = null
        private set

    /** -1 or 1, the side of [deathGrip], else 0. */
    var deathGripSide = 0
        private set

    /** Height of the visible window in world units. The screen sets it once it has a size. */
    var viewHeight = DEFAULT_VIEW_HEIGHT
        set(value) {
            field = value
            if (steps == 0L) {
                cameraY = -value * START_CAMERA_FRACTION
                prevCameraY = cameraY
            }
        }

    // Where things were before the last step. The renderer blends toward the current values.
    var prevX = x
        private set
    var prevCenterY = 0f
        private set
    var prevCameraY = 0f
        private set

    private var standing: Platform? = null
    private var coyote = 0
    private var jumpBuffer = 0
    private val jumpPress = Press()
    private val dashPress = Press()
    private val flipPress = Press()
    private var canCutJump = false

    val heightMeters: Int get() = (bestFeet / UNITS_PER_METER).toInt()
    val score: Int get() = heightMeters
    val dashReady: Boolean get() = dashCooldown == 0

    /** Dash cooldown left, from 1 just after a dash to 0 when it is ready. */
    val dashCooldownFraction: Float get() = dashCooldown / DASH_COOLDOWN.toFloat()

    /** Time left before the next flip, from 1 just after one to 0. Applies in both directions. */
    val flipLockout: Float get() = flipCooldown / FLIP_COOLDOWN.toFloat()

    /** True when a flip would work now: not locked out, and a charge left unless Moth is coming back down. */
    val canFlip: Boolean get() = phase == Phase.PLAYING && flipCooldown == 0 && (gravity < 0 || flipCharges > 0)

    /** Ghosts, including the ones that are dying. */
    val ghosts: List<Ghost> get() = ghostPack.ghosts

    /** Ghosts the tide hasn't caught. A ghost counts as caught from the start of its death. */
    val ghostsLeft: Int get() = ghostPack.left

    /** Ghosts caught before Moth died. The count stops when the run ends. */
    val ghostsOutlasted: Int get() = GhostPack.GHOST_COUNT - ghostPack.left

    /** Distance from Moth's lowest point to the tide in screens. Never negative. */
    val hazardScreens: Float get() = ((bodyBottom - lavaY) / viewHeight).coerceAtLeast(0f)

    val hazardState: HazardState
        get() = when {
            hazardScreens < HAZARD_DANGER_SCREENS -> HazardState.DANGER
            hazardScreens < HAZARD_NEAR_SCREENS -> HazardState.NEAR
            else -> HazardState.SAFE
        }

    /** Steps until the next surge while [surgeStage] is IDLE or WARNING, else 0. */
    val stepsToSurge: Int get() = surge.stepsToSurge(steps)

    /** 0 when the warning starts, 1 when the surge hits. 0 outside the warning. */
    val surgeWarningProgress: Float
        get() = if (surgeStage == SurgeStage.WARNING) 1f - stepsToSurge / SURGE_WARNING_STEPS.toFloat() else 0f

    /** True in the last 0.5 s of the warning. */
    val surgeWarningFinal: Boolean get() = surgeStage == SurgeStage.WARNING && stepsToSurge <= SURGE_FINAL_STEPS

    /** 0 to 1 over the 180 ms jump, 0 at other times. */
    val surgeJumpProgress: Float get() = surge.progress(SurgeStage.JUMP)

    /** 0 to 1 over the double-speed stretch after the jump, 0 at other times. */
    val surgeBurstProgress: Float get() = surge.progress(SurgeStage.BURST)

    /** The step the next surge hits. Tests move it to reach a surge quickly. */
    internal var nextSurgeStep: Long
        get() = surge.nextSurgeStep
        set(value) {
            surge.nextSurgeStep = value
        }

    /** The wall span on [side] (-1 left, 1 right) that covers height [y], or null above what is built. */
    fun wallSpanAt(side: Int, y: Float): WallSpan? =
        (if (side < 0) leftSpans else rightSpans).firstOrNull { it.contains(y) }

    /** True when Moth died beside a grip span. */
    val deathBesideGrip: Boolean get() = deathGrip != null

    /** Which grip span Moth died beside, counted from the bottom on its own side starting at 1. 0 if none. */
    val deathGripOrdinal: Int get() = deathGrip?.ordinal ?: 0

    /** Lowest point of the body, where the slime first touches it. */
    val bodyBottom: Float get() = if (gravity > 0) y else y - HEIGHT

    /**
     * How close the slime is, from 0 (farther than [DANGER_GAP]) to 1 (touching). For the red
     * glow and the heartbeat; the rules don't read it.
     */
    val danger: Float get() = (1f - (bodyBottom - lavaY) / DANGER_GAP).coerceIn(0f, 1f)

    /** Middle of the body. Unlike [y] it doesn't jump when gravity flips. */
    val centerY: Float get() = y + gravity * HEIGHT / 2f

    init {
        platforms += Platform(WALL, 0f, WIDTH - 2 * WALL, PlatformKind.STONE)
        standing = platforms[0]
        ghostPack = GhostPack(seed, platforms[0])
        cameraY = -viewHeight * START_CAMERA_FRACTION
        hold()
        build()
    }

    /** Marks the current positions as the previous ones, so a frozen frame draws still. */
    fun hold() {
        prevX = x
        prevCenterY = centerY
        prevCameraY = cameraY
        for (p in platforms) {
            p.prevX = p.x
            p.prevY = p.y
        }
        ghostPack.hold()
    }

    fun step(input: MineInput) {
        hold()
        events.clear()
        if (phase != Phase.PLAYING) return
        steps++
        movePlatforms()
        movePlayer(input)
        collide()
        // One charge back at every 100 m of best height. A milestone reached with all three held is lost.
        repeat(milestonesReached(heightMeters, nextFlipRegenMeters)) {
            nextFlipRegenMeters += FLIP_REGEN_METERS
            if (flipCharges < MAX_FLIP_CHARGES) {
                flipCharges++
                events += MineEvent(EventKind.FLIP_REGAINED, x, centerY)
            }
        }
        raiseLava()
        checkDeath()
        if (phase == Phase.PLAYING) {
            ghostPack.step(steps, lavaY, platforms) { events += MineEvent(EventKind.GHOST_LOST, it.x, it.y) }
        }
        followCamera()
        sparks.step(DT, GRAVITY)
        build()
    }

    private fun build() {
        generator.fill(cameraY + viewHeight + BUILD_AHEAD, platforms)
        val floor = cameraY - PRUNE_BEHIND
        // Keep every slab a ghost stands on or has left, and all the path above it, so it can always climb on.
        val keep = min(floor, ghostPack.lowestSlabY - 1f)
        platforms.removeAll { it.y < keep }
        leftSpans.removeAll { it.y1 < floor }
        rightSpans.removeAll { it.y1 < floor }
    }

    private fun movePlatforms() {
        for (p in platforms) {
            when {
                p.broken -> {
                    p.fallSpeed += GRAVITY * DT
                    p.y -= p.fallSpeed * DT
                }
                p.kind == PlatformKind.MOVING -> {
                    val nx = p.anchorX + sin(steps * DT * MOVE_SPEED + p.phase) * p.range
                    p.dx = nx - p.x
                    p.x = nx
                }
                p.crumbleLeft > 0 -> if (--p.crumbleLeft == 0) p.broken = true
            }
        }
        if (standing?.solid == false) standing = null
    }

    private fun movePlayer(input: MineInput) {
        val dir = input.direction
        if (dir != 0) facing = dir
        readPresses(input)
        tickTimers()
        if (onGround) standing?.let { x += it.dx }
        if (dashLeft > 0) dashStep() else runAndFall(dir, input.jump)
        val running = onGround && dashLeft == 0
        if (running && abs(vx) > RUN_DUST_SPEED && steps % RUN_DUST_EVERY == 0L) {
            sparks.add(SparkKind.DUST, x - facing * HALF_WIDTH, y)
        }
        x += vx * DT
        y += vy * DT
        val inside = x.coerceIn(WALL + HALF_WIDTH, WIDTH - WALL - HALF_WIDTH)
        if (inside != x) {
            x = inside
            vx = 0f
        }
    }

    /** Acts on buttons as they go down. A button held over several steps acts once. */
    private fun readPresses(input: MineInput) {
        if (jumpPress.down(input.jump)) jumpBuffer = JUMP_BUFFER
        if (dashPress.down(input.dash) && dashCooldown == 0) {
            if (input.dashDir != 0) facing = input.dashDir
            dashLeft = DASH_STEPS
            dashCooldown = DASH_COOLDOWN
            events += MineEvent(EventKind.DASH, x, centerY)
        }
        if (flipPress.down(input.flip)) tryFlip()
    }

    private fun tickTimers() {
        flipCooldown = (flipCooldown - 1).coerceAtLeast(0)
        wallLock = (wallLock - 1).coerceAtLeast(0)
        if (dashCooldown > 0 && --dashCooldown == 0) events += MineEvent(EventKind.DASH_READY, x, centerY)
    }

    private fun dashStep() {
        dashLeft--
        vx = facing * DASH_SPEED
        vy = 0f
        if (steps % 2L == 0L) sparks.add(SparkKind.DASH, x - facing * 14f, centerY)
    }

    private fun runAndFall(dir: Int, jumpHeld: Boolean) {
        slideOnWall(dir)
        val accel = when {
            dir == 0 -> if (onGround) GROUND_BRAKE else AIR_BRAKE
            onGround -> GROUND_ACCEL
            else -> AIR_ACCEL
        }
        vx = approach(vx, dir * MAX_RUN, accel * DT)
        // Positive fall is speed toward the floor of the current gravity.
        var fall = -vy * gravity + GRAVITY * DT
        fall = fall.coerceIn(-JUMP_SPEED * 1.5f, if (wallSide != 0) SLIDE_SPEED else MAX_FALL)
        vy = -fall * gravity
        useJumpBuffer()
        // Letting go early makes a shorter hop.
        if (canCutJump && !jumpHeld && vy * gravity > CUT_SPEED) vy = CUT_SPEED * gravity
    }

    /** Pressed into a grip span while in the air: slide. Plain wall gives no hold. */
    private fun slideOnWall(dir: Int) {
        val grips = dir != 0 && touchingWall(x, dir) && wallSpanAt(dir, centerY)?.grip == true
        wallSide = if (!onGround && wallLock == 0 && grips) dir else 0
        if (wallSide != 0 && steps % WALL_DUST_EVERY == 0L) {
            sparks.add(SparkKind.DUST, x + wallSide * HALF_WIDTH, centerY)
        }
    }

    private fun useJumpBuffer() {
        if (jumpBuffer == 0) return
        jumpBuffer--
        if (onGround || coyote > 0) jump() else if (wallSide != 0) wallJump()
    }

    private fun wallJump() {
        vy = JUMP_SPEED * 0.95f * gravity
        vx = -wallSide * WALL_KICK
        facing = -wallSide
        wallLock = WALL_LOCK
        jumpBuffer = 0
        canCutJump = true
        events += MineEvent(EventKind.WALL_JUMP, x, centerY)
        repeat(3) { sparks.add(SparkKind.DUST, x + wallSide * HALF_WIDTH, y + gravity * 30f) }
    }

    private fun tryFlip() {
        if (flipCooldown > 0) return
        if (gravity > 0) {
            if (flipCharges == 0) return
            flipCharges--
            flips++
        }
        gravity = -gravity
        flipCooldown = FLIP_COOLDOWN
        onGround = false
        standing = null
        coyote = 0
        vy *= 0.3f
        // The body flips about its middle, so the contact point moves from one end to the other.
        y += gravity * -HEIGHT
        events += MineEvent(EventKind.FLIP, x, centerY)
        repeat(8) { sparks.add(SparkKind.FLIP, x, y + gravity * HEIGHT / 2f) }
    }

    private fun jump() {
        vy = JUMP_SPEED * gravity
        onGround = false
        standing = null
        coyote = 0
        jumpBuffer = 0
        canCutJump = true
        events += MineEvent(EventKind.JUMP, x, y)
        repeat(3) { sparks.add(SparkKind.DUST, x, y) }
    }

    private fun collide() {
        val prevFeet = y - vy * DT
        val land = if (vy * gravity <= 0f) landingSlab(platforms, gravity, x, y, prevFeet) else null
        if (land != null) {
            val surface = surfaceOf(land, gravity)
            val impact = -vy * gravity
            if (!onGround) events += MineEvent(EventKind.LAND, x, surface, impact, land)
            if (!onGround && impact > HARD_LANDING) repeat(4) { sparks.add(SparkKind.DUST, x, surface) }
            y = surface
            vy = 0f
            onGround = true
            canCutJump = false
            standing = land
            coyote = COYOTE
            if (land.kind == PlatformKind.CRUMBLE && land.crumbleLeft < 0) land.crumbleLeft = CRUMBLE_STEPS
        } else {
            onGround = false
            standing = null
            if (coyote > 0) coyote--
        }
        bestFeet = max(bestFeet, bodyBottom)
    }

    private fun raiseLava() {
        surge.advance(steps)?.let { events += MineEvent(it, x, lavaY) }
        val ahead = max(0f, bodyBottom - lavaY - CATCH_UP_GAP)
        val speed = min(LAVA_MAX, LAVA_START_SPEED + bestFeet * LAVA_RAMP) + ahead * CATCH_UP_RATE
        lavaY += surge.rise(speed, DT)
    }

    private fun checkDeath() {
        val swallowed = lavaY > bodyBottom + LAVA_FORGIVENESS
        val fellOut = bodyBottom < cameraY - FALL_OUT_MARGIN
        if (!swallowed && !fellOut) return
        phase = Phase.GAME_OVER
        deathGripSide = nearestWall(x)
        deathGrip = wallSpanAt(deathGripSide, centerY)?.takeIf { it.grip && wallGap(x) <= BESIDE_WALL }
        if (deathGrip == null) deathGripSide = 0
        events += MineEvent(EventKind.DEATH, x, centerY)
    }

    private fun followCamera() {
        val target = bodyBottom - viewHeight * CAMERA_ANCHOR
        if (target > cameraY) cameraY += (target - cameraY) * CAMERA_EASE
    }

    companion object {
        const val WIDTH = 720f
        const val WALL = 56f
        const val DT = 1f / 60f
        const val HALF_WIDTH = 24f
        const val HEIGHT = 70f

        const val GRAVITY = 2300f
        const val MAX_FALL = 1500f
        const val JUMP_SPEED = 1150f
        const val CUT_SPEED = 420f
        const val MAX_RUN = 420f
        const val GROUND_ACCEL = 4800f
        const val AIR_ACCEL = 3000f
        const val GROUND_BRAKE = 5200f
        const val AIR_BRAKE = 1400f
        // 10 steps at 1380 is the old 12 at 1150: the same distance in 160 ms.
        const val DASH_SPEED = 1380f
        const val DASH_STEPS = 10
        const val DASH_COOLDOWN = 72
        const val SLIDE_SPEED = 240f
        const val WALL_KICK = 520f
        const val WALL_LOCK = 10
        const val FLIP_COOLDOWN = 40
        const val MAX_FLIP_CHARGES = 3
        const val FLIP_REGEN_METERS = 100
        const val COYOTE = 6
        const val JUMP_BUFFER = 7
        const val HARD_LANDING = 500f
        const val LAND_SLACK = 2f
        const val CRUMBLE_STEPS = 28
        const val MOVE_SPEED = 1.4f

        const val START_LAVA = -430f

        /** Tide closer than this many screens is DANGER. See DESIGN.md for why these are not 3 and 8. */
        const val HAZARD_DANGER_SCREENS = 0.12f

        /** Closer than this many screens and Moth is NEAR the tide, further and it is SAFE. */
        const val HAZARD_NEAR_SCREENS = 0.25f

        /** Below the starting distance, so a run doesn't open with a warning. */
        const val DANGER_GAP = 350f
        const val LAVA_START_SPEED = 75f
        const val LAVA_RAMP = 0.025f
        const val LAVA_MAX = 230f
        const val CATCH_UP_GAP = 1000f
        const val CATCH_UP_RATE = 0.5f
        const val LAVA_FORGIVENESS = 4f

        const val FIRST_SURGE_STEP = Surge.FIRST_SURGE_STEP
        const val SURGE_EVERY_MIN = Surge.SURGE_EVERY_MIN
        const val SURGE_EVERY_MAX = Surge.SURGE_EVERY_MAX
        const val SURGE_WARNING_STEPS = Surge.SURGE_WARNING_STEPS
        const val SURGE_FINAL_STEPS = Surge.SURGE_FINAL_STEPS
        const val SURGE_JUMP = Surge.SURGE_JUMP
        const val SURGE_JUMP_STEPS = Surge.SURGE_JUMP_STEPS
        const val SURGE_BURST_FACTOR = Surge.SURGE_BURST_FACTOR
        const val SURGE_BURST_STEPS = Surge.SURGE_BURST_STEPS

        /** How far from a wall counts as beside it, for the death cause. */
        const val BESIDE_WALL = 60f

        const val UNITS_PER_METER = 40f

        const val DEFAULT_VIEW_HEIGHT = 1400f
        const val START_CAMERA_FRACTION = 0.2f
        const val CAMERA_ANCHOR = 0.55f
        const val CAMERA_EASE = 0.14f
        const val FALL_OUT_MARGIN = 60f
        const val BUILD_AHEAD = 500f
        const val PRUNE_BEHIND = 300f
        const val MAX_SPARKS = Sparks.MAX
        private const val RUN_DUST_SPEED = 300f
        private const val RUN_DUST_EVERY = 12L
        private const val WALL_DUST_EVERY = 5L
        private const val SPARK_SEED = 0x5EED5L
        private const val SURGE_SEED = 0x5E46EL
    }
}

/** How many 100 m flip milestones, starting at [next], a best height of [meters] has reached. */
internal fun milestonesReached(meters: Int, next: Int): Int =
    if (meters < next) 0 else (meters - next) / SinkingMineWorld.FLIP_REGEN_METERS + 1

/** True on the step a button goes down, false while it stays held. */
private class Press {
    private var was = false

    fun down(now: Boolean): Boolean = (now && !was).also { was = now }
}

private fun approach(value: Float, target: Float, delta: Float): Float = when {
    abs(target - value) <= delta -> target
    target > value -> value + delta
    else -> value - delta
}

private fun touchingWall(x: Float, dir: Int): Boolean = if (dir < 0) {
    x <= SinkingMineWorld.WALL + SinkingMineWorld.HALF_WIDTH + 1f
} else {
    x >= SinkingMineWorld.WIDTH - SinkingMineWorld.WALL - SinkingMineWorld.HALF_WIDTH - 1f
}

/** Distances from the body to the left and right walls. */
private fun leftGap(x: Float) = x - SinkingMineWorld.HALF_WIDTH - SinkingMineWorld.WALL
private fun rightGap(x: Float) = SinkingMineWorld.WIDTH - SinkingMineWorld.WALL - SinkingMineWorld.HALF_WIDTH - x

/** -1 when the left wall is nearer, 1 for the right. */
private fun nearestWall(x: Float) = if (leftGap(x) <= rightGap(x)) -1 else 1
private fun wallGap(x: Float) = min(leftGap(x), rightGap(x))

/** The face of a slab the player stands on: its top, or its underside while flipped. */
internal fun surfaceOf(p: Platform, gravity: Int) = if (gravity > 0) p.y else p.y - Platform.THICKNESS

/** The slab whose face the feet crossed this step, the first one met on the way, or null. */
internal fun landingSlab(platforms: List<Platform>, gravity: Int, x: Float, feet: Float, prevFeet: Float): Platform? {
    var best: Platform? = null
    for (p in platforms) {
        val metFirst = best == null || (if (gravity > 0) p.y > best.y else p.y < best.y)
        if (lands(p, gravity, x, feet, prevFeet) && metFirst) best = p
    }
    return best
}

private fun lands(p: Platform, gravity: Int, x: Float, feet: Float, prevFeet: Float): Boolean {
    val face = surfaceOf(p, gravity)
    val slack = SinkingMineWorld.LAND_SLACK
    val crossed = if (gravity > 0) {
        prevFeet >= face - slack && feet <= face
    } else {
        prevFeet <= face + slack && feet >= face
    }
    val reach = SinkingMineWorld.HALF_WIDTH * 0.7f
    val under = x + reach > p.x && x - reach < p.x + p.width
    return p.solid && crossed && under
}
