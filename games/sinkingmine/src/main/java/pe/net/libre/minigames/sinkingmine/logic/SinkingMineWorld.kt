package pe.net.libre.minigames.sinkingmine.logic

import pe.net.libre.minigames.core.engine.circlesOverlap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * The whole game state, mutated in place by [step]. Pure Kotlin, no Android types.
 *
 * World units: [WIDTH] across, and height grows upward from the floor at 0. The player is a box
 * standing on its feet at ([x], [y]). Slime rises from below at [lavaY]. The same seed and the same
 * inputs always give the same run.
 */
class SinkingMineWorld(seed: Long = 0L) {
    private val generator = LevelGenerator(seed)
    private val random = Random(seed xor SPARK_SEED)

    val platforms = ArrayList<Platform>()
    val pickups = ArrayList<Pickup>()
    val sparks = ArrayList<Spark>()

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
    /** Ghosts held, up to [MAX_GHOSTS]. Each one is a rescue from the slime. */
    var ghosts = 0
        private set

    val shield: Boolean get() = ghosts > 0

    /** A ghost touched while the player holds [MAX_GHOSTS] stays put, so it isn't wasted. */
    val ghostsFull: Boolean get() = ghosts >= MAX_GHOSTS

    /** 1 when gravity pulls down, -1 when flipped. The player then walks on slab undersides. */
    var gravity = 1
        private set
    var flipCooldown = 0
        private set
    var flips = 0
        private set

    /** -1 or 1 while sliding down a wall on that side, else 0. */
    var wallSide = 0
        private set
    private var wallLock = 0
    private var flipWasDown = false

    /** Steps left in which the slime cannot hurt the player, after a rescue. */
    var invulnerable = 0
        private set
    var gems = 0
        private set

    // Environment.
    var lavaY = START_LAVA
        private set
    var cameraY = 0f
        private set
    var bestFeet = 0f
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
    val score: Int get() = heightMeters + gems * GEM_SCORE
    val dashReady: Boolean get() = dashCooldown == 0
    val flipReady: Boolean get() = flipCooldown == 0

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
    }

    fun step(input: MineInput) {
        hold()
        events.clear()
        if (phase != Phase.PLAYING) return
        steps++
        movePlatforms()
        movePlayer(input)
        collide()
        collect()
        raiseLava()
        checkDeath()
        followCamera()
        updateSparks()
        build()
    }

    private fun build() {
        generator.fill(cameraY + viewHeight + BUILD_AHEAD, platforms, pickups)
        val floor = cameraY - PRUNE_BEHIND
        platforms.removeAll { it.y < floor }
        pickups.removeAll { it.taken || it.y < floor }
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
        if (dashCooldown > 0) dashCooldown--
        if (invulnerable > 0) invulnerable--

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
        wallSide = if (!onGround && wallLock == 0 && dir != 0 && touchingWall(dir)) dir else 0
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
        gravity = -gravity
        flips++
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

    private fun collect() {
        val cy = y + gravity * HEIGHT / 2f
        for (p in pickups) {
            if (p.taken || !circlesOverlap(x, cy, PICKUP_REACH, p.x, p.y, PICKUP_RADIUS)) continue
            if (p.kind == PickupKind.GHOST && ghostsFull) continue
            p.taken = true
            when (p.kind) {
                PickupKind.GEM -> gems++
                PickupKind.GHOST -> ghosts++
            }
            events += MineEvent(if (p.kind == PickupKind.GEM) EventKind.GEM else EventKind.GHOST, p.x, p.y)
            repeat(6) { spark(SparkKind.GEM, p.x, p.y) }
        }
    }

    private fun raiseLava() {
        val ahead = max(0f, bodyBottom - lavaY - CATCH_UP_GAP)
        val speed = min(LAVA_MAX, LAVA_START_SPEED + bestFeet * LAVA_RAMP) + ahead * CATCH_UP_RATE
        lavaY += speed * DT
    }

    private fun checkDeath() {
        val swallowed = lavaY > bodyBottom + LAVA_FORGIVENESS && invulnerable == 0
        val fellOut = bodyBottom < cameraY - FALL_OUT_MARGIN
        if (!swallowed && !fellOut) return
        if (shield) {
            rescue()
        } else {
            phase = Phase.GAME_OVER
            events += MineEvent(EventKind.DEATH, x, centerY)
        }
    }

    /** One ghost spends itself to throw the player clear of the slime and push the slime back. */
    private fun rescue() {
        // Read before gravity resets, or a flipped body would jump up by its own height.
        val bottom = bodyBottom
        ghosts--
        invulnerable = RESCUE_STEPS
        gravity = 1
        vy = RESCUE_SPEED
        onGround = false
        standing = null
        canCutJump = false
        y = max(bottom, max(lavaY + 40f, cameraY + HEIGHT))
        lavaY -= RESCUE_PUSH_BACK
        events += MineEvent(EventKind.RESCUE, x, centerY)
        repeat(10) { spark(SparkKind.SPLASH, x, lavaY + RESCUE_PUSH_BACK) }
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
        const val DASH_SPEED = 1150f
        const val DASH_STEPS = 12
        const val DASH_COOLDOWN = 55
        const val SLIDE_SPEED = 240f
        const val WALL_KICK = 520f
        const val WALL_LOCK = 10
        const val FLIP_COOLDOWN = 40
        const val COYOTE = 6
        const val JUMP_BUFFER = 7
        const val HARD_LANDING = 500f
        const val LAND_SLACK = 2f
        const val CRUMBLE_STEPS = 28
        const val MOVE_SPEED = 1.4f

        const val START_LAVA = -430f

        /** Below the starting distance, so a run doesn't open with a warning. */
        const val DANGER_GAP = 350f
        const val LAVA_START_SPEED = 75f
        const val LAVA_RAMP = 0.025f
        const val LAVA_MAX = 230f
        const val CATCH_UP_GAP = 1000f
        const val CATCH_UP_RATE = 0.5f
        const val LAVA_FORGIVENESS = 4f
        const val RESCUE_STEPS = 90
        const val RESCUE_SPEED = 1500f
        const val RESCUE_PUSH_BACK = 380f

        const val MAX_GHOSTS = 2
        const val PICKUP_RADIUS = 30f
        const val PICKUP_REACH = 38f
        const val GEM_SCORE = 10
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
    }
}
