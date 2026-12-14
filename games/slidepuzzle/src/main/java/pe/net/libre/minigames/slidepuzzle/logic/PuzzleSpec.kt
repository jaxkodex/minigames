package pe.net.libre.minigames.slidepuzzle.logic

/**
 * Everything needed to recreate a puzzle. The same spec always produces the same board,
 * which gives daily puzzles (seed = date) and shareable codes without a server.
 */
data class PuzzleSpec(
    val width: Int,
    val height: Int,
    val seed: Long,
    val variant: Variant = Variant.CLASSIC,
) {
    init {
        require(width in MIN_SIDE..MAX_SIDE && height in MIN_SIDE..MAX_SIDE) {
            "sides must be in $MIN_SIDE..$MAX_SIDE, got ${width}x$height"
        }
    }

    enum class Variant {
        /** Numbered tiles, one blank, uniformly random solvable shuffle. */
        CLASSIC,
        // Later: MULTI_BLANK, LOCKED_TILES, ...
    }

    companion object {
        const val MIN_SIDE = 3
        const val MAX_SIDE = 6

        fun square(side: Int, seed: Long, variant: Variant = Variant.CLASSIC) =
            PuzzleSpec(side, side, seed, variant)
    }
}
