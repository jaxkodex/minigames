package pe.net.libre.minigames.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import pe.net.libre.minigames.core.engine.FixedStepLoop

/**
 * A canvas that drives a real-time game. While [running], every display frame advances
 * [loop] and calls [onStep] once per fixed step, then redraws with [draw].
 *
 * Only the draw phase reads the frame counter, so composition and layout don't rerun per frame.
 * When [running] turns false the loop stops but the last frame stays on screen.
 */
@Composable
fun GameCanvas(
    running: Boolean,
    loop: FixedStepLoop,
    onStep: () -> Unit,
    modifier: Modifier = Modifier,
    draw: DrawScope.() -> Unit,
) {
    var frame by remember { mutableLongStateOf(0L) }
    val step by rememberUpdatedState(onStep)
    LaunchedEffect(running, loop) {
        if (!running) return@LaunchedEffect
        loop.reset()
        while (true) {
            withFrameNanos { nanos ->
                loop.advance(nanos) { step() }
                frame++
            }
        }
    }
    Canvas(modifier) {
        frame // read here so only drawing is invalidated
        draw()
    }
}
