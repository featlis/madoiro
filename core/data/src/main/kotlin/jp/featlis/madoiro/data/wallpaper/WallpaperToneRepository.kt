package jp.featlis.madoiro.data.wallpaper

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import jp.featlis.madoiro.domain.color.WallpaperBackdropSample
import jp.featlis.madoiro.domain.color.WcagContrast

class WallpaperToneRepository(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var colorsListener: Any? = null

    fun readCurrentSample(): WallpaperBackdropSample {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
            return fallbackSample()
        }
        return runCatching {
            val manager = WallpaperManager.getInstance(appContext)
            val colors = manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            toBackdropSample(colors)
        }.getOrElse {
            fallbackSample()
        }
    }

    fun start(onChanged: (WallpaperBackdropSample) -> Unit) {
        onChanged(readCurrentSample())
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return
        stop()
        runCatching {
            val manager = WallpaperManager.getInstance(appContext)
            val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    onChanged(toBackdropSample(colors))
                }
            }
            manager.addOnColorsChangedListener(listener, mainHandler)
            colorsListener = listener
        }
    }

    fun stop() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return
        val listener = colorsListener as? WallpaperManager.OnColorsChangedListener ?: return
        colorsListener = null
        runCatching {
            WallpaperManager.getInstance(appContext).removeOnColorsChangedListener(listener)
        }
    }

    @RequiresApi(Build.VERSION_CODES.O_MR1)
    private fun toBackdropSample(colors: WallpaperColors?): WallpaperBackdropSample {
        if (colors == null) return fallbackSample()
        val primary = colors.primaryColor.toArgb()
        val backgrounds = buildList {
            add(primary)
            colors.secondaryColor?.toArgb()?.let { add(it) }
            colors.tertiaryColor?.toArgb()?.let { add(it) }
        }
        val isDarkOrUnknown = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) == 0
        } else {
            WcagContrast.relativeLuminance(primary) < 0.38
        }
        return WallpaperBackdropSample(
            sampleBackgroundsArgb = backgrounds.ifEmpty { DEFAULT_SAMPLE_BACKGROUNDS },
            isDarkOrUnknown = isDarkOrUnknown,
            primaryColorArgb = primary,
        )
    }

    private fun fallbackSample(): WallpaperBackdropSample = WallpaperBackdropSample(
        sampleBackgroundsArgb = DEFAULT_SAMPLE_BACKGROUNDS,
        isDarkOrUnknown = true,
        primaryColorArgb = null,
    )

    companion object {
        private val DEFAULT_SAMPLE_BACKGROUNDS = listOf(
            0xFFFFFFFF.toInt(),
            0xFF000000.toInt(),
        )
    }
}
