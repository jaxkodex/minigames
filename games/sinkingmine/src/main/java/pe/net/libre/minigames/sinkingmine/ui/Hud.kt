package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.sinkingmine.Hud
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import kotlin.math.ceil

/** Top of the HUD, below the status bar. */
private val HudTop = 6.dp
private val HudSide = 12.dp

/** The dead margin around Flip and Pause. Touches there belong to the button and do nothing. */
internal val ButtonMargin = 8.dp
internal val FlipSize = 64.dp
internal val PauseSize = 56.dp

/** Height, ghosts left, then the dash pill and flip pips. Pause and the gauge are placed by the screen. */
@Composable
internal fun HudRows(hud: Hud, s: Sprites, modifier: Modifier = Modifier, reducedMotion: Boolean = false) {
    Column(modifier.fillMaxWidth().padding(start = HudSide, top = HudTop)) {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            HeightChip(s, hud.meters)
            GhostsChip(s, hud.ghostsLeft)
        }
        Row(Modifier.padding(top = 10.dp, start = 2.dp), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            DashPill(s, hud.dashReady, hud.dashCooldown, reducedMotion)
            FlipPips(hud.flipCharges)
        }
    }
}

@Composable
private fun Chip(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val p = LocalMinePalette.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .height(36.dp)
            .background(p.world.copy(alpha = CHIP_ALPHA), shape)
            .border(1.dp, p.chipBorder, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
private fun HeightChip(s: Sprites, meters: Int) {
    val p = LocalMinePalette.current
    Chip(Modifier.semantics(mergeDescendants = true) { contentDescription = "Height $meters meters" }) {
        Glyph(s.iconJump, p.cyan, Modifier.size(16.dp))
        Text("$meters", style = HudValue, color = p.text)
        Text("m", style = HudUnit, color = p.textSecondary)
    }
}

/** Ghosts the tide hasn't caught yet. */
@Composable
private fun GhostsChip(s: Sprites, left: Int) {
    val p = LocalMinePalette.current
    val pop = rememberPop(left, peak = 1.3f)
    Chip(
        Modifier
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
            .semantics(mergeDescendants = true) { contentDescription = "$left ghosts left" },
    ) {
        Glyph(s.iconGhost, p.ghost, Modifier.size(16.dp))
        Text("$left", style = HudValue, color = p.text)
        Text("left", style = HudUnit, color = p.textSecondary)
    }
}

/** The dash cooldown: an icon, a bar that refills, and READY or the seconds left. */
@Composable
private fun DashPill(s: Sprites, ready: Boolean, cooldown: Float, reducedMotion: Boolean) {
    val p = LocalMinePalette.current
    val shape = RoundedCornerShape(14.dp)
    // The pill pulses once, 1.1x for 200 ms, when the dash comes back. With reduced motion the bar just fills.
    val pulse = remember { Animatable(1f) }
    var wasReady by remember { mutableStateOf(ready) }
    LaunchedEffect(ready) {
        if (ready && !wasReady && !reducedMotion) pulse.pulse(READY_PEAK, READY_PULSE_MS)
        wasReady = ready
    }
    Row(
        Modifier
            .graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }
            .height(28.dp)
            .background(p.world.copy(alpha = CHIP_ALPHA), shape)
            .border(1.dp, p.chipBorder, shape)
            .padding(horizontal = 10.dp)
            .semantics(mergeDescendants = true) { contentDescription = if (ready) "Dash ready" else "Dash recharging" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Glyph(s.iconDash, if (ready) p.cyan else p.textDisabled, Modifier.size(16.dp))
        DashBar(1f - cooldown, if (ready) p.cyan else p.textSecondary)
        DashLabel(ready, cooldown)
    }
}

@Composable
private fun DashLabel(ready: Boolean, cooldown: Float) {
    val p = LocalMinePalette.current
    Text(
        if (ready) "READY" else secondsLabel(cooldown * DASH_SECONDS),
        style = Caption.copy(fontSize = 11.sp, letterSpacing = 0.5.sp),
        color = if (ready) p.text else p.textSecondary,
        modifier = Modifier.width(40.dp),
    )
}

/** The 36 by 6 dp bar that fills as the dash recharges. */
@Composable
private fun DashBar(filled: Float, color: Color) {
    val p = LocalMinePalette.current
    Box(Modifier.size(36.dp, 6.dp).clip(CircleShape).background(p.chipBorder)) {
        Box(Modifier.fillMaxWidthOf(filled).height(6.dp).background(color))
    }
}

private fun Modifier.fillMaxWidthOf(fraction: Float) = fillMaxWidth(fraction.coerceIn(0f, 1f))

/** "0.8s": tenths of a second, rounded up so it never shows 0.0 while locked. */
internal fun secondsLabel(seconds: Float): String {
    val tenths = ceil(seconds * 10f - EPSILON).toInt().coerceAtLeast(0)
    return "${tenths / 10}.${tenths % 10}s"
}

/** Three diamonds: filled cyan while a charge is left, dashed outline once spent. */
@Composable
private fun FlipPips(charges: Int) {
    val p = LocalMinePalette.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .height(28.dp)
            .background(p.world.copy(alpha = CHIP_ALPHA), shape)
            .border(1.dp, p.chipBorder, shape)
            .padding(horizontal = 8.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$charges flips left" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(SinkingMineWorld.MAX_FLIP_CHARGES) { i ->
            Canvas(Modifier.size(16.dp)) {
                val r = size.width / 2f
                if (i < charges) {
                    drawPath(diamond(center, r), p.cyan)
                } else {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx()))
                    val outline = Stroke(2.dp.toPx(), pathEffect = dash)
                    drawPath(diamond(center, r - 1.5.dp.toPx()), p.spent, style = outline)
                }
            }
        }
    }
}

/** Swells to [peak] and eases back over [millis] in all: half up, half down. */
internal suspend fun Animatable<Float, AnimationVector1D>.pulse(peak: Float, millis: Int) {
    animateTo(peak, tween(millis * UP_SHARE / 100, easing = FastOutSlowInEasing))
    animateTo(1f, tween(millis - millis * UP_SHARE / 100, easing = FastOutSlowInEasing))
}

/** Swells and springs back each time [key] changes, except on first show. */
@Composable
internal fun rememberPop(key: Any, peak: Float = 1.4f): Animatable<Float, AnimationVector1D> {
    val scale = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(key) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        scale.snapTo(peak)
        scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
    }
    return scale
}

@Composable
internal fun Glyph(image: ImageBitmap, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawSprite(image, 0f, 0f, size.width, size.height, filter = tint(color)) }
}

/** The inner hit box of a button of [size] inside its [ButtonMargin] dead margin. */
private fun PointerInputScope.innerBox(size: Dp): Rect =
    Rect(Offset(ButtonMargin.toPx(), ButtonMargin.toPx()), Size(size.toPx(), size.toPx()))

/**
 * A button in a [ButtonMargin] dead margin: the outer box takes every touch so nothing under it
 * sees one, and only a touch that goes down inside the inner [Rect] belongs to the button.
 * [onPress] fires on touch-down, [onRelease] on lift with whether the finger was still inside.
 */
internal fun Modifier.buttonTouch(
    inner: PointerInputScope.() -> Rect,
    onPress: (Boolean) -> Unit,
    onRelease: (inside: Boolean) -> Unit,
) = pointerInput(Unit) {
    val area = inner()
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        if (!area.contains(down.position)) {
            do {
                val change = awaitPointerEventChange(down.id) ?: break
                change.consume()
            } while (change.pressed)
            return@awaitEachGesture
        }
        onPress(true)
        var inside = true
        do {
            val change = awaitPointerEventChange(down.id) ?: break
            inside = area.contains(change.position)
            change.consume()
        } while (change.pressed)
        onPress(false)
        onRelease(inside)
    }
}

@Composable
internal fun PauseButton(icon: ImageBitmap, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalMinePalette.current
    val click by rememberUpdatedState(onClick)
    var pressed by remember { mutableStateOf(false) }
    val outer = PauseSize + ButtonMargin * 2
    Box(
        modifier
            .size(outer)
            .semantics { contentDescription = "Pause"; role = Role.Button }
            .buttonTouch(
                inner = { innerBox(PauseSize) },
                onPress = { pressed = it },
                onRelease = { inside -> if (inside) click() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(PauseSize)
                .background(if (pressed) p.surface else p.world.copy(alpha = CHIP_ALPHA), CircleShape)
                .border(1.dp, p.chipBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Glyph(icon, p.text, Modifier.size(28.dp)) }
    }
}

/** What the flip button shows. */
internal enum class FlipLook { IDLE, PRESSED, COOLDOWN, DISABLED }

internal fun flipLook(hud: Hud, pressed: Boolean): FlipLook = when {
    !hud.flipped && hud.flipCharges == 0 -> FlipLook.DISABLED
    pressed -> FlipLook.PRESSED
    hud.flipLockout > 0f -> FlipLook.COOLDOWN
    else -> FlipLook.IDLE
}

/**
 * The one visible control. 64 dp round with an 8 dp dead margin. Idle is a cyan ring, pressed is
 * filled cyan, cooldown is a dashed ring with a pie that sweeps away and the seconds left, and
 * with no charges left it is a dotted ring with a slash. Fires on touch-down.
 */
@Composable
internal fun FlipButton(
    icon: ImageBitmap,
    hud: Hud,
    onPress: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
) {
    val p = LocalMinePalette.current
    val press by rememberUpdatedState(onPress)
    var pressed by remember { mutableStateOf(false) }
    val look = flipLook(hud, pressed)
    // A tap pulses the button 1.08x. A charge coming back, or the lockout ending, pulses the ring 1.1x for 200 ms.
    val scale = remember { Animatable(1f) }
    LaunchedEffect(pressed) { if (pressed && !reducedMotion) scale.pulse(TAP_PEAK, TAP_PULSE_MS) }
    var charges by remember { mutableIntStateOf(hud.flipCharges) }
    var could by remember { mutableStateOf(hud.canFlip) }
    LaunchedEffect(hud.flipCharges, hud.canFlip) {
        val back = hud.flipCharges > charges || (hud.canFlip && !could)
        charges = hud.flipCharges
        could = hud.canFlip
        if (back && !reducedMotion) scale.pulse(READY_PEAK, READY_PULSE_MS)
    }
    val label = if (look == FlipLook.COOLDOWN) "Flip gravity, recharging" else "Flip gravity"
    Box(
        modifier
            .size(FlipSize + ButtonMargin * 2)
            .semantics { contentDescription = label; role = Role.Button }
            .buttonTouch(
                inner = { innerBox(FlipSize) },
                onPress = { down ->
                    pressed = down
                    if (down) press()
                },
                onRelease = {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(FlipSize).graphicsLayer { scaleX = scale.value; scaleY = scale.value }) {
            drawFlipButton(p, look, hud.flipLockout, icon)
        }
        if (look == FlipLook.COOLDOWN) {
            Text(
                secondsLabel(hud.flipLockout * FLIP_SECONDS),
                style = Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
                color = p.textSecondary,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 17.dp),
            )
        }
    }
}

private fun DrawScope.drawFlipButton(p: MinePalette, look: FlipLook, lockout: Float, icon: ImageBitmap) {
    val ring = 2.dp.toPx()
    val r = size.width / 2f - ring / 2f
    val iconSize = 38.dp.toPx()
    val iconAt = Offset(center.x - iconSize / 2f, center.y - iconSize / 2f)
    when (look) {
        FlipLook.IDLE -> {
            drawCircle(p.surface, size.width / 2f)
            drawCircle(p.cyan, r, style = Stroke(ring))
            drawSprite(icon, iconAt.x, iconAt.y, iconSize, iconSize, filter = tint(p.text))
        }
        FlipLook.PRESSED -> {
            drawCircle(p.cyan, size.width / 2f)
            drawSprite(icon, iconAt.x, iconAt.y, iconSize, iconSize, filter = tint(p.world))
        }
        FlipLook.COOLDOWN -> {
            drawCircle(p.world.copy(alpha = CHIP_ALPHA), size.width / 2f)
            // The pie is what's left of the lockout, and it shrinks clockwise from 12 o'clock.
            drawArc(
                p.chipBorder, startAngle = -90f + 360f * (1f - lockout), sweepAngle = 360f * lockout, useCenter = true,
                topLeft = Offset(ring, ring), size = Size(size.width - 2 * ring, size.height - 2 * ring),
            )
            val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
            drawCircle(p.textDisabled, r, style = Stroke(ring, pathEffect = dash))
            // The ring fills clockwise from 12 o'clock as the lockout runs out.
            drawArc(
                p.cyan, startAngle = -90f, sweepAngle = 360f * (1f - lockout), useCenter = false,
                topLeft = Offset(ring / 2f, ring / 2f), size = Size(size.width - ring, size.height - ring),
                style = Stroke(ring),
            )
            drawSprite(icon, iconAt.x, iconAt.y - 6.dp.toPx(), iconSize, iconSize, 0.55f, tint(p.textDisabled))
        }
        FlipLook.DISABLED -> {
            drawCircle(p.world.copy(alpha = CHIP_ALPHA), size.width / 2f)
            val dots = PathEffect.dashPathEffect(floatArrayOf(0.1f, 5.dp.toPx()))
            drawCircle(p.spent, r, style = Stroke(ring, cap = StrokeCap.Round, pathEffect = dots))
            drawSprite(icon, iconAt.x, iconAt.y, iconSize, iconSize, 0.5f, tint(p.spent))
            val a = 14.dp.toPx()
            val from = Offset(center.x - a, center.y + a)
            drawLine(p.spent, from, Offset(center.x + a, center.y - a), strokeWidth = ring, cap = StrokeCap.Round)
        }
    }
}

private const val CHIP_ALPHA = 0.82f
private const val TAP_PEAK = 1.08f
private const val TAP_PULSE_MS = 260
private const val READY_PEAK = 1.1f
private const val READY_PULSE_MS = 200

/** The share of a pulse spent growing, in percent. */
private const val UP_SHARE = 40
private const val EPSILON = 0.001f
private const val DASH_SECONDS = SinkingMineWorld.DASH_COOLDOWN * SinkingMineWorld.DT
private const val FLIP_SECONDS = SinkingMineWorld.FLIP_COOLDOWN * SinkingMineWorld.DT
