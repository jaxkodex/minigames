package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.core.ui.components.ArcadeButton
import pe.net.libre.minigames.core.ui.components.ArcadeButtonTone
import pe.net.libre.minigames.core.ui.theme.Arcade
import pe.net.libre.minigames.sinkingmine.RunResult
import pe.net.libre.minigames.sinkingmine.logic.GhostPack
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Spacer

private val Mono = FontFamily.Monospace
private val Ground = Color(0xFF0B0E22)

/** The shaft background with the screen's content in front of it. */
@Composable
private fun ShaftScreen(sprites: Sprites, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Ground)) {
        Canvas(Modifier.fillMaxSize()) {
            val h = sprites.bg.height * size.width / sprites.bg.width
            drawSprite(sprites.bg, 0f, size.height - h, size.width, h)
            drawRect(Color(0x66080A18))
        }
        Box(Modifier.fillMaxSize().safeDrawingPadding()) { content() }
    }
}

@Composable
fun StartScreen(best: Long?, onPlay: () -> Unit, onQuit: () -> Unit) {
    val sprites = rememberSprites()
    ShaftScreen(sprites) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.padding(top = 56.dp).fillMaxWidth().aspectRatio(sprites.logo.width / sprites.logo.height.toFloat())) {
                drawSprite(sprites.logo, 0f, 0f, size.width, size.height)
            }
            // Moth hovers and breathes while it waits.
            val idle = rememberInfiniteTransition(label = "idle")
            val hover by idle.animateFloat(
                -1f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "hover",
            )
            Canvas(Modifier.weight(1f).fillMaxWidth()) {
                val s = minOf(size.width, size.height) * 0.9f
                val lift = hover * s * 0.03f
                val pivot = Offset(size.width / 2, (size.height + s) / 2)
                scale(1f - hover * 0.015f, 1f + hover * 0.025f, pivot) {
                    rotate(hover * 2f, pivot) {
                        drawSprite(sprites.idle, (size.width - s) / 2, (size.height - s) / 2 - lift, s, s)
                    }
                }
            }
            Text(
                if (best != null) "BEST  $best m" else "SLIME RISES. CLIMB.",
                color = Arcade.Dim, fontSize = 12.sp, fontFamily = Mono, letterSpacing = 2.4.sp,
                modifier = Modifier.padding(bottom = 18.dp),
            )
            Column(Modifier.padding(bottom = 48.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ArcadeButton("Play", onPlay, Modifier.fillMaxWidth(), ArcadeButtonTone.Solid)
                ArcadeButton("Picker", onQuit, Modifier.fillMaxWidth(), ArcadeButtonTone.Quiet)
            }
        }
    }
}

private val OverGround = Color(0xFF12080F)
private val CardFill = Color(0xFF131A33)
private val Coral = Color(0xFFFF6B8A)
private val Cyan = Color(0xFF7DF9FF)
private val CyanLip = Color(0xFF3FB9C4)
private val Lavender = Color(0xFF9C8FD6)
private val Soft = Color(0xFFC9C6E8)

/** Header with the shaft, the slime and a fallen Moth, then the run's numbers. */
@Composable
fun GameOverScreen(result: RunResult, onPlayAgain: () -> Unit, onQuit: () -> Unit) {
    val sprites = rememberSprites()
    val waves = rememberInfiniteTransition(label = "waves")
    val bob by waves.animateFloat(
        -1f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob",
    )
    Box(Modifier.fillMaxSize().background(OverGround)) {
        Canvas(Modifier.fillMaxSize()) {
            val top = size.height * 0.43f
            val bgH = sprites.bg.height * size.width / sprites.bg.width
            drawSprite(sprites.bg, 0f, top - bgH, size.width, bgH)
            drawRect(Color(0x99080A18), size = Size(size.width, top))
            val hh = size.width * sprites.hazard.height / sprites.hazard.width
            drawSprite(sprites.hazard, 0f, top - hh * 0.62f, size.width, hh)
            val m = size.width * 0.42f
            // The dead pose lies on its side, so it sits low on the slime with its centre just above it.
            val my = top - hh * 0.62f - m * 0.78f + bob * m * 0.03f
            rotate(bob * 4f, Offset(size.width * 0.5f + m / 2, my + m / 2)) {
                drawSprite(sprites.dead, size.width * 0.5f, my, m, m)
            }
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
            Text(
                "RUN OVER", color = Coral, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                fontFamily = Mono, letterSpacing = 3.sp, modifier = Modifier.padding(top = 36.dp),
            )
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
                Text("${result.meters}", color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Bold, fontFamily = Mono)
                Text("m", color = Lavender, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = Mono, modifier = Modifier.padding(start = 6.dp, bottom = 12.dp))
            }
            val gain = gain(result)
            if (result.rank == 0) NewBestPill(if (gain > 0) "+$gain m" else "")
        }
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Text(
                "Caught by the tide at ${result.meters} m.", color = Soft, fontSize = 14.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            )
            val best = maxOf(result.meters, result.previousBest ?: 0)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatRow("Best", "$best m", if (result.rank == 0 && gain(result) > 0) "+${gain(result)}" else null)
                StatRow("Time", "%d:%02d".format(result.seconds / 60, result.seconds % 60))
                StatRow("Ghosts outlasted", "${result.ghostsOutlasted} / ${GhostPack.GHOST_COUNT}")
                StatRow("Flips used", "${result.flips}")
            }
            Spacer(Modifier.height(36.dp))
            RetryButton(onPlayAgain)
            Spacer(Modifier.height(12.dp))
            MenuButton(onQuit)
            Spacer(Modifier.height(28.dp))
        }
    }
}

private fun gain(r: RunResult) = r.previousBest?.let { r.meters - it } ?: 0

@Composable
private fun NewBestPill(gain: String) {
    Row(
        Modifier.padding(top = 6.dp).clip(CircleShape).background(Cyan).padding(horizontal = 14.dp, vertical = 5.dp),
    ) {
        Text(
            "\u25B2 NEW BEST $gain".trim(), color = Color(0xFF0B1B2B), fontSize = 13.sp,
            fontWeight = FontWeight.Bold, fontFamily = Mono, letterSpacing = 1.sp,
        )
    }
}

@Composable
private fun StatRow(label: String, value: String, delta: String? = null) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(CardFill).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Soft, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = Mono, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        Text(
            if (delta != null) "\u25B2 $delta" else "", color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            fontFamily = Mono, textAlign = TextAlign.End, modifier = Modifier.weight(0.6f),
        )
    }
}

@Composable
private fun RetryButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxWidth().height(60.dp).background(CyanLip, shape).clickable(role = Role.Button, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(55.dp).background(Cyan, shape), contentAlignment = Alignment.Center) {
            Text("Retry", color = Color(0xFF0B1B2B), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun MenuButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier.fillMaxWidth().height(58.dp).border(2.dp, Lavender, shape).clip(shape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text("Menu", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold) }
}
