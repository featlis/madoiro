package jp.featlis.madoiro.ui.home

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

@Stable
class AmbientStateController(
    val idleTimeoutMs: Long = DEFAULT_IDLE_TIMEOUT_MS,
    val wakeDebounceMs: Long = DEFAULT_WAKE_DEBOUNCE_MS,
    private val clockMs: () -> Long = { SystemClock.uptimeMillis() },
) {
    var isAmbient: Boolean by mutableStateOf(false)
        private set

    var lastActivityMs: Long by mutableLongStateOf(clockMs())
        private set

    var lastWakeMs: Long by mutableLongStateOf(Long.MIN_VALUE / 4)
        private set

    fun enterAmbientNow() {
        isAmbient = true
    }

    fun wake(nowMs: Long = clockMs()) {
        if (isAmbient) {
            isAmbient = false
            lastWakeMs = nowMs
        }
        lastActivityMs = nowMs
    }

    fun recordUserActivity(nowMs: Long = clockMs()) {
        lastActivityMs = nowMs
    }

    fun isInteractionBlocked(nowMs: Long = clockMs()): Boolean {
        if (isAmbient) return true
        val elapsedSinceWake = nowMs - lastWakeMs
        return elapsedSinceWake in 0 until wakeDebounceMs
    }

    fun checkIdleTimeout(
        allowAutoAmbient: Boolean,
        hasOpenOverlay: Boolean,
        nowMs: Long = clockMs(),
    ): Boolean {
        if (isAmbient) return true
        if (!allowAutoAmbient || hasOpenOverlay) return false
        if (nowMs - lastActivityMs >= idleTimeoutMs) {
            isAmbient = true
            return true
        }
        return false
    }

    companion object {
        const val DEFAULT_IDLE_TIMEOUT_MS = 20_000L
        const val DEFAULT_WAKE_DEBOUNCE_MS = 150L
    }
}

@Composable
fun rememberAmbientStateController(
    allowAutoAmbient: Boolean,
    hasOpenOverlay: Boolean,
    idleTimeoutMs: Long = AmbientStateController.DEFAULT_IDLE_TIMEOUT_MS,
    wakeDebounceMs: Long = AmbientStateController.DEFAULT_WAKE_DEBOUNCE_MS,
): AmbientStateController {
    val controller = remember(idleTimeoutMs, wakeDebounceMs) {
        AmbientStateController(
            idleTimeoutMs = idleTimeoutMs,
            wakeDebounceMs = wakeDebounceMs,
        )
    }

    LaunchedEffect(controller, allowAutoAmbient, hasOpenOverlay, controller.isAmbient, controller.lastActivityMs) {
        if (!controller.isAmbient && allowAutoAmbient && !hasOpenOverlay) {
            val now = SystemClock.uptimeMillis()
            val remaining = (controller.idleTimeoutMs - (now - controller.lastActivityMs)).coerceAtLeast(0L)
            if (remaining > 0L) {
                delay(remaining)
            }
            controller.checkIdleTimeout(
                allowAutoAmbient = allowAutoAmbient,
                hasOpenOverlay = hasOpenOverlay,
            )
        }
    }

    return controller
}
