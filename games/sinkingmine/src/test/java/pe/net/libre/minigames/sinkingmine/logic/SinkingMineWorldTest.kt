package pe.net.libre.minigames.sinkingmine.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SinkingMineWorldTest {
    private val idle = MineInput()

    private fun world(seed: Long = 1L) = SinkingMineWorld(seed)

    /** A world with only the floor, so a test places just the slabs it needs. */
    private fun bare(): SinkingMineWorld = world().also { w ->
        w.platforms.retainAll { it.y == 0f }
        w.pickups.clear()
    }

    private fun SinkingMineWorld.run(steps: Int, input: MineInput = idle) = repeat(steps) { step(input) }

    @Test
    fun startsStandingOnTheFloor() {
        val w = world()
        w.run(30)
        assertTrue(w.onGround)
        assertEquals(0f, w.y, 0.01f)
    }

    @Test
    fun prevPositionsTrailByOneStep() {
        val w = world()
        w.run(5)
        val right = MineInput().apply { this.right = true }
        w.run(10, right)
        val before = w.x
        w.step(right)
        assertEquals(before, w.prevX, 0f)
        assertTrue(w.x > w.prevX)
        w.hold()
        assertEquals(w.x, w.prevX, 0f)
    }

    @Test
    fun flipKeepsTheBodyCentreInPlace() {
        val w = bare()
        w.run(5)
        val centre = w.centerY
        w.step(MineInput().apply { flip = true })
        assertEquals(centre, w.centerY, 1f)
        assertTrue(w.events.any { it.kind == EventKind.FLIP })
    }

    @Test
    fun runStartsOutOfDangerThenTheSlimeCloses() {
        val w = world()
        assertEquals(0f, w.danger, 0f)
        while (w.phase == Phase.PLAYING) {
            w.step(idle)
            if (w.danger > 0.9f) return
        }
        throw AssertionError("danger never rose before the slime caught the moth")
    }

    @Test
    fun eventsLastOneStep() {
        val w = bare()
        w.run(5)
        w.step(MineInput().apply { jump = true })
        assertTrue(w.events.any { it.kind == EventKind.JUMP })
        w.step(idle)
        assertTrue(w.events.none { it.kind == EventKind.JUMP })
    }

    @Test
    fun sameSeedGivesSameRun() {
        val a = world(7)
        val b = world(7)
        val input = MineInput().apply { right = true; jump = true }
        a.run(300, input)
        b.run(300, input)
        assertEquals(a.x, b.x, 0f)
        assertEquals(a.y, b.y, 0f)
        assertEquals(a.platforms.size, b.platforms.size)
    }

    @Test
    fun jumpRisesThenLandsOnFloor() {
        val w = bare()
        w.step(MineInput().apply { jump = true })
        w.step(idle)
        assertFalse(w.onGround)
        assertTrue(w.y > 0f)
        w.run(120)
        assertTrue(w.onGround)
        assertEquals(0f, w.y, 0.01f)
    }

    @Test
    fun slabIsOneWayFromBelow() {
        val w = bare()
        w.platforms += Platform(300f, 150f, 200f, PlatformKind.STONE)
        // A held jump peaks above 150, so passing up through the slab must not stop the player.
        val held = MineInput().apply { jump = true }
        var peak = 0f
        repeat(40) { w.step(held); peak = maxOf(peak, w.y) }
        assertTrue("peak $peak", peak > 150f)
    }

    @Test
    fun crumblingSlabBreaksAfterLanding() {
        val w = bare()
        val slab = Platform(SinkingMineWorld.WIDTH / 2 - 100f, 0f, 200f, PlatformKind.CRUMBLE)
        w.platforms.clear()
        w.platforms += slab
        w.run(1)
        assertTrue(slab.crumbleLeft > 0 || slab.broken)
        w.run(SinkingMineWorld.CRUMBLE_STEPS + 2)
        assertTrue(slab.broken)
    }

    @Test
    fun flipPutsPlayerOnSlabUndersideAndBack() {
        val w = bare()
        w.platforms += Platform(SinkingMineWorld.WIDTH / 2 - 150f, 500f, 300f, PlatformKind.STONE)
        w.run(1)
        w.step(MineInput().apply { flip = true })
        assertEquals(-1, w.gravity)
        w.run(200)
        assertEquals(-1, w.gravity)
        assertTrue("on ground", w.onGround)
        // Standing under the slab, head at the slab's lower face.
        assertEquals(500f - Platform.THICKNESS, w.y, 0.5f)
    }

    @Test
    fun flipHasACooldown() {
        val w = bare()
        w.step(MineInput().apply { flip = true })
        w.step(idle)
        w.step(MineInput().apply { flip = true })
        assertEquals(-1, w.gravity)
    }

    @Test
    fun wallJumpKicksAwayFromTheWall() {
        val w = bare()
        w.run(50, MineInput().apply { left = true; jump = true })
        w.step(MineInput().apply { left = true })
        assertEquals(-1, w.wallSide)
        w.step(MineInput().apply { left = true; jump = true })
        assertTrue(w.vx > 0f)
        assertTrue(w.vy > 0f)
    }

    @Test
    fun slimeEndsTheRunWhenItCatchesUp() {
        val w = bare()
        w.run(60 * 60)
        assertEquals(Phase.GAME_OVER, w.phase)
    }

    @Test
    fun ghostRescuesOnceThenSlimeKills() {
        val w = bare()
        w.pickups += Pickup(w.x, 35f, PickupKind.GHOST)
        w.run(2)
        assertTrue(w.shield)
        var rescued = false
        repeat(60 * 60) {
            w.step(idle)
            if (!w.shield && w.invulnerable > 0) rescued = true
        }
        assertTrue(rescued)
        assertEquals(Phase.GAME_OVER, w.phase)
    }

    @Test
    fun ghostsStackToTwoAndAThirdStaysPut() {
        val w = bare()
        repeat(3) { w.pickups += Pickup(w.x, 35f, PickupKind.GHOST) }
        w.run(2)
        assertEquals(SinkingMineWorld.MAX_GHOSTS, w.ghosts)
        assertTrue(w.ghostsFull)
        assertEquals(1, w.pickups.count { !it.taken && it.kind == PickupKind.GHOST })
    }

    @Test
    fun twoGhostsMeanTwoRescues() {
        val w = bare()
        repeat(2) { w.pickups += Pickup(w.x, 35f, PickupKind.GHOST) }
        w.run(2)
        var rescues = 0
        while (w.phase == Phase.PLAYING) {
            w.step(idle)
            rescues += w.events.count { it.kind == EventKind.RESCUE }
        }
        assertEquals(2, rescues)
        assertEquals(0, w.ghosts)
    }

    @Test
    fun ghostsComeOnASchedule() {
        val metre = SinkingMineWorld.UNITS_PER_METER
        for (seed in 1L..200L) {
            val ghosts = ArrayList<Pickup>()
            LevelGenerator(seed).fill(400 * metre, ArrayList(), ghosts)
            val heights = ghosts.filter { it.kind == PickupKind.GHOST }.map { (it.y - LevelGenerator.PICKUP_LIFT) / metre }
            val slack = LevelGenerator.MAX_GAP / metre
            assertTrue("seed $seed: first ghost at ${heights.first()} m", heights.first() in 25f..45f + slack)
            heights.zipWithNext { a, b ->
                assertTrue("seed $seed: ghosts $a m -> $b m", b - a in 60f..90f + slack)
            }
            assertTrue(heights.size >= 4)
        }
    }

    @Test
    fun gemsAddToScore() {
        val w = bare()
        w.pickups += Pickup(w.x, 35f, PickupKind.GEM)
        w.run(2)
        assertEquals(1, w.gems)
        assertEquals(SinkingMineWorld.GEM_SCORE, w.score)
    }

    @Test
    fun generatedRowsAreAlwaysReachable() {
        val gen = LevelGenerator(99)
        val slabs = ArrayList<Platform>()
        gen.fill(20_000f, slabs, ArrayList())
        val rows = slabs.groupBy { it.y.toInt() / 1 }.size
        assertTrue(rows > 50)
        slabs.forEach {
            assertTrue(it.x >= SinkingMineWorld.WALL - 0.01f - it.range)
            assertTrue(it.anchorX + it.width <= SinkingMineWorld.WIDTH - SinkingMineWorld.WALL + 0.01f)
        }
        val gaps = slabs.map { it.y }.sorted().zipWithNext { a, b -> b - a }
        assertTrue(gaps.all { it < LevelGenerator.MAX_GAP + 1f + 60f })
    }

    @Test
    fun pathSlabsStepSidewaysWithinAJump() {
        for (seed in 1L..200L) {
            val slabs = ArrayList<Platform>()
            LevelGenerator(seed).fill(20_000f, slabs, ArrayList())
            val path = slabs.filter { it.onPath }
            assertTrue(path.size > 50)
            var wallRun = 0
            path.zipWithNext { a, b ->
                val dx = abs((b.anchorX + b.width / 2f) - (a.anchorX + a.width / 2f))
                val touching = a.width / 2f + b.width / 2f
                assertTrue("seed $seed: rows ${a.y}->${b.y} stack in one column (dx $dx)", dx >= touching * LevelGenerator.MIN_SHIFT - 0.5f)
                assertTrue("seed $seed: rows ${a.y}->${b.y} too far apart (dx $dx)", dx <= LevelGenerator.MAX_SHIFT + 0.5f)
                assertTrue(b.y - a.y <= LevelGenerator.MAX_GAP + 0.01f)
                // Against a wall at most twice in a row, never a ladder up one side.
                val atWall = b.anchorX <= SinkingMineWorld.WALL + LevelGenerator.MARGIN + 1f ||
                    b.anchorX + b.width >= SinkingMineWorld.WIDTH - SinkingMineWorld.WALL - LevelGenerator.MARGIN - 1f
                wallRun = if (atWall) wallRun + 1 else 0
                assertTrue("seed $seed: ladder against a wall at ${b.y}", wallRun <= 2)
            }
        }
    }
}
