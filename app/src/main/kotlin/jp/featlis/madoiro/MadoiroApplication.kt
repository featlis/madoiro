package jp.featlis.madoiro

import android.app.Application
import jp.featlis.madoiro.recovery.CrashLoopGuard

class MadoiroApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        CrashLoopGuard.install(this)
    }
}
