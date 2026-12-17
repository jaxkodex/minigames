package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pe.net.libre.minigames.sinkingmine.SinkingMineViewModel
import kotlin.math.abs
import kotlin.math.sign

/** Below this push from the touch point the stick does nothing. */
private val DeadZone = 24.dp

/** The stick follows the thumb once it is dragged this far, so reversing never needs a long swipe back. */
private val StickRadius = 56.dp

/** A right-half touch is a dash when its path is at least this fast sideways, in dp per second. */
internal const val FLICK_DP_PER_SECOND = 600f
private val FlickTravel = 16.dp

internal suspend fun AwaitPointerEventScope.awaitPointerEventChange(id: PointerId): PointerInputChange? =
    awaitPointerEvent().changes.firstOrNull { it.id == id }

/**
 * Two invisible halves. Left: a floating stick, only its sideways push counts. Right: touch to jump,
 * keep holding for a higher jump, flick sideways to dash. The buttons sit above this layer with
 * their own dead margin, so a touch that starts on one never reaches it.
 */
@Composable
internal fun GestureLayer(vm: SinkingMineViewModel, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxSize()) {
        StickHalf(vm, Modifier.weight(1f).fillMaxHeight())
        ActionHalf(vm, Modifier.weight(1f).fillMaxHeight())
    }
}

/** Where the stick is drawn: the touch-down point (it follows the thumb) and the thumb. Null anchor is no touch. */
private class StickState {
    var anchor by mutableStateOf<Offset?>(null)
    var thumb by mutableStateOf(Offset.Zero)
}

/** The anchor stays put until the thumb is [radius] away, then it trails the thumb so reversing is short. */
internal fun followAnchor(originX: Float, x: Float, radius: Float): Float {
    val dx = x - originX
    return if (abs(dx) > radius) originX + dx - radius * sign(dx) else originX
}

/** -1, 0 or 1 for a push of [dx] from the anchor, with a dead zone of [dead]. */
internal fun stickDirection(dx: Float, dead: Float): Int = if (abs(dx) <= dead) 0 else sign(dx).toInt()

@Composable
private fun StickHalf(vm: SinkingMineViewModel, modifier: Modifier = Modifier) {
    val p = LocalMinePalette.current
    val stick = remember { StickState() }
    Canvas(
        modifier.pointerInput(Unit) {
            val dead = DeadZone.toPx()
            val radius = StickRadius.toPx()
            awaitEachGesture { trackStick(vm, stick, dead, radius) }
        },
    ) {
        val a = stick.anchor ?: return@Canvas
        val reach = StickRadius.toPx()
        drawCircle(p.cyan.copy(alpha = 0.55f), reach, a, style = Stroke(1.5.dp.toPx()))
        drawCircle(p.cyan.copy(alpha = 0.22f), DeadZone.toPx(), a, style = Stroke(1.dp.toPx()))
        val dx = (stick.thumb.x - a.x).coerceIn(-reach, reach)
        drawCircle(p.cyan.copy(alpha = 0.85f), 14.dp.toPx(), Offset(a.x + dx, a.y))
    }
}

private suspend fun AwaitPointerEventScope.trackStick(
    vm: SinkingMineViewModel,
    stick: StickState,
    dead: Float,
    radius: Float,
) {
    val down = awaitFirstDown()
    var origin = down.position
    stick.anchor = origin
    stick.thumb = origin
    while (true) {
        val change = awaitPointerEventChange(down.id)
        if (change == null || !change.pressed) break
        origin = origin.copy(x = followAnchor(origin.x, change.position.x, radius))
        stick.anchor = origin
        stick.thumb = change.position
        vm.steer(stickDirection(change.position.x - origin.x, dead))
        change.consume()
    }
    stick.anchor = null
    vm.steer(0)
}

/** An amber ripple under the thumb on the right half. It grows while the touch is held. */
private class Ripple(val at: Offset, val downNanos: Long) {
    /** When the finger lifted, or 0 while it is down. */
    var upNanos = 0L
}

/** Radius in dp after [heldMillis] of hold: 12 at touch-down, 40 once held for the full jump. */
internal fun rippleRadiusDp(heldMillis: Long): Float =
    RIPPLE_FROM + (RIPPLE_TO - RIPPLE_FROM) * (heldMillis / JUMP_HOLD_MILLIS).coerceIn(0f, 1f)

private const val RIPPLE_FROM = 12f
private const val RIPPLE_TO = 40f
private const val JUMP_HOLD_MILLIS = 200f
private const val RIPPLE_FADE_MILLIS = 220f
private const val NANOS_PER_MILLI = 1_000_000L

private class RippleState {
    var ripple by mutableStateOf<Ripple?>(null)
    var now by mutableLongStateOf(0L)

    /** Ticks the clock every frame while a ripple shows, and drops it once it has faded out. */
    suspend fun run() {
        val r = ripple ?: return
        while (ripple === r) {
            withFrameNanos { now = it }
            val faded = r.upNanos > 0L && (now - r.upNanos) / NANOS_PER_MILLI > RIPPLE_FADE_MILLIS
            if (faded) ripple = null
        }
    }
}

@Composable
private fun ActionHalf(vm: SinkingMineViewModel, modifier: Modifier = Modifier) {
    val p = LocalMinePalette.current
    val state = remember { RippleState() }
    LaunchedEffect(state.ripple) { state.run() }
    Box(modifier) {
        Box(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Tap to jump, flick to dash" }
                .pointerInput(Unit) {
                    val flick = FlickDetector(FLICK_DP_PER_SECOND * density, FlickTravel.toPx())
                    awaitEachGesture { trackAction(vm, flick, state) }
                },
        )
        Canvas(Modifier.fillMaxSize()) {
            val r = state.ripple ?: return@Canvas
            val end = if (r.upNanos > 0L) r.upNanos else state.now
            val held = ((end - r.downNanos) / NANOS_PER_MILLI).coerceAtLeast(0L)
            val fade = if (r.upNanos > 0L) 1f - (state.now - r.upNanos) / NANOS_PER_MILLI / RIPPLE_FADE_MILLIS else 1f
            val radius = rippleRadiusDp(held).dp.toPx()
            drawCircle(p.grip.copy(alpha = 0.18f * fade.coerceAtLeast(0f)), radius, r.at)
            drawCircle(p.grip.copy(alpha = 0.7f * fade.coerceAtLeast(0f)), radius, r.at, style = Stroke(2.dp.toPx()))
        }
    }
}

/** Touch down jumps and holds; a fast sideways path while it is down is a dash; lift ends the hold. */
private suspend fun AwaitPointerEventScope.trackAction(
    vm: SinkingMineViewModel,
    flick: FlickDetector,
    state: RippleState,
) {
    val down = awaitFirstDown()
    down.consume()
    vm.holdJump(true)
    val mine = Ripple(down.position, System.nanoTime())
    state.ripple = mine
    flick.reset()
    flick.add(down.uptimeMillis, down.position.x, down.position.y)
    var dashed = false
    while (true) {
        val change = awaitPointerEventChange(down.id)
        if (change == null || !change.pressed) break
        // Every sample the system batched, so a fast flick isn't judged on its last event alone.
        for (h in change.historical) dashed = dashed or dash(vm, flick, dashed, h.uptimeMillis, h.position)
        dashed = dashed or dash(vm, flick, dashed, change.uptimeMillis, change.position)
        change.consume()
    }
    vm.holdJump(false)
    mine.upNanos = System.nanoTime()
    state.now = mine.upNanos
}

/** Feeds one sample. Fires the dash the first time the path counts as a flick. Returns true if it fired now. */
private fun dash(vm: SinkingMineViewModel, flick: FlickDetector, already: Boolean, time: Long, at: Offset): Boolean {
    val dir = flick.add(time, at.x, at.y)
    if (already || dir == 0) return false
    vm.flick(dir)
    return true
}

/** "MOVE" and "JUMP / DASH" at the bottom of each half, for the first runs only. */
@Composable
internal fun GestureHints(modifier: Modifier = Modifier) {
    val p = LocalMinePalette.current
    Box(modifier.fillMaxWidth().height(96.dp)) {
        Canvas(Modifier.align(Alignment.Center).fillMaxHeight().width(1.dp)) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
            drawLine(
                p.textDisabled.copy(alpha = 0.5f), Offset(0f, size.height * 0.2f), Offset(0f, size.height),
                strokeWidth = 1.dp.toPx(), pathEffect = dash,
            )
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).fillMaxWidth()) {
            for (label in listOf("MOVE", "JUMP / DASH")) {
                Text(
                    label, style = Caption, color = p.textSecondary.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
