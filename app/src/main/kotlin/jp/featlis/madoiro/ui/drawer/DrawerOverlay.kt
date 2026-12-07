package jp.featlis.madoiro.ui.drawer

import android.graphics.Rect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.data.haptics.MadoiroHaptics
import jp.featlis.madoiro.data.icon.AppIconCache
import jp.featlis.madoiro.data.icon.AppIconLoader
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppFilter
import jp.featlis.madoiro.domain.model.DrawerViewMode
import jp.featlis.madoiro.domain.search.IndexBucketResolver
import jp.featlis.madoiro.ui.light.BeppuBayBackdrop
import jp.featlis.madoiro.ui.light.FluentSurfaceVariant
import jp.featlis.madoiro.ui.light.LightRippleIndication
import jp.featlis.madoiro.ui.light.fluentSurface
import jp.featlis.madoiro.ui.theme.MadoiroIcons
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private sealed interface DrawerItem {
    val stableKey: String

    data class SectionHeader(val bucket: String) : DrawerItem {
        override val stableKey: String = "header_$bucket"
    }

    data class AppRow(val app: AppEntry) : DrawerItem {
        override val stableKey: String =
            "app_${app.appKey.packageName}_${app.appKey.className}_${app.appKey.userSerialNumber}"
    }
}

@Composable
fun DrawerOverlay(
    apps: List<AppEntry>,
    palette: ResolvedScenePalette,
    viewMode: DrawerViewMode,
    filter: AppFilter,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    haptics: MadoiroHaptics?,
    animationsEnabled: Boolean,
    isTouchExplorationEnabled: Boolean,
    initialBucket: String?,
    onClose: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onChangeViewMode: (DrawerViewMode) -> Unit,
    onChangeFilter: (AppFilter) -> Unit,
    onLaunchApp: (AppEntry, Rect?) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    showInternalIndexBar: Boolean = true,
    externalScrubBucket: String? = null,
    externalScrubRevision: Int = 0,
    showBackdrop: Boolean = true,
    onPullCloseProgress: (Float) -> Unit = {},
    onPullCloseEnd: (Boolean) -> Unit = {},
) {
    val filteredApps = remember(apps, filter) {
        val visible = apps.filter { !it.isHidden }
        when (filter) {
            AppFilter.ALL -> visible
            AppFilter.FAVORITES -> visible
                .filter { it.isFavorite }
                .sortedBy { it.favoriteOrder ?: Int.MAX_VALUE }
            AppFilter.RECENT -> visible
                .filter { it.lastLaunchedAtMs > 0L }
                .sortedByDescending { it.lastLaunchedAtMs }
            AppFilter.MOST_USED -> visible
                .filter { it.launchCount > 0 }
                .sortedWith(
                    compareByDescending<AppEntry> { it.launchCount }
                        .thenByDescending { it.lastLaunchedAtMs },
                )
        }
    }

    val drawerItems = remember(filteredApps, filter) {
        if (filter == AppFilter.ALL) {
            buildList<DrawerItem> {
                val grouped = filteredApps.groupBy { it.indexBucket }
                IndexBucketResolver.ORDERED_BUCKETS.forEach { bucket ->
                    val bucketApps = grouped[bucket].orEmpty()
                    if (bucketApps.isNotEmpty()) {
                        add(DrawerItem.SectionHeader(bucket))
                        bucketApps.forEach { add(DrawerItem.AppRow(it)) }
                    }
                }
            }
        } else {
            filteredApps.map { DrawerItem.AppRow(it) }
        }
    }

    val activeBuckets = remember(drawerItems) {
        drawerItems.filterIsInstance<DrawerItem.SectionHeader>().map { it.bucket }
    }
    val bucketIndexMap = remember(drawerItems) {
        buildMap {
            drawerItems.forEachIndexed { idx, item ->
                if (item is DrawerItem.SectionHeader) {
                    put(item.bucket, idx)
                }
            }
        }
    }

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    var lastViewMode by remember { mutableStateOf(viewMode) }
    var lastHandledInitialBucket by remember { mutableStateOf<String?>(null) }

    fun scrollToBucket(bucket: String) {
        val targetIndex = bucketIndexMap[bucket] ?: return
        scope.launch {
            if (viewMode == DrawerViewMode.LIST) {
                if (animationsEnabled) {
                    listState.animateScrollToItem(targetIndex)
                } else {
                    listState.scrollToItem(targetIndex)
                }
            } else {
                if (animationsEnabled) {
                    gridState.animateScrollToItem(targetIndex)
                } else {
                    gridState.scrollToItem(targetIndex)
                }
            }
        }
    }

    LaunchedEffect(viewMode) {
        if (lastViewMode != viewMode) {
            val anchorIndex = if (lastViewMode == DrawerViewMode.LIST) {
                listState.firstVisibleItemIndex
            } else {
                gridState.firstVisibleItemIndex
            }
            lastViewMode = viewMode
            val clamped = anchorIndex.coerceIn(0, (drawerItems.size - 1).coerceAtLeast(0))
            if (viewMode == DrawerViewMode.LIST) {
                listState.scrollToItem(clamped)
            } else {
                gridState.scrollToItem(clamped)
            }
        }
    }

    LaunchedEffect(initialBucket, bucketIndexMap) {
        if (initialBucket != null &&
            initialBucket != lastHandledInitialBucket &&
            filter == AppFilter.ALL
        ) {
            val targetIndex = bucketIndexMap[initialBucket]
            if (targetIndex != null) {
                lastHandledInitialBucket = initialBucket
                if (viewMode == DrawerViewMode.LIST) {
                    listState.scrollToItem(targetIndex)
                } else {
                    gridState.scrollToItem(targetIndex)
                }
            }
        } else if (initialBucket == null) {
            lastHandledInitialBucket = null
        }
    }

    LaunchedEffect(externalScrubBucket, externalScrubRevision, viewMode, filter, bucketIndexMap) {
        val scrubBucket = externalScrubBucket
        if (scrubBucket != null && filter == AppFilter.ALL) {
            val targetIndex = bucketIndexMap[scrubBucket]
            if (targetIndex != null) {
                if (viewMode == DrawerViewMode.LIST) {
                    listState.scrollToItem(targetIndex)
                } else {
                    gridState.scrollToItem(targetIndex)
                }
            }
        }
    }

    val density = LocalDensity.current
    val closeThresholdPx = with(density) { 72.dp.toPx() }
    var overscrollPullPx by remember { mutableFloatStateOf(0f) }
    val latestOnClose by rememberUpdatedState(onClose)
    val latestOnPullCloseProgress by rememberUpdatedState(onPullCloseProgress)
    val latestOnPullCloseEnd by rememberUpdatedState(onPullCloseEnd)

    DisposableEffect(Unit) {
        onDispose {
            if (overscrollPullPx > 0f) {
                overscrollPullPx = 0f
                latestOnPullCloseProgress(0f)
                latestOnPullCloseEnd(false)
            }
        }
    }

    val pullToCloseConnection = remember(viewMode, closeThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && overscrollPullPx > 0f && available.y < 0f) {
                    val consumedY = available.y.coerceAtLeast(-overscrollPullPx)
                    overscrollPullPx = (overscrollPullPx + consumedY).coerceAtLeast(0f)
                    latestOnPullCloseProgress((overscrollPullPx / closeThresholdPx).coerceIn(0f, 1f))
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    val atTop = if (viewMode == DrawerViewMode.LIST) {
                        listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                    } else {
                        gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
                    }
                    if (atTop) {
                        overscrollPullPx = (overscrollPullPx + available.y).coerceAtMost(closeThresholdPx * 1.25f)
                        val progress = (overscrollPullPx / closeThresholdPx).coerceIn(0f, 1f)
                        latestOnPullCloseProgress(progress)
                        if (overscrollPullPx >= closeThresholdPx) {
                            overscrollPullPx = 0f
                            latestOnPullCloseEnd(true)
                            latestOnClose()
                        }
                        return Offset(0f, available.y)
                    }
                } else if (consumed.y < 0f && overscrollPullPx > 0f) {
                    overscrollPullPx = 0f
                    latestOnPullCloseProgress(0f)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (overscrollPullPx > 0f) {
                    val shouldClose = overscrollPullPx >= closeThresholdPx
                    overscrollPullPx = 0f
                    latestOnPullCloseProgress(0f)
                    latestOnPullCloseEnd(shouldClose)
                    if (shouldClose) {
                        latestOnClose()
                        return available
                    }
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (overscrollPullPx > 0f) {
                    overscrollPullPx = 0f
                    latestOnPullCloseProgress(0f)
                    latestOnPullCloseEnd(false)
                }
                return Velocity.Zero
            }
        }
    }

    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        val isLandscape = maxWidth > maxHeight
        val gridColumns = if (isLandscape) 6 else 4

        if (showBackdrop) {
            BeppuBayBackdrop(
                palette = palette,
                horizonYRatio = if (isLandscape) 0.46f else 0.42f,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(palette.scrimArgb).copy(alpha = if (showBackdrop) 0.36f else 0.50f))
                .pointerInput(Unit) {
                    detectTapGestures {}
                },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(top = 8.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DrawerIconAction(
                    contentDescription = "ドロワーを閉じる",
                    accent = accent,
                    animationsEnabled = animationsEnabled,
                    onClick = onClose,
                ) {
                    Icon(
                        imageVector = MadoiroIcons.CloseIcon,
                        contentDescription = null,
                        tint = bodyInk,
                        modifier = Modifier.size(22.dp),
                    )
                }

                val drawerSearchShape = RoundedCornerShape(MadoiroShapeTokens.OuterCorner)
                Surface(
                    shape = drawerSearchShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .fluentSurface(
                            palette = palette,
                            shape = drawerSearchShape,
                            variant = FluentSurfaceVariant.ACRYLIC_CARD,
                        )
                        .clip(drawerSearchShape)
                        .clickable(role = Role.Button, onClick = onOpenSearch),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = MadoiroIcons.SearchIcon,
                            contentDescription = null,
                            tint = Color(palette.hintInkArgb),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "さがす",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(palette.hintInkArgb),
                            maxLines = 1,
                        )
                    }
                }

                val nextMode = if (viewMode == DrawerViewMode.LIST) {
                    DrawerViewMode.GRID
                } else {
                    DrawerViewMode.LIST
                }
                DrawerIconAction(
                    contentDescription = if (viewMode == DrawerViewMode.LIST) {
                        "グリッド表示に切り替え"
                    } else {
                        "リスト表示に切り替え"
                    },
                    accent = accent,
                    animationsEnabled = animationsEnabled,
                    onClick = { onChangeViewMode(nextMode) },
                ) {
                    Icon(
                        imageVector = if (viewMode == DrawerViewMode.LIST) {
                            MadoiroIcons.GridViewIcon
                        } else {
                            MadoiroIcons.ListViewIcon
                        },
                        contentDescription = null,
                        tint = bodyInk,
                        modifier = Modifier.size(20.dp),
                    )
                }

                DrawerIconAction(
                    contentDescription = "見た目と診断を開く",
                    accent = accent,
                    animationsEnabled = animationsEnabled,
                    onClick = onOpenSettings,
                ) {
                    Icon(
                        imageVector = MadoiroIcons.TuneIcon,
                        contentDescription = null,
                        tint = secondaryInk,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 4 Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val filterOptions = listOf(
                    AppFilter.ALL to "すべて",
                    AppFilter.FAVORITES to "お気に入り",
                    AppFilter.RECENT to "最近",
                    AppFilter.MOST_USED to "よく使う",
                )
                filterOptions.forEach { (itemFilter, label) ->
                    val isSelected = itemFilter == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = { onChangeFilter(itemFilter) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) accent else secondaryInk.copy(alpha = 0.28f),
                        ),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = cardColor.copy(alpha = 0.72f),
                            labelColor = bodyInk,
                            selectedContainerColor = accent.copy(alpha = 0.18f),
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

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .nestedScroll(pullToCloseConnection),
            ) {
                if (drawerItems.isEmpty()) {
                    val emptyMsg = when (filter) {
                        AppFilter.ALL -> "表示できるアプリがありません"
                        AppFilter.FAVORITES -> "お気に入りはまだ登録されていません"
                        AppFilter.RECENT, AppFilter.MOST_USED -> "まだ起動履歴がありません"
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = emptyMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryInk,
                        )
                    }
                } else if (viewMode == DrawerViewMode.LIST) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("drawer_list"),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = if (filter == AppFilter.ALL) 56.dp else 16.dp,
                            top = 4.dp,
                            bottom = 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = drawerItems,
                            key = { it.stableKey },
                        ) { item ->
                            when (item) {
                                is DrawerItem.SectionHeader -> {
                                    Text(
                                        text = item.bucket,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                                    )
                                }

                                is DrawerItem.AppRow -> {
                                    DrawerListAppRow(
                                        app = item.app,
                                        palette = palette,
                                        monochromeIcons = monochromeIcons,
                                        iconCache = iconCache,
                                        iconLoader = iconLoader,
                                        animationsEnabled = animationsEnabled,
                                        onLaunch = { bounds -> onLaunchApp(item.app, bounds) },
                                        onLongPress = { onLongPressApp(item.app) },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(gridColumns),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("drawer_grid_${gridColumns}col"),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = if (filter == AppFilter.ALL) 56.dp else 16.dp,
                            top = 4.dp,
                            bottom = 24.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = drawerItems,
                            key = { it.stableKey },
                            span = { item ->
                                when (item) {
                                    is DrawerItem.SectionHeader -> GridItemSpan(gridColumns)
                                    is DrawerItem.AppRow -> GridItemSpan(1)
                                }
                            },
                        ) { item ->
                            when (item) {
                                is DrawerItem.SectionHeader -> {
                                    Text(
                                        text = item.bucket,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                                    )
                                }

                                is DrawerItem.AppRow -> {
                                    DrawerGridAppCell(
                                        app = item.app,
                                        palette = palette,
                                        monochromeIcons = monochromeIcons,
                                        iconCache = iconCache,
                                        iconLoader = iconLoader,
                                        animationsEnabled = animationsEnabled,
                                        onLaunch = { bounds -> onLaunchApp(item.app, bounds) },
                                        onLongPress = { onLongPressApp(item.app) },
                                    )
                                }
                            }
                        }
                    }
                }

                if (showInternalIndexBar && filter == AppFilter.ALL && activeBuckets.isNotEmpty()) {
                    AlphabetIndexBar(
                        activeBuckets = activeBuckets,
                        palette = palette,
                        haptics = haptics,
                        isTouchExplorationEnabled = isTouchExplorationEnabled,
                        onSelectBucket = ::scrollToBucket,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerListAppRow(
    app: AppEntry,
    palette: ResolvedScenePalette,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    animationsEnabled: Boolean,
    onLaunch: (Rect?) -> Unit,
    onLongPress: () -> Unit,
) {
    val shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner)
    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)
    val borderColor = Color(palette.secondaryInkArgb).copy(alpha = 0.20f)
    val bodyInk = Color(palette.bodyInkArgb)
    val interactionSource = remember { MutableInteractionSource() }
    val ripple = remember(palette.accentArgb, animationsEnabled) {
        LightRippleIndication(
            color = Color(palette.accentArgb),
            bounded = true,
            animationsEnabled = animationsEnabled,
        )
    }
    var rowBounds by remember { mutableStateOf<Rect?>(null) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                val next = Rect(
                    b.left.roundToInt(),
                    b.top.roundToInt(),
                    b.right.roundToInt(),
                    b.bottom.roundToInt(),
                )
                if (next != rowBounds) {
                    rowBounds = next
                }
            }
            .clip(shape)
            .background(cardColor)
            .border(1.dp, borderColor, shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple,
                role = Role.Button,
                onClick = { onLaunch(rowBounds) },
                onLongClick = onLongPress,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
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
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = bodyInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerGridAppCell(
    app: AppEntry,
    palette: ResolvedScenePalette,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    animationsEnabled: Boolean,
    onLaunch: (Rect?) -> Unit,
    onLongPress: () -> Unit,
) {
    val shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner)
    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha * 0.72f)
    val bodyInk = Color(palette.bodyInkArgb)
    val interactionSource = remember { MutableInteractionSource() }
    val ripple = remember(palette.accentArgb, animationsEnabled) {
        LightRippleIndication(
            color = Color(palette.accentArgb),
            bounded = true,
            animationsEnabled = animationsEnabled,
        )
    }
    var cellBounds by remember { mutableStateOf<Rect?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                val next = Rect(
                    b.left.roundToInt(),
                    b.top.roundToInt(),
                    b.right.roundToInt(),
                    b.bottom.roundToInt(),
                )
                if (next != cellBounds) {
                    cellBounds = next
                }
            }
            .clip(shape)
            .background(cardColor)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple,
                role = Role.Button,
                onClick = { onLaunch(cellBounds) },
                onLongClick = onLongPress,
            )
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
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
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Normal,
            color = bodyInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DrawerIconAction(
    contentDescription: String,
    accent: Color,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val ripple = remember(accent, animationsEnabled) {
        LightRippleIndication(
            color = accent,
            bounded = true,
            animationsEnabled = animationsEnabled,
        )
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(MadoiroShapeTokens.TileCorner))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center,
    ) {
        icon()
    }
}
