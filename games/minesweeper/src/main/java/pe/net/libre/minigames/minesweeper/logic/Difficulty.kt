package pe.net.libre.minigames.minesweeper.logic

/** Board sizes. Hard is taller than wide so it suits a portrait phone. */
enum class Difficulty(val label: String, val rows: Int, val cols: Int, val mines: Int) {
    EASY("Easy", 9, 9, 10),
    MEDIUM("Medium", 16, 16, 40),
    HARD("Hard", 30, 16, 99),
    ;

    val cells: Int get() = rows * cols

    /** Cells a player must open to win. */
    val safeCells: Int get() = cells - mines

    val description: String get() = "$cols × $rows · $mines mines"
}
