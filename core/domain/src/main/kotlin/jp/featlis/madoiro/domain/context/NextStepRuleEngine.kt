package jp.featlis.madoiro.domain.context

import jp.featlis.madoiro.domain.model.CalendarEventItem
import jp.featlis.madoiro.domain.model.DirectionDecision
import jp.featlis.madoiro.domain.model.NextStepInfo
import jp.featlis.madoiro.domain.model.NextStepKind
import jp.featlis.madoiro.domain.model.OitaTransferDisplayMode
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import jp.featlis.madoiro.domain.model.TrainSchedule
import jp.featlis.madoiro.domain.model.TrainTimeFormatter
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TodayCalendarSplit(
    val inProgress: CalendarEventItem?,
    val inProgressForHome: CalendarEventItem?,
    val upcomingToday: List<CalendarEventItem>,
)

object NextStepRuleEngine {
    const val SUN_DOT_WAITING = 0.12f
    const val SUN_DOT_IMMINENT = 0.88f
    const val SUN_DOT_WINDOW_MINUTES = 180
    const val IN_PROGRESS_HOME_MAX_ELAPSED_MINUTES = 15L
    const val TRAIN_PRIORITY_WINDOW_MINUTES = 45
    const val MORNING_COMMUTE_START_MINUTE = 330 // 05:30
    const val MORNING_COMMUTE_END_MINUTE = 600 // 10:00
    const val EVENING_RETURN_START_MINUTE = 990 // 16:30
    const val EVENING_RETURN_END_MINUTE = 1350 // 22:30
    const val SOON_CALENDAR_APPEND_MINUTES = 90

    private val HH_MM_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun computeSunDotFraction(minutesUntil: Int?): Float {
        if (minutesUntil == null || minutesUntil > SUN_DOT_WINDOW_MINUTES) {
            return SUN_DOT_WAITING
        }
        val clamped = minutesUntil.coerceIn(0, SUN_DOT_WINDOW_MINUTES)
        return SUN_DOT_IMMINENT - (clamped / SUN_DOT_WINDOW_MINUTES.toFloat()) * (SUN_DOT_IMMINENT - SUN_DOT_WAITING)
    }

    fun classifyTodayEvents(
        todayEvents: List<CalendarEventItem>,
        nowMillis: Long,
    ): TodayCalendarSplit {
        val nonAllDay = todayEvents
            .asSequence()
            .filter { !it.isAllDay }
            .sortedBy { it.startMillis }
            .toList()

        val inProgress = nonAllDay.firstOrNull { it.startMillis <= nowMillis && nowMillis < it.endMillis }
        val inProgressForHome = inProgress?.takeIf {
            nowMillis - it.startMillis <= IN_PROGRESS_HOME_MAX_ELAPSED_MINUTES * 60_000L
        }
        val upcoming = nonAllDay.filter { it.startMillis > nowMillis }

        return TodayCalendarSplit(
            inProgress = inProgress,
            inProgressForHome = inProgressForHome,
            upcomingToday = upcoming,
        )
    }

    fun evaluate(
        nowMillis: Long,
        nowMinuteOfDay: Int,
        dayType: TrainDayType,
        directionDecision: DirectionDecision,
        todayEvents: List<CalendarEventItem>,
        tomorrowEvents: List<CalendarEventItem>,
        allSchedules: List<TrainSchedule>,
        trainAutoPriority: Boolean,
        oitaTransferDisplayMode: OitaTransferDisplayMode,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): NextStepInfo {
        val todaySplit = classifyTodayEvents(todayEvents, nowMillis)
        val tomorrowFirst = tomorrowEvents
            .asSequence()
            .filter { !it.isAllDay }
            .sortedBy { it.startMillis }
            .firstOrNull()

        val upcomingTrains = TrainTimetableMatcher.upcomingTrains(
            allSchedules = allSchedules,
            direction = directionDecision.direction,
            dayType = dayType,
            nowMinuteOfDay = nowMinuteOfDay,
            directOnly = false,
            limit = 16,
        )
        val trainCandidate = TrainTimetableMatcher.pickHomeCandidate(
            upcoming = upcomingTrains,
            nowMinuteOfDay = nowMinuteOfDay,
            transferMode = oitaTransferDisplayMode,
        )
        val trainMinutesUntil = trainCandidate?.let { it.departureMinutes - nowMinuteOfDay }

        val inCommuteMorningWindow = dayType == TrainDayType.WEEKDAY &&
            nowMinuteOfDay in MORNING_COMMUTE_START_MINUTE..MORNING_COMMUTE_END_MINUTE &&
            directionDecision.direction == TrainDirection.BEPPU_TO_TAKAJO

        val noRemainingHomeTodayEvents = todaySplit.inProgressForHome == null && todaySplit.upcomingToday.isEmpty()
        val inEveningReturnWindow = nowMinuteOfDay in EVENING_RETURN_START_MINUTE..EVENING_RETURN_END_MINUTE &&
            noRemainingHomeTodayEvents &&
            directionDecision.direction == TrainDirection.TAKAJO_TO_BEPPU

        val trainWithinPriorityWindow = trainCandidate != null &&
            trainMinutesUntil != null &&
            trainMinutesUntil in 0..TRAIN_PRIORITY_WINDOW_MINUTES

        if (trainAutoPriority && trainWithinPriorityWindow && (inCommuteMorningWindow || inEveningReturnWindow)) {
            val nextEventForAppend = if (inCommuteMorningWindow) {
                todaySplit.upcomingToday.firstOrNull()?.takeIf {
                    ((it.startMillis - nowMillis) / 60_000L) in 0L..SOON_CALENDAR_APPEND_MINUTES.toLong()
                }
            } else {
                null
            }
            return buildTrainNextStep(
                train = trainCandidate!!,
                minutesUntil = trainMinutesUntil!!,
                nextSoonEvent = nextEventForAppend,
                zoneId = zoneId,
            )
        }

        val inProgressHome = todaySplit.inProgressForHome
        if (inProgressHome != null) {
            val endText = formatEpochHhMm(inProgressHome.endMillis, zoneId)
            return NextStepInfo(
                kind = NextStepKind.CALENDAR_IN_PROGRESS,
                headline = "進行中 ${inProgressHome.title}（〜$endText）",
                compactHeadline = "進行中 ${inProgressHome.title}",
                sunDotFraction = computeSunDotFraction(0),
                minutesUntil = 0,
            )
        }

        val nextToday = todaySplit.upcomingToday.firstOrNull()
        if (nextToday != null) {
            val minutesUntil = ((nextToday.startMillis - nowMillis) / 60_000L).toInt().coerceAtLeast(0)
            val startText = formatEpochHhMm(nextToday.startMillis, zoneId)
            return NextStepInfo(
                kind = NextStepKind.CALENDAR_UPCOMING,
                headline = "$startText ${nextToday.title} · あと${minutesUntil}分",
                compactHeadline = "$startText ${nextToday.title}",
                sunDotFraction = computeSunDotFraction(minutesUntil),
                minutesUntil = minutesUntil,
            )
        }

        if (tomorrowFirst != null) {
            val minutesUntil = ((tomorrowFirst.startMillis - nowMillis) / 60_000L).toInt().coerceAtLeast(0)
            val startText = formatEpochHhMm(tomorrowFirst.startMillis, zoneId)
            return NextStepInfo(
                kind = NextStepKind.CALENDAR_TOMORROW,
                headline = "明日 $startText ${tomorrowFirst.title}",
                compactHeadline = "明日 $startText ${tomorrowFirst.title}",
                sunDotFraction = computeSunDotFraction(minutesUntil),
                minutesUntil = minutesUntil,
            )
        }

        return NextStepInfo(
            kind = NextStepKind.CALM_IDLE,
            headline = "静かな時間 · 下にスワイプで予定と電車",
            compactHeadline = "下にスワイプで詳細",
            sunDotFraction = SUN_DOT_WAITING,
            minutesUntil = null,
        )
    }

    private fun buildTrainNextStep(
        train: TrainSchedule,
        minutesUntil: Int,
        nextSoonEvent: CalendarEventItem?,
        zoneId: ZoneId,
    ): NextStepInfo {
        val fromStation = if (train.direction == TrainDirection.BEPPU_TO_TAKAJO) "別府" else "高城"
        val toStation = if (train.direction == TrainDirection.BEPPU_TO_TAKAJO) "高城" else "別府"
        val depText = TrainTimeFormatter.formatMinutes(train.departureMinutes)

        val baseHeadline: String
        val baseCompact: String
        val kind: NextStepKind
        val hasTransferTag: Boolean

        if (train.requiresTransferAtOita) {
            kind = NextStepKind.TRAIN_OITA_TRANSFER
            hasTransferTag = true
            baseHeadline = "$fromStation $depText ${train.destination}行[大分乗換] · あと${minutesUntil}分"
            baseCompact = "$fromStation $depText ${train.destination}行[大分乗換]"
        } else {
            kind = NextStepKind.TRAIN_DIRECT
            hasTransferTag = false
            val arrText = train.arrivalMinutes?.let { TrainTimeFormatter.formatMinutes(it) }
            val routePart = if (arrText != null) {
                "$fromStation $depText→$arrText $toStation(${train.destination}行)"
            } else {
                "$fromStation $depText→$toStation(${train.destination}行)"
            }
            baseHeadline = "$routePart · あと${minutesUntil}分"
            baseCompact = if (arrText != null) "$fromStation $depText→$arrText" else "$fromStation $depText"
        }

        val finalHeadline = if (nextSoonEvent != null) {
            val eventTime = formatEpochHhMm(nextSoonEvent.startMillis, zoneId)
            "$baseHeadline / $eventTime ${nextSoonEvent.title}"
        } else {
            baseHeadline
        }

        return NextStepInfo(
            kind = kind,
            headline = finalHeadline,
            compactHeadline = baseCompact,
            sunDotFraction = computeSunDotFraction(minutesUntil),
            minutesUntil = minutesUntil,
            hasOitaTransferTag = hasTransferTag,
        )
    }

    fun formatEpochHhMm(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        return Instant.ofEpochMilli(epochMillis)
            .atZone(zoneId)
            .toLocalTime()
            .format(HH_MM_FORMATTER)
    }
}
