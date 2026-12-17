package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.core.ui.GameCanvas
import pe.net.libre.minigames.core.ui.components.ArcadeButton
import pe.net.libre.minigames.core.ui.components.ArcadeButtonTone
import pe.net.libre.minigames.sinkingmine.SinkingMineViewModel
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld

/** The flip button's centre, as a share of the screen's height (520 of 800 dp in the design). */
private const val FLIP_CENTRE = 0.65f

/** Flip is 14 dp from the right edge in the design. Its outer box already has the 8 dp dead margin. */
private val FlipEdge = 14.dp

/**
 * The play screen. [reducedMotion] and [hapticsEnabled] are the settings it reads: the screen applies them to the
 * view model and the haptics, so the settings screen only has to pass its two values here.
 */
@Composable
fun PlayScreen(
    vm: SinkingMineViewModel,
    onQuit: () -> Unit,
    reducedMotion: Boolean = false,
    hapticsEnabled: Boolean = true,
) {
    val sprites = rememberSprites()
    val haptics = rememberMineHaptics()
    DisposableEffect(vm, haptics) {
        vm.feedback = haptics
        onDispose {
            vm.feedback = null
            haptics.stop()
        }
    }
    SideEffect {
        vm.reducedMotion = reducedMotion
        haptics.enabled = hapticsEnabled
    }
    val palette = MinePalette.Default
    val density = LocalDensity.current
    val topInset = WindowInsets.safeDrawing.getTop(density).toFloat()
    val style = remember(palette, topInset) { MineStyle(palette, topInset) }
    CompositionLocalProvider(LocalMinePalette provides palette) {
        BoxWithConstraints(Modifier.fillMaxSize().background(palette.world)) {
            // The shaft always spans the full width, so a taller screen just sees more of it.
            LaunchedEffect(maxWidth, maxHeight) {
                vm.setViewHeight(SinkingMineWorld.WIDTH * with(density) { maxHeight.toPx() / maxWidth.toPx() })
            }
            GameCanvas(
                running = vm.running,
                loop = vm.loop,
                onStep = vm::step,
                modifier = Modifier.fillMaxSize(),
            ) { drawMine(vm.world, vm.fx, vm.cues, vm.loop.alpha, sprites, style, vm.flipFade) }

            // Under the HUD and the buttons, which keep their own touches. Input locks the moment Moth dies.
            if (vm.running && !vm.dying) GestureLayer(vm)

            HudLayer(vm, sprites, reducedMotion, maxHeight)
            // A dying Moth takes no taps, including the ones on the fading buttons.
            if (vm.dying) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } })
            if (vm.paused) PauseScreen(palette, onResume = vm::resume, onQuit = onQuit)
        }
    }
}

/** The HUD and its buttons. The whole layer fades out over 300 to 700 ms of the death. */
@Composable
private fun HudLayer(vm: SinkingMineViewModel, sprites: Sprites, reducedMotion: Boolean, screenHeight: Dp) {
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = vm.hudAlpha() }) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            HudRows(vm.hud, sprites, reducedMotion = reducedMotion)
            if (vm.showHints && vm.running && !vm.dying) GestureHints(Modifier.align(Alignment.BottomCenter))
            PauseButton(sprites.iconPause, onClick = vm::pause, modifier = Modifier.align(Alignment.TopEnd))
        }
        if (vm.running) {
            FlipButton(
                sprites.iconFlip, vm.hud, onPress = vm::flip, reducedMotion = reducedMotion,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(
                        x = -(FlipEdge - ButtonMargin),
                        y = screenHeight * FLIP_CENTRE - (FlipSize / 2 + ButtonMargin),
                    ),
            )
        }
    }
}

/** Dimmed shaft with Resume and Quit. A tap anywhere else also resumes. */
@Composable
private fun PauseScreen(palette: MinePalette, onResume: () -> Unit, onQuit: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.world.copy(alpha = 0.78f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onResume,
            )
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Text(
            "PAUSED", color = palette.text, fontSize = 34.sp, fontWeight = FontWeight.Bold,
            fontFamily = MineMono, letterSpacing = 7.sp,
        )
        Text(
            "TAP TO RESUME", color = palette.textDisabled, fontSize = 12.sp,
            fontFamily = MineMono, letterSpacing = 2.4.sp,
        )
        ArcadeButton("Resume", onResume)
        ArcadeButton("Quit to picker", onQuit, tone = ArcadeButtonTone.Quiet)
    }
}
