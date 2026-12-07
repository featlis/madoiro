package jp.featlis.madoiro.ui.light

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import jp.featlis.madoiro.domain.model.LightMotion
import kotlin.math.PI
import kotlin.math.floor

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

/**
 * Consolidates all continuous home lighting curves into a single [rememberInfiniteTransition].
 * When [isActive] is false, the transition is unmounted completely and static lambdas are returned.
 * Children read lambdas inside Draw scopes so lighting motion produces 0 recompositions/sec.
 */
@Composable
fun rememberHomeLightPhases(isActive: Boolean): HomeLightPhases {
    if (!isActive) {
        return remember {
            HomeLightPhases(
                orbPhase = { 0.14f },
                seaPathPhase = { 0.25f },
                clockGlowBreath = { 0.5f },
                horizonShimmerPhase = { 0.35f },
                searchBorderPhase = { 0.2f },
                isAnimated = false,
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "madoiro_home_light")
    val orbState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orb_phase",
    )
    val seaState = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 15_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sea_path_phase",
    )
    val clockBreathState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7_500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "clock_glow_breath",
    )
    val horizonState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6_500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "horizon_shimmer",
    )
    val borderState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "search_border",
    )

    return remember(orbState, seaState, clockBreathState, horizonState, borderState) {
        HomeLightPhases(
            orbPhase = { orbState.value },
            seaPathPhase = { seaState.value },
            clockGlowBreath = { clockBreathState.value },
            horizonShimmerPhase = { horizonState.value },
            searchBorderPhase = { borderState.value },
            isAnimated = true,
        )
    }
}
