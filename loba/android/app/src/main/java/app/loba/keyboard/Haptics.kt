package app.loba.keyboard

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Key vibration at the strength the user picked, 0 (off) to 5.
 *
 * Phones with a modern vibration motor get Android's crisp "click", scaled;
 * older ones get a short pulse whose strength or length steps with the
 * level. Either way, the effect is built once per level, so each key press
 * only hands it to the motor: nothing to compute while the finger is down.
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
        val scale = floatArrayOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f)[level]
        return when {
            v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) ->
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scale)
                    .compose()
            v.hasAmplitudeControl() ->
                VibrationEffect.createOneShot(12L, (scale * 255).toInt().coerceIn(1, 255))
            else ->
                VibrationEffect.createOneShot(4L + level * 4L, VibrationEffect.DEFAULT_AMPLITUDE)
        }
    }

    fun tap() {
        effect?.let { vibrator?.vibrate(it) }
    }
}
