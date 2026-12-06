package jp.featlis.madoiro.domain.context

import jp.featlis.madoiro.domain.model.TrainDayType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JpHolidayCalendarTest {

    private val calendar = JpHolidayCalendar(
        mapOf(
            "2026-05-06" to "休日",
            "2026-09-22" to "休日",
            "2027-03-22" to "休日",
        ),
    )

    @Test
    fun `recognizes 2026-2027 substitute and citizens holidays`() {
        assertTrue(calendar.isHoliday("2026-05-06"))
        assertTrue(calendar.isHoliday("2026-09-22"))
        assertTrue(calendar.isHoliday("2027-03-22"))
        assertFalse(calendar.isHoliday("2026-12-07"))

        // 2026-05-06 is Wednesday (ISO 3), 2026-09-22 is Tuesday (ISO 2), 2027-03-22 is Monday (ISO 1)
        assertEquals(TrainDayType.HOLIDAY, calendar.resolveDayType("2026-05-06", dayOfWeekIso = 3))
        assertEquals(TrainDayType.HOLIDAY, calendar.resolveDayType("2026-09-22", dayOfWeekIso = 2))
        assertEquals(TrainDayType.HOLIDAY, calendar.resolveDayType("2027-03-22", dayOfWeekIso = 1))
    }

    @Test
    fun `resolves weekday vs weekend when not in holiday map`() {
        assertEquals(TrainDayType.WEEKDAY, calendar.resolveDayType("2026-12-07", dayOfWeekIso = 1))
        assertEquals(TrainDayType.WEEKDAY, calendar.resolveDayType("2026-12-11", dayOfWeekIso = 5))
        assertEquals(TrainDayType.HOLIDAY, calendar.resolveDayType("2026-12-05", dayOfWeekIso = 6))
        assertEquals(TrainDayType.HOLIDAY, calendar.resolveDayType("2026-12-06", dayOfWeekIso = 7))
    }

    @Test
    fun `same-day temporary override beats holiday table and weekday, and resets on next date`() {
        // Override a holiday to WEEKDAY on the same date
        assertEquals(
            TrainDayType.WEEKDAY,
            calendar.resolveDayType(
                isoDate = "2026-05-06",
                dayOfWeekIso = 3,
                tempOverrideDate = "2026-05-06",
                tempOverrideDayType = TrainDayType.WEEKDAY,
            ),
        )
        // Override a normal weekday to HOLIDAY on the same date
        assertEquals(
            TrainDayType.HOLIDAY,
            calendar.resolveDayType(
                isoDate = "2026-12-07",
                dayOfWeekIso = 1,
                tempOverrideDate = "2026-12-07",
                tempOverrideDayType = TrainDayType.HOLIDAY,
            ),
        )
        // Next date auto-resets: override from 2026-12-07 does NOT apply on 2026-12-08
        assertEquals(
            TrainDayType.WEEKDAY,
            calendar.resolveDayType(
                isoDate = "2026-12-08",
                dayOfWeekIso = 2,
                tempOverrideDate = "2026-12-07",
                tempOverrideDayType = TrainDayType.HOLIDAY,
            ),
        )
    }
}
