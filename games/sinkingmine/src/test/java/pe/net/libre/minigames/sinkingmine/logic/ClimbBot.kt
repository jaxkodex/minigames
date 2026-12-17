package pe.net.libre.minigames.sinkingmine.logic

/**
 * A simple player for tests. It heads for the lowest path slab above its feet, jumps whenever it
 * stands on something, holds the jump while rising and steers toward the middle of the target.
 */
class ClimbBot {
    val input = MineInput()

    private var goal: Platform? = null

    fun act(w: SinkingMineWorld) {
        // Pick a slab on the ground and keep it through the jump, or the bot aims past the one it
        // is about to land on.
        val held = goal
        if (w.onGround || held == null || !held.solid) {
            goal = w.platforms.filter { it.onPath && it.solid && it.y > w.y + MIN_RISE }.minByOrNull { it.y }
        }
        val target = goal
        val dx = if (target == null) 0f else target.x + target.width / 2f - w.x
        input.left = dx < -DEAD_ZONE
        input.right = dx > DEAD_ZONE
        // A press must be a fresh edge, so on the ground the button goes down and up in turn.
        input.jump = if (w.onGround) !input.jump else w.vy > 0f
    }

    /** Steps [world] until it ends or [maxSteps] pass, calling [each] after every step. */
    fun play(world: SinkingMineWorld, maxSteps: Int, each: (SinkingMineWorld) -> Unit = {}) {
        repeat(maxSteps) {
            if (world.phase != Phase.PLAYING) return
            act(world)
            world.step(input)
            each(world)
        }
    }

    companion object {
        private const val MIN_RISE = 30f
        private const val DEAD_ZONE = 12f
    }
}
