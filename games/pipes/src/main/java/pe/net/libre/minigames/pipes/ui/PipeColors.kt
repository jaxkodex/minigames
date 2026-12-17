package pe.net.libre.minigames.pipes.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Color roles from the design tokens (`--color-p-*`). Every state also has a shape, never color alone. */
data class PipeColors(
    val ground: Color,
    val card: Color,
    val grid: Color,
    val groove: Color,
    val rim: Color,
    val surface: Color,
    val line: Color,
    val water: Color,
    val glow: Color,
    val onWater: Color,
    val warm: Color,
    val warmEdge: Color,
    val onWarm: Color,
    val ok: Color,
    val okFill: Color,
    val onOk: Color,
    val warn: Color,
    val text: Color,
    val dim: Color,
    val dark: Boolean,
)

val DarkPipeColors = PipeColors(
    ground = Color(0xFF12111C), card = Color(0xFF1D1B2E), grid = Color(0xFF2A2842),
    groove = Color(0xFF0B0A14), rim = Color(0xFF706CA8), surface = Color(0xFF25223B),
    line = Color(0xFF2F2C4C), water = Color(0xFF4FD1FF), glow = Color(0x8C4FD1FF),
    onWater = Color(0xFF0B0A14), warm = Color(0xFFFFB04A), warmEdge = Color(0xFFFFB04A),
    onWarm = Color(0xFF1D1B2E), ok = Color(0xFF7DF2A6), okFill = Color(0xFF1E4A3A),
    onOk = Color(0xFF7DF2A6), warn = Color(0xFFFF6B8A), text = Color(0xFFEDEBFF),
    dim = Color(0xFF9996B8), dark = true,
)

val LightPipeColors = PipeColors(
    ground = Color(0xFFF1EFFB), card = Color(0xFFFFFFFF), grid = Color(0xFFDDD9F0),
    groove = Color(0xFFE2DEF4), rim = Color(0xFF8B86B5), surface = Color(0xFFFFFFFF),
    line = Color(0xFFD5D0EC), water = Color(0xFF0B6FD1), glow = Color(0x380B6FD1),
    onWater = Color(0xFFFFFFFF), warm = Color(0xFFFFC46B), warmEdge = Color(0xFFA86100),
    onWarm = Color(0xFF1E1B3A), ok = Color(0xFF12814F), okFill = Color(0xFFCDF5DD),
    onOk = Color(0xFF0B4D30), warn = Color(0xFFD6264F), text = Color(0xFF1E1B3A),
    dim = Color(0xFF5B5780), dark = false,
)

val LocalPipeColors = staticCompositionLocalOf { DarkPipeColors }

@Composable
fun pipeColors(): PipeColors = if (isSystemInDarkTheme()) DarkPipeColors else LightPipeColors
