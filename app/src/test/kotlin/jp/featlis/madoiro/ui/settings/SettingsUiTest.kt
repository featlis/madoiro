package jp.featlis.madoiro.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.ContextSettings
import jp.featlis.madoiro.domain.model.FixedCityPresets
import jp.featlis.madoiro.domain.model.HomeRoleStatus
import jp.featlis.madoiro.domain.model.LightColorMode
import jp.featlis.madoiro.domain.model.OrientationLockMode
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.search.IndexBucketResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleProbe(): QueriesProbeResult = QueriesProbeResult(
        apiLevel = 34,
        selfPackageName = "jp.featlis.madoiro.debug",
        totalLauncherActivities = 10,
        externalLauncherActivities = 9,
        selfExcludedFromExternal = true,
        launchIntentResolvedCount = 9,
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

    @Test
    fun `portrait settings renders all 5 sections, window copy, custom city validation, and non-clickable attribution`() {
        var contextSettings by mutableStateOf(ContextSettings())
        var appearanceSettings by mutableStateOf(AppearanceSettings(sceneMode = SceneMode.MORNING))
        var savedCustomCity: Triple<String, Double, Double>? = null

        composeRule.setContent {
            val palette = ScenePaletteResolver.resolve(480, appearanceSettings)
            SettingsScreen(
                palette = palette,
                formattedTime = "08:00",
                subScreen = SettingsSubScreen.ROOT,
                appearanceSettings = appearanceSettings,
                contextSettings = contextSettings,
                favoriteApps = emptyList(),
                hiddenApps = emptyList(),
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
                onSelectWeatherLocationMode = { contextSettings = contextSettings.copy(weatherLocationMode = it) },
                onSelectFixedCityId = { contextSettings = contextSettings.copy(fixedCityId = it) },
                onSaveCustomCity = { name, lat, lon ->
                    savedCustomCity = Triple(name, lat, lon)
                    contextSettings = contextSettings.copy(
                        fixedCityId = ContextSettings.CUSTOM_CITY_ID,
                        customCityName = name,
                        customLatitude = lat,
                        customLongitude = lon,
                    )
                },
                onSelectSwipeDownAction = {},
                onSelectDrawerViewMode = {},
                onSelectOrientationLock = { appearanceSettings = appearanceSettings.copy(orientationLock = it) },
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

        val sections = listOf(
            "見た目",
            "天気",
            "ジェスチャー・ドロワー",
            "アプリ管理",
            "ホーム設定・診断・ライセンス",
        )
        sections.forEach { title ->
            composeRule.onNodeWithText(title).performScrollTo().assertIsDisplayed()
        }

        assertEquals(0, composeRule.onAllNodesWithText("電車（別府↔高城）").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("別府湾の窓", substring = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithText("✓ 窓表示").performScrollTo().assertIsDisplayed()

        // Orientation lock selection
        composeRule.onNodeWithText("縦固定").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(OrientationLockMode.PORTRAIT, appearanceSettings.orientationLock)
        composeRule.onNodeWithText("横固定").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(OrientationLockMode.LANDSCAPE, appearanceSettings.orientationLock)

        // Custom city form + validation (must NOT overwrite fixedCityId before valid save)
        composeRule.onNodeWithText("カスタム").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(FixedCityPresets.DEFAULT_ID, contextSettings.fixedCityId)

        composeRule.onNodeWithText("都市名").performScrollTo().performTextReplacement("中津市")
        composeRule.onNodeWithText("緯度 (-90〜90)").performScrollTo().performTextReplacement("999")
        composeRule.onNodeWithText("経度 (-180〜180)").performScrollTo().performTextReplacement("131.188")
        composeRule.onNodeWithText("カスタム都市を保存").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertNull(savedCustomCity)
        assertEquals(FixedCityPresets.DEFAULT_ID, contextSettings.fixedCityId)
        composeRule.onNodeWithText("緯度は -90〜90 の数値で入力してください").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("緯度 (-90〜90)").performScrollTo().performTextReplacement("33.598")
        composeRule.onNodeWithText("カスタム都市を保存").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(ContextSettings.CUSTOM_CITY_ID, contextSettings.fixedCityId)
        assertEquals("中津市", savedCustomCity?.first)
        assertEquals(33.598, savedCustomCity!!.second, 0.0001)
        assertEquals(131.188, savedCustomCity!!.third, 0.0001)

        // Open-Meteo CC BY 4.0 attribution is displayed but not clickable
        composeRule.onNodeWithText("Weather data by Open-Meteo.com (CC BY 4.0)")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHasNoClickAction()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-land")
    fun `landscape settings renders all 5 sections cleanly`() {
        val appearanceSettings = AppearanceSettings(sceneMode = SceneMode.DAY)
        val palette = ScenePaletteResolver.resolve(780, appearanceSettings)

        composeRule.setContent {
            SettingsScreen(
                palette = palette,
                formattedTime = "13:00",
                subScreen = SettingsSubScreen.ROOT,
                appearanceSettings = appearanceSettings,
                contextSettings = ContextSettings(),
                favoriteApps = emptyList(),
                hiddenApps = emptyList(),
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
                onSelectOrientationLock = {},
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

        listOf(
            "見た目",
            "天気",
            "ジェスチャー・ドロワー",
            "アプリ管理",
            "ホーム設定・診断・ライセンス",
        ).forEach { title ->
            composeRule.onNodeWithText(title).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `favorites manager reorders and removes and hidden apps screen unhides`() {
        val palette = ScenePaletteResolver.resolve(480, AppearanceSettings(sceneMode = SceneMode.MORNING))
        var favorites by mutableStateOf(
            listOf(
                appEntry("jp.naver.line.android", "LINE", isFavorite = true, favoriteOrder = 0),
                appEntry("com.google.android.youtube", "YouTube", isFavorite = true, favoriteOrder = 1),
            ),
        )
        var hidden by mutableStateOf(
            listOf(
                appEntry("com.example.hidden", "HiddenApp", isHidden = true),
            ),
        )

        composeRule.setContent {
            androidx.compose.foundation.layout.Column {
                androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                    FavoritesManagerScreen(
                        palette = palette,
                        favoriteApps = favorites,
                        monochromeIcons = false,
                        iconCache = null,
                        iconLoader = null,
                        onOpenFavoritesPicker = {},
                        onReorderFavorites = { keys ->
                            favorites = keys.mapIndexedNotNull { idx, key ->
                                favorites.firstOrNull { it.appKey == key }?.copy(favoriteOrder = idx)
                            }
                        },
                        onToggleFavorite = { target ->
                            favorites = favorites.filterNot { it.appKey == target.appKey }
                        },
                    )
                }
                androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                    HiddenAppsScreen(
                        palette = palette,
                        hiddenApps = hidden,
                        onUnhideApp = { key ->
                            hidden = hidden.filterNot { it.appKey == key }
                        },
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("YouTubeを上へ").performClick()
        composeRule.waitForIdle()
        assertEquals("YouTube", favorites[0].label)
        assertEquals("LINE", favorites[1].label)

        composeRule.onNodeWithContentDescription("YouTubeを下へ").performClick()
        composeRule.waitForIdle()
        assertEquals("LINE", favorites[0].label)
        assertEquals("YouTube", favorites[1].label)

        composeRule.onNodeWithContentDescription("LINEを解除").performClick()
        composeRule.waitForIdle()
        assertEquals(1, favorites.size)
        assertEquals("YouTube", favorites[0].label)

        composeRule.onNodeWithText("HiddenApp").assertIsDisplayed()
        composeRule.onNodeWithText("再表示").performClick()
        composeRule.waitForIdle()
        assertTrue(hidden.isEmpty())
        composeRule.onNodeWithText("非表示にしたアプリはありません").assertIsDisplayed()
    }

    @Test
    fun `settings back button pops sub-screen to root and closes from root`() {
        val appearanceSettings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(480, appearanceSettings)
        var subScreen by mutableStateOf(SettingsSubScreen.ROOT)
        var closedCount = 0

        composeRule.setContent {
            SettingsScreen(
                palette = palette,
                formattedTime = "08:00",
                subScreen = subScreen,
                appearanceSettings = appearanceSettings,
                contextSettings = ContextSettings(),
                favoriteApps = emptyList(),
                hiddenApps = emptyList(),
                probeResult = sampleProbe(),
                iconCache = null,
                iconLoader = null,
                iconCacheMetrics = null,
                isDebug = false,
                animationsEnabled = false,
                onClose = { closedCount++ },
                onSelectSubScreen = { subScreen = it },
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
                onSelectOrientationLock = {},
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

        composeRule.onNodeWithText("お気に入り管理（0/12）").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(SettingsSubScreen.FAVORITES_MANAGER, subScreen)

        composeRule.onNodeWithContentDescription("戻る").performClick()
        composeRule.waitForIdle()
        assertEquals(SettingsSubScreen.ROOT, subScreen)
        assertEquals(0, closedCount)

        composeRule.onNodeWithContentDescription("戻る").performClick()
        composeRule.waitForIdle()
        assertEquals(1, closedCount)
    }

    @Test
    fun `settings screen shows light color modes and conditional wallpaper sliders`() {
        var appearanceSettings by mutableStateOf(
            AppearanceSettings(
                sceneMode = SceneMode.MORNING,
                backgroundStyle = BackgroundStyle.BEPPU_BAY,
                wallpaperBrightness = 0.25f,
                wallpaperOverlayOpacity = 0.90f,
            ),
        )

        composeRule.setContent {
            val palette = ScenePaletteResolver.resolve(480, appearanceSettings)
            SettingsScreen(
                palette = palette,
                formattedTime = "08:00",
                subScreen = SettingsSubScreen.ROOT,
                appearanceSettings = appearanceSettings,
                contextSettings = ContextSettings(),
                favoriteApps = emptyList(),
                hiddenApps = emptyList(),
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
                onSelectBackgroundStyle = { style ->
                    appearanceSettings = appearanceSettings.copy(backgroundStyle = style)
                },
                onSelectAccentPreference = {},
                onSelectMonochromeIcons = {},
                onSelectLightColorMode = { mode ->
                    appearanceSettings = appearanceSettings.copy(lightColorMode = mode)
                },
                onSelectAmbientClockEmphasis = { emphasis ->
                    appearanceSettings = appearanceSettings.copy(ambientClockEmphasis = emphasis)
                },
                onSelectWallpaperBrightness = { b ->
                    appearanceSettings = appearanceSettings.copy(wallpaperBrightness = b)
                },
                onSelectWallpaperOverlayOpacity = { o ->
                    appearanceSettings = appearanceSettings.copy(wallpaperOverlayOpacity = o)
                },
                onEnterAmbientPreview = {},
                onSelectWeatherLocationMode = {},
                onSelectFixedCityId = {},
                onSaveCustomCity = { _, _, _ -> },
                onSelectSwipeDownAction = {},
                onSelectDrawerViewMode = {},
                onSelectOrientationLock = {},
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

        // Hidden under BEPPU_BAY
        assertEquals(0, composeRule.onAllNodesWithText("背景の明暗").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("時間帯オーバーレイの濃さ").fetchSemanticsNodes().size)

        // Select light color mode and ambient clock emphasis
        composeRule.onNodeWithText("夕光").performScrollTo().performClick()
        composeRule.onNodeWithText("控えめ").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(LightColorMode.FIXED_EVENING, appearanceSettings.lightColorMode)
        assertFalse(appearanceSettings.ambientClockEmphasis)

        // Enable WALLPAPER_PHOTO and verify sliders + reset
        composeRule.onNodeWithText("端末の壁紙写真").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("背景の明暗").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("時間帯オーバーレイの濃さ").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("0%: そのまま 〜 100%: 濃く").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("0% に近づけると壁紙が鮮明になりますが、文字が見えにくくなる場合があります").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("標準に戻す").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(0f, appearanceSettings.wallpaperBrightness, 0.0001f)
        assertEquals(0.50f, appearanceSettings.wallpaperOverlayOpacity, 0.0001f)
    }

    @Test
    fun `wallpaper sliders commit only onValueChangeFinished and settings backdrop stays opaque`() {
        var appearanceSettings by mutableStateOf(
            AppearanceSettings(
                sceneMode = SceneMode.MORNING,
                backgroundStyle = BackgroundStyle.WALLPAPER_PHOTO,
                wallpaperBrightness = 0f,
                wallpaperOverlayOpacity = 0.50f,
            ),
        )
        var brightnessCommits = 0
        var opacityCommits = 0
        lateinit var resolvedPalette: jp.featlis.madoiro.domain.color.ResolvedScenePalette

        composeRule.setContent {
            val palette = ScenePaletteResolver.resolve(480, appearanceSettings)
            resolvedPalette = palette
            SettingsScreen(
                palette = palette,
                formattedTime = "08:00",
                subScreen = SettingsSubScreen.ROOT,
                appearanceSettings = appearanceSettings,
                contextSettings = ContextSettings(),
                favoriteApps = emptyList(),
                hiddenApps = emptyList(),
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
                onSelectWallpaperBrightness = { b ->
                    brightnessCommits++
                    appearanceSettings = appearanceSettings.copy(wallpaperBrightness = b)
                },
                onSelectWallpaperOverlayOpacity = { o ->
                    opacityCommits++
                    appearanceSettings = appearanceSettings.copy(wallpaperOverlayOpacity = o)
                },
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

        val (micaBase, _) = resolveSettingsMicaColors(resolvedPalette)
        assertTrue("Settings Mica backdrop alpha (${micaBase.alpha}) must be >= 0.95f", micaBase.alpha >= 0.95f)
        composeRule.onNodeWithTag("settings_opaque_backdrop").assertIsDisplayed()

        // Drag brightness slider smoothly with multiple intermediate move steps -> commit happens ONLY once on release!
        composeRule.onNodeWithTag("slider_wallpaper_brightness").performScrollTo()
        composeRule.onNodeWithTag("slider_wallpaper_brightness").performTouchInput {
            down(center)
            moveBy(androidx.compose.ui.geometry.Offset(-width * 0.15f, 0f))
            moveBy(androidx.compose.ui.geometry.Offset(-width * 0.15f, 0f))
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, brightnessCommits)
        assertTrue(appearanceSettings.wallpaperBrightness < 0f)
        assertEquals(0, opacityCommits)
    }
}
