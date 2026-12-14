package pe.net.libre.minigames.asteroids.logic

import pe.net.libre.minigames.core.engine.wrap
import pe.net.libre.minigames.core.engine.wrappedDelta
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** What the player is holding this step. Touch, keyboard and gamepad all write this. */
class AsteroidsInput {
    /** -1 turns left, 1 turns right. Ignored while [aim] is set. */
    var rotate = 0f

    /** Heading to turn toward, in radians (0 is up, clockwise positive), or null for none. The ship turns at its normal rate. */
    var aim: Float? = null
    var thrust = false
    var fire = false
}

/** [score] is the points for destroying a rock of this size. */
enum class RockSize(val radius: Float, val score: Int, val minSpeed: Float, val maxSpeed: Float) {
    LARGE(90f, 20, 50f, 100f),
    MEDIUM(48f, 50, 90f, 160f),
    SMALL(26f, 100, 130f, 230f);

    val smaller: RockSize? get() = when (this) { LARGE -> MEDIUM; MEDIUM -> SMALL; SMALL -> null }
}

class Rock(
    var x: Float, var y: Float,
    var vx: Float, var vy: Float,
    val size: RockSize,
    /** Distance from the centre of each corner, as a fraction of the radius. Same count for all rocks. */
    val shape: FloatArray,
    var angle: Float,
    val spin: Float,
)

class Bullet(var x: Float, var y: Float, val vx: Float, val vy: Float, var life: Int)

/** A line of ship wreckage. Cosmetic only. */
class Debris(var x: Float, var y: Float, val vx: Float, val vy: Float, var angle: Float, val spin: Float, var life: Int)

enum class Phase { PLAYING, GAME_OVER }

/**
 * The whole game state, mutated in place by [step]. Pure Kotlin, no Android types.
 *
 * Coordinates are world units on a [width] x [height] board that wraps at the edges.
 * The same [seed] and the same inputs always give the same run.
 */
class AsteroidsWorld(
    val width: Float = WIDTH,
    val height: Float = HEIGHT,
    seed: Long = 0L,
    startLives: Int = START_LIVES,
) {
    private val random = Random(seed)

    val rocks = ArrayList<Rock>()
    val bullets = ArrayList<Bullet>()
    val debris = ArrayList<Debris>()

    var phase = Phase.PLAYING
        private set
    var score = 0
        private set
    var lives = startLives
        private set
    var wave = 0
        private set

    // Ship. Only meaningful while shipAlive.
    var shipX = width / 2
        private set
    var shipY = height / 2
        private set
    var shipVx = 0f
        private set
    var shipVy = 0f
        private set

    /** Radians. 0 points up, positive turns clockwise. */
    var shipAngle = 0f
        private set
    var shipAlive = true
        private set

    /** Steps of invulnerability left after a spawn. */
    var protection = SPAWN_PROTECTION_STEPS
        private set
    var thrusting = false
        private set

    private var respawnIn = 0
    private var nextWaveIn = 0
    private var fireCooldown = 0
    private var nextExtraLifeAt = EXTRA_LIFE_EVERY

    init {
        startWave()
    }

    /** Advances exactly one fixed step of 1/60 s. */
    fun step(input: AsteroidsInput) {
        if (phase != Phase.PLAYING) return
        moveRocks()
        moveBullets()
        moveDebris()
        if (shipAlive) moveShip(input) else tryRespawn()
        hitRocksWithBullets()
        if (shipAlive) hitShipWithRocks()
        checkWave()
    }

    // --- ship -----------------------------------------------------------------

    private fun moveShip(input: AsteroidsInput) {
        val maxTurn = TURN_RATE * DT
        val aim = input.aim
        shipAngle += if (aim != null) {
            var diff = (aim - shipAngle) % TWO_PI
            if (diff > PI.toFloat()) diff -= TWO_PI
            if (diff < -PI.toFloat()) diff += TWO_PI
            diff.coerceIn(-maxTurn, maxTurn)
        } else {
            input.rotate.coerceIn(-1f, 1f) * maxTurn
        }
        thrusting = input.thrust
        if (input.thrust) {
            shipVx += sin(shipAngle) * THRUST * DT
            shipVy -= cos(shipAngle) * THRUST * DT
        }
        shipVx *= DRAG
        shipVy *= DRAG
        val speed = hypot(shipVx, shipVy)
        if (speed > MAX_SPEED) {
            shipVx *= MAX_SPEED / speed
            shipVy *= MAX_SPEED / speed
        }
        shipX = wrap(shipX + shipVx * DT, width)
        shipY = wrap(shipY + shipVy * DT, height)
        if (protection > 0) protection--

        if (fireCooldown > 0) fireCooldown--
        if (input.fire && fireCooldown == 0 && bullets.size < MAX_BULLETS) {
            val dx = sin(shipAngle)
            val dy = -cos(shipAngle)
            bullets += Bullet(
                x = wrap(shipX + dx * SHIP_RADIUS, width),
                y = wrap(shipY + dy * SHIP_RADIUS, height),
                vx = shipVx + dx * BULLET_SPEED,
                vy = shipVy + dy * BULLET_SPEED,
                life = BULLET_LIFE_STEPS,
            )
            fireCooldown = FIRE_COOLDOWN_STEPS
        }
    }

    private fun killShip() {
        shipAlive = false
        thrusting = false
        repeat(DEBRIS_LINES) { i ->
            val a = (i / DEBRIS_LINES.toFloat()) * 2 * PI.toFloat() + random.nextFloat()
            val s = 60f + random.nextFloat() * 120f
            debris += Debris(
                shipX, shipY, shipVx * 0.3f + cos(a) * s, shipVy * 0.3f + sin(a) * s,
                random.nextFloat() * 2 * PI.toFloat(), (random.nextFloat() - 0.5f) * 8f, DEBRIS_LIFE_STEPS,
            )
        }
        lives--
        respawnIn = RESPAWN_DELAY_STEPS
        if (lives <= 0) respawnIn = -1
    }

    private fun tryRespawn() {
        if (respawnIn < 0) {
            // Out of lives: let the wreckage drift for a moment, then end.
            if (debris.isEmpty()) phase = Phase.GAME_OVER
            return
        }
        if (respawnIn > 0) { respawnIn--; return }
        // Wait for a clear patch of sky in the middle so the new ship isn't killed on arrival.
        val cx = width / 2
        val cy = height / 2
        if (rocks.any { touching(cx, cy, SAFE_RADIUS, it.x, it.y, it.size.radius) }) return
        shipX = cx; shipY = cy; shipVx = 0f; shipVy = 0f; shipAngle = 0f
        shipAlive = true
        protection = SPAWN_PROTECTION_STEPS
    }

    // --- movement -------------------------------------------------------------

    private fun moveRocks() {
        for (r in rocks) {
            r.x = wrap(r.x + r.vx * DT, width)
            r.y = wrap(r.y + r.vy * DT, height)
            r.angle += r.spin * DT
        }
    }

    private fun moveBullets() {
        val it = bullets.iterator()
        while (it.hasNext()) {
            val b = it.next()
            b.x = wrap(b.x + b.vx * DT, width)
            b.y = wrap(b.y + b.vy * DT, height)
            if (--b.life <= 0) it.remove()
        }
    }

    private fun moveDebris() {
        val it = debris.iterator()
        while (it.hasNext()) {
            val d = it.next()
            d.x += d.vx * DT
            d.y += d.vy * DT
            d.angle += d.spin * DT
            if (--d.life <= 0) it.remove()
        }
    }

    // --- collisions -----------------------------------------------------------

    /** Circle overlap that also works across the wrap seam. */
    private fun touching(ax: Float, ay: Float, ar: Float, bx: Float, by: Float, br: Float): Boolean {
        val dx = wrappedDelta(ax, bx, width)
        val dy = wrappedDelta(ay, by, height)
        val r = ar + br
        return dx * dx + dy * dy < r * r
    }

    private fun hitRocksWithBullets() {
        val bi = bullets.iterator()
        while (bi.hasNext()) {
            val b = bi.next()
            val rock = rocks.firstOrNull { touching(b.x, b.y, BULLET_RADIUS, it.x, it.y, it.size.radius) } ?: continue
            bi.remove()
            destroy(rock, award = true)
        }
    }

    private fun hitShipWithRocks() {
        if (protection > 0) return
        val rock = rocks.firstOrNull {
            touching(shipX, shipY, SHIP_RADIUS * 0.8f, it.x, it.y, it.size.radius * 0.9f)
        } ?: return
        destroy(rock, award = true)
        killShip()
    }

    private fun destroy(rock: Rock, award: Boolean) {
        rocks.remove(rock)
        if (award) addScore(rock.size.score)
        val next = rock.size.smaller ?: return
        repeat(2) { rocks += newRock(next, rock.x, rock.y) }
    }

    private fun addScore(points: Int) {
        score += points
        while (score >= nextExtraLifeAt) {
            lives++
            nextExtraLifeAt += EXTRA_LIFE_EVERY
        }
    }

    // --- waves ----------------------------------------------------------------

    private fun checkWave() {
        if (rocks.isNotEmpty()) { nextWaveIn = 0; return }
        if (nextWaveIn == 0) nextWaveIn = NEXT_WAVE_DELAY_STEPS
        if (--nextWaveIn == 0) startWave()
    }

    private fun startWave() {
        wave++
        val count = (3 + wave).coerceAtMost(MAX_LARGE_ROCKS)
        val cx = shipX
        val cy = shipY
        repeat(count) {
            // Start on an edge-ish spot, never within the safe radius of the ship.
            var x: Float
            var y: Float
            var tries = 0
            do {
                x = random.nextFloat() * width
                y = random.nextFloat() * height
            } while (touching(x, y, RockSize.LARGE.radius, cx, cy, WAVE_CLEARANCE) && ++tries < 50)
            rocks += newRock(RockSize.LARGE, x, y)
        }
    }

    private fun newRock(size: RockSize, x: Float, y: Float): Rock {
        val dir = random.nextFloat() * 2 * PI.toFloat()
        val speed = (size.minSpeed + random.nextFloat() * (size.maxSpeed - size.minSpeed)) * (1f + 0.06f * (wave - 1))
        val shape = FloatArray(ROCK_POINTS) { 0.72f + random.nextFloat() * 0.28f }
        return Rock(
            x, y, cos(dir) * speed, sin(dir) * speed, size, shape,
            angle = random.nextFloat() * 2 * PI.toFloat(),
            spin = (random.nextFloat() - 0.5f) * 1.2f,
        )
    }

    companion object {
        private const val TWO_PI = 2 * PI.toFloat()
        const val WIDTH = 1000f
        const val HEIGHT = 2000f
        const val START_LIVES = 3

        const val DT = 1f / 60f
        const val SHIP_RADIUS = 34f
        const val TURN_RATE = 4.6f
        const val THRUST = 560f
        const val DRAG = 0.9935f
        const val MAX_SPEED = 720f

        const val BULLET_SPEED = 900f
        const val BULLET_RADIUS = 4f
        const val BULLET_LIFE_STEPS = 54 // 0.9 s, about 810 units of travel
        const val MAX_BULLETS = 4
        const val FIRE_COOLDOWN_STEPS = 10

        const val EXTRA_LIFE_EVERY = 10_000
        const val SPAWN_PROTECTION_STEPS = 150
        const val RESPAWN_DELAY_STEPS = 90
        const val SAFE_RADIUS = 160f
        const val NEXT_WAVE_DELAY_STEPS = 90
        const val WAVE_CLEARANCE = 300f
        const val MAX_LARGE_ROCKS = 9
        const val ROCK_POINTS = 9
        const val DEBRIS_LINES = 6
        const val DEBRIS_LIFE_STEPS = 80
    }
}
