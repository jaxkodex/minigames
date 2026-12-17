package pe.net.libre.minigames.sinkingmine.ui

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import pe.net.libre.minigames.sinkingmine.MineFeedback
import pe.net.libre.minigames.sinkingmine.logic.EventKind
import pe.net.libre.minigames.sinkingmine.logic.MineEvent

@Composable
fun rememberMineHaptics(): MineHaptics {
    val context = LocalContext.current
    return remember(context) { MineHaptics(context.applicationContext) }
}

/**
 * Turns game events into vibration. Uses composed primitives where the phone has them, so a hard
 * landing thuds and a gem ticks, and falls back to the stock click effects where it doesn't.
 *
 * A strong effect (death, rescue) holds the motor for a moment, so a jump tick right after it
 * can't cut it short.
 */
class MineHaptics(context: Context) : MineFeedback {
    private val vibrator: Vibrator? = context.getSystemService(VibratorManager::class.java)
        ?.defaultVibrator
        ?.takeIf { it.hasVibrator() }

    private val rich = vibrator?.areAllPrimitivesSupported(
        Composition.PRIMITIVE_TICK, Composition.PRIMITIVE_CLICK, Composition.PRIMITIVE_THUD,
        Composition.PRIMITIVE_SPIN, Composition.PRIMITIVE_QUICK_RISE, Composition.PRIMITIVE_QUICK_FALL,
        Composition.PRIMITIVE_LOW_TICK,
    ) == true

    private val attributes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA)
    } else {
        null
    }

    private var busyUntil = 0L
    private var busyLevel = 0

    override fun event(e: MineEvent) {
        when (e.kind) {
            EventKind.JUMP -> play(LIGHT) { tick(0.35f) }
            EventKind.WALL_JUMP -> play(LIGHT) { click(0.5f) }
            EventKind.LAND -> land(e.power)
            EventKind.DASH -> play(MEDIUM) { click(0.7f).fall(0.5f) }
            EventKind.FLIP -> play(MEDIUM) { spin(0.7f) }
            EventKind.DEATH -> play(STRONG, holdMs = 400) { thud(1f).thud(0.7f, delay = 90).lowTick(0.5f, delay = 120) }
            // No haptic yet. The motion and haptics piece adds them.
            EventKind.GHOST_LOST,
            EventKind.FLIP_REGAINED,
            EventKind.DASH_READY,
            EventKind.SURGE_WARNING,
            EventKind.SURGE,
            -> Unit
        }
    }

    /** Lub-dub while the slime is close. [urgency] runs from 0 to 1. */
    override fun heartbeat(urgency: Float) {
        val k = urgency.coerceIn(0f, 1f)
        play(LIGHT) { lowTick(0.35f + 0.45f * k).lowTick(0.25f + 0.35f * k, delay = 110) }
    }

    override fun stop() {
        vibrator?.cancel()
        busyUntil = 0L
    }

    private fun land(power: Float) {
        if (power < SOFT_LANDING) return
        val k = ((power - SOFT_LANDING) / (HARD_LANDING - SOFT_LANDING)).coerceIn(0f, 1f)
        if (k > 0.6f) play(MEDIUM) { thud(0.4f + 0.6f * k) } else play(LIGHT) { tick(0.3f + 0.5f * k) }
    }

    private fun play(level: Int, holdMs: Long = 0L, build: Pattern.() -> Pattern) {
        val v = vibrator
        val now = SystemClock.uptimeMillis()
        val effect = Pattern(rich).build().effect()
        val busy = now < busyUntil && level <= busyLevel
        if (v == null || effect == null || busy) return
        if (attributes != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            v.vibrate(effect, attributes)
        } else {
            v.vibrate(effect)
        }
        busyLevel = level
        busyUntil = now + holdMs
    }

    /**
     * One effect, built up from primitives. Without primitive support it keeps only the strongest
     * step and plays the nearest stock effect instead.
     */
    private class Pattern(private val rich: Boolean) {
        private val composition = if (rich) VibrationEffect.startComposition() else null
        private var strongest = 0f
        private var heavy = false

        fun tick(scale: Float, delay: Int = 0) = add(Composition.PRIMITIVE_TICK, scale, delay)
        fun lowTick(scale: Float, delay: Int = 0) = add(Composition.PRIMITIVE_LOW_TICK, scale, delay)
        fun click(scale: Float, delay: Int = 0) = add(Composition.PRIMITIVE_CLICK, scale, delay)
        fun thud(scale: Float, delay: Int = 0) = add(Composition.PRIMITIVE_THUD, scale, delay, heavy = true)
        fun spin(scale: Float, delay: Int = 0) = add(Composition.PRIMITIVE_SPIN, scale, delay)
        fun rise(scale: Float, delay: Int = 0) = add(Composition.PRIMITIVE_QUICK_RISE, scale, delay)
        fun fall(scale: Float, delay: Int = 0) = add(Composition.PRIMITIVE_QUICK_FALL, scale, delay)

        private fun add(primitive: Int, scale: Float, delay: Int, heavy: Boolean = false): Pattern {
            composition?.addPrimitive(primitive, scale.coerceIn(0f, 1f), delay)
            if (scale > strongest) strongest = scale
            this.heavy = this.heavy || heavy
            return this
        }

        fun effect(): VibrationEffect? = when {
            composition != null -> composition.compose()
            strongest <= 0f -> null
            heavy -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
            strongest >= 0.6f -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
            else -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
        }
    }

    private companion object {
        const val LIGHT = 0
        const val MEDIUM = 1
        const val STRONG = 2
        const val SOFT_LANDING = 250f
        const val HARD_LANDING = 1500f
    }
}
