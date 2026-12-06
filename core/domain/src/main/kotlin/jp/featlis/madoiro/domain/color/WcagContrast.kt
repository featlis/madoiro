package jp.featlis.madoiro.domain.color

import kotlin.math.max
import kotlin.math.min

object WcagContrast {

    fun relativeLuminance(opaqueArgb: Int): Double {
        val r = OklabColor.srgbChannelToLinear(ArgbColor.red(opaqueArgb) / 255.0)
        val g = OklabColor.srgbChannelToLinear(ArgbColor.green(opaqueArgb) / 255.0)
        val b = OklabColor.srgbChannelToLinear(ArgbColor.blue(opaqueArgb) / 255.0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(fgOpaqueArgb: Int, bgOpaqueArgb: Int): Double {
        val l1 = relativeLuminance(fgOpaqueArgb.opaque())
        val l2 = relativeLuminance(bgOpaqueArgb.opaque())
        val lMax = max(l1, l2)
        val lMin = min(l1, l2)
        return (lMax + 0.05) / (lMin + 0.05)
    }

    /**
     * Fixed stacking order: baseBackground -> scrim -> clockGlow -> orb -> text.
     */
    fun compositeStack(
        baseBackgroundArgb: Int,
        scrimArgb: Int,
        scrimAlpha: Float,
        clockGlowArgb: Int = 0,
        clockGlowAlpha: Float = 0f,
        orbArgb: Int = 0,
        orbAlpha: Float = 0f,
    ): Int {
        var result = baseBackgroundArgb.opaque()
        if (scrimAlpha > 0f) {
            result = ArgbColor.compositeOver(scrimArgb.withAlpha(scrimAlpha), result)
        }
        if (clockGlowAlpha > 0f) {
            result = ArgbColor.compositeOver(clockGlowArgb.withAlpha(clockGlowAlpha), result)
        }
        if (orbAlpha > 0f) {
            result = ArgbColor.compositeOver(orbArgb.withAlpha(orbAlpha), result)
        }
        return result.opaque()
    }
}

object ContrastGuard {

    const val MIN_CLOCK_CONTRAST = 9.55
    const val MIN_SECONDARY_CONTRAST = 5.25
    const val MAX_SCRIM_ALPHA = 0.96f
    private const val BINARY_SEARCH_ITERATIONS = 14

    fun solveMinScrimAlpha(
        candidateBaseBackgrounds: List<Int>,
        scrimArgb: Int,
        baseScrimAlpha: Float,
        clockInkArgb: Int,
        secondaryInkArgb: Int,
        hintInkArgb: Int,
        clockGlowArgb: Int,
        clockGlowAlpha: Float,
        orbCandidatesArgb: List<Int>,
        orbClockAlpha: Float,
    ): Float {
        val startAlpha = baseScrimAlpha.coerceIn(0f, MAX_SCRIM_ALPHA)
        if (candidateBaseBackgrounds.isEmpty()) return startAlpha

        val orbOptions: List<Pair<Int, Float>> = buildList {
            add(0 to 0f)
            if (orbClockAlpha > 0f) {
                orbCandidatesArgb.forEach { orb ->
                    add(orb to orbClockAlpha)
                }
            }
        }

        fun satisfiesAll(alpha: Float): Boolean {
            for (bg in candidateBaseBackgrounds) {
                for ((orbArgb, orbAlpha) in orbOptions) {
                    val clockBackdrop = WcagContrast.compositeStack(
                        baseBackgroundArgb = bg,
                        scrimArgb = scrimArgb,
                        scrimAlpha = alpha,
                        clockGlowArgb = clockGlowArgb,
                        clockGlowAlpha = clockGlowAlpha,
                        orbArgb = orbArgb,
                        orbAlpha = orbAlpha,
                    )
                    if (WcagContrast.contrastRatio(clockInkArgb, clockBackdrop) < MIN_CLOCK_CONTRAST) {
                        return false
                    }

                    val textBackdrop = WcagContrast.compositeStack(
                        baseBackgroundArgb = bg,
                        scrimArgb = scrimArgb,
                        scrimAlpha = alpha,
                        clockGlowArgb = 0,
                        clockGlowAlpha = 0f,
                        orbArgb = orbArgb,
                        orbAlpha = orbAlpha,
                    )
                    if (WcagContrast.contrastRatio(secondaryInkArgb, textBackdrop) < MIN_SECONDARY_CONTRAST) {
                        return false
                    }
                    if (WcagContrast.contrastRatio(hintInkArgb, textBackdrop) < MIN_SECONDARY_CONTRAST) {
                        return false
                    }
                }
            }
            return true
        }

        if (satisfiesAll(startAlpha)) return startAlpha
        if (!satisfiesAll(MAX_SCRIM_ALPHA)) return MAX_SCRIM_ALPHA

        var low = startAlpha
        var high = MAX_SCRIM_ALPHA
        repeat(BINARY_SEARCH_ITERATIONS) {
            val mid = (low + high) * 0.5f
            if (satisfiesAll(mid)) {
                high = mid
            } else {
                low = mid
            }
        }
        return high
    }
}
