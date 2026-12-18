package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import pe.net.libre.minigames.sinkingmine.data.MineSettings
import kotlin.math.roundToInt

private val RowPad = 16.dp

/**
 * Sound sliders, haptics, accessibility toggles, and the data rows. Changes go out through [onChange] at once;
 * [best] is the saved best height for the reset row.
 */
@Composable
internal fun SettingsScreen(
    settings: MineSettings,
    best: Long?,
    onChange: (MineSettings) -> Unit,
    onResetBest: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalMinePalette.current
    var confirmReset by remember { mutableStateOf(false) }
    var showCredits by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().background(p.world).safeDrawingPadding().padding(horizontal = 24.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(
                "Settings", style = ScreenTitle, color = p.text,
                modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
            )
            SectionLabel("SOUND")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VolumeRow("Music", settings.music) { onChange(settings.copy(music = it)) }
                VolumeRow("Effects", settings.effects) { onChange(settings.copy(effects = it)) }
                Text(
                    "Sound effects are coming soon. The Effects slider saves your choice for then.",
                    color = p.textDisabled, fontFamily = NunitoSemiBold, fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                ToggleRow("Haptics", settings.haptics) { onChange(settings.copy(haptics = it)) }
            }
            SectionLabel("ACCESSIBILITY")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToggleRow("Colorblind mode", settings.colorblind) { onChange(settings.copy(colorblind = it)) }
                ToggleRow("Reduced motion", settings.reducedMotion) { onChange(settings.copy(reducedMotion = it)) }
            }
            SectionLabel("DATA")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val bestText = best?.let { "$it m" } ?: "--"
                ActionRow("Reset best height", bestText, enabled = best != null) { confirmReset = true }
                ActionRow("Privacy and credits", null) { showCredits = true }
            }
        }
        MineButton("Back", onBack, Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 24.dp), ButtonKind.Outline)
    }
    if (confirmReset) {
        ConfirmResetDialog(best, onCancel = { confirmReset = false }, onConfirm = {
            confirmReset = false
            onResetBest()
        })
    }
    if (showCredits) CreditsDialog(onClose = { showCredits = false })
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text, style = Caption, color = LocalMinePalette.current.cyan,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp, start = 2.dp),
    )
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .background(LocalMinePalette.current.surface, RoundedCornerShape(RowRadius))
            .padding(RowPad),
    ) { content() }
}

@Composable
private fun VolumeRow(label: String, value: Int, onChange: (Int) -> Unit) {
    val p = LocalMinePalette.current
    Card {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = RowLabel, color = p.text, modifier = Modifier.weight(1f))
                Text("$value%", style = RowValue, color = p.textSecondary)
            }
            VolumeSlider(label, value, onChange)
        }
    }
}

/** A 0 to 100 slider: cyan fill, pale thumb with a cyan ring. Touch anywhere on it to set the value. */
@Composable
private fun VolumeSlider(label: String, value: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalMinePalette.current
    val latest = rememberUpdatedState(onChange)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(28.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..MineSettings.MAX_VOLUME.toFloat(), 0)
                setProgress { target ->
                    latest.value(target.roundToInt().coerceIn(0, MineSettings.MAX_VOLUME))
                    true
                }
            }
            .pointerInput(Unit) {
                val pad = THUMB_RADIUS.dp.toPx()
                fun at(x: Float): Int {
                    val share = ((x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f)
                    return (share * MineSettings.MAX_VOLUME).roundToInt()
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    latest.value(at(down.position.x))
                    down.consume()
                    drag(down.id) {
                        latest.value(at(it.position.x))
                        it.consume()
                    }
                }
            },
    ) {
        val pad = THUMB_RADIUS.dp.toPx()
        val track = 6.dp.toPx()
        val cy = size.height / 2f
        val x = pad + (size.width - 2 * pad) * value / MineSettings.MAX_VOLUME
        drawLine(p.wall, Offset(pad, cy), Offset(size.width - pad, cy), track, StrokeCap.Round)
        if (value > 0) drawLine(p.cyan, Offset(pad, cy), Offset(x, cy), track, StrokeCap.Round)
        drawCircle(p.cyan, pad, Offset(x, cy))
        drawCircle(p.text, pad - 3.dp.toPx(), Offset(x, cy))
    }
}

private const val THUMB_RADIUS = 12

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalMinePalette.current
    val shape = RoundedCornerShape(RowRadius)
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(p.surface, shape)
            .clickable(role = Role.Switch) { onChange(!checked) }
            .semantics(mergeDescendants = true) { stateDescription = if (checked) "On" else "Off" }
            .padding(horizontal = RowPad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = RowLabel, color = p.text, modifier = Modifier.weight(1f))
        SwitchGlyph(checked)
    }
}

/** The switch shows its state by shape as well as color: a check in the thumb when on, a dash when off. */
@Composable
private fun SwitchGlyph(checked: Boolean) {
    val p = LocalMinePalette.current
    Box(
        Modifier
            .width(52.dp)
            .height(32.dp)
            .background(if (checked) p.cyan else p.wall, CircleShape)
            .padding(4.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Canvas(Modifier.size(24.dp).background(p.text, CircleShape)) {
            val c = size.center
            val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
            val ink = p.world
            if (checked) {
                val u = size.width / 24f
                val tick = androidx.compose.ui.graphics.Path().apply {
                    moveTo(c.x - 4.5f * u, c.y + 0.5f * u)
                    lineTo(c.x - 1.5f * u, c.y + 3.5f * u)
                    lineTo(c.x + 4.5f * u, c.y - 3f * u)
                }
                drawPath(tick, ink, style = stroke)
            } else {
                val half = 4.dp.toPx()
                drawLine(ink, Offset(c.x - half, c.y), Offset(c.x + half, c.y), stroke.width, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun ActionRow(label: String, value: String?, enabled: Boolean = true, onClick: () -> Unit) {
    val p = LocalMinePalette.current
    val shape = RoundedCornerShape(RowRadius)
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(p.surface, shape)
            .border(1.dp, p.chipBorder, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = RowPad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label, color = if (enabled) p.text else p.textDisabled, fontFamily = MineLabel,
            fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f),
        )
        if (value != null) Text(value, style = RowValue, color = p.textSecondary)
    }
}

@Composable
private fun SheetDialog(onClose: () -> Unit, title: String, content: @Composable () -> Unit) {
    val p = LocalMinePalette.current
    val shape = RoundedCornerShape(ButtonRadius)
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().background(p.surface, shape).border(1.dp, p.chipBorder, shape).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                title, color = p.text, fontFamily = NunitoExtraBold, fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
            )
            content()
        }
    }
}

@Composable
private fun BodyText(text: String) {
    Text(
        text, color = LocalMinePalette.current.textSecondary,
        style = RowLabel.copy(fontSize = 14.sp, lineHeight = 20.sp),
    )
}

@Composable
private fun ConfirmResetDialog(best: Long?, onCancel: () -> Unit, onConfirm: () -> Unit) {
    val p = LocalMinePalette.current
    SheetDialog(onCancel, "Reset best height?") {
        BodyText("Your best of ${best ?: 0} m is cleared. This can't be undone. Settings stay as they are.")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MineButton("Cancel", onCancel, Modifier.weight(1f), ButtonKind.Outline)
            ResetConfirmButton(onConfirm, p.hazard, Modifier.weight(1f))
        }
    }
}

/** The destructive choice: a hazard-colored outline, like nothing else on these screens. */
@Composable
private fun ResetConfirmButton(onClick: () -> Unit, color: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(ButtonRadius)
    Box(
        modifier
            .height(MenuButtonHeight)
            .clip(shape)
            .border(2.dp, color, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("Reset", color = color, fontFamily = NunitoExtraBold, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
    }
}

@Composable
private fun CreditsDialog(onClose: () -> Unit) {
    SheetDialog(onClose, "Privacy and credits") {
        BodyText("Sinking Mine works fully offline. It collects no data and sends none.")
        BodyText("The fonts are JetBrains Mono and Nunito, under the SIL Open Font License.")
        BodyText("The art was made for this game.")
        MineButton("Close", onClose, Modifier.fillMaxWidth(), ButtonKind.Outline)
    }
}
