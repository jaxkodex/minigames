package pe.net.libre.minigames.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.core.ui.theme.CardLip
import pe.net.libre.minigames.core.ui.theme.Ground
import pe.net.libre.minigames.core.ui.theme.Hues
import pe.net.libre.minigames.core.ui.theme.Ink
import pe.net.libre.minigames.core.ui.theme.InkSoft
import pe.net.libre.minigames.core.ui.theme.Surface

/**
 * Pause card over a mint scrim. Blur whatever sits behind it with `Modifier.blur` in the caller.
 * The scrim swallows taps so the board underneath can't be played while paused.
 * Callers should also handle back as [onResume].
 *
 * @param timeText the frozen clock reading, for example "1:12"
 * @param secondaryLabel the middle button, for example "Restart this board"
 */
@Composable
fun PauseOverlay(
    timeText: String,
    secondaryLabel: String,
    onResume: () -> Unit,
    onSecondary: () -> Unit,
    onQuit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(Ground.copy(alpha = 0.55f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(28.dp)
        Box(Modifier.widthIn(max = 420.dp).fillMaxWidth().background(CardLip, shape)) {
            Column(
                Modifier
                    .padding(bottom = 8.dp)
                    .fillMaxWidth()
                    .background(Surface, shape)
                    .padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(56.dp).rotate(-4f).background(Ink, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(22.dp)) {
                        val bar = Size(size.width * 0.22f, size.height * 0.78f)
                        val r = CornerRadius(size.width * 0.06f)
                        drawRoundRect(Color.White, Offset(size.width * 0.17f, size.height * 0.11f), bar, r)
                        drawRoundRect(Color.White, Offset(size.width * 0.61f, size.height * 0.11f), bar, r)
                    }
                }
                Text(
                    "Paused", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(top = 14.dp),
                )
                Row(
                    Modifier.padding(top = 10.dp).background(Ground, CircleShape).padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(8.dp).background(Hues.Orange, CircleShape))
                    Text("Timer stopped at $timeText", color = InkSoft, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
                Column(Modifier.padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GameButton("Resume", onResume, Modifier.fillMaxWidth())
                    GameButton(secondaryLabel, onSecondary, Modifier.fillMaxWidth(), ButtonTone.Soft)
                    GameButton("Quit to picker", onQuit, Modifier.fillMaxWidth(), ButtonTone.Ghost)
                }
            }
        }
    }
}
