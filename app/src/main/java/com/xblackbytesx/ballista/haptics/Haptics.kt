package com.xblackbytesx.ballista.haptics

import android.content.Context
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import com.xblackbytesx.ballista.settings.HapticEngine
import com.xblackbytesx.ballista.settings.HapticSettings

/** The moments Ballista gives feedback for. */
enum class Haptic {
    /** The finger crossed into another letter on the wave. Frequent: must be short and light. */
    LETTER,
    /** The wave was touched. */
    WAVE_GRAB,
    /** A swipe crossed the point where letting go commits it. */
    THRESHOLD,
    /** ...and was pulled back before letting go. */
    THRESHOLD_BACK,
    /** A long press opened the app menu. */
    LONG_PRESS,
    /** An app or shortcut is opening. */
    LAUNCH,
    /** A dragged favorite moved one slot. */
    REORDER,
    /** A dragged favorite was dropped. */
    DROP,
    TOGGLE_ON,
    TOGGLE_OFF,
    /** Something was refused (a locked profile, a vanished app). */
    REJECT,
}

/**
 * Haptics (decision 16). Two engines:
 *
 * - RICH: the Vibrator's composition primitives (crisp, short, scalable
 *   ticks and clicks the phone's actuator plays natively), when the phone
 *   supports every primitive used; touch usage, so the system's "Touch
 *   feedback" switch still turns them off.
 * - SYSTEM: View.performHapticFeedback with the Android 14 constants
 *   (SEGMENT_FREQUENT_TICK, GESTURE_THRESHOLD_ACTIVATE, ...), which the
 *   phone maker tunes. Also the fallback when primitives are missing.
 *
 * Letter ticks are rate-limited so a fast drag across the wave reads as a
 * ripple, not a buzz.
 */
class Haptics(context: Context) {
    private val vibrator: Vibrator =
        context.getSystemService(VibratorManager::class.java).defaultVibrator

    private val touch: VibrationAttributes = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)

    /** RICH needs every primitive we play; checked once. */
    val richSupported: Boolean = vibrator.hasVibrator() && vibrator.areAllPrimitivesSupported(
        Composition.PRIMITIVE_TICK,
        Composition.PRIMITIVE_LOW_TICK,
        Composition.PRIMITIVE_CLICK,
        Composition.PRIMITIVE_QUICK_RISE,
    )

    @Volatile var settings: HapticSettings = HapticSettings()

    private var lastLetterAt = 0L

    fun perform(view: View, event: Haptic) {
        val s = settings
        if (!s.enabled) return
        if (event == Haptic.LETTER) {
            val now = SystemClock.uptimeMillis()
            if (now - lastLetterAt < LETTER_GAP_MS) return
            lastLetterAt = now
        }
        if (s.engine == HapticEngine.RICH && richSupported) {
            rich(event, s.strength.coerceIn(0.1f, 1f))?.let {
                vibrator.vibrate(it, touch)
                return
            }
        }
        view.performHapticFeedback(system(event))
    }

    private fun rich(event: Haptic, k: Float): VibrationEffect? {
        val c = VibrationEffect.startComposition()
        when (event) {
            Haptic.LETTER -> c.addPrimitive(Composition.PRIMITIVE_LOW_TICK, 0.9f * k)
            Haptic.WAVE_GRAB -> c.addPrimitive(Composition.PRIMITIVE_TICK, 0.7f * k)
            Haptic.THRESHOLD -> c.addPrimitive(Composition.PRIMITIVE_CLICK, 0.6f * k)
            Haptic.THRESHOLD_BACK -> c.addPrimitive(Composition.PRIMITIVE_TICK, 0.4f * k)
            Haptic.LONG_PRESS -> c
                .addPrimitive(Composition.PRIMITIVE_QUICK_RISE, 0.35f * k)
                .addPrimitive(Composition.PRIMITIVE_CLICK, 0.9f * k, 20)
            Haptic.LAUNCH -> c.addPrimitive(Composition.PRIMITIVE_TICK, 0.5f * k)
            Haptic.REORDER -> c.addPrimitive(Composition.PRIMITIVE_TICK, 0.8f * k)
            Haptic.DROP -> c.addPrimitive(Composition.PRIMITIVE_CLICK, 0.7f * k)
            Haptic.TOGGLE_ON -> c
                .addPrimitive(Composition.PRIMITIVE_TICK, 0.5f * k)
                .addPrimitive(Composition.PRIMITIVE_CLICK, 0.8f * k, 40)
            Haptic.TOGGLE_OFF -> c.addPrimitive(Composition.PRIMITIVE_LOW_TICK, 1f * k)
            Haptic.REJECT -> c
                .addPrimitive(Composition.PRIMITIVE_CLICK, 0.6f * k)
                .addPrimitive(Composition.PRIMITIVE_CLICK, 0.6f * k, 70)
        }
        return c.compose()
    }

    private fun system(event: Haptic): Int = when (event) {
        Haptic.LETTER -> HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        Haptic.WAVE_GRAB -> HapticFeedbackConstants.GESTURE_START
        Haptic.THRESHOLD -> HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
        Haptic.THRESHOLD_BACK -> HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE
        Haptic.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
        Haptic.LAUNCH -> HapticFeedbackConstants.CONTEXT_CLICK
        Haptic.REORDER -> HapticFeedbackConstants.SEGMENT_TICK
        Haptic.DROP -> HapticFeedbackConstants.GESTURE_END
        Haptic.TOGGLE_ON -> HapticFeedbackConstants.TOGGLE_ON
        Haptic.TOGGLE_OFF -> HapticFeedbackConstants.TOGGLE_OFF
        Haptic.REJECT -> HapticFeedbackConstants.REJECT
    }

    private companion object {
        const val LETTER_GAP_MS = 14L
    }
}
