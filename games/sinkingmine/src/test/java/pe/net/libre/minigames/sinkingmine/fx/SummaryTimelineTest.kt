package pe.net.libre.minigames.sinkingmine.fx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryTimelineTest {
    @Test
    fun normalMotionKeepsTheOriginalTimings() {
        val t = SummaryTimeline(reduced = false)
        assertEquals(400, t.fadeInMs)
        assertEquals(400, t.countMs)
        assertEquals(400, t.rowsFromMs)
        assertEquals(700, t.readyMs)
        assertEquals(160, t.leaveMs)
    }

    @Test
    fun reducedMotionHasNoCountUpOrStagger() {
        val t = SummaryTimeline(reduced = true)
        assertEquals(0, t.countMs)
        assertEquals(0, t.rowsFromMs)
    }

    @Test
    fun reducedMotionFadesIn200AndOut150() {
        val t = SummaryTimeline(reduced = true)
        assertEquals(200, t.fadeInMs)
        assertEquals(150, t.leaveMs)
    }

    @Test
    fun reducedMotionNeverWaitsLongerForInput() {
        val normal = SummaryTimeline(reduced = false)
        val reduced = SummaryTimeline(reduced = true)
        assertEquals(200, reduced.readyMs)
        assertTrue(reduced.readyMs <= normal.readyMs)
        assertTrue(reduced.leaveMs <= normal.leaveMs)
    }
}
