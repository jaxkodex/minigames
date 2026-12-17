package pe.net.libre.minigames.sinkingmine.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FlickDetectorTest {
    // 3 px per dp, so 600 dp/s is 1800 px/s and the minimum travel is 16 dp = 48 px.
    private val speed = 1800f
    private val detector = FlickDetector(minSpeed = speed, minTravel = 48f)

    /** Feeds a straight path sampled every [every] ms. Returns the first non-zero verdict. */
    private fun swipe(
        dx: Float,
        dy: Float = 0f,
        millis: Long,
        every: Long = 8,
        start: Long = 0,
    ): Int {
        var result = 0
        detector.add(start, 0f, 0f)
        var t = every
        while (t <= millis) {
            val f = t / millis.toFloat()
            val r = detector.add(start + t, dx * f, dy * f)
            if (result == 0) result = r
            t += every
        }
        return result
    }

    @Test
    fun fastSidewaysSwipeIsAFlick() {
        assertEquals(1, swipe(dx = 90f, millis = 40))
        detector.reset()
        assertEquals(-1, swipe(dx = -90f, millis = 40))
    }

    @Test
    fun slowDragIsNotAFlickHoweverFar() {
        // 600 px over a second is 600 px/s, a third of the minimum.
        assertEquals(0, swipe(dx = 600f, millis = 1000))
    }

    @Test
    fun justUnderTheSpeedIsNotAFlickAndJustOverIs() {
        // 1700 px/s over 60 ms is 102 px; 1900 px/s is 114 px.
        assertEquals(0, swipe(dx = 102f, millis = 60))
        detector.reset()
        assertEquals(1, swipe(dx = 114f, millis = 60))
    }

    @Test
    fun verticalSwipeIsNotAFlick() {
        assertEquals(0, swipe(dx = 10f, dy = 200f, millis = 60))
    }

    @Test
    fun diagonalMustBeMostlyHorizontal() {
        // Same sideways speed, but as much up as across.
        assertEquals(0, swipe(dx = 120f, dy = 120f, millis = 60))
        detector.reset()
        assertEquals(1, swipe(dx = 120f, dy = 40f, millis = 60))
    }

    @Test
    fun aFlickAfterALongRestStillCounts() {
        detector.add(0, 0f, 0f)
        for (t in 8L..2000L step 8) detector.add(t, 1f, 0f)
        var result = 0
        for (i in 1..6) {
            val r = detector.add(2000L + i * 8, 1f + i * 20f, 0f)
            if (result == 0) result = r
        }
        assertEquals(1, result)
    }

    @Test
    fun aSlowDragThenFlickUsesOnlyTheRecentPath() {
        // 500 ms of slow crawl to the right, then a quick burst. Speed over the whole path is low.
        detector.add(0, 0f, 0f)
        for (t in 10L..500L step 10) detector.add(t, t * 0.05f, 0f)
        var result = 0
        for (i in 1..6) {
            val r = detector.add(500L + i * 10, 25f + i * 25f, 0f)
            if (result == 0) result = r
        }
        assertEquals(1, result)
    }

    @Test
    fun aJitteryTapNeverDashes() {
        // 4 px in 2 events 8 ms apart is 500 px/s, and 3 px / 4 ms would look fast, but it never travels 48 px.
        detector.add(0, 0f, 0f)
        assertEquals(0, detector.add(4, 3f, 0f))
        assertEquals(0, detector.add(12, 6f, 1f))
        assertEquals(0, detector.add(20, 2f, 0f))
    }

    @Test
    fun twoEventsTooCloseTogetherGiveNoSpeed() {
        detector.add(0, 0f, 0f)
        assertEquals(0, detector.add(10, 200f, 0f))
    }

    @Test
    fun resetForgetsThePath() {
        swipe(dx = 30f, millis = 40)
        detector.reset()
        detector.add(100, 0f, 0f)
        assertEquals(0, detector.add(140, 20f, 0f))
    }
}
