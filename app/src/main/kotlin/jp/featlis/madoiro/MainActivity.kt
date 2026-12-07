package jp.featlis.madoiro

import android.Manifest
import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import jp.featlis.madoiro.data.apps.AppLauncherExecutor
import jp.featlis.madoiro.data.apps.DefaultHomeChecker
import jp.featlis.madoiro.data.apps.LauncherAppsRepository
import jp.featlis.madoiro.data.apps.QueriesCapabilityProbe
import jp.featlis.madoiro.data.calendar.CalendarEventRepository
import jp.featlis.madoiro.data.db.AddFavoriteResult
import jp.featlis.madoiro.data.db.AppStateRepository
import jp.featlis.madoiro.data.db.MadoiroDatabase
import jp.featlis.madoiro.data.haptics.MadoiroHaptics
import jp.featlis.madoiro.data.icon.AppIconCache
import jp.featlis.madoiro.data.icon.AppIconLoader
import jp.featlis.madoiro.data.prefs.UserSettingsStore
import jp.featlis.madoiro.data.wallpaper.WallpaperToneRepository
import jp.featlis.madoiro.data.weather.CoarseLocationProvider
import jp.featlis.madoiro.data.weather.OpenMeteoWeatherRepository
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.color.WallpaperBackdropSample
import jp.featlis.madoiro.domain.context.NextStepRuleEngine
import jp.featlis.madoiro.domain.home.FavoritesCapacityCalculator
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppFilter
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.CalendarReadResult
import jp.featlis.madoiro.domain.model.ContextSettings
import jp.featlis.madoiro.domain.model.HomeRoleStatus
import jp.featlis.madoiro.domain.model.LaunchableAppSample
import jp.featlis.madoiro.domain.model.OrientationLockMode
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.domain.model.WeatherLocationMode
import jp.featlis.madoiro.domain.model.WeatherSnapshot
import jp.featlis.madoiro.recovery.CrashLoopGuard
import jp.featlis.madoiro.recovery.SafeModeActivity
import jp.featlis.madoiro.ui.home.HomeScreen
import jp.featlis.madoiro.ui.home.computeRecentApps
import jp.featlis.madoiro.ui.home.performRecentFirstLaunch
import jp.featlis.madoiro.ui.home.rememberAmbientStateController
import jp.featlis.madoiro.ui.light.rememberMotionEnvironment
import jp.featlis.madoiro.ui.settings.SettingsSubScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {

    private var probeResult by mutableStateOf<QueriesProbeResult?>(null)
    private var homeRoleStatus by mutableStateOf(
        HomeRoleStatus(
            isDefaultHome = false,
            currentDefaultPackage = null,
            currentDefaultActivity = null,
        ),
    )
    private var currentZoneId by mutableStateOf(ZoneId.systemDefault())
    private var currentDateTime by mutableStateOf(LocalDateTime.now())
    private var wallpaperSample by mutableStateOf<WallpaperBackdropSample?>(null)
    private var isHomeResumed by mutableStateOf(false)
    private var motionRefreshKey by mutableIntStateOf(0)
    private var currentIsLightForBars: Boolean? = null
    private var lastAutoContextRefreshElapsedMs: Long = 0L
    private var lastAutoContextRefreshDate: LocalDate? = null
    private var isDrawerOpen by mutableStateOf(false)
    private var isSearchOpen by mutableStateOf(false)
    private var isSettingsOpen by mutableStateOf(false)
    private var settingsSubScreen by mutableStateOf(SettingsSubScreen.ROOT)
    private var isReorderMode by mutableStateOf(false)
    private var isFavoritesPickerOpen by mutableStateOf(false)
    private var actionSheetApp by mutableStateOf<AppEntry?>(null)
    private var drawerFilter by mutableStateOf(AppFilter.ALL)
    private var drawerInitialBucket by mutableStateOf<String?>(null)
    private var wakeTriggerCounter by mutableIntStateOf(0)

    private var isNextStepDetailOpen by mutableStateOf(false)
    private var hasResolvedDefaultHome by mutableStateOf(false)
    private var showHideAppGuideDialog by mutableStateOf(false)
    private var calendarResult by mutableStateOf<CalendarReadResult>(CalendarReadResult.PermissionDenied)
    private var liveWeatherSnapshot by mutableStateOf<WeatherSnapshot?>(null)
    private var isRefreshingWeather by mutableStateOf(false)
    private var contextRefreshCounter by mutableIntStateOf(0)
    private var resumeTriggerCounter by mutableIntStateOf(0)

    private lateinit var database: MadoiroDatabase
    private lateinit var settingsStore: UserSettingsStore
    private lateinit var wallpaperToneRepository: WallpaperToneRepository
    private lateinit var appStateRepository: AppStateRepository
    private lateinit var launcherAppsRepository: LauncherAppsRepository
    private lateinit var weatherRepository: OpenMeteoWeatherRepository
    private lateinit var coarseLocationProvider: CoarseLocationProvider
    private lateinit var calendarRepository: CalendarEventRepository
    private lateinit var iconCache: AppIconCache
    private lateinit var iconLoader: AppIconLoader
    private lateinit var haptics: MadoiroHaptics

    private val stabilityHandler = Handler(Looper.getMainLooper())
    private val markStableRunnable = Runnable {
        CrashLoopGuard.markStable(this)
    }

    private val timeAndPowerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_TIMEZONE_CHANGED) {
                currentZoneId = ZoneId.systemDefault()
                contextRefreshCounter++
            }
            refreshTime()
            if (intent?.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED ||
                intent?.action == Intent.ACTION_SCREEN_ON ||
                intent?.action == Intent.ACTION_SCREEN_OFF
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
        refreshDefaultHomeStatusAsync()
        if (probeResult != null) {
            refreshProbeAsync()
        }
    }

    private val coarseLocationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        lifecycleScope.launch {
            if (granted) {
                settingsStore.setWeatherLocationMode(WeatherLocationMode.CURRENT_LOCATION)
            } else {
                settingsStore.setWeatherLocationMode(WeatherLocationMode.FIXED_CITY)
            }
            contextRefreshCounter++
        }
    }

    private val readCalendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        contextRefreshCounter++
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

        window.attributes = window.attributes.apply {
            rotationAnimation = WindowManager.LayoutParams.ROTATION_ANIMATION_CROSSFADE
        }

        val madoiroApp = application as? MadoiroApplication
        database = MadoiroDatabase.getInstance(applicationContext)
        settingsStore = madoiroApp?.settingsStore ?: UserSettingsStore.create(applicationContext)
        wallpaperToneRepository = WallpaperToneRepository(applicationContext)
        iconCache = madoiroApp?.appIconCache ?: AppIconCache()
        iconLoader = AppIconLoader(applicationContext)
        appStateRepository = AppStateRepository(database)
        launcherAppsRepository = madoiroApp?.launcherAppsRepository ?: LauncherAppsRepository(applicationContext) { pkg ->
            iconCache.invalidatePackage(pkg)
        }
        weatherRepository = OpenMeteoWeatherRepository.create(applicationContext)
        coarseLocationProvider = CoarseLocationProvider(applicationContext)
        calendarRepository = CalendarEventRepository(applicationContext)
        haptics = MadoiroHaptics(applicationContext)

        val startupAppearance = settingsStore.readInitialAppearanceSync()
        val initialSkippedDefaultHomeGuide = settingsStore.readHasSkippedDefaultHomeGuideSync()
        val initialOrientation = startupAppearance.orientationLock.toActivityInfoOrientation()
        if (requestedOrientation != initialOrientation) {
            requestedOrientation = initialOrientation
        }

        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    launcherAppsRepository.ensureStarted()
                    wallpaperToneRepository.start { sample ->
                        wallpaperSample = sample
                    }
                    registerTimeAndPowerReceiver()
                    refreshTime()
                    motionRefreshKey++
                }

                override fun onResume(owner: LifecycleOwner) {
                    resumeTriggerCounter++
                }

                override fun onStop(owner: LifecycleOwner) {
                    wallpaperToneRepository.stop()
                    unregisterTimeAndPowerReceiver()
                }
            },
        )

        refreshDefaultHomeStatusAsync()
        refreshTime()

        setContent {
            val appearanceSettings by settingsStore.appearanceSettings.collectAsStateWithLifecycle(
                initialValue = startupAppearance,
            )
            val contextSettings by settingsStore.contextSettings.collectAsStateWithLifecycle(
                initialValue = ContextSettings(),
            )
            val hasSkippedDefaultHomeGuide by settingsStore.hasSkippedDefaultHomeGuide.collectAsStateWithLifecycle(
                initialValue = initialSkippedDefaultHomeGuide,
            )
            val suppressHideAppGuide by settingsStore.suppressHideAppGuide.collectAsStateWithLifecycle(
                initialValue = false,
            )
            val cachedWeather by remember {
                weatherRepository.observeCachedWeather()
            }.collectAsStateWithLifecycle(initialValue = null)

            val rawApps by launcherAppsRepository.apps.collectAsStateWithLifecycle()
            val personalUserSerial = remember {
                val userManager = getSystemService(Context.USER_SERVICE) as? android.os.UserManager
                userManager?.getSerialNumberForUser(android.os.Process.myUserHandle()) ?: 0L
            }
            LaunchedEffect(rawApps) {
                if (rawApps.isNotEmpty()) {
                    appStateRepository.pruneUninstalled(
                        installedKeys = rawApps.map { it.appKey }.toSet(),
                        targetUserSerial = personalUserSerial,
                    )
                }
            }
            val favoriteEntities by appStateRepository.favorites.collectAsStateWithLifecycle(initialValue = emptyList())
            val hiddenEntities by appStateRepository.hiddenApps.collectAsStateWithLifecycle(initialValue = emptyList())
            val usageEntities by appStateRepository.usage.collectAsStateWithLifecycle(initialValue = emptyList())
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            var previousIsLight by remember { mutableStateOf<Boolean?>(null) }
            val configuration = LocalConfiguration.current
            val density = LocalDensity.current
            val maxFavorites = remember(
                configuration.screenWidthDp,
                configuration.screenHeightDp,
                density.fontScale,
            ) {
                FavoritesCapacityCalculator.computeRegistrationLimit(
                    portraitLongEdgeDp = maxOf(configuration.screenWidthDp, configuration.screenHeightDp).toFloat(),
                    fontScale = density.fontScale,
                )
            }

            val allApps = remember(rawApps, favoriteEntities, hiddenEntities, usageEntities) {
                LauncherAppsRepository.mergeAppState(
                    rawApps = rawApps,
                    favorites = favoriteEntities,
                    hiddenApps = hiddenEntities,
                    usage = usageEntities,
                )
            }
            val favoriteApps = remember(allApps) {
                allApps
                    .filter { it.isFavorite && !it.isHidden }
                    .sortedBy { it.favoriteOrder ?: Int.MAX_VALUE }
            }
            val hiddenApps = remember(allApps) {
                allApps.filter { it.isHidden }
            }
            var optimisticRecentKeys by remember { mutableStateOf<List<AppKey>>(emptyList()) }
            var recentSlot0Bounds by remember { mutableStateOf<Rect?>(null) }
            var pendingResumeHighlight by remember { mutableStateOf(false) }
            var recentHighlightSlot0Trigger by remember { mutableIntStateOf(0) }
            LaunchedEffect(resumeTriggerCounter) {
                if (pendingResumeHighlight) {
                    pendingResumeHighlight = false
                    recentHighlightSlot0Trigger++
                }
            }
            val recentApps = remember(allApps, optimisticRecentKeys) {
                computeRecentApps(allApps = allApps, optimisticKeys = optimisticRecentKeys)
            }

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
                currentIsLightForBars = resolvedPalette.isLight
                syncSystemBarsPolarity(resolvedPalette.isLight)
            }

            LaunchedEffect(appearanceSettings.monochromeIcons, resolvedPalette.isLight) {
                val activeTint = if (appearanceSettings.monochromeIcons) {
                    AppIconLoader.resolveMonochromeTintArgb(resolvedPalette.isLight)
                } else {
                    0
                }
                iconCache.evictUnusedVariants(
                    isMonochrome = appearanceSettings.monochromeIcons,
                    resolvedTintArgb = activeTint,
                )
            }

            LaunchedEffect(appearanceSettings.orientationLock) {
                val targetOrientation = appearanceSettings.orientationLock.toActivityInfoOrientation()
                if (requestedOrientation != targetOrientation) {
                    requestedOrientation = targetOrientation
                }
            }

            LaunchedEffect(isSettingsOpen) {
                if (isSettingsOpen && probeResult == null) {
                    refreshProbeAsync()
                }
            }

            val motionEnvironment = rememberMotionEnvironment(
                isHomeResumed = isHomeResumed,
                refreshKey = motionRefreshKey,
            )
            val showDefaultHomeGuide =
                hasResolvedDefaultHome && !homeRoleStatus.isDefaultHome && !hasSkippedDefaultHomeGuide
            val hasOverlay = showDefaultHomeGuide ||
                showHideAppGuideDialog ||
                isDrawerOpen ||
                isSearchOpen ||
                isSettingsOpen ||
                isFavoritesPickerOpen ||
                isNextStepDetailOpen ||
                actionSheetApp != null ||
                isReorderMode
            val ambientController = rememberAmbientStateController(
                allowAutoAmbient = motionEnvironment.allowAutoAmbient,
                hasOpenOverlay = hasOverlay,
            )

            LaunchedEffect(wakeTriggerCounter) {
                if (wakeTriggerCounter > 0) {
                    ambientController.wake()
                }
            }

            val zoneId = currentZoneId
            val todayIsoDate = remember(currentDateTime) {
                currentDateTime.toLocalDate().toString()
            }
            val nowMillis = remember(currentDateTime, zoneId) {
                currentDateTime.atZone(zoneId).toInstant().toEpochMilli()
            }

            LaunchedEffect(
                isHomeResumed,
                todayIsoDate,
                zoneId,
                contextRefreshCounter,
                contextSettings.weatherLocationMode,
                contextSettings.fixedCityId,
                contextSettings.customLatitude,
                contextSettings.customLongitude,
            ) {
                if (!isHomeResumed) return@LaunchedEffect
                runCatching {
                    calendarResult = calendarRepository.loadTodayAndTomorrowEvents(zoneId = zoneId)
                    val coords = if (coarseLocationProvider.hasPermission()) {
                        coarseLocationProvider.getCoarseCoordinates()
                    } else {
                        null
                    }

                    val fixedCity = contextSettings.resolveFixedCity()
                    val (targetLat, targetLon, targetLabel) = if (
                        contextSettings.weatherLocationMode == WeatherLocationMode.CURRENT_LOCATION &&
                        coords != null
                    ) {
                        Triple(coords.first, coords.second, "現在地")
                    } else {
                        Triple(fixedCity.latitude, fixedCity.longitude, fixedCity.nameJa)
                    }
                    liveWeatherSnapshot = weatherRepository.getWeather(
                        latitude = targetLat,
                        longitude = targetLon,
                        locationLabel = targetLabel,
                        forceManual = false,
                    )
                }.onFailure { error ->
                    android.util.Log.w("MainActivity", "Failed to load context/weather updates", error)
                }
            }

            val effectiveWeather = liveWeatherSnapshot ?: cachedWeather
            val calendarEventsPair = remember(calendarResult) {
                when (val res = calendarResult) {
                    CalendarReadResult.PermissionDenied -> emptyList<jp.featlis.madoiro.domain.model.CalendarEventItem>() to emptyList()
                    is CalendarReadResult.Error -> emptyList<jp.featlis.madoiro.domain.model.CalendarEventItem>() to emptyList()
                    is CalendarReadResult.Events -> res.todayEvents to res.tomorrowEvents
                }
            }
            val nextStepInfo = remember(
                nowMillis,
                calendarEventsPair,
                zoneId,
            ) {
                NextStepRuleEngine.evaluate(
                    nowMillis = nowMillis,
                    todayEvents = calendarEventsPair.first,
                    tomorrowEvents = calendarEventsPair.second,
                    zoneId = zoneId,
                )
            }

            // Back navigation priority:
            // 1. Dialog/Action/Picker/Detail -> 2. Search -> 3. Drawer -> 4. Settings -> 5. Reorder/Guide -> 6. Default home root.
            HomeBackHandler(
                isDefaultHome = homeRoleStatus.isDefaultHome,
                hasOverlay = hasOverlay,
                showDefaultHomeGuide = showDefaultHomeGuide,
                showHideAppGuideDialog = showHideAppGuideDialog,
                hasActionSheet = actionSheetApp != null,
                isFavoritesPickerOpen = isFavoritesPickerOpen,
                isNextStepDetailOpen = isNextStepDetailOpen,
                isSearchOpen = isSearchOpen,
                isDrawerOpen = isDrawerOpen,
                isSettingsOpen = isSettingsOpen,
                settingsSubScreen = settingsSubScreen,
                isReorderMode = isReorderMode,
                onDismissHideAppGuideDialog = { showHideAppGuideDialog = false },
                onDismissActionSheet = { actionSheetApp = null },
                onCloseFavoritesPicker = { isFavoritesPickerOpen = false },
                onCloseNextStepDetail = { isNextStepDetailOpen = false },
                onCloseSearch = { isSearchOpen = false },
                onCloseDrawer = { isDrawerOpen = false },
                onNavigateSettingsRoot = { settingsSubScreen = SettingsSubScreen.ROOT },
                onCloseSettings = { isSettingsOpen = false },
                onExitReorderMode = { isReorderMode = false },
                onSkipDefaultHomeGuide = {
                    scope.launch { settingsStore.setHasSkippedDefaultHomeGuide(true) }
                },
            )

            val formattedTime = remember(currentDateTime) {
                currentDateTime.format(TIME_FORMATTER)
            }
            val formattedDate = remember(currentDateTime) {
                currentDateTime.format(DATE_FORMATTER)
            }
            val currentProbe = remember(probeResult, homeRoleStatus, allApps.size) {
                probeResult ?: QueriesProbeResult(
                    apiLevel = Build.VERSION.SDK_INT,
                    selfPackageName = packageName,
                    totalLauncherActivities = allApps.size + 1,
                    externalLauncherActivities = allApps.size,
                    selfExcludedFromExternal = true,
                    launchIntentResolvedCount = allApps.size,
                    deleteIntentResolvable = true,
                    homeRoleStatus = homeRoleStatus,
                    sampleApps = emptyList(),
                )
            }
            val cacheMetrics = remember(
                isSettingsOpen,
                settingsSubScreen,
                allApps,
                appearanceSettings.monochromeIcons,
            ) {
                iconCache.snapshotMetrics()
            }

            HomeScreen(
                palette = resolvedPalette,
                formattedTime = formattedTime,
                formattedDate = formattedDate,
                appearanceSettings = appearanceSettings,
                probeResult = currentProbe,
                isDebug = BuildConfig.DEBUG,
                motionEnvironment = motionEnvironment,
                ambientController = ambientController,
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
                onSelectMonochromeIcons = { enabled ->
                    scope.launch { settingsStore.setMonochromeIcons(enabled) }
                },
                onSelectDrawerViewMode = { mode ->
                    scope.launch { settingsStore.setDrawerViewMode(mode) }
                },
                onSelectHomeFavoritesViewMode = { mode ->
                    scope.launch { settingsStore.setHomeFavoritesViewMode(mode) }
                },
                onSelectOrientationLock = { mode ->
                    scope.launch { settingsStore.setOrientationLock(mode) }
                },
                onSelectLightColorMode = { mode ->
                    scope.launch { settingsStore.setLightColorMode(mode) }
                },
                onSelectAmbientClockEmphasis = { enabled ->
                    scope.launch { settingsStore.setAmbientClockEmphasis(enabled) }
                },
                onSelectWallpaperBrightness = { brightness ->
                    scope.launch { settingsStore.setWallpaperBrightness(brightness) }
                },
                onSelectWallpaperOverlayOpacity = { opacity ->
                    scope.launch { settingsStore.setWallpaperOverlayOpacity(opacity) }
                },
                onRequestDefaultHome = ::requestDefaultHome,
                onOpenHomeSettings = ::openHomeSettings,
                onRefreshProbe = ::refreshProbeAsync,
                onLaunchSampleApp = ::launchSampleApp,
                onOpenSafeMode = { SafeModeActivity.launch(this) },
                onTriggerTestCrash = {
                    if (BuildConfig.DEBUG) {
                        throw RuntimeException("Step 0 SafeMode test crash")
                    }
                },
                favoriteApps = favoriteApps,
                recentApps = recentApps,
                recentHighlightSlot0Trigger = recentHighlightSlot0Trigger,
                onRecentSlot0BoundsChanged = { recentSlot0Bounds = it },
                allApps = allApps,
                hiddenApps = hiddenApps,
                maxFavorites = maxFavorites,
                iconCache = iconCache,
                iconLoader = iconLoader,
                haptics = haptics,
                iconCacheMetrics = cacheMetrics,
                isDrawerOpen = isDrawerOpen,
                isSearchOpen = isSearchOpen,
                isReorderMode = isReorderMode,
                isFavoritesPickerOpen = isFavoritesPickerOpen,
                actionSheetApp = actionSheetApp,
                drawerFilter = drawerFilter,
                drawerInitialBucket = drawerInitialBucket,
                snackbarHostState = snackbarHostState,
                onOpenDrawer = { bucket ->
                    if (bucket != null) {
                        drawerFilter = AppFilter.ALL
                    }
                    drawerInitialBucket = bucket
                    isDrawerOpen = true
                },
                onCloseDrawer = {
                    isDrawerOpen = false
                    drawerInitialBucket = null
                },
                onOpenSearch = {
                    isSearchOpen = true
                },
                onCloseSearch = {
                    isSearchOpen = false
                },
                onOpenFavoritesPicker = {
                    isFavoritesPickerOpen = true
                },
                onCloseFavoritesPicker = {
                    isFavoritesPickerOpen = false
                },
                onSaveFavorites = { selectedKeys ->
                    scope.launch { appStateRepository.setFavorites(selectedKeys, maxFavorites) }
                },
                onLaunchApp = { app, bounds ->
                    scope.launch {
                        performRecentFirstLaunch(
                            appKey = app.appKey,
                            tappedBounds = bounds,
                            getOptimisticKeys = { optimisticRecentKeys },
                            setOptimisticKeys = { optimisticRecentKeys = it },
                            closeOverlays = {
                                isDrawerOpen = false
                                drawerInitialBucket = null
                                isSearchOpen = false
                            },
                            awaitNextFrame = { withFrameNanos { } },
                            getSlot0Bounds = { recentSlot0Bounds },
                            executeLaunch = { launchBounds -> launchAppEntry(app, launchBounds) },
                            onSuccessRecord = {
                                pendingResumeHighlight = true
                                appStateRepository.recordLaunch(app.appKey)
                            },
                        )
                    }
                },
                onLongPressApp = { app ->
                    actionSheetApp = app
                },
                onDismissActionSheet = {
                    actionSheetApp = null
                },
                onToggleFavorite = { app ->
                    scope.launch {
                        if (app.isFavorite) {
                            appStateRepository.removeFavorite(app.appKey)
                        } else {
                            when (appStateRepository.addFavorite(app.appKey, maxFavorites)) {
                                AddFavoriteResult.LIMIT_REACHED -> {
                                    snackbarHostState.showSnackbar("お気に入りは最大${maxFavorites}件まで登録できます")
                                }
                                AddFavoriteResult.ADDED,
                                AddFavoriteResult.ALREADY_FAVORITE,
                                -> Unit
                            }
                        }
                    }
                },
                onEnterReorderMode = {
                    isSearchOpen = false
                    isDrawerOpen = false
                    isReorderMode = true
                },
                onExitReorderMode = {
                    isReorderMode = false
                },
                onReorderFavorites = { orderedKeys ->
                    scope.launch { appStateRepository.reorderFavorites(orderedKeys, maxFavorites) }
                },
                onHideApp = { app ->
                    scope.launch {
                        val result = appStateRepository.hideApp(app.appKey)
                        if (!suppressHideAppGuide) {
                            showHideAppGuideDialog = true
                        }
                        val msg = if (result.wasFavorite) {
                            "お気に入りから外して非表示にしました"
                        } else {
                            "${app.label} を非表示にしました"
                        }
                        val snackResult = snackbarHostState.showSnackbar(
                            message = msg,
                            actionLabel = "元に戻す",
                            duration = SnackbarDuration.Short,
                        )
                        if (snackResult == SnackbarResult.ActionPerformed) {
                            appStateRepository.unhideApp(
                                key = app.appKey,
                                restoreFavoriteOrderIndex = result.previousOrderIndex,
                                maxFavorites = maxFavorites,
                            )
                        }
                    }
                },
                onUnhideApp = { key ->
                    scope.launch { appStateRepository.unhideApp(key) }
                },
                onOpenAppInfo = { app ->
                    AppLauncherExecutor.openAppInfo(this, app.appKey.packageName)
                },
                onRequestUninstall = { app ->
                    AppLauncherExecutor.requestUninstallOrFallback(this, app)
                },
                onSelectDrawerFilter = { filter ->
                    drawerFilter = filter
                },
                contextSettings = contextSettings,
                weatherSnapshot = effectiveWeather,
                nextStepInfo = nextStepInfo,
                nowMillis = nowMillis,
                calendarResult = calendarResult,
                isNextStepDetailOpen = isNextStepDetailOpen,
                isRefreshingWeather = isRefreshingWeather,
                onOpenNextStepDetail = {
                    isNextStepDetailOpen = true
                    contextRefreshCounter++
                },
                onCloseNextStepDetail = {
                    isNextStepDetailOpen = false
                },
                onRefreshWeather = {
                    scope.launch {
                        isRefreshingWeather = true
                        try {
                            runCatching {
                                val coords = if (coarseLocationProvider.hasPermission()) {
                                    coarseLocationProvider.getCoarseCoordinates()
                                } else {
                                    null
                                }
                                val fixedCity = contextSettings.resolveFixedCity()
                                val (targetLat, targetLon, targetLabel) = if (
                                    contextSettings.weatherLocationMode == WeatherLocationMode.CURRENT_LOCATION &&
                                    coords != null
                                ) {
                                    Triple(coords.first, coords.second, "現在地")
                                } else {
                                    Triple(fixedCity.latitude, fixedCity.longitude, fixedCity.nameJa)
                                }
                                liveWeatherSnapshot = weatherRepository.getWeather(
                                    latitude = targetLat,
                                    longitude = targetLon,
                                    locationLabel = targetLabel,
                                    forceManual = true,
                                )
                            }.onFailure { error ->
                                android.util.Log.w("MainActivity", "Manual weather refresh failed", error)
                            }
                        } finally {
                            isRefreshingWeather = false
                        }
                    }
                },
                onRequestCalendarPermission = {
                    readCalendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                },
                onSelectSwipeDownAction = { action ->
                    scope.launch { settingsStore.setSwipeDownAction(action) }
                },
                onSelectWeatherLocationMode = { mode ->
                    if (mode == WeatherLocationMode.CURRENT_LOCATION && !coarseLocationProvider.hasPermission()) {
                        coarseLocationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    } else {
                        scope.launch {
                            settingsStore.setWeatherLocationMode(mode)
                            contextRefreshCounter++
                        }
                    }
                },
                onSelectFixedCityId = { cityId ->
                    scope.launch {
                        settingsStore.setFixedCityId(cityId)
                        contextRefreshCounter++
                    }
                },
                zoneId = zoneId,
                isSettingsOpen = isSettingsOpen,
                settingsSubScreen = settingsSubScreen,
                onOpenSettings = {
                    isDrawerOpen = false
                    isSearchOpen = false
                    settingsSubScreen = SettingsSubScreen.ROOT
                    isSettingsOpen = true
                },
                onCloseSettings = {
                    isSettingsOpen = false
                    settingsSubScreen = SettingsSubScreen.ROOT
                },
                onSelectSettingsSubScreen = { sub ->
                    settingsSubScreen = sub
                },
                onSaveCustomCity = { name, lat, lon ->
                    scope.launch {
                        settingsStore.setCustomCity(name, lat, lon)
                        contextRefreshCounter++
                    }
                },
                showDefaultHomeGuide = showDefaultHomeGuide,
                onSkipDefaultHomeGuide = {
                    scope.launch { settingsStore.setHasSkippedDefaultHomeGuide(true) }
                },
                showHideAppGuideDialog = showHideAppGuideDialog,
                onDismissHideAppGuideDialog = { dontShowAgain ->
                    showHideAppGuideDialog = false
                    if (dontShowAgain) {
                        scope.launch { settingsStore.setSuppressHideAppGuide(true) }
                    }
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        actionSheetApp = null
        isFavoritesPickerOpen = false
        isNextStepDetailOpen = false
        isSearchOpen = false
        isDrawerOpen = false
        isSettingsOpen = false
        settingsSubScreen = SettingsSubScreen.ROOT
        isReorderMode = false
        drawerInitialBucket = null
        wakeTriggerCounter++
        refreshTime()
        maybeTriggerAutoContextRefresh()
    }

    override fun onResume() {
        super.onResume()
        isHomeResumed = true
        motionRefreshKey++
        refreshTime()
        maybeTriggerAutoContextRefresh()
        refreshDefaultHomeStatusAsync()
        stabilityHandler.removeCallbacks(markStableRunnable)
        stabilityHandler.postDelayed(markStableRunnable, CrashLoopGuard.STABLE_DURATION_MS)
    }

    override fun onPause() {
        super.onPause()
        isHomeResumed = false
        stabilityHandler.removeCallbacks(markStableRunnable)
        CrashLoopGuard.markPaused(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        currentIsLightForBars?.let(::syncSystemBarsPolarity)
    }

    private fun registerTimeAndPowerReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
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

    private fun maybeTriggerAutoContextRefresh() {
        val nowElapsed = SystemClock.elapsedRealtime()
        val today = currentDateTime.toLocalDate()
        val elapsed = nowElapsed - lastAutoContextRefreshElapsedMs
        if (lastAutoContextRefreshDate != today ||
            lastAutoContextRefreshElapsedMs == 0L ||
            elapsed >= CONTEXT_AUTO_REFRESH_COOLDOWN_MS
        ) {
            lastAutoContextRefreshElapsedMs = nowElapsed
            lastAutoContextRefreshDate = today
            contextRefreshCounter++
        }
    }

    private fun refreshTime() {
        currentDateTime = LocalDateTime.now(currentZoneId)
    }

    private fun refreshDefaultHomeStatusAsync() {
        lifecycleScope.launch {
            val status = withContext(Dispatchers.IO) {
                DefaultHomeChecker.inspect(applicationContext)
            }
            homeRoleStatus = status
            hasResolvedDefaultHome = true
            probeResult = probeResult?.copy(homeRoleStatus = status)
        }
    }

    private fun refreshProbeAsync() {
        lifecycleScope.launch {
            val inspected = withContext(Dispatchers.IO) {
                QueriesCapabilityProbe.inspect(applicationContext)
            }
            homeRoleStatus = inspected.homeRoleStatus
            hasResolvedDefaultHome = true
            probeResult = inspected
        }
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

    private fun launchAppEntry(
        app: AppEntry,
        sourceBounds: Rect?,
    ): Boolean {
        val optionsBundle = buildLaunchOptions(sourceBounds)
        val launched = AppLauncherExecutor.launchApp(
            context = this,
            appKey = app.appKey,
            sourceBounds = sourceBounds,
            activityOptions = optionsBundle,
        )
        if (!launched) {
            Toast.makeText(
                this,
                "${app.label} を起動できませんでした",
                Toast.LENGTH_SHORT,
            ).show()
        }
        return launched
    }

    private fun launchSampleApp(
        sample: LaunchableAppSample,
        sourceBounds: Rect?,
    ) {
        val optionsBundle = buildLaunchOptions(sourceBounds)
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

    private fun buildLaunchOptions(sourceBounds: Rect?): Bundle? {
        return if (sourceBounds != null && sourceBounds.width() > 0 && sourceBounds.height() > 0) {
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
    }

    private fun OrientationLockMode.toActivityInfoOrientation(): Int {
        return when (this) {
            OrientationLockMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_USER
            OrientationLockMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
            OrientationLockMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE
        }
    }

    companion object {
        private const val CONTEXT_AUTO_REFRESH_COOLDOWN_MS = 60_000L
        private val TIME_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("HH:mm", Locale.JAPAN)
        private val DATE_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("M月d日（E）", Locale.JAPANESE)
    }
}

@Composable
internal fun HomeBackHandler(
    isDefaultHome: Boolean,
    hasOverlay: Boolean,
    showDefaultHomeGuide: Boolean,
    showHideAppGuideDialog: Boolean,
    hasActionSheet: Boolean,
    isFavoritesPickerOpen: Boolean,
    isNextStepDetailOpen: Boolean,
    isSearchOpen: Boolean,
    isDrawerOpen: Boolean,
    isSettingsOpen: Boolean,
    settingsSubScreen: SettingsSubScreen,
    isReorderMode: Boolean,
    onDismissHideAppGuideDialog: () -> Unit,
    onDismissActionSheet: () -> Unit,
    onCloseFavoritesPicker: () -> Unit,
    onCloseNextStepDetail: () -> Unit,
    onCloseSearch: () -> Unit,
    onCloseDrawer: () -> Unit,
    onNavigateSettingsRoot: () -> Unit,
    onCloseSettings: () -> Unit,
    onExitReorderMode: () -> Unit,
    onSkipDefaultHomeGuide: () -> Unit,
) {
    BackHandler(enabled = isDefaultHome || hasOverlay || showDefaultHomeGuide) {
        when {
            showHideAppGuideDialog -> onDismissHideAppGuideDialog()
            hasActionSheet -> onDismissActionSheet()
            isFavoritesPickerOpen -> onCloseFavoritesPicker()
            isNextStepDetailOpen -> onCloseNextStepDetail()
            isSearchOpen -> onCloseSearch()
            isDrawerOpen -> onCloseDrawer()
            isSettingsOpen -> {
                if (settingsSubScreen != SettingsSubScreen.ROOT) {
                    onNavigateSettingsRoot()
                } else {
                    onCloseSettings()
                }
            }
            isReorderMode -> onExitReorderMode()
            showDefaultHomeGuide -> onSkipDefaultHomeGuide()
            // Default home root does not exit on system Back.
        }
    }
}
