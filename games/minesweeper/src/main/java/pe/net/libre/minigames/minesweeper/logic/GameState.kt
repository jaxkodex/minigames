package pe.net.libre.minigames.minesweeper.logic

import kotlin.random.Random

enum class Status { READY, PLAYING, WON, LOST }

/**
 * One Minesweeper game. Immutable: every move returns a new state, or this one if nothing changed.
 *
 * Cells are indexed row by row, `row * cols + col`. Mines are placed on the first reveal,
 * so the first tap is never a mine and always opens an area. [seed] makes the layout reproducible.
 */
class GameState private constructor(
    val difficulty: Difficulty,
    val seed: Long,
    /** Null until the first reveal. */
    private val mineMap: BooleanArray?,
    private val counts: IntArray,
    private val openMap: BooleanArray,
    private val flagMap: BooleanArray,
    val status: Status,
    val elapsedMillis: Long,
    /** The mine the player hit, or -1. */
    val exploded: Int,
) {
    val rows: Int get() = difficulty.rows
    val cols: Int get() = difficulty.cols

    val isOver: Boolean get() = status == Status.WON || status == Status.LOST

    fun isOpen(index: Int): Boolean = openMap[index]
    fun isFlagged(index: Int): Boolean = flagMap[index]

    /** Always false before the first reveal, because no mines exist yet. */
    fun isMine(index: Int): Boolean = mineMap?.get(index) == true

    /** Mines around an open cell. */
    fun adjacentMines(index: Int): Int = counts[index]

    val flagCount: Int get() = flagMap.count { it }
    val minesLeft: Int get() = difficulty.mines - flagCount
    val openCount: Int get() = openMap.count { it }

    /** Reveals a closed cell. On an open number with enough flags around it, reveals the rest of its neighbors. */
    fun reveal(index: Int): GameState {
        if (isOver || flagMap[index]) return this
        if (openMap[index]) return chord(index)
        val placed = if (mineMap == null) withMines(index) else this
        return placed.openFrom(listOf(index))
    }

    /** Puts a flag on a closed cell, or takes it off. */
    fun toggleFlag(index: Int): GameState {
        if (isOver || openMap[index]) return this
        val flags = flagMap.copyOf().also { it[index] = !it[index] }
        return copy(flagMap = flags)
    }

    /** Adds play time. Time passes only while a game is in progress. */
    fun tick(deltaMillis: Long): GameState =
        if (status == Status.PLAYING && deltaMillis > 0) copy(elapsedMillis = elapsedMillis + deltaMillis) else this

    private fun chord(index: Int): GameState {
        if (counts[index] == 0) return this
        var flags = 0
        forEachNeighbor(index) { if (flagMap[it]) flags++ }
        if (flags != counts[index]) return this
        val targets = buildList { forEachNeighbor(index) { if (!openMap[it] && !flagMap[it]) add(it) } }
        return if (targets.isEmpty()) this else openFrom(targets)
    }

    /** Opens [starts] and floods outward from every zero. Iterative, so a big empty area can't overflow the stack. */
    private fun openFrom(starts: List<Int>): GameState {
        val mines = mineMap ?: return this
        val open = openMap.copyOf()
        val stack = ArrayDeque(starts)
        var hit = -1
        while (stack.isNotEmpty()) {
            val cell = stack.removeLast()
            if (open[cell] || flagMap[cell]) continue
            open[cell] = true
            if (mines[cell]) {
                if (hit < 0) hit = cell
                continue
            }
            if (counts[cell] == 0) forEachNeighbor(cell) { if (!open[it]) stack.addLast(it) }
        }
        if (hit >= 0) return copy(openMap = open, status = Status.LOST, exploded = hit)
        val won = open.count { it } == difficulty.safeCells
        // A win flags every mine, so the mines-left counter ends at zero.
        return if (won) copy(openMap = open, flagMap = mines.copyOf(), status = Status.WON)
        else copy(openMap = open, status = Status.PLAYING)
    }

    private fun withMines(firstTap: Int): GameState {
        val keepClear = BooleanArray(difficulty.cells)
        keepClear[firstTap] = true
        forEachNeighbor(firstTap) { keepClear[it] = true }
        val chosen = (0 until difficulty.cells)
            .filter { !keepClear[it] }
            .shuffled(Random(seed))
            .take(difficulty.mines)
        val mines = BooleanArray(difficulty.cells).also { m -> chosen.forEach { m[it] = true } }
        val newCounts = IntArray(difficulty.cells)
        for (cell in 0 until difficulty.cells) {
            var n = 0
            forEachNeighbor(cell) { if (mines[it]) n++ }
            newCounts[cell] = n
        }
        return copy(mineMap = mines, counts = newCounts)
    }

    private inline fun forEachNeighbor(index: Int, action: (Int) -> Unit) {
        val row = index / cols
        val col = index % cols
        for (dr in -1..1) for (dc in -1..1) {
            if (dr == 0 && dc == 0) continue
            val r = row + dr
            val c = col + dc
            if (r in 0 until rows && c in 0 until cols) action(r * cols + c)
        }
    }

    private fun copy(
        mineMap: BooleanArray? = this.mineMap,
        counts: IntArray = this.counts,
        openMap: BooleanArray = this.openMap,
        flagMap: BooleanArray = this.flagMap,
        status: Status = this.status,
        elapsedMillis: Long = this.elapsedMillis,
        exploded: Int = this.exploded,
    ) = GameState(difficulty, seed, mineMap, counts, openMap, flagMap, status, elapsedMillis, exploded)

    companion object {
        fun new(difficulty: Difficulty, seed: Long): GameState = GameState(
            difficulty, seed, null,
            IntArray(difficulty.cells), BooleanArray(difficulty.cells), BooleanArray(difficulty.cells),
            Status.READY, 0L, -1,
        )
    }
}
