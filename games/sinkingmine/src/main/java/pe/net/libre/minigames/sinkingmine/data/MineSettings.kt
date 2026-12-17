package pe.net.libre.minigames.sinkingmine.data

/**
 * What the settings screen saves. Read it from `SinkingMineViewModel.settings`; the object is immutable,
 * so a new one replaces it on every change.
 *
 * [music] and [effects] run from 0 to 100. The game has no audio yet, so they only keep the choice.
 */
data class MineSettings(
    val music: Int = DEFAULT_MUSIC,
    val effects: Int = DEFAULT_EFFECTS,
    val haptics: Boolean = true,
    val colorblind: Boolean = false,
    val reducedMotion: Boolean = false,
) {
    /** The same settings with both volumes inside 0..100. */
    fun clamped() = copy(music = music.coerceIn(0, MAX_VOLUME), effects = effects.coerceIn(0, MAX_VOLUME))

    companion object {
        const val MAX_VOLUME = 100
        const val DEFAULT_MUSIC = 60
        const val DEFAULT_EFFECTS = 80
    }
}
