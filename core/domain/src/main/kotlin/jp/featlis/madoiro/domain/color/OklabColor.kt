package jp.featlis.madoiro.domain.color

import jp.featlis.madoiro.domain.model.AccentPair
import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.roundToInt

data class Oklab(
    val l: Double,
    val a: Double,
    val b: Double,
)

object OklabColor {

    private val MORNING_ANCHOR = argbToOklab(0xFFC88A4B.toInt())
    private val SEA_ANCHOR = argbToOklab(0xFF3D9E86.toInt())
    private val EVENING_ANCHOR = argbToOklab(0xFFC96C82.toInt())

    fun srgbChannelToLinear(channel01: Double): Double {
        return if (channel01 <= 0.04045) {
            channel01 / 12.92
        } else {
            ((channel01 + 0.055) / 1.055).pow(2.4)
        }
    }

    fun linearChannelToSrgb(linear: Double): Double {
        if (!linear.isFinite() || linear <= 0.0) return 0.0
        val clamped = linear.coerceIn(0.0, 1.0)
        return if (clamped <= 0.0031308) {
            12.92 * clamped
        } else {
            1.055 * clamped.pow(1.0 / 2.4) - 0.055
        }
    }

    fun argbToOklab(argb: Int): Oklab {
        val r = srgbChannelToLinear(ArgbColor.red(argb) / 255.0)
        val g = srgbChannelToLinear(ArgbColor.green(argb) / 255.0)
        val b = srgbChannelToLinear(ArgbColor.blue(argb) / 255.0)

        val l = 0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b
        val m = 0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b
        val s = 0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b

        val lRoot = cbrt(l)
        val mRoot = cbrt(m)
        val sRoot = cbrt(s)

        return Oklab(
            l = 0.2104542553 * lRoot + 0.7936177850 * mRoot - 0.0040720468 * sRoot,
            a = 1.9779984951 * lRoot - 2.4285922050 * mRoot + 0.4505937099 * sRoot,
            b = 0.0259040371 * lRoot + 0.7827717662 * mRoot - 0.8086757660 * sRoot,
        )
    }

    fun oklabToArgb(oklab: Oklab, alpha01: Double = 1.0): Int {
        val safeL = if (oklab.l.isFinite()) oklab.l.coerceIn(0.0, 1.0) else 0.0
        val safeA = if (oklab.a.isFinite()) oklab.a else 0.0
        val safeB = if (oklab.b.isFinite()) oklab.b else 0.0

        val lRoot = safeL + 0.3963377774 * safeA + 0.2158037573 * safeB
        val mRoot = safeL - 0.1055613458 * safeA - 0.0638541728 * safeB
        val sRoot = safeL - 0.0894841775 * safeA - 1.2914855480 * safeB

        val l = lRoot * lRoot * lRoot
        val m = mRoot * mRoot * mRoot
        val s = sRoot * sRoot * sRoot

        val rLin = (+4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s).coerceIn(0.0, 1.0)
        val gLin = (-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s).coerceIn(0.0, 1.0)
        val bLin = (-0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s).coerceIn(0.0, 1.0)

        val r = (linearChannelToSrgb(rLin) * 255.0).roundToInt().coerceIn(0, 255)
        val g = (linearChannelToSrgb(gLin) * 255.0).roundToInt().coerceIn(0, 255)
        val b = (linearChannelToSrgb(bLin) * 255.0).roundToInt().coerceIn(0, 255)
        val safeAlpha = if (alpha01.isFinite()) alpha01.coerceIn(0.0, 1.0) else 1.0
        val a = (safeAlpha * 255.0).roundToInt().coerceIn(0, 255)
        return ArgbColor.argb(a, r, g, b)
    }

    fun liftGlowCore(
        argb: Int,
        isLightScene: Boolean,
        luminanceLift: Double = if (isLightScene) 0.14 else 0.24,
    ): Int {
        val lab = argbToOklab(argb)
        val (shiftA, shiftB) = when {
            lab.b < -0.025 -> -0.035 to 0.015 // Blue -> Electric Cyan
            lab.a > 0.025 -> -0.012 to 0.035  // Red/Rose -> Warm Peach
            else -> (lab.a * 0.10) to (lab.b * 0.10 + 0.015)
        }
        val targetL = if (isLightScene) {
            (lab.l + luminanceLift).coerceIn(0.78, 0.99)
        } else {
            (lab.l + luminanceLift).coerceIn(0.68, 0.96)
        }
        val lifted = Oklab(
            l = targetL,
            a = (lab.a + shiftA).coerceIn(-0.32, 0.32),
            b = (lab.b + shiftB).coerceIn(-0.32, 0.32),
        )
        return oklabToArgb(lifted, ArgbColor.alpha(argb) / 255.0)
    }

    fun lerpOklab(c1: Int, c2: Int, t: Float): Int {
        val clampedT = t.coerceIn(0f, 1f).toDouble()
        if (clampedT <= 0.0) return c1
        if (clampedT >= 1.0) return c2

        val lab1 = argbToOklab(c1)
        val lab2 = argbToOklab(c2)
        val a1 = ArgbColor.alpha(c1) / 255.0
        val a2 = ArgbColor.alpha(c2) / 255.0

        val interpolated = Oklab(
            l = lab1.l + (lab2.l - lab1.l) * clampedT,
            a = lab1.a + (lab2.a - lab1.a) * clampedT,
            b = lab1.b + (lab2.b - lab1.b) * clampedT,
        )
        val alpha = a1 + (a2 - a1) * clampedT
        return oklabToArgb(interpolated, alpha)
    }

    fun distanceSquared(c1: Oklab, c2: Oklab): Double {
        val dl = c1.l - c2.l
        val da = c1.a - c2.a
        val db = c1.b - c2.b
        return dl * dl + da * da + db * db
    }

    fun snapToAccentPair(wallpaperPrimaryArgb: Int?): AccentPair {
        if (wallpaperPrimaryArgb == null) return AccentPair.MORNING
        val target = argbToOklab(wallpaperPrimaryArgb.opaque())
        val candidates = listOf(
            AccentPair.MORNING to distanceSquared(target, MORNING_ANCHOR),
            AccentPair.SEA to distanceSquared(target, SEA_ANCHOR),
            AccentPair.EVENING to distanceSquared(target, EVENING_ANCHOR),
        )
        return candidates.minBy { it.second }.first
    }
}
