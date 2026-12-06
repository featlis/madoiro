package jp.featlis.madoiro

import android.app.Application
import jp.featlis.madoiro.data.icon.AppIconCache
import jp.featlis.madoiro.recovery.CrashLoopGuard

class MadoiroApplication : Application() {

    @Volatile
    var appIconCache: AppIconCache? = null

    override fun onCreate() {
        super.onCreate()
        CrashLoopGuard.install(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        appIconCache?.onTrimMemory(level)
    }
}
