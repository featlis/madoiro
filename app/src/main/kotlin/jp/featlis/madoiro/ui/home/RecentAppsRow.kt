package jp.featlis.madoiro.ui.home

import android.graphics.Rect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.data.haptics.MadoiroHaptics
import jp.featlis.madoiro.data.icon.AppIconCache
import jp.featlis.madoiro.data.icon.AppIconLoader
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.home.FavoritesCapacityCalculator
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.ui.drawer.AppIconTile
import jp.featlis.madoiro.ui.light.LightRippleIndication
import jp.featlis.madoiro.ui.theme.MadoiroMotionEasing
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import kotlin.math.roundToInt

/**
 * Coordinates the optimistic recent-slot-0 launch sequence:
 * 1) Move/insert [appKey] to slot 0 immediately and close overlays;
 * 2) Wait 1 frame so slot 0 renders the icon;
 * 3) Launch with slot 0 bounds (falling back to tapped [tappedBounds] or null);
 * 4) Record launch on success or rollback [optimisticKeys] on failure.
 */
internal suspend fun performRecentFirstLaunch(
    appKey: AppKey,
    tappedBounds: Rect?,
    getOptimisticKeys: () -> List<AppKey>,
    setOptimisticKeys: (List<AppKey>) -> Unit,
    closeOverlays: () -> Unit,
    awaitNextFrame: suspend () -> Unit,
    getSlot0Bounds: () -> Rect?,
    executeLaunch: (Rect?) -> Boolean,
    onSuccessRecord: suspend () -> Unit,
) {
    val previousKeys = getOptimisticKeys()
    setOptimisticKeys((listOf(appKey) + previousKeys.filter { it != appKey }).take(5))
    closeOverlays()
    awaitNextFrame()
    val slot0 = getSlot0Bounds()?.takeIf { it.width() > 0 && it.height() > 0 }
    val launchBounds = slot0 ?: tappedBounds?.takeIf { it.width() > 0 && it.height() > 0 }
    if (executeLaunch(launchBounds)) {
        onSuccessRecord()
    } else {
        setOptimisticKeys(previousKeys)
    }
}

/**
 * Computes the home "Recent Apps Row" items from [allApps] merged with optimistic slot-0 launches.
 * Hidden apps and uninstalled apps (not present in [allApps]) are excluded.
 */
internal fun computeRecentApps(
    allApps: List<AppEntry>,
    optimisticKeys: List<AppKey>,
    limit: Int = 5,
): List<AppEntry> {
    if (limit <= 0) return emptyList()
    val visibleByKey = allApps
        .asSequence()
        .filter { !it.isHidden }
        .associateBy { it.appKey }

    val ordered = ArrayList<AppEntry>(limit)
    val seen = HashSet<AppKey>(limit * 2)

    for (key in optimisticKeys) {
        val entry = visibleByKey[key]
        if (entry != null && seen.add(key)) {
            ordered.add(entry)
            if (ordered.size >= limit) return ordered
        }
    }

    allApps
        .asSequence()
        .filter { !it.isHidden && it.lastLaunchedAtMs > 0L && it.appKey !in seen }
        .sortedWith(
            compareByDescending<AppEntry> { it.lastLaunchedAtMs }
                .thenByDescending { it.launchCount }
                .thenBy { it.label },
        )
        .forEach { entry ->
            if (ordered.size < limit && seen.add(entry.appKey)) {
                ordered.add(entry)
            }
        }

    return ordered
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecentAppsRow(
    recentApps: List<AppEntry>,
    palette: ResolvedScenePalette,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    haptics: MadoiroHaptics?,
    isAmbient: Boolean,
    animationsEnabled: Boolean,
    nonAmbientUiAlpha: Float,
    onLaunchApp: (AppEntry, Rect?) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    isLandscapePane: Boolean = false,
    highlightSlot0Trigger: Int = 0,
    onSlot0BoundsChanged: (Rect?) -> Unit = {},
) {
    val accent = Color(palette.accentArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha * 0.72f)
    val slotGlowAlpha = remember { Animatable(0f) }

    LaunchedEffect(highlightSlot0Trigger, animationsEnabled) {
        if (highlightSlot0Trigger > 0 && animationsEnabled) {
            slotGlowAlpha.snapTo(0.85f)
            slotGlowAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 200, easing = MadoiroMotionEasing),
            )
        } else {
            slotGlowAlpha.snapTo(0f)
        }
    }

    val latestOnSlot0BoundsChanged by rememberUpdatedState(onSlot0BoundsChanged)
    var lastReportedSlot0Rect by remember { mutableStateOf<Rect?>(null) }
    val hostView = LocalView.current

    // Always reserve 56dp height so favorites never shift vertically on 0 -> N transitions.
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .alpha(nonAmbientUiAlpha)
            .testTag("recent_apps_row"),
        contentAlignment = Alignment.Center,
    ) {
        val slotCount = FavoritesCapacityCalculator.computeGridColumns(
            availableWidthDp = maxWidth.value,
            isLandscapePane = isLandscapePane,
        )
        val displayed = remember(recentApps, slotCount) {
            recentApps.take(slotCount)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (index in 0 until slotCount) {
                val app = displayed.getOrNull(index)
                val slotBaseModifier = Modifier
                    .weight(1f)
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .then(
                        if (index == 0) {
                            Modifier.onGloballyPositioned { coords ->
                                val b = coords.boundsInWindow()
                                val loc = IntArray(2)
                                hostView.getLocationInWindow(loc)
                                val rect = Rect(
                                    (b.left - loc[0]).roundToInt(),
                                    (b.top - loc[1]).roundToInt(),
                                    (b.right - loc[0]).roundToInt(),
                                    (b.bottom - loc[1]).roundToInt(),
                                )
                                if (rect.width() > 0 && rect.height() > 0 && rect != lastReportedSlot0Rect) {
                                    lastReportedSlot0Rect = rect
                                    latestOnSlot0BoundsChanged(rect)
                                }
                            }
                        } else {
                            Modifier
                        },
                    )

                if (app != null) {
                    key(app.appKey) {
                        val shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner)
                        val interactionSource = remember { MutableInteractionSource() }
                        val ripple = remember(accent, animationsEnabled) {
                            LightRippleIndication(
                                color = accent,
                                bounded = true,
                                animationsEnabled = animationsEnabled,
                            )
                        }
                        var slotBounds by remember { mutableStateOf<Rect?>(null) }
                        val glowAlpha = if (index == 0) slotGlowAlpha.value else 0f

                        Box(
                            modifier = slotBaseModifier
                                .testTag("recent_app_slot_$index")
                                .onGloballyPositioned { coords ->
                                    val b = coords.boundsInWindow()
                                    val loc = IntArray(2)
                                    hostView.getLocationInWindow(loc)
                                    val nextRect = Rect(
                                        (b.left - loc[0]).roundToInt(),
                                        (b.top - loc[1]).roundToInt(),
                                        (b.right - loc[0]).roundToInt(),
                                        (b.bottom - loc[1]).roundToInt(),
                                    )
                                    if (nextRect != slotBounds) {
                                        slotBounds = nextRect
                                    }
                                }
                                .clip(shape)
                                .background(cardColor)
                                .then(
                                    if (glowAlpha > 0.01f) {
                                        Modifier.border(2.dp, accent.copy(alpha = glowAlpha), shape)
                                    } else {
                                        Modifier.border(1.dp, secondaryInk.copy(alpha = 0.16f), shape)
                                    },
                                )
                                .combinedClickable(
                                    enabled = !isAmbient,
                                    interactionSource = interactionSource,
                                    indication = ripple,
                                    role = Role.Button,
                                    onClick = {
                                        haptics?.favoriteTap()
                                        onLaunchApp(app, slotBounds)
                                    },
                                    onLongClick = { onLongPressApp(app) },
                                )
                                .semantics {
                                    contentDescription = app.label
                                    if (isAmbient) disabled()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIconTile(
                                app = app,
                                palette = palette,
                                monochromeIcons = monochromeIcons,
                                iconCache = iconCache,
                                iconLoader = iconLoader,
                                size = 44.dp,
                            )
                        }
                    }
                } else {
                    // Calm empty slot hint preserving slot 0 geometry when empty
                    val emptyShape = RoundedCornerShape(MadoiroShapeTokens.TileCorner)
                    Box(
                        modifier = slotBaseModifier.then(
                            if (index == 0 && displayed.isEmpty()) {
                                Modifier.testTag("recent_app_slot_0")
                            } else {
                                Modifier
                            },
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (index == 0 && displayed.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(emptyShape)
                                    .background(secondaryInk.copy(alpha = 0.07f)),
                            )
                        }
                    }
                }
            }
        }
    }
}
