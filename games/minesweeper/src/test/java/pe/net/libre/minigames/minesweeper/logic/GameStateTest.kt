package pe.net.libre.minigames.minesweeper.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GameStateTest {
    private fun GameState.mines() = (0 until rows * cols).filter { isMine(it) }
    private fun GameState.neighbors(i: Int) = buildList {
        for (dr in -1..1) for (dc in -1..1) {
            val r = i / cols + dr
            val c = i % cols + dc
            if ((dr != 0 || dc != 0) && r in 0 until rows && c in 0 until cols) add(r * cols + c)
        }
    }

    @Test
    fun firstTapIsSafeAndOpensAnAreaOnEverySeed() {
        for (difficulty in Difficulty.entries) for (seed in 0L until 200L) {
            for (tap in listOf(0, difficulty.cells / 2, difficulty.cells - 1)) {
                val game = GameState.new(difficulty, seed).reveal(tap)
                assertFalse("$difficulty seed $seed tap $tap", game.isMine(tap))
                assertEquals(difficulty.mines, game.mines().size)
                assertEquals(0, game.adjacentMines(tap))
                assertTrue(game.openCount > 1)
                assertEquals(Status.PLAYING, game.status)
            }
        }
    }

    @Test
    fun sameSeedAndTapGiveTheSameBoard() {
        val a = GameState.new(Difficulty.MEDIUM, 42).reveal(100)
        val b = GameState.new(Difficulty.MEDIUM, 42).reveal(100)
        assertEquals(a.mines(), b.mines())
    }

    @Test
    fun floodFillOpensExactlyTheZeroRegionAndItsBorder() {
        val game = GameState.new(Difficulty.HARD, 7).reveal(0)
        val open = (0 until game.rows * game.cols).filter { game.isOpen(it) }.toSet()
        // Every open zero has all its neighbors open, and every open cell is reachable from the tap through zeros.
        val reachable = mutableSetOf<Int>()
        val queue = ArrayDeque(listOf(0))
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            if (!reachable.add(cell)) continue
            if (game.adjacentMines(cell) == 0) queue.addAll(game.neighbors(cell))
        }
        assertEquals(reachable, open)
    }

    @Test
    fun openingAHugeEmptyBoardDoesNotOverflowTheStack() {
        // No mine can sit within the first tap's neighborhood, so this region is large on a sparse board.
        val game = GameState.new(Difficulty.HARD, 1).reveal(Difficulty.HARD.cells / 2)
        assertTrue(game.openCount > 9)
    }

    @Test
    fun hittingAMineLosesAndMarksIt() {
        val safe = GameState.new(Difficulty.EASY, 3).reveal(0)
        val mine = safe.mines().first()
        val lost = safe.reveal(mine)
        assertEquals(Status.LOST, lost.status)
        assertEquals(mine, lost.exploded)
        assertTrue(lost.isOver)
        // Nothing moves after the game ends.
        assertSame(lost, lost.reveal(1))
        assertSame(lost, lost.toggleFlag(1))
    }

    @Test
    fun openingEverySafeCellWins() {
        var game = GameState.new(Difficulty.EASY, 9).reveal(40)
        for (cell in 0 until game.rows * game.cols) if (!game.isMine(cell)) game = game.reveal(cell)
        assertEquals(Status.WON, game.status)
        assertEquals(Difficulty.EASY.safeCells, game.openCount)
        assertEquals(0, game.minesLeft)
        assertTrue(game.mines().all { game.isFlagged(it) })
    }

    @Test
    fun flaggedCellsAreProtectedFromReveal() {
        val game = GameState.new(Difficulty.EASY, 3).reveal(0)
        val mine = game.mines().first()
        val flagged = game.toggleFlag(mine)
        assertEquals(Difficulty.EASY.mines - 1, flagged.minesLeft)
        assertSame(flagged, flagged.reveal(mine))
        assertFalse(flagged.toggleFlag(mine).isFlagged(mine))
    }

    @Test
    fun openCellsCannotBeFlagged() {
        val game = GameState.new(Difficulty.EASY, 3).reveal(0)
        assertSame(game, game.toggleFlag(0))
    }

    @Test
    fun chordOpensNeighborsWhenFlagsMatch() {
        val start = GameState.new(Difficulty.EASY, 11).reveal(40)
        val number = (0 until start.rows * start.cols).first { start.isOpen(it) && start.adjacentMines(it) > 0 && start.neighbors(it).any { n -> !start.isOpen(n) } }
        var game = start
        start.neighbors(number).filter { start.isMine(it) }.forEach { game = game.toggleFlag(it) }
        val chorded = game.reveal(number)
        assertTrue(start.neighbors(number).filter { !start.isMine(it) }.all { chorded.isOpen(it) })
        assertTrue(chorded.status == Status.PLAYING || chorded.status == Status.WON)
    }

    @Test
    fun chordWithTooFewFlagsDoesNothing() {
        val start = GameState.new(Difficulty.EASY, 11).reveal(40)
        val number = (0 until start.rows * start.cols).first { start.isOpen(it) && start.adjacentMines(it) > 0 }
        assertSame(start, start.reveal(number))
    }

    @Test
    fun chordWithAWrongFlagHitsAMine() {
        val start = GameState.new(Difficulty.EASY, 11).reveal(40)
        val number = (0 until start.rows * start.cols).first {
            start.isOpen(it) && start.adjacentMines(it) == 1 && start.neighbors(it).any { n -> !start.isOpen(n) && !start.isMine(n) }
        }
        val wrong = start.neighbors(number).first { !start.isOpen(it) && !start.isMine(it) }
        val lost = start.toggleFlag(wrong).reveal(number)
        assertEquals(Status.LOST, lost.status)
    }

    @Test
    fun timeAdvancesOnlyWhilePlaying() {
        val ready = GameState.new(Difficulty.EASY, 1)
        assertSame(ready, ready.tick(500))
        val playing = ready.reveal(40).tick(500).tick(250)
        assertEquals(750, playing.elapsedMillis)
        val lost = playing.reveal(playing.mines().first())
        assertSame(lost, lost.tick(500))
    }

    @Test
    fun flaggingBeforeTheFirstTapDoesNotStartTheClock() {
        val game = GameState.new(Difficulty.EASY, 1).toggleFlag(5)
        assertEquals(Status.READY, game.status)
        assertEquals(9, game.minesLeft)
    }
}
