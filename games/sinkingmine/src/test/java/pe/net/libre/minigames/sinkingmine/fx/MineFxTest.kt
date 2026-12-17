package pe.net.libre.minigames.sinkingmine.fx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.net.libre.minigames.sinkingmine.logic.EventKind
import pe.net.libre.minigames.sinkingmine.logic.MineInput
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld

class MineFxTest {
    private val idle = MineInput()

    /** A world with only the floor, stepped together with its effects. */
    private fun bare() = SinkingMineWorld(1L).also { w ->
        w.platforms.retainAll { it.y == 0f }
        w.pickups.clear()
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
    fun dashLeavesATrail() {
        val w = bare()
        val fx = MineFx()
        run(w, fx, 5)
        run(w, fx, 4, MineInput().apply { dash = true })
        assertTrue(fx.trail.count { it.age < MineFx.TRAIL } >= 3)
        run(w, fx, 30)
        assertTrue(fx.trail.none { it.age < MineFx.TRAIL })
    }

    @Test
    fun flipSpinsForAFewSteps() {
        val w = bare()
        val fx = MineFx()
        run(w, fx, 5)
        run(w, fx, 1, MineInput().apply { flip = true })
        assertTrue(fx.flip > 0.8f)
        run(w, fx, MineFx.FLIP_STEPS)
        assertEquals(0f, fx.flip, 0f)
    }

    @Test
    fun deathFallsThenFinishes() {
        val w = SinkingMineWorld(1L)
        val fx = MineFx()
        run(w, fx, 2000)
        assertTrue(fx.dying)
        assertTrue(fx.deathDone)
        assertTrue(fx.deathY < w.centerY)
    }

    @Test
    fun deathIsNotDoneRightAway() {
        val w = SinkingMineWorld(1L)
        val fx = MineFx()
        while (!fx.dying) run(w, fx, 1)
        assertFalse(fx.deathDone)
        assertTrue(fx.flash > 0.9f)
    }
}
