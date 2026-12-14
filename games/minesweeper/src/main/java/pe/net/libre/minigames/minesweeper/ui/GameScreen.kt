package pe.net.libre.minigames.minesweeper.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.core.ui.components.Backdrop
import pe.net.libre.minigames.core.ui.components.ButtonTone
import pe.net.libre.minigames.core.ui.components.ConfettiBurst
import pe.net.libre.minigames.core.ui.components.GameButton
import pe.net.libre.minigames.core.ui.components.GameIconButton
import pe.net.libre.minigames.core.ui.components.IconKind
import pe.net.libre.minigames.core.ui.components.PauseOverlay
import pe.net.libre.minigames.core.ui.components.Stat
import pe.net.libre.minigames.core.ui.formatTime
import pe.net.libre.minigames.core.ui.formatTimeOrDash
import pe.net.libre.minigames.core.ui.theme.Accent
import pe.net.libre.minigames.core.ui.theme.CardLip
import pe.net.libre.minigames.core.ui.theme.Gold
import pe.net.libre.minigames.core.ui.theme.Ink
import pe.net.libre.minigames.core.ui.theme.InkSoft
import pe.net.libre.minigames.core.ui.theme.Surface
import pe.net.libre.minigames.minesweeper.TapMode
import pe.net.libre.minigames.minesweeper.logic.GameState
import pe.net.libre.minigames.minesweeper.logic.Status

@Composable
fun GameScreen(
    game: GameState,
    best: Long?,
    newBest: Boolean,
    mode: TapMode,
    paused: Boolean,
    onMode: (TapMode) -> Unit,
    onTap: (Int) -> Unit,
    onLongPress: (Int) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onBack: () -> Unit,
    onNewGame: () -> Unit,
    onChangeDifficulty: () -> Unit,
    onQuit: () -> Unit,
) {
    var boardCenter by remember { mutableStateOf(Offset.Unspecified) }
    Backdrop {
        Box(Modifier.fillMaxSize().then(if (paused) Modifier.blur(4.dp) else Modifier)) {
            if (game.status == Status.WON) ConfettiBurst(boardCenter, Modifier.fillMaxSize())
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                val landscape = maxWidth > maxHeight
                val header: @Composable () -> Unit = {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GameIconButton(IconKind.Back, "Back to start", onBack)
                        Text("Minesweeper", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        if (game.isOver) Box(Modifier.size(52.dp))
                        else GameIconButton(IconKind.Pause, "Pause", onPause)
                    }
                }
                val stats: @Composable () -> Unit = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Stat("Mines left", game.minesLeft.toString(), Modifier.weight(1f))
                        Stat("Time", formatTime(game.elapsedMillis), Modifier.weight(1f))
                        Stat("Best", formatTimeOrDash(best), Modifier.weight(1f), highlight = newBest)
                    }
                }
                val board: @Composable (Modifier) -> Unit = { m ->
                    Minefield(
                        game, m.onGloballyPositioned { boardCenter = it.boundsInRoot().center },
                        onTap = onTap, onLongPress = onLongPress,
                    )
                }
                val footer: @Composable () -> Unit = {
                    when (game.status) {
                        Status.LOST -> ResultCard(
                            title = "Boom.",
                            message = "Mine hit at ${formatTime(game.elapsedMillis)}, with " +
                                "${game.openCount} of ${game.difficulty.safeCells} safe cells open.",
                            primary = "Try again", onPrimary = onNewGame,
                        )
                        Status.WON -> ResultCard(
                            title = "Cleared!",
                            message = "${game.difficulty.label} done in ${formatTime(game.elapsedMillis)}" +
                                if (newBest) ". That's a new best." else ".",
                            primary = "Play again", onPrimary = onNewGame,
                            secondary = "Change difficulty", onSecondary = onChangeDifficulty,
                        )
                        else -> Controls(mode, onMode, onNewGame)
                    }
                }

                if (landscape) {
                    Row(
                        Modifier.fillMaxSize().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        board(Modifier.weight(1f).fillMaxHeight())
                        Column(
                            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                        ) {
                            header(); stats(); footer()
                        }
                    }
                } else {
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        header()
                        stats()
                        board(Modifier.weight(1f).fillMaxWidth())
                        footer()
                    }
                }
            }
        }
        if (paused) {
            PauseOverlay(
                timeText = formatTime(game.elapsedMillis),
                secondaryLabel = "New game",
                onResume = onResume,
                onSecondary = onNewGame,
                onQuit = onQuit,
            )
        }
    }
}

@Composable
private fun Controls(mode: TapMode, onMode: (TapMode) -> Unit, onNewGame: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "TAP TO ${if (mode == TapMode.REVEAL) "REVEAL" else "FLAG"} · LONG-PRESS TO ${if (mode == TapMode.REVEAL) "FLAG" else "REVEAL"}",
            color = InkSoft, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.2.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        ModeToggle(mode, onMode)
        GameButton("New game", onNewGame, Modifier.fillMaxWidth(), ButtonTone.Soft)
    }
}

@Composable
private fun ModeToggle(mode: TapMode, onMode: (TapMode) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Ink.copy(alpha = 0.08f), CircleShape).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ModeOption("Reveal", TapMode.REVEAL, mode, onMode, Modifier.weight(1f))
        ModeOption("Flag", TapMode.FLAG, mode, onMode, Modifier.weight(1f))
    }
}

@Composable
private fun ModeOption(label: String, option: TapMode, current: TapMode, onMode: (TapMode) -> Unit, modifier: Modifier) {
    val selected = option == current
    val tint = if (selected) Ink else InkSoft
    Box(
        modifier
            .semantics { contentDescription = "$label mode" + if (selected) ", selected" else "" }
            .clip(CircleShape)
            .clickable(role = Role.RadioButton) { onMode(option) },
    ) {
        if (selected) Box(Modifier.matchParentSize().background(CardLip, CircleShape))
        Row(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(if (selected) Surface else androidx.compose.ui.graphics.Color.Transparent, CircleShape),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(18.dp)) {
                when (option) {
                    TapMode.REVEAL -> drawRoundRect(
                        tint, Offset(size.width * 0.1f, size.height * 0.1f),
                        Size(size.width * 0.8f, size.height * 0.8f), CornerRadius(size.width * 0.2f),
                    )
                    TapMode.FLAG -> drawFlag(Offset(size.width / 2, size.height / 2), size.width, tint)
                }
            }
            Text(label, color = tint, fontSize = 17.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun ResultCard(
    title: String,
    message: String,
    primary: String,
    onPrimary: () -> Unit,
    secondary: String? = null,
    onSecondary: () -> Unit = {},
) {
    val shape = RoundedCornerShape(28.dp)
    Box(Modifier.fillMaxWidth().background(CardLip, shape)) {
        Column(
            Modifier
                .padding(bottom = 8.dp)
                .fillMaxWidth()
                .background(Surface, shape)
                .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Text(
                message, color = InkSoft, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
            )
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GameButton(primary, onPrimary, Modifier.fillMaxWidth())
                if (secondary != null) GameButton(secondary, onSecondary, Modifier.fillMaxWidth(), ButtonTone.Ghost)
            }
        }
    }
}
