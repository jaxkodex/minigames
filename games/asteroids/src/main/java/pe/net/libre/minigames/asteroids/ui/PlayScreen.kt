package pe.net.libre.minigames.asteroids.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.asteroids.AsteroidsViewModel
import pe.net.libre.minigames.core.ui.GameCanvas
import pe.net.libre.minigames.core.ui.components.ArcadeButton
import pe.net.libre.minigames.core.ui.components.ArcadeButtonTone
import pe.net.libre.minigames.core.ui.components.ArcadeStat
import pe.net.libre.minigames.core.ui.theme.Arcade
import kotlin.math.atan2

/** Six digits with a thousands comma, like the cabinet: 004,250. */
fun formatScore(score: Long): String = "%03d,%03d".format(score / 1000, score % 1000)

@Composable
fun PlayScreen(vm: AsteroidsViewModel, onQuit: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Arcade.Ground)) {
        // The board is the whole screen. HUD and pads float over it, as in the design.
        GameCanvas(
            running = vm.running,
            loop = vm.loop,
            onStep = vm::step,
            modifier = Modifier.fillMaxSize(),
        ) { drawWorld(vm.world) }

        // Under the HUD, so the pause button still gets its taps.
        if (vm.running) GestureLayer(vm)

        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Hud(vm)
        }

        if (vm.paused) PauseScreen(onResume = vm::resume, onQuit = onQuit)
    }
}

@Composable
private fun Hud(vm: AsteroidsViewModel) {
    val hud = vm.hud
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            ArcadeStat("Score", formatScore(hud.score.toLong()))
            ArcadeStat("Wave", "%02d".format(hud.wave))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.semantics { contentDescription = "${hud.lives} lives" },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // More than 5 would crowd the pause button, so past that the icons stop growing.
                repeat(hud.lives.coerceIn(0, 5)) { LifeIcon() }
            }
            PauseButton(onClick = vm::pause)
        }
    }
}

@Composable
private fun LifeIcon() {
    Canvas(Modifier.size(width = 18.dp, height = 20.dp)) {
        val s = size.width / 24f
        translate(size.width / 2, size.height * 0.53f) {
            drawPath(shipPath(s), Arcade.Vector, style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
private fun PauseButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .size(48.dp)
            .semantics { contentDescription = "Pause" }
            .border(2.dp, Arcade.Dim, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val bar = Size(size.width * 0.22f, size.height * 0.78f)
            val r = CornerRadius(size.width * 0.06f)
            drawRoundRect(Arcade.Vector, Offset(size.width * 0.17f, size.height * 0.11f), bar, r)
            drawRoundRect(Arcade.Vector, Offset(size.width * 0.61f, size.height * 0.11f), bar, r)
        }
    }
}

/** Below this distance from the touch point the stick does nothing. */
private val DeadZone = 24.dp

/** The stick follows the thumb once it is dragged this far, so reversing never needs a long swipe back. */
private val StickRadius = 56.dp

/**
 * Two invisible halves. Left: a floating stick where the touch lands. Dragging points the ship that
 * way, and pushing past the dead zone fires the engine. Right: touch to shoot, hold to keep shooting.
 */
@Composable
private fun GestureLayer(vm: AsteroidsViewModel) {
    Row(Modifier.fillMaxSize()) {
        StickHalf(vm, Modifier.weight(1f).fillMaxHeight())
        FireHalf(vm, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun StickHalf(vm: AsteroidsViewModel, modifier: Modifier) {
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
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    var delta = change.position - origin
                    val dist = delta.getDistance()
                    if (dist > radius) {
                        // Drag the anchor along so the stick stays within reach.
                        origin += delta * ((dist - radius) / dist)
                        delta = change.position - origin
                        anchor = origin
                    }
                    thumb = change.position
                    val pushing = delta.getDistance() > dead
                    // 0 is up and angles grow clockwise, matching the ship.
                    vm.aim(if (pushing) atan2(delta.x, -delta.y) else null, pushing)
                    change.consume()
                } while (true)
                anchor = null
                vm.aim(null, false)
            }
        },
    ) {
        val a = anchor ?: return@Canvas
        val dead = DeadZone.toPx()
        drawCircle(Arcade.Dim, radius = StickRadius.toPx(), center = a, style = Stroke(1.5.dp.toPx()))
        drawCircle(Arcade.Dim.copy(alpha = 0.6f), radius = dead, center = a, style = Stroke(1.dp.toPx()))
        val d = thumb - a
        val reach = StickRadius.toPx()
        val clamped = if (d.getDistance() > reach) d * (reach / d.getDistance()) else d
        drawCircle(Arcade.Vector.copy(alpha = 0.5f), radius = 14.dp.toPx(), center = a + clamped)
    }
}

@Composable
private fun FireHalf(vm: AsteroidsViewModel, modifier: Modifier) {
    var down by remember { mutableStateOf(false) }
    Box(
        modifier
            .semantics { contentDescription = "Touch to fire" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val first = awaitFirstDown()
                    down = true
                    vm.holdFire(true)
                    first.consume()
                    waitForUpOrCancellation()
                    down = false
                    vm.holdFire(false)
                }
            },
    ) {
        // Faint hint so the right half doesn't feel dead.
        if (down) Box(Modifier.fillMaxSize().background(Arcade.Vector.copy(alpha = 0.03f)))
    }
}

/** Dimmed board with Resume and Quit. A tap anywhere else also resumes. */
@Composable
private fun PauseScreen(onResume: () -> Unit, onQuit: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Arcade.Ground.copy(alpha = 0.78f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onResume)
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Text(
            "PAUSED", color = Arcade.Vector, fontSize = 34.sp, fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace, letterSpacing = 7.sp,
        )
        Text(
            "TAP TO RESUME", color = Arcade.Dim, fontSize = 12.sp,
            fontFamily = FontFamily.Monospace, letterSpacing = 2.4.sp,
        )
        Box(Modifier.size(2.dp))
        ArcadeButton("Resume", onResume)
        ArcadeButton("Quit to picker", onQuit, tone = ArcadeButtonTone.Quiet)
    }
}
