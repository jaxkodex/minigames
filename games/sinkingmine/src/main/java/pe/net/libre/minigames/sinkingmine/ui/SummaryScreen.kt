package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pe.net.libre.minigames.sinkingmine.RunResult
import pe.net.libre.minigames.sinkingmine.fx.SummaryTimeline
import pe.net.libre.minigames.sinkingmine.logic.GhostPack
import pe.net.libre.minigames.sinkingmine.logic.causeLine
import pe.net.libre.minigames.sinkingmine.logic.ghostsDelta
import pe.net.libre.minigames.sinkingmine.logic.timeText
import kotlin.math.roundToInt

/** Row timings. The rest of the timeline (700 ms into the spec's 1.4 s) is in [SummaryTimeline]. */
private const val ROW_STAGGER_MS = 60
private const val ROW_MS = 160
private const val BOB_MS = 1800
private val RiseDistance = 12.dp

private const val CHIP_PEAK = 1.1f
private const val CHIP_RISE_MS = 180
private const val CHIP_SETTLE_MS = 120

private const val TIDE_TOP = 0.43f
private const val GROUND_TINT = 0.06f
private const val HAZARD_SUNK = 0.62f
private const val MOTH_SHARE = 0.42f
/** Where the dead Moth's middle sits under the top of the tide tile, as a share of its height. */
private const val DEAD_SINK = -0.12f
private const val DEAD_TILT = 70f
private const val ROW_COUNT = 4

private val BigNumber = TextStyle(
    fontFamily = MineMono, fontWeight = FontWeight.Bold, fontSize = 64.sp, lineHeight = 64.sp,
    fontFeatureSettings = "tnum",
)

/**
 * The run summary over the shaft: Moth half in the tide, "RUN OVER", the height counting up, the cause,
 * four rows, Retry and Menu. It fades in over the frozen play screen. Taps on the buttons are ignored until
 * [SummaryTimeline.readyMs] after it appears (1.4 s after the hit), when Retry takes focus. [onRetry] runs after the
 * slide-down. With [reducedMotion] there is no count-up, row stagger, chip pop, slide or bobbing Moth: the whole
 * screen fades in over 200 ms, takes taps then, and cross-fades out over 150 ms on Retry.
 */
@Composable
internal fun SummaryScreen(
    result: RunResult,
    onRetry: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
) {
    val timeline = remember(reducedMotion) { SummaryTimeline(reducedMotion) }
    val sprites = rememberSprites()
    var ready by remember { mutableStateOf(false) }
    val leave = remember { Animatable(0f) }
    val overlay = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val retryFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { overlay.animateTo(1f, tween(timeline.fadeInMs, easing = LinearEasing)) }
    LaunchedEffect(Unit) {
        delay(timeline.readyMs.toLong())
        ready = true
        runCatching { retryFocus.requestFocus() }
    }
    val retry = {
        if (ready && leave.value == 0f) {
            scope.launch {
                leave.animateTo(1f, tween(timeline.leaveMs, easing = FastOutSlowInEasing))
                onRetry()
            }
        }
    }
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                if (reducedMotion) {
                    alpha = overlay.value * (1f - leave.value)
                } else {
                    translationY = leave.value * size.height
                }
            }
            // Swallows touches that miss a button, so nothing reaches the frozen game underneath.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
    ) {
        SummaryScene(
            sprites, reducedMotion,
            Modifier.fillMaxSize().graphicsLayer { alpha = if (reducedMotion) 1f else overlay.value },
        )
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
            SummaryHeader(result, timeline)
            Spacer(Modifier.weight(1f))
            SummaryBody(result, timeline, retryFocus, onRetry = { retry() }, onMenu = { if (ready) onMenu() })
        }
    }
}

/** The shaft above the tide, the striped band, and Moth on its side half sunk in it. */
@Composable
private fun SummaryScene(s: Sprites, reducedMotion: Boolean, modifier: Modifier = Modifier) {
    val p = LocalMinePalette.current
    val bob = if (reducedMotion) 0f else mothBob()
    val ground = if (p.stripedHazard) p.world else lerp(p.world, p.hazard, GROUND_TINT)
    Canvas(modifier.background(ground)) {
        val top = size.height * TIDE_TOP
        val bgH = s.bg.height * size.width / s.bg.width
        drawSprite(s.bg, 0f, top - bgH, size.width, bgH)
        drawRect(p.world.copy(alpha = 0.6f), size = Size(size.width, top))
        val hh = size.width * s.hazard.height / s.hazard.width
        val hazardTop = top - hh * HAZARD_SUNK
        val m = size.width * MOTH_SHARE
        // Tipped 70 degrees as the design's dead state, drawn before the tide so the slime covers its lower half.
        val cx = size.width * 0.62f
        val cy = hazardTop + hh * DEAD_SINK + bob * m * 0.03f
        rotate(DEAD_TILT + bob * 4f, Offset(cx, cy)) {
            drawSprite(s.dead, cx - m / 2, cy - m / 2, m, m)
        }
        if (p.stripedHazard) {
            drawSceneStripes(p, hazardTop + hh * HAZARD_SURFACE_FROM, hazardTop + hh)
        } else {
            drawSprite(s.hazard, 0f, hazardTop, size.width, hh)
        }
    }
}

/** The dead Moth's slow bob, -1 to 1 and back. */
@Composable
private fun mothBob(): Float {
    val waves = rememberInfiniteTransition(label = "waves")
    val bob by waves.animateFloat(
        -1f, 1f, infiniteRepeatable(tween(BOB_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob",
    )
    return bob
}

@Composable
private fun SummaryHeader(result: RunResult, timeline: SummaryTimeline) {
    val p = LocalMinePalette.current
    val shown = remember { Animatable(if (timeline.countMs == 0) result.meters.toFloat() else 0f) }
    LaunchedEffect(result.meters) {
        if (timeline.countMs == 0) {
            shown.snapTo(result.meters.toFloat())
        } else {
            shown.animateTo(result.meters.toFloat(), tween(timeline.countMs, easing = LinearOutSlowInEasing))
        }
    }
    Column(Modifier.padding(top = 36.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("RUN OVER", style = Caption.copy(fontSize = 13.sp, letterSpacing = 3.sp), color = p.hazard)
            if (result.daily) {
                Row(Modifier, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                    Diamond(p.grip, Modifier.size(8.dp))
                    Text("DAILY SHAFT", style = Caption.copy(letterSpacing = 2.sp), color = p.grip)
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
            // The final number sits invisible underneath, so "m" stays put while the digits count up.
            Box {
                Text("${result.meters}", style = BigNumber, color = p.text.copy(alpha = 0f))
                Text("${shown.value.roundToInt()}", style = BigNumber, color = p.text)
            }
            Text(
                "m", color = p.textSecondary, fontFamily = MineMono, fontWeight = FontWeight.Bold, fontSize = 24.sp,
                modifier = Modifier.padding(start = 8.dp, bottom = 10.dp),
            )
        }
        if (result.rank == 0) NewBestChip(gainOver(result), timeline)
    }
}

/** NEW BEST with the gain over the old best. It pops to 1.1x and settles when the rows start to arrive. */
@Composable
private fun NewBestChip(gain: Int, timeline: SummaryTimeline) {
    val p = LocalMinePalette.current
    val pop = remember { Animatable(if (timeline.reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (timeline.reduced) return@LaunchedEffect
        delay(timeline.rowsFromMs.toLong())
        pop.animateTo(CHIP_PEAK, tween(CHIP_RISE_MS, easing = FastOutSlowInEasing))
        pop.animateTo(1f, tween(CHIP_SETTLE_MS, easing = FastOutSlowInEasing))
    }
    Row(
        Modifier
            .padding(top = 6.dp)
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
                alpha = pop.value.coerceAtMost(1f)
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .clip(CircleShape)
            .background(p.cyan)
            .padding(horizontal = 14.dp, vertical = 5.dp),
    ) {
        Text(
            if (gain > 0) "\u25B2 NEW BEST +$gain m" else "\u25B2 NEW BEST",
            style = Caption.copy(fontSize = 13.sp, letterSpacing = 1.sp), color = p.world,
        )
    }
}

/** Height gained over the best before this run. 0 on a first run, where there is nothing to gain over. */
internal fun gainOver(r: RunResult): Int = r.previousBest?.let { (r.meters - it).coerceAtLeast(0) } ?: 0

@Composable
private fun SummaryBody(
    result: RunResult,
    timeline: SummaryTimeline,
    retryFocus: FocusRequester,
    onRetry: () -> Unit,
    onMenu: () -> Unit,
) {
    val p = LocalMinePalette.current
    val gain = gainOver(result)
    val best = maxOf(result.meters, result.previousBest ?: 0)
    val ghostGain = ghostsDelta(result.ghostsOutlasted, result.previousBestGhosts)
    Reveal(0, timeline) {
        Text(
            causeLine(result.meters, result.besideGrip, result.gripOrdinal), color = p.textSecondary,
            fontFamily = NunitoSemiBold, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Reveal(1, timeline) { StatRow("Best", "$best m", if (result.rank == 0 && gain > 0) "+$gain" else null) }
        Reveal(2, timeline) { StatRow("Time", timeText(result.seconds)) }
        Reveal(3, timeline) {
            val outlasted = "${result.ghostsOutlasted} / ${GhostPack.GHOST_COUNT}"
            StatRow("Ghosts outlasted", outlasted, ghostGain?.let { "+$it" })
        }
        Reveal(ROW_COUNT, timeline) { StatRow("Flips used", "${result.flips}") }
    }
    Spacer(Modifier.height(36.dp))
    Reveal(ROW_COUNT + 1, timeline) {
        MineButton("Retry", onRetry, Modifier.fillMaxWidth().focusRequester(retryFocus))
    }
    Spacer(Modifier.height(12.dp))
    Reveal(ROW_COUNT + 1, timeline) { MineButton("Menu", onMenu, Modifier.fillMaxWidth(), ButtonKind.Outline) }
    Spacer(Modifier.height(28.dp))
}

/** Slides [content] up 12 dp and fades it in, [index] steps of 60 ms after the rows start. Shown at once if reduced. */
@Composable
private fun Reveal(index: Int, timeline: SummaryTimeline, content: @Composable () -> Unit) {
    val t = remember { Animatable(if (timeline.reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (timeline.reduced) return@LaunchedEffect
        delay((timeline.rowsFromMs + index * ROW_STAGGER_MS).toLong())
        t.animateTo(1f, tween(ROW_MS, easing = LinearOutSlowInEasing))
    }
    Box(
        Modifier.graphicsLayer {
            alpha = t.value
            translationY = (1f - t.value) * RiseDistance.toPx()
        },
    ) { content() }
}

@Composable
private fun StatRow(label: String, value: String, delta: String? = null) {
    val p = LocalMinePalette.current
    val numbers = TextStyle(fontFamily = MineMono, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(p.surface)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = p.textSecondary, style = RowLabel.copy(fontSize = 15.sp), modifier = Modifier.weight(1f))
        Text(
            value, color = p.text, style = numbers.copy(fontSize = 22.sp), modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
        )
        Text(
            if (delta != null) "\u25B2 $delta" else "", color = p.cyan, style = numbers.copy(fontSize = 13.sp),
            textAlign = TextAlign.End, modifier = Modifier.weight(0.6f),
        )
    }
}
