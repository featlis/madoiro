package jp.featlis.madoiro.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.HomeRoleStatus
import jp.featlis.madoiro.domain.model.LaunchableAppSample
import jp.featlis.madoiro.domain.model.LightColorMode
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.search.IndexBucketResolver
import jp.featlis.madoiro.ui.light.MotionEnvironment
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
                isControlSheetOpen = false,
                controlSheetTab = HomeControlTab.APPEARANCE,
                openedFromFavoritesGuide = false,
                onOpenControlSheet = { _, _ -> },
                onCloseControlSheet = {},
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
                isControlSheetOpen = false,
                controlSheetTab = HomeControlTab.APPEARANCE,
                openedFromFavoritesGuide = false,
                onOpenControlSheet = { _, _ -> },
                onCloseControlSheet = {},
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
                isControlSheetOpen = false,
                controlSheetTab = HomeControlTab.APPEARANCE,
                openedFromFavoritesGuide = false,
                onOpenControlSheet = { _, _ -> },
                onCloseControlSheet = {},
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
                isControlSheetOpen = false,
                controlSheetTab = HomeControlTab.APPEARANCE,
                openedFromFavoritesGuide = false,
                onOpenControlSheet = { _, _ -> },
                onCloseControlSheet = {},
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
    fun `control sheet exposes both step 1 appearance controls and step 0 diagnostics`() {
        var sheetOpen by mutableStateOf(false)
        var sheetTab by mutableStateOf(HomeControlTab.APPEARANCE)
        var settings by mutableStateOf(AppearanceSettings())
        var requestedDefaultHome = false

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
                isControlSheetOpen = sheetOpen,
                controlSheetTab = sheetTab,
                openedFromFavoritesGuide = false,
                onOpenControlSheet = { tab, _ ->
                    sheetTab = tab
                    sheetOpen = true
                },
                onCloseControlSheet = { sheetOpen = false },
                onSelectSceneMode = { settings = settings.copy(sceneMode = it) },
                onSelectLightIntensity = { settings = settings.copy(lightIntensity = it) },
                onSelectLightMotion = { settings = settings.copy(lightMotion = it) },
                onSelectBackgroundStyle = { settings = settings.copy(backgroundStyle = it) },
                onSelectAccentPreference = { settings = settings.copy(accentPreference = it) },
                onRequestDefaultHome = { requestedDefaultHome = true },
                onOpenHomeSettings = {},
                onRefreshProbe = {},
                onLaunchSampleApp = { _, _ -> },
                onOpenSafeMode = {},
                onTriggerTestCrash = {},
            )
        }

        composeRule.onNodeWithContentDescription("見た目と診断を開く").performClick()
        composeRule.waitForIdle()

        // Step 1 appearance controls and chip click
        composeRule.onNodeWithText("見た目（Step 1）").assertIsDisplayed()
        composeRule.onNodeWithText("場面").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("夜明け").performClick()
        composeRule.waitForIdle()
        assertEquals(SceneMode.DAWN, settings.sceneMode)

        composeRule.onNodeWithText("光の強さ").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("光の動き").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("背景スタイル").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("アクセント").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("アンビエント表示を今すぐ試す")
            .performScrollTo()
            .assertIsDisplayed()

        // Switch to Step 0 diagnostics tab via real tab click
        composeRule.onNodeWithText("ホーム設定・Step 0 診断")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Madoiro をホームに設定する")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(requestedDefaultHome)

        composeRule.onNodeWithText("Step 0 <queries> 実測診断")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("デバッグ用 セーフモード検証")
            .performScrollTo()
            .assertIsDisplayed()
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
                isControlSheetOpen = false,
                controlSheetTab = HomeControlTab.APPEARANCE,
                openedFromFavoritesGuide = false,
                onOpenControlSheet = { _, _ -> },
                onCloseControlSheet = {},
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
    fun `control sheet shows wallpaper sliders only in wallpaper photo mode and resets defaults`() {
        var settings by mutableStateOf(
            AppearanceSettings(
                backgroundStyle = BackgroundStyle.BEPPU_BAY,
                wallpaperBrightness = -0.30f,
                wallpaperOverlayOpacity = 0.85f,
            ),
        )

        composeRule.setContent {
            val palette = ScenePaletteResolver.resolve(minuteOfDay = 780, settings = settings)
            HomeControlSheet(
                palette = palette,
                formattedTime = "13:00",
                appearanceSettings = settings,
                probeResult = sampleProbe(),
                isDebug = false,
                initialTab = HomeControlTab.APPEARANCE,
                openedFromFavoritesGuide = false,
                onDismiss = {},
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
                onEnterAmbientPreview = {},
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
                isControlSheetOpen = false,
                controlSheetTab = HomeControlTab.APPEARANCE,
                openedFromFavoritesGuide = false,
                onOpenControlSheet = { _, _ -> },
                onCloseControlSheet = {},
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
                isControlSheetOpen = false,
                controlSheetTab = HomeControlTab.APPEARANCE,
                openedFromFavoritesGuide = false,
                onOpenControlSheet = { _, _ -> },
                onCloseControlSheet = {},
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
                isControlSheetOpen = false,
                controlSheetTab = HomeControlTab.APPEARANCE,
                openedFromFavoritesGuide = false,
                onOpenControlSheet = { _, _ -> },
                onCloseControlSheet = {},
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
}
