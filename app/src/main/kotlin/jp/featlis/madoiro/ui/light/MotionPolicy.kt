package jp.featlis.madoiro.ui.light

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    var envRevision by remember { mutableIntStateOf(0) }

    DisposableEffect(context) {
        val mainHandler = Handler(Looper.getMainLooper())
        val bump = { envRevision++ }

        val powerReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                bump()
            }
        }
        val filter = IntentFilter().apply {
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(powerReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(powerReceiver, filter)
            }
        }

        val scaleUri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val scaleObserver = object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean) {
                bump()
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(scaleUri, false, scaleObserver)
        }

        val a11yManager = runCatching {
            context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        }.getOrNull()
        val a11yListener = AccessibilityManager.TouchExplorationStateChangeListener {
            bump()
        }
        runCatching {
            a11yManager?.addTouchExplorationStateChangeListener(a11yListener)
        }

        onDispose {
            runCatching { context.unregisterReceiver(powerReceiver) }
            runCatching { context.contentResolver.unregisterContentObserver(scaleObserver) }
            runCatching { a11yManager?.removeTouchExplorationStateChangeListener(a11yListener) }
        }
    }

    return remember(context, isHomeResumed, refreshKey, envRevision) {
        readMotionEnvironment(context, isHomeResumed)
    }
}
