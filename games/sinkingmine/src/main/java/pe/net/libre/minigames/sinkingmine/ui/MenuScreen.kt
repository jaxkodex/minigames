package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.sinkingmine.logic.DailyStatus
import kotlin.math.min

/** The scene is laid out on a 360 x 300 dp frame and scaled to fit, anchored at the bottom. */
private const val SCENE_W = 360f
private const val SCENE_H = 300f
private const val MENU_MOTH = 88f
private const val MENU_ECHO = 80f
private const val BACKDROP_DIM = 0.55f
private const val HAZARD_TOP = 0.865f

/** What the menu's four buttons do. */
internal class MenuActions(
    val onPlay: () -> Unit,
    val onDaily: () -> Unit,
    val onSettings: () -> Unit,
    val onHowToPlay: () -> Unit,
)

/** Main menu: logo, the scene, best height, Play, the daily shaft, Settings and How to play. */
@Composable
internal fun MenuScreen(
    best: Long?,
    daily: DailyStatus,
    actions: MenuActions,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
) {
    val p = LocalMinePalette.current
    val sprites = rememberSprites()
    Box(modifier.fillMaxSize().background(p.world)) {
        Canvas(Modifier.fillMaxSize()) {
            drawShaftCover(sprites, p.world.copy(alpha = BACKDROP_DIM))
            // Stripes behind the bottom buttons are busier than the slime, so they sit fainter.
            drawHazardStrip(sprites, p, size.height * HAZARD_TOP, alpha = if (p.stripedHazard) 0.25f else 0.55f)
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(
                Modifier.padding(top = 24.dp, start = 45.dp, end = 45.dp).fillMaxWidth()
                    .aspectRatio(sprites.logo.width / sprites.logo.height.toFloat()),
            ) { drawSprite(sprites.logo, 0f, 0f, size.width, size.height) }
            MenuScene(sprites, reducedMotion, Modifier.weight(1f).fillMaxWidth())
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BestCard(best)
                MineButton("PLAY", actions.onPlay, Modifier.fillMaxWidth())
                DailyCard(daily, actions.onDaily)
            }
            Spacer(Modifier.height(28.dp))
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MineButton("Settings", actions.onSettings, Modifier.weight(1f), ButtonKind.Outline)
                MineButton("How to play", actions.onHowToPlay, Modifier.weight(1f), ButtonKind.Outline)
            }
        }
    }
}

/** Moth on a platform, hovering, with two ghosts over the shaft. */
@Composable
private fun MenuScene(s: Sprites, reducedMotion: Boolean, modifier: Modifier = Modifier) {
    val hover = if (reducedMotion) 0f else mothHover()
    Canvas(modifier) {
        val k = min(size.width / SCENE_W, size.height / SCENE_H)
        val ox = (size.width - SCENE_W * k) / 2f
        val oy = size.height - SCENE_H * k
        fun x(v: Float) = ox + v * k
        fun y(v: Float) = oy + v * k
        drawEcho(s.idle, x(115f), y(85f), MENU_ECHO * k)
        drawEcho(s.idle, x(268f), y(40f), MENU_ECHO * k, mirror = true)
        for ((left, walk) in SLABS) drawSlab(s, x(left), y(walk), SLAB_WIDTH * k)
        drawHoveringMoth(s, x(MOTH_X), y(MOTH_FEET), MENU_MOTH * k, hover)
    }
}

/** Moth's idle hover, -1 to 1 and back. */
@Composable
private fun mothHover(): Float {
    val idle = rememberInfiniteTransition(label = "idle")
    val hover by idle.animateFloat(
        -1f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "hover",
    )
    return hover
}

private val SLABS = listOf(40f to 43f, 200f to 103f, 61f to 194f, 111f to 233f)
private const val SLAB_WIDTH = 93f
private const val MOTH_X = 157f
private const val MOTH_FEET = 231f

/** Moth bobs, breathes and sways a little while it waits. [hover] runs from -1 to 1. */
private fun DrawScope.drawHoveringMoth(s: Sprites, cx: Float, feetY: Float, size: Float, hover: Float) {
    val pivot = Offset(cx, feetY)
    scale(1f - hover * 0.015f, 1f + hover * 0.025f, pivot) {
        rotate(hover * 2f, pivot) {
            drawMoth(s.idle, cx, feetY - hover * size * 0.03f, size)
        }
    }
}

@Composable
private fun BestCard(best: Long?) {
    val p = LocalMinePalette.current
    val shape = RoundedCornerShape(RowRadius + 2.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(60.dp)
            .background(p.surface, shape)
            .border(1.dp, p.chipBorder, shape)
            .padding(horizontal = 16.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = if (best != null) "Best height $best meters" else "No best height yet"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("BEST", style = Caption, color = p.textSecondary, modifier = Modifier.weight(1f))
        Text(
            best?.toString() ?: "--", color = p.text, fontFamily = MineMono, fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
        )
        if (best != null) {
            Text(" m", color = p.textSecondary, fontFamily = MineMono, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
    }
}

/** "Daily shaft" with its seed and time left, or "done" with the time to the next one. Done can't be tapped. */
@Composable
private fun DailyCard(daily: DailyStatus, onClick: () -> Unit) {
    val p = LocalMinePalette.current
    val shape = RoundedCornerShape(RowRadius + 2.dp)
    val tap = if (daily.done) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    Row(
        Modifier
            .fillMaxWidth()
            .height(MenuButtonHeight)
            .clip(shape)
            .border(2.dp, p.grip, shape)
            .then(tap)
            .padding(horizontal = 16.dp)
            .semantics(mergeDescendants = true) { contentDescription = "${daily.title}, ${daily.detail}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Diamond(p.grip, Modifier.size(12.dp))
        Text(
            daily.title, color = p.grip, fontFamily = NunitoExtraBold, fontWeight = FontWeight.ExtraBold,
            fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp).weight(1f), maxLines = 1,
        )
        Text(daily.detail, style = Caption.copy(letterSpacing = 0.sp), color = p.textSecondary, maxLines = 1)
    }
}

/** A filled diamond, the same shape as a flip pip. */
@Composable
internal fun Diamond(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val c = size.center
        val path = Path().apply {
            moveTo(c.x, 0f)
            lineTo(size.width, c.y)
            lineTo(c.x, size.height)
            lineTo(0f, c.y)
            close()
        }
        drawPath(path, color)
    }
}
