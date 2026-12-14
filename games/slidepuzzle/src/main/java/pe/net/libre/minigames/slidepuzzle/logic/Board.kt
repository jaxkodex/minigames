package pe.net.libre.minigames.slidepuzzle.logic

import kotlin.math.abs

/**
 * Immutable sliding-puzzle board of [width] columns by [height] rows.
 *
 * Cells are row-major. Value 0 is the blank; 1 until width*height are numbered tiles.
 * Solved means 1, 2, ..., n-1 followed by the blank in the bottom-right cell.
 *
 * Construct boards with [solved], [of], or a [PuzzleGenerator].
 */
class Board private constructor(
    val width: Int,
    val height: Int,
    private val cells: IntArray,
) {

    init {
        require(width >= 2 && height >= 2) { "board must be at least 2x2, got ${width}x$height" }
        require(cells.size == width * height) {
            "expected ${width * height} cells, got ${cells.size}"
        }
    }

    val cellCount: Int get() = cells.size

    val tiles: List<Int> get() = cells.asList()

    val blankIndex: Int = cells.indexOf(BLANK)

    val isSolved: Boolean
        get() {
            for (i in 0 until cells.size - 1) if (cells[i] != i + 1) return false
            return cells.last() == BLANK
        }

    operator fun get(index: Int): Int = cells[index]

    fun rowOf(index: Int): Int = index / width
    fun colOf(index: Int): Int = index % width
    fun indexOf(row: Int, col: Int): Int = row * width + col

    /**
     * A tile can move if it shares a row or column with the blank.
     * Tapping a tile two cells away slides both tiles between it and the blank.
     */
    fun canMove(index: Int): Boolean {
        if (index !in cells.indices || index == blankIndex) return false
        return rowOf(index) == rowOf(blankIndex) || colOf(index) == colOf(blankIndex)
    }

    /** Number of tiles a tap on [index] would slide, or 0 if it can't move. */
    fun tilesMovedBy(index: Int): Int = when {
        !canMove(index) -> 0
        rowOf(index) == rowOf(blankIndex) -> abs(colOf(index) - colOf(blankIndex))
        else -> abs(rowOf(index) - rowOf(blankIndex))
    }

    /** Slides the tile at [index], and any between it and the blank, toward the blank. */
    fun move(index: Int): Board {
        if (!canMove(index)) return this
        val step = when {
            rowOf(index) == rowOf(blankIndex) -> if (index < blankIndex) 1 else -1
            else -> if (index < blankIndex) width else -width
        }
        val next = cells.copyOf()
        var hole = blankIndex
        while (hole != index) {
            val from = hole - step
            next[hole] = next[from]
            hole = from
        }
        next[index] = BLANK
        return Board(width, height, next)
    }

    /**
     * Index of the tile that a swipe in [direction] would move into the blank,
     * or -1 if there is none. Swiping LEFT moves the tile right of the blank, and so on.
     */
    fun swipeTarget(direction: Direction): Int {
        val r = rowOf(blankIndex)
        val c = colOf(blankIndex)
        return when (direction) {
            Direction.LEFT -> if (c < width - 1) blankIndex + 1 else -1
            Direction.RIGHT -> if (c > 0) blankIndex - 1 else -1
            Direction.UP -> if (r < height - 1) blankIndex + width else -1
            Direction.DOWN -> if (r > 0) blankIndex - width else -1
        }
    }

    fun swipe(direction: Direction): Board {
        val target = swipeTarget(direction)
        return if (target >= 0) move(target) else this
    }

    /** All boards reachable in one single-tile move. Used by solvers and random-walk generators. */
    fun neighbors(): List<Board> =
        Direction.entries.mapNotNull { dir ->
            val target = swipeTarget(dir)
            if (target >= 0) move(target) else null
        }

    fun toIntArray(): IntArray = cells.copyOf()

    override fun equals(other: Any?): Boolean =
        other is Board &&
            other.width == width &&
            other.height == height &&
            other.cells.contentEquals(cells)

    override fun hashCode(): Int = (31 * width + height) * 31 + cells.contentHashCode()

    override fun toString(): String =
        cells.toList().chunked(width).joinToString("\n") { row ->
            row.joinToString(" ") { if (it == BLANK) " ." else "%2d".format(it) }
        }

    companion object {
        const val BLANK = 0

        fun solved(width: Int, height: Int): Board {
            val n = width * height
            return Board(width, height, IntArray(n) { if (it == n - 1) BLANK else it + 1 })
        }

        /** Builds a board from row-major [tiles]. Throws if they aren't a permutation of 0 until n. */
        fun of(width: Int, height: Int, tiles: IntArray): Board {
            val expected = IntArray(width * height) { it }
            require(tiles.sortedArray().contentEquals(expected)) {
                "tiles must be a permutation of 0 until ${width * height}"
            }
            return Board(width, height, tiles.copyOf())
        }

        /**
         * Solvability for a single blank and the target "1..n-1, blank bottom-right".
         *
         * - Odd width: inversions must be even.
         * - Even width: inversions + blank's row counted from the bottom (1-based) must be odd.
         *
         * Height doesn't affect the rule. A vertical move jumps a tile over width-1 others,
         * which flips inversion parity only when width is even.
         */
        fun isSolvable(width: Int, height: Int, tiles: IntArray): Boolean {
            require(tiles.size == width * height)
            val numbers = tiles.filter { it != BLANK }
            var inversions = 0
            for (i in numbers.indices) {
                for (j in i + 1 until numbers.size) {
                    if (numbers[i] > numbers[j]) inversions++
                }
            }
            return if (width % 2 == 1) {
                inversions % 2 == 0
            } else {
                val blankRowFromBottom = height - tiles.indexOf(BLANK) / width
                (inversions + blankRowFromBottom) % 2 == 1
            }
        }
    }
}

enum class Direction { UP, DOWN, LEFT, RIGHT }
