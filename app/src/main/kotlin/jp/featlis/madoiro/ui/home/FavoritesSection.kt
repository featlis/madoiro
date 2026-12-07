package jp.featlis.madoiro.ui.home

import android.graphics.Rect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.data.haptics.MadoiroHaptics
import jp.featlis.madoiro.data.icon.AppIconCache
import jp.featlis.madoiro.data.icon.AppIconLoader
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.home.FavoritesCapacityCalculator
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.HomeFavoritesViewMode
import jp.featlis.madoiro.ui.drawer.AppIconTile
import jp.featlis.madoiro.ui.light.FluentSurfaceVariant
import jp.featlis.madoiro.ui.light.LightRippleIndication
import jp.featlis.madoiro.ui.light.coloredGlowShadow
import jp.featlis.madoiro.ui.light.fluentSurface
import jp.featlis.madoiro.ui.theme.MadoiroIcons
import jp.featlis.madoiro.ui.theme.MadoiroMotionEasing
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import kotlin.math.roundToInt

@Composable
fun FavoritesSection(
    favorites: List<AppEntry>,
    palette: ResolvedScenePalette,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    haptics: MadoiroHaptics?,
    isAmbient: Boolean,
    animationsEnabled: Boolean,
    nonAmbientUiAlpha: Float,
    isReorderMode: Boolean,
    onChooseApps: () -> Unit,
    onLaunchApp: (AppEntry, Rect?) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onReorderFavorites: (List<AppKey>) -> Unit,
    onExitReorderMode: () -> Unit,
    modifier: Modifier = Modifier,
    viewMode: HomeFavoritesViewMode = HomeFavoritesViewMode.LIST,
    isLandscapePane: Boolean = false,
    onReorderDragStateChanged: (Boolean) -> Unit = {},
) {
    if (favorites.isEmpty()) {
        EmptyFavoritesGuideCard(
            palette = palette,
            isAmbient = isAmbient,
            animationsEnabled = animationsEnabled,
            nonAmbientUiAlpha = nonAmbientUiAlpha,
            onChooseApps = onChooseApps,
            modifier = modifier,
        )
        return
    }

    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val bodyInk = Color(palette.bodyInkArgb)
    val accent = Color(palette.accentArgb)

    var optimisticFavorites by remember(favorites, isReorderMode) { mutableStateOf(favorites) }
    val displayList = if (isReorderMode) optimisticFavorites else favorites
    val latestOnReorderFavorites by rememberUpdatedState(onReorderFavorites)
    val latestOnReorderDragStateChanged by rememberUpdatedState(onReorderDragStateChanged)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .alpha(nonAmbientUiAlpha),
    ) {
        val hasBoundedHeight = constraints.hasBoundedHeight
        val boundedMaxHeight = maxHeight

        if (viewMode == HomeFavoritesViewMode.ICON_ONLY && !isReorderMode) {
            val columns = FavoritesCapacityCalculator.computeGridColumns(
                availableWidthDp = maxWidth.value,
                isLandscapePane = isLandscapePane,
            )
            val rows = displayList.chunked(columns)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("favorites_icon_grid"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rows.forEachIndexed { rowIdx, rowApps ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        rowApps.forEachIndexed { colIdx, app ->
                            val flatIndex = rowIdx * columns + colIdx
                            key(app.appKey) {
                                FavoriteIconTile(
                                    app = app,
                                    index = flatIndex,
                                    palette = palette,
                                    monochromeIcons = monochromeIcons,
                                    iconCache = iconCache,
                                    iconLoader = iconLoader,
                                    haptics = haptics,
                                    isAmbient = isAmbient,
                                    animationsEnabled = animationsEnabled,
                                    cardColor = cardColor,
                                    borderColor = secondaryInk.copy(alpha = 0.22f),
                                    onLaunch = { bounds -> onLaunchApp(app, bounds) },
                                    onLongPress = { onLongPressApp(app) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        repeat(columns - rowApps.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            return@BoxWithConstraints
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isReorderMode) {
                Surface(
                    shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
                    color = cardColor,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "お気に入りの並び替え",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = bodyInk,
                        )
                        TextButton(
                            onClick = onExitReorderMode,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = "完了",
                                fontWeight = FontWeight.Medium,
                                color = accent,
                            )
                        }
                    }
                }
            }

            val itemsScrollModifier = if (isReorderMode && hasBoundedHeight) {
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            } else {
                Modifier.fillMaxWidth()
            }

            Column(
                modifier = itemsScrollModifier,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                displayList.forEachIndexed { index, app ->
                    key(app.appKey) {
                        FavoriteAppRow(
                            app = app,
                            index = index,
                            totalCount = displayList.size,
                            palette = palette,
                            monochromeIcons = monochromeIcons,
                            iconCache = iconCache,
                            iconLoader = iconLoader,
                            haptics = haptics,
                            isAmbient = isAmbient,
                            animationsEnabled = animationsEnabled,
                            isReorderMode = isReorderMode,
                            cardColor = cardColor,
                            borderColor = secondaryInk.copy(alpha = 0.22f),
                            onLaunch = { bounds -> onLaunchApp(app, bounds) },
                            onLongPress = { onLongPressApp(app) },
                            onMoveUp = {
                                val list = optimisticFavorites
                                val idx = list.indexOfFirst { it.appKey == app.appKey }
                                if (idx > 0) {
                                    val mutable = list.toMutableList()
                                    val moved = mutable.removeAt(idx)
                                    mutable.add(idx - 1, moved)
                                    optimisticFavorites = mutable
                                    latestOnReorderFavorites(mutable.map { it.appKey })
                                }
                            },
                            onMoveDown = {
                                val list = optimisticFavorites
                                val idx = list.indexOfFirst { it.appKey == app.appKey }
                                if (idx in 0 until list.lastIndex) {
                                    val mutable = list.toMutableList()
                                    val moved = mutable.removeAt(idx)
                                    mutable.add(idx + 1, moved)
                                    optimisticFavorites = mutable
                                    latestOnReorderFavorites(mutable.map { it.appKey })
                                }
                            },
                            onDragStep = { stepDelta ->
                                val list = optimisticFavorites
                                val idx = list.indexOfFirst { it.appKey == app.appKey }
                                if (idx != -1) {
                                    val target = (idx + stepDelta).coerceIn(0, list.lastIndex)
                                    if (target != idx) {
                                        val mutable = list.toMutableList()
                                        val moved = mutable.removeAt(idx)
                                        mutable.add(target, moved)
                                        optimisticFavorites = mutable
                                    }
                                }
                            },
                            onDragCommit = {
                                latestOnReorderFavorites(optimisticFavorites.map { it.appKey })
                            },
                            onDragCancelReset = {
                                optimisticFavorites = favorites
                            },
                            onReorderDragStateChanged = { dragging ->
                                latestOnReorderDragStateChanged(dragging)
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteAppRow(
    app: AppEntry,
    index: Int,
    totalCount: Int,
    palette: ResolvedScenePalette,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    haptics: MadoiroHaptics?,
    isAmbient: Boolean,
    animationsEnabled: Boolean,
    isReorderMode: Boolean,
    cardColor: Color,
    borderColor: Color,
    onLaunch: (Rect?) -> Unit,
    onLongPress: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDragStep: (Int) -> Unit,
    onDragCommit: () -> Unit,
    onDragCancelReset: () -> Unit,
    onReorderDragStateChanged: (Boolean) -> Unit,
) {
    val shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner)
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val interactionSource = remember { MutableInteractionSource() }
    val ripple = remember(accent, animationsEnabled) {
        LightRippleIndication(
            color = accent,
            bounded = true,
            animationsEnabled = animationsEnabled,
            cornerRadius = MadoiroShapeTokens.CardCorner,
        )
    }

    var rowBounds by remember { mutableStateOf<Rect?>(null) }
    var bloomTrigger by remember { mutableIntStateOf(0) }
    val bloomAlpha = remember { Animatable(0f) }

    LaunchedEffect(bloomTrigger, animationsEnabled) {
        if (bloomTrigger > 0) {
            if (animationsEnabled) {
                bloomAlpha.snapTo(0.28f)
                bloomAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 180, easing = MadoiroMotionEasing),
                )
            } else {
                bloomAlpha.snapTo(0f)
            }
        }
    }

    val density = LocalDensity.current
    val rowPitchPx = with(density) { 62.dp.toPx() }
    var dragAccumulatedPx by remember { mutableFloatStateOf(0f) }
    val latestOnDragStep by rememberUpdatedState(onDragStep)
    val latestOnDragCommit by rememberUpdatedState(onDragCommit)
    val latestOnDragCancelReset by rememberUpdatedState(onDragCancelReset)
    val latestOnReorderDragStateChanged by rememberUpdatedState(onReorderDragStateChanged)

    DisposableEffect(app.appKey, isReorderMode) {
        onDispose {
            latestOnReorderDragStateChanged(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                val nextRect = Rect(
                    b.left.roundToInt(),
                    b.top.roundToInt(),
                    b.right.roundToInt(),
                    b.bottom.roundToInt(),
                )
                if (nextRect != rowBounds) {
                    rowBounds = nextRect
                }
            }
            .coloredGlowShadow(
                glowColor = Color(palette.orbPrimaryArgb).copy(alpha = 0.16f),
                cornerRadius = MadoiroShapeTokens.CardCorner,
                elevation = 4.dp,
            )
            .fluentSurface(
                palette = palette,
                shape = shape,
                variant = FluentSurfaceVariant.ACRYLIC_CARD,
            )
            .clip(shape)
            .then(
                if (bloomAlpha.value > 0.001f) {
                    Modifier.background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(palette.orbPrimaryArgb).copy(alpha = bloomAlpha.value),
                                accent.copy(alpha = bloomAlpha.value),
                            ),
                        ),
                    )
                } else {
                    Modifier
                },
            )
            .then(
                if (!isReorderMode) {
                    Modifier.combinedClickable(
                        enabled = !isAmbient,
                        interactionSource = interactionSource,
                        indication = ripple,
                        role = Role.Button,
                        onClick = {
                            haptics?.favoriteTap()
                            bloomTrigger++
                            onLaunch(rowBounds)
                        },
                        onLongClick = onLongPress,
                    )
                } else {
                    Modifier
                },
            )
            .semantics {
                if (isAmbient) disabled()
            }
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIconTile(
                app = app,
                palette = palette,
                monochromeIcons = monochromeIcons,
                iconCache = iconCache,
                iconLoader = iconLoader,
                size = 44.dp,
            )
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = bodyInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (isReorderMode) {
                ReorderActionButton(
                    label = "上へ",
                    contentDescription = "${app.label}を上へ",
                    enabled = index > 0,
                    accent = accent,
                    secondaryInk = secondaryInk,
                    onClick = onMoveUp,
                )
                ReorderActionButton(
                    label = "下へ",
                    contentDescription = "${app.label}を下へ",
                    enabled = index < totalCount - 1,
                    accent = accent,
                    secondaryInk = secondaryInk,
                    onClick = onMoveDown,
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .pointerInput(app.appKey) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    dragAccumulatedPx = 0f
                                    latestOnReorderDragStateChanged(true)
                                },
                                onDragEnd = {
                                    dragAccumulatedPx = 0f
                                    latestOnDragCommit()
                                    latestOnReorderDragStateChanged(false)
                                },
                                onDragCancel = {
                                    dragAccumulatedPx = 0f
                                    latestOnDragCancelReset()
                                    latestOnReorderDragStateChanged(false)
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragAccumulatedPx += dragAmount
                                    var steps = 0
                                    while (dragAccumulatedPx >= rowPitchPx) {
                                        dragAccumulatedPx -= rowPitchPx
                                        steps++
                                    }
                                    while (dragAccumulatedPx <= -rowPitchPx) {
                                        dragAccumulatedPx += rowPitchPx
                                        steps--
                                    }
                                    if (steps != 0) {
                                        latestOnDragStep(steps)
                                    }
                                },
                            )
                        }
                        .semantics { contentDescription = "${app.label}をドラッグして移動" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MadoiroIcons.DragHandleIcon,
                        contentDescription = null,
                        tint = secondaryInk,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReorderActionButton(
    label: String,
    contentDescription: String,
    enabled: Boolean,
    accent: Color,
    secondaryInk: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner)
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .border(
                width = 1.dp,
                color = if (enabled) accent.copy(alpha = 0.55f) else secondaryInk.copy(alpha = 0.2f),
                shape = shape,
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                this.contentDescription = contentDescription
                if (!enabled) disabled()
            }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = if (enabled) accent else secondaryInk.copy(alpha = 0.45f),
        )
    }
}

@Composable
fun EmptyFavoritesGuideCard(
    palette: ResolvedScenePalette,
    isAmbient: Boolean,
    animationsEnabled: Boolean,
    nonAmbientUiAlpha: Float,
    onChooseApps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)
    val borderColor = Color(palette.secondaryInkArgb).copy(alpha = 0.22f)
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val onAccent = Color(palette.onAccentArgb)

    val buttonInteraction = remember { MutableInteractionSource() }
    val buttonRipple = remember(onAccent, animationsEnabled) {
        LightRippleIndication(
            color = onAccent,
            bounded = true,
            animationsEnabled = animationsEnabled,
        )
    }

    val cardShape = RoundedCornerShape(MadoiroShapeTokens.CardCorner)
    Surface(
        shape = cardShape,
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .alpha(nonAmbientUiAlpha)
            .coloredGlowShadow(
                glowColor = accent.copy(alpha = 0.24f),
                cornerRadius = MadoiroShapeTokens.CardCorner,
                elevation = 8.dp,
            )
            .fluentSurface(
                palette = palette,
                shape = cardShape,
                variant = FluentSurfaceVariant.ACRYLIC_CARD,
            ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "よく使うアプリをここに置けます",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = bodyInk,
            )
            Text(
                text = "1タップで開くアプリを5件ほど並べるのがおすすめです",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Normal,
                color = secondaryInk,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Surface(
                shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
                color = accent,
                contentColor = onAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(MadoiroShapeTokens.CardCorner))
                    .clickable(
                        enabled = !isAmbient,
                        interactionSource = buttonInteraction,
                        indication = buttonRipple,
                        role = Role.Button,
                        onClick = onChooseApps,
                    )
                    .semantics {
                        if (isAmbient) disabled()
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = MadoiroIcons.PlusIcon,
                        contentDescription = null,
                        tint = onAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "アプリを選ぶ",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = onAccent,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteIconTile(
    app: AppEntry,
    index: Int,
    palette: ResolvedScenePalette,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    haptics: MadoiroHaptics?,
    isAmbient: Boolean,
    animationsEnabled: Boolean,
    cardColor: Color,
    borderColor: Color,
    onLaunch: (Rect?) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner)
    val accent = Color(palette.accentArgb)
    val interactionSource = remember { MutableInteractionSource() }
    val ripple = remember(accent, animationsEnabled) {
        LightRippleIndication(
            color = accent,
            bounded = true,
            animationsEnabled = animationsEnabled,
            cornerRadius = MadoiroShapeTokens.CardCorner,
        )
    }
    var tileBounds by remember { mutableStateOf<Rect?>(null) }

    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 56.dp)
            .testTag("favorite_icon_tile_$index")
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                val nextRect = Rect(
                    b.left.roundToInt(),
                    b.top.roundToInt(),
                    b.right.roundToInt(),
                    b.bottom.roundToInt(),
                )
                if (nextRect != tileBounds) {
                    tileBounds = nextRect
                }
            }
            .coloredGlowShadow(
                glowColor = Color(palette.orbPrimaryArgb).copy(alpha = 0.16f),
                cornerRadius = MadoiroShapeTokens.CardCorner,
                elevation = 4.dp,
            )
            .fluentSurface(
                palette = palette,
                shape = shape,
                variant = FluentSurfaceVariant.ACRYLIC_CARD,
            )
            .clip(shape)
            .combinedClickable(
                enabled = !isAmbient,
                interactionSource = interactionSource,
                indication = ripple,
                role = Role.Button,
                onClick = {
                    haptics?.favoriteTap()
                    onLaunch(tileBounds)
                },
                onLongClick = onLongPress,
            )
            .semantics {
                contentDescription = app.label
                if (isAmbient) disabled()
            }
            .padding(6.dp),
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
