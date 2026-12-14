package pe.net.libre.minigames.asteroids.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AsteroidsWorldTest {
    private val idle = AsteroidsInput()

    private fun world(seed: Long = 1L) = AsteroidsWorld(seed = seed)

    private fun rock(size: RockSize, x: Float, y: Float, vx: Float = 0f, vy: Float = 0f) =
        Rock(x, y, vx, vy, size, FloatArray(AsteroidsWorld.ROCK_POINTS) { 1f }, 0f, 0f)

    /** A world with the rocks removed, so a test places only what it needs. */
    private fun empty(): AsteroidsWorld = world().also { it.rocks.clear() }

    @Test
    fun firstWaveHasFourLargeRocksClearOfTheShip() {
        val w = world()
        assertEquals(1, w.wave)
        assertEquals(4, w.rocks.size)
        assertTrue(w.rocks.all { it.size == RockSize.LARGE })
    }

    @Test
    fun sameSeedGivesSameRun() {
        val a = world(42)
        val b = world(42)
        val input = AsteroidsInput().apply { rotate = 1f; thrust = true; fire = true }
        repeat(600) { a.step(input); b.step(input) }
        assertEquals(a.score, b.score)
        assertEquals(a.shipX, b.shipX, 0f)
        assertEquals(a.rocks.map { it.x }, b.rocks.map { it.x })
    }

    @Test
    fun shipWrapsAtTheEdge() {
        val w = empty()
        val up = AsteroidsInput().apply { thrust = true }
        var wrapped = false
        var lastY = w.shipY
        repeat(600) {
            w.step(up)
            if (w.shipY > lastY + 100f) wrapped = true // facing up, so y falls until it jumps to the bottom
            lastY = w.shipY
        }
        assertTrue(wrapped)
    }

    @Test
    fun rotationTurnsTheShip() {
        val w = empty()
        w.step(AsteroidsInput().apply { rotate = 1f })
        assertTrue(w.shipAngle > 0f)
    }

    @Test
    fun aimTurnsTheShortWayAndStopsOnTarget() {
        val w = empty()
        val left = AsteroidsInput().apply { this.aim = -0.5f } // slightly left of up
        w.step(left)
        assertTrue(w.shipAngle < 0f)
        repeat(60) { w.step(left) }
        assertEquals(-0.5f, w.shipAngle, 0.001f)

        // From -0.5, a target of 3.0 is closer going counter-clockwise through -pi.
        val back = AsteroidsInput().apply { aim = 3.0f }
        w.step(back)
        assertTrue(w.shipAngle < -0.5f)
    }

    @Test
    fun aimIsLimitedToTheNormalTurnRate() {
        val w = empty()
        w.step(AsteroidsInput().apply { aim = 3.0f })
        assertEquals(AsteroidsWorld.TURN_RATE * AsteroidsWorld.DT, w.shipAngle, 0.0001f)
    }

    @Test
    fun bulletsExpireAndAreCapped() {
        val w = empty()
        val fire = AsteroidsInput().apply { fire = true }
        repeat(60) { w.step(fire) }
        assertTrue(w.bullets.size <= AsteroidsWorld.MAX_BULLETS)
        repeat(AsteroidsWorld.BULLET_LIFE_STEPS + 1) { w.step(idle) }
        assertTrue(w.bullets.isEmpty())
    }

    @Test
    fun largeRockSplitsIntoTwoMedium() {
        val w = empty()
        // Straight above the ship, which faces up.
        w.rocks += rock(RockSize.LARGE, w.shipX, w.shipY - 250f)
        w.step(AsteroidsInput().apply { fire = true })
        repeat(30) { w.step(idle) }
        assertEquals(RockSize.LARGE.score, w.score)
        assertEquals(listOf(RockSize.MEDIUM, RockSize.MEDIUM), w.rocks.map { it.size })
    }

    @Test
    fun mediumRockSplitsIntoTwoSmall() {
        val w = empty()
        w.rocks += rock(RockSize.MEDIUM, w.shipX, w.shipY - 150f)
        w.step(AsteroidsInput().apply { fire = true })
        repeat(15) { w.step(idle) }
        assertEquals(RockSize.MEDIUM.score, w.score)
        assertEquals(listOf(RockSize.SMALL, RockSize.SMALL), w.rocks.map { it.size })
    }

    @Test
    fun smallRockDisappears() {
        val w = empty()
        w.rocks += rock(RockSize.SMALL, w.shipX, w.shipY - 150f)
        repeat(40) { w.step(AsteroidsInput().apply { fire = true }) }
        assertEquals(RockSize.SMALL.score, w.score)
        assertEquals(0, w.rocks.count { it.size == RockSize.SMALL })
    }

    @Test
    fun rocksHitAcrossTheSeam() {
        val w = empty()
        // The ship starts protected. Put the bullet and rock on opposite sides of the edge.
        w.rocks += rock(RockSize.SMALL, 2f, 500f)
        w.bullets += Bullet(w.width - 2f, 500f, 0f, 0f, 10)
        w.step(idle)
        assertEquals(RockSize.SMALL.score, w.score)
    }

    @Test
    fun shipIsSafeWhileProtected() {
        val w = empty()
        w.rocks += rock(RockSize.LARGE, w.shipX, w.shipY)
        w.step(idle)
        assertTrue(w.shipAlive)
        assertEquals(AsteroidsWorld.START_LIVES, w.lives)
    }

    @Test
    fun hitCostsALifeAndRespawnsWithProtection() {
        val w = empty()
        repeat(AsteroidsWorld.SPAWN_PROTECTION_STEPS) { w.step(idle) }
        w.rocks += rock(RockSize.LARGE, w.shipX, w.shipY)
        w.step(idle)
        assertFalse(w.shipAlive)
        assertEquals(AsteroidsWorld.START_LIVES - 1, w.lives)

        w.rocks.clear()
        repeat(AsteroidsWorld.RESPAWN_DELAY_STEPS + 2) { w.step(idle) }
        assertTrue(w.shipAlive)
        assertTrue(w.protection > 0)
    }

    @Test
    fun respawnWaitsForClearSky() {
        val w = empty()
        repeat(AsteroidsWorld.SPAWN_PROTECTION_STEPS) { w.step(idle) }
        w.rocks += rock(RockSize.LARGE, w.shipX, w.shipY)
        w.step(idle)
        w.rocks.clear()
        w.rocks += rock(RockSize.SMALL, w.width / 2, w.height / 2) // sits where the ship would appear
        repeat(AsteroidsWorld.RESPAWN_DELAY_STEPS + 30) { w.step(idle) }
        assertFalse(w.shipAlive)
    }

    @Test
    fun lastLifeEndsTheGame() {
        val w = AsteroidsWorld(seed = 3, startLives = 1)
        w.rocks.clear()
        repeat(AsteroidsWorld.SPAWN_PROTECTION_STEPS) { w.step(idle) }
        w.rocks += rock(RockSize.LARGE, w.shipX, w.shipY)
        w.step(idle)
        repeat(AsteroidsWorld.DEBRIS_LIFE_STEPS + 5) { w.step(idle) }
        assertEquals(Phase.GAME_OVER, w.phase)
    }

    @Test
    fun extraLifeEveryTenThousand() {
        val w = empty()
        val before = w.lives
        // 100 small rocks is 10,000 points. Stack them on the ship's muzzle line one at a time.
        repeat(100) {
            w.rocks += rock(RockSize.SMALL, w.shipX, w.shipY - 120f)
            repeat(20) { w.step(AsteroidsInput().apply { fire = true }) }
            w.rocks.clear()
        }
        assertTrue(w.score >= 10_000)
        assertEquals(before + 1, w.lives)
    }

    @Test
    fun clearingTheWaveStartsTheNext() {
        val w = empty()
        repeat(AsteroidsWorld.NEXT_WAVE_DELAY_STEPS + 2) { w.step(idle) }
        assertEquals(2, w.wave)
        assertEquals(5, w.rocks.size)
    }
}
