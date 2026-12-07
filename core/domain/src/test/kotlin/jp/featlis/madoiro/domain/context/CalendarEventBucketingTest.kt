package jp.featlis.madoiro.domain.context

import jp.featlis.madoiro.domain.model.CalendarEventItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class CalendarEventBucketingTest {

    private val tokyoZone = ZoneId.of("Asia/Tokyo")
    private val laZone = ZoneId.of("America/Los_Angeles")
    private val today = LocalDate.of(2026, 12, 7)

    private fun utcDay(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun timed(zone: ZoneId, date: LocalDate, h: Int, m: Int): Long =
        date.atTime(LocalTime.of(h, m)).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `jst excludes yesterday all-day event and splits today and tomorrow all-day events accurately`() {
        val yesterdayAllDay = CalendarEventItem(
            id = 1L,
            title = "昨日の終日予定",
            startMillis = utcDay(today.minusDays(1)),
            endMillis = utcDay(today),
            isAllDay = true,
        )
        val todayAllDay = CalendarEventItem(
            id = 2L,
            title = "今日の終日予定",
            startMillis = utcDay(today),
            endMillis = utcDay(today.plusDays(1)),
            isAllDay = true,
        )
        val tomorrowAllDay = CalendarEventItem(
            id = 3L,
            title = "明日の終日予定",
            startMillis = utcDay(today.plusDays(1)),
            endMillis = utcDay(today.plusDays(2)),
            isAllDay = true,
        )
        val multiDaySpanning = CalendarEventItem(
            id = 4L,
            title = "連続終日予定",
            startMillis = utcDay(today),
            endMillis = utcDay(today.plusDays(2)),
            isAllDay = true,
        )
        val todayTimed = CalendarEventItem(
            id = 5L,
            title = "午後会議",
            startMillis = timed(tokyoZone, today, 14, 0),
            endMillis = timed(tokyoZone, today, 15, 0),
            isAllDay = false,
        )
        val tomorrowTimed = CalendarEventItem(
            id = 6L,
            title = "朝一ミーティング",
            startMillis = timed(tokyoZone, today.plusDays(1), 9, 0),
            endMillis = timed(tokyoZone, today.plusDays(1), 10, 0),
            isAllDay = false,
        )

        val (todayEvents, tomorrowEvents) = CalendarEventBucketer.bucketEvents(
            events = listOf(
                todayTimed,
                yesterdayAllDay,
                todayAllDay,
                tomorrowTimed,
                tomorrowAllDay,
                multiDaySpanning,
            ),
            today = today,
            zoneId = tokyoZone,
        )

        assertTrue(todayEvents.none { it.id == 1L })
        assertTrue(tomorrowEvents.none { it.id == 1L })
        assertEquals(listOf(2L, 4L, 5L), todayEvents.map { it.id })
        assertEquals(listOf(3L, 4L, 6L), tomorrowEvents.map { it.id })
    }

    @Test
    fun `negative utc offset still buckets today and tomorrow all-day events accurately`() {
        val yesterdayAllDay = CalendarEventItem(
            id = 10L,
            title = "Yesterday",
            startMillis = utcDay(today.minusDays(1)),
            endMillis = utcDay(today),
            isAllDay = true,
        )
        val todayAllDay = CalendarEventItem(
            id = 11L,
            title = "Today",
            startMillis = utcDay(today),
            endMillis = utcDay(today.plusDays(1)),
            isAllDay = true,
        )
        val tomorrowAllDay = CalendarEventItem(
            id = 12L,
            title = "Tomorrow",
            startMillis = utcDay(today.plusDays(1)),
            endMillis = utcDay(today.plusDays(2)),
            isAllDay = true,
        )

        val (todayEvents, tomorrowEvents) = CalendarEventBucketer.bucketEvents(
            events = listOf(yesterdayAllDay, todayAllDay, tomorrowAllDay),
            today = today,
            zoneId = laZone,
        )

        assertEquals(listOf(11L), todayEvents.map { it.id })
        assertEquals(listOf(12L), tomorrowEvents.map { it.id })
    }

    @Test
    fun `cross-midnight event stays in today only, zero-length at midnight fits target day, and non-midnight all-day adjusts end`() {
        val crossMidnight = CalendarEventItem(
            id = 21L,
            title = "深夜作業",
            startMillis = timed(tokyoZone, today, 23, 0),
            endMillis = timed(tokyoZone, today.plusDays(1), 1, 0),
            isAllDay = false,
        )
        val zeroAtTomorrowMidnight = CalendarEventItem(
            id = 22L,
            title = "日付変更リマインド",
            startMillis = timed(tokyoZone, today.plusDays(1), 0, 0),
            endMillis = timed(tokyoZone, today.plusDays(1), 0, 0),
            isAllDay = false,
        )
        val nonUtcMidnightAllDay = CalendarEventItem(
            id = 23L,
            title = "境界ずれ終日",
            startMillis = utcDay(today),
            endMillis = utcDay(today) + 23 * 3_600_000L, // 23:00Z on today (not 00:00Z next day)
            isAllDay = true,
        )

        val (todayEvents, tomorrowEvents) = CalendarEventBucketer.bucketEvents(
            events = listOf(crossMidnight, zeroAtTomorrowMidnight, nonUtcMidnightAllDay),
            today = today,
            zoneId = tokyoZone,
        )

        assertTrue(todayEvents.any { it.id == 21L })
        assertTrue(tomorrowEvents.none { it.id == 21L })
        assertTrue(todayEvents.none { it.id == 22L })
        assertTrue(tomorrowEvents.any { it.id == 22L })
        assertTrue(todayEvents.any { it.id == 23L })
        assertTrue(tomorrowEvents.none { it.id == 23L })
    }

    @Test
    fun `spring forward dst transition buckets events accurately`() {
        val nyZone = ZoneId.of("America/New_York")
        val dstDay = LocalDate.of(2026, 3, 8) // Spring forward in US
        val morning = CalendarEventItem(
            id = 31L,
            title = "DST Morning",
            startMillis = timed(nyZone, dstDay, 9, 0),
            endMillis = timed(nyZone, dstDay, 10, 0),
            isAllDay = false,
        )
        val nextDayZero = CalendarEventItem(
            id = 32L,
            title = "Next Day 00:00",
            startMillis = timed(nyZone, dstDay.plusDays(1), 0, 0),
            endMillis = timed(nyZone, dstDay.plusDays(1), 0, 0),
            isAllDay = false,
        )

        val (todayEvents, tomorrowEvents) = CalendarEventBucketer.bucketEvents(
            events = listOf(morning, nextDayZero),
            today = dstDay,
            zoneId = nyZone,
        )
        assertEquals(listOf(31L), todayEvents.map { it.id })
        assertEquals(listOf(32L), tomorrowEvents.map { it.id })
    }
}
