package pe.net.libre.minigames.pipes.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Calm = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/** What the win screen reports. */
class WinResult(val title: String, val turns: Int, val par: Int, val stars: Int, val isLast: Boolean)

class WinActions(val onNext: () -> Unit, val onReplay: () -> Unit, val onMenu: () -> Unit)

/** The timeline from the motion spec. Every value runs 0 to 1. */
private class WinAnim(stars: Int) {
    val bloom = Animatable(0f)
    val ripple1 = Animatable(0f)
    val ripple2 = Animatable(0f)
    val panel = Animatable(0f)
    val starPop = List(stars) { Animatable(0f) }

    suspend fun play() = coroutineScope {
        launch { delay(300); bloom.animateTo(1f, tween(400, easing = Calm)) }
        launch { delay(350); ripple1.animateTo(1f, tween(900, easing = Calm)) }
        launch { delay(550); ripple2.animateTo(1f, tween(850, easing = Calm)) }
        launch { delay(700); panel.animateTo(1f, tween(280, easing = Calm)) }
        starPop.forEachIndexed { i, a -> launch { delay(500L + i * 140L); a.animateTo(1f, tween(180)) } }
    }

    suspend fun finishNow() {
        listOf(bloom, ripple1, ripple2, panel).forEach { it.snapTo(1f) }
        starPop.forEach { it.snapTo(1f) }
    }
}

/**
 * Bloom and two ripples, stars one by one, then the result panel.
 * A tap on the background jumps to the end.
 */
@Composable
fun WinOverlay(result: WinResult, colors: PipeColors, actions: WinActions, modifier: Modifier = Modifier) {
    val anim = remember { WinAnim(result.stars) }
    var skipped by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        anim.play()
    }
    LaunchedEffect(skipped) { if (skipped) anim.finishNow() }

    Box(
        modifier.fillMaxSize().background(colors.ground)
            .clickable(indication = null, interactionSource = null) { skipped = true },
    ) {
        Canvas(Modifier.fillMaxSize()) { drawCelebration(anim, colors) }
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            PipeText(result.title.uppercase(), colors.dim, LabelSize, weight = FontWeight.ExtraBold)
            PipeText(
                "Everything flows", colors.text, DisplaySize,
                Modifier.padding(top = 6.dp), align = TextAlign.Center,
            )
            StarRow(result.stars, anim, colors)
            PipeText(
                if (result.stars == 3) "At par or better" else "Solve it in ${result.par} turns for the third star",
                colors.dim, BodySize, Modifier.padding(top = 12.dp), FontWeight.Bold, TextAlign.Center,
            )
            ResultPanel(result, anim.panel.value, colors)
            Buttons(result, anim.panel.value, colors, actions)
        }
    }
}

private fun DrawScope.drawCelebration(anim: WinAnim, colors: PipeColors) {
    val c = center.copy(y = size.height * 0.42f)
    val g = colors.glow
    val glow = listOf(g.copy(alpha = g.alpha * anim.bloom.value), g.copy(alpha = 0f))
    drawCircle(Brush.radialGradient(glow, c, size.width * 0.8f), size.width * 0.8f, c)
    for (ripple in listOf(anim.ripple1, anim.ripple2)) {
        val v = ripple.value
        if (v > 0f && v < 1f) {
            val radius = 100.dp.toPx() * (1f + v * 1.4f)
            drawCircle(colors.water.copy(alpha = 0.5f * (1 - v)), radius, c, style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
private fun StarRow(stars: Int, anim: WinAnim, colors: PipeColors) {
    Row(Modifier.padding(top = 28.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (i in 0 until 3) {
            val earned = i < stars
            val pop = if (earned) anim.starPop[i].value else 1f
            Box(
                Modifier.graphicsLayer {
                    val s = if (earned) 0.7f + 0.3f * pop else 1f
                    scaleX = s
                    scaleY = s
                    alpha = pop
                },
            ) { Star(earned, colors, 64.dp) }
        }
    }
}

@Composable
private fun ResultPanel(result: WinResult, progress: Float, colors: PipeColors) {
    Panel(
        colors,
        Modifier.padding(top = 32.dp).fillMaxWidth().graphicsLayer {
            alpha = progress
            translationY = (1 - progress) * 40f
        },
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Num("Turns", result.turns.toString(), colors)
            Num("Par", result.par.toString(), colors)
            Num("Stars", result.stars.toString(), colors)
        }
    }
}

@Composable
private fun Buttons(result: WinResult, progress: Float, colors: PipeColors, actions: WinActions) {
    Column(Modifier.padding(top = 24.dp).alpha(progress), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!result.isLast) PipeButton("Next level", Tone.Primary, colors, Modifier.fillMaxWidth(), actions.onNext)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PipeButton("Replay", Tone.Soft, colors, Modifier.weight(1f), actions.onReplay)
            PipeButton("Menu", Tone.Ghost, colors, Modifier.weight(1f), actions.onMenu)
        }
    }
}

@Composable
private fun Num(label: String, value: String, colors: PipeColors) =
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PipeText(label, colors.dim, LabelSize, weight = FontWeight.ExtraBold)
        PipeText(value, colors.text, NumSize)
    }
