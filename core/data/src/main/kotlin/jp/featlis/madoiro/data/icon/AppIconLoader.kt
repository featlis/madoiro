package jp.featlis.madoiro.data.icon

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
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
        val targetSizePx = (48f * appContext.resources.displayMetrics.density).roundToInt().coerceAtLeast(48)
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
        fun renderDrawableToBitmap(
            drawable: Drawable,
            sizePx: Int,
            isMonochrome: Boolean,
            resolvedTintArgb: Int,
        ): Bitmap {
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            if (!isMonochrome) {
                drawable.setBounds(0, 0, sizePx, sizePx)
                drawable.draw(canvas)
                return bitmap
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                drawable is AdaptiveIconDrawable
            ) {
                val mono = drawable.monochrome
                if (mono != null) {
                    val mutated = mono.mutate()
                    val inset = -(sizePx * 0.18f).roundToInt()
                    mutated.colorFilter = PorterDuffColorFilter(resolvedTintArgb, PorterDuff.Mode.SRC_IN)
                    mutated.setBounds(inset, inset, sizePx - inset, sizePx - inset)
                    mutated.draw(canvas)
                    return bitmap
                }
            }

            // Fallback for API 26-32 or AdaptiveIconDrawable without a monochrome layer:
            // render normal icon into a temp bitmap, then composite with grayscale + duotone tint.
            val rawBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val rawCanvas = Canvas(rawBitmap)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(rawCanvas)

            val grayscale = ColorMatrix().apply { setSaturation(0f) }
            val r = ((resolvedTintArgb shr 16) and 0xFF) / 255f
            val g = ((resolvedTintArgb shr 8) and 0xFF) / 255f
            val b = (resolvedTintArgb and 0xFF) / 255f
            val duotone = ColorMatrix(
                floatArrayOf(
                    0.45f + 0.55f * r, 0f, 0f, 0f, r * 28f,
                    0f, 0.45f + 0.55f * g, 0f, 0f, g * 28f,
                    0f, 0f, 0.45f + 0.55f * b, 0f, b * 28f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            grayscale.postConcat(duotone)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(grayscale)
            }
            canvas.drawBitmap(rawBitmap, 0f, 0f, paint)
            rawBitmap.recycle()
            return bitmap
        }
    }
}
