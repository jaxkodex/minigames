package pe.net.libre.minigames.minesweeper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.core.ui.components.Backdrop
import pe.net.libre.minigames.core.ui.components.GameButton
import pe.net.libre.minigames.core.ui.components.GameIconButton
import pe.net.libre.minigames.core.ui.components.IconKind
import pe.net.libre.minigames.core.ui.formatTimeOrDash
import pe.net.libre.minigames.core.ui.theme.CardLip
import pe.net.libre.minigames.core.ui.theme.Gold
import pe.net.libre.minigames.core.ui.theme.Ink
import pe.net.libre.minigames.core.ui.theme.InkSoft
import pe.net.libre.minigames.core.ui.theme.Surface
import pe.net.libre.minigames.minesweeper.logic.Difficulty
import pe.net.libre.minigames.minesweeper.logic.GameState

/** A mid-game snapshot for pictures: the first tap in the middle of a fixed board. */
internal fun previewGame(): GameState = GameState.new(Difficulty.EASY, seed = 5).reveal(40)

@Composable
fun StartScreen(
    selected: Difficulty,
    bests: Map<Difficulty, Long?>,
    onSelect: (Difficulty) -> Unit,
    onPlay: () -> Unit,
    onExit: () -> Unit,
) {
    val preview = remember { previewGame() }
    Backdrop {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val landscape = maxWidth > maxHeight
            val heading: @Composable () -> Unit = {
                Column(Modifier.padding(horizontal = 8.dp)) {
                    Text("Minesweeper", color = Ink, fontSize = 34.sp, fontWeight = FontWeight.Black, lineHeight = 36.sp)
                    Text(
                        "Your first tap is always safe.", color = InkSoft, fontSize = 15.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            val picture: @Composable (Modifier) -> Unit = { m ->
                Minefield(preview, m.rotate(-2f), interactive = false)
            }
            val controls: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "DIFFICULTY", color = InkSoft, fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp,
                    )
                    Difficulty.entries.forEach { d ->
                        DifficultyRow(d, bests[d], d == selected) { onSelect(d) }
                    }
                    GameButton(
                        "Play ${selected.label.lowercase()}", onPlay,
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            }
            if (landscape) {
                Row(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                    ) {
                        GameIconButton(IconKind.Back, "Back to all games", onExit)
                        heading()
                        picture(Modifier.size(150.dp))
                    }
                    Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) { controls() }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp),
                ) {
                    GameIconButton(IconKind.Back, "Back to all games", onExit)
                    Box(Modifier.padding(top = 20.dp)) { heading() }
                    Box(Modifier.padding(start = 4.dp, top = 26.dp, bottom = 26.dp)) { picture(Modifier.size(190.dp)) }
                    controls()
                }
            }
        }
    }
}

@Composable
private fun DifficultyRow(difficulty: Difficulty, best: Long?, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val bestTime = formatTimeOrDash(best)
    Box(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "${difficulty.label}, ${difficulty.description}, best time $bestTime" +
                    if (selected) ", selected" else ""
            }
            .clip(shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .background(if (selected) Ink.copy(alpha = 0.3f) else CardLip, shape),
    ) {
        Row(
            Modifier
                .padding(bottom = 6.dp)
                .fillMaxWidth()
                .background(if (selected) Ink else Surface, shape)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    difficulty.label, color = if (selected) Color.White else Ink,
                    fontSize = 20.sp, fontWeight = FontWeight.Black,
                )
                Text(
                    difficulty.description + if (difficulty == Difficulty.HARD) " · pinch to zoom" else "",
                    color = if (selected) Color.White.copy(alpha = 0.7f) else InkSoft,
                    fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "BEST", color = if (selected) Gold else InkSoft, fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp,
                )
                Text(bestTime, color = if (selected) Color.White else Ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}
