package jp.featlis.madoiro.data.haptics

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class MadoiroHaptics(
    context: Context,
    private val nowMs: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private val appContext: Context = context.applicationContext
    private val vibrator: Vibrator? = resolveVibrator(appContext)
    private val supportedCues: SupportedPrimitives = resolveSupportedPrimitives(vibrator)
    private var lastIndexTickAtMs: Long = -INDEX_TICK_THROTTLE_MS

    fun indexTick() {
        val currentMs = nowMs()
        if (currentMs - lastIndexTickAtMs < INDEX_TICK_THROTTLE_MS) return
        lastIndexTickAtMs = currentMs
        play(HapticCue.INDEX_TICK)
    }

    fun indexCommit() {
        play(HapticCue.INDEX_COMMIT)
    }

    fun favoriteTap() {
        play(HapticCue.FAVORITE_TAP)
    }

    // VIBRATE is declared in :app's AndroidManifest.xml and verified via checkSelfPermission at runtime.
    @SuppressLint("MissingPermission")
    private fun play(cue: HapticCue) {
        val vib = vibrator ?: return
        if (appContext.checkSelfPermission(Manifest.permission.VIBRATE) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        runCatching {
            if (!vib.hasVibrator()) return
            vib.vibrate(buildEffect(cue))
        }
    }

    private fun buildEffect(cue: HapticCue): VibrationEffect {
        val primitiveEffect = buildPrimitiveEffect(cue)
        if (primitiveEffect != null) return primitiveEffect

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val predefined = when (cue) {
                HapticCue.INDEX_TICK, HapticCue.FAVORITE_TAP -> VibrationEffect.EFFECT_TICK
                HapticCue.INDEX_COMMIT -> VibrationEffect.EFFECT_CLICK
            }
            return VibrationEffect.createPredefined(predefined)
        }

        return when (cue) {
            HapticCue.INDEX_TICK -> VibrationEffect.createOneShot(8L, 60)
            HapticCue.FAVORITE_TAP -> VibrationEffect.createOneShot(10L, 80)
            HapticCue.INDEX_COMMIT -> VibrationEffect.createOneShot(14L, 120)
        }
    }

    private fun buildPrimitiveEffect(cue: HapticCue): VibrationEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val (primitiveId, scale) = when (cue) {
            HapticCue.INDEX_TICK -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportedCues.lowTick) {
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK to 0.45f
                } else {
                    return null
                }
            }
            HapticCue.FAVORITE_TAP -> {
                if (supportedCues.tick) VibrationEffect.Composition.PRIMITIVE_TICK to 0.50f else return null
            }
            HapticCue.INDEX_COMMIT -> {
                if (supportedCues.click) VibrationEffect.Composition.PRIMITIVE_CLICK to 0.70f else return null
            }
        }
        return VibrationEffect.startComposition()
            .addPrimitive(primitiveId, scale)
            .compose()
    }

    private enum class HapticCue {
        INDEX_TICK,
        INDEX_COMMIT,
        FAVORITE_TAP,
    }

    private data class SupportedPrimitives(
        val lowTick: Boolean = false,
        val tick: Boolean = false,
        val click: Boolean = false,
    )

    companion object {
        private const val INDEX_TICK_THROTTLE_MS = 25L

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

        private fun resolveSupportedPrimitives(vibrator: Vibrator?): SupportedPrimitives {
            if (vibrator == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                return SupportedPrimitives()
            }
            val rSupported = runCatching {
                vibrator.arePrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_TICK,
                    VibrationEffect.Composition.PRIMITIVE_CLICK,
                )
            }.getOrDefault(booleanArrayOf(false, false))
            val lowTick = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    vibrator.arePrimitivesSupported(
                        VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                    ).firstOrNull() == true
                }.getOrDefault(false)
            } else {
                false
            }
            return SupportedPrimitives(
                lowTick = lowTick,
                tick = rSupported.getOrElse(0) { false },
                click = rSupported.getOrElse(1) { false },
            )
        }
    }
}
