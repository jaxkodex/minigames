package pe.net.libre.minigames.sinkingmine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import pe.net.libre.minigames.core.engine.FixedStepLoop
import pe.net.libre.minigames.sinkingmine.data.MineSettings
import pe.net.libre.minigames.sinkingmine.data.Store
import pe.net.libre.minigames.sinkingmine.fx.HapticPatterns
import pe.net.libre.minigames.sinkingmine.logic.Daily
import pe.net.libre.minigames.sinkingmine.fx.MineCues
import pe.net.libre.minigames.sinkingmine.fx.MineFx
import pe.net.libre.minigames.sinkingmine.logic.EventKind
import pe.net.libre.minigames.sinkingmine.logic.MineEvent
import pe.net.libre.minigames.sinkingmine.logic.MineInput
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import pe.net.libre.minigames.sinkingmine.logic.SurgeStage
import java.time.ZonedDateTime
import kotlin.random.Random

/** Haptics, and later sound. The screen plugs one in while the game is showing. */
interface MineFeedback {
    fun event(e: MineEvent)

    /** One pulse of the surge warning, on the schedule of [HapticPatterns.surgeWarningPulse]. */
    fun surgeWarningPulse()

    /** The single tick of a Retry tap. */
    fun retry()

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

    /** Ghost visibility and the flip arrow: drawing state that the rules never read. */
    val cues = MineCues()

    var feedback: MineFeedback? = null

    /**
     * The reduced-motion setting. Set from `PlayScreen`. It takes the shake, flash, zoom, flip spin and squash out
     * of what the play screen does, and cuts the death sequence to a 200 ms fade.
     */
    var reducedMotion = false
        set(value) {
            field = value
            fx.reducedMotion = value
        }

    /** 0 is the normal shaft, 1 the violet flipped one. Moves over [FADE_STEPS] steps (260 ms), at once if reduced. */
    var flipFade = 0f
        private set

    var hud by mutableStateOf(hudOf(world))
        private set
    var started by mutableStateOf(false)
        private set
    var paused by mutableStateOf(false)
        private set

    /**
     * The run's result. It is null while the run lasts and for the first 700 ms of the death sequence (at once
     * with reduced motion). When it appears the summary takes over: it is shown over the play screen, which keeps
     * drawing the frozen shaft and the dark overlay until [deathMillis] reaches the end of the sequence.
     */
    var result by mutableStateOf<RunResult?>(null)
        private set

    /** True from the moment the tide touches Moth. Input is locked from then on. */
    var dying by mutableStateOf(false)
        private set

    /**
     * Milliseconds since the tide touched Moth, 0 while Moth lives, and held at the end of the sequence (1400 ms,
     * 200 ms with reduced motion). The summary's count-up (700 to 1100), row slide and best chip (1100 to 1400) key
     * off this, so they line up with the dark overlay that the play screen draws.
     */
    var deathMillis by mutableIntStateOf(0)
        private set

    /** True once the summary takes taps: after the hand-off, so a late flick can't skip anything. */
    val tapsOpen: Boolean get() = result != null && deathMillis >= fx.death.tapsMs

    /** 1 while the run lasts, down to 0 over 300 to 700 ms of the death. Read it where it draws, not in composition. */
    fun hudAlpha(): Float = if (dying) fx.death.hudAlpha(deathMillis.toFloat()) else 1f

    /** True during the first [Store.HINT_RUNS] runs on this device. */
    var showHints by mutableStateOf(false)
        private set

    val best: Long? get() = menu.best

    // Taps can start and end between two steps, so a press stays visible for one step after release.
    private var pulseFlip = false
    private var pulseDash = false
    private var releaseJumpAfterStep = false
    private var viewHeight = SinkingMineWorld.DEFAULT_VIEW_HEIGHT

    val running: Boolean get() = started && !paused && (result == null || deathMillis < fx.death.totalMs)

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
        fx = MineFx().also { it.reducedMotion = reducedMotion }
        dying = false
        deathMillis = 0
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
        if (fx.dying) {
            // The rules have stopped. The tide and the camera play out the death while the result waits for its moment.
            world.step(input)
            fx.step(world)
            advanceDeath()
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
                    dying = true
                    releaseControls()
                }
                EventKind.FLIP -> cues.flipArrow.onFlip(world.gravity, reducedMotion)
                else -> Unit
            }
        }
        fx.step(world)
        if (fx.dying) {
            advanceDeath()
            return
        }
        stepCues(world)
        surgeWarning()
        pulseFlip = false
        pulseDash = false
        if (releaseJumpAfterStep) {
            input.jump = false
            releaseJumpAfterStep = false
        }
        val target = if (world.gravity < 0) 1f else 0f
        val move = if (reducedMotion) 1f else 1f / FADE_STEPS
        flipFade += (target - flipFade).coerceIn(-move, move)
        val now = hudOf(world)
        if (now != hud) hud = now
    }

    /** Moves the death clock and hands over to the summary when its time comes. */
    private fun advanceDeath() {
        val ms = fx.deathMs
        deathMillis = minOf(ms.toInt(), fx.death.totalMs)
        if (result == null && ms >= fx.death.handoffMs) finish()
    }

    private fun stepCues(w: SinkingMineWorld) {
        cues.flipArrow.step()
        cues.ghosts.step(w.ghosts, w.cameraY + w.viewHeight / 2f, w.viewHeight / 2f)
    }

    /** A soft pulse every 500 ms through the warning, every 250 ms in its last 500 ms. */
    private fun surgeWarning() {
        if (world.surgeStage == SurgeStage.WARNING && HapticPatterns.surgeWarningPulse(world.stepsToSurge)) {
            feedback?.surgeWarningPulse()
        }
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
        // The death sequence can't be paused: input is locked and the summary is on its way.
        if (started && result == null && !dying) {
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
        if (dying) return
        input.left = dir < 0
        input.right = dir > 0
    }

    /** The Retry button. Ignored until the summary takes taps. */
    fun retry() {
        if (!tapsOpen) return
        feedback?.retry()
        newGame()
    }

    fun holdJump(down: Boolean) {
        if (dying) return
        if (down) {
            input.jump = true
            releaseJumpAfterStep = false
        } else {
            releaseJumpAfterStep = true
        }
    }

    fun flick(dir: Int) {
        if (dying) return
        input.dashDir = dir
        pulseDash = true
    }

    fun flip() {
        if (dying) return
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
        /** The violet tint and edge bars ease in over the 260 ms of the flip. */
        const val FADE_STEPS = MineFx.FLIP_STEPS
    }
}
