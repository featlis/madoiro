package jp.featlis.madoiro.domain.color

import kotlin.math.roundToInt

object ArgbColor {

    fun alpha(argb: Int): Int = (argb ushr 24) and 0xFF

    fun red(argb: Int): Int = (argb ushr 16) and 0xFF

    fun green(argb: Int): Int = (argb ushr 8) and 0xFF

    fun blue(argb: Int): Int = argb and 0xFF

    fun argb(alpha: Int, red: Int, green: Int, blue: Int): Int {
        val a = alpha.coerceIn(0, 255)
        val r = red.coerceIn(0, 255)
        val g = green.coerceIn(0, 255)
        val b = blue.coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun opaque(argb: Int): Int = argb or 0xFF000000.toInt()

    fun withAlpha(argb: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        return (argb and 0x00FFFFFF) or (a shl 24)
    }

    /**
     * Composites [fgArgb] over [bgArgb] using sRGB Porter-Duff SrcOver.
     */
    fun compositeOver(fgArgb: Int, bgArgb: Int): Int {
        val fa = alpha(fgArgb) / 255.0
        if (fa >= 1.0) return fgArgb
        if (fa <= 0.0) return bgArgb

        val ba = alpha(bgArgb) / 255.0
        val outA = fa + ba * (1.0 - fa)
        if (outA <= 0.0) return 0

        val invFa = 1.0 - fa
        val outR = (red(fgArgb) * fa + red(bgArgb) * ba * invFa) / outA
        val outG = (green(fgArgb) * fa + green(bgArgb) * ba * invFa) / outA
        val outB = (blue(fgArgb) * fa + blue(bgArgb) * ba * invFa) / outA

        return argb(
            alpha = (outA * 255.0).roundToInt(),
            red = outR.roundToInt(),
            green = outG.roundToInt(),
            blue = outB.roundToInt(),
        )
    }
}

fun Int.withAlpha(alpha: Float): Int = ArgbColor.withAlpha(this, alpha)

fun Int.opaque(): Int = ArgbColor.opaque(this)
