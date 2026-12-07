package jp.featlis.madoiro.ui.accessibility

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppFilter
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.CalendarEventItem
import jp.featlis.madoiro.domain.model.CalendarReadResult
import jp.featlis.madoiro.domain.model.ContextSettings
import jp.featlis.madoiro.domain.model.DrawerViewMode
import jp.featlis.madoiro.domain.model.HomeFavoritesViewMode
import jp.featlis.madoiro.domain.model.HomeRoleStatus
import jp.featlis.madoiro.domain.model.HourlyWeatherItem
import jp.featlis.madoiro.domain.model.NextStepInfo
import jp.featlis.madoiro.domain.model.NextStepKind
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.model.WeatherSnapshot
import jp.featlis.madoiro.domain.search.IndexBucketResolver
import jp.featlis.madoiro.ui.detail.NextStepDetailSheet
import jp.featlis.madoiro.ui.drawer.AlphabetIndexBar
import jp.featlis.madoiro.ui.drawer.DrawerOverlay
import jp.featlis.madoiro.ui.home.AmbientStateController
import jp.featlis.madoiro.ui.home.HomeScreen
import jp.featlis.madoiro.ui.light.MotionEnvironment
import jp.featlis.madoiro.ui.search.SearchOverlay
import jp.featlis.madoiro.ui.settings.SettingsScreen
import jp.featlis.madoiro.ui.settings.SettingsSubScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AccessibilityAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val zone: ZoneId = ZoneId.of("Asia/Tokyo")
    private val baseDate: LocalDate = LocalDate.of(2026, 12, 7)

    private fun epoch(date: LocalDate, hour: Int, minute: Int): Long {
        return date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()
    }

    private fun sampleProbe(): QueriesProbeResult = QueriesProbeResult(
        apiLevel = 34,
        selfPackageName = "jp.featlis.madoiro.debug",
        totalLauncherActivities = 24,
        externalLauncherActivities = 23,
        selfExcludedFromExternal = true,
        launchIntentResolvedCount = 23,
        deleteIntentResolvable = true,
        homeRoleStatus = HomeRoleStatus(false, null, null),
        sampleApps = emptyList(),
    )

    private fun appEntry(
        pkg: String,
        label: String,
        isFavorite: Boolean = false,
        favoriteOrder: Int? = null,
        isHidden: Boolean = false,
    ): AppEntry = AppEntry(
        appKey = AppKey(pkg, "$pkg.Main", 0L),
        label = label,
        indexBucket = IndexBucketResolver.resolveBucket(label),
        isFavorite = isFavorite,
        favoriteOrder = favoriteOrder,
        isHidden = isHidden,
    )

    private fun sampleFavorites(): List<AppEntry> = listOf(
        appEntry("jp.naver.line.android", "LINE", isFavorite = true, favoriteOrder = 0),
        appEntry("com.google.android.youtube", "YouTube", isFavorite = true, favoriteOrder = 1),
    )

    private fun sampleApps(): List<AppEntry> = sampleFavorites() + listOf(
        appEntry("com.example.akai", "あかいアプリ"),
        appEntry("com.example.kakiku", "かきくアプリ"),
        appEntry("com.example.hidden", "HiddenApp", isHidden = true),
    )

    private fun sampleWeather(nowMs: Long): WeatherSnapshot = WeatherSnapshot(
        locationLabel = "大分県別府市",
        temperatureC = 14.0,
        weatherCode = 1,
        tempMaxC = 17.0,
        tempMinC = 7.0,
        hourly = listOf(
            HourlyWeatherItem("08:00", 14.0, 10, 1),
            HourlyWeatherItem("09:00", 15.0, 20, 2),
        ),
        fetchedAtMs = nowMs,
    )

    private fun sampleNextStep(): NextStepInfo = NextStepInfo(
        kind = NextStepKind.CALENDAR_UPCOMING,
        headline = "08:50 1限講義 · あと90分",
        compactHeadline = "08:50 1限講義",
        sunDotFraction = 0.6f,
        minutesUntil = 90,
    )

    private fun renderHomeAtScale(scale: Float) {
        val nowMs = epoch(baseDate, 7, 20)
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 440, settings = settings)
        val favorites = sampleFavorites()
        val apps = sampleApps()

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = scale),
            ) {
                HomeScreen(
                    palette = palette,
                    formattedTime = "07:20",
                    formattedDate = "12月7日（月）",
                    appearanceSettings = settings,
                    probeResult = sampleProbe(),
                    isDebug = false,
                    motionEnvironment = MotionEnvironment(isAnimatorDisabled = true),
                    ambientController = AmbientStateController(),
                    onSelectSceneMode = {},
                    onSelectLightIntensity = {},
                    onSelectLightMotion = {},
                    onSelectBackgroundStyle = {},
                    onSelectAccentPreference = {},
                    onRequestDefaultHome = {},
                    onOpenHomeSettings = {},
                    onRefreshProbe = {},
                    onLaunchSampleApp = { _, _ -> },
                    onOpenSafeMode = {},
                    onTriggerTestCrash = {},
                    favoriteApps = favorites,
                    allApps = apps,
                    weatherSnapshot = sampleWeather(nowMs),
                    nextStepInfo = sampleNextStep(),
                    zoneId = zone,
                )
            }
        }

        composeRule.onNodeWithText("07:20").assertIsDisplayed()
        composeRule.onNodeWithText("12月7日（月）").assertIsDisplayed()
        composeRule.onNodeWithText("08:50 1限講義 · あと90分")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("LINE")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("アプリをさがす")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithContentDescription("見た目と診断を開く")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `home screen portrait renders cleanly and keeps 48dp targets at 1_3x font scale`() {
        renderHomeAtScale(1.3f)
    }

    @Test
    fun `home screen portrait renders cleanly and keeps 48dp targets at 1_5x font scale`() {
        renderHomeAtScale(1.5f)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-land")
    fun `home screen landscape renders cleanly and keeps 48dp targets at 1_3x font scale`() {
        renderHomeAtScale(1.3f)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-land")
    fun `home screen landscape renders cleanly and keeps 48dp targets at 1_5x font scale`() {
        renderHomeAtScale(1.5f)
    }

    private fun renderNextStepDetailAtScale(scale: Float) {
        val nowMs = epoch(baseDate, 7, 20)
        val palette = ScenePaletteResolver.resolve(440, AppearanceSettings(sceneMode = SceneMode.MORNING))
        val calendar = CalendarReadResult.Events(
            todayEvents = listOf(
                CalendarEventItem(1L, "1限講義", epoch(baseDate, 8, 50), epoch(baseDate, 10, 20), isAllDay = false),
            ),
            tomorrowEvents = listOf(
                CalendarEventItem(2L, "ゼミ発表", epoch(baseDate.plusDays(1), 9, 0), epoch(baseDate.plusDays(1), 10, 30), isAllDay = false),
            ),
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = scale),
            ) {
                NextStepDetailSheet(
                    palette = palette,
                    nowMillis = nowMs,
                    calendarResult = calendar,
                    weatherSnapshot = sampleWeather(nowMs),
                    isRefreshingWeather = false,
                    onDismiss = {},
                    onRefreshWeather = {},
                    onRequestCalendarPermission = {},
                    zoneId = zone,
                )
            }
        }

        assertEquals(0, composeRule.onAllNodesWithText("閉じる").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("detail_sheet_drag_handle")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("今日の残りの予定").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("天気の詳細").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weather data by Open-Meteo.com (CC BY 4.0)")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHasNoClickAction()
        composeRule.onNodeWithText("明日の最初の予定").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `next step detail sheet portrait passes at 1_3x font scale`() {
        renderNextStepDetailAtScale(1.3f)
    }

    @Test
    fun `next step detail sheet portrait passes at 1_5x font scale`() {
        renderNextStepDetailAtScale(1.5f)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-land")
    fun `next step detail sheet landscape passes at 1_3x font scale`() {
        renderNextStepDetailAtScale(1.3f)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-land")
    fun `next step detail sheet landscape passes at 1_5x font scale`() {
        renderNextStepDetailAtScale(1.5f)
    }

    private fun renderDrawerOverlayAtScale(scale: Float) {
        val palette = ScenePaletteResolver.resolve(480, AppearanceSettings(sceneMode = SceneMode.MORNING))
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = scale),
            ) {
                DrawerOverlay(
                    apps = sampleApps(),
                    palette = palette,
                    viewMode = DrawerViewMode.LIST,
                    filter = AppFilter.ALL,
                    monochromeIcons = false,
                    iconCache = null,
                    iconLoader = null,
                    haptics = null,
                    animationsEnabled = false,
                    isTouchExplorationEnabled = false,
                    initialBucket = null,
                    onClose = {},
                    onOpenSearch = {},
                    onOpenSettings = {},
                    onChangeViewMode = {},
                    onChangeFilter = {},
                    onLaunchApp = { _, _ -> },
                    onLongPressApp = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("ドロワーを閉じる")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("LINE")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `drawer overlay close button and rows meet 48dp at 1_3x`() {
        renderDrawerOverlayAtScale(1.3f)
    }

    @Test
    fun `drawer overlay close button and rows meet 48dp at 1_5x`() {
        renderDrawerOverlayAtScale(1.5f)
    }

    private fun renderSearchOverlayAtScale(scale: Float) {
        val palette = ScenePaletteResolver.resolve(480, AppearanceSettings(sceneMode = SceneMode.MORNING))
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = scale),
            ) {
                SearchOverlay(
                    apps = sampleApps(),
                    palette = palette,
                    monochromeIcons = false,
                    iconCache = null,
                    iconLoader = null,
                    animationsEnabled = false,
                    allowInfiniteAnimations = false,
                    onClose = {},
                    onLaunchApp = { _, _ -> },
                    onLongPressApp = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("検索を閉じる")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("アプリをさがす").assertIsDisplayed()
    }

    @Test
    fun `search overlay close button meets 48dp at 1_3x`() {
        renderSearchOverlayAtScale(1.3f)
    }

    @Test
    fun `search overlay close button meets 48dp at 1_5x`() {
        renderSearchOverlayAtScale(1.5f)
    }

    private fun renderSettingsScreen(
        subScreen: SettingsSubScreen,
        scale: Float,
    ) {
        val appearanceSettings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(480, appearanceSettings)
        val favorites = sampleFavorites()
        val hidden = listOf(appEntry("com.example.hidden", "HiddenApp", isHidden = true))

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = scale),
            ) {
                SettingsScreen(
                    palette = palette,
                    formattedTime = "08:00",
                    subScreen = subScreen,
                    appearanceSettings = appearanceSettings,
                    contextSettings = ContextSettings(),
                    favoriteApps = favorites,
                    hiddenApps = hidden,
                    probeResult = sampleProbe(),
                    iconCache = null,
                    iconLoader = null,
                    iconCacheMetrics = null,
                    isDebug = false,
                    animationsEnabled = false,
                    onClose = {},
                    onSelectSubScreen = {},
                    onSelectSceneMode = {},
                    onSelectLightIntensity = {},
                    onSelectLightMotion = {},
                    onSelectBackgroundStyle = {},
                    onSelectAccentPreference = {},
                    onSelectMonochromeIcons = {},
                    onEnterAmbientPreview = {},
                    onSelectWeatherLocationMode = {},
                    onSelectFixedCityId = {},
                    onSaveCustomCity = { _, _, _ -> },
                    onSelectSwipeDownAction = {},
                    onSelectDrawerViewMode = {},
                    onOpenFavoritesPicker = {},
                    onReorderFavorites = {},
                    onToggleFavorite = {},
                    onUnhideApp = {},
                    onRequestDefaultHome = {},
                    onOpenHomeSettings = {},
                    onRefreshProbe = {},
                    onLaunchSampleApp = { _, _ -> },
                    onOpenSafeMode = {},
                    onTriggerTestCrash = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("戻る")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `settings root scrolls all sections cleanly at 1_5x font scale`() {
        renderSettingsScreen(SettingsSubScreen.ROOT, 1.5f)
        listOf(
            "見た目",
            "天気",
            "ジェスチャー・ドロワー",
            "アプリ管理",
            "ホーム設定・診断・ライセンス",
        ).forEach { section ->
            composeRule.onNodeWithText(section).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `settings favorites manager action buttons meet 48dp at 1_5x`() {
        renderSettingsScreen(SettingsSubScreen.FAVORITES_MANAGER, 1.5f)
        listOf("LINEを上へ", "LINEを下へ", "LINEを解除").forEach { desc ->
            composeRule.onNodeWithContentDescription(desc)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun `settings hidden apps unhide button meets 48dp at 1_5x`() {
        renderSettingsScreen(SettingsSubScreen.HIDDEN_APPS, 1.5f)
        composeRule.onNodeWithContentDescription("HiddenAppを再表示")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `talkback and reduced motion environment disables auto ambient`() {
        val env = MotionEnvironment(isTouchExplorationEnabled = true)
        assertFalse(env.allowAutoAmbient)
    }

    @Test
    fun `alphabet index bar renders 48dp accessible chips in talkback mode and invokes callback`() {
        val palette = ScenePaletteResolver.resolve(480, AppearanceSettings(sceneMode = SceneMode.MORNING))
        val buckets = listOf("あ", "か", "A")
        var selectedBucket: String? = null

        composeRule.setContent {
            AlphabetIndexBar(
                activeBuckets = buckets,
                palette = palette,
                haptics = null,
                isTouchExplorationEnabled = true,
                onSelectBucket = { selectedBucket = it },
            )
        }

        buckets.forEach { bucket ->
            composeRule.onNodeWithContentDescription("$bucket 行へ移動")
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }

        composeRule.onNodeWithContentDescription("か 行へ移動").performClick()
        assertEquals("か", selectedBucket)
    }

    @Test
    fun `home screen icon button satisfies 48dp touch target in talkback mode`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(480, settings)

        composeRule.setContent {
            HomeScreen(
                palette = palette,
                formattedTime = "08:00",
                formattedDate = "12月7日（月）",
                appearanceSettings = settings,
                probeResult = sampleProbe(),
                isDebug = false,
                motionEnvironment = MotionEnvironment(
                    isAnimatorDisabled = true,
                    isTouchExplorationEnabled = true,
                ),
                ambientController = AmbientStateController(),
                onSelectSceneMode = {},
                onSelectLightIntensity = {},
                onSelectLightMotion = {},
                onSelectBackgroundStyle = {},
                onSelectAccentPreference = {},
                onRequestDefaultHome = {},
                onOpenHomeSettings = {},
                onRefreshProbe = {},
                onLaunchSampleApp = { _, _ -> },
                onOpenSafeMode = {},
                onTriggerTestCrash = {},
                favoriteApps = sampleFavorites(),
                allApps = sampleApps(),
            )
        }

        composeRule.onNodeWithContentDescription("見た目と診断を開く")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `recent apps row and ICON_ONLY favorite tiles satisfy 48dp touch targets and contentDescriptions`() {
        val settings = AppearanceSettings(
            sceneMode = SceneMode.MORNING,
            homeFavoritesViewMode = HomeFavoritesViewMode.ICON_ONLY,
        )
        val palette = ScenePaletteResolver.resolve(480, settings)
        val favorites = sampleFavorites()
        val recent = appEntry("com.example.recent", "RecentBrowser").copy(lastLaunchedAtMs = 5000L)

        composeRule.setContent {
            HomeScreen(
                palette = palette,
                formattedTime = "08:00",
                formattedDate = "12月7日（月）",
                appearanceSettings = settings,
                probeResult = sampleProbe(),
                isDebug = false,
                motionEnvironment = MotionEnvironment(
                    isAnimatorDisabled = true,
                    isTouchExplorationEnabled = true,
                ),
                ambientController = AmbientStateController(),
                onSelectSceneMode = {},
                onSelectLightIntensity = {},
                onSelectLightMotion = {},
                onSelectBackgroundStyle = {},
                onSelectAccentPreference = {},
                onRequestDefaultHome = {},
                onOpenHomeSettings = {},
                onRefreshProbe = {},
                onLaunchSampleApp = { _, _ -> },
                onOpenSafeMode = {},
                onTriggerTestCrash = {},
                favoriteApps = favorites,
                recentApps = listOf(recent),
                allApps = favorites + recent,
            )
        }

        favorites.forEach { fav ->
            composeRule.onNodeWithContentDescription(fav.label)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }
        composeRule.onNodeWithContentDescription(recent.label)
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    @Suppress("DEPRECATION")
    @Test
    fun `home content behind active overlay sets InvisibleToUser semantics`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(480, settings)
        var drawerOpen by mutableStateOf(false)

        composeRule.setContent {
            HomeScreen(
                palette = palette,
                formattedTime = "08:00",
                formattedDate = "12月7日（月）",
                appearanceSettings = settings,
                probeResult = sampleProbe(),
                isDebug = false,
                motionEnvironment = MotionEnvironment(isAnimatorDisabled = true),
                ambientController = AmbientStateController(),
                onSelectSceneMode = {},
                onSelectLightIntensity = {},
                onSelectLightMotion = {},
                onSelectBackgroundStyle = {},
                onSelectAccentPreference = {},
                onRequestDefaultHome = {},
                onOpenHomeSettings = {},
                onRefreshProbe = {},
                onLaunchSampleApp = { _, _ -> },
                onOpenSafeMode = {},
                onTriggerTestCrash = {},
                favoriteApps = sampleFavorites(),
                allApps = sampleApps(),
                isDrawerOpen = drawerOpen,
            )
        }

        val closedNode = composeRule.onNodeWithTag("home_content_layer", useUnmergedTree = true).fetchSemanticsNode()
        assertFalse(SemanticsProperties.InvisibleToUser in closedNode.config)

        composeRule.runOnUiThread { drawerOpen = true }
        composeRule.waitForIdle()

        val openNode = composeRule.onNodeWithTag("home_content_layer", useUnmergedTree = true).fetchSemanticsNode()
        org.junit.Assert.assertTrue(SemanticsProperties.InvisibleToUser in openNode.config)
    }
}
