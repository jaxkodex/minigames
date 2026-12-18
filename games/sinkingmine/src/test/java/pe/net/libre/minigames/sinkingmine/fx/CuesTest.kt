package pe.net.libre.minigames.sinkingmine.fx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.net.libre.minigames.sinkingmine.logic.Ghost
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import kotlin.math.sin

class CuesTest {
    private fun ghostsAt(vararg ys: Float): List<Ghost> {
        val ghosts = SinkingMineWorld(seed = 1L).ghosts
        ys.forEachIndexed { i, y -> ghosts[i].y = y }
        // The rest sit far above the screen.
        for (i in ys.size until ghosts.size) ghosts[i].y = 100_000f
        return ghosts
    }

    private fun settle(vis: GhostVisibility, ghosts: List<Ghost>, centre: Float) {
        repeat(GhostVisibility.FADE_STEPS + 2) { vis.step(ghosts, centre, 700f) }
    }

    private fun shownCount(vis: GhostVisibility, ghosts: List<Ghost>) = ghosts.count { vis.visibility(it.id) > 0f }

    @Test
    fun atMostThreeAreDrawnAndTheyAreTheNearestToTheCentre() {
        // Eight on screen at distances 0, 10, ... 70 from the centre.
        val ghosts = ghostsAt(1000f, 1010f, 1020f, 1030f, 1040f, 1050f, 1060f, 1070f)
        val vis = GhostVisibility()
        settle(vis, ghosts, 1000f)
        val shown = ghosts.take(8).map { vis.visibility(it.id) }
        assertEquals(3, shown.count { it > 0f })
        assertTrue(shown.take(3).all { it == 1f })
        assertTrue(shown.drop(3).all { it == 0f })
    }

    @Test
    fun neverMoreThanThreeAreVisibleEvenWhileTheNearestSetKeepsChanging() {
        val ghosts = ghostsAt(*FloatArray(10) { 1000f + it * 30f })
        val vis = GhostVisibility()
        for (t in 0 until 600) {
            // Each ghost sweeps up and down through the centre at its own pace.
            ghosts.take(10).forEachIndexed { i, g -> g.y = 1000f + 250f * sin((t + i * 37) * 0.05f * (1f + i * 0.1f)) }
            if (t == 200) ghosts[4].die()
            vis.step(ghosts, 1000f, 700f)
            assertTrue("step $t", shownCount(vis, ghosts) <= 3)
        }
    }

    @Test
    fun aShownGhostIsNotSwappedOutWhenAnotherComesNearer() {
        val ghosts = ghostsAt(1000f, 1010f, 1020f, 1030f)
        val vis = GhostVisibility()
        settle(vis, ghosts, 1000f)
        assertEquals(1f, vis.visibility(ghosts[2].id), 0f)
        assertEquals(0f, vis.visibility(ghosts[3].id), 0f)
        // The fourth moves to the centre, nearer than the third.
        ghosts[3].y = 1000f
        repeat(60) {
            vis.step(ghosts, 1000f, 700f)
            assertEquals(1f, vis.visibility(ghosts[2].id), 0f)
            assertEquals(0f, vis.visibility(ghosts[3].id), 0f)
        }
    }

    @Test
    fun aGhostThatLeavesTheBandFadesOverThreeHundredMillisecondsAndFreesItsSlot() {
        val ghosts = ghostsAt(1000f, 1010f, 1020f, 1030f)
        val vis = GhostVisibility()
        settle(vis, ghosts, 1000f)
        ghosts[2].y = 5000f
        vis.step(ghosts, 1000f, 700f)
        val one = vis.visibility(ghosts[2].id)
        assertTrue(one < 1f && one > 0.9f)
        // The fourth waits for the slot, so at no point are more than three visible.
        repeat(GhostVisibility.FADE_STEPS - 1) {
            assertTrue(shownCount(vis, ghosts) <= 3)
            vis.step(ghosts, 1000f, 700f)
        }
        assertEquals(0f, vis.visibility(ghosts[2].id), 0f)
        vis.step(ghosts, 1000f, 700f)
        assertTrue(vis.visibility(ghosts[3].id) > 0f)
        assertTrue(shownCount(vis, ghosts) <= 3)
    }

    @Test
    fun aGhostBeingCaughtTakesASlotEvenWhenItIsFarthest() {
        val ghosts = ghostsAt(1000f, 1010f, 1020f, 1030f, 1040f)
        ghosts[4].die()
        val vis = GhostVisibility()
        settle(vis, ghosts, 1000f)
        assertEquals(1f, vis.visibility(ghosts[4].id), 0f)
        assertEquals(0f, vis.visibility(ghosts[2].id), 0f)
        assertEquals(3, shownCount(vis, ghosts))
    }

    @Test
    fun aGhostThatStartsDyingAfterTheSlotsAreFullBumpsTheFarthestLivingOne() {
        val ghosts = ghostsAt(1000f, 1010f, 1020f, 1030f)
        val vis = GhostVisibility()
        settle(vis, ghosts, 1000f)
        ghosts[3].die()
        repeat(GhostVisibility.FADE_STEPS + 2) {
            vis.step(ghosts, 1000f, 700f)
            assertTrue(shownCount(vis, ghosts) <= 3)
        }
        assertTrue(vis.visibility(ghosts[3].id) > 0f)
        assertEquals(0f, vis.visibility(ghosts[2].id), 0f)
        assertEquals(1f, vis.visibility(ghosts[0].id), 0f)
        assertEquals(1f, vis.visibility(ghosts[1].id), 0f)
    }

    @Test
    fun offScreenGhostsAreNeverShown() {
        val ghosts = ghostsAt(5000f)
        val vis = GhostVisibility()
        settle(vis, ghosts, 0f)
        assertEquals(0f, vis.visibility(ghosts[0].id), 0f)
    }

    @Test
    fun aGhostFadesInInsteadOfPopping() {
        val ghosts = ghostsAt(0f)
        val vis = GhostVisibility()
        vis.step(ghosts, 0f, 700f)
        assertTrue(vis.visibility(ghosts[0].id) in 0.01f..0.2f)
    }

    @Test
    fun arrowDrawsInFromOneTwentyToTwoSixtyMillisecondsThenFades() {
        val arrow = FlipArrow()
        assertFalse(arrow.visible)
        arrow.onFlip(gravity = -1)
        assertEquals(-1, arrow.down)
        assertFalse(arrow.visible)
        repeat(FlipArrow.DRAW_FROM + 2) { arrow.step() }
        assertTrue(arrow.visible)
        assertTrue(arrow.draw in 0.01f..0.99f)
        repeat(FlipArrow.DRAW_TO) { arrow.step() }
        assertEquals(1f, arrow.draw, 0f)
        assertEquals(1f, arrow.opacity, 0f)
        repeat(FlipArrow.FADE_FROM) { arrow.step() }
        assertTrue(arrow.opacity < 1f)
        repeat(FlipArrow.END_STEPS) { arrow.step() }
        assertFalse(arrow.visible)
    }

    @Test
    fun cuesResetBetweenRuns() {
        val cues = MineCues()
        cues.flipArrow.onFlip(-1)
        cues.reset()
        assertEquals(-1, cues.flipArrow.age)
        assertEquals(1, cues.flipArrow.down)
    }
}
