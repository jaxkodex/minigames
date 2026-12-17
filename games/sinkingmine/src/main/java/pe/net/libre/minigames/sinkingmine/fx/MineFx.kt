package pe.net.libre.minigames.sinkingmine.fx

import pe.net.libre.minigames.sinkingmine.logic.EventKind
import pe.net.libre.minigames.sinkingmine.logic.MineEvent
import pe.net.libre.minigames.sinkingmine.logic.Platform
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld.Companion.DT
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld.Companion.MAX_RUN
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Animation state that sits on top of the rules: squash and stretch, lean, run bob, the flip motion,
 * the dash trail, the wall-jump spark, the surge shake and the death timer. Timings come from
 * `Motion.kt`. It reads the world and its events, and the world never reads it back. Advance it
 * once per simulation step.
 */
class MineFx {
    /** Set from the setting. Takes the shake, flash, zoom, flip spin and squash out, and shortens the rest. */
    var reducedMotion = false
        set(value) {
            field = value
            death = DeathTimeline(value)
            runStart = RunStart(value)
        }

    /** The death-to-summary timings for the current setting. */
    var death = DeathTimeline(false)
        private set

    /** The drop-in of a new run for the current setting. */
    var runStart = RunStart(false)
        private set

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

    /** Steps since the last flip, or -1 when none is playing. */
    private var flipAge = -1

    /** Milliseconds into the flip motion, or a negative number when none is playing. */
    val flipMs: Float get() = if (flipAge < 0) -1f else flipAge * STEP_MS

    /** Vertical scale of Moth during a flip: mirrored, then unfolding with the spring. 1 when not flipping. */
    val flipMirror: Float
        get() {
            val y = if (flipAge < 0) 1f else FlipMotion.mirror(flipMs)
            // Never exactly 0, which would collapse the drawing.
            return if (abs(y) < MIN_MIRROR) (if (y < 0f) -MIN_MIRROR else MIN_MIRROR) else y
        }

    /** 0 to 1 to 0 across the first 120 ms of a flip, for the sideways lean. */
    val flipLean: Float get() = if (flipAge < 0) 0f else FlipMotion.lean(flipMs)

    /** Steps left of the 0.9x squash of a wall jump. */
    private var wallPunch = 0

    private val punch: Float
        get() {
            val wall = if (wallPunch > 0) FlipMotion.SQUASH else 1f
            return wall * (if (flipAge < 0) 1f else FlipMotion.squash(flipMs))
        }

    /** The slab last landed on and how far it is pushed down, in world units. */
    var dipPlatform: Platform? = null
        private set
    var dip = 0f
        private set
    private var dipVel = 0f

    /** Steps since the last surge began, or -1. The shake of a surge is the only one. */
    private var shakeAge = -1

    val dashTrail = DashTrail()
    val wallSpark = WallSpark()

    // Where Moth died, in world units, and how long ago.
    var dying = false
        private set
    var deathX = 0f
        private set
    var deathY = 0f
        private set
    private var deathSteps = 0

    /** Milliseconds since the tide touched Moth. */
    val deathMs: Float get() = deathSteps * STEP_MS

    val deathDone: Boolean get() = dying && deathMs >= death.totalMs

    /** The coral flash at the moment of death, as the share of the screen's color. 0 most of the time. */
    val flash: Float get() = if (dying) death.flash(deathMs) else 0f

    /** 1 at death, 0 after 300 ms: the burst of shards around Moth. */
    val burst: Float
        get() = if (dying && !reducedMotion) 1f - (deathMs / DeathTimeline.FREEZE_MS).coerceIn(0f, 1f) else 0f

    val scaleX: Float get() = (1f - (stretch + breath) * WIDE_PER_TALL) * punch
    val scaleY: Float get() = (1f + stretch + breath) * punch

    private var breath = 0f

    fun onEvent(e: MineEvent, world: SinkingMineWorld) {
        when (e.kind) {
            EventKind.JUMP -> kick(JUMP_STRETCH)
            EventKind.WALL_JUMP -> wallJump(e, world)
            EventKind.LAND -> land(e)
            EventKind.DASH -> {
                kick(DASH_SQUASH)
                dashTrail.begin(world.x)
            }
            EventKind.FLIP -> if (!reducedMotion) flipAge = 0
            EventKind.SURGE -> if (!reducedMotion) shakeAge = 0
            EventKind.DEATH -> die(world)
            // The rules and the HUD read these; they have no motion on Moth.
            EventKind.GHOST_LOST,
            EventKind.FLIP_REGAINED,
            EventKind.DASH_READY,
            EventKind.SURGE_WARNING,
            -> Unit
        }
    }

    /** Four amber lines (or the reduced chevron) at the wall, and a 60 ms squash to 0.9x. */
    private fun wallJump(e: MineEvent, world: SinkingMineWorld) {
        val side = -world.facing
        wallSpark.fire(world.x + side * SinkingMineWorld.HALF_WIDTH, e.y, side)
        if (!reducedMotion) wallPunch = WALL_PUNCH_STEPS
    }

    private fun land(e: MineEvent) {
        val hard = (e.power / HARD_IMPACT).coerceIn(0f, 1f)
        kick(-(LAND_SQUASH_MIN + (LAND_SQUASH_MAX - LAND_SQUASH_MIN) * hard))
        dipPlatform = e.platform
        dip = DIP_MAX * (0.3f + 0.7f * hard)
        dipVel = 0f
    }

    private fun die(world: SinkingMineWorld) {
        dying = true
        deathX = world.x
        deathY = world.centerY
        deathSteps = 0
        shakeAge = -1
        flipAge = -1
        wallPunch = 0
        dashTrail.reset()
        wallSpark.reset()
    }

    private fun kick(amount: Float) {
        stretch = amount
        stretchVel = 0f
    }

    /** Advance one step while the rules are frozen (hitstop). The shake keeps going. */
    fun hold() {
        t++
    }

    fun step(world: SinkingMineWorld) {
        t++
        spring()
        if (shakeAge >= 0 && ++shakeAge >= Shake.STEPS) shakeAge = -1
        if (flipAge >= 0 && ++flipAge * STEP_MS >= FlipMotion.TOTAL_MS) flipAge = -1
        if (wallPunch > 0) wallPunch--
        wallSpark.step(reducedMotion)
        if (dying) {
            deathSteps++
            return
        }
        pose(world)
        // The run's first moments: Moth lands from its drop-in with a small squash.
        if (t == runStart.dropSteps.toLong() && runStart.dropSteps > 0) kick(-LAND_SQUASH_MIN)
        dashTrail.track(world.x, world.centerY, world.facing, world.gravity)
        dashTrail.step(world.dashLeft)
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

    /** Camera offset in world units for this step: the surge shake, 3 dp at most. */
    fun shakeX(): Float = if (shakeAge < 0) 0f else Shake.xDp(shakeAge * STEP_MS) * UNITS_PER_DP
    fun shakeY(): Float = if (shakeAge < 0) 0f else Shake.yDp(shakeAge * STEP_MS) * UNITS_PER_DP

    /** Milliseconds since the run began, for the drop-in. */
    val runMs: Float get() = t * STEP_MS

    companion object {
        /** Steps in the flip motion: 260 ms. */
        const val FLIP_STEPS = 16

        /** The wall-jump squash: 60 ms. */
        const val WALL_PUNCH_STEPS = 4
        private const val MIN_MIRROR = 0.05f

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

    }
}
