package jp.featlis.madoiro

import android.Manifest
import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.net.Uri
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import jp.featlis.madoiro.data.timetable.JpHolidayAssetLoader
import jp.featlis.madoiro.data.timetable.TrainPresetSeeder
import jp.featlis.madoiro.data.timetable.TrainScheduleRepository
import jp.featlis.madoiro.data.wallpaper.WallpaperToneRepository
import jp.featlis.madoiro.data.weather.CoarseLocationProvider
import jp.featlis.madoiro.data.weather.OpenMeteoWeatherRepository
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.color.WallpaperBackdropSample
import jp.featlis.madoiro.domain.context.NextStepRuleEngine
import jp.featlis.madoiro.domain.context.TrainDirectionResolver
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppFilter
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.CalendarReadResult
import jp.featlis.madoiro.domain.model.ContextSettings
import jp.featlis.madoiro.domain.model.LaunchableAppSample
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import jp.featlis.madoiro.domain.model.WeatherLocationMode
import jp.featlis.madoiro.domain.model.WeatherSnapshot
import jp.featlis.madoiro.recovery.CrashLoopGuard
import jp.featlis.madoiro.recovery.SafeModeActivity
import jp.featlis.madoiro.ui.home.HomeControlTab
import jp.featlis.madoiro.ui.home.HomeScreen
import jp.featlis.madoiro.ui.home.rememberAmbientStateController
import jp.featlis.madoiro.ui.light.rememberMotionEnvironment
import jp.featlis.madoiro.ui.settings.SettingsSubScreen
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId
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
    private var manualTrainDirection by mutableStateOf<TrainDirection?>(null)
    private var directOnlyTrainFilter by mutableStateOf(false)
    private var coarseCoordinates by mutableStateOf<Pair<Double, Double>?>(null)
    private var calendarResult by mutableStateOf<CalendarReadResult>(CalendarReadResult.PermissionDenied)
    private var liveWeatherSnapshot by mutableStateOf<WeatherSnapshot?>(null)
    private var isRefreshingWeather by mutableStateOf(false)
    private var contextRefreshCounter by mutableIntStateOf(0)

    private lateinit var database: MadoiroDatabase
    private lateinit var settingsStore: UserSettingsStore
    private lateinit var wallpaperToneRepository: WallpaperToneRepository
    private lateinit var appStateRepository: AppStateRepository
    private lateinit var launcherAppsRepository: LauncherAppsRepository
    private lateinit var trainPresetSeeder: TrainPresetSeeder
    private lateinit var trainScheduleRepository: TrainScheduleRepository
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

        database = MadoiroDatabase.getInstance(applicationContext)
        settingsStore = UserSettingsStore.create(applicationContext)
        wallpaperToneRepository = WallpaperToneRepository(applicationContext)
        val madoiroApp = application as? MadoiroApplication
        iconCache = madoiroApp?.appIconCache ?: AppIconCache().also { madoiroApp?.appIconCache = it }
        iconLoader = AppIconLoader(applicationContext)
        appStateRepository = AppStateRepository(database)
        launcherAppsRepository = LauncherAppsRepository(applicationContext) { pkg ->
            iconCache.invalidatePackage(pkg)
        }
        trainPresetSeeder = TrainPresetSeeder(database, settingsStore)
        trainScheduleRepository = TrainScheduleRepository(database, trainPresetSeeder)
        weatherRepository = OpenMeteoWeatherRepository.create(applicationContext)
        coarseLocationProvider = CoarseLocationProvider(applicationContext)
        calendarRepository = CalendarEventRepository(applicationContext)
        haptics = MadoiroHaptics(applicationContext)

        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    launcherAppsRepository.start()
                    wallpaperToneRepository.start { sample ->
                        wallpaperSample = sample
                    }
                    registerTimeAndPowerReceiver()
                    refreshTime()
                    motionRefreshKey++
                }

                override fun onStop(owner: LifecycleOwner) {
                    launcherAppsRepository.stop()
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
            val contextSettings by settingsStore.contextSettings.collectAsState(
                initial = ContextSettings(),
            )
            val trainMetadata by settingsStore.trainMetadata.collectAsState(initial = null)
            val tempDayTypeOverride by settingsStore.tempDayTypeOverride.collectAsState(initial = null)
            val trainSchedules by trainScheduleRepository.schedules.collectAsState(initial = emptyList())
            val cachedWeather by remember {
                weatherRepository.observeCachedWeather()
            }.collectAsState(initial = null)
            val holidayCalendar = remember {
                JpHolidayAssetLoader.loadFromAssets(applicationContext)
            }

            val rawApps by launcherAppsRepository.apps.collectAsState()
            val favoriteEntities by appStateRepository.favorites.collectAsState(initial = emptyList())
            val hiddenEntities by appStateRepository.hiddenApps.collectAsState(initial = emptyList())
            val usageEntities by appStateRepository.usage.collectAsState(initial = emptyList())
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            var previousIsLight by remember { mutableStateOf<Boolean?>(null) }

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
            val hasOverlay = isControlSheetOpen ||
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

            LaunchedEffect(Unit) {
                trainPresetSeeder.seedIfNeeded(applicationContext)
            }

            val zoneId = remember { ZoneId.systemDefault() }
            val todayIsoDate = remember(currentDateTime) {
                currentDateTime.toLocalDate().toString()
            }
            val nowMillis = remember(currentDateTime) {
                currentDateTime.atZone(zoneId).toInstant().toEpochMilli()
            }

            LaunchedEffect(todayIsoDate, tempDayTypeOverride) {
                if (tempDayTypeOverride != null && tempDayTypeOverride!!.isoDate != todayIsoDate) {
                    settingsStore.clearTempDayTypeOverride()
                }
            }

            LaunchedEffect(
                isHomeResumed,
                todayIsoDate,
                contextRefreshCounter,
                contextSettings.weatherLocationMode,
                contextSettings.fixedCityId,
                contextSettings.customLatitude,
                contextSettings.customLongitude,
            ) {
                if (!isHomeResumed) return@LaunchedEffect
                calendarResult = calendarRepository.loadTodayAndTomorrowEvents(zoneId = zoneId)
                val coords = if (coarseLocationProvider.hasPermission()) {
                    coarseLocationProvider.getCoarseCoordinates()
                } else {
                    null
                }
                coarseCoordinates = coords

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
            }

            val effectiveWeather = liveWeatherSnapshot ?: cachedWeather
            val isTempDayTypeOverride = tempDayTypeOverride?.isoDate == todayIsoDate
            val resolvedDayType = remember(
                todayIsoDate,
                currentDateTime,
                tempDayTypeOverride,
                holidayCalendar,
            ) {
                holidayCalendar.resolveDayType(
                    isoDate = todayIsoDate,
                    dayOfWeekIso = currentDateTime.dayOfWeek.value,
                    tempOverrideDate = tempDayTypeOverride?.isoDate,
                    tempOverrideDayType = tempDayTypeOverride?.dayType,
                )
            }
            val directionDecision = remember(
                minuteOfDay,
                manualTrainDirection,
                coarseCoordinates,
            ) {
                TrainDirectionResolver.resolve(
                    minuteOfDay = minuteOfDay,
                    manualDirection = manualTrainDirection,
                    currentLat = coarseCoordinates?.first,
                    currentLon = coarseCoordinates?.second,
                )
            }
            val calendarEventsPair = remember(calendarResult) {
                when (val res = calendarResult) {
                    CalendarReadResult.PermissionDenied -> emptyList<jp.featlis.madoiro.domain.model.CalendarEventItem>() to emptyList()
                    is CalendarReadResult.Events -> res.todayEvents to res.tomorrowEvents
                }
            }
            val nextStepInfo = remember(
                nowMillis,
                minuteOfDay,
                resolvedDayType,
                directionDecision,
                calendarEventsPair,
                trainSchedules,
                contextSettings.trainAutoPriority,
                contextSettings.oitaTransferDisplayMode,
                zoneId,
            ) {
                NextStepRuleEngine.evaluate(
                    nowMillis = nowMillis,
                    nowMinuteOfDay = minuteOfDay,
                    dayType = resolvedDayType,
                    directionDecision = directionDecision,
                    todayEvents = calendarEventsPair.first,
                    tomorrowEvents = calendarEventsPair.second,
                    allSchedules = trainSchedules,
                    trainAutoPriority = contextSettings.trainAutoPriority,
                    oitaTransferDisplayMode = contextSettings.oitaTransferDisplayMode,
                    zoneId = zoneId,
                )
            }

            // 5-level Back navigation priority:
            // 1. Action/Picker/Detail/Control sheet -> 2. Search -> 3. Drawer -> 4. Settings -> 5. Home root.
            BackHandler(enabled = true) {
                when {
                    actionSheetApp != null -> actionSheetApp = null
                    isFavoritesPickerOpen -> isFavoritesPickerOpen = false
                    isNextStepDetailOpen -> isNextStepDetailOpen = false
                    isControlSheetOpen -> isControlSheetOpen = false
                    isSearchOpen -> isSearchOpen = false
                    isDrawerOpen -> isDrawerOpen = false
                    isSettingsOpen -> {
                        if (settingsSubScreen != SettingsSubScreen.ROOT) {
                            settingsSubScreen = SettingsSubScreen.ROOT
                        } else {
                            isSettingsOpen = false
                        }
                    }
                    isReorderMode -> isReorderMode = false
                    // Launcher root home does not exit on system Back.
                }
            }

            val formattedTime = remember(currentDateTime) {
                currentDateTime.format(TIME_FORMATTER)
            }
            val formattedDate = remember(currentDateTime) {
                currentDateTime.format(DATE_FORMATTER)
            }
            val currentProbe = probeResult ?: QueriesCapabilityProbe.inspect(this)
            val cacheMetrics = remember(
                isControlSheetOpen,
                controlSheetTab,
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
                onSelectMonochromeIcons = { enabled ->
                    scope.launch { settingsStore.setMonochromeIcons(enabled) }
                },
                onSelectDrawerViewMode = { mode ->
                    scope.launch { settingsStore.setDrawerViewMode(mode) }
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
                favoriteApps = favoriteApps,
                allApps = allApps,
                hiddenApps = hiddenApps,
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
                    scope.launch { appStateRepository.setFavorites(selectedKeys) }
                },
                onLaunchApp = { app, bounds ->
                    val launched = launchAppEntry(app, bounds)
                    if (launched) {
                        scope.launch { appStateRepository.recordLaunch(app.appKey) }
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
                            when (appStateRepository.addFavorite(app.appKey)) {
                                AddFavoriteResult.LIMIT_REACHED -> {
                                    snackbarHostState.showSnackbar("お気に入りは最大8件まで登録できます")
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
                    scope.launch { appStateRepository.reorderFavorites(orderedKeys) }
                },
                onHideApp = { app ->
                    scope.launch {
                        val result = appStateRepository.hideApp(app.appKey)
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
                nowMinuteOfDay = minuteOfDay,
                calendarResult = calendarResult,
                directionDecision = directionDecision,
                dayType = resolvedDayType,
                isTempDayTypeOverride = isTempDayTypeOverride,
                directOnlyTrainFilter = directOnlyTrainFilter,
                trainSchedules = trainSchedules,
                trainMetadata = trainMetadata,
                isNextStepDetailOpen = isNextStepDetailOpen,
                isRefreshingWeather = isRefreshingWeather,
                onOpenNextStepDetail = {
                    isNextStepDetailOpen = true
                    contextRefreshCounter++
                },
                onCloseNextStepDetail = {
                    isNextStepDetailOpen = false
                },
                onSelectTrainDirection = { dir ->
                    manualTrainDirection = dir
                },
                onToggleTempDayType = {
                    scope.launch {
                        if (isTempDayTypeOverride) {
                            settingsStore.clearTempDayTypeOverride()
                        } else {
                            val toggled = if (resolvedDayType == TrainDayType.WEEKDAY) {
                                TrainDayType.HOLIDAY
                            } else {
                                TrainDayType.WEEKDAY
                            }
                            settingsStore.setTempDayTypeOverride(todayIsoDate, toggled)
                        }
                    }
                },
                onToggleDirectOnlyTrain = { directOnly ->
                    directOnlyTrainFilter = directOnly
                },
                onRefreshWeather = {
                    scope.launch {
                        isRefreshingWeather = true
                        try {
                            val coords = if (coarseLocationProvider.hasPermission()) {
                                coarseLocationProvider.getCoarseCoordinates()
                            } else {
                                null
                            }
                            coarseCoordinates = coords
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
                        } finally {
                            isRefreshingWeather = false
                        }
                    }
                },
                onRequestCalendarPermission = {
                    readCalendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                },
                onOpenOpenMeteoAttribution = {
                    runCatching {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://open-meteo.com/")))
                    }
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
                onSelectTrainAutoPriority = { enabled ->
                    scope.launch { settingsStore.setTrainAutoPriority(enabled) }
                },
                zoneId = zoneId,
                isSettingsOpen = isSettingsOpen,
                settingsSubScreen = settingsSubScreen,
                onOpenSettings = {
                    isDrawerOpen = false
                    isSearchOpen = false
                    isControlSheetOpen = false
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
                onSelectOitaTransferDisplayMode = { mode ->
                    scope.launch { settingsStore.setOitaTransferDisplayMode(mode) }
                },
                onAddUserTrain = { direction, dayType, depMin, arrMin, dest, trainType, requiresTransfer ->
                    scope.launch {
                        trainScheduleRepository.addUserTrain(
                            direction = direction,
                            dayType = dayType,
                            departureMinutes = depMin,
                            arrivalMinutes = arrMin,
                            destination = dest,
                            trainType = trainType,
                            requiresTransferAtOita = requiresTransfer,
                        )
                    }
                },
                onUpdateTrain = { schedule ->
                    scope.launch { trainScheduleRepository.updateTrain(schedule) }
                },
                onDeleteTrain = { schedule ->
                    scope.launch { trainScheduleRepository.deleteTrain(schedule) }
                },
                onResetTrainPreset = { direction, dayType ->
                    scope.launch {
                        trainScheduleRepository.resetPreset(applicationContext, direction, dayType)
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
        isControlSheetOpen = false
        isSearchOpen = false
        isDrawerOpen = false
        isSettingsOpen = false
        settingsSubScreen = SettingsSubScreen.ROOT
        isReorderMode = false
        drawerInitialBucket = null
        wakeTriggerCounter++
        contextRefreshCounter++
        refreshTime()
        refreshProbe()
        launcherAppsRepository.refresh()
    }

    override fun onResume() {
        super.onResume()
        isHomeResumed = true
        motionRefreshKey++
        contextRefreshCounter++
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

    companion object {
        private val TIME_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("HH:mm", Locale.JAPAN)
        private val DATE_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("M月d日（E）", Locale.JAPANESE)
    }
}
