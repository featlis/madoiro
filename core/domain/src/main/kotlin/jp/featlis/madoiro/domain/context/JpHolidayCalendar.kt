package jp.featlis.madoiro.domain.context

import jp.featlis.madoiro.domain.model.TrainDayType

class JpHolidayCalendar(
    val holidays: Map<String, String> = emptyMap(),
) {
    fun isHoliday(isoDate: String): Boolean = holidays.containsKey(isoDate)

    fun holidayName(isoDate: String): String? = holidays[isoDate]

    /**
     * Resolves weekday vs holiday timetable according to priority:
     * 1. Same-day temporary manual override (auto-resets at 00:00 date change)
     * 2. Built-in 2026-2028 Cabinet Office holiday table
     * 3. Day of week (ISO 6=Saturday, 7=Sunday -> HOLIDAY; 1..5 -> WEEKDAY)
     */
    fun resolveDayType(
        isoDate: String,
        dayOfWeekIso: Int,
        tempOverrideDate: String? = null,
        tempOverrideDayType: TrainDayType? = null,
    ): TrainDayType {
        if (tempOverrideDate != null && tempOverrideDate == isoDate && tempOverrideDayType != null) {
            return tempOverrideDayType
        }
        if (holidays.containsKey(isoDate)) {
            return TrainDayType.HOLIDAY
        }
        return if (dayOfWeekIso == 6 || dayOfWeekIso == 7) {
            TrainDayType.HOLIDAY
        } else {
            TrainDayType.WEEKDAY
        }
    }
}
