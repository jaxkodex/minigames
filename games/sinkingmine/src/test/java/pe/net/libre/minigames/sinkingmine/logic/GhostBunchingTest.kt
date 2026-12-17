package pe.net.libre.minigames.sinkingmine.logic

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Ghosts used to pile three to five on one slab, which read as a blur. These tests measure the pile-up. */
class GhostBunchingTest {
    private val seconds = 60

    private class Stats(val steps: Int, val overTwoSteps: Int, val worst: Int) {
        /** Share of steps in which some slab had more than two ghosts on it or leaping to it. */
        val overTwoShare get() = overTwoSteps / steps.toFloat()
        override fun toString() = "steps=$steps overTwo=${"%.3f".format(overTwoShare)} worst=$worst"
    }

    private fun slabOf(g: Ghost): Platform? = if (g.state == GhostState.HOPPING) g.target else g.slab

    /** Most ghosts claiming one slab: standing on it, or leaping to it. The wide floor doesn't count. */
    private fun worstSlab(ghosts: List<Ghost>): Int {
        val claims = HashMap<Platform, Int>()
        for (g in ghosts) {
            val slab = slabOf(g) ?: continue
            if (slab.y > 0f) claims.merge(slab, 1, Int::plus)
        }
        return claims.values.maxOrNull() ?: 0
    }

    private fun floor() = Platform(
        SinkingMineWorld.WALL, 0f, SinkingMineWorld.WIDTH - 2 * SinkingMineWorld.WALL, PlatformKind.STONE,
    )

    private fun steadyTide(seed: Long, speed: Float, runSeconds: Int): Stats {
        val floor = floor()
        val slabs = arrayListOf(floor)
        LevelGenerator(seed).fill(speed * runSeconds + 6000f, slabs)
        val pack = GhostPack(seed, floor)
        var tide = SinkingMineWorld.START_LAVA
        var over = 0
        var worst = 0
        for (step in 1L..runSeconds * seconds) {
            tide += speed * SinkingMineWorld.DT
            pack.step(step, tide, slabs) {}
            val w = worstSlab(pack.ghosts)
            if (w > 2) over++
            worst = maxOf(worst, w)
        }
        return Stats(runSeconds * seconds, over, worst)
    }

    @Test
    fun noMoreThanTwoShareASlabMostOfTheTime() {
        val stats = (1L..6L).map { steadyTide(it, 90f, 250) } + (1L..3L).map { steadyTide(it, 130f, 150) }
        stats.forEachIndexed { i, s -> assertTrue("run $i: $s", s.overTwoShare < 0.25f && s.worst <= 5) }
        // Before the spread, three to twelve ghosts shared a slab for three quarters of a run.
        val mean = stats.map { it.overTwoShare }.average()
        assertTrue("on average $mean of the steps had a third ghost on one slab", mean < 0.1)
    }

    @Test
    fun aBotRunSpreadsThemToo() {
        for (seed in listOf(2L, 6L)) {
            val w = SinkingMineWorld(seed)
            var over = 0
            var steps = 0
            ClimbBot().play(w, 120 * seconds) { world ->
                steps++
                if (worstSlab(world.ghosts) > 2) over++
            }
            assertTrue("seed $seed: $over of $steps steps", over < steps * 0.2f)
        }
    }

    /** Sideways gaps between every pair of standing ghosts that share a slab, sampled each step of a two-minute run. */
    private fun sharingGaps(seed: Long): List<Float> {
        val floor = floor()
        val slabs = arrayListOf(floor)
        LevelGenerator(seed).fill(25000f, slabs)
        val pack = GhostPack(seed, floor)
        var tide = SinkingMineWorld.START_LAVA
        val gaps = ArrayList<Float>()
        for (step in 1L..120L * seconds) {
            tide += 90f * SinkingMineWorld.DT
            pack.step(step, tide, slabs) {}
            val standing = pack.ghosts.filter { it.state == GhostState.STANDING && it.slab?.y != 0f }
            for (a in standing) for (b in standing) if (a.id < b.id && a.slab === b.slab) gaps += abs(a.x - b.x)
        }
        return gaps
    }

    @Test
    fun ghostsOnOneSlabStandApartAlongIt() {
        val gaps = (1L..4L).flatMap { sharingGaps(it) }
        assertTrue("no ghosts ever shared a slab", gaps.size > 100)
        // A ghost is about 150 units wide, so a gap of a third of that keeps two readable as two.
        val apart = gaps.count { it >= 50f }
        assertTrue("$apart of ${gaps.size} sharing pairs stand apart", apart > gaps.size * 0.9f)
    }
}
