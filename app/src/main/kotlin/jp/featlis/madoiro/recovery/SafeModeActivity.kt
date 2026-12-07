package jp.featlis.madoiro.recovery

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import jp.featlis.madoiro.MainActivity
import jp.featlis.madoiro.MadoiroApplication
import jp.featlis.madoiro.R
import jp.featlis.madoiro.data.db.MadoiroDatabase
import jp.featlis.madoiro.data.prefs.UserSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File

class SafeModeActivity : Activity() {

    internal var processTerminator: () -> Unit = { Process.killProcess(Process.myPid()) }
    internal var processTerminationDelayMs: Long = 300L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_safe_mode)
        applyLightSystemBarAppearance()

        val rootView = findViewById<View>(R.id.safe_mode_root)
        applySystemBarInsets(rootView)

        val crashLogView = findViewById<TextView>(R.id.safe_mode_crash_log)
        crashLogView.text = CrashLoopGuard.readLastCrashLog(this)
            ?: "記録されたクラッシュログはありません"

        findViewById<Button>(R.id.btn_restore_home).setOnClickListener {
            openHomeSettings()
        }

        findViewById<Button>(R.id.btn_reset_and_restart).setOnClickListener {
            confirmAndResetAppData()
        }

        findViewById<Button>(R.id.btn_copy_crash_log).setOnClickListener {
            copyCrashLog()
        }
    }

    private fun applySystemBarInsets(rootView: View) {
        val baseLeft = rootView.paddingLeft
        val baseTop = rootView.paddingTop
        val baseRight = rootView.paddingRight
        val baseBottom = rootView.paddingBottom

        rootView.setOnApplyWindowInsetsListener { view, insets ->
            val left: Int
            val top: Int
            val right: Int
            val bottom: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val systemBars = insets.getInsets(WindowInsets.Type.systemBars())
                left = systemBars.left
                top = systemBars.top
                right = systemBars.right
                bottom = systemBars.bottom
            } else {
                @Suppress("DEPRECATION")
                left = insets.systemWindowInsetLeft
                @Suppress("DEPRECATION")
                top = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                right = insets.systemWindowInsetRight
                @Suppress("DEPRECATION")
                bottom = insets.systemWindowInsetBottom
            }
            view.setPadding(
                baseLeft + left,
                baseTop + top,
                baseRight + right,
                baseBottom + bottom,
            )
            insets
        }
        rootView.requestApplyInsets()
    }

    private fun applyLightSystemBarAppearance() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(mask, mask)
        } else {
            @Suppress("DEPRECATION")
            var flags = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                @Suppress("DEPRECATION")
                flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = flags
        }
    }

    private fun openHomeSettings() {
        val homeSettingsIntent = Intent(Settings.ACTION_HOME_SETTINGS)
        val started = runCatching { startActivity(homeSettingsIntent) }.isSuccess
        if (!started) {
            runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    private fun confirmAndResetAppData() {
        AlertDialog.Builder(this)
            .setTitle("設定とデータをリセット")
            .setMessage(RESET_CONFIRMATION_MESSAGE)
            .setNegativeButton("キャンセル", null)
            .setPositiveButton("リセットして再起動") { _, _ ->
                resetAndRestart()
            }
            .show()
    }

    @SuppressLint("ApplySharedPref")
    private fun resetAndRestart() {
        val madoiroApp = application as? MadoiroApplication
        val settingsStore = madoiroApp?.settingsStore ?: UserSettingsStore.create(this)
        runBlocking(Dispatchers.IO) {
            runCatching { settingsStore.clearAll() }
            MadoiroDatabase.closeAndClearInstance()
            databaseList().forEach { dbName ->
                deleteDatabase(dbName)
            }
            File(filesDir, "datastore").deleteRecursively()
            getSharedPreferences(UserSettingsStore.SYNC_MIRROR_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
            cacheDir.listFiles()?.forEach { entry ->
                entry.deleteRecursively()
            }
            CrashLoopGuard.clearAll(this@SafeModeActivity)
        }

        val restartIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        startActivity(restartIntent)
        finishAffinity()
        Handler(Looper.getMainLooper()).postDelayed({
            processTerminator()
        }, processTerminationDelayMs)
    }

    private fun copyCrashLog() {
        val log = CrashLoopGuard.readLastCrashLog(this)
        if (log.isNullOrBlank()) {
            Toast.makeText(this, "コピーするクラッシュログがありません", Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Madoiro crash log", log))
        Toast.makeText(this, "クラッシュログをコピーしました", Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val RESET_CONFIRMATION_MESSAGE =
            "お気に入り一覧・並び順・非表示アプリ設定・テーマ/天気設定・キャッシュがすべて初期化されます（端末のアプリ自体は消えません）。実行しますか？"

        fun launch(context: Context) {
            val intent = Intent(context, SafeModeActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            context.startActivity(intent)
        }
    }
}
