package pe.net.libre.minigames.sinkingmine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.net.libre.minigames.core.data.InMemoryGameStorage
import pe.net.libre.minigames.sinkingmine.data.Store
import pe.net.libre.minigames.sinkingmine.logic.EventKind
import pe.net.libre.minigames.sinkingmine.logic.MineEvent

/** The play side of the death-to-summary sequence: what locks, when the result appears, what taps are ignored. */
class SinkingMineViewModelDeathTest {
    private class Spy : MineFeedback {
        val kinds = ArrayList<EventKind>()
        var retries = 0
        var warnings = 0
        override fun event(e: MineEvent) {
            kinds += e.kind
        }
        override fun surgeWarningPulse() {
            warnings++
        }
        override fun retry() {
            retries++
        }
        override fun stop() = Unit
    }

    private fun vm(reduced: Boolean = false): SinkingMineViewModel {
        val vm = SinkingMineViewModel(Store(InMemoryGameStorage()))
        vm.reducedMotion = reduced
        vm.start()
        return vm
    }

    /** Steps an idle Moth until the tide touches it. */
    private fun SinkingMineViewModel.untilDeath() {
        var guard = 0
        while (!dying) {
            step()
            check(guard++ < 5000) { "Moth never died" }
        }
    }

    @Test
    fun deathLocksInputAndHandsOverAt700Ms() {
        val vm = vm()
        val spy = Spy().also { vm.feedback = it }
        vm.untilDeath()
        assertEquals(listOf(EventKind.DEATH), spy.kinds.filter { it == EventKind.DEATH })
        assertNull("no result yet", vm.result)
        assertTrue(vm.running)
        var steps = 0
        while (vm.result == null) {
            vm.step()
            steps++
            assertTrue(steps < 100)
        }
        // The death step is the first of the sequence, so 700 ms is 41 steps after it at 60 steps a second.
        assertEquals(41, steps)
        assertNotNull(vm.result)
        assertEquals(700f, vm.deathMillis.toFloat(), 17f)
    }

    @Test
    fun tapsBeforeTheHandOffDoNothing() {
        val vm = vm()
        val spy = Spy().also { vm.feedback = it }
        vm.untilDeath()
        vm.flip()
        vm.flick(1)
        vm.holdJump(true)
        vm.steer(1)
        vm.pause()
        vm.retry()
        assertFalse(vm.paused)
        assertFalse(vm.input.right)
        assertFalse(vm.input.jump)
        assertEquals("a late tap on Retry can't start a run", 0, spy.retries)
        assertTrue(vm.dying)
        assertFalse(vm.tapsOpen)
    }

    @Test
    fun theHudFadesBetween300And700Ms() {
        val vm = vm()
        assertEquals(1f, vm.hudAlpha(), 0f)
        vm.untilDeath()
        assertEquals(1f, vm.hudAlpha(), 0f)
        repeat(30) { vm.step() }
        assertTrue("at 500 ms the HUD is part way", vm.hudAlpha() in 0.05f..0.95f)
        repeat(20) { vm.step() }
        assertEquals(0f, vm.hudAlpha(), 0f)
    }

    @Test
    fun retryWorksAfterTheHandOffAndPlaysItsTick() {
        val vm = vm()
        val spy = Spy().also { vm.feedback = it }
        vm.untilDeath()
        while (vm.result == null) vm.step()
        assertTrue(vm.tapsOpen)
        vm.retry()
        assertEquals(1, spy.retries)
        assertNull(vm.result)
        assertFalse(vm.dying)
        assertEquals(0, vm.deathMillis)
        assertTrue(vm.running)
        assertEquals(0f, vm.fx.runMs, 0f)
    }

    @Test
    fun theLoopStopsOnceTheSequenceIsOver() {
        val vm = vm()
        vm.untilDeath()
        while (vm.running) vm.step()
        assertNotNull(vm.result)
        assertEquals(1400, vm.deathMillis)
    }

    @Test
    fun reducedMotionHandsOverAtOnceAndTakesTapsAfterTheFade() {
        val vm = vm(reduced = true)
        vm.untilDeath()
        assertNotNull("the summary is there at once", vm.result)
        assertFalse("but a tap at 0 ms is ignored", vm.tapsOpen)
        repeat(13) { vm.step() }
        assertTrue(vm.tapsOpen)
        assertFalse("200 ms and the loop is done", vm.running)
    }
}
