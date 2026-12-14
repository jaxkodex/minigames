package pe.net.libre.minigames.slidepuzzle.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GameStateTest {
    private val spec = PuzzleSpec.square(3, 0)

    /** 1 2 3 / 4 5 6 / 7 _ 8, one slide from solved. */
    private fun almostSolved(): GameState {
        val board = Board.of(3, 3, intArrayOf(1, 2, 3, 4, 5, 6, 7, 0, 8))
        return GameState(spec, board)
    }

    /** Blank in the center: 1 2 3 / 4 _ 5 / 7 8 6. */
    private fun scrambled() = GameState(
        spec, Board.of(3, 3, intArrayOf(1, 2, 3, 4, 0, 5, 7, 8, 6)),
    )

    @Test
    fun tapSlidesTileAndCountsOneMove() {
        val s = scrambled().tap(5) // tile 5, right of blank
        assertEquals(listOf(1, 2, 3, 4, 5, 0, 7, 8, 6), s.board.tiles)
        assertEquals(1, s.moves)
        assertTrue(s.started)
    }

    @Test
    fun tapTwoAwayCountsEveryTile() {
        val start = GameState(spec, Board.of(3, 3, intArrayOf(0, 2, 3, 1, 4, 5, 7, 8, 6)))
        val s = start.tap(2) // tiles 2 and 3 slide left
        assertEquals(listOf(2, 3, 0, 1, 4, 5, 7, 8, 6), s.board.tiles)
        assertEquals(2, s.moves)
    }

    @Test
    fun tapOnUnmovableTileDoesNothing() {
        val start = scrambled()
        assertSame(start, start.tap(0))
        assertSame(start, start.tap(4)) // the blank itself
        assertEquals(0, start.moves)
        assertFalse(start.started)
    }

    @Test
    fun swipeMovesTileNextToBlank() {
        val s = scrambled().swipe(Direction.LEFT) // tile right of blank moves left
        assertEquals(listOf(1, 2, 3, 4, 5, 0, 7, 8, 6), s.board.tiles)
        assertEquals(1, s.moves)
        val down = scrambled().swipe(Direction.DOWN) // tile above blank moves down
        assertEquals(listOf(1, 0, 3, 4, 2, 5, 7, 8, 6), down.board.tiles)
    }

    @Test
    fun swipeIntoWallDoesNothing() {
        val corner = GameState(spec, Board.of(3, 3, intArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 0)))
        assertSame(corner.board, corner.board.swipe(Direction.LEFT))
        assertSame(corner, corner.swipe(Direction.LEFT))
        assertSame(corner, corner.swipe(Direction.UP))
        assertEquals(-1, corner.board.swipeTarget(Direction.LEFT))
        assertEquals(-1, corner.board.swipeTarget(Direction.UP))
    }

    @Test
    fun finalMoveWins() {
        val s = almostSolved().tap(8)
        assertTrue(s.board.isSolved)
        assertTrue(s.isWon)
        assertEquals(1, s.moves)
    }

    @Test
    fun noMovesAfterWin() {
        val won = almostSolved().tap(8)
        assertSame(won, won.tap(5))
        assertSame(won, won.swipe(Direction.DOWN))
        assertSame(won, won.tap(8))
        assertEquals(1, won.moves)
    }

    @Test
    fun timerOnlyRunsAfterFirstMoveAndStopsOnWin() {
        val fresh = scrambled()
        assertEquals(0L, fresh.tick(1000).elapsedMillis)
        val running = fresh.tap(5).tick(1500)
        assertEquals(1500L, running.elapsedMillis)
        val won = almostSolved().tap(8)
        assertEquals(0L, won.tick(1000).elapsedMillis)
    }

    @Test
    fun restartResetsCountersAndKeepsBoard() {
        val played = GameState.new(spec).let { g -> g.tap(g.board.tiles.indices.first { g.board.canMove(it) }).tick(900) }
        val again = played.restart()
        assertEquals(0, again.moves)
        assertEquals(0L, again.elapsedMillis)
        assertFalse(again.started)
        assertEquals(GameState.new(spec).board, again.board)
    }
}
