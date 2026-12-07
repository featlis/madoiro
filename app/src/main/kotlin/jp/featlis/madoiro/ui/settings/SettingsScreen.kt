package jp.featlis.madoiro.ui.settings

import android.graphics.Rect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.data.db.AppStateRepository
import jp.featlis.madoiro.data.icon.AppIconCache
import jp.featlis.madoiro.data.icon.AppIconLoader
import jp.featlis.madoiro.data.icon.IconCacheMetrics
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.AccentPreference
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.ContextSettings
import jp.featlis.madoiro.domain.model.DrawerViewMode
import jp.featlis.madoiro.domain.model.FixedCityPresets
import jp.featlis.madoiro.domain.model.HomeFavoritesViewMode
import jp.featlis.madoiro.domain.model.LaunchableAppSample
import jp.featlis.madoiro.domain.model.LightColorMode
import jp.featlis.madoiro.domain.model.LightIntensity
import jp.featlis.madoiro.domain.model.LightMotion
import jp.featlis.madoiro.domain.model.OrientationLockMode
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.model.SwipeDownAction
import jp.featlis.madoiro.domain.model.TimeScene
import jp.featlis.madoiro.domain.model.WeatherLocationMode
import jp.featlis.madoiro.ui.home.AMBIENT_CLOCK_EMPHASIS_OPTIONS
import jp.featlis.madoiro.ui.home.LIGHT_COLOR_MODE_OPTIONS
import jp.featlis.madoiro.ui.home.WallpaperAdjustmentControls
import jp.featlis.madoiro.ui.light.BeppuBayBackdrop
import jp.featlis.madoiro.ui.light.FluentNoiseTileCache
import jp.featlis.madoiro.ui.light.LightRippleIndication
import jp.featlis.madoiro.ui.theme.MadoiroIcons
import jp.featlis.madoiro.ui.theme.MadoiroMotionEasing
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import java.util.Locale
import kotlin.math.roundToInt

enum class SettingsSubScreen {
    ROOT,
    FAVORITES_MANAGER,
    HIDDEN_APPS,
}

internal fun resolveSettingsMicaColors(palette: ResolvedScenePalette): Pair<Color, Color> {
    val base = Color(palette.cardSurfaceArgb).copy(alpha = 0.97f)
    val sceneTint = Color(palette.skyMidArgb).copy(alpha = 0.05f)
    return base to sceneTint
}

@Composable
fun SettingsScreen(
    palette: ResolvedScenePalette,
    formattedTime: String,
    subScreen: SettingsSubScreen,
    appearanceSettings: AppearanceSettings,
    contextSettings: ContextSettings,
    favoriteApps: List<AppEntry>,
    hiddenApps: List<AppEntry>,
    probeResult: QueriesProbeResult,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    iconCacheMetrics: IconCacheMetrics?,
    isDebug: Boolean,
    animationsEnabled: Boolean,
    onClose: () -> Unit,
    onSelectSubScreen: (SettingsSubScreen) -> Unit,
    onSelectSceneMode: (SceneMode) -> Unit,
    onSelectLightIntensity: (LightIntensity) -> Unit,
    onSelectLightMotion: (LightMotion) -> Unit,
    onSelectBackgroundStyle: (BackgroundStyle) -> Unit,
    onSelectAccentPreference: (AccentPreference) -> Unit,
    onSelectMonochromeIcons: (Boolean) -> Unit,
    onSelectLightColorMode: (LightColorMode) -> Unit = {},
    onSelectAmbientClockEmphasis: (Boolean) -> Unit = {},
    onSelectWallpaperBrightness: (Float) -> Unit = {},
    onSelectWallpaperOverlayOpacity: (Float) -> Unit = {},
    onEnterAmbientPreview: () -> Unit,
    onSelectWeatherLocationMode: (WeatherLocationMode) -> Unit,
    onSelectFixedCityId: (String) -> Unit,
    onSaveCustomCity: (String, Double, Double) -> Unit,
    onSelectSwipeDownAction: (SwipeDownAction) -> Unit,
    onSelectDrawerViewMode: (DrawerViewMode) -> Unit,
    onSelectHomeFavoritesViewMode: (HomeFavoritesViewMode) -> Unit = {},
    onSelectOrientationLock: (OrientationLockMode) -> Unit = {},
    onOpenFavoritesPicker: () -> Unit,
    onReorderFavorites: (List<AppKey>) -> Unit,
    onToggleFavorite: (AppEntry) -> Unit,
    onUnhideApp: (AppKey) -> Unit,
    onRequestDefaultHome: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onRefreshProbe: () -> Unit,
    onLaunchSampleApp: (LaunchableAppSample, Rect?) -> Unit,
    onOpenSafeMode: () -> Unit,
    onTriggerTestCrash: () -> Unit,
    modifier: Modifier = Modifier,
    maxFavorites: Int = AppStateRepository.DEFAULT_MAX_FAVORITES,
    showBackdrop: Boolean = true,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val accent = Color(palette.accentArgb)
    val backRipple = remember(accent, animationsEnabled) {
        LightRippleIndication(
            color = accent,
            bounded = true,
            animationsEnabled = animationsEnabled,
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight

        if (showBackdrop) {
            BeppuBayBackdrop(
                palette = palette,
                horizonYRatio = if (isLandscape) 0.46f else 0.42f,
            )
        }
        val (micaBase, micaTint) = resolveSettingsMicaColors(palette)
        val micaNoiseBrush = remember(palette.isLight) {
            FluentNoiseTileCache.brushForScene(isLight = palette.isLight)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(micaBase)
                    drawRect(micaTint)
                    drawRect(micaNoiseBrush)
                }
                .testTag("settings_opaque_backdrop")
                .pointerInput(Unit) {
                    detectTapGestures {}
                },
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
            ) {
                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val backInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(MadoiroShapeTokens.TileCorner))
                            .clickable(
                                interactionSource = backInteraction,
                                indication = backRipple,
                                role = Role.Button,
                                onClick = {
                                    if (subScreen == SettingsSubScreen.ROOT) {
                                        onClose()
                                    } else {
                                        onSelectSubScreen(SettingsSubScreen.ROOT)
                                    }
                                },
                            )
                            .semantics {
                                contentDescription = "戻る"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MadoiroIcons.BackArrowIcon,
                            contentDescription = null,
                            tint = bodyInk,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    val titleText = when (subScreen) {
                        SettingsSubScreen.ROOT -> "設定"
                        SettingsSubScreen.FAVORITES_MANAGER -> "お気に入り管理"
                        SettingsSubScreen.HIDDEN_APPS -> "非表示アプリ"
                    }
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Medium,
                        color = bodyInk,
                    )
                }

                AnimatedContent(
                    targetState = subScreen,
                    transitionSpec = {
                        if (!animationsEnabled) {
                            androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                        } else if (targetState != SettingsSubScreen.ROOT) {
                            (slideInHorizontally(tween(200, easing = MadoiroMotionEasing)) { it / 6 } +
                                fadeIn(tween(200, easing = MadoiroMotionEasing))) togetherWith
                                fadeOut(tween(150, easing = MadoiroMotionEasing))
                        } else {
                            fadeIn(tween(200, easing = MadoiroMotionEasing)) togetherWith
                                (slideOutHorizontally(tween(180, easing = MadoiroMotionEasing)) { it / 6 } +
                                    fadeOut(tween(180, easing = MadoiroMotionEasing)))
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    label = "settings_subscreen",
                ) { currentSubScreen ->
                    when (currentSubScreen) {
                        SettingsSubScreen.ROOT -> {
                            SettingsRootContent(
                                palette = palette,
                                formattedTime = formattedTime,
                                appearanceSettings = appearanceSettings,
                                contextSettings = contextSettings,
                                favoriteApps = favoriteApps,
                                hiddenApps = hiddenApps,
                                probeResult = probeResult,
                                iconCacheMetrics = iconCacheMetrics,
                                isDebug = isDebug,
                                maxFavorites = maxFavorites,
                                onSelectSubScreen = onSelectSubScreen,
                                onSelectSceneMode = onSelectSceneMode,
                                onSelectLightIntensity = onSelectLightIntensity,
                                onSelectLightMotion = onSelectLightMotion,
                                onSelectLightColorMode = onSelectLightColorMode,
                                onSelectAmbientClockEmphasis = onSelectAmbientClockEmphasis,
                                onSelectWallpaperBrightness = onSelectWallpaperBrightness,
                                onSelectWallpaperOverlayOpacity = onSelectWallpaperOverlayOpacity,
                                onSelectBackgroundStyle = onSelectBackgroundStyle,
                                onSelectAccentPreference = onSelectAccentPreference,
                                onSelectMonochromeIcons = onSelectMonochromeIcons,
                                onEnterAmbientPreview = onEnterAmbientPreview,
                                onSelectWeatherLocationMode = onSelectWeatherLocationMode,
                                onSelectFixedCityId = onSelectFixedCityId,
                                onSaveCustomCity = onSaveCustomCity,
                                onSelectSwipeDownAction = onSelectSwipeDownAction,
                                onSelectDrawerViewMode = onSelectDrawerViewMode,
                                onSelectHomeFavoritesViewMode = onSelectHomeFavoritesViewMode,
                                onSelectOrientationLock = onSelectOrientationLock,
                                onRequestDefaultHome = onRequestDefaultHome,
                                onOpenHomeSettings = onOpenHomeSettings,
                                onRefreshProbe = onRefreshProbe,
                                onLaunchSampleApp = onLaunchSampleApp,
                                onOpenSafeMode = onOpenSafeMode,
                                onTriggerTestCrash = onTriggerTestCrash,
                            )
                        }

                        SettingsSubScreen.FAVORITES_MANAGER -> {
                            FavoritesManagerScreen(
                                palette = palette,
                                favoriteApps = favoriteApps,
                                monochromeIcons = appearanceSettings.monochromeIcons,
                                iconCache = iconCache,
                                iconLoader = iconLoader,
                                onOpenFavoritesPicker = onOpenFavoritesPicker,
                                onReorderFavorites = onReorderFavorites,
                                onToggleFavorite = onToggleFavorite,
                                maxFavorites = maxFavorites,
                                homeFavoritesViewMode = appearanceSettings.homeFavoritesViewMode,
                                onSelectHomeFavoritesViewMode = onSelectHomeFavoritesViewMode,
                            )
                        }

                        SettingsSubScreen.HIDDEN_APPS -> {
                            HiddenAppsScreen(
                                palette = palette,
                                hiddenApps = hiddenApps,
                                onUnhideApp = onUnhideApp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRootContent(
    palette: ResolvedScenePalette,
    formattedTime: String,
    appearanceSettings: AppearanceSettings,
    contextSettings: ContextSettings,
    favoriteApps: List<AppEntry>,
    hiddenApps: List<AppEntry>,
    probeResult: QueriesProbeResult,
    iconCacheMetrics: IconCacheMetrics?,
    isDebug: Boolean,
    maxFavorites: Int,
    onSelectSubScreen: (SettingsSubScreen) -> Unit,
    onSelectSceneMode: (SceneMode) -> Unit,
    onSelectLightIntensity: (LightIntensity) -> Unit,
    onSelectLightMotion: (LightMotion) -> Unit,
    onSelectLightColorMode: (LightColorMode) -> Unit,
    onSelectAmbientClockEmphasis: (Boolean) -> Unit,
    onSelectWallpaperBrightness: (Float) -> Unit,
    onSelectWallpaperOverlayOpacity: (Float) -> Unit,
    onSelectBackgroundStyle: (BackgroundStyle) -> Unit,
    onSelectAccentPreference: (AccentPreference) -> Unit,
    onSelectMonochromeIcons: (Boolean) -> Unit,
    onEnterAmbientPreview: () -> Unit,
    onSelectWeatherLocationMode: (WeatherLocationMode) -> Unit,
    onSelectFixedCityId: (String) -> Unit,
    onSaveCustomCity: (String, Double, Double) -> Unit,
    onSelectSwipeDownAction: (SwipeDownAction) -> Unit,
    onSelectDrawerViewMode: (DrawerViewMode) -> Unit,
    onSelectHomeFavoritesViewMode: (HomeFavoritesViewMode) -> Unit,
    onSelectOrientationLock: (OrientationLockMode) -> Unit,
    onRequestDefaultHome: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onRefreshProbe: () -> Unit,
    onLaunchSampleApp: (LaunchableAppSample, Rect?) -> Unit,
    onOpenSafeMode: () -> Unit,
    onTriggerTestCrash: () -> Unit,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val onAccent = Color(palette.onAccentArgb)

    var customCityEditorOpen by rememberSaveable(contextSettings.fixedCityId) {
        mutableStateOf(contextSettings.fixedCityId == ContextSettings.CUSTOM_CITY_ID)
    }
    var customCityName by rememberSaveable(contextSettings.customCityName) {
        mutableStateOf(contextSettings.customCityName.orEmpty())
    }
    var customLatText by rememberSaveable(contextSettings.customLatitude) {
        mutableStateOf(contextSettings.customLatitude?.toString().orEmpty())
    }
    var customLonText by rememberSaveable(contextSettings.customLongitude) {
        mutableStateOf(contextSettings.customLongitude?.toString().orEmpty())
    }
    var customCityError by remember { mutableStateOf<String?>(null) }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = bodyInk,
        unfocusedTextColor = bodyInk,
        focusedBorderColor = accent,
        unfocusedBorderColor = secondaryInk.copy(alpha = 0.38f),
        focusedLabelColor = accent,
        unfocusedLabelColor = secondaryInk,
        cursorColor = accent,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. 見た目
        SettingsSectionCard(palette = palette, title = "見た目") {
            Text(
                text = "現在の窓色: ${sceneDisplayName(palette.activeScene)}（$formattedTime）",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryInk,
            )

            SettingsChipGroup(
                title = "場面",
                palette = palette,
                options = listOf(
                    SceneMode.AUTO to "自動",
                    SceneMode.DAWN to "夜明け",
                    SceneMode.MORNING to "朝",
                    SceneMode.DAY to "昼",
                    SceneMode.EVENING to "夕",
                    SceneMode.NIGHT to "夜",
                ),
                selected = appearanceSettings.sceneMode,
                onSelect = onSelectSceneMode,
            )

            SettingsChipGroup(
                title = "光の強さ",
                palette = palette,
                options = listOf(
                    LightIntensity.WEAK to "弱",
                    LightIntensity.MEDIUM to "中",
                    LightIntensity.STRONG to "強",
                ),
                selected = appearanceSettings.lightIntensity,
                onSelect = onSelectLightIntensity,
            )

            SettingsChipGroup(
                title = "光の動き",
                palette = palette,
                options = listOf(
                    LightMotion.DRIFT to "漂う",
                    LightMotion.STATIC to "静止",
                    LightMotion.OFF to "なし",
                ),
                selected = appearanceSettings.lightMotion,
                onSelect = onSelectLightMotion,
            )

            SettingsChipGroup(
                title = "光の色",
                palette = palette,
                options = LIGHT_COLOR_MODE_OPTIONS,
                selected = appearanceSettings.lightColorMode,
                onSelect = onSelectLightColorMode,
            )

            SettingsChipGroup(
                title = "背景スタイル",
                palette = palette,
                options = listOf(
                    BackgroundStyle.BEPPU_BAY to "窓表示",
                    BackgroundStyle.WALLPAPER_PHOTO to "端末の壁紙写真",
                ),
                selected = appearanceSettings.backgroundStyle,
                onSelect = onSelectBackgroundStyle,
            )

            WallpaperAdjustmentControls(
                palette = palette,
                settings = appearanceSettings,
                onSelectWallpaperBrightness = onSelectWallpaperBrightness,
                onSelectWallpaperOverlayOpacity = onSelectWallpaperOverlayOpacity,
            )

            SettingsChipGroup(
                title = "アクセント",
                palette = palette,
                options = listOf(
                    AccentPreference.AUTO_WALLPAPER to "自動",
                    AccentPreference.MORNING to "朝",
                    AccentPreference.SEA to "海",
                    AccentPreference.EVENING to "夕",
                ),
                selected = appearanceSettings.accentPreference,
                onSelect = onSelectAccentPreference,
            )

            SettingsChipGroup(
                title = "アンビエント時の時計・日付",
                palette = palette,
                options = AMBIENT_CLOCK_EMPHASIS_OPTIONS,
                selected = appearanceSettings.ambientClockEmphasis,
                onSelect = onSelectAmbientClockEmphasis,
            )

            SettingsChipGroup(
                title = "外部アイコンのモノクロ統一",
                palette = palette,
                options = listOf(
                    false to "オフ",
                    true to "オン",
                ),
                selected = appearanceSettings.monochromeIcons,
                onSelect = onSelectMonochromeIcons,
            )

            SettingsChipGroup(
                title = "ホームお気に入り表示",
                palette = palette,
                options = listOf(
                    HomeFavoritesViewMode.LIST to "名前付き",
                    HomeFavoritesViewMode.ICON_ONLY to "アイコンのみ",
                ),
                selected = appearanceSettings.homeFavoritesViewMode,
                onSelect = onSelectHomeFavoritesViewMode,
            )

            SettingsChipGroup(
                title = "画面の向き",
                palette = palette,
                options = listOf(
                    OrientationLockMode.AUTO to "自動",
                    OrientationLockMode.PORTRAIT to "縦固定",
                    OrientationLockMode.LANDSCAPE to "横固定",
                ),
                selected = appearanceSettings.orientationLock,
                onSelect = onSelectOrientationLock,
            )

            Button(
                onClick = onEnterAmbientPreview,
                shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onAccent,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = MadoiroIcons.AmbientMoonIcon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "アンビエント表示を今すぐ試す",
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // 2. 天気
        SettingsSectionCard(palette = palette, title = "天気") {
            SettingsChipGroup(
                title = "天気の位置",
                palette = palette,
                options = listOf(
                    WeatherLocationMode.FIXED_CITY to "固定都市",
                    WeatherLocationMode.CURRENT_LOCATION to "現在地（おおよそ）",
                ),
                selected = contextSettings.weatherLocationMode,
                onSelect = onSelectWeatherLocationMode,
            )

            if (contextSettings.weatherLocationMode == WeatherLocationMode.FIXED_CITY) {
                val cityOptions = remember {
                    FixedCityPresets.ALL.map { it.id to it.nameJa } +
                        (ContextSettings.CUSTOM_CITY_ID to "カスタム")
                }
                SettingsChipGroup(
                    title = "固定都市",
                    palette = palette,
                    options = cityOptions,
                    selected = if (customCityEditorOpen) ContextSettings.CUSTOM_CITY_ID else contextSettings.fixedCityId,
                    onSelect = { id ->
                        if (id == ContextSettings.CUSTOM_CITY_ID) {
                            customCityEditorOpen = true
                            val hasSavedCustomCity = contextSettings.customCityName != null &&
                                contextSettings.customLatitude != null &&
                                contextSettings.customLongitude != null
                            if (hasSavedCustomCity) {
                                onSelectFixedCityId(id)
                            }
                        } else {
                            customCityEditorOpen = false
                            customCityError = null
                            onSelectFixedCityId(id)
                        }
                    },
                )

                if (customCityEditorOpen || contextSettings.fixedCityId == ContextSettings.CUSTOM_CITY_ID) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = secondaryInk.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = customCityName,
                            onValueChange = {
                                customCityName = it
                                customCityError = null
                            },
                            label = { Text("都市名") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = customLatText,
                            onValueChange = {
                                customLatText = it
                                customCityError = null
                            },
                            label = { Text("緯度 (-90〜90)") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = customLonText,
                            onValueChange = {
                                customLonText = it
                                customCityError = null
                            },
                            label = { Text("経度 (-180〜180)") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (customCityError != null) {
                            Text(
                                text = customCityError!!,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = bodyInk,
                            )
                        }
                        Button(
                            onClick = {
                                val cleanName = customCityName.trim()
                                val lat = customLatText.trim().toDoubleOrNull()
                                val lon = customLonText.trim().toDoubleOrNull()
                                when {
                                    cleanName.isEmpty() -> {
                                        customCityError = "都市名を入力してください"
                                    }
                                    lat == null || !lat.isFinite() || lat !in -90.0..90.0 -> {
                                        customCityError = "緯度は -90〜90 の数値で入力してください"
                                    }
                                    lon == null || !lon.isFinite() || lon !in -180.0..180.0 -> {
                                        customCityError = "経度は -180〜180 の数値で入力してください"
                                    }
                                    else -> {
                                        customCityError = null
                                        onSaveCustomCity(cleanName, lat, lon)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = onAccent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Text(text = "カスタム都市を保存", fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = "Weather data by Open-Meteo.com (CC BY 4.0)",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryInk,
                )
            }
        }

        // 3. ジェスチャー・ドロワー
        SettingsSectionCard(palette = palette, title = "ジェスチャー・ドロワー") {
            SettingsChipGroup(
                title = "下スワイプ動作",
                palette = palette,
                options = listOf(
                    SwipeDownAction.NEXT_STEP_DETAIL to "詳細シート",
                    SwipeDownAction.SEARCH to "検索",
                    SwipeDownAction.DISABLED to "無効",
                ),
                selected = contextSettings.swipeDownAction,
                onSelect = onSelectSwipeDownAction,
            )

            SettingsChipGroup(
                title = "ドロワー表示形式",
                palette = palette,
                options = listOf(
                    DrawerViewMode.LIST to "リスト",
                    DrawerViewMode.GRID to "グリッド",
                ),
                selected = appearanceSettings.drawerViewMode,
                onSelect = onSelectDrawerViewMode,
            )
        }

        // 5. アプリ管理
        SettingsSectionCard(palette = palette, title = "アプリ管理") {
            OutlinedButton(
                onClick = { onSelectSubScreen(SettingsSubScreen.FAVORITES_MANAGER) },
                shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                border = BorderStroke(1.dp, accent),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    text = "お気に入り管理（${favoriteApps.size}/$maxFavorites）",
                    fontWeight = FontWeight.Medium,
                )
            }
            OutlinedButton(
                onClick = { onSelectSubScreen(SettingsSubScreen.HIDDEN_APPS) },
                shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.35f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = bodyInk),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    text = "非表示アプリ管理（${hiddenApps.size} 件）",
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // 6. ホーム設定・診断・ライセンス
        SettingsSectionCard(palette = palette, title = "ホーム設定・診断・ライセンス") {
            val homeStatus = probeResult.homeRoleStatus
            val resolvedPackageText = homeStatus.currentDefaultPackage ?: "未設定（システム選択）"
            Text(
                text = if (homeStatus.isDefaultHome) {
                    "現在のホーム: Madoiro（有効）"
                } else {
                    "現在のホーム: $resolvedPackageText"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryInk,
            )
            if (homeStatus.isDefaultHome) {
                OutlinedButton(
                    onClick = onOpenHomeSettings,
                    shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                    border = BorderStroke(1.dp, accent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(text = "標準ホームアプリへ戻す（設定を開く）", fontWeight = FontWeight.Medium)
                }
            } else {
                Button(
                    onClick = onRequestDefaultHome,
                    shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = onAccent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(text = "Madoiro をホームに設定する", fontWeight = FontWeight.Medium)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = secondaryInk.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Step 0 <queries> 実測診断",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = bodyInk,
                )
                SettingsDiagnosticRow("API レベル", "API ${probeResult.apiLevel}", bodyInk, secondaryInk)
                SettingsDiagnosticRow("QUERY_ALL_PACKAGES", "なし（<queries> のみ）", bodyInk, secondaryInk)
                SettingsDiagnosticRow(
                    "外部ランチャー対象",
                    "${probeResult.externalLauncherActivities} 件（総計 ${probeResult.totalLauncherActivities} 件）",
                    bodyInk,
                    secondaryInk,
                )
                SettingsDiagnosticRow(
                    "自身を外部一覧から除外",
                    if (probeResult.selfExcludedFromExternal) "はい（除外済み）" else "いいえ",
                    bodyInk,
                    secondaryInk,
                )
                SettingsDiagnosticRow(
                    "getLaunchIntentForPackage 解決数",
                    "${probeResult.launchIntentResolvedCount} 件",
                    bodyInk,
                    secondaryInk,
                )
                SettingsDiagnosticRow(
                    "ACTION_DELETE 解決可否",
                    if (probeResult.deleteIntentResolvable) "解決可能" else "解決不可",
                    bodyInk,
                    secondaryInk,
                )
            }

            OutlinedButton(
                onClick = onRefreshProbe,
                shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.35f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = bodyInk),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(text = "再計測", fontWeight = FontWeight.Normal)
            }

            if (probeResult.sampleApps.isNotEmpty()) {
                Text(
                    text = "起動確認サンプル（タップで起動）",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = bodyInk,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    probeResult.sampleApps.forEach { sample ->
                        var itemBounds by remember { mutableStateOf<Rect?>(null) }
                        OutlinedButton(
                            onClick = { onLaunchSampleApp(sample, itemBounds) },
                            shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                            border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.28f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = bodyInk),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .onGloballyPositioned { coords ->
                                    val b = coords.boundsInRoot()
                                    itemBounds = Rect(
                                        b.left.roundToInt(),
                                        b.top.roundToInt(),
                                        b.right.roundToInt(),
                                        b.bottom.roundToInt(),
                                    )
                                },
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = sample.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = bodyInk,
                                )
                                Text(
                                    text = sample.appKey.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = secondaryInk,
                                )
                            }
                        }
                    }
                }
            }

            if (iconCacheMetrics != null) {
                val hitPct = String.format(Locale.US, "%.1f%%", iconCacheMetrics.hitRate * 100f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = secondaryInk.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "アイコンキャッシュ計測",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = bodyInk,
                    )
                    SettingsDiagnosticRow(
                        "ヒット率",
                        "$hitPct (${iconCacheMetrics.hits}/${iconCacheMetrics.hits + iconCacheMetrics.misses})",
                        bodyInk,
                        secondaryInk,
                    )
                    SettingsDiagnosticRow(
                        "使用容量",
                        "${iconCacheMetrics.usedKb} / ${iconCacheMetrics.maxKb} KB",
                        bodyInk,
                        secondaryInk,
                    )
                    SettingsDiagnosticRow(
                        "退避回数",
                        "${iconCacheMetrics.evictions} 回",
                        bodyInk,
                        secondaryInk,
                    )
                    SettingsDiagnosticRow(
                        "読込遅延 P50 / P95",
                        "${iconCacheMetrics.loadP50Ms} ms / ${iconCacheMetrics.loadP95Ms} ms",
                        bodyInk,
                        secondaryInk,
                    )
                }
            }

            if (isDebug) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = MadoiroIcons.ShieldIcon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "デバッグ用 セーフモード検証",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = bodyInk,
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenSafeMode,
                        shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                        border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = bodyInk),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(text = "セーフモード画面を開く", fontWeight = FontWeight.Normal)
                    }
                    OutlinedButton(
                        onClick = onTriggerTestCrash,
                        shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                        border = BorderStroke(1.dp, accent),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(text = "テスト用クラッシュを発生させる", fontWeight = FontWeight.Normal)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = secondaryInk.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Madoiro（窓色） · GNU GPL v3.0",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = bodyInk,
                )
                Text(
                    text = "Open-Meteo Weather API (CC BY 4.0)",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryInk,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SettingsSectionCard(
    palette: ResolvedScenePalette,
    title: String,
    content: @Composable () -> Unit,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val cardBg = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)

    Surface(
        shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
        color = cardBg,
        border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = bodyInk,
            )
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> SettingsChipGroup(
    title: String,
    palette: ResolvedScenePalette,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = bodyInk,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(value) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) accent else secondaryInk.copy(alpha = 0.28f),
                    ),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.Transparent,
                        labelColor = bodyInk,
                        selectedContainerColor = accent.copy(alpha = 0.16f),
                        selectedLabelColor = bodyInk,
                    ),
                    label = {
                        Text(
                            text = if (isSelected) "✓ $label" else label,
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SettingsDiagnosticRow(
    label: String,
    value: String,
    bodyInk: Color,
    secondaryInk: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = secondaryInk,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = bodyInk,
        )
    }
}

private fun sceneDisplayName(scene: TimeScene): String = when (scene) {
    TimeScene.DAWN -> "夜明け"
    TimeScene.MORNING -> "朝"
    TimeScene.DAY -> "昼"
    TimeScene.EVENING -> "夕"
    TimeScene.NIGHT -> "夜"
}
