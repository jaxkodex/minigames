package pe.net.libre.minigames.sinkingmine.fx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.net.libre.minigames.sinkingmine.logic.EventKind
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import kotlin.math.hypot

/** The motion and feedback table of DESIGN.md, one row at a time. */
class MotionTest {
    private val normal = DeathTimeline(reduced = false)
    private val reduced = DeathTimeline(reduced = true)

    @Test
    fun theSpringCurveOvershootsThenSettles() {
        assertEquals(0f, Ease.spring(0f), 0f)
        assertEquals(1f, Ease.spring(1f), 0f)
        val peak = (1..99).maxOf { Ease.spring(it / 100f) }
        assertTrue("peak $peak", peak > 1.02f && peak < 1.3f)
        // It is quick: most of the way there by the middle.
        assertTrue(Ease.spring(0.5f) > 0.9f)
    }

    @Test
    fun easeOutBackOvershootsBy10Percent() {
        assertEquals(0f, Ease.outBack(0f), 0.001f)
        assertEquals(1f, Ease.outBack(1f), 0.001f)
        val peak = (1..99).maxOf { Ease.outBack(it / 100f) }
        assertEquals(1.1f, peak, 0.01f)
    }

    // Death -------------------------------------------------------------------------------------

    @Test
    fun deathPhasesFollowTheGameOverSpec() {
        // 0: coral flash at 20% for 80 ms.
        assertEquals(0.2f, normal.flash(0f), 0f)
        assertEquals(0.2f, normal.flash(79f), 0f)
        assertEquals(0f, normal.flash(81f), 0f)
        // 0 to 300: the tide rises 40 dp and the camera zooms to 1.05x.
        assertEquals(0f, normal.tideRiseDp(0f), 0f)
        assertEquals(40f, normal.tideRiseDp(300f), 0.01f)
        assertEquals(40f, normal.tideRiseDp(1400f), 0.01f)
        assertEquals(1f, normal.zoom(0f), 0f)
        assertEquals(1.05f, normal.zoom(300f), 0.001f)
        assertEquals(0f, normal.tipDegrees(300f), 0f)
        // 300 to 700: Moth tips 70 degrees and sinks while the HUD fades out.
        assertEquals(70f, normal.tipDegrees(700f), 0.01f)
        assertTrue(normal.tipDegrees(500f) in 1f..69f)
        assertTrue(normal.sinkDp(700f) > normal.sinkDp(500f) && normal.sinkDp(500f) > 0f)
        assertEquals(1f, normal.hudAlpha(300f), 0f)
        assertEquals(0f, normal.hudAlpha(700f), 0f)
        // 700 to 1100: the dark overlay to 85%.
        assertEquals(700, normal.handoffMs)
        assertEquals(0f, normal.overlay(700f), 0f)
        assertEquals(0.85f, normal.overlay(1100f), 0f)
        assertEquals(0.85f, normal.overlay(1400f), 0f)
        assertEquals(1400, normal.totalMs)
    }

    @Test
    fun theWorldNeverLooksFlashingFasterThanThreePerSecond() {
        var rising = 0
        var last = 0f
        for (ms in 0..1400) {
            val f = normal.flash(ms.toFloat())
            if (f > 0f && last == 0f) rising++
            last = f
        }
        assertEquals("one flash in the whole sequence", 1, rising)
    }

    @Test
    fun reducedMotionDeathIsAFadeAndNothingElse() {
        for (ms in 0..400 step 10) {
            val t = ms.toFloat()
            assertEquals(0f, reduced.flash(t), 0f)
            assertEquals(1f, reduced.zoom(t), 0f)
            assertEquals(0f, reduced.tipDegrees(t), 0f)
            assertEquals(0f, reduced.sinkDp(t), 0f)
            assertEquals(0f, reduced.tideRiseDp(t), 0f)
        }
        assertEquals(0, reduced.handoffMs)
        assertEquals(200, reduced.tapsMs)
        assertEquals(200, reduced.totalMs)
        assertEquals(0f, reduced.overlay(0f), 0f)
        assertEquals(0.425f, reduced.overlay(100f), 0.001f)
        assertEquals(0.85f, reduced.overlay(200f), 0f)
    }

    // Shake -------------------------------------------------------------------------------------

    @Test
    fun theShakeIsUnderFourDpEverywhereAndEndsAt200Ms() {
        var worst = 0f
        var ms = 0f
        while (ms < 400f) {
            worst = maxOf(worst, hypot(Shake.xDp(ms), Shake.yDp(ms)))
            ms += 0.5f
        }
        assertTrue("worst shake $worst dp", worst <= Shake.AMPLITUDE_DP + 0.001f && worst < 4f)
        assertEquals(0f, Shake.amplitudeDp(200f), 0f)
        assertEquals(0f, Shake.amplitudeDp(250f), 0f)
        assertEquals(3f, Shake.amplitudeDp(0f), 0f)
        assertEquals(200f, Shake.STEPS * STEP_MS, 20f)
    }

    // Surge -------------------------------------------------------------------------------------

    @Test
    fun theDrawnTideJumpsWithEaseOutBackAndMeetsTheRulesAtTheEnd() {
        assertEquals(0f, SurgeMotion.edgeOffset(0f, eased = true), 0f)
        assertEquals(0f, SurgeMotion.edgeOffset(1f, eased = true), 0.001f)
        val peak = (1..99).maxOf { SurgeMotion.edgeOffset(it / 100f, eased = true) }
        // Ease-out-back is ahead of a straight line by up to 6 dp mid-jump, and ends 1 dp past it before settling.
        assertTrue("the edge runs ahead of the rules by $peak units", peak in 5f..13f)
        assertEquals(0f, SurgeMotion.edgeOffset(0.5f, eased = false), 0f)
        // The jump the rules make is 10 dp: 20 units.
        assertEquals(10f, SinkingMineWorld.SURGE_JUMP / UNITS_PER_DP, 0f)
    }

    @Test
    fun chevronsFlashThenFadeOrStayFor400MsWithReducedMotion() {
        assertEquals(1f, SurgeMotion.chevrons(true, 0f, false), 0f)
        assertEquals(0.5f, SurgeMotion.chevrons(false, 0.2f, false), 0.001f)
        assertEquals(0f, SurgeMotion.chevrons(false, 0.4f, false), 0f)
        assertEquals(1f, SurgeMotion.chevrons(false, 0.2f, true), 0f)
        // The jump takes about 183 ms, and 400 ms from its start is 217 ms into the burst.
        assertEquals(1f, SurgeMotion.chevrons(false, 0.21f, true), 0f)
        assertEquals(0f, SurgeMotion.chevrons(false, 0.23f, true), 0f)
    }

    // Dash trail and wall spark -----------------------------------------------------------------

    @Test
    fun dashTrailHasThreeCopiesAtTheDesignOpacities() {
        val trail = DashTrail()
        assertFalse(trail.visible)
        trail.begin(100f)
        trail.track(300f, 0f, 1, 1)
        assertEquals(listOf(0.5f, 0.3f, 0.15f), (0 until DashTrail.COPIES).map { trail.copyOpacity(it) })
        assertEquals(14f, DashTrail.SPACING_DP, 0f)
    }

    @Test
    fun dashTrailFadesOver180MsAfterTheDashEnds() {
        val trail = DashTrail()
        trail.begin(0f)
        trail.step(dashLeft = 0)
        assertFalse(trail.dashing)
        var steps = 0
        while (trail.visible) {
            trail.step(0)
            steps++
            assertTrue(steps < 30)
        }
        assertEquals(180f, steps * STEP_MS, 20f)
    }

    @Test
    fun reducedMotionDashIsOneStreakFor120Ms() {
        val trail = DashTrail()
        trail.begin(0f)
        trail.step(0)
        assertTrue(trail.streakOpacity() > 0.5f)
        repeat(8) { trail.step(0) }
        assertEquals(0f, trail.streakOpacity(), 0.05f)
    }

    @Test
    fun wallSparkTravels10DpIn140MsEasingOut() {
        val spark = WallSpark()
        spark.fire(0f, 0f, 1)
        assertEquals(4, WallSpark.LINES)
        assertEquals(4, WallSpark.ANGLES.size)
        var steps = 0
        var half = 0f
        while (spark.active) {
            spark.step(reduced = false)
            steps++
            if (steps == 4) half = spark.distanceDp
        }
        assertEquals(140f, steps * STEP_MS, 20f)
        assertTrue("ease-out covers most of the way early: $half dp", half > 6f)
    }

    @Test
    fun reducedMotionWallSparkIsAChevronFor100Ms() {
        val spark = WallSpark()
        spark.fire(0f, 0f, -1)
        var steps = 0
        while (spark.active) {
            spark.step(reduced = true)
            steps++
        }
        assertEquals(100f, steps * STEP_MS, 20f)
    }

    // Flip and run start ------------------------------------------------------------------------

    @Test
    fun flipMirrorsInTheFirst120MsThenSettlesBy260() {
        assertEquals(-1f, FlipMotion.mirror(0f), 0.001f)
        assertEquals(1f, FlipMotion.mirror(120f), 0.001f)
        assertEquals(0.9f, FlipMotion.squash(120f), 0.001f)
        assertEquals(1f, FlipMotion.squash(260f), 0.001f)
        assertEquals(1f, FlipMotion.squash(0f), 0f)
        // Squash never goes below 0.9 and the spring only passes it a little on the way back.
        assertTrue((0..260 step 5).all { FlipMotion.squash(it.toFloat()) in 0.89f..1.05f })
    }

    @Test
    fun aNewRunDropsMothInOver240Ms() {
        val start = RunStart(reduced = false)
        assertTrue(start.dropDp(0f) > 0f)
        assertEquals(0f, start.dropDp(240f), 0f)
        assertTrue((0..240 step 10).all { start.dropDp(it.toFloat()) >= 0f })
        assertEquals(14, start.dropSteps)
        val calm = RunStart(reduced = true)
        assertEquals(0f, calm.dropDp(0f), 0f)
        assertEquals(0.5f, calm.opacity(75f), 0.001f)
        assertEquals(1f, calm.opacity(150f), 0f)
    }

    // Haptics -----------------------------------------------------------------------------------

    @Test
    fun hapticLengthsAreTheOnesInTheTable() {
        assertEquals(listOf(20L), HapticPatterns.DASH.timings.toList())
        assertEquals(listOf(10L), HapticPatterns.WALL_JUMP.timings.toList())
        // Double tick: 15 ms, a 40 ms gap, 15 ms.
        assertEquals(listOf(15L, 40L, 15L), HapticPatterns.FLIP.timings.toList())
        assertEquals(0, HapticPatterns.FLIP.amplitudes[1])
        assertTrue(HapticPatterns.FLIP.amplitudes[0] > 0 && HapticPatterns.FLIP.amplitudes[2] > 0)
        assertEquals(listOf(30L), HapticPatterns.SURGE_WARNING.timings.toList())
        assertEquals(listOf(40L), HapticPatterns.SURGE.timings.toList())
        assertEquals(listOf(80L), HapticPatterns.DEATH.timings.toList())
        assertEquals(listOf(10L), HapticPatterns.RETRY.timings.toList())
        assertEquals(listOf(8L), HapticPatterns.READY.timings.toList())
        assertTrue(HapticPatterns.SURGE_WARNING.amplitudes[0] < HapticPatterns.SURGE.amplitudes[0])
    }

    @Test
    fun eachEventHasItsHapticAndJumpLandAndGhostLossHaveNone() {
        assertEquals(HapticPatterns.DASH, HapticPatterns.forEvent(EventKind.DASH))
        assertEquals(HapticPatterns.WALL_JUMP, HapticPatterns.forEvent(EventKind.WALL_JUMP))
        assertEquals(HapticPatterns.FLIP, HapticPatterns.forEvent(EventKind.FLIP))
        assertEquals(HapticPatterns.SURGE, HapticPatterns.forEvent(EventKind.SURGE))
        assertEquals(HapticPatterns.DEATH, HapticPatterns.forEvent(EventKind.DEATH))
        assertEquals(HapticPatterns.READY, HapticPatterns.forEvent(EventKind.DASH_READY))
        assertEquals(HapticPatterns.READY, HapticPatterns.forEvent(EventKind.FLIP_REGAINED))
        assertNull(HapticPatterns.forEvent(EventKind.JUMP))
        assertNull(HapticPatterns.forEvent(EventKind.LAND))
        assertNull(HapticPatterns.forEvent(EventKind.GHOST_LOST))
        // The warning pulses on its own schedule, not on the event.
        assertNull(HapticPatterns.forEvent(EventKind.SURGE_WARNING))
        assertNotNull(HapticPatterns.forEvent(EventKind.DEATH))
    }

    @Test
    fun theSurgeWarningPulsesEvery500MsThenEvery250InTheLastHalfSecond() {
        // Steps to the surge: 120 when the warning starts, 0 when the tide jumps.
        val pulses = (120 downTo 0).filter { HapticPatterns.surgeWarningPulse(it) }
        assertEquals(listOf(120, 90, 60, 30, 15), pulses)
        val gaps = pulses.zipWithNext { a, b -> (a - b) * STEP_MS }
        assertEquals(listOf(500f, 500f, 500f, 250f), gaps.map { Math.round(it).toFloat() })
        assertFalse(HapticPatterns.surgeWarningPulse(0))
        assertFalse(HapticPatterns.surgeWarningPulse(121))
    }

    @Test
    fun aPulseNeverOverlapsTheNextOne() {
        val gap = 15 * STEP_MS
        assertTrue(HapticPatterns.SURGE_WARNING.totalMs < gap)
    }
}
