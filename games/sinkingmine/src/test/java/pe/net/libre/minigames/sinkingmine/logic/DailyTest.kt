package pe.net.libre.minigames.sinkingmine.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DailyTest {
    private val utc = ZoneId.of("UTC")

    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int = 0, s: Int = 0, zone: ZoneId = utc) =
        ZonedDateTime.of(y, mo, d, h, mi, s, 0, zone)

    @Test
    fun seedIsTheDateAsYyyyMmDd() {
        assertEquals(20261216L, Daily.seed(LocalDate.of(2026, 12, 16)))
        assertEquals(20260105L, Daily.seed(LocalDate.of(2026, 1, 5)))
        assertEquals(20260105, Daily.dateKey(LocalDate.of(2026, 1, 5)))
    }

    @Test
    fun seedLabelIsMonthAndDayWithLeadingZeros() {
        assertEquals("1216", Daily.seedLabel(LocalDate.of(2026, 12, 16)))
        assertEquals("0105", Daily.seedLabel(LocalDate.of(2026, 1, 5)))
    }

    @Test
    fun hoursLeftRoundUpToMidnight() {
        assertEquals(24, Daily.hoursLeft(at(2026, 12, 16, 0, 0, 0)))
        assertEquals(24, Daily.hoursLeft(at(2026, 12, 16, 0, 0, 1)))
        assertEquals(6, Daily.hoursLeft(at(2026, 12, 16, 18, 0, 0)))
        assertEquals(6, Daily.hoursLeft(at(2026, 12, 16, 18, 0, 1)))
        assertEquals(1, Daily.hoursLeft(at(2026, 12, 16, 23, 0, 0)))
        assertEquals(1, Daily.hoursLeft(at(2026, 12, 16, 23, 59, 59)))
    }

    @Test
    fun hoursLeftFollowsTheLocalZoneAndItsClockChanges() {
        // Europe/Bucharest springs forward on 29 Mar 2026 at 03:00, so that day has 23 hours.
        val zone = ZoneId.of("Europe/Bucharest")
        assertEquals(23, Daily.hoursLeft(at(2026, 3, 29, 0, 0, 0, zone)))
        assertEquals(24, Daily.hoursLeft(at(2026, 3, 30, 0, 0, 0, zone)))
        // The same instant is on a different day in another zone.
        val newYork = ZoneId.of("America/New_York")
        val instant = at(2026, 12, 17, 3, 0, 0)
        assertEquals(20261217, Daily.status(instant, 0).dateKey)
        assertEquals(20261216, Daily.status(instant.withZoneSameInstant(newYork), 0).dateKey)
    }

    @Test
    fun freshStatusReadsSeedAndHoursLeft() {
        val s = Daily.status(at(2026, 12, 16, 18, 20), lastDoneKey = 0)
        assertFalse(s.done)
        assertEquals(20261216L, s.seed)
        assertEquals("Daily shaft", s.title)
        assertEquals("seed 1216 \u00B7 6h left", s.detail)
    }

    @Test
    fun doneTodayReadsNextIn() {
        val s = Daily.status(at(2026, 12, 16, 18, 20), lastDoneKey = 20261216)
        assertTrue(s.done)
        assertEquals("Daily shaft done", s.title)
        assertEquals("next in 6h", s.detail)
    }

    @Test
    fun yesterdaysRunDoesNotCountToday() {
        val s = Daily.status(at(2026, 12, 17, 0, 5), lastDoneKey = 20261216)
        assertFalse(s.done)
        assertEquals(24, s.hoursLeft)
    }
}
