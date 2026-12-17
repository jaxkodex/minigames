package pe.net.libre.minigames.pipes.logic

/** Water entering one cell from [from], leaving through [outs]. */
data class Pass(
    val from: Dir,
    val outs: List<Dir>,
    val amount: Double,
    /** Steps from the source. Drives the stagger of the flow animation. */
    val depth: Int,
    /** True when this branch does not carry enough water to satisfy the house it ends at. */
    val starved: Boolean = false,
    /** The water came out of a split one step earlier. The board prints its share here. */
    val afterSplit: Boolean = false,
)

data class Leak(val index: Int, val dir: Dir)

data class Flow(
    val passes: Map<Int, List<Pass>>,
    /** Water received per house cell index. */
    val received: Map<Int, Double>,
    val leaks: List<Leak>,
    val lost: Double,
    val maxDepth: Int,
) {
    fun received(index: Int): Double = received[index] ?: 0.0
}

private const val EPS = 1e-9

/**
 * Pushes water from every source. At a branch the water divides equally between the
 * arms it can leave through. A cross lets water pass straight through in both axes.
 * Loops end because each (cell, entry side) is visited once.
 */
fun Board.flow(): Flow = Solver(this).run()

/** True when every house gets what it needs. */
fun Board.isSolved(): Boolean {
    val f = flow()
    val houses = tiles.indices.filter { tiles[it].kind == Kind.HOUSE }
    return houses.isNotEmpty() && houses.all { f.received(it) >= tiles[it].amount - EPS }
}

private class Solver(private val board: Board) {
    private class Node(val index: Int, val from: Dir, val amount: Double, val depth: Int, val parent: Node?) {
        lateinit var pass: Pass
    }

    private val queue = ArrayDeque<Node>()
    private val seen = HashSet<Int>()
    private val finished = mutableListOf<Node>()
    private val received = HashMap<Int, Double>()
    private val leaks = mutableListOf<Leak>()
    private var lost = 0.0

    fun run(): Flow {
        board.sources.forEach(::emit)
        while (queue.isNotEmpty()) visit(queue.removeFirst())
        return build()
    }

    private fun accepts(index: Int?, side: Dir) = index != null && side in board.tiles[index].arms

    private fun leak(index: Int, dir: Dir, amount: Double) {
        leaks += Leak(index, dir)
        lost += amount
    }

    private fun emit(source: Int) {
        val tile = board.tiles[source]
        val out = tile.arms.single()
        val next = board.neighbor(source, out)
        if (accepts(next, out.opposite)) {
            queue.add(Node(next!!, out.opposite, tile.amount.toDouble(), 1, null))
        } else {
            leak(source, out, tile.amount.toDouble())
        }
    }

    private fun outsOf(n: Node): List<Dir> {
        val tile = board.tiles[n.index]
        return when (tile.kind) {
            Kind.HOUSE -> emptyList()
            Kind.CROSS -> listOf(n.from.opposite)
            else -> tile.arms.filter { it != n.from }.sortedBy { it.ordinal }
        }
    }

    private fun visit(n: Node) {
        if (!seen.add(n.index * 4 + n.from.ordinal)) return
        val outs = outsOf(n)
        val split = (n.parent?.pass?.outs?.size ?: 0) > 1
        n.pass = Pass(n.from, outs, n.amount, n.depth, afterSplit = split)
        finished += n
        if (board.tiles[n.index].kind == Kind.HOUSE) {
            received[n.index] = (received[n.index] ?: 0.0) + n.amount
        } else {
            spread(n, outs)
        }
    }

    private fun spread(n: Node, outs: List<Dir>) {
        if (outs.isEmpty()) return
        val share = n.amount / outs.size
        for (d in outs) {
            val next = board.neighbor(n.index, d)
            when {
                accepts(next, d.opposite) -> queue.add(Node(next!!, d.opposite, share, n.depth + 1, n))
                next == null || board.tiles[next].kind != Kind.SOURCE -> leak(n.index, d, share)
            }
        }
    }

    /** Every node on a route to a house that stays short of its demand. */
    private fun starvedNodes(): Set<Node> {
        val starved = HashSet<Node>()
        for (n in finished) {
            val t = board.tiles[n.index]
            val got = received[n.index] ?: 0.0
            if (t.kind != Kind.HOUSE || got <= EPS || got >= t.amount - EPS) continue
            generateSequence(n) { it.parent }.forEach { starved += it }
        }
        return starved
    }

    private fun build(): Flow {
        val starved = starvedNodes()
        val passes = finished.groupBy { it.index }.mapValues { (_, nodes) ->
            nodes.map { it.pass.copy(starved = it in starved) }
        }
        return Flow(passes, received, leaks, lost, finished.maxOfOrNull { it.depth } ?: 0)
    }
}
