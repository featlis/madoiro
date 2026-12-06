package jp.featlis.madoiro.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.context.NextStepRuleEngine
import jp.featlis.madoiro.domain.context.TrainTimetableMatcher
import jp.featlis.madoiro.domain.model.CalendarEventItem
import jp.featlis.madoiro.domain.model.CalendarReadResult
import jp.featlis.madoiro.domain.model.DirectionDecision
import jp.featlis.madoiro.domain.model.DirectionDecisionSource
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import jp.featlis.madoiro.domain.model.TrainMetadata
import jp.featlis.madoiro.domain.model.TrainSchedule
import jp.featlis.madoiro.domain.model.TrainTimeFormatter
import jp.featlis.madoiro.domain.model.WeatherSnapshot
import jp.featlis.madoiro.domain.model.WmoWeatherCode
import jp.featlis.madoiro.ui.theme.MadoiroIcons
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import java.time.ZoneId
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NextStepDetailSheet(
    palette: ResolvedScenePalette,
    nowMillis: Long,
    nowMinuteOfDay: Int,
    calendarResult: CalendarReadResult,
    directionDecision: DirectionDecision,
    dayType: TrainDayType,
    isTempDayTypeOverride: Boolean,
    directOnlyFilter: Boolean,
    allSchedules: List<TrainSchedule>,
    trainMetadata: TrainMetadata?,
    weatherSnapshot: WeatherSnapshot?,
    isRefreshingWeather: Boolean,
    onDismiss: () -> Unit,
    onSelectDirection: (TrainDirection?) -> Unit,
    onToggleTempDayType: () -> Unit,
    onToggleDirectOnly: (Boolean) -> Unit,
    onRefreshWeather: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenOpenMeteoAttribution: () -> Unit,
    zoneId: ZoneId = ZoneId.systemDefault(),
) {
    val cardBg = Color(palette.cardSurfaceArgb)
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetBgInteraction = remember { MutableInteractionSource() }

    val upcomingTrains = remember(
        allSchedules,
        directionDecision.direction,
        dayType,
        nowMinuteOfDay,
        directOnlyFilter,
    ) {
        TrainTimetableMatcher.upcomingTrains(
            allSchedules = allSchedules,
            direction = directionDecision.direction,
            dayType = dayType,
            nowMinuteOfDay = nowMinuteOfDay,
            directOnly = directOnlyFilter,
            limit = 5,
        )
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
                .widthIn(max = maxSheetWidth)
                .heightIn(max = maxSheetHeight)
                .background(color = cardBg, shape = sheetShape)
                .border(
                    width = 1.dp,
                    color = secondaryInk.copy(alpha = 0.18f),
                    shape = sheetShape,
                ),
        ) {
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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "予定・電車・天気",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = bodyInk,
                        )
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = "閉じる",
                                fontWeight = FontWeight.Medium,
                                color = Color(palette.accentArgb),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 20.dp),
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
                                    TrainCandidatesBlock(
                                        palette = palette,
                                        nowMinuteOfDay = nowMinuteOfDay,
                                        directionDecision = directionDecision,
                                        dayType = dayType,
                                        isTempDayTypeOverride = isTempDayTypeOverride,
                                        directOnlyFilter = directOnlyFilter,
                                        upcomingTrains = upcomingTrains,
                                        trainMetadata = trainMetadata,
                                        onSelectDirection = onSelectDirection,
                                        onToggleTempDayType = onToggleTempDayType,
                                        onToggleDirectOnly = onToggleDirectOnly,
                                    )
                                    WeatherDetailsBlock(
                                        palette = palette,
                                        weatherSnapshot = weatherSnapshot,
                                        isRefreshing = isRefreshingWeather,
                                        onRefresh = onRefreshWeather,
                                        onOpenAttribution = onOpenOpenMeteoAttribution,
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
                            TrainCandidatesBlock(
                                palette = palette,
                                nowMinuteOfDay = nowMinuteOfDay,
                                directionDecision = directionDecision,
                                dayType = dayType,
                                isTempDayTypeOverride = isTempDayTypeOverride,
                                directOnlyFilter = directOnlyFilter,
                                upcomingTrains = upcomingTrains,
                                trainMetadata = trainMetadata,
                                onSelectDirection = onSelectDirection,
                                onToggleTempDayType = onToggleTempDayType,
                                onToggleDirectOnly = onToggleDirectOnly,
                            )
                            WeatherDetailsBlock(
                                palette = palette,
                                weatherSnapshot = weatherSnapshot,
                                isRefreshing = isRefreshingWeather,
                                onRefresh = onRefreshWeather,
                                onOpenAttribution = onOpenOpenMeteoAttribution,
                                zoneId = zoneId,
                            )
                            TomorrowFirstEventBlock(
                                palette = palette,
                                calendarResult = calendarResult,
                                zoneId = zoneId,
                            )
                        }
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

            is CalendarReadResult.Events -> {
                val split = NextStepRuleEngine.classifyTodayEvents(calendarResult.todayEvents, nowMillis)
                if (split.inProgress == null && split.upcomingToday.isEmpty()) {
                    Text(
                        text = "今日の残りの予定はありません",
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryInk,
                    )
                } else {
                    split.inProgress?.let { active ->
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrainCandidatesBlock(
    palette: ResolvedScenePalette,
    nowMinuteOfDay: Int,
    directionDecision: DirectionDecision,
    dayType: TrainDayType,
    isTempDayTypeOverride: Boolean,
    directOnlyFilter: Boolean,
    upcomingTrains: List<TrainSchedule>,
    trainMetadata: TrainMetadata?,
    onSelectDirection: (TrainDirection?) -> Unit,
    onToggleTempDayType: () -> Unit,
    onToggleDirectOnly: (Boolean) -> Unit,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)

    DetailBlockCard(palette = palette, title = "電車候補（別府↔高城）") {
        // Direction toggle
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val isOutbound = directionDecision.direction == TrainDirection.BEPPU_TO_TAKAJO
            DetailFilterChip(
                label = "別府→高城",
                selected = isOutbound,
                palette = palette,
                onClick = { onSelectDirection(TrainDirection.BEPPU_TO_TAKAJO) },
            )
            DetailFilterChip(
                label = "高城→別府",
                selected = !isOutbound,
                palette = palette,
                onClick = { onSelectDirection(TrainDirection.TAKAJO_TO_BEPPU) },
            )
            if (directionDecision.source == DirectionDecisionSource.MANUAL) {
                OutlinedButton(
                    onClick = { onSelectDirection(null) },
                    shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                    border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.3f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = secondaryInk),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "自動に戻す",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Normal,
                    )
                }
            }
        }

        val sourceLabel = when (directionDecision.source) {
            DirectionDecisionSource.MANUAL -> "手動切替中"
            DirectionDecisionSource.LOCATION_NEAR_TAKAJO -> "現在地（高城付近）で自動選択"
            DirectionDecisionSource.LOCATION_NEAR_BEPPU -> "現在地（別府付近）で自動選択"
            DirectionDecisionSource.TIME_FALLBACK -> "16:30ルールで自動選択"
        }
        Text(
            text = sourceLabel,
            style = MaterialTheme.typography.bodySmall,
            color = secondaryInk,
        )

        // Day-type temporary toggle + Direct-only filter
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val dayTypeLabel = if (dayType == TrainDayType.WEEKDAY) {
                "今日は平日ダイヤ"
            } else {
                "今日は土休日ダイヤ"
            }
            val fullDayTypeLabel = if (isTempDayTypeOverride) {
                "$dayTypeLabel（一時切替）"
            } else {
                dayTypeLabel
            }
            OutlinedButton(
                onClick = onToggleTempDayType,
                shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                border = BorderStroke(
                    width = if (isTempDayTypeOverride) 1.5.dp else 1.dp,
                    color = if (isTempDayTypeOverride) accent else secondaryInk.copy(alpha = 0.28f),
                ),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = bodyInk),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = fullDayTypeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isTempDayTypeOverride) FontWeight.Medium else FontWeight.Normal,
                )
            }

            DetailFilterChip(
                label = "直通のみ",
                selected = directOnlyFilter,
                palette = palette,
                onClick = { onToggleDirectOnly(!directOnlyFilter) },
            )
        }

        if (upcomingTrains.isEmpty()) {
            Text(
                text = "本日の該当列車はありません",
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryInk,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                upcomingTrains.forEach { train ->
                    val depStr = TrainTimeFormatter.formatMinutes(train.departureMinutes)
                    val minutesUntil = (train.departureMinutes - nowMinuteOfDay).coerceAtLeast(0)
                    val mainLine = if (train.requiresTransferAtOita) {
                        "$depStr ${train.destination}行 [大分乗換 · 接続時刻未登録]"
                    } else {
                        val arrMin = train.arrivalMinutes
                        if (arrMin != null) {
                            val arrStr = TrainTimeFormatter.formatMinutes(arrMin)
                            val dur = (arrMin - train.departureMinutes).coerceAtLeast(0)
                            "$depStr → $arrStr（${dur}分） ${train.destination}行 · ${train.trainType}"
                        } else {
                            "$depStr ${train.destination}行 · ${train.trainType}"
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = secondaryInk.copy(alpha = 0.06f),
                                shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = mainLine,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (train.requiresTransferAtOita) FontWeight.Normal else FontWeight.Medium,
                            color = bodyInk,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Text(
                            text = "あと${minutesUntil}分",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = accent,
                        )
                    }
                }
            }
        }

        val fetchedAt = trainMetadata?.fetchedAt ?: "2026-12-06"
        Text(
            text = "出典: JR九州公式駅別時刻表 (${fetchedAt}時点)",
            style = MaterialTheme.typography.bodySmall,
            color = secondaryInk,
        )
    }
}

@Composable
private fun WeatherDetailsBlock(
    palette: ResolvedScenePalette,
    weatherSnapshot: WeatherSnapshot?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenAttribution: () -> Unit,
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

        // Mandatory Open-Meteo CC BY 4.0 Attribution
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(
                    role = Role.Button,
                    onClick = onOpenAttribution,
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = "Weather data by Open-Meteo.com (CC BY 4.0)",
                style = MaterialTheme.typography.bodySmall.copy(
                    textDecoration = TextDecoration.Underline,
                ),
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
            is CalendarReadResult.Events -> {
                val first = calendarResult.tomorrowEvents
                    .asSequence()
                    .filter { !it.isAllDay }
                    .sortedBy { it.startMillis }
                    .firstOrNull()
                if (first == null) {
                    Text(
                        text = "明日の予定はありません",
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryInk,
                    )
                } else {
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

@Composable
private fun DetailFilterChip(
    label: String,
    selected: Boolean,
    palette: ResolvedScenePalette,
    onClick: () -> Unit,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)

    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else secondaryInk.copy(alpha = 0.28f),
        ),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = bodyInk,
            selectedContainerColor = accent.copy(alpha = 0.16f),
            selectedLabelColor = bodyInk,
        ),
        label = {
            Text(
                text = if (selected) "✓ $label" else label,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            )
        },
    )
}
