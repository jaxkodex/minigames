package pe.net.libre.minigames.pipes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pe.net.libre.minigames.pipes.logic.GameState

@Composable
fun GameScreen(
    state: GameState,
    title: String,
    colors: PipeColors,
    hint: Int?,
    actions: GameActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(colors.ground).safeDrawingPadding()) {
        TopBar(state, title, colors, actions.onBack)
        GoalRow(state, colors)
        BoardArea(state, colors, hint, actions.onTap, Modifier.weight(1f))
        PipeText(
            if (state.board.cols > 7) "Drag to pan" else "Tap a tile to turn it", colors.dim, LabelSize,
            Modifier.fillMaxWidth(), FontWeight.ExtraBold, TextAlign.Center,
        )
        SumStrip(state, colors)
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ActionButton(Glyph.Undo, "Undo", colors, Modifier.weight(1f), actions.onUndo)
            ActionButton(Glyph.Reset, "Reset", colors, Modifier.weight(1f), actions.onReset)
            ActionButton(Glyph.Hint, "Hint", colors, Modifier.weight(1f), actions.onHint)
        }
    }
}

@Composable
private fun TopBar(state: GameState, title: String, colors: PipeColors, onBack: () -> Unit) {
    val board = state.board
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SquareButton(Glyph.Back, "Back", colors, onBack)
        Column(Modifier.weight(1f)) {
            PipeText(title, colors.text)
            PipeText(
                "Seed ${state.level.seed} · ${board.cols}×${board.rows}", colors.dim, LabelSize,
                weight = FontWeight.ExtraBold,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            PipeText("Turns · par ${state.level.par}", colors.dim, LabelSize, weight = FontWeight.ExtraBold)
            PipeText(state.turns.toString(), colors.text, NumSize)
        }
    }
}

@Composable
private fun GoalRow(state: GameState, colors: PipeColors) {
    val houses = state.board.houses
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        houses.forEachIndexed { n, h ->
            GoalCard(
                name = "House ${'A' + n}", got = state.flow.received(h), need = state.board.tiles[h].amount,
                colors = colors, modifier = Modifier.weight(1f), compact = houses.size > 2,
            )
        }
    }
}

@Composable
private fun BoardArea(
    state: GameState,
    colors: PipeColors,
    hint: Int?,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val board = state.board
    BoxWithConstraints(
        modifier.fillMaxWidth().padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val tile = tileSizeFor(board.cols, maxWidth)
        val scrolls = tile * board.cols > maxWidth || tile * board.rows > maxHeight
        BoardView(
            state = state, tile = tile, colors = colors, hint = hint, onTap = onTap, scrollable = scrolls,
            modifier = if (scrolls) {
                Modifier.fillMaxWidth().height(minOf(maxHeight, tile * board.rows))
            } else {
                Modifier.width(tile * board.cols)
            },
        )
    }
}

/** "Source gives 8, houses need 4 + 4": if the sums disagree the level cannot be won. */
@Composable
private fun SumStrip(state: GameState, colors: PipeColors) {
    val board = state.board
    val supply = board.sources.sumOf { board.tiles[it].amount }
    val needs = board.houses.joinToString(" + ") { board.tiles[it].amount.toString() }
    Panel(colors, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Stat("Source gives", supply.toString(), colors)
            Stat("Houses need", needs, colors)
            if (state.flow.lost > 0.05) Stat("Lost to leaks", formatAmount(state.flow.lost), colors, warn = true)
        }
    }
}

@Composable
private fun Stat(label: String, value: String, colors: PipeColors, warn: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PipeText(label, colors.dim, LabelSize, weight = FontWeight.ExtraBold)
        PipeText(value, if (warn) colors.warn else colors.text, NumSize)
    }
}
