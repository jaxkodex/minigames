package pe.net.libre.minigames.core.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class FixedStepLoopTest {
    private val step = 10L

    @Test
    fun alphaIsTheLeftoverFractionOfAStep() {
        val loop = FixedStepLoop(step)
        loop.advance(1_000) {}
        loop.advance(1_025) {}
        assertEquals(0.5f, loop.alpha, 0.001f)
    }

    @Test
    fun firstFrameRunsNoSteps() {
        val loop = FixedStepLoop(step)
        var n = 0
        loop.advance(1_000) { n++ }
        assertEquals(0, n)
    }

    @Test
    fun runsOneStepPerInterval() {
        val loop = FixedStepLoop(step)
        var n = 0
        loop.advance(0) { n++ }
        loop.advance(25) { n++ }
        assertEquals(2, n)
        loop.advance(30) { n++ } // leftover 5 + 5 = 10
        assertEquals(3, n)
    }

    @Test
    fun longGapIsCapped() {
        val loop = FixedStepLoop(step, maxStepsPerFrame = 5)
        var n = 0
        loop.advance(0) { n++ }
        loop.advance(10_000) { n++ }
        assertEquals(5, n)
    }

    @Test
    fun resetDropsTheGap() {
        val loop = FixedStepLoop(step)
        var n = 0
        loop.advance(0) { n++ }
        loop.reset()
        loop.advance(10_000) { n++ }
        assertEquals(0, n)
    }
}
