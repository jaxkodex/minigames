package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.sinkingmine.Hud

private const val PAUSE_DIM = 0.72f

/**
 * The dimmed scene with PAUSED, the height and ghosts left, and three buttons. A touch anywhere else is
 * swallowed and does nothing: only Resume resumes.
 */
@Composable
internal fun PauseScreen(
    hud: Hud,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onQuit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalMinePalette.current
    Column(
        modifier
            .fillMaxSize()
            .background(p.world.copy(alpha = PAUSE_DIM))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(
            "PAUSED", color = p.text, fontSize = 32.sp, fontWeight = FontWeight.Bold, fontFamily = MineMono,
            letterSpacing = 6.sp, modifier = Modifier.semantics { heading() },
        )
        Text(
            "${hud.meters} M \u00B7 ${hud.ghostsLeft} GHOSTS LEFT", color = p.textSecondary, fontSize = 12.sp,
            fontFamily = MineMono, letterSpacing = 2.4.sp, modifier = Modifier.padding(bottom = 28.dp),
        )
        PauseButton("RESUME", onResume, p.cyan)
        PauseButton("RESTART", onRestart, p.text)
        PauseButton("QUIT TO PICKER", onQuit, p.textSecondary)
    }
}

/** Square-cornered outline button in the mono face, 56 dp tall. */
@Composable
private fun PauseButton(label: String, onClick: () -> Unit, color: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier
            .widthIn(max = 280.dp)
            .fillMaxWidth(0.72f)
            .height(56.dp)
            .clip(shape)
            .border(2.dp, color, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, color = color, fontFamily = MineMono, fontWeight = FontWeight.Bold, fontSize = 15.sp,
            letterSpacing = 2.4.sp, maxLines = 1, softWrap = false,
        )
    }
}
