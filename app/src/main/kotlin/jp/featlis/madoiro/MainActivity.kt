package jp.featlis.madoiro

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import jp.featlis.madoiro.data.apps.DefaultHomeChecker
import jp.featlis.madoiro.data.apps.QueriesCapabilityProbe
import jp.featlis.madoiro.domain.model.LaunchableAppSample
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.recovery.CrashLoopGuard
import jp.featlis.madoiro.recovery.SafeModeActivity
import jp.featlis.madoiro.ui.onboarding.DefaultLauncherGuideScreen

class MainActivity : ComponentActivity() {

    private var probeResult by mutableStateOf<QueriesProbeResult?>(null)

    private val stabilityHandler = Handler(Looper.getMainLooper())
    private val markStableRunnable = Runnable {
        CrashLoopGuard.markStable(this)
    }

    private val homeRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        refreshProbe()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (CrashLoopGuard.recordLaunchAndShouldEnterSafeMode(this)) {
            SafeModeActivity.launch(this)
            finish()
            return
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
        )
        refreshProbe()

        setContent {
            BackHandler(enabled = true) {
                // Launcher root home does not exit on system Back.
            }

            val currentProbe = probeResult ?: QueriesCapabilityProbe.inspect(this)
            DefaultLauncherGuideScreen(
                probeResult = currentProbe,
                isDebug = BuildConfig.DEBUG,
                onRequestDefaultHome = ::requestDefaultHome,
                onOpenHomeSettings = ::openHomeSettings,
                onRefreshProbe = ::refreshProbe,
                onLaunchSampleApp = ::launchSampleApp,
                onOpenSafeMode = { SafeModeActivity.launch(this) },
                onTriggerTestCrash = {
                    if (BuildConfig.DEBUG) {
                        throw RuntimeException("Step 0 SafeMode test crash")
                    }
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        refreshProbe()
    }

    override fun onResume() {
        super.onResume()
        refreshProbe()
        stabilityHandler.removeCallbacks(markStableRunnable)
        stabilityHandler.postDelayed(markStableRunnable, CrashLoopGuard.STABLE_DURATION_MS)
    }

    override fun onPause() {
        super.onPause()
        stabilityHandler.removeCallbacks(markStableRunnable)
        CrashLoopGuard.markPaused(this)
    }

    private fun refreshProbe() {
        probeResult = QueriesCapabilityProbe.inspect(this)
    }

    private fun requestDefaultHome() {
        when (val action = DefaultHomeChecker.createSwitchToDefaultAction(this)) {
            is DefaultHomeChecker.DefaultHomeSwitchAction.RequestRole -> {
                homeRoleLauncher.launch(action.intent)
            }
            is DefaultHomeChecker.DefaultHomeSwitchAction.OpenHomeSettings -> {
                runCatching { startActivity(action.intent) }
            }
        }
    }

    private fun openHomeSettings() {
        runCatching {
            startActivity(DefaultHomeChecker.createOpenHomeSettingsIntent())
        }
    }

    private fun launchSampleApp(sample: LaunchableAppSample) {
        val launched = QueriesCapabilityProbe.launchSampleApp(this, sample)
        if (!launched) {
            Toast.makeText(
                this,
                "${sample.label} を起動できませんでした",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
}
