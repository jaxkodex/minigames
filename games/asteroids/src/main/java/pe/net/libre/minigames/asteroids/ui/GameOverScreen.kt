package pe.net.libre.minigames.asteroids.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.asteroids.RunResult
import pe.net.libre.minigames.core.ui.components.ArcadeButton
import pe.net.libre.minigames.core.ui.components.ArcadeButtonTone
import pe.net.libre.minigames.core.ui.theme.Arcade

private val Mono = FontFamily.Monospace

@Composable
fun GameOverScreen(result: RunResult, onPlayAgain: () -> Unit, onQuit: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Arcade.Ground).safeDrawingPadding().padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(96.dp))
        Text("GAME OVER", color = Arcade.Dim, fontSize = 12.sp, fontFamily = Mono, letterSpacing = 2.4.sp)
        Text(
            formatScore(result.score.toLong()), color = Arcade.Vector, fontSize = 56.sp,
            fontWeight = FontWeight.Bold, fontFamily = Mono, letterSpacing = 3.sp,
            modifier = Modifier.padding(top = 14.dp),
        )
        // Keeps the layout steady whether or not there is a banner.
        Text(
            if (result.rank == 0) "NEW HIGH SCORE" else "",
            color = Arcade.Vector, fontSize = 13.sp, fontFamily = Mono, letterSpacing = 2.6.sp,
            modifier = Modifier.padding(top = 8.dp).height(18.dp),
        )

        Box(Modifier.height(52.dp))
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(Arcade.Dim))
            result.scores.forEachIndexed { i, value ->
                ScoreRow(rank = i + 1, value = value, you = i == result.rank)
            }
        }

        Box(Modifier.weight(1f))
        Column(Modifier.padding(bottom = 64.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ArcadeButton("Play again", onPlayAgain, Modifier.fillMaxWidth(), ArcadeButtonTone.Solid)
            ArcadeButton("Picker", onQuit, Modifier.fillMaxWidth(), ArcadeButtonTone.Quiet)
        }
    }
}

@Composable
private fun ScoreRow(rank: Int, value: Long, you: Boolean) {
    val ink = if (you) Arcade.Vector else Arcade.Dim
    Column {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 13.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("$rank.", color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = Mono, modifier = Modifier.weight(1f))
            Text(
                formatScore(value), color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                fontFamily = Mono, letterSpacing = 1.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(2f),
            )
            Text(
                if (you) "◄ YOU" else "", color = ink, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                fontFamily = Mono, letterSpacing = 1.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1D2630)))
    }
}
