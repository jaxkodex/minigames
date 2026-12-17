package pe.net.libre.minigames.pipes.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowTest {
    private val e = Tile(Kind.EMPTY)

    @Test
    fun tileArmsFollowRotation() {
        assertEquals(setOf(Dir.S, Dir.E), Tile(Kind.CORNER, 0).arms)
        assertEquals(setOf(Dir.W, Dir.S), Tile(Kind.CORNER, 1).arms)
        assertEquals(setOf(Dir.N, Dir.S), Tile(Kind.STRAIGHT, 1).arms)
    }

    @Test
    fun straightRunDeliversAllWater() {
        val b = Board(1, 3, listOf(Tile(Kind.SOURCE, amount = 6), Tile(Kind.STRAIGHT), Tile(Kind.HOUSE, amount = 6)))
        val f = b.flow()
        assertEquals(6.0, f.received(2), 1e-9)
        assertTrue(b.isSolved())
        assertTrue(f.leaks.isEmpty())
    }

    @Test
    fun waterStopsAtWrongRotationAndLeaks() {
        val b = Board(1, 3, listOf(Tile(Kind.SOURCE, amount = 6), Tile(Kind.STRAIGHT, 1), Tile(Kind.HOUSE, amount = 6)))
        assertFalse(b.isSolved())
        assertEquals(6.0, b.flow().lost, 1e-9)
    }

    @Test
    fun teeSplitsEqually() {
        // 3x3, source at (1,0) -> straight (1,1)? use T at (1,1): arms W, N, S.
        val b = Board(
            3, 3,
            listOf(
                e, Tile(Kind.STRAIGHT, 1), e,
                Tile(Kind.SOURCE, amount = 8), Tile(Kind.TEE, rot = 1), e,
                e, Tile(Kind.STRAIGHT, 1), e,
            ),
        )
        assertEquals(setOf(Dir.N, Dir.W, Dir.S), Tile(Kind.TEE, 1).arms)
        val f = b.flow()
        val up = f.passes.getValue(1).single()
        val down = f.passes.getValue(7).single()
        assertEquals(4.0, up.amount, 1e-9)
        assertEquals(4.0, down.amount, 1e-9)
        // Both stubs point off the board: 8 units are lost.
        assertEquals(8.0, f.lost, 1e-9)
    }

    @Test
    fun housesGetHalfEachAndPartialIsStarved() {
        val b = Board(
            3, 3,
            listOf(
                e, Tile(Kind.HOUSE, rot = 2 + 0, amount = 4), e, // arm must face S -> base W, turn 3
                Tile(Kind.SOURCE, amount = 8), Tile(Kind.TEE, rot = 1), e,
                e, Tile(Kind.HOUSE, rot = 1, amount = 6), e, // arm faces N: base W turned 1 = N
            ).mapIndexed { i, t -> if (i == 1) t.copy(rot = 3) else t }, // S-facing arm = W turned 3? W(3)+3=2=S yes
        )
        val f = b.flow()
        assertEquals(4.0, f.received(1), 1e-9)
        assertEquals(4.0, f.received(7), 1e-9)
        assertFalse(b.isSolved()) // house at 7 needs 6
        assertTrue(f.passes.getValue(7).single().starved)
        assertFalse(f.passes.getValue(1).single().starved)
    }

    @Test
    fun crossPassesStraightThrough() {
        val b = Board(
            1, 3,
            listOf(Tile(Kind.SOURCE, amount = 4), Tile(Kind.CROSS), Tile(Kind.HOUSE, amount = 4)),
        )
        assertTrue(b.isSolved())
    }

    @Test
    fun loopsTerminate() {
        // A ring of four corners with the source feeding the top-left.
        val b = Board(
            2, 3,
            listOf(
                Tile(Kind.SOURCE, amount = 4), Tile(Kind.TEE, rot = 0), Tile(Kind.CORNER, rot = 1),
                e, Tile(Kind.CORNER, rot = 0), Tile(Kind.CORNER, rot = 2).copy(rot = 3),
            ),
        )
        b.flow() // must return
    }
}
