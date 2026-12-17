package pe.net.libre.minigames.pipes.ui

/** Everything the player can do on the game screen. */
class GameActions(
    val onBack: () -> Unit,
    val onTap: (Int) -> Unit,
    val onUndo: () -> Unit,
    val onReset: () -> Unit,
    val onHint: () -> Unit,
)
