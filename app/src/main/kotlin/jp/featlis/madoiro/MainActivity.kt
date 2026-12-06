package jp.featlis.madoiro

import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import jp.featlis.madoiro.data.apps.DefaultHomeChecker
import jp.featlis.madoiro.data.apps.QueriesCapabilityProbe
import jp.featlis.madoiro.data.prefs.UserSettingsStore
import jp.featlis.madoiro.data.wallpaper.WallpaperToneRepository
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.color.WallpaperBackdropSample
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.LaunchableAppSample
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.recovery.CrashLoopGuard
import jp.featlis.madoiro.recovery.SafeModeActivity
import jp.featlis.madoiro.ui.home.HomeControlTab
import jp.featlis.madoiro.ui.home.HomeScreen
import jp.featlis.madoiro.ui.home.rememberAmbientStateController
import jp.featlis.madoiro.ui.light.rememberMotionEnvironment
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {

    private var probeResult by mutableStateOf<QueriesProbeResult?>(null)
    private var currentDateTime by mutableStateOf(LocalDateTime.now())
    private var wallpaperSample by mutableStateOf<WallpaperBackdropSample?>(null)
    private var isHomeResumed by mutableStateOf(false)
    private var motionRefreshKey by mutableIntStateOf(0)
    private var isControlSheetOpen by mutableStateOf(false)
    private var controlSheetTab by mutableStateOf(HomeControlTab.APPEARANCE)
    private var openedFromFavoritesGuide by mutableStateOf(false)
    private var wakeTriggerCounter by mutableIntStateOf(0)

    private lateinit var settingsStore: UserSettingsStore
    private lateinit var wallpaperToneRepository: WallpaperToneRepository

    private val stabilityHandler = Handler(Looper.getMainLooper())
    private val markStableRunnable = Runnable {
        CrashLoopGuard.markStable(this)
    }

    private val timeAndPowerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshTime()
            if (intent?.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED ||
                intent?.action == Intent.ACTION_SCREEN_ON
            ) {
                motionRefreshKey++
            }
            if (intent?.action == Intent.ACTION_SCREEN_ON) {
                wakeTriggerCounter++
            }
        }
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

        settingsStore = UserSettingsStore.create(applicationContext)
        wallpaperToneRepository = WallpaperToneRepository(applicationContext)

        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    wallpaperToneRepository.start { sample ->
                        wallpaperSample = sample
                    }
                    registerTimeAndPowerReceiver()
                    refreshTime()
                    motionRefreshKey++
                }

                override fun onStop(owner: LifecycleOwner) {
                    wallpaperToneRepository.stop()
                    unregisterTimeAndPowerReceiver()
                }
            },
        )

        refreshProbe()
        refreshTime()

        setContent {
            val appearanceSettings by settingsStore.appearanceSettings.collectAsState(
                initial = AppearanceSettings(),
            )
            val scope = rememberCoroutineScope()
            var previousIsLight by remember { mutableStateOf<Boolean?>(null) }

            val minuteOfDay = currentDateTime.hour * 60 + currentDateTime.minute
            val resolvedPalette = remember(
                minuteOfDay,
                appearanceSettings,
                wallpaperSample,
                previousIsLight,
            ) {
                ScenePaletteResolver.resolve(
                    minuteOfDay = minuteOfDay,
                    settings = appearanceSettings,
                    wallpaperSample = wallpaperSample,
                    previousIsLight = previousIsLight,
                )
            }

            LaunchedEffect(resolvedPalette.isLight) {
                previousIsLight = resolvedPalette.isLight
                syncSystemBarsPolarity(resolvedPalette.isLight)
            }

            LaunchedEffect(appearanceSettings.backgroundStyle, resolvedPalette.skyMidArgb) {
                syncWallpaperWindowFlags(
                    backgroundStyle = appearanceSettings.backgroundStyle,
                    fallbackBgArgb = resolvedPalette.skyMidArgb,
                )
            }

            val motionEnvironment = rememberMotionEnvironment(
                isHomeResumed = isHomeResumed,
                refreshKey = motionRefreshKey,
            )
            val ambientController = rememberAmbientStateController(
                allowAutoAmbient = motionEnvironment.allowAutoAmbient,
                hasOpenOverlay = isControlSheetOpen,
            )

            LaunchedEffect(wakeTriggerCounter) {
                if (wakeTriggerCounter > 0) {
                    ambientController.wake()
                }
            }

            BackHandler(enabled = true) {
                if (isControlSheetOpen) {
                    isControlSheetOpen = false
                }
                // Launcher root home does not exit on system Back.
            }

            val formattedTime = remember(currentDateTime) {
                currentDateTime.format(TIME_FORMATTER)
            }
            val formattedDate = remember(currentDateTime) {
                currentDateTime.format(DATE_FORMATTER)
            }
            val currentProbe = probeResult ?: QueriesCapabilityProbe.inspect(this)

            HomeScreen(
                palette = resolvedPalette,
                formattedTime = formattedTime,
                formattedDate = formattedDate,
                appearanceSettings = appearanceSettings,
                probeResult = currentProbe,
                isDebug = BuildConfig.DEBUG,
                motionEnvironment = motionEnvironment,
                ambientController = ambientController,
                isControlSheetOpen = isControlSheetOpen,
                controlSheetTab = controlSheetTab,
                openedFromFavoritesGuide = openedFromFavoritesGuide,
                onOpenControlSheet = { tab, fromFavorites ->
                    controlSheetTab = tab
                    openedFromFavoritesGuide = fromFavorites
                    isControlSheetOpen = true
                },
                onCloseControlSheet = {
                    isControlSheetOpen = false
                },
                onSelectSceneMode = { mode ->
                    scope.launch { settingsStore.setSceneMode(mode) }
                },
                onSelectLightIntensity = { intensity ->
                    scope.launch { settingsStore.setLightIntensity(intensity) }
                },
                onSelectLightMotion = { motion ->
                    scope.launch { settingsStore.setLightMotion(motion) }
                },
                onSelectBackgroundStyle = { style ->
                    scope.launch { settingsStore.setBackgroundStyle(style) }
                },
                onSelectAccentPreference = { pref ->
                    scope.launch { settingsStore.setAccentPreference(pref) }
                },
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
        isControlSheetOpen = false
        wakeTriggerCounter++
        refreshTime()
        refreshProbe()
    }

    override fun onResume() {
        super.onResume()
        isHomeResumed = true
        motionRefreshKey++
        refreshTime()
        refreshProbe()
        stabilityHandler.removeCallbacks(markStableRunnable)
        stabilityHandler.postDelayed(markStableRunnable, CrashLoopGuard.STABLE_DURATION_MS)
    }

    override fun onPause() {
        super.onPause()
        isHomeResumed = false
        stabilityHandler.removeCallbacks(markStableRunnable)
        CrashLoopGuard.markPaused(this)
    }

    private fun registerTimeAndPowerReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        ContextCompat.registerReceiver(
            this,
            timeAndPowerReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    private fun unregisterTimeAndPowerReceiver() {
        runCatching { unregisterReceiver(timeAndPowerReceiver) }
    }

    private fun syncSystemBarsPolarity(isLight: Boolean) {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = isLight
            isAppearanceLightNavigationBars = isLight
        }
    }

    private fun syncWallpaperWindowFlags(
        backgroundStyle: BackgroundStyle,
        fallbackBgArgb: Int,
    ) {
        if (backgroundStyle == BackgroundStyle.WALLPAPER_PHOTO) {
            window.setFormat(PixelFormat.TRANSLUCENT)
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(fallbackBgArgb))
        }
    }

    private fun refreshTime() {
        currentDateTime = LocalDateTime.now()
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

    private fun launchSampleApp(
        sample: LaunchableAppSample,
        sourceBounds: Rect?,
    ) {
        val optionsBundle = if (sourceBounds != null && sourceBounds.width() > 0 && sourceBounds.height() > 0) {
            runCatching {
                ActivityOptions.makeClipRevealAnimation(
                    window.decorView,
                    sourceBounds.left,
                    sourceBounds.top,
                    sourceBounds.width(),
                    sourceBounds.height(),
                ).toBundle()
            }.getOrNull()
        } else {
            null
        }

        val launched = QueriesCapabilityProbe.launchSampleApp(
            context = this,
            sample = sample,
            sourceBounds = sourceBounds,
            activityOptions = optionsBundle,
        )
        if (!launched) {
            Toast.makeText(
                this,
                "${sample.label} を起動できませんでした",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    companion object {
        private val TIME_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("HH:mm", Locale.JAPAN)
        private val DATE_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("M月d日（E）", Locale.JAPANESE)
    }
}
