package pe.net.libre.minigames.sinkingmine.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GhostTest {
    private val seconds = 60

    private fun floor() = Platform(
        SinkingMineWorld.WALL, 0f, SinkingMineWorld.WIDTH - 2 * SinkingMineWorld.WALL, PlatformKind.STONE,
    )

    /** Seconds at which each ghost was caught, with the tide rising at a steady [speed] units a second. */
    private fun steadyTide(seed: Long, speed: Float, runSeconds: Int): List<Float> {
        val floor = floor()
        val slabs = arrayListOf(floor)
        LevelGenerator(seed).fill(speed * runSeconds + 6000f, slabs)
        val pack = GhostPack(seed, floor)
        var tide = SinkingMineWorld.START_LAVA
        val caught = ArrayList<Float>()
        for (step in 1L..runSeconds * seconds) {
            tide += speed * SinkingMineWorld.DT
            pack.step(step, tide, slabs) { caught += step / 60f }
        }
        return caught
    }

    /** Times a bot-driven world loses each ghost, up to [untilSeconds], and how long the bot lived. */
    private fun botRun(seed: Long, untilSeconds: Int): Pair<List<Float>, Float> {
        val w = SinkingMineWorld(seed)
        val caught = ArrayList<Float>()
        ClimbBot().play(w, untilSeconds * seconds) { world ->
            world.events.filter { it.kind == EventKind.GHOST_LOST }.forEach { _ -> caught += world.steps / 60f }
        }
        return caught to w.steps / 60f
    }

    @Test
    fun startsWithFourteenGhostsOnTheFloor() {
        val w = SinkingMineWorld(3)
        assertEquals(14, w.ghosts.size)
        assertEquals(14, w.ghostsLeft)
        assertEquals(0, w.ghostsOutlasted)
        assertTrue(w.ghosts.all { it.y == 0f && it.state == GhostState.STANDING })
        // Spread along the floor, not stacked on one spot.
        val xs = w.ghosts.map { it.x }.sorted()
        assertTrue("ghosts stacked: $xs", xs.zipWithNext { a, b -> b - a }.count { it > 10f } >= 10)
    }

    @Test
    fun theTideCatchesEveryGhostOverACalmFourMinutes() {
        for (seed in 1L..5L) {
            val caught = steadyTide(seed, speed = 90f, runSeconds = 300)
            assertEquals("seed $seed: $caught", 14, caught.size)
            assertTrue("seed $seed first catch ${caught.first()}", caught.first() in 15f..60f)
            assertTrue("seed $seed last catch ${caught.last()}", caught.last() in 200f..290f)
            // A few in the first minute, most by minute four.
            assertTrue("seed $seed: $caught", caught.count { it <= 60f } in 1..5)
            assertTrue("seed $seed: $caught", caught.count { it <= 240f } >= 12)
            // Never a mass die-off: at most 3 inside any 10 s.
            caught.forEach { t -> assertTrue("seed $seed: $caught", caught.count { it >= t && it < t + 10f } <= 3) }
        }
    }

    @Test
    fun aClimbingBotLosesGhostsSteadilyToAFastTide() {
        var lastedLongEnough = 0
        for (seed in listOf(2L, 6L, 7L, 8L)) {
            val (caught, lived) = botRun(seed, untilSeconds = 250)
            if (lived < 240f) continue
            lastedLongEnough++
            assertTrue("seed $seed first catch ${caught.firstOrNull()}", caught.first() >= 15f)
            assertTrue("seed $seed: $caught", caught.count { it <= 60f } in 1..5)
            assertTrue("seed $seed: $caught", caught.count { it <= 240f } >= 12)
            caught.forEach { t -> assertTrue("seed $seed: $caught", caught.count { it >= t && it < t + 10f } <= 4) }
        }
        assertTrue("the bot should live four minutes on at least two seeds", lastedLongEnough >= 2)
    }

    @Test
    fun counterAndEventsMatchEachCatch() {
        val w = SinkingMineWorld(2)
        var events = 0
        ClimbBot().play(w, 90 * seconds) {
            events += it.events.count { e -> e.kind == EventKind.GHOST_LOST }
            assertEquals(14 - events, it.ghostsLeft)
            assertEquals(events, it.ghostsOutlasted)
        }
        assertTrue(events > 0)
    }

    @Test
    fun aCaughtGhostDiesForFiftyFourStepsThenIsGone() {
        val w = SinkingMineWorld(2)
        val bot = ClimbBot()
        var dying: Ghost? = null
        var dyingSteps = 0
        var lastProgress = -1f
        bot.play(w, 120 * seconds) { world ->
            if (dying == null) {
                if (world.events.any { it.kind == EventKind.GHOST_LOST }) {
                    dying = world.ghosts.first { it.state == GhostState.DYING }
                    assertEquals(0f, dying!!.dyingProgress, 0f)
                }
            } else if (dying!!.state == GhostState.DYING && dying in world.ghosts) {
                dyingSteps++
                assertTrue(dying!!.dyingProgress > lastProgress)
                lastProgress = dying!!.dyingProgress
            }
        }
        assertNotNull("no ghost was caught", dying)
        assertTrue(dying!! !in w.ghosts)
        // The step it is caught is step 0. It is still listed for 53 more, then removed on the 54th.
        assertEquals(GhostPack.DYING_STEPS - 1, dyingSteps)
    }

    @Test
    fun ghostsNeverTouchMoth() {
        // The same run, with and without ghosts, is the same run to the last bit.
        val with = SinkingMineWorld(4)
        val without = SinkingMineWorld(4)
        (without.ghosts as ArrayList<*>).clear()
        val botA = ClimbBot()
        val botB = ClimbBot()
        var step = 0
        while (with.phase == Phase.PLAYING && step++ < 90 * seconds) {
            botA.act(with)
            botB.act(without)
            with.step(botA.input)
            without.step(botB.input)
            assertEquals("x at $step", without.x, with.x, 0f)
            assertEquals("y at $step", without.y, with.y, 0f)
            assertEquals("vy at $step", without.vy, with.vy, 0f)
            assertEquals("lava at $step", without.lavaY, with.lavaY, 0f)
            assertEquals(
                without.events.filter { it.kind != EventKind.GHOST_LOST }.map { it.kind },
                with.events.filter { it.kind != EventKind.GHOST_LOST }.map { it.kind },
            )
        }
        assertEquals(without.phase, with.phase)
    }

    @Test
    fun aGhostStandingOnMothChangesNothing() {
        val w = SinkingMineWorld(4)
        val ghost = w.ghosts.first()
        ghost.x = w.x
        ghost.prevX = w.x
        w.step(MineInput().apply { jump = true })
        val twin = SinkingMineWorld(4)
        twin.step(MineInput().apply { jump = true })
        assertEquals(twin.y, w.y, 0f)
        assertEquals(twin.vy, w.vy, 0f)
    }

    @Test
    fun ghostsOnlyStandOnPathSlabsAndNeverTeleport() {
        val w = SinkingMineWorld(2)
        val seen = HashSet<GhostState>()
        ClimbBot().play(w, 40 * seconds) { world ->
            for (g in world.ghosts) {
                seen += g.state
                assertTrue("jumped ${g.prevY} -> ${g.y}", abs(g.y - g.prevY) < 100f && abs(g.x - g.prevX) < 100f)
                if (g.state == GhostState.STANDING) {
                    val slab = g.slab
                    assertNotNull(slab)
                    assertTrue("stands on a slab off the path", slab!!.onPath || slab.y == 0f)
                    assertEquals(slab.y, g.y, 0f)
                    assertTrue(g.x >= slab.x && g.x <= slab.x + slab.width)
                }
                if (g.state == GhostState.HOPPING) {
                    assertTrue("hops to a slab off the path", g.target!!.onPath)
                    assertTrue(g.hopProgress in 0f..1f)
                }
            }
        }
        assertTrue(seen.containsAll(listOf(GhostState.STANDING, GhostState.HOPPING, GhostState.DYING)))
    }

    @Test
    fun hopsArcUpAndLandOnTheLiveSlab() {
        val floor = floor()
        val mover = Platform(200f, 190f, 160f, PlatformKind.MOVING, anchorX = 300f, range = 100f, onPath = true)
        val slabs = arrayListOf(floor, mover)
        val pack = GhostPack(1, floor, count = 1)
        val g = pack.ghosts.single()
        var landed = false
        var apex = 0f
        for (step in 1L..40L * seconds) {
            // The slab swings sideways every step.
            mover.x = 300f + 100f * kotlin.math.sin(step * 0.05f)
            pack.step(step, tideY = SinkingMineWorld.START_LAVA, platforms = slabs) {}
            if (g.state == GhostState.HOPPING) apex = maxOf(apex, g.y)
            if (g.state == GhostState.STANDING && g.slab === mover) {
                landed = true
                assertEquals(190f, g.y, 0f)
                // Riding the slab: it keeps its place on it as the slab moves.
                assertTrue(g.x >= mover.x && g.x <= mover.x + mover.width)
            }
        }
        assertTrue(landed)
        assertTrue("arc peaks above the slab", apex > 190f + 20f)
    }

    @Test
    fun slabsAGhostNeedsAreNotPruned() {
        // A player who sits well above the ghosts' reach would normally have everything below pruned.
        val w = SinkingMineWorld(2)
        val bot = ClimbBot()
        bot.play(w, 60 * seconds) { world ->
            for (g in world.ghosts) {
                if (g.state == GhostState.DYING) continue
                assertTrue("slab of ghost ${g.id} was pruned", g.slab in world.platforms)
                g.target?.let { assertTrue("target of ghost ${g.id} was pruned", it in world.platforms) }
            }
        }
        // And pruning does still happen: the floor is long gone once every ghost has left or died.
        val oldest = w.platforms.minOf { it.y }
        assertTrue(oldest > 0f)
    }
}
