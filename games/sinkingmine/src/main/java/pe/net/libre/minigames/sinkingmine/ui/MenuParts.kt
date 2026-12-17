package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Nunito for menus. The play screen's labels use [MineLabel] (700). */
internal val NunitoExtraBold = nunito(800)
internal val NunitoSemiBold = nunito(600)

/** Screen titles: Nunito 800, 28 sp. */
internal val ScreenTitle = TextStyle(fontFamily = NunitoExtraBold, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp)

/** Row labels and body text on menu screens: Nunito 600, 16 sp. */
internal val RowLabel = TextStyle(fontFamily = NunitoSemiBold, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)

/** Numbers beside a label: JetBrains Mono 13 sp. */
internal val RowValue = TextStyle(fontFamily = MineMono, fontWeight = FontWeight.Medium, fontSize = 13.sp)

internal val ButtonRadius = 16.dp
internal val RowRadius = 12.dp
internal val MenuButtonHeight = 56.dp

/** Mix toward the world color for the underside of a raised button. */
private const val LIP_MIX = 0.4f
private val LipDepth = 4.dp

internal enum class ButtonKind { Primary, Outline }

/**
 * Menu button, 56 dp tall. Primary is cyan on a darker lip that squashes while pressed; Outline is a
 * 2 dp line in the secondary text color.
 */
@Composable
internal fun MineButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    enabled: Boolean = true,
) {
    val p = LocalMinePalette.current
    val shape = RoundedCornerShape(ButtonRadius)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val click = Modifier.clickable(
        interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick,
    )
    if (kind == ButtonKind.Primary) {
        Box(modifier.height(MenuButtonHeight).then(click)) {
            Box(Modifier.matchParentSize().background(lerp(p.cyan, p.world, LIP_MIX), shape))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(MenuButtonHeight - LipDepth)
                    .offset(y = if (pressed) LipDepth else 0.dp)
                    .background(p.cyan, shape),
                contentAlignment = Alignment.Center,
            ) { ButtonText(label, p.world) }
        }
    } else {
        Box(
            modifier.height(MenuButtonHeight).clip(shape).border(2.dp, p.textSecondary, shape).then(click),
            contentAlignment = Alignment.Center,
        ) { ButtonText(label, p.text) }
    }
}

@Composable
private fun ButtonText(label: String, color: Color) {
    Text(
        label, color = color, fontFamily = NunitoExtraBold, fontWeight = FontWeight.ExtraBold,
        fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}
