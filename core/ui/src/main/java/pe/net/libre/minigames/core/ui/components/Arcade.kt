package pe.net.libre.minigames.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.core.ui.theme.Arcade

/** HUD readout on the arcade ground: a tiny label over a monospace value. */
@Composable
fun ArcadeStat(label: String, value: String, modifier: Modifier = Modifier, ink: Color = Arcade.Vector) {
    Column(modifier) {
        Text(
            label.uppercase(), color = Arcade.Dim, fontSize = 10.sp, fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace, letterSpacing = 1.6.sp,
        )
        Text(
            value, color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp,
        )
    }
}

enum class ArcadeButtonTone { Solid, Outline, Quiet }

/** Square-cornered, letter-spaced button for arcade screens. */
@Composable
fun ArcadeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ArcadeButtonTone = ArcadeButtonTone.Outline,
) {
    val ink = when (tone) {
        ArcadeButtonTone.Solid -> Arcade.Ground
        ArcadeButtonTone.Outline -> Arcade.Vector
        ArcadeButtonTone.Quiet -> Arcade.Dim
    }
    val edge = if (tone == ArcadeButtonTone.Quiet) Arcade.Dim else Arcade.Vector
    val fill = if (tone == ArcadeButtonTone.Solid) Arcade.Vector else Color.Transparent
    Box(
        modifier
            .height(56.dp)
            .background(fill)
            .border(2.dp, edge)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 34.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(), color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace, letterSpacing = 2.9.sp,
        )
    }
}
