package pe.net.libre.minigames

import pe.net.libre.minigames.asteroids.AsteroidsGame
import pe.net.libre.minigames.core.ui.MiniGame
import pe.net.libre.minigames.minesweeper.MinesweeperGame
import pe.net.libre.minigames.pipes.PipesGame
import pe.net.libre.minigames.sinkingmine.SinkingMineGame
import pe.net.libre.minigames.slidepuzzle.SlidePuzzleGame

/** Every game in the app, in picker order. */
val Catalog: List<MiniGame> = listOf(
    SlidePuzzleGame,
    MinesweeperGame,
    AsteroidsGame,
    PipesGame,
    SinkingMineGame,
)
