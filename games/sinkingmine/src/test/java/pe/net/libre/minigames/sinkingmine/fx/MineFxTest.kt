package pe.net.libre.minigames.sinkingmine.fx

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.net.libre.minigames.sinkingmine.logic.EventKind
import pe.net.libre.minigames.sinkingmine.logic.MineEvent
import pe.net.libre.minigames.sinkingmine.logic.MineInput
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld

class MineFxTest {
    private val idle = MineInput()

    /** A world with only the floor, stepped together with its effects. */
    private fun bare() = SinkingMineWorld(1L).also { w ->
        w.platforms.retainAll { it.y == 0f }
    }

    private fun run(
        w: SinkingMineWorld,
        fx: MineFx,
        steps: Int,
        input: MineInput = idle,
        seen: MutableList<EventKind>? = null,
    ) = repeat(steps) {
            w.step(input)
            w.events.forEach { e ->
                seen?.add(e.kind)
                fx.onEvent(e, w)
            }
            fx.step(w)
        }

    @Test
    fun jumpStretchesThenLandingSquashesThenSettles() {
        val w = bare()
        val fx = MineFx()
        run(w, fx, 5)
        val seen = ArrayList<EventKind>()
        run(w, fx, 1, MineInput().apply { jump = true }, seen)
        assertTrue(EventKind.JUMP in seen)
        assertTrue("tall after a jump", fx.scaleY > 1.1f)

        var squashed = false
        repeat(120) {
            run(w, fx, 1, seen = seen)
            if (fx.scaleY < 0.9f) squashed = true
        }
        assertTrue(EventKind.LAND in seen)
        assertTrue("short and wide on landing", squashed)
        assertEquals(1f, fx.scaleY, 0.05f)
    }

    @Test
    fun runningBobsAndAlternatesPoses() {
        val w = bare()
        val fx = MineFx()
        val right = MineInput().apply { this.right = true }
        val frames = HashSet<Boolean>()
        var maxBob = 0f
        // Short enough that the moth doesn't reach the wall and stop.
        repeat(30) {
            run(w, fx, 1, right)
            frames += fx.runFrame
            maxBob = maxOf(maxBob, fx.bob)
        }
        assertTrue(fx.running)
        assertEquals(setOf(true, false), frames)
        assertTrue(maxBob > 5f)
    }

    @Test
    fun dashLeavesThreeCopiesThatFadeOutAfterwards() {
        val w = bare()
        val fx = MineFx()
        run(w, fx, 5)
        run(w, fx, 4, MineInput().apply { dash = true })
        assertTrue(fx.dashTrail.dashing)
        assertEquals(0.5f, fx.dashTrail.copyOpacity(0), 0f)
        assertEquals(0.3f, fx.dashTrail.copyOpacity(1), 0f)
        assertEquals(0.15f, fx.dashTrail.copyOpacity(2), 0f)
        run(w, fx, 30)
        assertFalse(fx.dashTrail.visible)
    }

    @Test
    fun theFlipMotionRunsForTwoHundredSixtyMillisecondsThenStops() {
        val w = bare()
        val fx = MineFx()
        run(w, fx, 5)
        run(w, fx, 1, MineInput().apply { flip = true })
        assertTrue(fx.flipMs in 0f..20f)
        assertTrue("still unfolding", fx.flipMirror < 1f)
        assertTrue("squashed to 0.9", fx.scaleY < 0.99f)
        run(w, fx, MineFx.FLIP_STEPS)
        assertEquals(-1f, fx.flipMs, 0f)
        assertEquals(1f, fx.flipMirror, 0f)
        assertTrue(MineFx.FLIP_STEPS * STEP_MS in 260f..275f)
    }

    @Test
    fun reducedMotionHasNoFlipSpinNoSquashNoSpark() {
        val w = bare()
        val fx = MineFx().also { it.reducedMotion = true }
        run(w, fx, 5)
        run(w, fx, 1, MineInput().apply { flip = true })
        assertEquals(-1f, fx.flipMs, 0f)
        assertEquals(1f, fx.flipMirror, 0f)
    }

    @Test
    fun deathRunsTheSequenceThenFinishes() {
        val w = SinkingMineWorld(1L)
        val fx = MineFx()
        run(w, fx, 2000)
        assertTrue(fx.dying)
        assertTrue(fx.deathDone)
        assertEquals(w.centerY, fx.deathY, 0.01f)
        assertTrue(fx.deathMs >= DeathTimeline.TOTAL_MS)
    }

    @Test
    fun deathStartsWithAShortFlashAndNoShake() {
        val w = SinkingMineWorld(1L)
        val fx = MineFx()
        while (!fx.dying) run(w, fx, 1)
        assertFalse(fx.deathDone)
        assertEquals(DeathTimeline.FLASH_ALPHA, fx.flash, 0f)
        assertEquals(0f, fx.shakeX(), 0f)
        assertEquals(0f, fx.shakeY(), 0f)
        run(w, fx, 6)
        assertEquals("the flash lasts 80 ms", 0f, fx.flash, 0f)
    }

    @Test
    fun onlyASurgeShakesTheScreen() {
        val w = bare()
        val fx = MineFx()
        run(w, fx, 5)
        val moves = listOf(
            MineInput().apply { jump = true },
            MineInput().apply { dash = true },
            MineInput().apply { flip = true },
        )
        for (input in moves) {
            run(w, fx, 1, input)
            run(w, fx, 30)
            assertEquals(0f, fx.shakeX(), 0f)
            assertEquals(0f, fx.shakeY(), 0f)
        }
        fx.onEvent(MineEvent(EventKind.SURGE, w.x, w.lavaY), w)
        assertTrue(fx.shakeX() != 0f || fx.shakeY() != 0f)
        var peak = 0f
        repeat(Shake.STEPS) {
            peak = maxOf(peak, hypot(fx.shakeX(), fx.shakeY()) / UNITS_PER_DP)
            fx.step(w)
        }
        assertTrue("shake peaked at $peak dp", peak in 1f..Shake.LIMIT_DP)
        assertEquals(0f, fx.shakeX(), 0f)
    }

    @Test
    fun aSurgeUnderReducedMotionDoesNotShake() {
        val w = bare()
        val fx = MineFx().also { it.reducedMotion = true }
        fx.onEvent(MineEvent(EventKind.SURGE, w.x, w.lavaY), w)
        assertEquals(0f, fx.shakeX(), 0f)
        assertEquals(0f, fx.shakeY(), 0f)
    }

    @Test
    fun aWallJumpBurstsFromTheWallAndSquashesFor60Ms() {
        val w = bare()
        val fx = MineFx()
        run(w, fx, 5)
        fx.onEvent(MineEvent(EventKind.WALL_JUMP, w.x, w.centerY), w)
        assertTrue(fx.wallSpark.active)
        assertEquals(0.9f, fx.scaleY, 0.01f)
        repeat(MineFx.WALL_PUNCH_STEPS) { fx.step(w) }
        assertEquals("the squash is over in 60 ms", 1f, fx.scaleY, 0.05f)
        repeat(8) { fx.step(w) }
        assertFalse("the burst is over in 140 ms", fx.wallSpark.active)
    }

    @Test
    fun theRunStartsWithMothDroppingIn() {
        val fx = MineFx()
        assertEquals(0f, fx.runMs, 0f)
        assertTrue(fx.runStart.dropDp(0f) > 50f)
        assertEquals(0f, fx.runStart.dropDp(RunStart.DROP_MS), 0f)
        assertEquals(0f, MineFx().also { it.reducedMotion = true }.runStart.dropDp(0f), 0f)
    }
}
