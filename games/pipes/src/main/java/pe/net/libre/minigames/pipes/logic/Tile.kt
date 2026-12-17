package pe.net.libre.minigames.pipes.logic

/** Directions in clockwise order, so a quarter turn is `+1`. */
enum class Dir(val dr: Int, val dc: Int) {
    N(-1, 0), E(0, 1), S(1, 0), W(0, -1);

    val opposite: Dir get() = entries[(ordinal + 2) % 4]

    fun turn(quarters: Int): Dir = entries[Math.floorMod(ordinal + quarters, 4)]
}

enum class Kind(
    /** Arms of the tile at rotation 0. */
    val baseArms: Set<Dir>,
    val rotatable: Boolean = true,
) {
    EMPTY(emptySet(), rotatable = false),
    STRAIGHT(setOf(Dir.W, Dir.E)),
    CORNER(setOf(Dir.S, Dir.E)),
    TEE(setOf(Dir.W, Dir.E, Dir.S)),
    CAP(setOf(Dir.S)),
    CROSS(setOf(Dir.N, Dir.E, Dir.S, Dir.W)),

    /** Fixed. Water leaves through the east arm at rotation 0. */
    SOURCE(setOf(Dir.E), rotatable = false),

    /** Fixed. Water enters through the west arm at rotation 0. */
    HOUSE(setOf(Dir.W), rotatable = false),
    ;

    /** Turns after which the tile looks the same as before. */
    val symmetry: Int
        get() = when (this) {
            STRAIGHT -> 2
            CROSS, EMPTY -> 1
            else -> 4
        }
}

/**
 * One cell. [amount] is the supply of a source or the demand of a house, and 0 elsewhere.
 */
data class Tile(val kind: Kind, val rot: Int = 0, val amount: Int = 0) {
    val arms: Set<Dir> get() = kind.baseArms.mapTo(HashSet()) { it.turn(rot) }

    fun rotated(quarters: Int = 1): Tile = copy(rot = Math.floorMod(rot + quarters, 4))

    /** Clockwise taps needed to turn this tile into [target]. */
    fun tapsTo(target: Tile): Int = Math.floorMod(target.rot - rot, kind.symmetry)
}
