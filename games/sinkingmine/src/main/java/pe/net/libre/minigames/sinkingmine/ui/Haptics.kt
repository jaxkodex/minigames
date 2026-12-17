package pe.net.libre.minigames.sinkingmine.ui

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import pe.net.libre.minigames.sinkingmine.MineFeedback
import pe.net.libre.minigames.sinkingmine.fx.HapticPattern
import pe.net.libre.minigames.sinkingmine.fx.HapticPatterns
import pe.net.libre.minigames.sinkingmine.logic.MineEvent

@Composable
fun rememberMineHaptics(): MineHaptics {
    val context = LocalContext.current
    return remember(context) { MineHaptics(context.applicationContext) }
}

/**
 * Turns game events into vibration, with the lengths of the motion and feedback table (see
 * [HapticPatterns]). Each one is a one-shot or a waveform, so it needs no primitive support; on a phone
 * with no amplitude control the amplitudes become [VibrationEffect.DEFAULT_AMPLITUDE].
 *
 * A strong effect (the surge thump, death) holds the motor for its length, so a weaker tick right after it
 * can't cut it short. Nothing plays while [enabled] is false.
 */
class MineHaptics(context: Context) : MineFeedback {
    private val vibrator: Vibrator? = context.getSystemService(VibratorManager::class.java)
        ?.defaultVibrator
        ?.takeIf { it.hasVibrator() }

    private val amplitudeControl = vibrator?.hasAmplitudeControl() == true

    private val attributes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA)
    } else {
        null
    }

    /** The setting. Turning it off stops anything playing. */
    var enabled = true
        set(value) {
            field = value
            if (!value) stop()
        }

    private var busyUntil = 0L
    private var busyRank = 0

    override fun event(e: MineEvent) {
        HapticPatterns.forEvent(e.kind)?.let(::play)
    }

    /** One soft pulse of the surge warning. */
    override fun surgeWarningPulse() = play(HapticPatterns.SURGE_WARNING)

    /** A single tick for the Retry tap. */
    override fun retry() = play(HapticPatterns.RETRY)

    override fun stop() {
        vibrator?.cancel()
        busyUntil = 0L
    }

    private fun play(pattern: HapticPattern) {
        val v = vibrator
        if (v == null || !enabled) return
        val now = SystemClock.uptimeMillis()
        if (now < busyUntil && pattern.rank <= busyRank) return
        val effect = effectOf(pattern)
        if (attributes != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            v.vibrate(effect, attributes)
        } else {
            v.vibrate(effect)
        }
        busyRank = pattern.rank
        busyUntil = now + pattern.totalMs
    }

    private fun effectOf(p: HapticPattern): VibrationEffect {
        val amps = IntArray(p.amplitudes.size) { i ->
            val a = p.amplitudes[i]
            if (a == 0 || amplitudeControl) a else VibrationEffect.DEFAULT_AMPLITUDE
        }
        return if (p.single) {
            VibrationEffect.createOneShot(p.timings[0], amps[0])
        } else {
            VibrationEffect.createWaveform(p.timings, amps, NO_REPEAT)
        }
    }

    private companion object {
        const val NO_REPEAT = -1
    }
}
