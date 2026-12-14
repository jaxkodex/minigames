package pe.net.libre.minigames.core.ui.theme

import androidx.compose.ui.graphics.Color

// House palette, taken from the slide puzzle design. Arcade games bring their own.

val Ground = Color(0xFFDFF4F1)
val Surface = Color(0xFFFFFFFF)
val Ink = Color(0xFF16323A)
val InkSoft = Color(0xFF4C6A72)
val Accent = Color(0xFFFF5A4E)
val AccentDeep = Color(0xFFD93A30)
val BlobYellow = Color(0xFFFFE3A3)
val BlobPink = Color(0xFFFFC4D9)
val Gold = Color(0xFFFFD23F)

/** Lower edge of white cards and soft buttons. */
val CardLip = Color(0x1A16323A)

/** Bright accent hues for tiles, confetti, and game cards. */
object Hues {
    val Coral = Color(0xFFFF5A4E)
    val Orange = Color(0xFFFF9F1C)
    val Yellow = Color(0xFFFFD23F)
    val Green = Color(0xFF2EC4A0)
    val Blue = Color(0xFF3A86FF)
    val Violet = Color(0xFF8B5CF6)
    val Pink = Color(0xFFFF5DA2)

    val All = listOf(Coral, Orange, Yellow, Green, Blue, Violet, Pink)
}

/** Arcade games: CRT-black ground with phosphor-tinted lines. */
object Arcade {
    val Ground = Color(0xFF080B10)
    val Vector = Color(0xFFEAF2EC)
    val Green = Color(0xFF4DFF7C)
    val Dim = Color(0xFF5E6B66)
}
