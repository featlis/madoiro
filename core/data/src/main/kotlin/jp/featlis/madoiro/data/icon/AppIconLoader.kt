package jp.featlis.madoiro.data.icon

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.os.UserManager
import kotlin.math.roundToInt

class AppIconLoader(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
    private val userManager = appContext.getSystemService(Context.USER_SERVICE) as? UserManager

    fun loadIconBitmap(key: IconCacheKey): Bitmap? {
        val densityDpi = appContext.resources.displayMetrics.densityDpi
        val targetSizePx = (44f * appContext.resources.displayMetrics.density)
            .roundToInt()
            .coerceIn(44, MAX_ICON_SIZE_PX)
        val userHandle = userManager?.getUserForSerialNumber(key.userSerialNumber) ?: Process.myUserHandle()
        val activities = launcherApps?.getActivityList(key.packageName, userHandle).orEmpty()
        val activityInfo = activities.firstOrNull { it.componentName.className == key.className }
            ?: activities.firstOrNull()
            ?: return null

        val rawDrawable = runCatching { activityInfo.getBadgedIcon(densityDpi) }.getOrNull()
            ?: runCatching { activityInfo.getIcon(densityDpi) }.getOrNull()
            ?: return null

        return renderDrawableToBitmap(
            drawable = rawDrawable,
            sizePx = targetSizePx,
            isMonochrome = key.isMonochrome,
            resolvedTintArgb = key.resolvedTintArgb,
        )
    }

    companion object {
        const val MAX_ICON_SIZE_PX = 144
        const val MONOCHROME_LIGHT_TINT_ARGB = 0xFF141414.toInt()
        const val MONOCHROME_DARK_TINT_ARGB = 0xFFF5F5F5.toInt()

        fun resolveMonochromeTintArgb(isLight: Boolean): Int {
            return if (isLight) MONOCHROME_LIGHT_TINT_ARGB else MONOCHROME_DARK_TINT_ARGB
        }

        fun renderDrawableToBitmap(
            drawable: Drawable,
            sizePx: Int,
            isMonochrome: Boolean,
            resolvedTintArgb: Int,
        ): Bitmap {
            val clampedSize = sizePx.coerceIn(1, MAX_ICON_SIZE_PX)
            val bitmap = Bitmap.createBitmap(clampedSize, clampedSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            if (!isMonochrome) {
                drawable.setBounds(0, 0, clampedSize, clampedSize)
                drawable.draw(canvas)
                return bitmap
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                drawable is AdaptiveIconDrawable
            ) {
                val mono = drawable.monochrome
                if (mono != null) {
                    val mutated = mono.mutate()
                    val inset = -(clampedSize * 0.18f).roundToInt()
                    mutated.colorFilter = PorterDuffColorFilter(resolvedTintArgb, PorterDuff.Mode.SRC_IN)
                    mutated.setBounds(inset, inset, clampedSize - inset, clampedSize - inset)
                    mutated.draw(canvas)
                    return bitmap
                }
            }

            // Fallback for API 26-32 or AdaptiveIconDrawable without a monochrome layer:
            // draw once into the target bitmap and convert in-place to pure neutral high-contrast grayscale
            // (zero second Bitmap allocation, guaranteed R == G == B, white stays 255, black stays 0).
            drawable.setBounds(0, 0, clampedSize, clampedSize)
            drawable.draw(canvas)
            applyNeutralMonochromeInPlace(bitmap)
            return bitmap
        }

        internal fun applyNeutralMonochromeInPlace(bitmap: Bitmap) {
            val width = bitmap.width
            val height = bitmap.height
            val pixelCount = width * height
            val pixels = IntArray(pixelCount)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val contrast = 1.25f
            for (i in 0 until pixelCount) {
                val argb = pixels[i]
                val a = (argb ushr 24) and 0xFF
                if (a == 0) continue
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                val v = ((luma - 127.5f) * contrast + 127.5f).roundToInt().coerceIn(0, 255)
                pixels[i] = (a shl 24) or (v shl 16) or (v shl 8) or v
            }
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }
}
