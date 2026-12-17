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
    private val random = Random(seed xor SPARK_SEED)
    private val surgeRandom = Random(seed xor SURGE_SEED)
    private val ghostPack: GhostPack

    val platforms = ArrayList<Platform>()
    val sparks = ArrayList<Spark>()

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
    private var flipWasDown = false

    // Environment.
    var lavaY = START_LAVA
        private set
    var cameraY = 0f
        private set
    var bestFeet = 0f
        private set

    /** Where the tide is in its surge cycle. */
    var surgeStage = SurgeStage.IDLE
        private set
    private var nextSurgeStep = FIRST_SURGE_STEP.toLong()
    private var surgeStep = 0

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
    private var jumpWasDown = false
    private var dashWasDown = false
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
    val stepsToSurge: Int
        get() = if (surgeStage == SurgeStage.IDLE || surgeStage == SurgeStage.WARNING) {
            (nextSurgeStep - steps).toInt().coerceAtLeast(0)
        } else {
            0
        }

    /** 0 when the warning starts, 1 when the surge hits. 0 outside the warning. */
    val surgeWarningProgress: Float
        get() = if (surgeStage == SurgeStage.WARNING) 1f - stepsToSurge / SURGE_WARNING_STEPS.toFloat() else 0f

    /** True in the last 0.5 s of the warning. */
    val surgeWarningFinal: Boolean get() = surgeStage == SurgeStage.WARNING && stepsToSurge <= SURGE_FINAL_STEPS

    /** 0 to 1 over the 180 ms jump, 0 at other times. */
    val surgeJumpProgress: Float
        get() = if (surgeStage == SurgeStage.JUMP) surgeStep / SURGE_JUMP_STEPS.toFloat() else 0f

    /** 0 to 1 over the double-speed stretch after the jump, 0 at other times. */
    val surgeBurstProgress: Float
        get() = if (surgeStage == SurgeStage.BURST) surgeStep / SURGE_BURST_STEPS.toFloat() else 0f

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
        raiseLava()
        checkDeath()
        if (phase == Phase.PLAYING) {
            ghostPack.step(steps, lavaY, platforms) { events += MineEvent(EventKind.GHOST_LOST, it.x, it.y) }
        }
        followCamera()
        updateSparks()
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
        val dir = (if (input.right) 1 else 0) - (if (input.left) 1 else 0)
        if (dir != 0) facing = dir
        if (input.jump && !jumpWasDown) jumpBuffer = JUMP_BUFFER
        jumpWasDown = input.jump
        if (input.dash && !dashWasDown) tryDash(input.dashDir)
        dashWasDown = input.dash
        if (input.flip && !flipWasDown) tryFlip()
        flipWasDown = input.flip
        if (flipCooldown > 0) flipCooldown--
        if (wallLock > 0) wallLock--
        if (dashCooldown > 0 && --dashCooldown == 0) events += MineEvent(EventKind.DASH_READY, x, centerY)

        if (onGround) standing?.let { x += it.dx }
        if (dashLeft > 0) {
            dashLeft--
            vx = facing * DASH_SPEED
            vy = 0f
            if (steps % 2L == 0L) spark(SparkKind.DASH, x - facing * 14f, centerY)
        } else {
            runAndFall(dir, input.jump)
        }
        if (onGround && dashLeft == 0 && abs(vx) > RUN_DUST_SPEED && steps % RUN_DUST_EVERY == 0L) {
            spark(SparkKind.DUST, x - facing * HALF_WIDTH, y)
        }
        x += vx * DT
        y += vy * DT
        if (x < WALL + HALF_WIDTH || x > WIDTH - WALL - HALF_WIDTH) {
            x = x.coerceIn(WALL + HALF_WIDTH, WIDTH - WALL - HALF_WIDTH)
            vx = 0f
        }
    }

    private fun runAndFall(dir: Int, jumpHeld: Boolean) {
        wallSide = if (!onGround && wallLock == 0 && dir != 0 && holdsWall(dir)) dir else 0
        if (wallSide != 0 && steps % WALL_DUST_EVERY == 0L) spark(SparkKind.DUST, x + wallSide * HALF_WIDTH, centerY)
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
        if (jumpBuffer > 0) {
            jumpBuffer--
            if (onGround || coyote > 0) jump() else if (wallSide != 0) wallJump()
        }
        // Letting go early makes a shorter hop.
        if (canCutJump && !jumpHeld && vy * gravity > CUT_SPEED) vy = CUT_SPEED * gravity
    }

    /** Pressed against the wall on side [dir] with a grip span beside Moth. Plain wall gives no hold. */
    private fun holdsWall(dir: Int): Boolean = touchingWall(dir) && wallSpanAt(dir, centerY)?.grip == true

    private fun touchingWall(dir: Int): Boolean =
        if (dir < 0) x <= WALL + HALF_WIDTH + 1f else x >= WIDTH - WALL - HALF_WIDTH - 1f

    private fun wallJump() {
        vy = JUMP_SPEED * 0.95f * gravity
        vx = -wallSide * WALL_KICK
        facing = -wallSide
        wallLock = WALL_LOCK
        jumpBuffer = 0
        canCutJump = true
        events += MineEvent(EventKind.WALL_JUMP, x, centerY)
        repeat(3) { spark(SparkKind.DUST, x + wallSide * HALF_WIDTH, y + gravity * 30f) }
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
        repeat(8) { spark(SparkKind.FLIP, x, y + gravity * HEIGHT / 2f) }
    }

    private fun jump() {
        vy = JUMP_SPEED * gravity
        onGround = false
        standing = null
        coyote = 0
        jumpBuffer = 0
        canCutJump = true
        events += MineEvent(EventKind.JUMP, x, y)
        repeat(3) { spark(SparkKind.DUST, x, y) }
    }

    private fun tryDash(dashDir: Int) {
        if (dashCooldown > 0) return
        if (dashDir != 0) facing = dashDir
        dashLeft = DASH_STEPS
        dashCooldown = DASH_COOLDOWN
        events += MineEvent(EventKind.DASH, x, centerY)
    }

    private fun collide() {
        val prevFeet = y - vy * DT
        val land = if (vy * gravity <= 0f) landingSlab(prevFeet) else null
        if (land != null) {
            val surface = surfaceOf(land)
            val impact = -vy * gravity
            if (!onGround) events += MineEvent(EventKind.LAND, x, surface, impact, land)
            if (!onGround && impact > HARD_LANDING) repeat(4) { spark(SparkKind.DUST, x, surface) }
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
        regainFlips()
    }

    /** One charge back at every 100 m of best height. A milestone reached with all three held is lost. */
    private fun regainFlips() {
        while (heightMeters >= nextFlipRegenMeters) {
            nextFlipRegenMeters += FLIP_REGEN_METERS
            if (flipCharges >= MAX_FLIP_CHARGES) continue
            flipCharges++
            events += MineEvent(EventKind.FLIP_REGAINED, x, centerY)
        }
    }

    /** The face of a slab the player stands on: its top, or its underside while flipped. */
    private fun surfaceOf(p: Platform) = if (gravity > 0) p.y else p.y - Platform.THICKNESS

    /** The highest slab whose top the feet crossed this step, or null. */
    private fun landingSlab(prevFeet: Float): Platform? {
        var best: Platform? = null
        for (p in platforms) {
            if (!p.solid) continue
            val face = surfaceOf(p)
            val crossed = if (gravity > 0) prevFeet >= face - LAND_SLACK && y <= face
            else prevFeet <= face + LAND_SLACK && y >= face
            if (!crossed) continue
            if (x + HALF_WIDTH * 0.7f <= p.x || x - HALF_WIDTH * 0.7f >= p.x + p.width) continue
            // Of the slabs crossed, take the one met first on the way.
            if (best == null || (gravity > 0 && p.y > best.y) || (gravity < 0 && p.y < best.y)) best = p
        }
        return best
    }

    private fun raiseLava() {
        advanceSurgeSchedule()
        val ahead = max(0f, bodyBottom - lavaY - CATCH_UP_GAP)
        var speed = min(LAVA_MAX, LAVA_START_SPEED + bestFeet * LAVA_RAMP) + ahead * CATCH_UP_RATE
        when (surgeStage) {
            SurgeStage.JUMP -> {
                lavaY += SURGE_JUMP / SURGE_JUMP_STEPS
                if (++surgeStep >= SURGE_JUMP_STEPS) startSurgeStage(SurgeStage.BURST)
            }
            SurgeStage.BURST -> {
                speed *= SURGE_BURST_FACTOR
                if (++surgeStep >= SURGE_BURST_STEPS) startSurgeStage(SurgeStage.IDLE)
            }
            else -> Unit
        }
        lavaY += speed * DT
    }

    /** Starts the warning 2 s ahead of a surge, then the surge itself, and picks the next one. */
    private fun advanceSurgeSchedule() {
        if (surgeStage == SurgeStage.IDLE && nextSurgeStep - steps <= SURGE_WARNING_STEPS) {
            startSurgeStage(SurgeStage.WARNING)
            events += MineEvent(EventKind.SURGE_WARNING, x, lavaY)
        }
        if (surgeStage == SurgeStage.WARNING && steps >= nextSurgeStep) {
            startSurgeStage(SurgeStage.JUMP)
            nextSurgeStep = steps + SURGE_EVERY_MIN + surgeRandom.nextInt(SURGE_EVERY_MAX - SURGE_EVERY_MIN + 1)
            events += MineEvent(EventKind.SURGE, x, lavaY)
        }
    }

    private fun startSurgeStage(stage: SurgeStage) {
        surgeStage = stage
        surgeStep = 0
    }

    private fun checkDeath() {
        val swallowed = lavaY > bodyBottom + LAVA_FORGIVENESS
        val fellOut = bodyBottom < cameraY - FALL_OUT_MARGIN
        if (!swallowed && !fellOut) return
        phase = Phase.GAME_OVER
        noteGrip()
        events += MineEvent(EventKind.DEATH, x, centerY)
    }

    /** Remembers the grip span Moth is beside, for the run summary. Plain wall doesn't count. */
    private fun noteGrip() {
        val left = x - HALF_WIDTH - WALL
        val right = WIDTH - WALL - HALF_WIDTH - x
        val side = if (left <= right) -1 else 1
        if (min(left, right) > BESIDE_WALL) return
        val span = wallSpanAt(side, centerY)
        if (span?.grip != true) return
        deathGrip = span
        deathGripSide = side
    }

    private fun followCamera() {
        val target = bodyBottom - viewHeight * CAMERA_ANCHOR
        if (target > cameraY) cameraY += (target - cameraY) * CAMERA_EASE
    }

    private fun spark(kind: SparkKind, px: Float, py: Float) {
        if (sparks.size >= MAX_SPARKS) return
        val life = 14 + random.nextInt(14)
        val vxs = (random.nextFloat() - 0.5f) * 220f
        val vys = when (kind) {
            SparkKind.DASH -> 0f
            SparkKind.FLIP -> 0f
            SparkKind.DUST -> 20f + random.nextFloat() * 90f
            else -> 60f + random.nextFloat() * 260f
        }
        sparks += Spark(px + (random.nextFloat() - 0.5f) * 20f, py, if (kind == SparkKind.DASH || kind == SparkKind.FLIP) 0f else vxs, vys, life, life, kind)
    }

    private fun updateSparks() {
        val it = sparks.iterator()
        while (it.hasNext()) {
            val s = it.next()
            s.x += s.vx * DT
            s.y += s.vy * DT
            if (s.kind == SparkKind.SPLASH) s.vy -= GRAVITY * 0.4f * DT
            if (--s.life <= 0) it.remove()
        }
    }

    private fun approach(value: Float, target: Float, delta: Float): Float = when {
        abs(target - value) <= delta -> target
        target > value -> value + delta
        else -> value - delta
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

        /** First surge at 15 s, then one every 12 to 20 s, each after a 2.0 s warning. */
        const val FIRST_SURGE_STEP = 15 * 60
        const val SURGE_EVERY_MIN = 12 * 60
        const val SURGE_EVERY_MAX = 20 * 60
        const val SURGE_WARNING_STEPS = 2 * 60
        const val SURGE_FINAL_STEPS = 30

        /** 10 dp on a 360 dp design width, in world units at [WIDTH] 720, over 180 ms. */
        const val SURGE_JUMP = 20f
        const val SURGE_JUMP_STEPS = 11

        /** Tuning addition, not in the design: the tide rises at double speed for a second after the jump. */
        const val SURGE_BURST_FACTOR = 2f
        const val SURGE_BURST_STEPS = 60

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
        const val MAX_SPARKS = 160
        private const val RUN_DUST_SPEED = 300f
        private const val RUN_DUST_EVERY = 12L
        private const val WALL_DUST_EVERY = 5L
        private const val SPARK_SEED = 0x5EED5L
        private const val SURGE_SEED = 0x5E46EL
    }
}
