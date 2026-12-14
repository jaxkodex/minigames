package pe.net.libre.minigames.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometryTest {
    @Test
    fun wrapsBothWays() {
        assertEquals(10f, wrap(1010f, 1000f), 0.001f)
        assertEquals(990f, wrap(-10f, 1000f), 0.001f)
        assertEquals(0f, wrap(0f, 1000f), 0.001f)
    }

    @Test
    fun circlesOverlapOnlyWhenCloserThanRadii() {
        assertTrue(circlesOverlap(0f, 0f, 5f, 9f, 0f, 5f))
        assertFalse(circlesOverlap(0f, 0f, 5f, 10f, 0f, 5f))
    }

    @Test
    fun wrappedDeltaTakesTheShortWay() {
        assertEquals(-20f, wrappedDelta(10f, 990f, 1000f), 0.001f)
        assertEquals(20f, wrappedDelta(990f, 10f, 1000f), 0.001f)
    }
}
