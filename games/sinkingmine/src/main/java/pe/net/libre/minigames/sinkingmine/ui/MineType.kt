package pe.net.libre.minigames.sinkingmine.ui

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import pe.net.libre.minigames.sinkingmine.R

/** JetBrains Mono: numbers and in-game text. */
val MineMono = FontFamily(
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
)

/** Nunito is one variable font, so each weight is the same file with a different axis value. */
@OptIn(ExperimentalTextApi::class)
fun nunito(weight: Int): FontFamily = FontFamily(
    Font(R.font.nunito, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight))),
)

val MineLabel = nunito(700)

/** hud.value: JetBrains Mono Bold 18, tabular so the digits don't jitter as the height climbs. */
val HudValue = TextStyle(
    fontFamily = MineMono, fontWeight = FontWeight.Bold, fontSize = 18.sp, fontFeatureSettings = "tnum",
)

/** hud.unit: 12 sp next to a value. */
val HudUnit = TextStyle(fontFamily = MineLabel, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)

/** caption: JetBrains Mono 11 sp, caps, 0.1 em tracking. */
val Caption = TextStyle(
    fontFamily = MineMono, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.1.sp,
)
