package pe.net.libre.minigames.sinkingmine.fx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.net.libre.minigames.sinkingmine.logic.Ghost
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld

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

    @Test
    fun atMostSixAreDrawnAndTheyAreTheNearestToTheCentre() {
        // Eight on screen at distances 0, 10, ... 70 from the centre.
        val ghosts = ghostsAt(1000f, 1010f, 1020f, 1030f, 1040f, 1050f, 1060f, 1070f)
        val vis = GhostVisibility()
        settle(vis, ghosts, 1000f)
        val shown = ghosts.take(8).map { vis.visibility(it.id) }
        assertEquals(6, shown.count { it > 0f })
        assertTrue(shown.take(6).all { it == 1f })
        assertEquals(0f, shown[6], 0f)
        assertEquals(0f, shown[7], 0f)
    }

    @Test
    fun aGhostThatDropsOutFadesOverThreeHundredMilliseconds() {
        val ghosts = ghostsAt(1000f, 1010f, 1020f, 1030f, 1040f, 1050f, 1060f)
        val vis = GhostVisibility()
        settle(vis, ghosts, 1000f)
        assertEquals(1f, vis.visibility(ghosts[5].id), 0f)
        // A seventh ghost moves in nearer than the sixth.
        ghosts[6].y = 1000f
        ghosts[5].y = 1100f
        vis.step(ghosts, 1000f, 700f)
        val one = vis.visibility(ghosts[5].id)
        assertTrue(one < 1f && one > 0.9f)
        repeat(8) { vis.step(ghosts, 1000f, 700f) }
        assertTrue(vis.visibility(ghosts[5].id) in 0.3f..0.7f)
        repeat(10) { vis.step(ghosts, 1000f, 700f) }
        assertEquals(0f, vis.visibility(ghosts[5].id), 0f)
    }

    @Test
    fun aGhostBeingCaughtTakesASlotEvenWhenItIsFarthest() {
        val ghosts = ghostsAt(1000f, 1010f, 1020f, 1030f, 1040f, 1050f, 1060f)
        ghosts[6].die()
        val vis = GhostVisibility()
        settle(vis, ghosts, 1000f)
        assertEquals(1f, vis.visibility(ghosts[6].id), 0f)
        assertEquals(0f, vis.visibility(ghosts[5].id), 0f)
        assertEquals(6, ghosts.take(7).count { vis.visibility(it.id) > 0f })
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
