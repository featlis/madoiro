package jp.featlis.madoiro

import android.app.Application
import jp.featlis.madoiro.data.apps.LauncherAppsRepository
import jp.featlis.madoiro.data.icon.AppIconCache
import jp.featlis.madoiro.data.prefs.UserSettingsStore
import jp.featlis.madoiro.recovery.CrashLoopGuard

class MadoiroApplication : Application() {

    private val appIconCacheDelegate = lazy { AppIconCache() }
    val appIconCache: AppIconCache by appIconCacheDelegate

    val settingsStore: UserSettingsStore by lazy {
        UserSettingsStore.create(this)
    }

    private val launcherAppsRepositoryDelegate = lazy {
        LauncherAppsRepository(this) { pkg ->
            if (appIconCacheDelegate.isInitialized()) {
                appIconCache.invalidatePackage(pkg)
            }
        }
    }
    val launcherAppsRepository: LauncherAppsRepository by launcherAppsRepositoryDelegate

    override fun onCreate() {
        super.onCreate()
        CrashLoopGuard.install(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (appIconCacheDelegate.isInitialized()) {
            appIconCache.onTrimMemory(level)
        }
    }

    override fun onTerminate() {
        if (launcherAppsRepositoryDelegate.isInitialized()) {
            launcherAppsRepository.stop()
        }
        super.onTerminate()
    }
}
