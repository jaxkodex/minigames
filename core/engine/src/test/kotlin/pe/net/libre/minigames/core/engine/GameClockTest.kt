package pe.net.libre.minigames.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameClockTest {
    private var time = 1_000L
    private val clock = GameClock { time }

    @Test
    fun stoppedClockReportsNothing() {
        time += 500
        assertEquals(0L, clock.lap())
        assertFalse(clock.isRunning)
    }

    @Test
    fun lapsMeasureSincePreviousLap() {
        clock.start()
        time += 250
        assertEquals(250L, clock.lap())
        time += 100
        assertEquals(100L, clock.lap())
        assertTrue(clock.isRunning)
    }

    @Test
    fun timeInBackgroundIsNotCounted() {
        clock.start()
        time += 300
        assertEquals(300L, clock.stop())
        time += 60_000 // app in background
        assertEquals(0L, clock.lap())
        clock.start()
        time += 40
        assertEquals(40L, clock.lap())
    }
}
