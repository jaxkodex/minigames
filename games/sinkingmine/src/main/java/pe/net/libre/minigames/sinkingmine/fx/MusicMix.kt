package pe.net.libre.minigames.sinkingmine.fx

import kotlin.math.abs

/** A level this close to its target counts as there, which absorbs float rounding. */
private const val SNAP = 1e-4f

/** The two music loops. */
enum class MusicTrack { MENU, RUN }

/** What the game is doing, as far as the music cares. */
enum class MusicMoment {
    /** Menu, settings and onboarding. */
    MENU,

    /** A run is in progress. */
    RUN,

    /** A run is paused. The run music ducks but keeps its place. */
    PAUSED,

    /** The death sequence before the summary. The run music fades out. */
    DYING,

    /** The summary screen. */
    SUMMARY,
}

/**
 * The moment for the game state. The summary wins over everything, since [hasResult] is true while the death
 * sequence is still on screen. Dying comes before paused, which cannot happen together (a run can't pause once
 * the tide has touched Moth) but must never duck the death fade if it did. Not started covers the menu,
 * settings and onboarding.
 */
fun musicMomentFor(started: Boolean, paused: Boolean, dying: Boolean, hasResult: Boolean): MusicMoment = when {
    !started -> MusicMoment.MENU
    hasResult -> MusicMoment.SUMMARY
    dying -> MusicMoment.DYING
    paused -> MusicMoment.PAUSED
    else -> MusicMoment.RUN
}

/** Which [track] should be audible at [level] (0..1, before the user's volume). */
data class MusicTarget(val track: MusicTrack, val level: Float)

/** Fade times in milliseconds and the pause duck level. */
object MusicTimes {
    const val FADE_IN_MS = 600f
    const val FADE_OUT_MS = 400f
    const val DUCK_MS = 150f
    const val DEATH_FADE_MS = 700f
    const val DUCK_LEVEL = 0.35f
}

/** The target for a [moment]. */
fun musicTarget(moment: MusicMoment): MusicTarget = when (moment) {
    MusicMoment.MENU, MusicMoment.SUMMARY -> MusicTarget(MusicTrack.MENU, 1f)
    MusicMoment.RUN -> MusicTarget(MusicTrack.RUN, 1f)
    MusicMoment.PAUSED -> MusicTarget(MusicTrack.RUN, MusicTimes.DUCK_LEVEL)
    MusicMoment.DYING -> MusicTarget(MusicTrack.RUN, 0f)
}

/** The gain for a user volume of 0..100. It is squared so 50 sounds about half as loud as 100. */
fun musicUserGain(music: Int): Float {
    val linear = music.coerceIn(0, 100) / 100f
    return linear * linear
}

/**
 * Moves one level per track toward the target of the current moment. [step] takes elapsed milliseconds.
 * A track fades in over [MusicTimes.FADE_IN_MS] and out over [MusicTimes.FADE_OUT_MS], so a change of track
 * is a crossfade. Pausing moves the run music between full and the duck level in [MusicTimes.DUCK_MS].
 * Dying fades it out in [MusicTimes.DEATH_FADE_MS]. The other times are for the full 0..1 range. Levels
 * start at 0, so the first moment fades in.
 */
class MusicMixer(private var moment: MusicMoment = MusicMoment.MENU, music: Int = 100) {
    private val levels = FloatArray(MusicTrack.entries.size)
    private var userGain = musicUserGain(music)

    /** The current moment. */
    val current: MusicMoment get() = moment

    fun setMoment(next: MusicMoment) {
        moment = next
    }

    fun setVolume(music: Int) {
        userGain = musicUserGain(music)
    }

    /** The level of [track] (0..1) before the user's volume. */
    fun level(track: MusicTrack): Float = levels[track.ordinal]

    /** The gain to give the player for [track]: the level times the user's volume. */
    fun gain(track: MusicTrack): Float = levels[track.ordinal] * userGain

    private fun targetLevel(track: MusicTrack): Float {
        val target = musicTarget(moment)
        return if (target.track == track) target.level else 0f
    }

    /** True when [track] is audible now or is about to be, so the player should keep it running. */
    fun shouldPlay(track: MusicTrack): Boolean =
        userGain > 0f && (levels[track.ordinal] > 0f || targetLevel(track) > 0f)

    fun step(dtMs: Float) {
        if (dtMs <= 0f) return
        for (track in MusicTrack.entries) {
            val from = levels[track.ordinal]
            val to = targetLevel(track)
            if (from == to) continue
            val move = dtMs / fadeMs(track, to > from)
            val arrived = abs(to - from) <= move + SNAP
            levels[track.ordinal] = if (arrived) to else if (to > from) from + move else from - move
        }
    }

    private fun fadeMs(track: MusicTrack, rising: Boolean): Float = when {
        track == MusicTrack.RUN && moment == MusicMoment.PAUSED -> MusicTimes.DUCK_MS / (1f - MusicTimes.DUCK_LEVEL)
        track == MusicTrack.RUN && moment == MusicMoment.DYING -> MusicTimes.DEATH_FADE_MS
        rising -> MusicTimes.FADE_IN_MS
        else -> MusicTimes.FADE_OUT_MS
    }
}
