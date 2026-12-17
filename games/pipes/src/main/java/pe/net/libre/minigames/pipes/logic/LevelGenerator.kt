package pe.net.libre.minigames.pipes.logic

import kotlin.random.Random

/**
 * Builds a level by growing a tree of pipes from one source, so a solution always exists.
 * Supply is a multiple of 8 so that a few equal splits still give whole numbers.
 */
object LevelGenerator {

    fun generate(seed: Long, size: Int): Level {
        var attempt = 0
        while (true) {
            val rnd = Random(seed * 31 + attempt)
            val solution = Grower(size, rnd).grow()
            val start = solution?.let { scramble(it, rnd) }
            if (solution != null && start != null) return Level(seed, start, solution, par(start, solution))
            attempt++
        }
    }

    private fun par(start: Board, solution: Board): Int =
        solution.flow().passes.keys.sumOf { start.tiles[it].tapsTo(solution.tiles[it]) }

    /** Random turns for every rotatable tile, decoys included. Null if the result is already solved. */
    private fun scramble(solution: Board, rnd: Random): Board? {
        val tiles = solution.tiles.map { t ->
            if (t.kind.rotatable && t.kind.symmetry > 1) t.rotated(rnd.nextInt(t.kind.symmetry)) else t
        }
        return Board(solution.rows, solution.cols, tiles).takeUnless { it.isSolved() }
    }
}

private val DECOYS = listOf(Kind.STRAIGHT, Kind.CORNER, Kind.CORNER, Kind.TEE, Kind.CAP, Kind.STRAIGHT)
private val SUPPLIES = listOf(8, 8, 16)
private const val EMPTY_PERCENT = 55

private class Grower(private val n: Int, private val rnd: Random) {
    /** Null = free. A placed EMPTY tile only reserves the cell for a walk that has not arrived yet. */
    private val grid = arrayOfNulls<Tile>(n * n)
    private var houses = 0
    private val wantHouses = if (n <= 5) 2 else if (n <= 7) 3 else 4

    private fun at(r: Int, c: Int) = r * n + c
    private fun free(r: Int, c: Int) = r in 0 until n && c in 0 until n && grid[at(r, c)] == null
    private fun reserve(r: Int, c: Int) { grid[at(r, c)] = Tile(Kind.EMPTY) }

    fun grow(): Board? {
        val supply = SUPPLIES[rnd.nextInt(SUPPLIES.size)]
        val row = rnd.nextInt(n)
        grid[at(row, 0)] = Tile(Kind.SOURCE, rot = 0, amount = supply)
        reserve(row, 1)
        walk(row, 1, Dir.W, supply, 0)
        return if (houses >= 2) finish() else null
    }

    /** Lays the tile at (r, c), which the caller has reserved. [from] is the arm that points back. */
    private fun walk(r: Int, c: Int, from: Dir, amount: Int, depth: Int) {
        val options = Dir.entries.filter { it != from && free(r + it.dr, c + it.dc) }.shuffled(rnd)
        val wantsHouse = depth >= 2 && houses < wantHouses - 1 && rnd.nextInt(5) == 0
        val canSplit = amount % 2 == 0 && options.size >= 2 && depth >= 1
        when {
            options.isEmpty() || wantsHouse -> placeHouse(r, c, from, amount)
            canSplit && houses < wantHouses - 1 && rnd.nextInt(3) != 0 -> split(r, c, from, amount, depth, options)
            else -> extend(r, c, from, amount, depth, options)
        }
    }

    private fun placeHouse(r: Int, c: Int, from: Dir, amount: Int) {
        grid[at(r, c)] = Tile(Kind.HOUSE, rot = Math.floorMod(from.ordinal - Dir.W.ordinal, 4), amount = amount)
        houses++
    }

    private fun split(r: Int, c: Int, from: Dir, amount: Int, depth: Int, options: List<Dir>) {
        val (a, b) = options
        grid[at(r, c)] = teeFor(setOf(from, a, b))
        for (d in listOf(a, b)) reserve(r + d.dr, c + d.dc)
        for (d in listOf(a, b)) walk(r + d.dr, c + d.dc, d.opposite, amount / 2, depth + 1)
    }

    private fun extend(r: Int, c: Int, from: Dir, amount: Int, depth: Int, options: List<Dir>) {
        val straight = options.firstOrNull { it == from.opposite }
        val out = if (straight != null && rnd.nextInt(3) != 0) straight else options.first()
        grid[at(r, c)] = pipeFor(from, out)
        reserve(r + out.dr, c + out.dc)
        walk(r + out.dr, c + out.dc, out.opposite, amount, depth + 1)
    }

    /** Fills the rest with decoys and checks the solution works. */
    private fun finish(): Board? {
        val tiles = grid.map { t ->
            when {
                t != null && t.kind != Kind.EMPTY -> t
                rnd.nextInt(100) < EMPTY_PERCENT -> Tile(Kind.EMPTY)
                else -> Tile(DECOYS[rnd.nextInt(DECOYS.size)], rot = rnd.nextInt(4))
            }
        }
        return Board(n, n, tiles).takeIf { it.isSolved() && it.flow().leaks.isEmpty() }
    }

    /** The pipe whose arms are exactly [a] and [b]. */
    private fun pipeFor(a: Dir, b: Dir): Tile =
        findTile(setOf(a, b), listOf(Kind.STRAIGHT, Kind.CORNER))

    private fun teeFor(arms: Set<Dir>): Tile = findTile(arms, listOf(Kind.TEE))

    private fun findTile(arms: Set<Dir>, kinds: List<Kind>): Tile =
        kinds.flatMap { k -> (0..3).map { Tile(k, it) } }.first { it.arms == arms }
}
