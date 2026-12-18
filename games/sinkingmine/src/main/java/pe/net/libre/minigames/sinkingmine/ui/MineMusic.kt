package pe.net.libre.minigames.sinkingmine.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.SystemClock
import androidx.annotation.RawRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import pe.net.libre.minigames.sinkingmine.R
import pe.net.libre.minigames.sinkingmine.fx.MusicMixer
import pe.net.libre.minigames.sinkingmine.fx.MusicMoment
import pe.net.libre.minigames.sinkingmine.fx.MusicTrack

private const val TICK_DELAY_MS = 30L
private const val MAX_STEP_MS = 100f

/** Creates the music player once and steps it every [TICK_DELAY_MS] while it is in the composition. */
@Composable
fun rememberMineMusic(): MineMusic {
    val context = LocalContext.current
    val music = remember(context) { MineMusic(context.applicationContext) }
    LaunchedEffect(music) {
        var last = SystemClock.elapsedRealtime()
        while (true) {
            delay(TICK_DELAY_MS)
            val now = SystemClock.elapsedRealtime()
            music.tick((now - last).toFloat())
            last = now
        }
    }
    DisposableEffect(music) { onDispose { music.release() } }
    return music
}

/** Pushes the game's [moment] and the user's [volume] (0..100) into [music] after every composition. */
@Composable
fun MusicSync(music: MineMusic, moment: MusicMoment, volume: Int) {
    SideEffect {
        music.setMoment(moment)
        music.setVolume(volume)
    }
}

/**
 * Plays the two music loops. A [MusicMixer] decides the gains; [tick] applies them to two
 * [MediaPlayer]s, starting a track when it becomes audible and pausing it once it is silent. A track that
 * went fully silent starts again from the beginning, so a new run opens with the start of its loop. A
 * ducked track (pause) keeps its place. Audio errors never reach the game: a player that fails is dropped
 * and that track stays silent. This class takes no audio focus.
 */
class MineMusic(private val context: Context) {
    private val mixer = MusicMixer(MusicMoment.MENU, 0)
    private val voices = MusicTrack.entries.associateWith { Voice(context, rawFor(it)) }
    private var suspended = false
    private var released = false

    fun setMoment(moment: MusicMoment) {
        mixer.setMoment(moment)
    }

    /** Sets the user's music volume, 0..100. */
    fun setVolume(music: Int) {
        mixer.setVolume(music)
    }

    /** Advances the fades by [dtMs] and applies them to the players. */
    fun tick(dtMs: Float) {
        if (released) return
        mixer.step(dtMs.coerceIn(0f, MAX_STEP_MS))
        for ((track, voice) in voices) {
            when {
                suspended -> Unit
                mixer.shouldPlay(track) -> voice.play(mixer.gain(track))
                else -> voice.stop(restartNext = mixer.level(track) == 0f)
            }
        }
    }

    /** Stops the sound while the app is in the background. Positions are kept. */
    fun pauseAll() {
        suspended = true
        voices.values.forEach { it.stop(restartNext = false) }
    }

    /** Lets [tick] start the tracks again after [pauseAll]. */
    fun resumeAll() {
        suspended = false
    }

    fun release() {
        released = true
        voices.values.forEach { it.release() }
    }

    private fun rawFor(track: MusicTrack): Int = when (track) {
        MusicTrack.MENU -> R.raw.music_menu
        MusicTrack.RUN -> R.raw.music_run
    }
}

/** One looping [MediaPlayer], created on first use. */
private class Voice(private val context: Context, @RawRes private val res: Int) {
    private var player: MediaPlayer? = null
    private var failed = false
    private var started = false
    private var restart = false

    fun play(gain: Float) {
        val p = player ?: create() ?: return
        try {
            p.setVolume(gain, gain)
            if (!started) {
                if (restart) p.seekTo(0)
                restart = false
                p.start()
                started = true
            }
        } catch (_: IllegalStateException) {
            drop()
        }
    }

    /** Pauses the player. With [restartNext] the next start begins at the top of the loop. */
    fun stop(restartNext: Boolean) {
        if (restartNext) restart = true
        val p = player ?: return
        if (!started) return
        started = false
        try {
            p.pause()
        } catch (_: IllegalStateException) {
            drop()
        }
    }

    fun release() {
        drop()
        failed = true
    }

    private fun create(): MediaPlayer? {
        val made = if (failed) null else build()
        if (made == null) {
            failed = true
        } else {
            player = made
        }
        return made
    }

    private fun build(): MediaPlayer? {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val made = try {
            MediaPlayer.create(context, res, attributes, AudioManager.AUDIO_SESSION_ID_GENERATE)
        } catch (_: RuntimeException) {
            null
        }
        made?.isLooping = true
        made?.setOnErrorListener { _, _, _ ->
            drop()
            true
        }
        return made
    }

    private fun drop() {
        val p = player ?: return
        player = null
        started = false
        try {
            p.release()
        } catch (_: IllegalStateException) {
            // Nothing left to free.
        }
        failed = true
    }
}
