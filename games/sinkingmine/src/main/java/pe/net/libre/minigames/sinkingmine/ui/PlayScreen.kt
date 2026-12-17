package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.role
import pe.net.libre.minigames.core.ui.GameCanvas
import pe.net.libre.minigames.core.ui.components.ArcadeButton
import pe.net.libre.minigames.core.ui.components.ArcadeButtonTone
import pe.net.libre.minigames.core.ui.theme.Arcade
import pe.net.libre.minigames.sinkingmine.SinkingMineViewModel
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld
import kotlin.math.abs

private val Mono = FontFamily.Monospace
private val Violet = Color(0xFFB48CFF)

@Composable
fun PlayScreen(vm: SinkingMineViewModel, onQuit: () -> Unit) {
    val sprites = rememberSprites()
    val haptics = rememberMineHaptics()
    DisposableEffect(vm, haptics) {
        vm.feedback = haptics
        onDispose {
            vm.feedback = null
            haptics.stop()
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0B0E22))) {
        val density = LocalDensity.current
        // The shaft always spans the full width, so a taller screen just sees more of it.
        LaunchedEffect(maxWidth, maxHeight) {
            vm.setViewHeight(SinkingMineWorld.WIDTH * with(density) { maxHeight.toPx() / maxWidth.toPx() })
        }
        GameCanvas(
            running = vm.running,
            loop = vm.loop,
            onStep = vm::step,
            modifier = Modifier.fillMaxSize(),
        ) { drawMine(vm.world, vm.fx, vm.loop.alpha, sprites, vm.flipFade) }

        // Under the HUD and the flip button, so both still get their taps.
        if (vm.running) GestureLayer(vm)

        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            Hud(vm, sprites, Modifier.align(Alignment.TopCenter))
            if (vm.running) {
                FlipButton(
                    sprites.iconFlip, ready = vm.hud.flipReady, onPress = vm::flip,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 28.dp),
                )
            }
        }
        if (vm.paused) PauseScreen(onResume = vm::resume, onQuit = onQuit)
    }
}

@Composable
private fun Hud(vm: SinkingMineViewModel, s: Sprites, modifier: Modifier) {
    val hud = vm.hud
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column {
            Text("DEPTH", color = Arcade.Dim, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = Mono, letterSpacing = 1.6.sp)
            Text("${hud.meters} m", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = Mono)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Ghosts(s, hud.ghosts)
            val bump = rememberPop(hud.gems)
            Row(
                Modifier.graphicsLayer { scaleX = bump.value; scaleY = bump.value },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Glyph(s.iconGem, GemColor, Modifier.size(26.dp))
                Text("${hud.gems}", color = GemColor, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = Mono)
            }
            PauseButton(s.iconPause, onClick = vm::pause)
        }
    }
}

/** One ghost icon per rescue held. Pops when one is gained or spent. */
@Composable
private fun Ghosts(s: Sprites, count: Int) {
    if (count <= 0) return
    val pop = rememberPop(count, peak = 1.5f)
    val label = if (count == 1) "1 ghost rescue ready" else "$count ghost rescues ready"
    Row(
        Modifier
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
            .semantics(mergeDescendants = true) { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        repeat(count) { Glyph(s.iconGhost, GhostColor, Modifier.size(28.dp)) }
    }
}

/** Swells and springs back each time [key] changes, except on first show. */
@Composable
private fun rememberPop(key: Any, peak: Float = 1.4f): Animatable<Float, AnimationVector1D> {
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
private fun Glyph(image: ImageBitmap, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawSprite(image, 0f, 0f, size.width, size.height, filter = tint(color)) }
}

@Composable
private fun PauseButton(icon: ImageBitmap, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .size(48.dp)
            .semantics { contentDescription = "Pause" }
            .background(Color(0x66000000), shape)
            .border(2.dp, Arcade.Dim, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Glyph(icon, Color.White, Modifier.size(24.dp)) }
}

/** The one visible control. It dims while the flip recharges. */
@Composable
private fun FlipButton(icon: ImageBitmap, ready: Boolean, onPress: () -> Unit, modifier: Modifier) {
    // Pops when the flip recharges, so the player notices without looking for it.
    val pop = rememberPop(ready, peak = if (ready) 1.25f else 0.85f)
    val fade by animateFloatAsState(if (ready) 1f else 0.4f, label = "flipReady")
    Box(
        modifier
            .size(72.dp)
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = fade }
            .semantics { contentDescription = "Flip gravity"; role = Role.Button }
            .background(Color(0x99231B4D), CircleShape)
            .border(2.dp, Violet, CircleShape)
            .pointerInput(Unit) { detectTapGestures(onPress = { onPress() }) },
        contentAlignment = Alignment.Center,
    ) { Glyph(icon, Violet, Modifier.size(38.dp)) }
}

/** Below this push from the touch point the stick does nothing. */
private val DeadZone = 18.dp

/** The stick follows the thumb once it is dragged this far, so reversing never needs a long swipe back. */
private val StickRadius = 52.dp

/** A right-half swipe at least this far and this fast is a dash. Anything else is a jump. */
private val FlickDistance = 56.dp
private const val FLICK_MILLIS = 220L

/**
 * Two invisible halves. Left: a floating stick, only its sideways push counts. Right: touch to jump,
 * keep holding for a higher jump, flick sideways to dash.
 */
@Composable
private fun GestureLayer(vm: SinkingMineViewModel) {
    Row(Modifier.fillMaxSize()) {
        StickHalf(vm, Modifier.weight(1f).fillMaxHeight())
        ActionHalf(vm, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun StickHalf(vm: SinkingMineViewModel, modifier: Modifier) {
    var anchor by remember { mutableStateOf<Offset?>(null) }
    var thumb by remember { mutableStateOf(Offset.Zero) }
    Canvas(
        modifier.pointerInput(Unit) {
            val dead = DeadZone.toPx()
            val radius = StickRadius.toPx()
            awaitEachGesture {
                val down = awaitFirstDown()
                var origin = down.position
                anchor = origin
                thumb = origin
                do {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    var dx = change.position.x - origin.x
                    if (abs(dx) > radius) {
                        origin = origin.copy(x = origin.x + dx - radius * if (dx > 0) 1 else -1)
                        dx = change.position.x - origin.x
                        anchor = origin
                    }
                    thumb = change.position
                    vm.steer(if (abs(dx) > dead) (if (dx > 0) 1 else -1) else 0)
                    change.consume()
                } while (true)
                anchor = null
                vm.steer(0)
            }
        },
    ) {
        val a = anchor ?: return@Canvas
        val reach = StickRadius.toPx()
        drawCircle(Color.White.copy(alpha = 0.25f), reach, a, style = Stroke(1.5.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.15f), DeadZone.toPx(), a, style = Stroke(1.dp.toPx()))
        val dx = (thumb.x - a.x).coerceIn(-reach, reach)
        drawCircle(Color.White.copy(alpha = 0.45f), 14.dp.toPx(), Offset(a.x + dx, a.y))
    }
}

@Composable
private fun ActionHalf(vm: SinkingMineViewModel, modifier: Modifier) {
    Box(
        modifier
            .semantics { contentDescription = "Tap to jump, flick to dash" }
            .pointerInput(Unit) {
                val flick = FlickDistance.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    vm.holdJump(true)
                    var dashed = false
                    do {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        val dx = change.position.x - down.position.x
                        val fast = change.uptimeMillis - down.uptimeMillis <= FLICK_MILLIS
                        if (!dashed && fast && abs(dx) > flick && abs(dx) > abs(change.position.y - down.position.y)) {
                            dashed = true
                            vm.flick(if (dx > 0) 1 else -1)
                        }
                        change.consume()
                    } while (change.pressed)
                    vm.holdJump(false)
                }
            },
    )
}

/** Dimmed shaft with Resume and Quit. A tap anywhere else also resumes. */
@Composable
private fun PauseScreen(onResume: () -> Unit, onQuit: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xC70B0E22))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onResume)
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Text("PAUSED", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold, fontFamily = Mono, letterSpacing = 7.sp)
        Text("TAP TO RESUME", color = Arcade.Dim, fontSize = 12.sp, fontFamily = Mono, letterSpacing = 2.4.sp)
        ArcadeButton("Resume", onResume)
        ArcadeButton("Quit to picker", onQuit, tone = ArcadeButtonTone.Quiet)
    }
}
