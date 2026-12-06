package jp.featlis.madoiro.data.haptics

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class MadoiroHaptics(
    context: Context,
    private val nowMs: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private val vibrator: Vibrator? = resolveVibrator(context.applicationContext)
    private val supportedPrimitives: BooleanArray = resolveSupportedPrimitives(vibrator)
    private var lastIndexTickAtMs: Long = -INDEX_TICK_THROTTLE_MS

    fun indexTick() {
        val currentMs = nowMs()
        if (currentMs - lastIndexTickAtMs < INDEX_TICK_THROTTLE_MS) return
        lastIndexTickAtMs = currentMs

        play(
            primitiveIndex = IDX_LOW_TICK,
            primitiveId = VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
            scale = 0.45f,
            predefinedEffect = VibrationEffect.EFFECT_TICK,
            oneShotMs = 8L,
            oneShotAmplitude = 60,
        )
    }

    fun indexCommit() {
        play(
            primitiveIndex = IDX_CLICK,
            primitiveId = VibrationEffect.Composition.PRIMITIVE_CLICK,
            scale = 0.70f,
            predefinedEffect = VibrationEffect.EFFECT_CLICK,
            oneShotMs = 14L,
            oneShotAmplitude = 120,
        )
    }

    fun favoriteTap() {
        play(
            primitiveIndex = IDX_TICK,
            primitiveId = VibrationEffect.Composition.PRIMITIVE_TICK,
            scale = 0.50f,
            predefinedEffect = VibrationEffect.EFFECT_TICK,
            oneShotMs = 10L,
            oneShotAmplitude = 80,
        )
    }

    private fun play(
        primitiveIndex: Int,
        primitiveId: Int,
        scale: Float,
        predefinedEffect: Int,
        oneShotMs: Long,
        oneShotAmplitude: Int,
    ) {
        val vib = vibrator ?: return
        runCatching {
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportedPrimitives[primitiveIndex]) {
                val composition = VibrationEffect.startComposition()
                    .addPrimitive(primitiveId, scale)
                    .compose()
                vib.vibrate(composition)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vib.vibrate(VibrationEffect.createPredefined(predefinedEffect))
            } else {
                vib.vibrate(VibrationEffect.createOneShot(oneShotMs, oneShotAmplitude))
            }
        }
    }

    companion object {
        private const val INDEX_TICK_THROTTLE_MS = 25L
        private const val IDX_LOW_TICK = 0
        private const val IDX_TICK = 1
        private const val IDX_CLICK = 2

        private fun resolveVibrator(context: Context): Vibrator? {
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    manager?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            }.getOrNull()
        }

        private fun resolveSupportedPrimitives(vibrator: Vibrator?): BooleanArray {
            if (vibrator == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                return booleanArrayOf(false, false, false)
            }
            return runCatching {
                vibrator.arePrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                    VibrationEffect.Composition.PRIMITIVE_TICK,
                    VibrationEffect.Composition.PRIMITIVE_CLICK,
                )
            }.getOrDefault(booleanArrayOf(false, false, false))
        }
    }
}
