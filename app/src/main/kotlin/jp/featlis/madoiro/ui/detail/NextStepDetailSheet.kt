package jp.featlis.madoiro.ui.detail

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.ui.light.FluentSurfaceVariant
import jp.featlis.madoiro.ui.light.coloredGlowShadow
import jp.featlis.madoiro.ui.light.fluentSurface
import jp.featlis.madoiro.domain.context.NextStepRuleEngine
import jp.featlis.madoiro.domain.model.CalendarEventItem
import jp.featlis.madoiro.domain.model.CalendarReadResult
import jp.featlis.madoiro.domain.model.WeatherSnapshot
import jp.featlis.madoiro.domain.model.WmoWeatherCode
import jp.featlis.madoiro.ui.theme.MadoiroIcons
import jp.featlis.madoiro.ui.theme.MadoiroMotionEasing
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NextStepDetailSheet(
    palette: ResolvedScenePalette,
    nowMillis: Long,
    calendarResult: CalendarReadResult,
    weatherSnapshot: WeatherSnapshot?,
    isRefreshingWeather: Boolean,
    onDismiss: () -> Unit,
    onRefreshWeather: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    zoneId: ZoneId = ZoneId.systemDefault(),
    revealProgress: Float = 1f,
    revealProgressProvider: (() -> Float)? = null,
    animationsEnabled: Boolean = true,
    onSyncRevealProgress: ((Float) -> Unit)? = null,
) {
    val cardBg = Color(palette.cardSurfaceArgb)
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 64.dp.toPx() }
    val dismissFlingVelocityPx = with(density) { 1200.dp.toPx() }
    val minFlingPullPx = with(density) { 12.dp.toPx() }
    var sheetHeightPx by remember { mutableIntStateOf(0) }
    val dragDismissOffsetY = remember { Animatable(0f) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestOnSyncRevealProgress by rememberUpdatedState(onSyncRevealProgress)
    val latestAnimationsEnabled by rememberUpdatedState(animationsEnabled)
    val resolveReveal = remember(revealProgressProvider, revealProgress) {
        { (revealProgressProvider?.invoke() ?: revealProgress).coerceIn(0f, 1f) }
    }

    suspend fun commitSyncedDismiss() {
        val hPx = sheetHeightPx.toFloat().coerceAtLeast(1f)
        val syncedReveal = (resolveReveal() + dragDismissOffsetY.value / hPx).coerceIn(0f, 1f)
        latestOnSyncRevealProgress?.invoke(syncedReveal)
        dragDismissOffsetY.snapTo(0f)
        latestOnDismiss()
    }

    suspend fun animateReturnToOpen() {
        if (dragDismissOffsetY.value == 0f) return
        if (latestAnimationsEnabled) {
            dragDismissOffsetY.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 200, easing = MadoiroMotionEasing),
            )
        } else {
            dragDismissOffsetY.snapTo(0f)
        }
    }

    val closeConnection = remember(dismissThresholdPx, dismissFlingVelocityPx, minFlingPullPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val current = dragDismissOffsetY.value
                if (source == NestedScrollSource.UserInput && current < 0f && available.y > 0f) {
                    val consumed = available.y.coerceAtMost(-current)
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        dragDismissOffsetY.snapTo((current + consumed).coerceAtMost(0f))
                    }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f) {
                    val atBottom = scrollState.value >= scrollState.maxValue
                    if (atBottom) {
                        val next = (dragDismissOffsetY.value + available.y).coerceAtMost(0f)
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            dragDismissOffsetY.snapTo(next)
                        }
                        return Offset(0f, available.y)
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val offset = dragDismissOffsetY.value
                if (offset <= -dismissThresholdPx ||
                    (offset < -minFlingPullPx && available.y < -dismissFlingVelocityPx)
                ) {
                    commitSyncedDismiss()
                    return available
                }
                animateReturnToOpen()
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                animateReturnToOpen()
                return Velocity.Zero
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
    ) {
        val isLandscapeWide = maxWidth >= 640.dp && maxWidth > maxHeight
        val maxSheetHeight = maxHeight * 0.90f
        val maxSheetWidth = if (isLandscapeWide) 780.dp else 600.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val reveal = resolveReveal()
                    if (reveal > 0.001f) {
                        drawRect(Color.Black.copy(alpha = 0.45f * reveal))
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { latestOnDismiss() }
                },
        )

        val sheetShape = RoundedCornerShape(
            bottomStart = MadoiroShapeTokens.OuterCorner,
            bottomEnd = MadoiroShapeTokens.OuterCorner,
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .widthIn(max = maxSheetWidth)
                .height(maxSheetHeight)
                .onSizeChanged {
                    sheetHeightPx = it.height
                }
                .graphicsLayer {
                    val heightPx = if (sheetHeightPx > 0) sheetHeightPx.toFloat() else size.height
                    translationY = -(1f - resolveReveal()) * heightPx + dragDismissOffsetY.value
                }
                .coloredGlowShadow(
                    glowColor = Color(palette.orbPrimaryArgb).copy(alpha = 0.24f),
                    cornerRadius = MadoiroShapeTokens.OuterCorner,
                    elevation = 12.dp,
                )
                .fluentSurface(
                    palette = palette,
                    shape = sheetShape,
                    variant = FluentSurfaceVariant.ACRYLIC_SHEET,
                ),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(Unit) {
                        detectTapGestures { }
                    },
            )
            CompositionLocalProvider(LocalContentColor provides bodyInk) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "予定・天気",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = bodyInk,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = true)
                            .fillMaxWidth()
                            .nestedScroll(closeConnection)
                            .verticalScroll(scrollState)
                            .padding(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (isLandscapeWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    TodayEventsBlock(
                                        palette = palette,
                                        nowMillis = nowMillis,
                                        calendarResult = calendarResult,
                                        onRequestCalendarPermission = onRequestCalendarPermission,
                                        zoneId = zoneId,
                                    )
                                    TomorrowFirstEventBlock(
                                        palette = palette,
                                        calendarResult = calendarResult,
                                        zoneId = zoneId,
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    WeatherDetailsBlock(
                                        palette = palette,
                                        weatherSnapshot = weatherSnapshot,
                                        isRefreshing = isRefreshingWeather,
                                        onRefresh = onRefreshWeather,
                                        zoneId = zoneId,
                                    )
                                }
                            }
                        } else {
                            TodayEventsBlock(
                                palette = palette,
                                nowMillis = nowMillis,
                                calendarResult = calendarResult,
                                onRequestCalendarPermission = onRequestCalendarPermission,
                                zoneId = zoneId,
                            )
                            WeatherDetailsBlock(
                                palette = palette,
                                weatherSnapshot = weatherSnapshot,
                                isRefreshing = isRefreshingWeather,
                                onRefresh = onRefreshWeather,
                                zoneId = zoneId,
                            )
                            TomorrowFirstEventBlock(
                                palette = palette,
                                calendarResult = calendarResult,
                                zoneId = zoneId,
                            )
                        }
                    }

                    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("detail_sheet_drag_handle")
                            .onGloballyPositioned { handleCoords = it }
                            .pointerInput(dismissThresholdPx, dismissFlingVelocityPx, minFlingPullPx) {
                                val touchSlop = viewConfiguration.touchSlop
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val velocityTracker = VelocityTracker()
                                    val downRootPos = handleCoords?.localToRoot(down.position) ?: down.position
                                    var prevRootY = downRootPos.y
                                    velocityTracker.addPosition(down.uptimeMillis, downRootPos)
                                    var hasDragged = false
                                    var totalDy = 0f
                                    var completedNormally = false

                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: event.changes.firstOrNull()
                                                ?: break
                                            val rootPos = handleCoords?.localToRoot(change.position) ?: change.position
                                            val deltaY = rootPos.y - prevRootY
                                            prevRootY = rootPos.y
                                            velocityTracker.addPosition(change.uptimeMillis, rootPos)

                                            if (!change.pressed) {
                                                completedNormally = !change.isConsumed
                                                if (hasDragged) change.consume()
                                                break
                                            }

                                            totalDy += deltaY
                                            if (!hasDragged && abs(totalDy) > touchSlop) {
                                                hasDragged = true
                                            }
                                            if (hasDragged) {
                                                change.consume()
                                                val next = (dragDismissOffsetY.value + deltaY).coerceAtMost(0f)
                                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                    dragDismissOffsetY.snapTo(next)
                                                }
                                            }
                                        }
                                    } finally {
                                        if (!hasDragged && completedNormally) {
                                            latestOnDismiss()
                                        } else if (hasDragged) {
                                            val velY = velocityTracker.calculateVelocity().y
                                            val offset = dragDismissOffsetY.value
                                            val shouldDismiss = completedNormally && (
                                                offset <= -dismissThresholdPx ||
                                                    (offset < -minFlingPullPx && velY < -dismissFlingVelocityPx)
                                                )
                                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                if (shouldDismiss) {
                                                    commitSyncedDismiss()
                                                } else {
                                                    animateReturnToOpen()
                                                }
                                            }
                                        } else {
                                            scope.launch { animateReturnToOpen() }
                                        }
                                    }
                                }
                            }
                            .semantics(mergeDescendants = true) {
                                role = Role.Button
                                contentDescription = "予定と天気シートを閉じる"
                                onClick {
                                    latestOnDismiss()
                                    true
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(percent = 50))
                                .background(secondaryInk.copy(alpha = 0.42f)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayEventsBlock(
    palette: ResolvedScenePalette,
    nowMillis: Long,
    calendarResult: CalendarReadResult,
    onRequestCalendarPermission: () -> Unit,
    zoneId: ZoneId,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)

    DetailBlockCard(palette = palette, title = "今日の残りの予定") {
        when (calendarResult) {
            CalendarReadResult.PermissionDenied -> {
                OutlinedButton(
                    onClick = onRequestCalendarPermission,
                    shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "カレンダーと連携すると次の予定を表示できます",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            is CalendarReadResult.Error -> {
                Text(
                    text = "予定を読み込めませんでした",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryInk,
                )
            }

            is CalendarReadResult.Events -> {
                val split = NextStepRuleEngine.classifyTodayEvents(calendarResult.todayEvents, nowMillis)
                if (split.allDayToday.isEmpty() && split.inProgressEvents.isEmpty() && split.upcomingToday.isEmpty()) {
                    Text(
                        text = "今日の残りの予定はありません",
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryInk,
                    )
                } else {
                    split.allDayToday.forEach { allDayEvent ->
                        CalendarEventRow(
                            timeLabel = "終日",
                            event = allDayEvent,
                            accentHighlight = false,
                            bodyInk = bodyInk,
                            secondaryInk = secondaryInk,
                            accent = accent,
                        )
                    }
                    split.inProgressEvents.forEach { active ->
                        val endText = NextStepRuleEngine.formatEpochHhMm(active.endMillis, zoneId)
                        CalendarEventRow(
                            timeLabel = "進行中 〜$endText",
                            event = active,
                            accentHighlight = true,
                            bodyInk = bodyInk,
                            secondaryInk = secondaryInk,
                            accent = accent,
                        )
                    }
                    split.upcomingToday.forEach { item ->
                        val startText = NextStepRuleEngine.formatEpochHhMm(item.startMillis, zoneId)
                        val endText = NextStepRuleEngine.formatEpochHhMm(item.endMillis, zoneId)
                        CalendarEventRow(
                            timeLabel = "${startText}〜$endText",
                            event = item,
                            accentHighlight = false,
                            bodyInk = bodyInk,
                            secondaryInk = secondaryInk,
                            accent = accent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarEventRow(
    timeLabel: String,
    event: CalendarEventItem,
    accentHighlight: Boolean,
    bodyInk: Color,
    secondaryInk: Color,
    accent: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = if (accentHighlight) accent.copy(alpha = 0.12f) else secondaryInk.copy(alpha = 0.06f),
                shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = "$timeLabel · ${event.title}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = bodyInk,
        )
        event.location?.let { loc ->
            Text(
                text = loc,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WeatherDetailsBlock(
    palette: ResolvedScenePalette,
    weatherSnapshot: WeatherSnapshot?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    zoneId: ZoneId,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)

    DetailBlockCard(palette = palette, title = "天気の詳細") {
        if (weatherSnapshot == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "天気情報を取得できません（オフライン）",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryInk,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                    border = BorderStroke(1.dp, accent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = if (isRefreshing) "更新中" else "更新",
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        } else {
            val desc = WmoWeatherCode.describe(weatherSnapshot.weatherCode)
            val fetchedHhMm = NextStepRuleEngine.formatEpochHhMm(weatherSnapshot.fetchedAtMs, zoneId)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = weatherSnapshot.locationLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryInk,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = MadoiroIcons.weatherIcon(desc.iconKind),
                            contentDescription = desc.labelJa,
                            tint = bodyInk,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "${weatherSnapshot.temperatureC.roundToInt()}° ${desc.labelJa}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = bodyInk,
                        )
                    }
                    Text(
                        text = "最高 ${weatherSnapshot.tempMaxC.roundToInt()}° / 最低 ${weatherSnapshot.tempMinC.roundToInt()}°",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryInk,
                    )
                }
                OutlinedButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                    border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.35f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = bodyInk),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = if (isRefreshing) "更新中" else "更新",
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            if (weatherSnapshot.hourly.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    weatherSnapshot.hourly.take(6).forEach { hourItem ->
                        val hourDesc = WmoWeatherCode.describe(hourItem.weatherCode)
                        Column(
                            modifier = Modifier
                                .background(
                                    color = secondaryInk.copy(alpha = 0.06f),
                                    shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = hourItem.hourLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryInk,
                            )
                            Icon(
                                imageVector = MadoiroIcons.weatherIcon(hourDesc.iconKind),
                                contentDescription = hourDesc.labelJa,
                                tint = bodyInk,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "${hourItem.temperatureC.roundToInt()}°",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = bodyInk,
                            )
                            Text(
                                text = "${hourItem.precipitationProbability}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryInk,
                            )
                        }
                    }
                }
            }

            val cacheSuffix = if (weatherSnapshot.isFromCacheFallback) "（オフラインキャッシュ）" else ""
            Text(
                text = "取得時刻: $fetchedHhMm$cacheSuffix",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryInk,
            )
        }

        // Mandatory Open-Meteo CC BY 4.0 Attribution (display only)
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
}

@Composable
private fun TomorrowFirstEventBlock(
    palette: ResolvedScenePalette,
    calendarResult: CalendarReadResult,
    zoneId: ZoneId,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)

    DetailBlockCard(palette = palette, title = "明日の最初の予定") {
        when (calendarResult) {
            CalendarReadResult.PermissionDenied -> {
                Text(
                    text = "カレンダー未連携",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryInk,
                )
            }
            is CalendarReadResult.Error -> {
                Text(
                    text = "予定を読み込めませんでした",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryInk,
                )
            }
            is CalendarReadResult.Events -> {
                val allDayTomorrow = calendarResult.tomorrowEvents.filter { it.isAllDay }
                val firstTimed = calendarResult.tomorrowEvents
                    .asSequence()
                    .filter { !it.isAllDay }
                    .sortedWith(
                        compareBy<CalendarEventItem> { it.startMillis }
                            .thenBy { it.endMillis }
                            .thenBy { it.id },
                    )
                    .firstOrNull()
                if (allDayTomorrow.isEmpty() && firstTimed == null) {
                    Text(
                        text = "明日の予定はありません",
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryInk,
                    )
                } else {
                    val displayedAllDay = allDayTomorrow.take(3)
                    displayedAllDay.forEach { item ->
                        CalendarEventRow(
                            timeLabel = "明日 終日",
                            event = item,
                            accentHighlight = false,
                            bodyInk = bodyInk,
                            secondaryInk = secondaryInk,
                            accent = accent,
                        )
                    }
                    val overflowCount = allDayTomorrow.size - displayedAllDay.size
                    if (overflowCount > 0) {
                        Text(
                            text = "他 ${overflowCount}件の終日予定",
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryInk,
                        )
                    }
                    firstTimed?.let { first ->
                        val startText = NextStepRuleEngine.formatEpochHhMm(first.startMillis, zoneId)
                        val endText = NextStepRuleEngine.formatEpochHhMm(first.endMillis, zoneId)
                        CalendarEventRow(
                            timeLabel = "明日 ${startText}〜$endText",
                            event = first,
                            accentHighlight = false,
                            bodyInk = bodyInk,
                            secondaryInk = secondaryInk,
                            accent = accent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailBlockCard(
    palette: ResolvedScenePalette,
    title: String,
    content: @Composable () -> Unit,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)

    Surface(
        shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
        color = secondaryInk.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.20f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = bodyInk,
            )
            content()
        }
    }
}
