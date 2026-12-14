package pe.net.libre.minigames.asteroids

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import pe.net.libre.minigames.asteroids.data.Store
import pe.net.libre.minigames.asteroids.logic.AsteroidsInput
import pe.net.libre.minigames.asteroids.logic.AsteroidsWorld
import pe.net.libre.minigames.asteroids.logic.Phase
import pe.net.libre.minigames.core.engine.FixedStepLoop
import kotlin.random.Random

/** What the HUD shows. A new value is published only when one of these changes. */
data class Hud(val score: Int, val wave: Int, val lives: Int)

/** A finished run. [rank] is its place on the board, 0 for a new high score, null if it didn't place. */
data class RunResult(val score: Int, val rank: Int?, val scores: List<Long>)

class AsteroidsViewModel(private val store: Store) : ViewModel() {

    val loop = FixedStepLoop()
    val input = AsteroidsInput()

    /** Mutated in place every step. Compose reads it only while drawing. */
    var world = AsteroidsWorld(seed = Random.nextLong())
        private set

    var hud by mutableStateOf(hudOf(world))
        private set
    var paused by mutableStateOf(false)
        private set
    var result by mutableStateOf<RunResult?>(null)
        private set

    private var releaseFireAfterStep = false

    val running: Boolean get() = !paused && result == null

    fun newGame() {
        world = AsteroidsWorld(seed = Random.nextLong())
        hud = hudOf(world)
        result = null
        paused = false
        releaseControls()
    }

    fun step() {
        world.step(input)
        if (releaseFireAfterStep) {
            input.fire = false
            releaseFireAfterStep = false
        }
        val now = hudOf(world)
        if (now != hud) hud = now
        if (world.phase == Phase.GAME_OVER && result == null) finish()
    }

    private fun finish() {
        val rank = store.record(world.score)
        result = RunResult(world.score, rank, store.scores)
        releaseControls()
    }

    fun pause() {
        if (result == null) {
            paused = true
            releaseControls()
        }
    }

    fun resume() {
        paused = false
    }

    /** Stick state from the left thumb. A null heading means no finger is down. */
    fun aim(heading: Float?, thrust: Boolean) {
        input.aim = heading
        input.thrust = thrust
    }

    fun holdFire(down: Boolean) {
        if (down) {
            input.fire = true
            releaseFireAfterStep = false
        } else {
            // A quick tap can start and end between two steps. Let one step see the shot.
            releaseFireAfterStep = true
        }
    }

    /** Fingers still down when a screen covers the controls never send a release, so drop the held state here. */
    private fun releaseControls() {
        input.aim = null
        input.rotate = 0f
        input.thrust = false
        input.fire = false
        releaseFireAfterStep = false
    }

    private fun hudOf(w: AsteroidsWorld) = Hud(w.score, w.wave, w.lives)
}
