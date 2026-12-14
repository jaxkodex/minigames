package pe.net.libre.minigames

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.core.ui.MiniGame
import pe.net.libre.minigames.core.ui.components.Backdrop
import pe.net.libre.minigames.core.ui.theme.CardLip
import pe.net.libre.minigames.core.ui.theme.Ink
import pe.net.libre.minigames.core.ui.theme.InkSoft
import pe.net.libre.minigames.core.ui.theme.Surface

/**
 * Working picker until the design pass: a grid of cards, one per game.
 * Replace the look freely. Keep the contract: tap a card, get `onOpen(game)`.
 */
@Composable
fun PickerScreen(games: List<MiniGame>, onOpen: (MiniGame) -> Unit) {
    Backdrop {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 300.dp),
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(bottom = 8.dp)) {
                    Text("Minigames", color = Ink, fontSize = 40.sp, fontWeight = FontWeight.Black)
                    Text(
                        "pick one", color = InkSoft, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    )
                }
            }
            items(games, key = { it.id }) { game -> GameCard(game) { onOpen(game) } }
        }
    }
}

@Composable
private fun GameCard(game: MiniGame, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = "${game.title}. ${game.tagline}" }
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .background(CardLip, shape),
    ) {
        Row(
            Modifier
                .padding(bottom = 4.dp)
                .fillMaxWidth()
                .background(Surface, shape)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            game.Thumbnail(Modifier.size(88.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(game.title, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Text(game.tagline, color = InkSoft, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
