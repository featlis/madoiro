package jp.featlis.madoiro.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.ContextSettings
import jp.featlis.madoiro.domain.model.HomeFavoritesViewMode
import jp.featlis.madoiro.domain.model.HomeRoleStatus
import jp.featlis.madoiro.domain.model.LaunchableAppSample
import jp.featlis.madoiro.domain.model.LightColorMode
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.model.SwipeDownAction
import jp.featlis.madoiro.domain.search.IndexBucketResolver
import jp.featlis.madoiro.ui.light.MotionEnvironment
import jp.featlis.madoiro.ui.settings.SettingsSubScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleProbe(): QueriesProbeResult = QueriesProbeResult(
        apiLevel = 34,
        selfPackageName = "jp.featlis.madoiro.debug",
        totalLauncherActivities = 42,
        externalLauncherActivities = 41,
        selfExcludedFromExternal = true,
        launchIntentResolvedCount = 41,
        deleteIntentResolvable = true,
        homeRoleStatus = HomeRoleStatus(
            isDefaultHome = false,
            currentDefaultPackage = "com.google.android.apps.nexuslauncher",
            currentDefaultActivity = "LauncherActivity",
        ),
        sampleApps = listOf(
            LaunchableAppSample(
                appKey = AppKey("com.example.mail", "com.example.mail.Main", 0L),
                label = "Mail",
            ),
        ),
    )

    @Test
    fun `all five scenes render clock date favorites guide and search bar in portrait`() {
        var activeMode by mutableStateOf(SceneMode.DAWN)
        val settings = AppearanceSettings(sceneMode = activeMode)

        composeRule.setContent {
            val currentSettings = settings.copy(sceneMode = activeMode)
            val palette = ScenePaletteResolver.resolve(
                minuteOfDay = 780,
                settings = currentSettings,
            )
            HomeScreen(
                palette = palette,
                formattedTime = "07:45",
                formattedDate = "12月6日（日）",
                appearanceSettings = currentSettings,
                probeResult = sampleProbe(),
                isDebug = true,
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
            )
        }

        val modes = listOf(
            SceneMode.DAWN,
            SceneMode.MORNING,
            SceneMode.DAY,
            SceneMode.EVENING,
            SceneMode.NIGHT,
        )
        modes.forEach { mode ->
            composeRule.runOnIdle { activeMode = mode }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("07:45").assertIsDisplayed()
            composeRule.onNodeWithText("12月6日（日）").assertIsDisplayed()
            composeRule.onNodeWithText("よく使うアプリをここに置けます").assertIsDisplayed()
            composeRule.onNodeWithText("アプリを選ぶ").assertIsDisplayed()
            composeRule.onNodeWithText("アプリをさがす").assertIsDisplayed()
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-land")
    fun `landscape 2 pane renders clock left pane and favorites search right pane`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)

        composeRule.setContent {
            val controller = androidx.compose.runtime.remember { AmbientStateController() }
            HomeScreen(
                palette = palette,
                formattedTime = "08:00",
                formattedDate = "12月6日（日）",
                appearanceSettings = settings,
                probeResult = sampleProbe(),
                isDebug = true,
                motionEnvironment = MotionEnvironment(isAnimatorDisabled = true),
                ambientController = controller,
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
            )
        }

        composeRule.onNodeWithText("08:00").assertIsDisplayed()
        composeRule.onNodeWithText("12月6日（日）").assertIsDisplayed()
        composeRule.onNodeWithText("今日の予定・天気を確認").assertIsDisplayed()
        composeRule.onNodeWithText("よく使うアプリをここに置けます").assertIsDisplayed()
        composeRule.onNodeWithText("アプリを選ぶ").assertIsDisplayed()
        composeRule.onNodeWithText("アプリをさがす").assertIsDisplayed()
    }

    @Test
    fun `ambient mode first tap wakes without triggering favorite CTA click`() {
        var fakeNowMs = 1_000L
        val ambientController = AmbientStateController(
            idleTimeoutMs = 20_000L,
            wakeDebounceMs = 150L,
            clockMs = { fakeNowMs },
        )
        ambientController.enterAmbientNow()
        assertTrue(ambientController.isAmbient)

        var favoriteClicks = 0
        val settings = AppearanceSettings(sceneMode = SceneMode.NIGHT)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 1320, settings = settings)

        composeRule.setContent {
            HomeScreen(
                palette = palette,
                formattedTime = "22:00",
                formattedDate = "12月6日（日）",
                appearanceSettings = settings,
                probeResult = sampleProbe(),
                isDebug = false,
                motionEnvironment = MotionEnvironment(isAnimatorDisabled = true),
                ambientController = ambientController,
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
                onPrimaryFavoritesClick = { favoriteClicks++ },
            )
        }

        // First tap lands directly on the CTA while ambient is active: must wake only!
        composeRule.onNodeWithText("アプリを選ぶ").performClick()
        composeRule.waitForIdle()

        assertFalse(ambientController.isAmbient)
        assertEquals(0, favoriteClicks)
        assertTrue(ambientController.isInteractionBlocked(fakeNowMs + 50L))

        // After 150ms debounce passes, second tap invokes the CTA normally.
        fakeNowMs += 200L
        assertFalse(ambientController.isInteractionBlocked(fakeNowMs))
        composeRule.onNodeWithText("アプリを選ぶ").performClick()
        composeRule.waitForIdle()

        assertEquals(1, favoriteClicks)
    }

    @Test
    fun `power save and reduced motion static mode renders cleanly`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.DAY)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 780, settings = settings)
        val restrictedEnv = MotionEnvironment(
            isPowerSaveMode = true,
            isAnimatorDisabled = true,
            isHomeResumed = true,
            isScreenInteractive = true,
            isTouchExplorationEnabled = true,
        )
        assertFalse(restrictedEnv.allowInfiniteAnimations)
        assertFalse(restrictedEnv.allowAutoAmbient)

        composeRule.setContent {
            HomeScreen(
                palette = palette,
                formattedTime = "13:00",
                formattedDate = "12月6日（日）",
                appearanceSettings = settings,
                probeResult = sampleProbe(),
                isDebug = false,
                motionEnvironment = restrictedEnv,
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
            )
        }

        composeRule.onNodeWithText("13:00").assertIsDisplayed()
        composeRule.onNodeWithText("アプリをさがす").assertIsDisplayed()
    }

    @Test
    fun `tune button opens settings directly and long press on blank home opens nothing`() {
        var isSettingsOpen by mutableStateOf(false)
        var settingsSubScreen by mutableStateOf(SettingsSubScreen.ROOT)
        var settingsOpenCalls = 0
        var settings by mutableStateOf(AppearanceSettings())

        composeRule.setContent {
            val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
            val controller = androidx.compose.runtime.remember { AmbientStateController() }
            HomeScreen(
                palette = palette,
                formattedTime = "08:00",
                formattedDate = "12月6日（日）",
                appearanceSettings = settings,
                probeResult = sampleProbe(),
                isDebug = true,
                motionEnvironment = MotionEnvironment(isAnimatorDisabled = true),
                ambientController = controller,
                isSettingsOpen = isSettingsOpen,
                settingsSubScreen = settingsSubScreen,
                onOpenSettings = {
                    settingsOpenCalls++
                    isSettingsOpen = true
                },
                onCloseSettings = { isSettingsOpen = false },
                onSelectSettingsSubScreen = { settingsSubScreen = it },
                onSelectSceneMode = { settings = settings.copy(sceneMode = it) },
                onSelectLightIntensity = { settings = settings.copy(lightIntensity = it) },
                onSelectLightMotion = { settings = settings.copy(lightMotion = it) },
                onSelectBackgroundStyle = { settings = settings.copy(backgroundStyle = it) },
                onSelectAccentPreference = { settings = settings.copy(accentPreference = it) },
                onRequestDefaultHome = {},
                onOpenHomeSettings = {},
                onRefreshProbe = {},
                onLaunchSampleApp = { _, _ -> },
                onOpenSafeMode = {},
                onTriggerTestCrash = {},
            )
        }

        // Long press on blank home space must NOT open old control sheet or settings
        composeRule.onRoot().performTouchInput {
            longClick(Offset(width * 0.5f, height * 0.35f))
        }
        composeRule.waitForIdle()
        assertEquals(0, settingsOpenCalls)
        assertEquals(0, composeRule.onAllNodesWithText("見た目（Step 1）").fetchSemanticsNodes().size)

        // Clicking Tune button opens SettingsScreen directly
        composeRule.onNodeWithContentDescription("見た目と診断を開く").performClick()
        composeRule.waitForIdle()
        assertEquals(1, settingsOpenCalls)
        composeRule.onNodeWithText("設定").assertIsDisplayed()
        composeRule.onNodeWithText("見た目").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-land")
    fun `landscape clips favorites without scrolling keeps search visible and matches horizon ribbon width to left pane`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        val tenFavorites = (1..10).map { i ->
            AppEntry(
                appKey = AppKey("com.example.fav$i", "com.example.fav$i.Main", 0L),
                label = "FavApp$i",
                indexBucket = IndexBucketResolver.resolveBucket("FavApp$i"),
                isFavorite = true,
                favoriteOrder = i - 1,
            )
        }

        composeRule.setContent {
            HomeScreen(
                palette = palette,
                formattedTime = "08:00",
                formattedDate = "12月6日（日）",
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
                favoriteApps = tenFavorites,
                allApps = tenFavorites,
                maxFavorites = 12,
            )
        }

        composeRule.onNodeWithText("FavApp1").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("FavApp10").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("アプリをさがす").assertIsDisplayed()

        val leftPaneBounds = composeRule.onNodeWithTag("landscape_left_pane").fetchSemanticsNode().boundsInRoot
        val ribbonBounds = composeRule.onNodeWithTag("horizon_light_ribbon").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Horizon ribbon width (${ribbonBounds.width}) should match left pane width (${leftPaneBounds.width})",
            kotlin.math.abs(leftPaneBounds.width - ribbonBounds.width) <= 2f,
        )
    }

    @Test
    fun `settings appearance screen shows wallpaper sliders only in wallpaper photo mode and resets defaults`() {
        var settings by mutableStateOf(
            AppearanceSettings(
                backgroundStyle = BackgroundStyle.BEPPU_BAY,
                wallpaperBrightness = -0.30f,
                wallpaperOverlayOpacity = 0.85f,
            ),
        )

        composeRule.setContent {
            val palette = ScenePaletteResolver.resolve(minuteOfDay = 780, settings = settings)
            HomeScreen(
                palette = palette,
                formattedTime = "13:00",
                formattedDate = "12月6日（日）",
                appearanceSettings = settings,
                probeResult = sampleProbe(),
                isDebug = false,
                motionEnvironment = MotionEnvironment(isAnimatorDisabled = true),
                ambientController = AmbientStateController(),
                isSettingsOpen = true,
                settingsSubScreen = SettingsSubScreen.ROOT,
                onSelectSceneMode = {},
                onSelectLightIntensity = {},
                onSelectLightMotion = {},
                onSelectBackgroundStyle = { style -> settings = settings.copy(backgroundStyle = style) },
                onSelectAccentPreference = {},
                onSelectLightColorMode = { mode -> settings = settings.copy(lightColorMode = mode) },
                onSelectAmbientClockEmphasis = { emphasis ->
                    settings = settings.copy(ambientClockEmphasis = emphasis)
                },
                onSelectWallpaperBrightness = { b -> settings = settings.copy(wallpaperBrightness = b) },
                onSelectWallpaperOverlayOpacity = { o -> settings = settings.copy(wallpaperOverlayOpacity = o) },
                onRequestDefaultHome = {},
                onOpenHomeSettings = {},
                onRefreshProbe = {},
                onLaunchSampleApp = { _, _ -> },
                onOpenSafeMode = {},
                onTriggerTestCrash = {},
            )
        }

        // BEPPU_BAY hides wallpaper sliders and reset button
        assertEquals(0, composeRule.onAllNodesWithText("壁紙の明るさ").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("時間帯オーバーレイの濃さ").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("標準に戻す").fetchSemanticsNodes().size)

        // Select light color mode & ambient emphasis chips
        composeRule.onNodeWithText("プリズム").performScrollTo().performClick()
        composeRule.onNodeWithText("控えめ").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(LightColorMode.FIXED_PRISM, settings.lightColorMode)
        assertFalse(settings.ambientClockEmphasis)

        // Switch to WALLPAPER_PHOTO -> sliders and reset appear
        composeRule.onNodeWithText("端末の壁紙写真").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("壁紙の明るさ").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("時間帯オーバーレイの濃さ").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("標準に戻す").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(0f, settings.wallpaperBrightness, 0.0001f)
        assertEquals(0.50f, settings.wallpaperOverlayOpacity, 0.0001f)
    }

    @Test
    fun `ambient clock emphasis false dims clock and renders safely`() {
        val ambientController = AmbientStateController(idleTimeoutMs = 15_000L).apply {
            enterAmbientNow()
        }
        val settings = AppearanceSettings(
            sceneMode = SceneMode.NIGHT,
            ambientClockEmphasis = false,
        )
        composeRule.setContent {
            val palette = ScenePaletteResolver.resolve(minuteOfDay = 1380, settings = settings)
            HomeScreen(
                palette = palette,
                formattedTime = "23:00",
                formattedDate = "12月7日（月）",
                appearanceSettings = settings,
                probeResult = sampleProbe(),
                isDebug = false,
                motionEnvironment = MotionEnvironment(isAnimatorDisabled = true),
                ambientController = ambientController,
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
            )
        }

        composeRule.onNodeWithText("23:00").assertIsDisplayed()
        composeRule.onNodeWithText("12月7日（月）").assertIsDisplayed()
    }

    @Test
    fun `first launch default home guide renders when enabled and hides once dismissed`() {
        var showGuide by mutableStateOf(true)
        var requestedDefaultHome = 0
        var skippedCount = 0

        composeRule.setContent {
            val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
            val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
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
                onRequestDefaultHome = { requestedDefaultHome++ },
                onOpenHomeSettings = {},
                onRefreshProbe = {},
                onLaunchSampleApp = { _, _ -> },
                onOpenSafeMode = {},
                onTriggerTestCrash = {},
                showDefaultHomeGuide = showGuide,
                onSkipDefaultHomeGuide = {
                    skippedCount++
                    showGuide = false
                },
            )
        }

        composeRule.onNodeWithText("元のホームアプリは消えず、設定からいつでも戻せます").assertIsDisplayed()
        composeRule.onNodeWithText("Madoiro を標準ホームに設定する").performClick()
        assertEquals(1, requestedDefaultHome)

        composeRule.onNodeWithText("今はスキップして使う").performClick()
        composeRule.waitForIdle()
        assertEquals(1, skippedCount)
        assertEquals(0, composeRule.onAllNodesWithText("Madoiro を標準ホームに設定する").fetchSemanticsNodes().size)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h560dp-port")
    fun `reorder mode displays all favorites including off-screen items and preserves all 9 items after fast drag`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        val nineFavorites = (1..9).map { i ->
            AppEntry(
                appKey = AppKey("com.example.fav$i", "com.example.fav$i.Main", 0L),
                label = "FavApp$i",
                indexBucket = IndexBucketResolver.resolveBucket("FavApp$i"),
                isFavorite = true,
                favoriteOrder = i - 1,
            )
        }
        var isReorderMode by mutableStateOf(false)
        var favorites by mutableStateOf(nineFavorites)
        var reorderCalls = 0
        var dragDistancePx = 0f

        composeRule.setContent {
            dragDistancePx = with(LocalDensity.current) { 200.dp.toPx() }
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
                favoriteApps = favorites,
                allApps = favorites,
                maxFavorites = 12,
                isReorderMode = isReorderMode,
                onExitReorderMode = { isReorderMode = false },
                onReorderFavorites = { keys ->
                    reorderCalls++
                    val byKey = nineFavorites.associateBy { it.appKey }
                    favorites = keys.mapNotNull { byKey[it] }
                },
            )
        }

        // In normal compact portrait mode, FavApp9 is clipped off
        assertEquals(0, composeRule.onAllNodesWithText("FavApp9").fetchSemanticsNodes().size)

        // Enter reorder mode: all 9 favorites must be present in tree (scrollable) and header visible
        composeRule.runOnIdle { isReorderMode = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("お気に入りの並び替え").assertIsDisplayed()
        composeRule.onNodeWithText("完了").assertIsDisplayed()
        assertEquals(1, composeRule.onAllNodesWithText("FavApp9").fetchSemanticsNodes().size)

        // Drag FavApp1 down multiple steps; callback fires once on drag end with all 9 keys preserved
        composeRule.onNodeWithContentDescription("FavApp1をドラッグして移動")
            .performTouchInput {
                down(center)
                moveBy(Offset(0f, dragDistancePx))
                up()
            }
        composeRule.waitForIdle()

        assertEquals(1, reorderCalls)
        assertEquals(9, favorites.size)
        assertEquals(nineFavorites.map { it.appKey }.toSet(), favorites.map { it.appKey }.toSet())
        assertTrue(
            "Expected FavApp1 to move down from index 0, got ${favorites.map { it.label }}",
            favorites.first().label != "FavApp1",
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w390dp-h844dp-420dpi")
    fun `swipe up from favorite row and search bar opens drawer without triggering clicks`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        val favs = (1..3).map { i ->
            AppEntry(
                appKey = AppKey("com.example.fav$i", "com.example.fav$i.Main", 0L),
                label = "FavApp$i",
                indexBucket = IndexBucketResolver.resolveBucket("FavApp$i"),
                isFavorite = true,
                favoriteOrder = i - 1,
            )
        }
        var drawerOpenCalls = 0
        var launchCalls = 0
        var searchClickCalls = 0
        var swipePx = 0f

        composeRule.setContent {
            swipePx = with(LocalDensity.current) { 200.dp.toPx() }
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
                favoriteApps = favs,
                allApps = favs,
                onOpenDrawer = { drawerOpenCalls++ },
                onLaunchApp = { _, _ -> launchCalls++ },
                onOpenSearch = { searchClickCalls++ },
            )
        }

        // Swipe up starting on favorite row (combinedClickable)
        composeRule.onNodeWithText("FavApp1").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - swipePx, durationMillis = 120L)
        }
        composeRule.waitForIdle()
        assertEquals(1, drawerOpenCalls)
        assertEquals(0, launchCalls)

        // Swipe up starting on search entry bar (clickable)
        composeRule.onNodeWithText("アプリをさがす").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - swipePx, durationMillis = 120L)
        }
        composeRule.waitForIdle()
        assertEquals(2, drawerOpenCalls)
        assertEquals(0, searchClickCalls)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w390dp-h844dp-420dpi")
    fun `swipe down from clock respects all three SwipeDownAction settings`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        var action by mutableStateOf(SwipeDownAction.NEXT_STEP_DETAIL)
        var detailOpened = 0
        var searchOpened = 0
        var swipePx = 0f

        composeRule.setContent {
            swipePx = with(LocalDensity.current) { 220.dp.toPx() }
            HomeScreen(
                palette = palette,
                formattedTime = "08:00",
                formattedDate = "12月7日（月）",
                appearanceSettings = settings,
                probeResult = sampleProbe(),
                isDebug = false,
                motionEnvironment = MotionEnvironment(isAnimatorDisabled = true),
                ambientController = AmbientStateController(),
                contextSettings = ContextSettings(swipeDownAction = action),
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
                onOpenNextStepDetail = { detailOpened++ },
                onOpenSearch = { searchOpened++ },
            )
        }

        composeRule.onNodeWithText("08:00").performTouchInput {
            swipeDown(startY = top + 4f, endY = top + 4f + swipePx, durationMillis = 120L)
        }
        composeRule.waitForIdle()
        assertEquals(1, detailOpened)

        composeRule.runOnIdle { action = SwipeDownAction.SEARCH }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("08:00").performTouchInput {
            swipeDown(startY = top + 4f, endY = top + 4f + swipePx, durationMillis = 120L)
        }
        composeRule.waitForIdle()
        assertEquals(1, searchOpened)

        composeRule.runOnIdle { action = SwipeDownAction.DISABLED }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("08:00").performTouchInput {
            swipeDown(startY = top + 4f, endY = top + 4f + swipePx, durationMillis = 120L)
        }
        composeRule.waitForIdle()
        assertEquals(1, detailOpened)
        assertEquals(1, searchOpened)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-xxhdpi")
    fun `landscape supports vertical swipes up to drawer and down to detail`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        var drawerOpened = 0
        var detailOpened = 0
        var swipePx = 0f

        composeRule.setContent {
            swipePx = with(LocalDensity.current) { 180.dp.toPx() }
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
                onOpenDrawer = { drawerOpened++ },
                onOpenNextStepDetail = { detailOpened++ },
            )
        }

        composeRule.onNodeWithText("アプリをさがす").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - swipePx, durationMillis = 120L)
        }
        composeRule.waitForIdle()
        assertEquals(1, drawerOpened)

        composeRule.onNodeWithText("08:00").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + swipePx, durationMillis = 120L)
        }
        composeRule.waitForIdle()
        assertEquals(1, detailOpened)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
    fun `cancelled swipe does not commit and multitouch preserves primary pointer swipe`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        var drawerOpened = 0
        var swipePx = 0f

        composeRule.setContent {
            swipePx = with(LocalDensity.current) { 200.dp.toPx() }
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
                onOpenDrawer = { drawerOpened++ },
            )
        }

        // Mid-drag cancel must NOT commit
        composeRule.onRoot().performTouchInput {
            val start = Offset(width * 0.45f, height * 0.65f)
            down(0, start)
            moveBy(0, Offset(0f, -swipePx))
            cancel()
        }
        composeRule.waitForIdle()
        assertEquals(0, drawerOpened)

        // Multitouch: secondary finger added and lifted while primary swipes up still commits cleanly
        composeRule.onRoot().performTouchInput {
            val start = Offset(width * 0.45f, height * 0.65f)
            down(0, start)
            down(1, Offset(width * 0.65f, height * 0.65f))
            moveBy(0, Offset(0f, -swipePx))
            up(1)
            up(0)
        }
        composeRule.waitForIdle()
        assertEquals(1, drawerOpened)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w390dp-h844dp-420dpi")
    fun `long press on favorite row opens action sheet without being hijacked by swipe`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        val fav = AppEntry(
            appKey = AppKey("com.example.fav1", "com.example.fav1.Main", 0L),
            label = "FavApp1",
            indexBucket = IndexBucketResolver.resolveBucket("FavApp1"),
            isFavorite = true,
            favoriteOrder = 0,
        )
        var longPressed: AppEntry? = null
        var drawerOpened = 0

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
                favoriteApps = listOf(fav),
                allApps = listOf(fav),
                onOpenDrawer = { drawerOpened++ },
                onLongPressApp = { longPressed = it },
            )
        }

        composeRule.onNodeWithText("FavApp1").performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals(fav.appKey, longPressed?.appKey)
        assertEquals(0, drawerOpened)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w390dp-h844dp-420dpi")
    fun `reorder drag does not trigger home drawer swipe`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        val favs = (1..3).map { i ->
            AppEntry(
                appKey = AppKey("com.example.fav$i", "com.example.fav$i.Main", 0L),
                label = "FavApp$i",
                indexBucket = IndexBucketResolver.resolveBucket("FavApp$i"),
                isFavorite = true,
                favoriteOrder = i - 1,
            )
        }
        var drawerOpened = 0
        var dragPx = 0f

        composeRule.setContent {
            dragPx = with(LocalDensity.current) { 180.dp.toPx() }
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
                favoriteApps = favs,
                allApps = favs,
                isReorderMode = true,
                onOpenDrawer = { drawerOpened++ },
            )
        }

        composeRule.onNodeWithContentDescription("FavApp3をドラッグして移動").performTouchInput {
            down(center)
            moveBy(Offset(0f, -dragPx))
            up()
        }
        composeRule.waitForIdle()
        assertEquals(0, drawerOpened)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w390dp-h844dp-420dpi")
    fun `portrait bottom orders Favorites above 56dp RecentAppsRow above SearchEntryBar and reserves slot0 at zero items`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        val fav = AppEntry(
            appKey = AppKey("com.example.fav1", "com.example.fav1.Main", 0L),
            label = "Fav1",
            indexBucket = IndexBucketResolver.resolveBucket("Fav1"),
            isFavorite = true,
            favoriteOrder = 0,
        )
        val recents = (1..5).map { idx ->
            AppEntry(
                appKey = AppKey("com.example.rec$idx", "com.example.rec$idx.Main", 0L),
                label = "Rec$idx",
                indexBucket = IndexBucketResolver.resolveBucket("Rec$idx"),
                lastLaunchedAtMs = 1000L - idx,
            )
        }
        var recentState by mutableStateOf<List<AppEntry>>(emptyList())
        var measuredSlot0: android.graphics.Rect? = null
        var expectedRowHeightPx = 0f

        composeRule.setContent {
            expectedRowHeightPx = with(LocalDensity.current) { 56.dp.toPx() }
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
                favoriteApps = listOf(fav),
                recentApps = recentState,
                onRecentSlot0BoundsChanged = { measuredSlot0 = it },
                allApps = listOf(fav) + recents,
            )
        }

        val favBoundsZero = composeRule.onNodeWithText("Fav1").fetchSemanticsNode().boundsInRoot
        val recentRowBounds = composeRule.onNodeWithTag("recent_apps_row").fetchSemanticsNode().boundsInRoot
        val searchBounds = composeRule.onNodeWithText("アプリをさがす").fetchSemanticsNode().boundsInRoot

        assertTrue("RecentAppsRow height must stay 56dp even at 0 items", kotlin.math.abs(recentRowBounds.height - expectedRowHeightPx) <= 2f)
        assertTrue("Slot 0 placeholder must be displayed", composeRule.onNodeWithTag("recent_app_slot_0").fetchSemanticsNode().boundsInRoot.width > 0f)
        assertTrue("Favorites above RecentAppsRow", favBoundsZero.bottom < recentRowBounds.top)
        assertTrue("RecentAppsRow above SearchEntryBar", recentRowBounds.bottom < searchBounds.top)
        assertTrue("Expected slot 0 bounds reported even at 0 items", measuredSlot0 != null && measuredSlot0!!.width() > 0)

        // Populate 5 recent apps -> Favorites position MUST NOT shift vertically; slot 0..4 rendered left-to-right
        composeRule.runOnIdle { recentState = recents }
        composeRule.waitForIdle()
        val favBoundsFive = composeRule.onNodeWithText("Fav1").fetchSemanticsNode().boundsInRoot
        assertTrue("Favorites must not shift vertically on 0->5 transition", kotlin.math.abs(favBoundsFive.top - favBoundsZero.top) <= 1f)
        for (i in 0 until 5) {
            composeRule.onNodeWithTag("recent_app_slot_$i").assertIsDisplayed()
        }
        val slot0Left = composeRule.onNodeWithTag("recent_app_slot_0").fetchSemanticsNode().boundsInRoot.left
        val slot4Left = composeRule.onNodeWithTag("recent_app_slot_4").fetchSemanticsNode().boundsInRoot.left
        assertTrue("Newest slot 0 must be left of older slot 4", slot0Left < slot4Left)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp-420dpi")
    fun `narrow screen adapts RecentAppsRow to 4 items`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        val recents = (1..5).map { idx ->
            AppEntry(
                appKey = AppKey("com.example.rec$idx", "com.example.rec$idx.Main", 0L),
                label = "Rec$idx",
                indexBucket = IndexBucketResolver.resolveBucket("Rec$idx"),
                lastLaunchedAtMs = 1000L - idx,
            )
        }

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
                recentApps = recents,
                allApps = recents,
            )
        }

        composeRule.onNodeWithTag("recent_app_slot_3").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("recent_app_slot_4").fetchSemanticsNodes().size)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w720dp-h360dp-land")
    fun `landscape ICON_ONLY favorites displays more than 3 items and keeps HorizonLightRibbon cleanly inside bounds`() {
        val settings = AppearanceSettings(
            sceneMode = SceneMode.MORNING,
            homeFavoritesViewMode = HomeFavoritesViewMode.ICON_ONLY,
        )
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        val favs = (1..10).map { i ->
            AppEntry(
                appKey = AppKey("com.example.fav$i", "com.example.fav$i.Main", 0L),
                label = "Fav$i",
                indexBucket = IndexBucketResolver.resolveBucket("Fav$i"),
                isFavorite = true,
                favoriteOrder = i - 1,
            )
        }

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
                favoriteApps = favs,
                allApps = favs,
            )
        }

        composeRule.onNodeWithTag("favorites_icon_grid").assertIsDisplayed()
        // At least 4 items (>3) rendered in landscape ICON_ONLY mode
        composeRule.onNodeWithTag("favorite_icon_tile_3").assertIsDisplayed()
        composeRule.onNodeWithTag("recent_apps_row").assertIsDisplayed()

        // HorizonLightRibbon must be displayed cleanly inside landscape screen without clipping
        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val ribbonNode = composeRule.onNodeWithTag("horizon_light_ribbon")
        ribbonNode.assertIsDisplayed()
        val ribbonBounds = ribbonNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected ribbon inside landscape viewport ($ribbonBounds in $rootBounds)",
            ribbonBounds.top >= rootBounds.top && ribbonBounds.bottom <= rootBounds.bottom && ribbonBounds.height > 4f,
        )
    }

    @Test
    fun `performRecentFirstLaunch rolls back optimistic keys on failure and computes newest order on success`() = kotlinx.coroutines.test.runTest {
        val a = AppEntry(AppKey("pkg.a", "Main", 0L), "AppA", lastLaunchedAtMs = 10L)
        val b = AppEntry(AppKey("pkg.b", "Main", 0L), "AppB", lastLaunchedAtMs = 20L)
        val c = AppEntry(AppKey("pkg.c", "Main", 0L), "AppC", lastLaunchedAtMs = 0L)
        val all = listOf(a, b, c)

        var optimistic = listOf(b.appKey)
        var overlaysClosed = false
        var launchedBoundsUsed: android.graphics.Rect? = null
        val slot0Rect = android.graphics.Rect(10, 20, 110, 120)

        // Failed launch -> closes overlay, awaits frame with C optimistically at head, then rolls back!
        performRecentFirstLaunch(
            appKey = c.appKey,
            tappedBounds = android.graphics.Rect(0, 0, 50, 50),
            getOptimisticKeys = { optimistic },
            setOptimisticKeys = { optimistic = it },
            closeOverlays = { overlaysClosed = true },
            awaitNextFrame = {
                assertEquals(c.appKey, computeRecentApps(all, optimistic).first().appKey)
            },
            getSlot0Bounds = { slot0Rect },
            executeLaunch = { bounds ->
                launchedBoundsUsed = bounds
                false
            },
            onSuccessRecord = {},
        )

        assertTrue(overlaysClosed)
        assertEquals(slot0Rect, launchedBoundsUsed)
        assertEquals(listOf(b.appKey), optimistic)
        assertEquals(listOf("AppB", "AppA"), computeRecentApps(all, optimistic).map { it.label })

        // Successful launch -> retains C at slot 0 and records launch
        var recorded = false
        performRecentFirstLaunch(
            appKey = c.appKey,
            tappedBounds = null,
            getOptimisticKeys = { optimistic },
            setOptimisticKeys = { optimistic = it },
            closeOverlays = {},
            awaitNextFrame = {},
            getSlot0Bounds = { slot0Rect },
            executeLaunch = { true },
            onSuccessRecord = { recorded = true },
        )
        assertTrue(recorded)
        assertEquals(listOf("AppC", "AppB", "AppA"), computeRecentApps(all, optimistic).map { it.label })
    }
}
