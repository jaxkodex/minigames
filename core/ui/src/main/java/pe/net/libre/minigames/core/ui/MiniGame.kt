package pe.net.libre.minigames.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import pe.net.libre.minigames.core.data.GameStorage

/**
 * One game in the collection. The app lists every [MiniGame] in its catalog and shows
 * [Content] when the player picks it. The game owns everything inside [Content],
 * including its own start and result screens and its own back handling.
 */
interface MiniGame {
    /** Stable id. Used for navigation and as the storage namespace. Never rename it. */
    val id: String
    val title: String
    val tagline: String

    /** Small preview for the picker card. Must be cheap to draw. */
    @Composable
    fun Thumbnail(modifier: Modifier)

    @Composable
    fun Content(host: GameHost)
}

/** What the app gives a running game. */
interface GameHost {
    /** Storage private to this game. */
    val storage: GameStorage

    /** Close the game and return to the picker. */
    fun exit()
}
