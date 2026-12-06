package jp.featlis.madoiro.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.ContextSettings
import jp.featlis.madoiro.domain.model.FixedCityPresets
import jp.featlis.madoiro.domain.model.HomeRoleStatus
import jp.featlis.madoiro.domain.model.OitaTransferDisplayMode
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import jp.featlis.madoiro.domain.model.TrainMetadata
import jp.featlis.madoiro.domain.model.TrainOrigin
import jp.featlis.madoiro.domain.model.TrainSchedule
import jp.featlis.madoiro.domain.model.TrainTimeFormatter
import jp.featlis.madoiro.domain.search.IndexBucketResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsAndTimetableUiTest {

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
    fun `portrait settings renders all 6 sections, transfer mode, custom city validation, and attribution`() {
        var contextSettings by mutableStateOf(ContextSettings())
        val appearanceSettings by mutableStateOf(AppearanceSettings(sceneMode = SceneMode.MORNING))
        var savedCustomCity: Triple<String, Double, Double>? = null
        var attributionClicked = false

        composeRule.setContent {
            val palette = ScenePaletteResolver.resolve(480, appearanceSettings)
            SettingsScreen(
                palette = palette,
                formattedTime = "08:00",
                subScreen = SettingsSubScreen.ROOT,
                appearanceSettings = appearanceSettings,
                contextSettings = contextSettings,
                trainSchedules = emptyList(),
                trainMetadata = TrainMetadata("別府↔高城", "JR九州", "2026-12-06", ""),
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
                onOpenOpenMeteoAttribution = { attributionClicked = true },
                onSelectTrainAutoPriority = { contextSettings = contextSettings.copy(trainAutoPriority = it) },
                onSelectOitaTransferDisplayMode = {
                    contextSettings = contextSettings.copy(oitaTransferDisplayMode = it)
                },
                onAddUserTrain = { _, _, _, _, _, _, _ -> },
                onUpdateTrain = {},
                onDeleteTrain = {},
                onResetTrainPreset = { _, _ -> },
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

        val sections = listOf(
            "見た目",
            "天気",
            "電車（別府↔高城）",
            "ジェスチャー・ドロワー",
            "アプリ管理",
            "ホーム設定・診断・ライセンス",
        )
        sections.forEach { title ->
            composeRule.onNodeWithText(title).performScrollTo().assertIsDisplayed()
        }

        // Oita transfer mode selection
        composeRule.onNodeWithText("常に時系列").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(OitaTransferDisplayMode.ALWAYS_CHRONOLOGICAL, contextSettings.oitaTransferDisplayMode)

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

        // Open-Meteo CC BY 4.0 attribution click
        composeRule.onNodeWithText("Weather data by Open-Meteo.com (CC BY 4.0)")
            .performScrollTo()
            .performClick()
        assertTrue(attributionClicked)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-land")
    fun `landscape settings renders all 6 sections cleanly`() {
        val appearanceSettings = AppearanceSettings(sceneMode = SceneMode.DAY)
        val palette = ScenePaletteResolver.resolve(780, appearanceSettings)

        composeRule.setContent {
            SettingsScreen(
                palette = palette,
                formattedTime = "13:00",
                subScreen = SettingsSubScreen.ROOT,
                appearanceSettings = appearanceSettings,
                contextSettings = ContextSettings(),
                trainSchedules = emptyList(),
                trainMetadata = null,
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
                onOpenOpenMeteoAttribution = {},
                onSelectTrainAutoPriority = {},
                onSelectOitaTransferDisplayMode = {},
                onAddUserTrain = { _, _, _, _, _, _, _ -> },
                onUpdateTrain = {},
                onDeleteTrain = {},
                onResetTrainPreset = { _, _ -> },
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

        listOf(
            "見た目",
            "天気",
            "電車（別府↔高城）",
            "ジェスチャー・ドロワー",
            "アプリ管理",
            "ホーム設定・診断・ライセンス",
        ).forEach { title ->
            composeRule.onNodeWithText(title).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `timetable editor supports filtering, adding custom train, deleting, and confirming preset reset`() {
        val palette = ScenePaletteResolver.resolve(480, AppearanceSettings(sceneMode = SceneMode.MORNING))
        var schedules by mutableStateOf(
            listOf(
                TrainSchedule(
                    id = 1L,
                    direction = TrainDirection.BEPPU_TO_TAKAJO,
                    dayType = TrainDayType.WEEKDAY,
                    departureMinutes = TrainTimeFormatter.parseHhMm("07:33"),
                    arrivalMinutes = TrainTimeFormatter.parseHhMm("07:56"),
                    destination = "幸崎",
                    origin = TrainOrigin.PRESET,
                ),
                TrainSchedule(
                    id = 2L,
                    direction = TrainDirection.TAKAJO_TO_BEPPU,
                    dayType = TrainDayType.HOLIDAY,
                    departureMinutes = TrainTimeFormatter.parseHhMm("18:10"),
                    arrivalMinutes = TrainTimeFormatter.parseHhMm("18:36"),
                    destination = "亀川",
                    origin = TrainOrigin.PRESET,
                ),
            ),
        )
        var resetCalledFor: Pair<TrainDirection, TrainDayType>? = null

        composeRule.setContent {
            TimetableEditorScreen(
                palette = palette,
                allSchedules = schedules,
                onAddUserTrain = { dir, day, dep, arr, dest, type, transfer ->
                    val nextId = (schedules.maxOfOrNull { it.id } ?: 0L) + 1L
                    schedules = schedules + TrainSchedule(
                        id = nextId,
                        direction = dir,
                        dayType = day,
                        departureMinutes = dep,
                        arrivalMinutes = arr,
                        destination = dest,
                        trainType = type,
                        requiresTransferAtOita = transfer,
                        origin = TrainOrigin.USER_ADDED,
                    )
                },
                onUpdateTrain = { updated ->
                    schedules = schedules.map { if (it.id == updated.id) updated else it }
                },
                onDeleteTrain = { target ->
                    schedules = schedules.filterNot { it.id == target.id }
                },
                onResetPreset = { dir, day ->
                    resetCalledFor = dir to day
                },
            )
        }

        // Initial slot shows 07:33 幸崎行
        composeRule.onNodeWithText("07:33 → 07:56 幸崎行 · 普通").assertIsDisplayed()

        // Switch filter to 高城→別府 + 土休日
        composeRule.onNodeWithText("高城→別府").performClick()
        composeRule.onNodeWithText("土休日").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("18:10 → 18:36 亀川行 · 普通").assertIsDisplayed()

        // Switch back to 別府→高城 + 平日 and add custom train 07:42 臼杵
        composeRule.onNodeWithText("別府→高城").performClick()
        composeRule.onNodeWithText("平日").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("便を追加").performClick()
        composeRule.waitForIdle()

        // Invalid time shows inline error without crashing or dismissing
        composeRule.onNodeWithText("出発時刻 (HH:mm)").performScrollTo().performTextReplacement("25:99")
        composeRule.onNodeWithText("保存").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("出発時刻は HH:mm（00:00〜23:59）で入力してください").assertIsDisplayed()

        composeRule.onNodeWithText("出発時刻 (HH:mm)").performScrollTo().performTextReplacement("07:42")
        composeRule.onNodeWithText("行先").performScrollTo().performTextReplacement("臼杵")
        composeRule.onNodeWithText("保存").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("07:42 臼杵行 · 普通").assertIsDisplayed()
        composeRule.onNodeWithText("ユーザー追加").assertIsDisplayed()

        // Edit existing preset train
        composeRule.onNodeWithText("07:33 → 07:56 幸崎行 · 普通").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("便を編集").assertIsDisplayed()
        composeRule.onNodeWithText("行先").performScrollTo().performTextReplacement("佐伯")
        composeRule.onNodeWithText("保存").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("07:33 → 07:56 佐伯行 · 普通").assertIsDisplayed()

        // Delete the newly added train
        composeRule.onNodeWithContentDescription("07:42 臼杵行を削除").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithText("07:42 臼杵行 · 普通").fetchSemanticsNodes().size)

        // Reset preset confirmation dialog
        composeRule.onNodeWithText("プリセットに戻す").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("選択中の区間のプリセット時刻表を初期状態に戻しますか？").assertIsDisplayed()
        composeRule.onNodeWithText("初期状態に戻す").performClick()
        composeRule.waitForIdle()

        assertEquals(TrainDirection.BEPPU_TO_TAKAJO to TrainDayType.WEEKDAY, resetCalledFor)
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

        // Move YouTube up above LINE
        composeRule.onNodeWithContentDescription("YouTubeを上へ").performClick()
        composeRule.waitForIdle()
        assertEquals("YouTube", favorites[0].label)
        assertEquals("LINE", favorites[1].label)

        // Move YouTube back down
        composeRule.onNodeWithContentDescription("YouTubeを下へ").performClick()
        composeRule.waitForIdle()
        assertEquals("LINE", favorites[0].label)
        assertEquals("YouTube", favorites[1].label)

        // Remove LINE from favorites
        composeRule.onNodeWithContentDescription("LINEを解除").performClick()
        composeRule.waitForIdle()
        assertEquals(1, favorites.size)
        assertEquals("YouTube", favorites[0].label)

        // Unhide HiddenApp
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
                trainSchedules = emptyList(),
                trainMetadata = null,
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
                onOpenOpenMeteoAttribution = {},
                onSelectTrainAutoPriority = {},
                onSelectOitaTransferDisplayMode = {},
                onAddUserTrain = { _, _, _, _, _, _, _ -> },
                onUpdateTrain = {},
                onDeleteTrain = {},
                onResetTrainPreset = { _, _ -> },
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

        composeRule.onNodeWithText("時刻表を編集").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(SettingsSubScreen.TIMETABLE_EDITOR, subScreen)

        composeRule.onNodeWithContentDescription("戻る").performClick()
        composeRule.waitForIdle()
        assertEquals(SettingsSubScreen.ROOT, subScreen)
        assertEquals(0, closedCount)

        composeRule.onNodeWithContentDescription("戻る").performClick()
        composeRule.waitForIdle()
        assertEquals(1, closedCount)
    }
}
