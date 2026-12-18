package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** One onboarding step: its title and the caption under it. */
private enum class OnboardingStep(val title: String, val caption: String, val stillPhase: Float) {
    // [stillPhase] is the frame shown with Reduced motion on, where the gesture reads best.
    // Stick pushed fully right, Moth running that way.
    MOVE("Move", "DRAG ON THE LEFT HALF. THE STICK APPEARS WHERE YOU TOUCH", 0.25f),
    // Top of the hop, with the hold ring half grown.
    JUMP("Jump", "TAP THE RIGHT HALF TO JUMP. HOLD FOR HIGHER", 0.35f),
    // Ring mid-slide with the arrow, trail and dash afterimages at full strength.
    DASH("Dash", "FLICK SIDEWAYS ON THE RIGHT HALF. IT RECHARGES IN ABOUT A SECOND", 0.3f),
    // Rest frame: flipped Moth, down arrow and the button ring at its normal size.
    FLIP("Flip", "TAP THE FLIP BUTTON. 3 CHARGES PER RUN", 0f),
}

/** Frame the scene is designed on, in dp. Horizontal positions scale with the width, vertical ones with the height. */
private const val FRAME_W = 360f
private const val FRAME_H = 800f
private const val MOTH_SIZE = 88f
private const val ECHO_SIZE = 72f
private const val HAZARD_TOP_FROM_BOTTOM = 85f
private const val FLIP_CENTRE = 0.65f
private const val FLIP_EDGE = 46f
private const val CYCLE_MS = 2200

/** Platforms as (left, walking line, width) in frame dp. */
private val Slabs = listOf(
    Triple(45f, 213f, 93f), Triple(192f, 283f, 92f), Triple(61f, 364f, 93f),
    Triple(201f, 444f, 93f), Triple(111f, 534f, 93f),
)

/** Ghosts as (x, y) of their centres in frame dp. */
private val Echoes = listOf(110f to 175f, 245f to 243f, 115f to 320f, 283f to 408f, 155f to 500f)

/** The four steps of the controls, shown as gestures over the shaft. [lastLabel] names the button on the last step. */
@Composable
internal fun OnboardingScreen(
    lastLabel: String,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
) {
    val p = LocalMinePalette.current
    val sprites = rememberSprites()
    var index by remember { mutableIntStateOf(0) }
    val step = OnboardingStep.entries[index]
    val last = index == OnboardingStep.entries.lastIndex
    val phase = if (reducedMotion) step.stillPhase else loopingPhase()

    Box(modifier.fillMaxSize().background(p.world)) {
        Canvas(Modifier.fillMaxSize()) {
            drawShaftCover(sprites, p.world.copy(alpha = 0.35f))
            drawOnboardingScene(sprites, p, step, phase)
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    step.title, style = ScreenTitle, color = p.text,
                    modifier = Modifier.weight(1f).padding(top = 8.dp),
                )
                Text(
                    "Skip", color = p.textSecondary, fontFamily = NunitoSemiBold, fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable(role = Role.Button, onClick = onFinish)
                        .padding(horizontal = 4.dp, vertical = 12.dp),
                )
            }
            StepDots(index, OnboardingStep.entries.size, Modifier.padding(top = 4.dp))
            StepCaption(step, Modifier.padding(top = 20.dp))
            Box(Modifier.weight(1f))
            MineButton(
                if (last) lastLabel else "Next",
                onClick = { if (last) onFinish() else index++ },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(min = 112.dp, max = 132.dp)
                    .padding(bottom = 36.dp),
            )
        }
    }
}

/** The demo's 0 to 1 phase, restarting every [CYCLE_MS]. */
@Composable
private fun loopingPhase(): Float {
    val clock = rememberInfiniteTransition(label = "onboarding")
    val cycle = infiniteRepeatable<Float>(tween(CYCLE_MS, easing = LinearEasing), RepeatMode.Restart)
    val phase by clock.animateFloat(0f, 1f, cycle, label = "phase")
    return phase
}

@Composable
private fun StepDots(index: Int, count: Int, modifier: Modifier = Modifier) {
    val p = LocalMinePalette.current
    Row(
        modifier.semantics { contentDescription = "Step ${index + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(count) { i ->
            Box(
                Modifier
                    .height(6.dp)
                    .width(if (i == index) 24.dp else 6.dp)
                    .background(if (i == index) p.cyan else p.textDisabled.copy(alpha = 0.5f), CircleShape),
            )
        }
    }
}

@Composable
private fun StepCaption(step: OnboardingStep, modifier: Modifier = Modifier) {
    val p = LocalMinePalette.current
    val shape = RoundedCornerShape(RowRadius)
    Text(
        step.caption,
        style = Caption.copy(lineHeight = 17.sp),
        color = if (step == OnboardingStep.FLIP) p.flip else p.grip,
        modifier = modifier
            .fillMaxWidth()
            .background(p.world.copy(alpha = 0.82f), shape)
            .border(1.dp, p.chipBorder, shape)
            .padding(12.dp),
    )
}

/** The shaft with its platforms and ghosts, Moth doing the step, the gesture, and the tide at the bottom. */
private fun DrawScope.drawOnboardingScene(s: Sprites, p: MinePalette, step: OnboardingStep, phase: Float) {
    val kx = size.width / FRAME_W
    val ky = size.height / FRAME_H
    val px = density
    for ((x, y) in Echoes) drawEcho(s.idle, x * kx, y * ky, ECHO_SIZE * kx)
    for ((left, walk, w) in Slabs) drawSlab(s, left * kx, walk * ky, w * kx)
    drawHazardStrip(s, p, size.height - HAZARD_TOP_FROM_BOTTOM * px)
    // A swing between -1 and 1, and a 0 to 1 ease for the one-shot moves.
    val swing = sin(phase * 2f * PI.toFloat())
    val moth = MOTH_SIZE * kx
    when (step) {
        OnboardingStep.MOVE -> {
            val stick = Offset(81f * kx, 630f * ky)
            val reach = 28f * px
            drawStick(p, stick, 44f * px, reach * swing)
            val x = (107f + 24f * swing) * kx
            drawMoth(if (abs(swing) > 0.1f) s.run else s.idle, x, 362f * ky, moth, mirror = swing < 0)
        }
        OnboardingStep.JUMP -> {
            val ring = Offset(270f * kx, 640f * ky)
            drawHoldRing(p, ring, phase)
            val rise = sin(phase.coerceIn(0f, 0.7f) / 0.7f * PI.toFloat()).coerceAtLeast(0f)
            val feet = 442f * ky - rise * 70f * ky
            drawMoth(if (rise > 0.05f) s.jump else s.idle, 247f * kx, feet, moth)
        }
        OnboardingStep.DASH -> drawDash(s, p, phase, kx, ky)
        OnboardingStep.FLIP -> {
            val centre = Offset(size.width - FLIP_EDGE * px, size.height * FLIP_CENTRE)
            drawFlipButton(s, p, centre, phase)
            val bob = sin(phase * 2f * PI.toFloat()) * 5f * ky
            drawMoth(s.flipped, 235f * kx, 380f * ky + bob, moth)
            drawFlipArrow(p.flip, Offset(235f * kx, 420f * ky + bob), px)
        }
    }
}

/** The floating stick: a dashed outer ring where the touch lands, and the thumb pushed [push] px sideways. */
private fun DrawScope.drawStick(p: MinePalette, anchor: Offset, radius: Float, push: Float) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
    drawCircle(p.cyan.copy(alpha = 0.7f), radius, anchor, style = Stroke(1.5.dp.toPx(), pathEffect = dash))
    drawCircle(p.cyan.copy(alpha = 0.9f), 18.dp.toPx(), Offset(anchor.x + push, anchor.y))
}

/** An amber ring that grows while the finger is held, then lets go: the jump ripple. */
private fun DrawScope.drawHoldRing(p: MinePalette, at: Offset, phase: Float) {
    val held = (phase / 0.7f).coerceIn(0f, 1f)
    val fade = if (phase < 0.7f) 1f else 1f - (phase - 0.7f) / 0.3f
    val radius = (12f + 32f * held).dp.toPx()
    drawCircle(p.grip.copy(alpha = 0.18f * fade), radius, at)
    drawCircle(p.grip.copy(alpha = 0.9f * fade), radius, at, style = Stroke(2.dp.toPx()))
    drawCircle(p.grip.copy(alpha = 0.5f), 44.dp.toPx(), at, style = Stroke(1.dp.toPx()))
}

/** A ring sliding across the right half with an arrow behind it, and Moth dashing the same way. */
private fun DrawScope.drawDash(s: Sprites, p: MinePalette, phase: Float, kx: Float, ky: Float) {
    val t = (phase / 0.5f).coerceIn(0f, 1f)
    val eased = 1f - (1f - t) * (1f - t)
    val fade = if (phase < 0.5f) 1f else 1f - (phase - 0.5f) / 0.5f
    val y = 640f * ky
    val from = 215f * kx
    val to = 315f * kx
    val x = from + (to - from) * eased
    drawLine(p.grip.copy(alpha = 0.6f * fade), Offset(from, y), Offset(x, y), 3.dp.toPx(), StrokeCap.Round)
    val head = Path().apply {
        moveTo(x + 14.dp.toPx(), y)
        lineTo(x - 2.dp.toPx(), y - 12.dp.toPx())
        lineTo(x - 2.dp.toPx(), y + 12.dp.toPx())
        close()
    }
    drawPath(head, p.grip.copy(alpha = fade))
    drawCircle(p.grip.copy(alpha = 0.9f * fade), 22.dp.toPx(), Offset(x - 10.dp.toPx(), y), style = Stroke(2.dp.toPx()))
    val mx = (222f + 40f * eased) * kx
    val feet = 280f * ky
    for ((i, a) in listOf(0.5f, 0.3f, 0.15f).withIndex()) {
        drawMoth(s.dash, mx - (i + 1) * 14.dp.toPx(), feet, MOTH_SIZE * kx, alpha = a * fade)
    }
    drawMoth(s.dash, mx, feet, MOTH_SIZE * kx)
}

/** The flip button as in play, with an amber ring around it that pulses to say "this one". */
private fun DrawScope.drawFlipButton(s: Sprites, p: MinePalette, centre: Offset, phase: Float) {
    val pulse = 1f + 0.08f * sin(phase * 2f * PI.toFloat())
    drawCircle(p.grip, 40.dp.toPx() * pulse, centre, style = Stroke(2.dp.toPx()))
    drawCircle(p.cyan, 30.dp.toPx(), centre)
    val icon = 28.dp.toPx()
    drawSprite(s.iconFlip, centre.x - icon / 2f, centre.y - icon / 2f, icon, icon, filter = tint(p.world))
}

/** A 36 dp violet arrow pointing down, where Moth will fall back. */
private fun DrawScope.drawFlipArrow(color: Color, tip: Offset, px: Float) {
    val arrow = Path().apply {
        moveTo(tip.x, tip.y + 18f * px)
        lineTo(tip.x - 14f * px, tip.y)
        lineTo(tip.x + 14f * px, tip.y)
        close()
    }
    drawPath(arrow, color.copy(alpha = 0.8f))
}
