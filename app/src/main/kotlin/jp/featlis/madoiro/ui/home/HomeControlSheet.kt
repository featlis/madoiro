package jp.featlis.madoiro.ui.home

import android.graphics.Rect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.data.icon.IconCacheMetrics
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.AccentPreference
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.ContextSettings
import jp.featlis.madoiro.domain.model.FixedCityPresets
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
import jp.featlis.madoiro.ui.theme.MadoiroIcons
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import java.util.Locale
import kotlin.math.roundToInt

enum class HomeControlTab {
    APPEARANCE,
    DIAGNOSTICS,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeControlSheet(
    palette: ResolvedScenePalette,
    formattedTime: String,
    appearanceSettings: AppearanceSettings,
    probeResult: QueriesProbeResult,
    isDebug: Boolean,
    initialTab: HomeControlTab,
    openedFromFavoritesGuide: Boolean,
    onDismiss: () -> Unit,
    onSelectSceneMode: (SceneMode) -> Unit,
    onSelectLightIntensity: (LightIntensity) -> Unit,
    onSelectLightMotion: (LightMotion) -> Unit,
    onSelectBackgroundStyle: (BackgroundStyle) -> Unit,
    onSelectAccentPreference: (AccentPreference) -> Unit,
    onSelectLightColorMode: (LightColorMode) -> Unit = {},
    onSelectAmbientClockEmphasis: (Boolean) -> Unit = {},
    onSelectWallpaperBrightness: (Float) -> Unit = {},
    onSelectWallpaperOverlayOpacity: (Float) -> Unit = {},
    onEnterAmbientPreview: () -> Unit,
    onRequestDefaultHome: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onRefreshProbe: () -> Unit,
    onLaunchSampleApp: (LaunchableAppSample, Rect?) -> Unit,
    onOpenSafeMode: () -> Unit,
    onTriggerTestCrash: () -> Unit,
    onSelectMonochromeIcons: (Boolean) -> Unit = {},
    iconCacheMetrics: IconCacheMetrics? = null,
    hiddenApps: List<AppEntry> = emptyList(),
    onUnhideApp: (AppKey) -> Unit = {},
    contextSettings: ContextSettings = ContextSettings(),
    onSelectSwipeDownAction: (SwipeDownAction) -> Unit = {},
    onSelectWeatherLocationMode: (WeatherLocationMode) -> Unit = {},
    onSelectFixedCityId: (String) -> Unit = {},
    onSelectOrientationLock: (OrientationLockMode) -> Unit = {},
    onOpenSettings: (() -> Unit)? = null,
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }

    val cardBg = Color(palette.cardSurfaceArgb)
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetBgInteraction = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
    ) {
        val maxSheetHeight = maxHeight * 0.88f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        val sheetShape = RoundedCornerShape(
            topStart = MadoiroShapeTokens.OuterCorner,
            topEnd = MadoiroShapeTokens.OuterCorner,
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .heightIn(max = maxSheetHeight)
                .background(color = cardBg, shape = sheetShape)
                .border(
                    width = 1.dp,
                    color = secondaryInk.copy(alpha = 0.18f),
                    shape = sheetShape,
                ),
        ) {
            // Sibling behind Column absorbs empty-area taps without merging Column/scroll semantics.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = sheetBgInteraction,
                        indication = null,
                        onClick = {},
                    ),
            )
            CompositionLocalProvider(LocalContentColor provides bodyInk) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp),
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        BottomSheetDefaults.DragHandle(color = secondaryInk.copy(alpha = 0.4f))
                    }
                    TabRow(
                        selectedTabIndex = selectedTab.ordinal,
                        containerColor = cardBg,
                        contentColor = accent,
                    ) {
                        Tab(
                            selected = selectedTab == HomeControlTab.APPEARANCE,
                            onClick = { selectedTab = HomeControlTab.APPEARANCE },
                            modifier = Modifier.heightIn(min = 48.dp),
                            text = {
                                Text(
                                    text = "見た目（Step 1）",
                                    fontWeight = FontWeight.Medium,
                                    color = if (selectedTab == HomeControlTab.APPEARANCE) accent else secondaryInk,
                                )
                            },
                        )
                        Tab(
                            selected = selectedTab == HomeControlTab.DIAGNOSTICS,
                            onClick = { selectedTab = HomeControlTab.DIAGNOSTICS },
                            modifier = Modifier.heightIn(min = 48.dp),
                            text = {
                                Text(
                                    text = "ホーム設定・Step 0 診断",
                                    fontWeight = FontWeight.Medium,
                                    color = if (selectedTab == HomeControlTab.DIAGNOSTICS) accent else secondaryInk,
                                )
                            },
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        when (selectedTab) {
                            HomeControlTab.APPEARANCE -> {
                                AppearanceTabContent(
                                    palette = palette,
                                    formattedTime = formattedTime,
                                    settings = appearanceSettings,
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
                                    onOpenSettings = if (onOpenSettings != null) {
                                        {
                                            onDismiss()
                                            onOpenSettings()
                                        }
                                    } else {
                                        null
                                    },
                                    contextSettings = contextSettings,
                                    onSelectSwipeDownAction = onSelectSwipeDownAction,
                                    onSelectWeatherLocationMode = onSelectWeatherLocationMode,
                                    onSelectFixedCityId = onSelectFixedCityId,
                                    onSelectOrientationLock = onSelectOrientationLock,
                                )
                            }

                            HomeControlTab.DIAGNOSTICS -> {
                                DiagnosticsTabContent(
                                    palette = palette,
                                    probeResult = probeResult,
                                    isDebug = isDebug,
                                    openedFromFavoritesGuide = openedFromFavoritesGuide,
                                    iconCacheMetrics = iconCacheMetrics,
                                    hiddenApps = hiddenApps,
                                    onUnhideApp = onUnhideApp,
                                    onRequestDefaultHome = onRequestDefaultHome,
                                    onOpenHomeSettings = onOpenHomeSettings,
                                    onRefreshProbe = onRefreshProbe,
                                    onLaunchSampleApp = onLaunchSampleApp,
                                    onOpenSafeMode = onOpenSafeMode,
                                    onTriggerTestCrash = onTriggerTestCrash,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceTabContent(
    palette: ResolvedScenePalette,
    formattedTime: String,
    settings: AppearanceSettings,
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
    onOpenSettings: (() -> Unit)?,
    contextSettings: ContextSettings,
    onSelectSwipeDownAction: (SwipeDownAction) -> Unit,
    onSelectWeatherLocationMode: (WeatherLocationMode) -> Unit,
    onSelectFixedCityId: (String) -> Unit,
    onSelectOrientationLock: (OrientationLockMode) -> Unit,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val onAccent = Color(palette.onAccentArgb)

    val sceneLabel = sceneDisplayName(palette.activeScene)
    val polarityLabel = if (palette.isLight) "明るい背景（濃い文字）" else "暗い背景（明るい文字）"
    val scrimPercent = String.format(Locale.US, "%.0f%%", palette.scrimAlpha * 100f)
    val blendSummary = if (palette.blendFraction > 0.001f && palette.blendFromScene != palette.blendToScene) {
        "${sceneDisplayName(palette.blendFromScene)} → ${sceneDisplayName(palette.blendToScene)} (${(palette.blendFraction * 100f).roundToInt()}%)"
    } else {
        "安定時間帯"
    }

    Surface(
        shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
        color = secondaryInk.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = MadoiroIcons.WindowIcon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "現在の窓色: $sceneLabel（$formattedTime）",
                    style = MaterialTheme.typography.titleSmall,
                    color = bodyInk,
                )
            }
            Text(
                text = "移り変わり: $blendSummary · 極性: $polarityLabel · 保護スクリム: $scrimPercent",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryInk,
            )
        }
    }

    OptionChipGroup(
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
        selected = settings.sceneMode,
        onSelect = onSelectSceneMode,
    )

    OptionChipGroup(
        title = "光の強さ",
        palette = palette,
        options = listOf(
            LightIntensity.WEAK to "弱",
            LightIntensity.MEDIUM to "中",
            LightIntensity.STRONG to "強",
        ),
        selected = settings.lightIntensity,
        onSelect = onSelectLightIntensity,
    )

    OptionChipGroup(
        title = "光の動き",
        palette = palette,
        options = listOf(
            LightMotion.DRIFT to "漂う",
            LightMotion.STATIC to "静止",
            LightMotion.OFF to "なし",
        ),
        selected = settings.lightMotion,
        onSelect = onSelectLightMotion,
    )

    OptionChipGroup(
        title = "光の色",
        palette = palette,
        options = LIGHT_COLOR_MODE_OPTIONS,
        selected = settings.lightColorMode,
        onSelect = onSelectLightColorMode,
    )

    OptionChipGroup(
        title = "背景スタイル",
        palette = palette,
        options = listOf(
            BackgroundStyle.BEPPU_BAY to "窓表示",
            BackgroundStyle.WALLPAPER_PHOTO to "端末の壁紙写真",
        ),
        selected = settings.backgroundStyle,
        onSelect = onSelectBackgroundStyle,
    )

    WallpaperAdjustmentControls(
        palette = palette,
        settings = settings,
        onSelectWallpaperBrightness = onSelectWallpaperBrightness,
        onSelectWallpaperOverlayOpacity = onSelectWallpaperOverlayOpacity,
    )

    OptionChipGroup(
        title = "アクセント",
        palette = palette,
        options = listOf(
            AccentPreference.AUTO_WALLPAPER to "自動",
            AccentPreference.MORNING to "朝",
            AccentPreference.SEA to "海",
            AccentPreference.EVENING to "夕",
        ),
        selected = settings.accentPreference,
        onSelect = onSelectAccentPreference,
    )

    OptionChipGroup(
        title = "アンビエント時の時計・日付",
        palette = palette,
        options = AMBIENT_CLOCK_EMPHASIS_OPTIONS,
        selected = settings.ambientClockEmphasis,
        onSelect = onSelectAmbientClockEmphasis,
    )

    OptionChipGroup(
        title = "外部アイコンのモノクロ統一",
        palette = palette,
        options = listOf(
            false to "オフ",
            true to "オン",
        ),
        selected = settings.monochromeIcons,
        onSelect = onSelectMonochromeIcons,
    )

    OptionChipGroup(
        title = "画面の向き",
        palette = palette,
        options = listOf(
            OrientationLockMode.AUTO to "自動",
            OrientationLockMode.PORTRAIT to "縦固定",
            OrientationLockMode.LANDSCAPE to "横固定",
        ),
        selected = settings.orientationLock,
        onSelect = onSelectOrientationLock,
    )

    Button(
        onClick = onEnterAmbientPreview,
        shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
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

    if (onOpenSettings != null) {
        OutlinedButton(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
            border = BorderStroke(1.dp, accent),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(
                text = "すべての設定を開く",
                fontWeight = FontWeight.Medium,
            )
        }
    }

    OptionChipGroup(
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

    OptionChipGroup(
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
        OptionChipGroup(
            title = "天気の対象都市",
            palette = palette,
            options = FixedCityPresets.ALL.map { it.id to it.nameJa },
            selected = contextSettings.fixedCityId,
            onSelect = onSelectFixedCityId,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> OptionChipGroup(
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
private fun DiagnosticsTabContent(
    palette: ResolvedScenePalette,
    probeResult: QueriesProbeResult,
    isDebug: Boolean,
    openedFromFavoritesGuide: Boolean,
    onRequestDefaultHome: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onRefreshProbe: () -> Unit,
    onLaunchSampleApp: (LaunchableAppSample, Rect?) -> Unit,
    onOpenSafeMode: () -> Unit,
    onTriggerTestCrash: () -> Unit,
    iconCacheMetrics: IconCacheMetrics? = null,
    hiddenApps: List<AppEntry> = emptyList(),
    onUnhideApp: (AppKey) -> Unit = {},
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val onAccent = Color(palette.onAccentArgb)

    if (openedFromFavoritesGuide) {
        Surface(
            shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
            color = accent.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "お気に入りはホームの「アプリを選ぶ」または設定の「アプリ管理」からいつでも登録・並び替えできます。下の起動確認サンプルから起動動作もテストできます。",
                style = MaterialTheme.typography.bodySmall,
                color = bodyInk,
                modifier = Modifier.padding(12.dp),
            )
        }
    }

    val homeStatus = probeResult.homeRoleStatus
    val resolvedPackageText = homeStatus.currentDefaultPackage ?: "未設定（システム選択）"

    Surface(
        shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
        color = secondaryInk.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "標準ホームアプリの状態",
                style = MaterialTheme.typography.titleMedium,
                color = bodyInk,
            )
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
                    shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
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
                    shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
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
        }
    }

    Surface(
        shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
        color = secondaryInk.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Step 0 <queries> 実測診断",
                style = MaterialTheme.typography.titleMedium,
                color = bodyInk,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(secondaryInk.copy(alpha = 0.08f), RoundedCornerShape(MadoiroShapeTokens.TileCorner))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DiagnosticRow("API レベル", "API ${probeResult.apiLevel}", bodyInk, secondaryInk)
                DiagnosticRow("QUERY_ALL_PACKAGES", "なし（<queries> のみ）", bodyInk, secondaryInk)
                DiagnosticRow(
                    "外部ランチャー対象",
                    "${probeResult.externalLauncherActivities} 件（総計 ${probeResult.totalLauncherActivities} 件）",
                    bodyInk,
                    secondaryInk,
                )
                DiagnosticRow(
                    "自身を外部一覧から除外",
                    if (probeResult.selfExcludedFromExternal) "はい（除外済み）" else "いいえ",
                    bodyInk,
                    secondaryInk,
                )
                DiagnosticRow(
                    "getLaunchIntentForPackage 解決数",
                    "${probeResult.launchIntentResolvedCount} 件",
                    bodyInk,
                    secondaryInk,
                )
                DiagnosticRow(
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
                Text(text = "再計測")
            }

            Text(
                text = "起動確認サンプル（最大 5 件・タップで起動）",
                style = MaterialTheme.typography.labelLarge,
                color = bodyInk,
            )
            if (probeResult.sampleApps.isEmpty()) {
                Text(
                    text = "検出された外部アプリはありません。",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryInk,
                )
            } else {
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
        }
    }

    if (iconCacheMetrics != null) {
        Surface(
            shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
            color = secondaryInk.copy(alpha = 0.06f),
            border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.22f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "アイコンキャッシュ計測",
                    style = MaterialTheme.typography.titleMedium,
                    color = bodyInk,
                )
                val hitPct = String.format(Locale.US, "%.1f%%", iconCacheMetrics.hitRate * 100f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(secondaryInk.copy(alpha = 0.08f), RoundedCornerShape(MadoiroShapeTokens.TileCorner))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DiagnosticRow("ヒット率", "$hitPct (${iconCacheMetrics.hits}/${iconCacheMetrics.hits + iconCacheMetrics.misses})", bodyInk, secondaryInk)
                    DiagnosticRow("使用容量", "${iconCacheMetrics.usedKb} / ${iconCacheMetrics.maxKb} KB", bodyInk, secondaryInk)
                    DiagnosticRow("退避回数", "${iconCacheMetrics.evictions} 回", bodyInk, secondaryInk)
                    DiagnosticRow("読込遅延 P50 / P95", "${iconCacheMetrics.loadP50Ms} ms / ${iconCacheMetrics.loadP95Ms} ms", bodyInk, secondaryInk)
                }
            }
        }
    }

    if (hiddenApps.isNotEmpty()) {
        Surface(
            shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
            color = secondaryInk.copy(alpha = 0.06f),
            border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.22f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "非表示アプリ（${hiddenApps.size} 件）",
                    style = MaterialTheme.typography.titleMedium,
                    color = bodyInk,
                )
                hiddenApps.forEach { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = bodyInk,
                            )
                            Text(
                                text = app.appKey.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = secondaryInk,
                            )
                        }
                        OutlinedButton(
                            onClick = { onUnhideApp(app.appKey) },
                            shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                            border = BorderStroke(1.dp, accent),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(text = "再表示", fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }

    if (isDebug) {
        Surface(
            shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
            color = secondaryInk.copy(alpha = 0.06f),
            border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.22f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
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
                        style = MaterialTheme.typography.titleMedium,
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
                    Text(text = "セーフモード画面を開く")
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
                    Text(text = "テスト用クラッシュを発生させる")
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(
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
