package app.loba.keyboard

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Key tick, 0 (off) to 5 (strongest fallback).
 *
 * First choice is the system's own keyboard tick (KEYBOARD_TAP), the same
 * one Gboard uses. It is tuned per phone and follows the phone's touch
 * feedback setting. Only if the system refuses it do we pulse the motor
 * ourselves, tagged as touch so Android does not suppress it.
 */
class Haptics(context: Context) {
    private val vibrator: Vibrator? =
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    private var effect: VibrationEffect? = null

    var level: Int = 2
        set(value) {
            field = value.coerceIn(0, 5)
            effect = build(field)
        }

    init {
        level = 2
    }

    private fun build(level: Int): VibrationEffect? {
        val v = vibrator ?: return null
        if (level == 0 || !v.hasVibrator()) return null
        val scale = floatArrayOf(0f, 0.3f, 0.5f, 0.7f, 0.85f, 1f)[level]
        return when {
            v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK) ->
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale)
                    .compose()
            v.hasAmplitudeControl() ->
                VibrationEffect.createOneShot(10L, (scale * 255).toInt().coerceIn(1, 255))
            else ->
                VibrationEffect.createOneShot(6L + level * 3L, VibrationEffect.DEFAULT_AMPLITUDE)
        }
    }

    /** Call on touch down. Pass the view that was touched so the system tick can play. */
    fun tap(view: View? = null) {
        if (level == 0) return
        if (view != null && view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)) return
        val e = effect ?: return
        val v = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            v.vibrate(e, TOUCH)
        } else {
            v.vibrate(e)
        }
    }

    private companion object {
        val TOUCH: VibrationAttributes? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
            else null
    }
}
