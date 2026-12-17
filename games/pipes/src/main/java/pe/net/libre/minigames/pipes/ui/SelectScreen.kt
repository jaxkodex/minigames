package pe.net.libre.minigames.pipes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pe.net.libre.minigames.pipes.logic.sizeForLevel

const val LEVELS_PER_TIER = 20
private val TierNames = listOf("Easy", "Medium", "Hard")

data class SelectState(
    val stars: (Int) -> Int,
    val nextOpen: Int,
    val totalLevels: Int,
    val dailyLabel: String,
    val dailyStars: Int,
    val streak: Int,
)

@Composable
fun SelectScreen(
    s: SelectState,
    colors: PipeColors,
    onBack: () -> Unit,
    onLevel: (Int) -> Unit,
    onDaily: () -> Unit,
) {
    var tier by remember { mutableIntStateOf((s.nextOpen - 1) / LEVELS_PER_TIER) }
    val first = tier * LEVELS_PER_TIER + 1
    val levels = (first until first + LEVELS_PER_TIER).filter { it <= s.totalLevels }
    val solved = (1..s.totalLevels).count { s.stars(it) > 0 }
    val starTotal = (1..s.totalLevels).sumOf { s.stars(it) }

    LazyVerticalGrid(
        GridCells.Fixed(5),
        Modifier.fillMaxSize().background(colors.ground).safeDrawingPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(5) }) {
            Row(
                Modifier.fillMaxWidth().height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SquareButton(Glyph.Back, "Back", colors, onBack)
                Column {
                    PipeText("Choose a level", colors.text)
                    val summary = "$solved of ${s.totalLevels} solved · $starTotal stars"
                    PipeText(summary, colors.dim, LabelSize, weight = FontWeight.ExtraBold)
                }
            }
        }
        item(span = { GridItemSpan(5) }) { DailyCard(s, colors, onDaily) }
        item(span = { GridItemSpan(5) }) {
            Column(Modifier.padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Segmented(TierNames, tier, colors) { tier = it }
                PipeText(
                    "${TierNames[tier]} · ${sizeRange(first)}",
                    colors.dim, LabelSize, Modifier.padding(top = 8.dp), FontWeight.ExtraBold,
                )
            }
        }
        items(levels) { n ->
            val stars = s.stars(n)
            val state = when {
                stars > 0 -> CellState.Done
                n <= s.nextOpen -> CellState.Open
                else -> CellState.Locked
            }
            LevelCell(n, stars, state, colors) { onLevel(n) }
        }
    }
}

private fun sizeRange(firstLevel: Int): String {
    val a = sizeForLevel(firstLevel)
    val b = sizeForLevel(firstLevel + LEVELS_PER_TIER - 1)
    return if (a == b) "${a}×$a" else "${a}×$a to ${b}×$b"
}

private enum class CellState { Done, Open, Locked }

@Composable
private fun LevelCell(n: Int, stars: Int, state: CellState, colors: PipeColors, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val base = Modifier.aspectRatio(1f).clip(shape)
    val look = when (state) {
        CellState.Done -> base.background(colors.surface).border(1.5.dp, colors.ok, shape)
        CellState.Open -> base.background(colors.surface).border(2.5.dp, colors.water, shape)
        CellState.Locked -> base.border(2.dp, colors.rim, shape)
    }
    val desc = when (state) {
        CellState.Done -> "Level $n, $stars of 3 stars"
        CellState.Open -> "Level $n, next up"
        CellState.Locked -> "Level $n, locked"
    }
    val tap = Modifier
        .semantics {
            contentDescription = desc
            role = Role.Button
        }
        .clickable(enabled = state != CellState.Locked, onClick = onClick)
    Column(
        look.then(tap),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (state == CellState.Locked) {
            GlyphIcon(Glyph.Lock, colors.dim, 20.dp, 2.4f)
        } else {
            PipeText(n.toString(), colors.text)
            if (state == CellState.Done) Stars(stars, colors, 12.dp, 1.dp) else Box(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DailyCard(s: SelectState, colors: PipeColors, onDaily: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(shape)
            .background(colors.card)
            .border(2.dp, colors.water, shape)
            .semantics { role = Role.Button }
            .clickable(onClick = onDaily)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f)) {
            PipeText("DAILY CHALLENGE", colors.water, LabelSize, weight = FontWeight.ExtraBold)
            PipeText(s.dailyLabel, colors.text, BodySize, Modifier.padding(top = 2.dp))
            PipeText(
                "7×7 · " + if (s.streak > 0) "${s.streak} day streak" else "New streak",
                colors.dim, LabelSize, Modifier.padding(top = 2.dp), FontWeight.ExtraBold,
            )
        }
        if (s.dailyStars > 0) {
            Stars(s.dailyStars, colors, 20.dp)
        } else {
            PipeButton("Play today", Tone.Primary, colors, Modifier.height(44.dp), onDaily)
        }
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, colors: PipeColors, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.groove)
            .border(1.5.dp, colors.line, shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, name ->
            val on = i == selected
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (on) colors.water else androidx.compose.ui.graphics.Color.Transparent)
                    .semantics { role = Role.Tab }
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { PipeText(name, if (on) colors.onWater else colors.dim, BodySize, align = TextAlign.Center) }
        }
    }
}
