package pe.net.libre.minigames.slidepuzzle.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.core.ui.theme.Accent
import pe.net.libre.minigames.core.ui.theme.AccentDeep
import pe.net.libre.minigames.core.ui.theme.CardLip
import pe.net.libre.minigames.core.ui.theme.Gold
import pe.net.libre.minigames.core.ui.theme.Ink
import pe.net.libre.minigames.core.ui.theme.InkSoft
import pe.net.libre.minigames.core.ui.theme.Surface
@Composable
fun SizeChip(
    side: Int,
    best: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .semantics(mergeDescendants = true) {
                contentDescription = "$side by $side, best time $best" + if (selected) ", selected" else ""
            }
            .clip(shape)
            .clickable(role = Role.RadioButton, onClick = onClick),
    ) {
        Box(Modifier.matchParentSize().background(if (selected) CardLip.copy(alpha = 0.3f) else CardLip, shape))
        Column(
            Modifier
                .padding(bottom = 4.dp)
                .fillMaxWidth()
                .background(if (selected) Ink else Surface, shape)
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "$side×$side",
                color = if (selected) Color.White else Ink,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
            Text(
                best,
                color = if (selected) Gold else InkSoft,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}
