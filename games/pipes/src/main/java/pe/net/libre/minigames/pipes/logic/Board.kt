package pe.net.libre.minigames.pipes.logic

/** A grid of tiles, row by row. Immutable: a turn returns a new board. */
data class Board(val rows: Int, val cols: Int, val tiles: List<Tile>) {
    init {
        require(tiles.size == rows * cols) { "expected ${rows * cols} tiles, got ${tiles.size}" }
    }

    val size: Int get() = tiles.size

    fun row(index: Int) = index / cols
    fun col(index: Int) = index % cols
    fun index(row: Int, col: Int) = row * cols + col

    /** Index of the cell next to [index] in [dir], or null at the edge. */
    fun neighbor(index: Int, dir: Dir): Int? {
        val r = row(index) + dir.dr
        val c = col(index) + dir.dc
        return if (r in 0 until rows && c in 0 until cols) index(r, c) else null
    }

    fun rotate(index: Int, quarters: Int = 1): Board {
        val t = tiles[index]
        if (!t.kind.rotatable) return this
        return copy(tiles = tiles.toMutableList().also { it[index] = t.rotated(quarters) })
    }

    /** Houses in reading order. */
    val houses: List<Int> get() = tiles.indices.filter { tiles[it].kind == Kind.HOUSE }
    val sources: List<Int> get() = tiles.indices.filter { tiles[it].kind == Kind.SOURCE }
}
