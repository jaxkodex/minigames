package pe.net.libre.minigames.sinkingmine.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RunSummaryTest {
    @Test
    fun ordinalsUseTheRightSuffix() {
        val expected = mapOf(
            1 to "1st", 2 to "2nd", 3 to "3rd", 4 to "4th", 10 to "10th", 11 to "11th", 12 to "12th", 13 to "13th",
            14 to "14th", 20 to "20th", 21 to "21st", 22 to "22nd", 23 to "23rd", 24 to "24th", 101 to "101st",
            111 to "111th", 112 to "112th", 113 to "113th", 121 to "121st",
        )
        for ((n, text) in expected) assertEquals(text, ordinal(n))
    }

    @Test
    fun causeNamesTheNotchedWall() {
        assertEquals("Caught by the tide at the 3rd notched wall.", causeLine(412, besideGrip = true, gripOrdinal = 3))
        val eleventh = causeLine(412, besideGrip = true, gripOrdinal = 11)
        assertEquals("Caught by the tide at the 11th notched wall.", eleventh)
    }

    @Test
    fun causeFallsBackToTheHeight() {
        assertEquals("Caught by the tide at 412 m.", causeLine(412, besideGrip = false, gripOrdinal = 0))
        assertEquals("Caught by the tide at 0 m.", causeLine(0, besideGrip = false, gripOrdinal = 2))
        // A grip flag with no number can't name a wall.
        assertEquals("Caught by the tide at 90 m.", causeLine(90, besideGrip = true, gripOrdinal = 0))
    }

    @Test
    fun ghostDeltaIsOnlyAGain() {
        assertEquals(2, ghostsDelta(9, 7))
        assertNull(ghostsDelta(7, 7))
        assertNull(ghostsDelta(5, 7))
        assertNull(ghostsDelta(9, null))
        assertEquals(1, ghostsDelta(1, 0))
    }

    @Test
    fun timeReadsMinutesAndSeconds() {
        assertEquals("2:41", timeText(161))
        assertEquals("0:05", timeText(5))
        assertEquals("10:00", timeText(600))
    }
}
