package pe.net.libre.minigames.sinkingmine.fx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The music targets, the fade times and the volume curve. */
class MusicMixTest {
    private fun MusicMixer.run(ms: Int, stepMs: Int = 10) {
        var left = ms
        while (left > 0) {
            step(minOf(stepMs, left).toFloat())
            left -= stepMs
        }
    }

    private fun settled(moment: MusicMoment, music: Int = 100): MusicMixer {
        val mixer = MusicMixer(moment, music)
        mixer.run(1000)
        return mixer
    }

    @Test
    fun momentFollowsTheGameState() {
        // started, paused, dying, hasResult
        assertEquals(MusicMoment.MENU, musicMomentFor(false, false, false, false))
        assertEquals(MusicMoment.MENU, musicMomentFor(false, true, true, true))
        assertEquals(MusicMoment.RUN, musicMomentFor(true, false, false, false))
        assertEquals(MusicMoment.PAUSED, musicMomentFor(true, true, false, false))
        assertEquals(MusicMoment.DYING, musicMomentFor(true, false, true, false))
        assertEquals(MusicMoment.DYING, musicMomentFor(true, true, true, false))
        assertEquals(MusicMoment.SUMMARY, musicMomentFor(true, false, true, true))
        assertEquals(MusicMoment.SUMMARY, musicMomentFor(true, true, true, true))
        assertEquals(MusicMoment.SUMMARY, musicMomentFor(true, false, false, true))
    }

    @Test
    fun targetsPerMoment() {
        assertEquals(MusicTarget(MusicTrack.MENU, 1f), musicTarget(MusicMoment.MENU))
        assertEquals(MusicTarget(MusicTrack.MENU, 1f), musicTarget(MusicMoment.SUMMARY))
        assertEquals(MusicTarget(MusicTrack.RUN, 1f), musicTarget(MusicMoment.RUN))
        assertEquals(MusicTarget(MusicTrack.RUN, 0.35f), musicTarget(MusicMoment.PAUSED))
        assertEquals(MusicTarget(MusicTrack.RUN, 0f), musicTarget(MusicMoment.DYING))
    }

    @Test
    fun fadeInIsNotInstantAndEndsWithinTheFadeTime() {
        val mixer = MusicMixer(MusicMoment.MENU)
        mixer.run(50)
        assertTrue(mixer.level(MusicTrack.MENU) in 0.01f..0.5f)
        mixer.run(560)
        assertEquals(1f, mixer.level(MusicTrack.MENU), 0f)
    }

    @Test
    fun fadeOutEndsWithinTheFadeTime() {
        val mixer = settled(MusicMoment.MENU)
        mixer.setMoment(MusicMoment.RUN)
        mixer.run(200)
        assertTrue(mixer.level(MusicTrack.MENU) in 0.01f..0.9f)
        mixer.run(200)
        assertEquals(0f, mixer.level(MusicTrack.MENU), 0f)
    }

    @Test
    fun menuToRunCrossfades() {
        val mixer = settled(MusicMoment.MENU)
        mixer.setMoment(MusicMoment.RUN)
        mixer.run(150)
        assertTrue(mixer.gain(MusicTrack.MENU) > 0f)
        assertTrue(mixer.gain(MusicTrack.RUN) > 0f)
        mixer.run(500)
        assertEquals(0f, mixer.gain(MusicTrack.MENU), 0f)
        assertEquals(1f, mixer.gain(MusicTrack.RUN), 0f)
        assertFalse(mixer.shouldPlay(MusicTrack.MENU))
        assertTrue(mixer.shouldPlay(MusicTrack.RUN))
    }

    @Test
    fun pauseDucksWithinTheDuckTimeAndKeepsPlaying() {
        val mixer = settled(MusicMoment.RUN)
        mixer.setMoment(MusicMoment.PAUSED)
        mixer.run(50)
        assertTrue(mixer.level(MusicTrack.RUN) > 0.35f)
        mixer.run(100)
        assertEquals(0.35f, mixer.level(MusicTrack.RUN), 1e-5f)
        assertTrue(mixer.shouldPlay(MusicTrack.RUN))
        mixer.setMoment(MusicMoment.RUN)
        mixer.run(700)
        assertEquals(1f, mixer.level(MusicTrack.RUN), 0f)
    }

    @Test
    fun deathFadesTheRunTrackOutWithinTheDeathFade() {
        val mixer = settled(MusicMoment.RUN)
        mixer.setMoment(MusicMoment.DYING)
        mixer.run(350)
        assertTrue(mixer.level(MusicTrack.RUN) in 0.3f..0.7f)
        assertTrue(mixer.shouldPlay(MusicTrack.RUN))
        mixer.run(360)
        assertEquals(0f, mixer.level(MusicTrack.RUN), 0f)
        assertFalse(mixer.shouldPlay(MusicTrack.RUN))
        assertFalse(mixer.shouldPlay(MusicTrack.MENU))
        mixer.setMoment(MusicMoment.SUMMARY)
        assertTrue(mixer.shouldPlay(MusicTrack.MENU))
    }

    @Test
    fun volumeZeroIsSilentAndPausesBothTracks() {
        val mixer = settled(MusicMoment.RUN, music = 0)
        assertEquals(0f, mixer.gain(MusicTrack.RUN), 0f)
        assertEquals(0f, mixer.gain(MusicTrack.MENU), 0f)
        assertFalse(mixer.shouldPlay(MusicTrack.RUN))
        assertFalse(mixer.shouldPlay(MusicTrack.MENU))
        mixer.setVolume(60)
        assertTrue(mixer.shouldPlay(MusicTrack.RUN))
    }

    @Test
    fun volumeCurveIsMonotonicAndAboutHalfAtFifty() {
        var last = -1f
        for (v in 0..100) {
            val g = musicUserGain(v)
            assertTrue(g > last)
            last = g
        }
        assertEquals(0f, musicUserGain(0), 0f)
        assertEquals(1f, musicUserGain(100), 0f)
        assertEquals(0.25f, musicUserGain(50), 1e-6f)
        assertEquals(musicUserGain(100), musicUserGain(500), 0f)
        assertEquals(0f, musicUserGain(-5), 0f)
    }

    @Test
    fun gainMultipliesTheLevelByTheUserVolume() {
        val mixer = settled(MusicMoment.MENU, music = 50)
        assertEquals(0.25f, mixer.gain(MusicTrack.MENU), 1e-6f)
        mixer.setVolume(100)
        assertEquals(1f, mixer.gain(MusicTrack.MENU), 1e-6f)
    }
}
