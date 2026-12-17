package pe.net.libre.minigames.sinkingmine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import pe.net.libre.minigames.core.engine.FixedStepLoop
import pe.net.libre.minigames.sinkingmine.data.MineSettings
import pe.net.libre.minigames.sinkingmine.data.Store
import pe.net.libre.minigames.sinkingmine.logic.Daily
import pe.net.libre.minigames.sinkingmine.fx.MineCues
import pe.net.libre.minigames.sinkingmine.fx.MineFx
import pe.net.libre.minigames.sinkingmine.logic.EventKind
import pe.net.libre.minigames.sinkingmine.logic.MineEvent
import pe.net.libre.minigames.sinkingmine.logic.Phase
import pe.net.libre.minigames.sinkingmine.logic.MineInput
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import java.time.ZonedDateTime
import kotlin.random.Random

/** Haptics, and later sound. The screen plugs one in while the game is showing. */
interface MineFeedback {
    fun event(e: MineEvent)

    /** The slime is close. [urgency] runs from 0 to 1. */
    fun heartbeat(urgency: Float)

    fun stop()
}

/** What the HUD shows. A new value is published only when one of these changes. */
data class Hud(
    val meters: Int,
    val ghostsLeft: Int,
    val flipCharges: Int,
    /** Upside down. Coming back costs nothing, so the flip button stays usable with no charges. */
    val flipped: Boolean,
    val canFlip: Boolean,
    /** 1 just after a flip, 0 when the next one is allowed. */
    val flipLockout: Float,
    val dashReady: Boolean,
    /** 1 just after a dash, 0 when the next one is allowed. */
    val dashCooldown: Float,
)

/** A finished run. [rank] is its place on the board, 0 for a new high score, null if it didn't place. */
data class RunResult(
    val meters: Int,
    val ghostsOutlasted: Int,
    val flips: Int,
    val seconds: Int,
    val rank: Int?,
    /** Best before this run, or null on a first run. */
    val previousBest: Int?,
    /** Died beside a grip span, and which one counting from the bottom of its side (1 first). */
    val besideGrip: Boolean = false,
    val gripOrdinal: Int = 0,
    /** A daily shaft run. */
    val daily: Boolean = false,
    /** Ghosts outlasted in the best run before this one, or null if unknown. */
    val previousBestGhosts: Int? = null,
)

class SinkingMineViewModel(
    private val store: Store,
    private val clock: () -> ZonedDateTime = { ZonedDateTime.now() },
) : ViewModel() {

    /** The menu, settings, daily shaft and onboarding. */
    val menu = MenuModel(store, clock) { daily -> newGame(autoStart = true, daily = daily) }

    /** What the settings screen saved. The play screen reads haptics and reduced motion from here. */
    val settings: MineSettings get() = menu.settings

    /** The current run is the daily shaft, and the date key it was started under. */
    var daily = false
        private set
    private var dailyKey = 0

    val loop = FixedStepLoop()
    val input = MineInput()

    /** Mutated in place every step. Compose reads it only while drawing. */
    var world = SinkingMineWorld(seed = Random.nextLong())
        private set

    /** Animation on top of [world]. Also mutated in place and read only while drawing. */
    var fx = MineFx()
        private set

    /** Steps left in which the rules stand still, so a hit lands with weight. */
    private var hitstop = 0

    /** Ghost visibility and the flip arrow: drawing state that the rules never read. */
    val cues = MineCues()

    var feedback: MineFeedback? = null
    private var beatIn = 0

    /** 0 is the normal shaft, 1 the violet flipped one. Moves over [FADE_STEPS] steps (about 250 ms). */
    var flipFade = 0f
        private set

    var hud by mutableStateOf(hudOf(world))
        private set
    var started by mutableStateOf(false)
        private set
    var paused by mutableStateOf(false)
        private set
    var result by mutableStateOf<RunResult?>(null)
        private set

    /** True during the first [Store.HINT_RUNS] runs on this device. */
    var showHints by mutableStateOf(false)
        private set

    val best: Long? get() = menu.best

    // Taps can start and end between two steps, so a press stays visible for one step after release.
    private var pulseFlip = false
    private var pulseDash = false
    private var releaseJumpAfterStep = false
    private var viewHeight = SinkingMineWorld.DEFAULT_VIEW_HEIGHT

    val running: Boolean get() = started && !paused && result == null

    fun start() {
        if (!started) beginRun()
        started = true
    }

    private fun beginRun() {
        showHints = Store.showHints(store.noteRunStarted())
    }

    fun setViewHeight(units: Float) {
        viewHeight = units
        world.viewHeight = units
    }

    /** Starts over: a new shaft of the same kind (the daily shaft again if this is one), no summary, no pause. */
    fun restart() = newGame(autoStart = true, daily = daily)

    /** Back to the menu with a fresh shaft waiting. */
    fun toMenu() {
        newGame(autoStart = false)
        menu.toMenu()
    }

    fun newGame(autoStart: Boolean = true, daily: Boolean = false) {
        this.daily = daily
        dailyKey = if (daily) Daily.dateKey(clock().toLocalDate()) else 0
        val seed = if (daily) Daily.seed(clock().toLocalDate()) else Random.nextLong()
        world = SinkingMineWorld(seed = seed).also { it.viewHeight = viewHeight }
        fx = MineFx()
        hitstop = 0
        flipFade = 0f
        hud = hudOf(world)
        result = null
        paused = false
        cues.reset()
        started = autoStart
        if (autoStart) beginRun()
        releaseControls()
    }

    fun step() {
        if (hitstop > 0) {
            hitstop--
            world.hold()
            fx.hold()
            return
        }
        if (fx.dying) {
            // The rules have stopped. Let the fall play out before the result screen.
            world.step(input)
            fx.step(world)
            if (fx.deathDone && result == null) finish()
            return
        }
        input.flip = pulseFlip
        input.dash = pulseDash
        world.step(input)
        for (e in world.events) {
            fx.onEvent(e, world)
            feedback?.event(e)
            when (e.kind) {
                EventKind.DEATH -> {
                    hitstop = DEATH_HITSTOP
                    releaseControls()
                }
                EventKind.FLIP -> cues.flipArrow.onFlip(world.gravity)
                else -> Unit
            }
        }
        fx.step(world)
        stepCues(world)
        heartbeat()
        pulseFlip = false
        pulseDash = false
        if (releaseJumpAfterStep) {
            input.jump = false
            releaseJumpAfterStep = false
        }
        val target = if (world.gravity < 0) 1f else 0f
        flipFade += (target - flipFade).coerceIn(-1f / FADE_STEPS, 1f / FADE_STEPS)
        val now = hudOf(world)
        if (now != hud) hud = now
    }

    private fun stepCues(w: SinkingMineWorld) {
        cues.flipArrow.step()
        cues.ghosts.step(w.ghosts, w.cameraY + w.viewHeight / 2f, w.viewHeight / 2f)
    }

    /** Beats faster as the slime closes in. Silent while it's out of [SinkingMineWorld.DANGER_GAP]. */
    private fun heartbeat() {
        if (world.phase != Phase.PLAYING) return
        val urgency = world.danger
        if (urgency <= 0f) {
            beatIn = 0
            return
        }
        if (--beatIn > 0) return
        feedback?.heartbeat(urgency)
        beatIn = (BEAT_SLOW - (BEAT_SLOW - BEAT_FAST) * urgency).toInt()
    }

    private fun finish() {
        val record = store.finishRun(world.heightMeters, world.ghostsOutlasted)
        if (dailyKey != 0) store.recordDaily(dailyKey, world.heightMeters)
        menu.refresh()
        result = RunResult(
            world.heightMeters, world.ghostsOutlasted, world.flips, (world.steps / 60).toInt(),
            record.rank, record.previousBest,
            besideGrip = world.deathBesideGrip, gripOrdinal = world.deathGripOrdinal,
            daily = dailyKey != 0, previousBestGhosts = record.previousBestGhosts,
        )
        releaseControls()
    }

    fun pause() {
        if (started && result == null) {
            paused = true
            feedback?.stop()
            releaseControls()
        }
    }

    fun resume() {
        paused = false
    }

    /** Left thumb: -1, 0 or 1 for the stick's horizontal push. */
    fun steer(dir: Int) {
        input.left = dir < 0
        input.right = dir > 0
    }

    fun holdJump(down: Boolean) {
        if (down) {
            input.jump = true
            releaseJumpAfterStep = false
        } else {
            releaseJumpAfterStep = true
        }
    }

    fun flick(dir: Int) {
        input.dashDir = dir
        pulseDash = true
    }

    fun flip() {
        pulseFlip = true
    }

    /** Fingers still down when a screen covers the controls never send a release, so drop the held state here. */
    private fun releaseControls() {
        input.left = false
        input.right = false
        input.jump = false
        input.dash = false
        input.flip = false
        pulseFlip = false
        pulseDash = false
        releaseJumpAfterStep = false
    }

    private fun hudOf(w: SinkingMineWorld) = Hud(
        meters = w.heightMeters,
        ghostsLeft = w.ghostsLeft,
        flipCharges = w.flipCharges,
        flipped = w.gravity < 0,
        canFlip = w.canFlip,
        flipLockout = w.flipLockout,
        dashReady = w.dashReady,
        dashCooldown = w.dashCooldownFraction,
    )

    companion object {
        const val FADE_STEPS = 15
        private const val DEATH_HITSTOP = 6

        private const val BEAT_SLOW = 54
        private const val BEAT_FAST = 26
    }
}
