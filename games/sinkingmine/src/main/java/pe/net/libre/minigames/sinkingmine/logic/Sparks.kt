package pe.net.libre.minigames.sinkingmine.logic

import kotlin.random.Random

/** Cosmetic particles with their own random stream, so they never change how a run plays. */
class Sparks(seed: Long) : Iterable<Spark> {
    private val random = Random(seed)
    private val items = ArrayList<Spark>()

    val size: Int get() = items.size

    override fun iterator(): Iterator<Spark> = items.iterator()

    fun add(kind: SparkKind, px: Float, py: Float) {
        if (items.size >= MAX) return
        val life = 14 + random.nextInt(14)
        val vxs = (random.nextFloat() - 0.5f) * 220f
        val vys = when (kind) {
            SparkKind.DASH -> 0f
            SparkKind.FLIP -> 0f
            SparkKind.DUST -> 20f + random.nextFloat() * 90f
            else -> 60f + random.nextFloat() * 260f
        }
        val still = kind == SparkKind.DASH || kind == SparkKind.FLIP
        val x = px + (random.nextFloat() - 0.5f) * 20f
        items += Spark(x, py, if (still) 0f else vxs, vys, life, life, kind)
    }

    fun step(dt: Float, gravity: Float) {
        val it = items.iterator()
        while (it.hasNext()) {
            val s = it.next()
            s.x += s.vx * dt
            s.y += s.vy * dt
            if (s.kind == SparkKind.SPLASH) s.vy -= gravity * 0.4f * dt
            if (--s.life <= 0) it.remove()
        }
    }

    companion object {
        const val MAX = 160
    }
}
