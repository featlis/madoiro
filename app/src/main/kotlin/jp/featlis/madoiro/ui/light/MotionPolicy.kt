package jp.featlis.madoiro.ui.light

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Immutable
data class MotionEnvironment(
    val isPowerSaveMode: Boolean = false,
    val isAnimatorDisabled: Boolean = false,
    val isHomeResumed: Boolean = true,
    val isScreenInteractive: Boolean = true,
    val isTouchExplorationEnabled: Boolean = false,
) {
    val allowInfiniteAnimations: Boolean
        get() = !isPowerSaveMode && !isAnimatorDisabled && isHomeResumed && isScreenInteractive

    val allowAutoAmbient: Boolean
        get() = isHomeResumed && isScreenInteractive && !isTouchExplorationEnabled
}

fun readMotionEnvironment(
    context: Context,
    isHomeResumed: Boolean,
): MotionEnvironment {
    val powerManager = runCatching {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }.getOrNull()
    val isPowerSave = runCatching { powerManager?.isPowerSaveMode == true }.getOrDefault(false)
    val isInteractive = runCatching { powerManager?.isInteractive != false }.getOrDefault(true)

    val animatorScale = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }.getOrDefault(1f)
    val isAnimatorDisabled = animatorScale <= 0f

    val accessibilityManager = runCatching {
        context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    }.getOrNull()
    val isTouchExploration = runCatching {
        accessibilityManager?.isTouchExplorationEnabled == true
    }.getOrDefault(false)

    return MotionEnvironment(
        isPowerSaveMode = isPowerSave,
        isAnimatorDisabled = isAnimatorDisabled,
        isHomeResumed = isHomeResumed,
        isScreenInteractive = isInteractive,
        isTouchExplorationEnabled = isTouchExploration,
    )
}

@Composable
fun rememberMotionEnvironment(
    isHomeResumed: Boolean,
    refreshKey: Int = 0,
): MotionEnvironment {
    val context = LocalContext.current
    return remember(context, isHomeResumed, refreshKey) {
        readMotionEnvironment(context, isHomeResumed)
    }
}
