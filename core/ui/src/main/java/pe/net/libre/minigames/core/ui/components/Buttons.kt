package pe.net.libre.minigames.core.ui.components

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

enum class ButtonTone { Primary, Soft, Ghost }

/** Pill button with a chunky lip that squashes while pressed. */
@Composable
fun GameButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ButtonTone = ButtonTone.Primary,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val lip = if (tone == ButtonTone.Ghost) 0.dp else 5.dp
    val face = when (tone) {
        ButtonTone.Primary -> Accent
        ButtonTone.Soft -> Surface
        ButtonTone.Ghost -> Color.Transparent
    }
    val edge = if (tone == ButtonTone.Primary) AccentDeep else CardLip
    val shape = RoundedCornerShape(percent = 50)
    val drop = if (pressed) lip else 0.dp
    Box(
        modifier
            .height(if (tone == ButtonTone.Ghost) 48.dp else 60.dp + lip)
            .clip(shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
    ) {
        if (lip > 0.dp) {
            Box(Modifier.matchParentSize().background(edge, shape))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (tone == ButtonTone.Ghost) 48.dp else 60.dp)
                .offset(y = drop)
                .background(face, shape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                color = when (tone) {
                    ButtonTone.Primary -> Color.White
                    ButtonTone.Soft -> Ink
                    ButtonTone.Ghost -> InkSoft
                },
                fontSize = if (tone == ButtonTone.Primary) 20.sp else 18.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

enum class IconKind { Back, Restart, Pause }

@Composable
fun GameIconButton(
    kind: IconKind,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .size(52.dp)
            .semantics { contentDescription = description }
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(Modifier.matchParentSize().background(CardLip, shape))
        Box(
            Modifier.fillMaxWidth().height(48.dp).background(Surface, shape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(24.dp)) {
                val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val w = size.width
                val h = size.height
                when (kind) {
                    IconKind.Back -> drawPath(
                        Path().apply {
                            moveTo(w * 0.65f, h * 0.15f)
                            lineTo(w * 0.3f, h * 0.5f)
                            lineTo(w * 0.65f, h * 0.85f)
                        },
                        Ink, style = stroke,
                    )
                    IconKind.Pause -> {
                        val bar = Size(w * 0.22f, h * 0.7f)
                        val r = androidx.compose.ui.geometry.CornerRadius(w * 0.06f)
                        drawRoundRect(Ink, Offset(w * 0.2f, h * 0.15f), bar, r)
                        drawRoundRect(Ink, Offset(w * 0.58f, h * 0.15f), bar, r)
                    }
                    IconKind.Restart -> {
                        drawArc(
                            Ink, startAngle = -60f, sweepAngle = 300f, useCenter = false,
                            topLeft = Offset(w * 0.12f, h * 0.12f), size = Size(w * 0.76f, h * 0.76f),
                            style = stroke,
                        )
                        drawPath(
                            Path().apply {
                                moveTo(w * 0.62f, h * 0.02f)
                                lineTo(w * 0.8f, h * 0.2f)
                                lineTo(w * 0.55f, h * 0.32f)
                            },
                            Ink, style = stroke,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .semantics(mergeDescendants = true) {}
            .background(CardLip, shape),
    ) {
        Column(
            Modifier
                .padding(bottom = 4.dp)
                .fillMaxWidth()
                .background(Surface, shape)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                label.uppercase(),
                color = InkSoft,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.2.sp,
            )
            Text(
                value,
                color = Ink,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
        }
        if (highlight) {
            Text(
                "NEW BEST",
                color = Ink,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-10).dp)
                    .background(Gold, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}
