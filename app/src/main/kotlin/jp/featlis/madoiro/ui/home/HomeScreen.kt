package jp.featlis.madoiro.ui.home

import android.graphics.Rect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import jp.featlis.madoiro.data.db.AppStateRepository
import jp.featlis.madoiro.data.haptics.MadoiroHaptics
import jp.featlis.madoiro.data.icon.AppIconCache
import jp.featlis.madoiro.data.icon.AppIconLoader
import jp.featlis.madoiro.data.icon.IconCacheMetrics
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.context.NextStepRuleEngine
import jp.featlis.madoiro.domain.home.FavoritesCapacityCalculator
import jp.featlis.madoiro.domain.model.AccentPreference
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppFilter
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.CalendarReadResult
import jp.featlis.madoiro.domain.model.ContextSettings
import jp.featlis.madoiro.domain.model.DrawerViewMode
import jp.featlis.madoiro.domain.model.HomeFavoritesViewMode
import jp.featlis.madoiro.domain.model.LaunchableAppSample
import jp.featlis.madoiro.domain.model.LightColorMode
import jp.featlis.madoiro.domain.model.LightIntensity
import jp.featlis.madoiro.domain.model.LightMotion
import jp.featlis.madoiro.domain.model.NextStepInfo
import jp.featlis.madoiro.domain.model.OrientationLockMode
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.model.SwipeDownAction
import jp.featlis.madoiro.domain.model.WeatherLocationMode
import jp.featlis.madoiro.domain.model.WeatherSnapshot
import jp.featlis.madoiro.domain.model.WmoWeatherCode
import jp.featlis.madoiro.domain.search.IndexBucketResolver
import jp.featlis.madoiro.ui.detail.NextStepDetailSheet
import jp.featlis.madoiro.ui.drawer.AlphabetIndexBar
import jp.featlis.madoiro.ui.drawer.AppActionBottomSheet
import jp.featlis.madoiro.ui.drawer.DrawerOverlay
import jp.featlis.madoiro.ui.drawer.FavoritesPickerSheet
import jp.featlis.madoiro.ui.light.BeppuBayBackdrop
import jp.featlis.madoiro.ui.light.DriftingLightOrbs
import jp.featlis.madoiro.ui.light.FluentSurfaceVariant
import jp.featlis.madoiro.ui.light.HomeLightPhases
import jp.featlis.madoiro.ui.light.HorizonLightRibbon
import jp.featlis.madoiro.ui.light.LightRippleIndication
import jp.featlis.madoiro.ui.light.MotionEnvironment
import jp.featlis.madoiro.ui.light.clockBacklightGlow
import jp.featlis.madoiro.ui.light.coloredGlowShadow
import jp.featlis.madoiro.ui.light.flowingLightBorder
import jp.featlis.madoiro.ui.light.fluentBehindSheetBlur
import jp.featlis.madoiro.ui.light.fluentSurface
import jp.featlis.madoiro.ui.light.rememberFluentBlurJankGuard
import jp.featlis.madoiro.ui.light.rememberHomeLightPhases
import jp.featlis.madoiro.ui.light.shouldRunHomeLightAnimation
import jp.featlis.madoiro.ui.onboarding.FirstLaunchHomeGuideOverlay
import jp.featlis.madoiro.ui.search.SearchOverlay
import jp.featlis.madoiro.ui.settings.SettingsScreen
import jp.featlis.madoiro.ui.settings.SettingsSubScreen
import jp.featlis.madoiro.ui.theme.MadoiroIcons
import jp.featlis.madoiro.ui.theme.MadoiroMotionEasing
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import jp.featlis.madoiro.ui.theme.MadoiroTheme
import jp.featlis.madoiro.ui.theme.MadoiroTypographyTokens
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Suppress("DEPRECATION")
private fun Modifier.hideBehindOverlayForAccessibility(active: Boolean): Modifier = semantics {
    if (active) {
        invisibleToUser()
    }
}

internal fun computeHasActiveOverlay(
    showDefaultHomeGuide: Boolean,
    showHideAppGuideDialog: Boolean,
    isDrawerOpen: Boolean,
    isSearchOpen: Boolean,
    isSettingsOpen: Boolean,
    isFavoritesPickerOpen: Boolean,
    isNextStepDetailOpen: Boolean,
    hasActionSheet: Boolean,
): Boolean = showDefaultHomeGuide ||
    showHideAppGuideDialog ||
    isDrawerOpen ||
    isSearchOpen ||
    isSettingsOpen ||
    isFavoritesPickerOpen ||
    isNextStepDetailOpen ||
    hasActionSheet

@Composable
fun HomeScreen(
    palette: ResolvedScenePalette,
    formattedTime: String,
    formattedDate: String,
    appearanceSettings: AppearanceSettings,
    probeResult: QueriesProbeResult,
    isDebug: Boolean,
    motionEnvironment: MotionEnvironment,
    ambientController: AmbientStateController,
    onSelectSceneMode: (SceneMode) -> Unit,
    onSelectLightIntensity: (LightIntensity) -> Unit,
    onSelectLightMotion: (LightMotion) -> Unit,
    onSelectBackgroundStyle: (BackgroundStyle) -> Unit,
    onSelectAccentPreference: (AccentPreference) -> Unit,
    onRequestDefaultHome: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onRefreshProbe: () -> Unit,
    onLaunchSampleApp: (LaunchableAppSample, Rect?) -> Unit,
    onOpenSafeMode: () -> Unit,
    onTriggerTestCrash: () -> Unit,
    modifier: Modifier = Modifier,
    onPrimaryFavoritesClick: (() -> Unit)? = null,
    onSearchBarClick: (() -> Unit)? = null,
    favoriteApps: List<AppEntry> = emptyList(),
    recentApps: List<AppEntry> = emptyList(),
    recentHighlightSlot0Trigger: Int = 0,
    onRecentSlot0BoundsChanged: (Rect?) -> Unit = {},
    allApps: List<AppEntry> = emptyList(),
    hiddenApps: List<AppEntry> = emptyList(),
    maxFavorites: Int = AppStateRepository.DEFAULT_MAX_FAVORITES,
    iconCache: AppIconCache? = null,
    iconLoader: AppIconLoader? = null,
    haptics: MadoiroHaptics? = null,
    iconCacheMetrics: IconCacheMetrics? = null,
    isDrawerOpen: Boolean = false,
    isSearchOpen: Boolean = false,
    isReorderMode: Boolean = false,
    isFavoritesPickerOpen: Boolean = false,
    actionSheetApp: AppEntry? = null,
    drawerFilter: AppFilter = AppFilter.ALL,
    drawerInitialBucket: String? = null,
    snackbarHostState: SnackbarHostState? = null,
    onOpenDrawer: (String?) -> Unit = {},
    onCloseDrawer: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onCloseSearch: () -> Unit = {},
    onOpenFavoritesPicker: () -> Unit = {},
    onCloseFavoritesPicker: () -> Unit = {},
    onSaveFavorites: (List<AppKey>) -> Unit = {},
    onLaunchApp: (AppEntry, Rect?) -> Unit = { _, _ -> },
    onLongPressApp: (AppEntry) -> Unit = {},
    onDismissActionSheet: () -> Unit = {},
    onToggleFavorite: (AppEntry) -> Unit = {},
    onEnterReorderMode: () -> Unit = {},
    onExitReorderMode: () -> Unit = {},
    onReorderFavorites: (List<AppKey>) -> Unit = {},
    onHideApp: (AppEntry) -> Unit = {},
    onUnhideApp: (AppKey) -> Unit = {},
    onOpenAppInfo: (AppEntry) -> Unit = {},
    onRequestUninstall: (AppEntry) -> Unit = {},
    onSelectDrawerViewMode: (DrawerViewMode) -> Unit = {},
    onSelectHomeFavoritesViewMode: (HomeFavoritesViewMode) -> Unit = {},
    onSelectDrawerFilter: (AppFilter) -> Unit = {},
    onSelectMonochromeIcons: (Boolean) -> Unit = {},
    onSelectOrientationLock: (OrientationLockMode) -> Unit = {},
    onSelectLightColorMode: (LightColorMode) -> Unit = {},
    onSelectAmbientClockEmphasis: (Boolean) -> Unit = {},
    onSelectWallpaperBrightness: (Float) -> Unit = {},
    onSelectWallpaperOverlayOpacity: (Float) -> Unit = {},
    contextSettings: ContextSettings = ContextSettings(),
    weatherSnapshot: WeatherSnapshot? = null,
    nextStepInfo: NextStepInfo? = null,
    nowMillis: Long = 0L,
    calendarResult: CalendarReadResult = CalendarReadResult.PermissionDenied,
    isNextStepDetailOpen: Boolean = false,
    isRefreshingWeather: Boolean = false,
    onOpenNextStepDetail: () -> Unit = {},
    onCloseNextStepDetail: () -> Unit = {},
    onRefreshWeather: () -> Unit = {},
    onRequestCalendarPermission: () -> Unit = {},
    onSelectSwipeDownAction: (SwipeDownAction) -> Unit = {},
    onSelectWeatherLocationMode: (WeatherLocationMode) -> Unit = {},
    onSelectFixedCityId: (String) -> Unit = {},
    zoneId: ZoneId = ZoneId.systemDefault(),
    isSettingsOpen: Boolean = false,
    settingsSubScreen: SettingsSubScreen = SettingsSubScreen.ROOT,
    onOpenSettings: () -> Unit = {},
    onCloseSettings: () -> Unit = {},
    onSelectSettingsSubScreen: (SettingsSubScreen) -> Unit = {},
    onSaveCustomCity: (String, Double, Double) -> Unit = { _, _, _ -> },
    showDefaultHomeGuide: Boolean = false,
    onSkipDefaultHomeGuide: () -> Unit = {},
    showHideAppGuideDialog: Boolean = false,
    onDismissHideAppGuideDialog: (Boolean) -> Unit = {},
) {
    val animationsEnabled = !motionEnvironment.isAnimatorDisabled
    val targetNonAmbientLight = if (ambientController.isAmbient) 0f else 1f
    val targetNonAmbientUi = if (ambientController.isAmbient) 0.16f else 1f

    val nonAmbientLightAlpha by animateFloatAsState(
        targetValue = targetNonAmbientLight,
        animationSpec = if (animationsEnabled) {
            tween(durationMillis = 220, easing = MadoiroMotionEasing)
        } else {
            snap()
        },
        label = "non_ambient_light_alpha",
    )
    val nonAmbientUiAlpha by animateFloatAsState(
        targetValue = targetNonAmbientUi,
        animationSpec = if (animationsEnabled) {
            tween(durationMillis = 220, easing = MadoiroMotionEasing)
        } else {
            snap()
        },
        label = "non_ambient_ui_alpha",
    )

    val layoutDirection = LocalLayoutDirection.current
    val systemGesturesInsets = WindowInsets.systemGestures.asPaddingValues()
    val gestureRightPadding = systemGesturesInsets.calculateRightPadding(layoutDirection)
    val systemGesturesBottom = systemGesturesInsets.calculateBottomPadding()
    val navBarBottomPadding = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    val statusBarTopPadding = WindowInsets.statusBars
        .asPaddingValues()
        .calculateTopPadding()
    val density = LocalDensity.current
    val touchSlopPx = LocalViewConfiguration.current.touchSlop
    val scope = rememberCoroutineScope()

    val activeBuckets = remember(allApps) {
        val present = allApps.asSequence()
            .filter { !it.isHidden }
            .map { it.indexBucket }
            .toHashSet()
        IndexBucketResolver.ORDERED_BUCKETS.filter { it in present }
    }
    val rightRailWidth = maxOf(20.dp, gestureRightPadding) + if (activeBuckets.isNotEmpty()) 28.dp else 0.dp
    val hasActiveOverlay = computeHasActiveOverlay(
        showDefaultHomeGuide = showDefaultHomeGuide,
        showHideAppGuideDialog = showHideAppGuideDialog,
        isDrawerOpen = isDrawerOpen,
        isSearchOpen = isSearchOpen,
        isSettingsOpen = isSettingsOpen,
        isFavoritesPickerOpen = isFavoritesPickerOpen,
        isNextStepDetailOpen = isNextStepDetailOpen,
        hasActionSheet = actionSheetApp != null,
    )
    val shouldAnimateHomeLight = shouldRunHomeLightAnimation(
        allowInfiniteAnimations = motionEnvironment.allowInfiniteAnimations,
        isAmbient = ambientController.isAmbient,
        hasActiveOverlay = hasActiveOverlay,
        lightMotion = palette.lightMotion,
    )
    val lightPhases = rememberHomeLightPhases(isActive = shouldAnimateHomeLight)

    var isReorderDragging by remember { mutableStateOf(false) }
    var isIndexScrubbing by remember { mutableStateOf(false) }
    var externalScrubBucket by remember { mutableStateOf<String?>(null) }
    var externalScrubRevision by remember { mutableIntStateOf(0) }
    var isGestureDraggingDrawer by remember { mutableStateOf(false) }
    var isGestureDraggingDetail by remember { mutableStateOf(false) }

    LaunchedEffect(isReorderMode) {
        if (!isReorderMode) {
            isReorderDragging = false
        }
    }
    LaunchedEffect(isDrawerOpen) {
        if (!isDrawerOpen) {
            externalScrubBucket = null
        }
    }

    val drawerProgress = remember { Animatable(if (isDrawerOpen) 1f else 0f) }
    val detailProgress = remember { Animatable(if (isNextStepDetailOpen) 1f else 0f) }

    LaunchedEffect(isDrawerOpen, animationsEnabled) {
        if (!isGestureDraggingDrawer) {
            val target = if (isDrawerOpen) 1f else 0f
            if (animationsEnabled) {
                drawerProgress.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 200, easing = MadoiroMotionEasing),
                )
            } else {
                drawerProgress.snapTo(target)
            }
        }
    }
    LaunchedEffect(isNextStepDetailOpen, animationsEnabled) {
        if (!isGestureDraggingDetail) {
            val target = if (isNextStepDetailOpen) 1f else 0f
            if (animationsEnabled) {
                detailProgress.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 200, easing = MadoiroMotionEasing),
                )
            } else {
                detailProgress.snapTo(target)
            }
        }
    }

    val isHomeSwipeBlocked = hasActiveOverlay ||
        isReorderMode ||
        isReorderDragging ||
        isIndexScrubbing ||
        ambientController.isInteractionBlocked()
    val latestHomeSwipeBlocked by rememberUpdatedState(isHomeSwipeBlocked)
    val latestSwipeDownAction by rememberUpdatedState(contextSettings.swipeDownAction)
    val latestAnimationsEnabled by rememberUpdatedState(animationsEnabled)
    val latestOnOpenDrawer by rememberUpdatedState(onOpenDrawer)
    val latestOnOpenNextStepDetail by rememberUpdatedState(onOpenNextStepDetail)
    val latestOnOpenSearch by rememberUpdatedState(onOpenSearch)
    val hasIndexBuckets = activeBuckets.isNotEmpty()

    MadoiroTheme(palette = palette) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .pointerInput(ambientController) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val wasBlocked = ambientController.isInteractionBlocked()
                            if (wasBlocked) {
                                event.changes.forEach { it.consume() }
                                if (event.type == PointerEventType.Press && ambientController.isAmbient) {
                                    ambientController.wake()
                                }
                            } else if (event.type == PointerEventType.Press) {
                                ambientController.recordUserActivity()
                            }
                        }
                    }
                }
                .pointerInput(
                    navBarBottomPadding,
                    systemGesturesBottom,
                    statusBarTopPadding,
                    gestureRightPadding,
                    hasIndexBuckets,
                ) {
                    val bottomExclusionPx = with(density) {
                        maxOf(navBarBottomPadding, systemGesturesBottom).toPx()
                    }
                    val topExclusionPx = with(density) { statusBarTopPadding.toPx() }
                    val rightEdgeExclusionPx = if (hasIndexBuckets) {
                        with(density) { (gestureRightPadding + 20.dp + 48.dp).toPx() }
                    } else {
                        0f
                    }
                    val startSlopPx = maxOf(touchSlopPx, with(density) { 18.dp.toPx() })
                    val searchTriggerPx = with(density) { 96.dp.toPx() }
                    val velocityCommitTapPx = with(density) { 72.dp.toPx() }
                    val commitVelocityPxPerSec = with(density) { 1200.dp.toPx() }

                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial,
                        )
                        if (latestHomeSwipeBlocked) return@awaitEachGesture
                        if (rightEdgeExclusionPx > 0f && down.position.x > size.width - rightEdgeExclusionPx) {
                            return@awaitEachGesture
                        }

                        val allowUp = down.position.y < size.height - bottomExclusionPx
                        val allowDown = down.position.y > topExclusionPx
                        if (!allowUp && !allowDown) return@awaitEachGesture

                        val velocityTracker = VelocityTracker().apply {
                            addPosition(down.uptimeMillis, down.position)
                        }
                        var dragDirection = 0
                        var lastDy = 0f
                        var completedNormally = false

                        try {
                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                if (latestHomeSwipeBlocked) {
                                    break
                                }
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    if (event.changes.none { it.pressed }) {
                                        break
                                    }
                                    continue
                                }

                                velocityTracker.addPosition(change.uptimeMillis, change.position)

                                if (!change.pressed) {
                                    if (!change.isConsumed) {
                                        completedNormally = true
                                        if (dragDirection != 0) {
                                            change.consume()
                                        }
                                    }
                                    break
                                }

                                val dx = change.position.x - down.position.x
                                val dy = change.position.y - down.position.y
                                lastDy = dy

                                if (dragDirection == 0) {
                                    if (change.isConsumed) {
                                        break
                                    }
                                    val distance = hypot(dx, dy)
                                    if (distance > startSlopPx) {
                                        if (abs(dy) >= abs(dx) * 1.2f) {
                                            if (dy < 0f && allowUp) {
                                                dragDirection = -1
                                                isGestureDraggingDrawer = true
                                            } else if (
                                                dy > 0f &&
                                                allowDown &&
                                                latestSwipeDownAction != SwipeDownAction.DISABLED
                                            ) {
                                                dragDirection = 1
                                                if (latestSwipeDownAction == SwipeDownAction.NEXT_STEP_DETAIL) {
                                                    isGestureDraggingDetail = true
                                                }
                                            } else {
                                                break
                                            }
                                        } else if (abs(dx) > abs(dy) * 1.2f || distance > startSlopPx * 1.5f) {
                                            break
                                        }
                                    }
                                }

                                if (dragDirection == -1) {
                                    change.consume()
                                    val travelPx = (size.height * 0.42f).coerceIn(
                                        with(density) { 220.dp.toPx() },
                                        with(density) { 360.dp.toPx() },
                                    )
                                    val progress = (((-dy) - startSlopPx) / travelPx).coerceIn(0f, 1f)
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        drawerProgress.snapTo(progress)
                                    }
                                } else if (dragDirection == 1) {
                                    change.consume()
                                    if (latestSwipeDownAction == SwipeDownAction.NEXT_STEP_DETAIL) {
                                        val travelPx = (size.height * 0.42f).coerceIn(
                                            with(density) { 220.dp.toPx() },
                                            with(density) { 360.dp.toPx() },
                                        )
                                        val progress = ((dy - startSlopPx) / travelPx).coerceIn(0f, 1f)
                                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            detailProgress.snapTo(progress)
                                        }
                                    }
                                }
                            }
                        } catch (cancelled: CancellationException) {
                            completedNormally = false
                            throw cancelled
                        } finally {
                            val velY = velocityTracker.calculateVelocity().y
                            val cancelSpec = tween<Float>(durationMillis = 200, easing = MadoiroMotionEasing)
                            if (dragDirection == -1) {
                                val committed = completedNormally && (
                                    drawerProgress.value >= 0.35f ||
                                        (velY < -commitVelocityPxPerSec && abs(lastDy) >= velocityCommitTapPx)
                                    )
                                isGestureDraggingDrawer = false
                                if (committed) {
                                    latestOnOpenDrawer(null)
                                } else {
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        if (latestAnimationsEnabled) {
                                            drawerProgress.animateTo(0f, cancelSpec)
                                        } else {
                                            drawerProgress.snapTo(0f)
                                        }
                                    }
                                }
                            } else if (dragDirection == 1) {
                                when (latestSwipeDownAction) {
                                    SwipeDownAction.NEXT_STEP_DETAIL -> {
                                        val committed = completedNormally && (
                                            detailProgress.value >= 0.35f ||
                                                (velY > commitVelocityPxPerSec && abs(lastDy) >= velocityCommitTapPx)
                                            )
                                        isGestureDraggingDetail = false
                                        if (committed) {
                                            latestOnOpenNextStepDetail()
                                        } else {
                                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                if (latestAnimationsEnabled) {
                                                    detailProgress.animateTo(0f, cancelSpec)
                                                } else {
                                                    detailProgress.snapTo(0f)
                                                }
                                            }
                                        }
                                    }
                                    SwipeDownAction.SEARCH -> {
                                        val committed = completedNormally && (
                                            lastDy >= searchTriggerPx ||
                                                (velY > commitVelocityPxPerSec && lastDy >= velocityCommitTapPx)
                                            )
                                        if (committed) {
                                            latestOnOpenSearch()
                                        }
                                    }
                                    SwipeDownAction.DISABLED -> Unit
                                }
                            }
                            isGestureDraggingDrawer = false
                            isGestureDraggingDetail = false
                        }
                    }
                },
        ) {
            val isLandscape = maxWidth > maxHeight
            val availableHeight = maxHeight
            val containerHeightPx = with(density) { maxHeight.toPx() }
            val horizonYRatio by animateFloatAsState(
                targetValue = if (isLandscape) 0.46f else 0.42f,
                animationSpec = if (animationsEnabled) {
                    tween(durationMillis = 200, easing = MadoiroMotionEasing)
                } else {
                    snap()
                },
                label = "horizon_y_ratio",
            )

            val favoritesAction = onPrimaryFavoritesClick ?: onOpenFavoritesPicker
            val searchAction = onSearchBarClick ?: onOpenSearch
            val tuneAction: () -> Unit = onOpenSettings

            val showDrawer by remember(isDrawerOpen) {
                derivedStateOf { isDrawerOpen || drawerProgress.value > 0.001f }
            }
            val showDetail by remember(isNextStepDetailOpen) {
                derivedStateOf { isNextStepDetailOpen || detailProgress.value > 0.001f }
            }
            val hasModalSheetForBlur by remember(
                isNextStepDetailOpen,
                isFavoritesPickerOpen,
                actionSheetApp,
            ) {
                derivedStateOf {
                    isNextStepDetailOpen ||
                        detailProgress.value > 0.05f ||
                        isFavoritesPickerOpen ||
                        actionSheetApp != null
                }
            }
            val modalBlurProgress by animateFloatAsState(
                targetValue = if (hasModalSheetForBlur) 1f else 0f,
                animationSpec = if (animationsEnabled) {
                    tween(durationMillis = 180, easing = MadoiroMotionEasing)
                } else {
                    snap()
                },
                label = "modal_behind_sheet_blur",
            )
            val blurJankGuard = rememberFluentBlurJankGuard(
                isBlurring = hasModalSheetForBlur && animationsEnabled && palette.lightMotion != LightMotion.OFF,
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_content_layer")
                    .hideBehindOverlayForAccessibility(hasActiveOverlay)
                    .fluentBehindSheetBlur(
                        blurProgress = { modalBlurProgress },
                        animationsEnabled = animationsEnabled,
                        lightMotion = palette.lightMotion,
                        jankGuard = blurJankGuard,
                    ),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    // Layer 1: Beppu Bay backdrop or Wallpaper wash + protective scrim (full screen)
                    BeppuBayBackdrop(
                        palette = palette,
                        horizonYRatio = horizonYRatio,
                        seaPathPhaseProvider = lightPhases.seaPathPhase,
                    )

                    // Layer 2: Drifting light orbs (vanish in ambient)
                    DriftingLightOrbs(
                        palette = palette,
                        allowInfiniteAnimations = motionEnvironment.allowInfiniteAnimations,
                        nonAmbientLightAlpha = nonAmbientLightAlpha,
                        phaseProvider = lightPhases.orbPhase,
                    )
                }

                // Layer 3: Main UI inside safeDrawingPadding
                Crossfade(
                targetState = isLandscape,
                animationSpec = if (animationsEnabled) {
                    tween(durationMillis = 180, easing = MadoiroMotionEasing)
                } else {
                    snap()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = drawerProgress.value
                        val scale = 1f - 0.03f * p
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - 0.25f * p
                    },
                label = "home_orientation_crossfade",
            ) { landscape ->
                val isCurrentOrientationPane = (landscape == isLandscape)
                if (landscape) {
                    LandscapeHomeLayout(
                        palette = palette,
                        formattedTime = formattedTime,
                        formattedDate = formattedDate,
                        availableHeight = availableHeight,
                        clockStyle = MadoiroTypographyTokens.clockLandscape(availableHeight),
                        weatherSnapshot = weatherSnapshot,
                        nextStepInfo = nextStepInfo,
                        zoneId = zoneId,
                        favoriteApps = favoriteApps,
                        recentApps = recentApps,
                        homeFavoritesViewMode = appearanceSettings.homeFavoritesViewMode,
                        recentHighlightSlot0Trigger = recentHighlightSlot0Trigger,
                        onRecentSlot0BoundsChanged = onRecentSlot0BoundsChanged,
                        monochromeIcons = appearanceSettings.monochromeIcons,
                        iconCache = iconCache,
                        iconLoader = iconLoader,
                        haptics = haptics,
                        isAmbient = ambientController.isAmbient,
                        ambientClockEmphasis = appearanceSettings.ambientClockEmphasis,
                        allowInfiniteAnimations = motionEnvironment.allowInfiniteAnimations,
                        animationsEnabled = animationsEnabled,
                        nonAmbientLightAlpha = nonAmbientLightAlpha,
                        nonAmbientUiAlpha = nonAmbientUiAlpha,
                        lightPhases = lightPhases,
                        rightRailWidth = rightRailWidth,
                        isReorderMode = isReorderMode,
                        onOpenSettings = {
                            if (isCurrentOrientationPane && !ambientController.isInteractionBlocked()) {
                                tuneAction()
                            }
                        },
                        onOpenNextStepDetail = {
                            if (isCurrentOrientationPane && !ambientController.isInteractionBlocked()) {
                                onOpenNextStepDetail()
                            }
                        },
                        onFavoritesCtaClick = {
                            if (isCurrentOrientationPane && !ambientController.isInteractionBlocked()) {
                                favoritesAction()
                            }
                        },
                        onSearchBarClick = {
                            if (isCurrentOrientationPane && !ambientController.isInteractionBlocked()) {
                                searchAction()
                            }
                        },
                        onLaunchApp = { app, bounds ->
                            if (isCurrentOrientationPane && !ambientController.isInteractionBlocked()) {
                                onLaunchApp(app, bounds)
                            }
                        },
                        onLongPressApp = { app ->
                            if (isCurrentOrientationPane && !ambientController.isInteractionBlocked()) {
                                onLongPressApp(app)
                            }
                        },
                        onReorderFavorites = onReorderFavorites,
                        onExitReorderMode = onExitReorderMode,
                        onReorderDragStateChanged = { isReorderDragging = it },
                    )
                } else {
                    PortraitHomeLayout(
                        palette = palette,
                        formattedTime = formattedTime,
                        formattedDate = formattedDate,
                        weatherSnapshot = weatherSnapshot,
                        nextStepInfo = nextStepInfo,
                        zoneId = zoneId,
                        favoriteApps = favoriteApps,
                        recentApps = recentApps,
                        homeFavoritesViewMode = appearanceSettings.homeFavoritesViewMode,
                        recentHighlightSlot0Trigger = recentHighlightSlot0Trigger,
                        onRecentSlot0BoundsChanged = onRecentSlot0BoundsChanged,
                        monochromeIcons = appearanceSettings.monochromeIcons,
                        iconCache = iconCache,
                        iconLoader = iconLoader,
                        haptics = haptics,
                        isAmbient = ambientController.isAmbient,
                        ambientClockEmphasis = appearanceSettings.ambientClockEmphasis,
                        allowInfiniteAnimations = motionEnvironment.allowInfiniteAnimations,
                        animationsEnabled = animationsEnabled,
                        nonAmbientLightAlpha = nonAmbientLightAlpha,
                        nonAmbientUiAlpha = nonAmbientUiAlpha,
                        lightPhases = lightPhases,
                        rightRailWidth = rightRailWidth,
                        isReorderMode = isReorderMode,
                        onOpenSettings = {
                            if (isCurrentOrientationPane && !ambientController.isInteractionBlocked()) {
                                tuneAction()
                            }
                        },
                        onOpenNextStepDetail = {
                            if (isCurrentOrientationPane && !ambientController.isInteractionBlocked()) {
                                onOpenNextStepDetail()
                            }
                        },
                        onFavoritesCtaClick = {
                            if (isCurrentOrientationPane && !ambientController.isInteractionBlocked()) {
                                favoritesAction()
                            }
                        },
                        onSearchBarClick = {
                            if (isCurrentOrientationPane && !ambientController.isInteractionBlocked()) {
                                searchAction()
                            }
                        },
                        onLaunchApp = { app, bounds ->
                            if (isCurrentOrientationPane && !ambientController.isInteractionBlocked()) {
                                onLaunchApp(app, bounds)
                            }
                        },
                        onLongPressApp = { app ->
                            if (isCurrentOrientationPane && !ambientController.isInteractionBlocked()) {
                                onLongPressApp(app)
                            }
                        },
                        onReorderFavorites = onReorderFavorites,
                        onExitReorderMode = onExitReorderMode,
                        onReorderDragStateChanged = { isReorderDragging = it },
                    )
                }
            }
            }

            if (showDrawer) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = (1f - drawerProgress.value) * containerHeightPx
                        },
                ) {
                    DrawerOverlay(
                        apps = allApps,
                        palette = palette,
                        viewMode = appearanceSettings.drawerViewMode,
                        filter = drawerFilter,
                        monochromeIcons = appearanceSettings.monochromeIcons,
                        iconCache = iconCache,
                        iconLoader = iconLoader,
                        haptics = haptics,
                        animationsEnabled = animationsEnabled,
                        isTouchExplorationEnabled = motionEnvironment.isTouchExplorationEnabled,
                        initialBucket = drawerInitialBucket,
                        onClose = onCloseDrawer,
                        onOpenSearch = onOpenSearch,
                        onOpenSettings = {
                            tuneAction()
                        },
                        onChangeViewMode = onSelectDrawerViewMode,
                        onChangeFilter = onSelectDrawerFilter,
                        onLaunchApp = onLaunchApp,
                        onLongPressApp = onLongPressApp,
                        showInternalIndexBar = false,
                        externalScrubBucket = externalScrubBucket,
                        externalScrubRevision = externalScrubRevision,
                        showBackdrop = false,
                        onPullCloseProgress = { pullProgress ->
                            isGestureDraggingDrawer = pullProgress > 0f
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                drawerProgress.snapTo((1f - pullProgress).coerceIn(0f, 1f))
                            }
                        },
                        onPullCloseEnd = { shouldClose ->
                            isGestureDraggingDrawer = false
                            if (shouldClose) {
                                onCloseDrawer()
                            } else {
                                scope.launch {
                                    val target = if (isDrawerOpen) 1f else 0f
                                    if (animationsEnabled) {
                                        drawerProgress.animateTo(
                                            targetValue = target,
                                            animationSpec = tween(durationMillis = 180, easing = MadoiroMotionEasing),
                                        )
                                    } else {
                                        drawerProgress.snapTo(target)
                                    }
                                }
                            }
                        },
                    )
                }
            }

            val showPersistentIndexBar = !ambientController.isAmbient &&
                !isSearchOpen &&
                !isSettingsOpen &&
                !isFavoritesPickerOpen &&
                !isNextStepDetailOpen &&
                actionSheetApp == null &&
                !isReorderMode &&
                (!isDrawerOpen || drawerFilter == AppFilter.ALL) &&
                activeBuckets.isNotEmpty()
            if (showPersistentIndexBar) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(top = 72.dp, bottom = 72.dp),
                ) {
                    AlphabetIndexBar(
                        activeBuckets = activeBuckets,
                        palette = palette,
                        haptics = haptics,
                        isTouchExplorationEnabled = motionEnvironment.isTouchExplorationEnabled,
                        onSelectBucket = { bucket ->
                            if (!ambientController.isInteractionBlocked()) {
                                externalScrubBucket = bucket
                                externalScrubRevision++
                                if (!isDrawerOpen) {
                                    onOpenDrawer(bucket)
                                }
                            }
                        },
                        onScrubActiveChanged = { scrubbing ->
                            isIndexScrubbing = scrubbing
                        },
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                }
            }

            AnimatedVisibility(
                visible = isSearchOpen,
                enter = if (animationsEnabled) {
                    fadeIn(tween(180, easing = MadoiroMotionEasing)) +
                        slideInVertically(tween(200, easing = MadoiroMotionEasing)) { it / 16 }
                } else {
                    EnterTransition.None
                },
                exit = if (animationsEnabled) {
                    fadeOut(tween(180, easing = MadoiroMotionEasing))
                } else {
                    ExitTransition.None
                },
            ) {
                SearchOverlay(
                    apps = allApps,
                    palette = palette,
                    monochromeIcons = appearanceSettings.monochromeIcons,
                    iconCache = iconCache,
                    iconLoader = iconLoader,
                    animationsEnabled = animationsEnabled,
                    allowInfiniteAnimations = motionEnvironment.allowInfiniteAnimations,
                    onClose = onCloseSearch,
                    onLaunchApp = onLaunchApp,
                    onLongPressApp = onLongPressApp,
                    showBackdrop = false,
                )
            }

            AnimatedVisibility(
                visible = isSettingsOpen,
                enter = if (animationsEnabled) {
                    fadeIn(tween(200, easing = MadoiroMotionEasing))
                } else {
                    EnterTransition.None
                },
                exit = if (animationsEnabled) {
                    fadeOut(tween(180, easing = MadoiroMotionEasing))
                } else {
                    ExitTransition.None
                },
            ) {
                SettingsScreen(
                    palette = palette,
                    formattedTime = formattedTime,
                    subScreen = settingsSubScreen,
                    appearanceSettings = appearanceSettings,
                    contextSettings = contextSettings,
                    favoriteApps = favoriteApps,
                    hiddenApps = hiddenApps,
                    probeResult = probeResult,
                    iconCache = iconCache,
                    iconLoader = iconLoader,
                    iconCacheMetrics = iconCacheMetrics,
                    isDebug = isDebug,
                    animationsEnabled = animationsEnabled,
                    onClose = onCloseSettings,
                    onSelectSubScreen = onSelectSettingsSubScreen,
                    onSelectSceneMode = onSelectSceneMode,
                    onSelectLightIntensity = onSelectLightIntensity,
                    onSelectLightMotion = onSelectLightMotion,
                    onSelectBackgroundStyle = onSelectBackgroundStyle,
                    onSelectAccentPreference = onSelectAccentPreference,
                    onSelectMonochromeIcons = onSelectMonochromeIcons,
                    onSelectLightColorMode = onSelectLightColorMode,
                    onSelectAmbientClockEmphasis = onSelectAmbientClockEmphasis,
                    onSelectWallpaperBrightness = onSelectWallpaperBrightness,
                    onSelectWallpaperOverlayOpacity = onSelectWallpaperOverlayOpacity,
                    onEnterAmbientPreview = {
                        onCloseSettings()
                        ambientController.enterAmbientNow()
                    },
                    onSelectWeatherLocationMode = onSelectWeatherLocationMode,
                    onSelectFixedCityId = onSelectFixedCityId,
                    onSaveCustomCity = onSaveCustomCity,
                    onSelectSwipeDownAction = onSelectSwipeDownAction,
                    onSelectDrawerViewMode = onSelectDrawerViewMode,
                    onSelectHomeFavoritesViewMode = onSelectHomeFavoritesViewMode,
                    onSelectOrientationLock = onSelectOrientationLock,
                    onOpenFavoritesPicker = onOpenFavoritesPicker,
                    onReorderFavorites = onReorderFavorites,
                    onToggleFavorite = onToggleFavorite,
                    onUnhideApp = onUnhideApp,
                    onRequestDefaultHome = onRequestDefaultHome,
                    onOpenHomeSettings = onOpenHomeSettings,
                    onRefreshProbe = onRefreshProbe,
                    onLaunchSampleApp = onLaunchSampleApp,
                    onOpenSafeMode = onOpenSafeMode,
                    onTriggerTestCrash = onTriggerTestCrash,
                    maxFavorites = maxFavorites,
                    showBackdrop = false,
                )
            }

            if (showDetail) {
                NextStepDetailSheet(
                    palette = palette,
                    nowMillis = nowMillis,
                    calendarResult = calendarResult,
                    weatherSnapshot = weatherSnapshot,
                    isRefreshingWeather = isRefreshingWeather,
                    onDismiss = onCloseNextStepDetail,
                    onRefreshWeather = onRefreshWeather,
                    onRequestCalendarPermission = onRequestCalendarPermission,
                    zoneId = zoneId,
                    revealProgress = 1f,
                    revealProgressProvider = { detailProgress.value },
                    animationsEnabled = animationsEnabled,
                    onSyncRevealProgress = { syncedReveal ->
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            detailProgress.snapTo(syncedReveal)
                        }
                    },
                )
            }

            AnimatedVisibility(
                visible = isFavoritesPickerOpen,
                enter = if (animationsEnabled) {
                    fadeIn(tween(180, easing = MadoiroMotionEasing)) +
                        slideInVertically(tween(220, easing = MadoiroMotionEasing)) { it / 8 }
                } else {
                    EnterTransition.None
                },
                exit = if (animationsEnabled) {
                    fadeOut(tween(180, easing = MadoiroMotionEasing)) +
                        slideOutVertically(tween(180, easing = MadoiroMotionEasing)) { it / 8 }
                } else {
                    ExitTransition.None
                },
            ) {
                FavoritesPickerSheet(
                    apps = allApps,
                    initialSelectedKeys = favoriteApps.map { it.appKey },
                    palette = palette,
                    monochromeIcons = appearanceSettings.monochromeIcons,
                    iconCache = iconCache,
                    iconLoader = iconLoader,
                    onDismiss = onCloseFavoritesPicker,
                    onSave = { keys ->
                        onSaveFavorites(keys)
                        onCloseFavoritesPicker()
                    },
                    maxFavorites = maxFavorites,
                )
            }

            var lastRenderedActionApp by remember { mutableStateOf(actionSheetApp) }
            SideEffect {
                if (actionSheetApp != null) {
                    lastRenderedActionApp = actionSheetApp
                }
            }
            AnimatedVisibility(
                visible = actionSheetApp != null,
                enter = if (animationsEnabled) {
                    fadeIn(tween(180, easing = MadoiroMotionEasing)) +
                        slideInVertically(tween(200, easing = MadoiroMotionEasing)) { it / 8 }
                } else {
                    EnterTransition.None
                },
                exit = if (animationsEnabled) {
                    fadeOut(tween(180, easing = MadoiroMotionEasing)) +
                        slideOutVertically(tween(180, easing = MadoiroMotionEasing)) { it / 8 }
                } else {
                    ExitTransition.None
                },
            ) {
                lastRenderedActionApp?.let { targetApp ->
                    AppActionBottomSheet(
                        app = targetApp,
                        palette = palette,
                        monochromeIcons = appearanceSettings.monochromeIcons,
                        iconCache = iconCache,
                        iconLoader = iconLoader,
                        animationsEnabled = animationsEnabled,
                        onDismiss = onDismissActionSheet,
                        onToggleFavorite = {
                            onToggleFavorite(targetApp)
                            onDismissActionSheet()
                        },
                        onEnterReorderMode = {
                            onDismissActionSheet()
                            onEnterReorderMode()
                        },
                        onHideApp = {
                            onHideApp(targetApp)
                            onDismissActionSheet()
                        },
                        onOpenAppInfo = {
                            onOpenAppInfo(targetApp)
                            onDismissActionSheet()
                        },
                        onRequestUninstall = {
                            onRequestUninstall(targetApp)
                            onDismissActionSheet()
                        },
                    )
                }
            }

            AnimatedVisibility(
                visible = showDefaultHomeGuide,
                enter = if (animationsEnabled) {
                    fadeIn(tween(200, easing = MadoiroMotionEasing))
                } else {
                    EnterTransition.None
                },
                exit = if (animationsEnabled) {
                    fadeOut(tween(180, easing = MadoiroMotionEasing))
                } else {
                    ExitTransition.None
                },
            ) {
                FirstLaunchHomeGuideOverlay(
                    palette = palette,
                    onRequestDefaultHome = onRequestDefaultHome,
                    onSkip = onSkipDefaultHomeGuide,
                )
            }

            if (showHideAppGuideDialog) {
                var dontShowAgain by remember { mutableStateOf(false) }
                val cardBg = Color(palette.cardSurfaceArgb)
                val bodyInk = Color(palette.bodyInkArgb)
                val secondaryInk = Color(palette.secondaryInkArgb)
                val accent = Color(palette.accentArgb)
                val onAccent = Color(palette.onAccentArgb)

                AlertDialog(
                    onDismissRequest = { onDismissHideAppGuideDialog(dontShowAgain) },
                    containerColor = cardBg,
                    titleContentColor = bodyInk,
                    textContentColor = secondaryInk,
                    shape = RoundedCornerShape(MadoiroShapeTokens.OuterCorner),
                    title = {
                        Text(
                            text = "アプリを非表示にしました",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = bodyInk,
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "非表示にしたアプリは「設定 ＞ アプリ管理 ＞ 非表示アプリ管理」からいつでも元に戻せます。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = secondaryInk,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(MadoiroShapeTokens.TileCorner))
                                    .toggleable(
                                        value = dontShowAgain,
                                        role = Role.Checkbox,
                                        onValueChange = { dontShowAgain = it },
                                    )
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Checkbox(
                                    checked = dontShowAgain,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = accent,
                                        checkmarkColor = onAccent,
                                        uncheckedColor = secondaryInk,
                                    ),
                                )
                                Text(
                                    text = "次から表示しない",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = bodyInk,
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { onDismissHideAppGuideDialog(dontShowAgain) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = "OK",
                                fontWeight = FontWeight.Medium,
                                color = accent,
                            )
                        }
                    },
                )
            }

            if (snackbarHostState != null) {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .safeDrawingPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) { data ->
                    val actionLabel = data.visuals.actionLabel
                    Snackbar(
                        shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
                        containerColor = Color(palette.cardSurfaceArgb),
                        contentColor = Color(palette.bodyInkArgb),
                        action = if (actionLabel != null) {
                            {
                                TextButton(
                                    onClick = { data.performAction() },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        text = actionLabel,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(palette.accentArgb),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                    ) {
                        Text(
                            text = data.visuals.message,
                            fontWeight = FontWeight.Normal,
                            color = Color(palette.bodyInkArgb),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PortraitHomeLayout(
    palette: ResolvedScenePalette,
    formattedTime: String,
    formattedDate: String,
    weatherSnapshot: WeatherSnapshot?,
    nextStepInfo: NextStepInfo?,
    zoneId: ZoneId,
    favoriteApps: List<AppEntry>,
    recentApps: List<AppEntry>,
    homeFavoritesViewMode: HomeFavoritesViewMode,
    recentHighlightSlot0Trigger: Int,
    onRecentSlot0BoundsChanged: (Rect?) -> Unit,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    haptics: MadoiroHaptics?,
    isAmbient: Boolean,
    ambientClockEmphasis: Boolean,
    allowInfiniteAnimations: Boolean,
    animationsEnabled: Boolean,
    nonAmbientLightAlpha: Float,
    nonAmbientUiAlpha: Float,
    lightPhases: HomeLightPhases,
    rightRailWidth: Dp,
    isReorderMode: Boolean,
    onOpenSettings: () -> Unit,
    onOpenNextStepDetail: () -> Unit,
    onFavoritesCtaClick: () -> Unit,
    onSearchBarClick: () -> Unit,
    onLaunchApp: (AppEntry, Rect?) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onReorderFavorites: (List<AppKey>) -> Unit,
    onExitReorderMode: () -> Unit,
    onReorderDragStateChanged: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(start = 20.dp, end = rightRailWidth, top = 16.dp, bottom = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            ClockAndDateBlock(
                palette = palette,
                formattedTime = formattedTime,
                formattedDate = formattedDate,
                clockStyle = MadoiroTypographyTokens.ClockPortrait,
                nonAmbientLightAlpha = nonAmbientLightAlpha,
                nonAmbientUiAlpha = nonAmbientUiAlpha,
                weatherSnapshot = weatherSnapshot,
                zoneId = zoneId,
                isAmbient = isAmbient,
                ambientClockEmphasis = ambientClockEmphasis,
                clockGlowBreathProvider = lightPhases.clockGlowBreath,
                onWeatherClick = onOpenNextStepDetail,
                modifier = Modifier.weight(1f),
            )
            TuneSheetButton(
                palette = palette,
                isAmbient = isAmbient,
                animationsEnabled = animationsEnabled,
                nonAmbientUiAlpha = nonAmbientUiAlpha,
                onClick = onOpenSettings,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        HorizonLightRibbon(
            palette = palette,
            isAmbient = isAmbient,
            allowInfiniteAnimations = allowInfiniteAnimations,
            sunDotFraction = nextStepInfo?.sunDotFraction ?: 0.12f,
            shimmerPhaseProvider = lightPhases.horizonShimmerPhase,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("horizon_light_ribbon"),
        )

        Spacer(modifier = Modifier.height(2.dp))

        NextStepLine(
            palette = palette,
            nonAmbientUiAlpha = nonAmbientUiAlpha,
            nextStepInfo = nextStepInfo,
            isAmbient = isAmbient,
            onClick = onOpenNextStepDetail,
        )

        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 8.dp),
            contentAlignment = Alignment.BottomStart,
        ) {
            val visibleCount = remember(maxWidth, maxHeight, fontScale, isReorderMode, favoriteApps.size, homeFavoritesViewMode) {
                if (favoriteApps.isEmpty()) {
                    0
                } else if (homeFavoritesViewMode == HomeFavoritesViewMode.ICON_ONLY && !isReorderMode) {
                    FavoritesCapacityCalculator.computeGridVisibleCount(
                        availableHeightDp = maxHeight.value,
                        availableWidthDp = maxWidth.value,
                        isLandscapePane = false,
                    )
                } else {
                    FavoritesCapacityCalculator.computeVisibleCount(
                        availableHeightDp = maxHeight.value,
                        fontScale = fontScale,
                        isReorderMode = isReorderMode,
                    )
                }
            }
            val displayedFavorites = remember(favoriteApps, visibleCount, isReorderMode) {
                if (favoriteApps.isEmpty()) {
                    emptyList()
                } else if (isReorderMode) {
                    favoriteApps
                } else {
                    favoriteApps.take(visibleCount)
                }
            }
            if (favoriteApps.isEmpty() || visibleCount > 0 || isReorderMode) {
                FavoritesSection(
                    favorites = displayedFavorites,
                    palette = palette,
                    monochromeIcons = monochromeIcons,
                    iconCache = iconCache,
                    iconLoader = iconLoader,
                    haptics = haptics,
                    isAmbient = isAmbient,
                    animationsEnabled = animationsEnabled,
                    nonAmbientUiAlpha = nonAmbientUiAlpha,
                    isReorderMode = isReorderMode,
                    onChooseApps = onFavoritesCtaClick,
                    onLaunchApp = onLaunchApp,
                    onLongPressApp = onLongPressApp,
                    onReorderFavorites = onReorderFavorites,
                    onExitReorderMode = onExitReorderMode,
                    viewMode = homeFavoritesViewMode,
                    isLandscapePane = false,
                    onReorderDragStateChanged = onReorderDragStateChanged,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        RecentAppsRow(
            recentApps = recentApps,
            palette = palette,
            monochromeIcons = monochromeIcons,
            iconCache = iconCache,
            iconLoader = iconLoader,
            haptics = haptics,
            isAmbient = isAmbient,
            animationsEnabled = animationsEnabled,
            nonAmbientUiAlpha = nonAmbientUiAlpha,
            isLandscapePane = false,
            highlightSlot0Trigger = recentHighlightSlot0Trigger,
            onLaunchApp = onLaunchApp,
            onLongPressApp = onLongPressApp,
            onSlot0BoundsChanged = onRecentSlot0BoundsChanged,
        )

        Spacer(modifier = Modifier.height(8.dp))

        SearchEntryBar(
            palette = palette,
            isAmbient = isAmbient,
            animationsEnabled = animationsEnabled,
            nonAmbientUiAlpha = nonAmbientUiAlpha,
            isBorderAnimated = lightPhases.isAnimated,
            borderPhaseProvider = lightPhases.searchBorderPhase,
            onClick = onSearchBarClick,
        )
    }
}

@Composable
private fun LandscapeHomeLayout(
    palette: ResolvedScenePalette,
    formattedTime: String,
    formattedDate: String,
    availableHeight: Dp,
    clockStyle: TextStyle,
    weatherSnapshot: WeatherSnapshot?,
    nextStepInfo: NextStepInfo?,
    zoneId: ZoneId,
    favoriteApps: List<AppEntry>,
    recentApps: List<AppEntry>,
    homeFavoritesViewMode: HomeFavoritesViewMode,
    recentHighlightSlot0Trigger: Int,
    onRecentSlot0BoundsChanged: (Rect?) -> Unit,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    haptics: MadoiroHaptics?,
    isAmbient: Boolean,
    ambientClockEmphasis: Boolean,
    allowInfiniteAnimations: Boolean,
    animationsEnabled: Boolean,
    nonAmbientLightAlpha: Float,
    nonAmbientUiAlpha: Float,
    lightPhases: HomeLightPhases,
    rightRailWidth: Dp,
    isReorderMode: Boolean,
    onOpenSettings: () -> Unit,
    onOpenNextStepDetail: () -> Unit,
    onFavoritesCtaClick: () -> Unit,
    onSearchBarClick: () -> Unit,
    onLaunchApp: (AppEntry, Rect?) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onReorderFavorites: (List<AppKey>) -> Unit,
    onExitReorderMode: () -> Unit,
    onReorderDragStateChanged: (Boolean) -> Unit,
) {
    val compactLandscape = availableHeight < 400.dp
    val horizonGap = if (compactLandscape) 4.dp else 10.dp

    Row(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(
                start = 20.dp,
                end = rightRailWidth,
                top = if (compactLandscape) 8.dp else 12.dp,
                bottom = if (compactLandscape) 8.dp else 12.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(0.54f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .testTag("landscape_left_pane"),
            verticalArrangement = Arrangement.Center,
        ) {
            ClockAndDateBlock(
                palette = palette,
                formattedTime = formattedTime,
                formattedDate = formattedDate,
                clockStyle = clockStyle,
                nonAmbientLightAlpha = nonAmbientLightAlpha,
                nonAmbientUiAlpha = nonAmbientUiAlpha,
                weatherSnapshot = weatherSnapshot,
                zoneId = zoneId,
                isAmbient = isAmbient,
                ambientClockEmphasis = ambientClockEmphasis,
                clockGlowBreathProvider = lightPhases.clockGlowBreath,
                onWeatherClick = onOpenNextStepDetail,
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(0f),
            )

            Spacer(modifier = Modifier.height(horizonGap))

            HorizonLightRibbon(
                palette = palette,
                isAmbient = isAmbient,
                allowInfiniteAnimations = allowInfiniteAnimations,
                sunDotFraction = nextStepInfo?.sunDotFraction ?: 0.12f,
                shimmerPhaseProvider = lightPhases.horizonShimmerPhase,
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(1f)
                    .testTag("horizon_light_ribbon"),
            )

            Spacer(modifier = Modifier.height(2.dp))

            NextStepLine(
                palette = palette,
                nonAmbientUiAlpha = nonAmbientUiAlpha,
                nextStepInfo = nextStepInfo,
                isAmbient = isAmbient,
                onClick = onOpenNextStepDetail,
            )
        }

        Column(
            modifier = Modifier
                .weight(0.46f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TuneSheetButton(
                    palette = palette,
                    isAmbient = isAmbient,
                    animationsEnabled = animationsEnabled,
                    nonAmbientUiAlpha = nonAmbientUiAlpha,
                    onClick = onOpenSettings,
                )
            }

            val fontScale = LocalDensity.current.fontScale
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.BottomStart,
            ) {
                val visibleCount = remember(maxWidth, maxHeight, fontScale, isReorderMode, favoriteApps.size, homeFavoritesViewMode) {
                    if (favoriteApps.isEmpty()) {
                        0
                    } else if (homeFavoritesViewMode == HomeFavoritesViewMode.ICON_ONLY && !isReorderMode) {
                        FavoritesCapacityCalculator.computeGridVisibleCount(
                            availableHeightDp = maxHeight.value,
                            availableWidthDp = maxWidth.value,
                            isLandscapePane = true,
                        )
                    } else {
                        FavoritesCapacityCalculator.computeVisibleCount(
                            availableHeightDp = maxHeight.value,
                            fontScale = fontScale,
                            isReorderMode = isReorderMode,
                        )
                    }
                }
                val displayedFavorites = remember(favoriteApps, visibleCount, isReorderMode) {
                    if (favoriteApps.isEmpty()) {
                        emptyList()
                    } else if (isReorderMode) {
                        favoriteApps
                    } else {
                        favoriteApps.take(visibleCount)
                    }
                }
                if (favoriteApps.isEmpty() || visibleCount > 0 || isReorderMode) {
                    FavoritesSection(
                        favorites = displayedFavorites,
                        palette = palette,
                        monochromeIcons = monochromeIcons,
                        iconCache = iconCache,
                        iconLoader = iconLoader,
                        haptics = haptics,
                        isAmbient = isAmbient,
                        animationsEnabled = animationsEnabled,
                        nonAmbientUiAlpha = nonAmbientUiAlpha,
                        isReorderMode = isReorderMode,
                        onChooseApps = onFavoritesCtaClick,
                        onLaunchApp = onLaunchApp,
                        onLongPressApp = onLongPressApp,
                        onReorderFavorites = onReorderFavorites,
                        onExitReorderMode = onExitReorderMode,
                        viewMode = homeFavoritesViewMode,
                        isLandscapePane = true,
                        onReorderDragStateChanged = onReorderDragStateChanged,
                    )
                }
            }

            RecentAppsRow(
                recentApps = recentApps,
                palette = palette,
                monochromeIcons = monochromeIcons,
                iconCache = iconCache,
                iconLoader = iconLoader,
                haptics = haptics,
                isAmbient = isAmbient,
                animationsEnabled = animationsEnabled,
                nonAmbientUiAlpha = nonAmbientUiAlpha,
                isLandscapePane = true,
                highlightSlot0Trigger = recentHighlightSlot0Trigger,
                onLaunchApp = onLaunchApp,
                onLongPressApp = onLongPressApp,
                onSlot0BoundsChanged = onRecentSlot0BoundsChanged,
            )

            SearchEntryBar(
                palette = palette,
                isAmbient = isAmbient,
                animationsEnabled = animationsEnabled,
                nonAmbientUiAlpha = nonAmbientUiAlpha,
                isBorderAnimated = lightPhases.isAnimated,
                borderPhaseProvider = lightPhases.searchBorderPhase,
                onClick = onSearchBarClick,
            )
        }
    }
}

@Composable
private fun ClockAndDateBlock(
    palette: ResolvedScenePalette,
    formattedTime: String,
    formattedDate: String,
    clockStyle: TextStyle,
    nonAmbientLightAlpha: Float,
    nonAmbientUiAlpha: Float,
    weatherSnapshot: WeatherSnapshot?,
    zoneId: ZoneId,
    isAmbient: Boolean,
    ambientClockEmphasis: Boolean,
    clockGlowBreathProvider: () -> Float,
    onWeatherClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clockAlpha = if (isAmbient && !ambientClockEmphasis) 0.42f else 1f
    val dateAlpha = if (isAmbient && !ambientClockEmphasis) 0.28f else 1f
    val protectionAlpha = if (isAmbient) 0f else palette.textProtectionScrimAlpha.coerceIn(0f, 0.85f)
    val protectionColor = Color(palette.scrimArgb)
    Column(
        modifier = modifier
            .drawBehind {
                if (protectionAlpha > 0.001f && size.width > 0f && size.height > 0f) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.18f to protectionColor.copy(alpha = protectionAlpha),
                            0.84f to protectionColor.copy(alpha = protectionAlpha),
                            1.0f to Color.Transparent,
                        ),
                    )
                }
            }
            .clockBacklightGlow(
            palette = palette,
            nonAmbientLightAlpha = nonAmbientLightAlpha,
            breathProvider = clockGlowBreathProvider,
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = formattedTime,
            style = clockStyle,
            color = Color(palette.clockInkArgb).copy(alpha = clockAlpha),
            maxLines = 1,
        )
        Text(
            text = formattedDate,
            style = MadoiroTypographyTokens.DateHeader,
            color = Color(palette.secondaryInkArgb).copy(alpha = dateAlpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (weatherSnapshot != null) {
            val desc = WmoWeatherCode.describe(weatherSnapshot.weatherCode)
            val fallbackSuffix = if (weatherSnapshot.isFromCacheFallback) {
                " · ${NextStepRuleEngine.formatEpochHhMm(weatherSnapshot.fetchedAtMs, zoneId)}"
            } else {
                ""
            }
            val weatherLine = "${weatherSnapshot.temperatureC.roundToInt()}° ${desc.labelJa}$fallbackSuffix"
            Row(
                modifier = Modifier
                    .alpha(nonAmbientUiAlpha)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(MadoiroShapeTokens.TileCorner))
                    .clickable(
                        enabled = !isAmbient,
                        role = Role.Button,
                        onClick = onWeatherClick,
                    )
                    .semantics {
                        if (isAmbient) disabled()
                    }
                    .padding(vertical = 2.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = MadoiroIcons.weatherIcon(desc.iconKind),
                    contentDescription = desc.labelJa,
                    tint = Color(palette.secondaryInkArgb),
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = weatherLine,
                    style = MadoiroTypographyTokens.DateHeader,
                    color = Color(palette.secondaryInkArgb),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TuneSheetButton(
    palette: ResolvedScenePalette,
    isAmbient: Boolean,
    animationsEnabled: Boolean,
    nonAmbientUiAlpha: Float,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val ripple = remember(palette.accentArgb, animationsEnabled) {
        LightRippleIndication(
            color = Color(palette.accentArgb),
            bounded = true,
            animationsEnabled = animationsEnabled,
        )
    }

    Box(
        modifier = Modifier
            .alpha(nonAmbientUiAlpha)
            .size(48.dp)
            .clip(RoundedCornerShape(MadoiroShapeTokens.TileCorner))
            .clickable(
                enabled = !isAmbient,
                interactionSource = interactionSource,
                indication = ripple,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = "見た目と診断を開く"
                if (isAmbient) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = MadoiroIcons.TuneIcon,
            contentDescription = null,
            tint = Color(palette.secondaryInkArgb),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun NextStepLine(
    palette: ResolvedScenePalette,
    nonAmbientUiAlpha: Float,
    nextStepInfo: NextStepInfo?,
    isAmbient: Boolean,
    onClick: () -> Unit,
) {
    val lineText = nextStepInfo?.headline ?: "今日の予定・天気を確認"
    val protectionAlpha = if (isAmbient) 0f else palette.textProtectionScrimAlpha.coerceIn(0f, 0.85f)
    val protectionColor = Color(palette.scrimArgb)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(nonAmbientUiAlpha)
            .heightIn(min = 48.dp)
            .drawBehind {
                if (protectionAlpha > 0.001f && size.width > 0f && size.height > 0f) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.20f to protectionColor.copy(alpha = protectionAlpha),
                            0.80f to protectionColor.copy(alpha = protectionAlpha),
                            1.0f to Color.Transparent,
                        ),
                    )
                }
            }
            .clip(RoundedCornerShape(MadoiroShapeTokens.TileCorner))
            .clickable(
                enabled = !isAmbient,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                if (isAmbient) disabled()
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = lineText,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Normal,
            color = Color(palette.secondaryInkArgb),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SearchEntryBar(
    palette: ResolvedScenePalette,
    isAmbient: Boolean,
    animationsEnabled: Boolean,
    nonAmbientUiAlpha: Float,
    isBorderAnimated: Boolean,
    borderPhaseProvider: () -> Float,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(MadoiroShapeTokens.OuterCorner)
    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)
    val hintInk = Color(palette.hintInkArgb)
    val spectrumColors = remember(palette.lightSpectrumArgb) {
        palette.lightSpectrumArgb.map { Color(it) }
    }
    val interactionSource = remember { MutableInteractionSource() }
    val ripple = remember(palette.orbPrimaryArgb, animationsEnabled) {
        LightRippleIndication(
            color = Color(palette.orbPrimaryArgb),
            bounded = true,
            animationsEnabled = animationsEnabled,
            cornerRadius = MadoiroShapeTokens.OuterCorner,
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(nonAmbientUiAlpha)
            .heightIn(min = 48.dp)
            .coloredGlowShadow(
                glowColor = Color(palette.orbPrimaryArgb).copy(alpha = 0.28f),
                cornerRadius = MadoiroShapeTokens.OuterCorner,
                elevation = 8.dp,
            )
            .fluentSurface(
                palette = palette,
                shape = shape,
                variant = FluentSurfaceVariant.ACRYLIC_CARD,
            )
            .clip(shape)
            .flowingLightBorder(
                colors = spectrumColors,
                phaseProvider = borderPhaseProvider,
                cornerRadius = MadoiroShapeTokens.OuterCorner,
                strokeWidth = 1.5.dp,
                alpha = if (palette.lightMotion == LightMotion.OFF) 0.50f else 0.85f,
                isAnimated = isBorderAnimated,
            )
            .clickable(
                enabled = !isAmbient,
                interactionSource = interactionSource,
                indication = ripple,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                if (isAmbient) disabled()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = MadoiroIcons.SearchIcon,
            contentDescription = null,
            tint = hintInk,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = "アプリをさがす",
            style = MaterialTheme.typography.bodyMedium,
            color = hintInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
