package jp.featlis.madoiro

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.ui.platform.AbstractComposeView
import jp.featlis.madoiro.data.db.MadoiroDatabase
import jp.featlis.madoiro.data.prefs.UserSettingsStore
import jp.featlis.madoiro.domain.model.OrientationLockMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityConfigTest {

    private fun disposeComposeViews(view: View?) {
        if (view is AbstractComposeView) {
            view.disposeComposition()
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                disposeComposeViews(view.getChildAt(i))
            }
        }
    }

    @Test
    fun `manifest declares rotation configChanges without density or locale`() {
        val context = RuntimeEnvironment.getApplication()
        val info = context.packageManager.getActivityInfo(
            ComponentName(context, MainActivity::class.java),
            PackageManager.GET_META_DATA,
        )
        val expectedFlags = ActivityInfo.CONFIG_ORIENTATION or
            ActivityInfo.CONFIG_SCREEN_SIZE or
            ActivityInfo.CONFIG_SCREEN_LAYOUT or
            ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or
            ActivityInfo.CONFIG_KEYBOARD_HIDDEN
        assertEquals(expectedFlags, info.configChanges and expectedFlags)
        assertEquals(0, info.configChanges and ActivityInfo.CONFIG_DENSITY)
        assertEquals(0, info.configChanges and ActivityInfo.CONFIG_LOCALE)
    }

    @Test
    fun `main activity keeps windowShowWallpaper theme attribute and preserves wallpaper flag across rotation`() {
        val app = RuntimeEnvironment.getApplication()
        val prevScale = Settings.Global.getFloat(
            app.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        Settings.Global.putFloat(
            app.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f,
        )
        val mirrorPrefs = app.getSharedPreferences(UserSettingsStore.SYNC_MIRROR_PREFS_NAME, Context.MODE_PRIVATE)
        mirrorPrefs.edit().putString("orientation_lock", OrientationLockMode.LANDSCAPE.name).commit()

        val controller = Robolectric.buildActivity(MainActivity::class.java)
        try {
            val activity = controller.create().get()

            assertEquals(
                ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE,
                activity.requestedOrientation,
            )

            val attrs = activity.obtainStyledAttributes(intArrayOf(android.R.attr.windowShowWallpaper))
            val showWallpaper = attrs.getBoolean(0, false)
            attrs.recycle()
            assertTrue("Theme.Madoiro must keep windowShowWallpaper=true", showWallpaper)

            assertEquals(
                WindowManager.LayoutParams.ROTATION_ANIMATION_CROSSFADE,
                activity.window.attributes.rotationAnimation,
            )

            val wallpaperFlagBefore = activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER
            val newConfig = Configuration(activity.resources.configuration).apply {
                orientation = Configuration.ORIENTATION_LANDSCAPE
            }
            activity.onConfigurationChanged(newConfig)
            val wallpaperFlagAfter = activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER
            assertEquals(wallpaperFlagBefore, wallpaperFlagAfter)
        } finally {
            disposeComposeViews(controller.get().window.decorView)
            runCatching { controller.destroy() }
            runCatching { shadowOf(Looper.getMainLooper()).idle() }
            (app as? MadoiroApplication)?.launcherAppsRepository?.stop()
            MadoiroDatabase.resetForTests()
            mirrorPrefs.edit().clear().commit()
            Settings.Global.putFloat(
                app.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                prevScale,
            )
        }
    }
}
