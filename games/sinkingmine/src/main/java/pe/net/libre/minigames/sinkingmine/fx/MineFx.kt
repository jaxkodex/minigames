package pe.net.libre.minigames.sinkingmine.fx

import pe.net.libre.minigames.sinkingmine.logic.EventKind
import pe.net.libre.minigames.sinkingmine.logic.MineEvent
import pe.net.libre.minigames.sinkingmine.logic.Platform
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld.Companion.DT
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld.Companion.MAX_RUN
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Animation state that sits on top of the rules: squash and stretch, lean, run bob, the flip spin,
 * dash afterimages, screen shake, flashes and the death fall. It reads the world and its events,
 * and the world never reads it back. Advance it once per simulation step.
 */
class MineFx {
    /** Steps since this run's effects began. Drives idle motion and shake. */
    var t = 0L
        private set

    // Squash and stretch. Positive is tall and thin, negative is short and wide.
    private var stretch = 0f
    private var stretchVel = 0f

    /** Lean in degrees, clockwise on screen. */
    var tilt = 0f
        private set

    private var runPhase = 0f

    /** Height of the run bounce in world units, away from the surface the moth stands on. */
    var bob = 0f
        private set

    /** Alternates every stride, so the run and idle poses make a two-frame cycle. */
    val runFrame: Boolean get() = ((runPhase / PI).toInt() and 1) == 0

    var running = false
        private set

    /** 1 just after a flip, down to 0 when the spin ends. */
    var flip = 0f
        private set

    /** The slab last landed on and how far it is pushed down, in world units. */
    var dipPlatform: Platform? = null
        private set
    var dip = 0f
        private set
    private var dipVel = 0f

    private var trauma = 0f

    /** 0 to 1. The renderer fills the screen with [flashKind]'s color at this strength. */
    var flash = 0f
        private set
    var flashKind = FlashKind.DEATH
        private set

    val trail = Array(TRAIL) { TrailPoint() }
    private var trailHead = 0

    val pops = ArrayList<Pop>()

    // Death fall, in world units.
    var dying = false
        private set
    var deathX = 0f
        private set
    var deathY = 0f
        private set
    var deathSpin = 0f
        private set
    private var deathVx = 0f
    private var deathVy = 0f
    private var deathSteps = 0

    val deathDone: Boolean get() = dying && deathSteps >= DEATH_STEPS

    val scaleX: Float get() = 1f - (stretch + breath) * WIDE_PER_TALL
    val scaleY: Float get() = 1f + stretch + breath

    private var breath = 0f

    fun onEvent(e: MineEvent, world: SinkingMineWorld) {
        when (e.kind) {
            EventKind.JUMP -> kick(JUMP_STRETCH)
            EventKind.WALL_JUMP -> kick(JUMP_STRETCH * 0.8f)
            EventKind.LAND -> land(e)
            EventKind.DASH -> {
                kick(DASH_SQUASH)
                shake(0.12f)
            }
            EventKind.FLIP -> {
                flip = 1f
                kick(JUMP_STRETCH * 0.6f)
                shake(0.15f)
            }
            EventKind.GEM -> pops += Pop(PopKind.GEM, e.x, e.y, GEM_POP_STEPS)
            EventKind.GHOST -> pops += Pop(PopKind.GHOST, e.x, e.y, GEM_POP_STEPS)
            EventKind.RESCUE -> {
                pops += Pop(PopKind.RESCUE, e.x, e.y, RESCUE_POP_STEPS)
                shake(0.6f)
                flashKind = FlashKind.RESCUE
                flash = 0.45f
                kick(JUMP_STRETCH)
            }
            EventKind.DEATH -> die(world)
        }
    }

    private fun land(e: MineEvent) {
        val hard = (e.power / HARD_IMPACT).coerceIn(0f, 1f)
        kick(-(LAND_SQUASH_MIN + (LAND_SQUASH_MAX - LAND_SQUASH_MIN) * hard))
        dipPlatform = e.platform
        dip = DIP_MAX * (0.3f + 0.7f * hard)
        dipVel = 0f
        if (hard > 0.6f) shake(0.25f * hard)
    }

    private fun die(world: SinkingMineWorld) {
        dying = true
        deathX = world.x
        deathY = world.centerY
        deathVx = -world.facing * DEATH_DRIFT
        deathVy = DEATH_POP
        deathSpin = 0f
        deathSteps = 0
        trail.forEach { it.age = TRAIL }
        shake(0.9f)
        flashKind = FlashKind.DEATH
        flash = 1f
    }

    private fun kick(amount: Float) {
        stretch = amount
        stretchVel = 0f
    }

    private fun shake(amount: Float) {
        trauma = min(1f, trauma + amount)
    }

    /** Advance one step while the rules are frozen (hitstop). The shake keeps going. */
    fun hold() {
        t++
    }

    fun step(world: SinkingMineWorld) {
        t++
        spring()
        trauma = (trauma - TRAUMA_DECAY).coerceAtLeast(0f)
        flash = (flash - FLASH_DECAY).coerceAtLeast(0f)
        if (flip > 0f) flip = (flip - 1f / FLIP_STEPS).coerceAtLeast(0f)
        trail.forEach { it.age++ }
        val pi = pops.iterator()
        while (pi.hasNext()) if (--pi.next().life <= 0) pi.remove()
        if (dying) {
            fall()
            return
        }
        pose(world)
        if (world.dashLeft > 0) {
            val p = trail[trailHead]
            p.x = world.x
            p.y = world.centerY
            p.facing = world.facing
            p.gravity = world.gravity
            p.age = 0
            trailHead = (trailHead + 1) % TRAIL
        }
    }

    private fun spring() {
        stretchVel += (-SPRING_K * stretch - SPRING_DAMP * stretchVel) * DT
        stretch += stretchVel * DT
        dipVel += (-DIP_K * dip - DIP_DAMP * dipVel) * DT
        dip += dipVel * DT
    }

    private fun pose(w: SinkingMineWorld) {
        val speed = abs(w.vx)
        running = w.onGround && w.dashLeft == 0 && speed > RUN_MIN
        if (running) {
            runPhase += speed * DT * STRIDE_PER_UNIT
            bob = abs(sin(runPhase)) * BOB_HEIGHT
        } else {
            runPhase = 0f
            bob *= 0.6f
        }
        val idle = w.onGround && speed < RUN_MIN && w.dashLeft == 0
        val targetBreath = if (idle) sin(t * BREATH_RATE) * BREATH else 0f
        breath += (targetBreath - breath) * 0.2f
        val target = when {
            w.dashLeft > 0 -> w.facing * DASH_LEAN
            w.wallSide != 0 -> 0f
            running -> w.facing * speed / MAX_RUN * RUN_LEAN + sin(runPhase * 2f) * RUN_WOBBLE
            !w.onGround -> (w.vx / MAX_RUN) * AIR_LEAN
            else -> 0f
        }
        // Upside down, leaning forward turns the other way on screen.
        tilt += (target * w.gravity - tilt) * TILT_EASE
    }

    private fun fall() {
        deathSteps++
        deathVy -= SinkingMineWorld.GRAVITY * DEATH_GRAVITY * DT
        deathX += deathVx * DT
        deathY += deathVy * DT
        deathSpin += -deathVx.signNonZero() * DEATH_SPIN
    }

    /** Camera offset in world units for this step. */
    fun shakeX(): Float = shakeAmp() * (sin(t * 2.13f) * 0.6f + sin(t * 3.71f + 1.1f) * 0.4f)
    fun shakeY(): Float = shakeAmp() * (sin(t * 2.77f + 0.4f) * 0.6f + sin(t * 4.33f + 2.3f) * 0.4f)
    private fun shakeAmp() = trauma * trauma * SHAKE_MAX

    private fun Float.signNonZero() = if (this < 0f) -1f else 1f

    companion object {
        const val TRAIL = 6
        const val DEATH_STEPS = 72
        const val FLIP_STEPS = 12
        const val GEM_POP_STEPS = 24
        const val RESCUE_POP_STEPS = 36

        private const val WIDE_PER_TALL = 0.6f
        private const val SPRING_K = 520f
        private const val SPRING_DAMP = 16f
        private const val JUMP_STRETCH = 0.26f
        private const val DASH_SQUASH = -0.22f
        private const val LAND_SQUASH_MIN = 0.08f
        private const val LAND_SQUASH_MAX = 0.34f
        private const val HARD_IMPACT = 1500f

        private const val DIP_MAX = 10f
        private const val DIP_K = 700f
        private const val DIP_DAMP = 22f

        private const val RUN_MIN = 60f
        private const val STRIDE_PER_UNIT = 0.045f
        private const val BOB_HEIGHT = 9f
        private const val BREATH = 0.025f
        private const val BREATH_RATE = 0.07f
        private const val DASH_LEAN = 14f
        private const val RUN_LEAN = 7f
        private const val RUN_WOBBLE = 3f
        private const val AIR_LEAN = 9f
        private const val TILT_EASE = 0.25f

        private const val SHAKE_MAX = 20f
        private const val TRAUMA_DECAY = 0.03f
        private const val FLASH_DECAY = 0.05f

        private const val DEATH_POP = 1100f
        private const val DEATH_DRIFT = 140f
        private const val DEATH_GRAVITY = 0.8f
        private const val DEATH_SPIN = 7f
    }
}

class TrailPoint {
    var x = 0f
    var y = 0f
    var facing = 1
    var gravity = 1

    /** Steps since recorded. At [MineFx.TRAIL] or more the point isn't drawn. */
    var age = MineFx.TRAIL
}

enum class PopKind { GEM, GHOST, RESCUE }

/** A short burst at a world point: a collected gem, a ghost picked up or spent. */
class Pop(val kind: PopKind, val x: Float, val y: Float, val maxLife: Int) {
    var life = maxLife

    /** 0 when it appears, 1 when it's gone. */
    val progress: Float get() = 1f - life / maxLife.toFloat()
}

enum class FlashKind { DEATH, RESCUE }
