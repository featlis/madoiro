package jp.featlis.madoiro.domain.context

import jp.featlis.madoiro.domain.model.CalendarEventItem
import jp.featlis.madoiro.domain.model.NextStepInfo
import jp.featlis.madoiro.domain.model.NextStepKind
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TodayCalendarSplit(
    val inProgress: CalendarEventItem?,
    val inProgressForHome: CalendarEventItem?,
    val upcomingToday: List<CalendarEventItem>,
    val allDayToday: List<CalendarEventItem> = emptyList(),
    val inProgressEvents: List<CalendarEventItem> = listOfNotNull(inProgress),
)

object NextStepRuleEngine {
    const val SUN_DOT_WAITING = 0.12f
    const val SUN_DOT_IMMINENT = 0.88f
    const val SUN_DOT_WINDOW_MINUTES = 180
    const val IN_PROGRESS_HOME_MAX_ELAPSED_MINUTES = 15L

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
        val allDay = todayEvents
            .asSequence()
            .filter { it.isAllDay }
            .sortedWith(compareBy<CalendarEventItem> { it.title }.thenBy { it.id })
            .toList()
        val nonAllDay = todayEvents
            .asSequence()
            .filter { !it.isAllDay }
            .sortedWith(
                compareBy<CalendarEventItem> { it.startMillis }
                    .thenBy { it.endMillis }
                    .thenBy { it.id },
            )
            .toList()

        val inProgressEvents = nonAllDay.filter { it.startMillis <= nowMillis && nowMillis < it.endMillis }
        val inProgressForHome = inProgressEvents
            .filter { nowMillis - it.startMillis <= IN_PROGRESS_HOME_MAX_ELAPSED_MINUTES * 60_000L }
            .sortedWith(
                compareByDescending<CalendarEventItem> { it.startMillis }
                    .thenBy { it.endMillis }
                    .thenBy { it.id },
            )
            .firstOrNull()
        val inProgress = inProgressForHome ?: inProgressEvents.firstOrNull()
        val upcoming = nonAllDay.filter { it.startMillis > nowMillis }

        return TodayCalendarSplit(
            inProgress = inProgress,
            inProgressForHome = inProgressForHome,
            upcomingToday = upcoming,
            allDayToday = allDay,
            inProgressEvents = inProgressEvents,
        )
    }

    /**
     * Selects the single headline shown on the Home "next step" line.
     *
     * Priority order (by design):
     * 1. Today's timed event started within the last 15 minutes (latest start wins).
     * 2. Today's next upcoming timed event.
     * 3. Tomorrow's first timed event (takes precedence over all-day tags so tomorrow's timed commitment stays visible).
     * 4. Today's first all-day event (deterministically sorted by title, then id).
     * 5. Tomorrow's first all-day event (deterministically sorted by title, then id).
     * 6. Calm idle fallback.
     */
    fun evaluate(
        nowMillis: Long,
        todayEvents: List<CalendarEventItem>,
        tomorrowEvents: List<CalendarEventItem>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): NextStepInfo {
        val todaySplit = classifyTodayEvents(todayEvents, nowMillis)
        val tomorrowTimedFirst = tomorrowEvents
            .asSequence()
            .filter { !it.isAllDay }
            .sortedWith(
                compareBy<CalendarEventItem> { it.startMillis }
                    .thenBy { it.endMillis }
                    .thenBy { it.id },
            )
            .firstOrNull()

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

        if (tomorrowTimedFirst != null) {
            val minutesUntil = ((tomorrowTimedFirst.startMillis - nowMillis) / 60_000L).toInt().coerceAtLeast(0)
            val startText = formatEpochHhMm(tomorrowTimedFirst.startMillis, zoneId)
            return NextStepInfo(
                kind = NextStepKind.CALENDAR_TOMORROW,
                headline = "明日 $startText ${tomorrowTimedFirst.title}",
                compactHeadline = "明日 $startText ${tomorrowTimedFirst.title}",
                sunDotFraction = computeSunDotFraction(minutesUntil),
                minutesUntil = minutesUntil,
            )
        }

        val allDayTodayFirst = todaySplit.allDayToday.firstOrNull()
        if (allDayTodayFirst != null) {
            val line = "終日 ${allDayTodayFirst.title}"
            return NextStepInfo(
                kind = NextStepKind.CALENDAR_ALL_DAY,
                headline = line,
                compactHeadline = line,
                sunDotFraction = SUN_DOT_WAITING,
                minutesUntil = null,
            )
        }

        val tomorrowAllDayFirst = tomorrowEvents
            .asSequence()
            .filter { it.isAllDay }
            .sortedWith(compareBy<CalendarEventItem> { it.title }.thenBy { it.id })
            .firstOrNull()
        if (tomorrowAllDayFirst != null) {
            val line = "明日 終日 ${tomorrowAllDayFirst.title}"
            return NextStepInfo(
                kind = NextStepKind.CALENDAR_TOMORROW,
                headline = line,
                compactHeadline = line,
                sunDotFraction = SUN_DOT_WAITING,
                minutesUntil = null,
            )
        }

        return NextStepInfo(
            kind = NextStepKind.CALM_IDLE,
            headline = "静かな時間 · 下にスワイプで予定と天気",
            compactHeadline = "下にスワイプで詳細",
            sunDotFraction = SUN_DOT_WAITING,
            minutesUntil = null,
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
