package jp.featlis.madoiro.ui.light

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import jp.featlis.madoiro.domain.model.LightMotion
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

@Stable
class HomeLightPhases(
    val orbPhase: () -> Float,
    val seaPathPhase: () -> Float,
    val clockGlowBreath: () -> Float,
    val horizonShimmerPhase: () -> Float,
    val searchBorderPhase: () -> Float,
    val isAnimated: Boolean,
)

/**
 * Pure step-quantization helper for monotonic phase throttling (used in tests and frame-budget fallback).
 */
fun quantizePhase(raw: Float, steps: Int): Float {
    val safeSteps = steps.coerceAtLeast(1)
    val wrapped = ((raw % 1f) + 1f) % 1f
    val bucket = floor((wrapped * safeSteps).toDouble()).toInt().coerceIn(0, safeSteps - 1)
    return bucket.toFloat() / safeSteps.toFloat()
}

fun shouldRunHomeLightAnimation(
    allowInfiniteAnimations: Boolean,
    isAmbient: Boolean,
    hasActiveOverlay: Boolean,
    lightMotion: LightMotion,
): Boolean {
    return allowInfiniteAnimations &&
        !isAmbient &&
        !hasActiveOverlay &&
        lightMotion == LightMotion.DRIFT
}

private const val ORB_PERIOD_SEC = 16.0f
private const val SEA_PATH_PERIOD_SEC = 14.5f
private const val CLOCK_BREATH_PERIOD_SEC = 13.5f
private const val HORIZON_SHIMMER_PERIOD_SEC = 13.0f
private const val SEARCH_BORDER_PERIOD_SEC = 14.0f
private const val TWO_PI = (2.0 * PI).toFloat()
private const val MAX_FRAME_DELTA_SEC = 0.1f

/**
 * Consolidates all continuous home lighting curves onto a single [withFrameNanos] clock.
 * When [isActive] is false, frame callbacks stop completely (0% CPU) while retaining the
 * paused phase offset so resuming continues smoothly without jumping back to 0.
 * Children read lambdas inside Draw scopes so lighting motion produces 0 recompositions/sec.
 */
@Composable
fun rememberHomeLightPhases(isActive: Boolean): HomeLightPhases {
    val accumulatedSecondsState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isActive) {
        if (!isActive) return@LaunchedEffect
        var lastNanos = -1L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos >= 0L) {
                    val deltaSec = ((frameNanos - lastNanos) / 1_000_000_000.0).toFloat()
                        .coerceIn(0f, MAX_FRAME_DELTA_SEC)
                    accumulatedSecondsState.floatValue += deltaSec
                }
                lastNanos = frameNanos
            }
        }
    }

    return remember(isActive) {
        HomeLightPhases(
            orbPhase = {
                val t = accumulatedSecondsState.floatValue
                ((0.14f + t / ORB_PERIOD_SEC) % 1f + 1f) % 1f
            },
            seaPathPhase = {
                val t = accumulatedSecondsState.floatValue
                (0.25f + (t / SEA_PATH_PERIOD_SEC) * TWO_PI) % TWO_PI
            },
            clockGlowBreath = {
                val t = accumulatedSecondsState.floatValue
                (0.5f + 0.5f * sin((t / CLOCK_BREATH_PERIOD_SEC) * TWO_PI)).coerceIn(0f, 1f)
            },
            horizonShimmerPhase = {
                val t = accumulatedSecondsState.floatValue
                ((0.35f + t / HORIZON_SHIMMER_PERIOD_SEC) % 1f + 1f) % 1f
            },
            searchBorderPhase = {
                val t = accumulatedSecondsState.floatValue
                ((0.2f + t / SEARCH_BORDER_PERIOD_SEC) % 1f + 1f) % 1f
            },
            isAnimated = isActive,
        )
    }
}
