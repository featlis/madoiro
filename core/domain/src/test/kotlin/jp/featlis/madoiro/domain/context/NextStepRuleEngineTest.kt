package jp.featlis.madoiro.domain.context

import jp.featlis.madoiro.domain.model.CalendarEventItem
import jp.featlis.madoiro.domain.model.ContextSettings
import jp.featlis.madoiro.domain.model.FixedCityPresets
import jp.featlis.madoiro.domain.model.NextStepKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class NextStepRuleEngineTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val baseDate = LocalDate.of(2026, 12, 7)

    private fun epoch(date: LocalDate, hour: Int, minute: Int): Long {
        return date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()
    }

    private fun utcDayEpoch(date: LocalDate): Long {
        return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    @Test
    fun `sunDotFraction maps over-180m to 0_12 and linear 0 to 180m`() {
        assertEquals(0.12f, NextStepRuleEngine.computeSunDotFraction(null), 0.0001f)
        assertEquals(0.12f, NextStepRuleEngine.computeSunDotFraction(181), 0.0001f)
        assertEquals(0.12f, NextStepRuleEngine.computeSunDotFraction(180), 0.0001f)
        assertEquals(0.50f, NextStepRuleEngine.computeSunDotFraction(90), 0.0001f)
        assertEquals(0.88f, NextStepRuleEngine.computeSunDotFraction(0), 0.0001f)
    }

    @Test
    fun `timed events take precedence over all-day and advance past in-progress events older than 15m`() {
        val nowMs = epoch(baseDate, 10, 20)
        val allDay = CalendarEventItem(1L, "終日会議", utcDayEpoch(baseDate), utcDayEpoch(baseDate.plusDays(1)), isAllDay = true)
        val started10mAgo = CalendarEventItem(2L, "朝会", epoch(baseDate, 10, 10), epoch(baseDate, 11, 0), isAllDay = false)
        val nextUpcoming = CalendarEventItem(3L, "ゼミ", epoch(baseDate, 13, 0), epoch(baseDate, 14, 30), isAllDay = false)

        val stepWithin15m = NextStepRuleEngine.evaluate(
            nowMillis = nowMs,
            todayEvents = listOf(allDay, started10mAgo, nextUpcoming),
            tomorrowEvents = emptyList(),
            zoneId = zone,
        )
        assertEquals(NextStepKind.CALENDAR_IN_PROGRESS, stepWithin15m.kind)
        assertTrue(stepWithin15m.headline.contains("進行中 朝会"))

        val stepAfter15m = NextStepRuleEngine.evaluate(
            nowMillis = epoch(baseDate, 10, 26),
            todayEvents = listOf(allDay, started10mAgo, nextUpcoming),
            tomorrowEvents = emptyList(),
            zoneId = zone,
        )
        assertEquals(NextStepKind.CALENDAR_UPCOMING, stepAfter15m.kind)
        assertTrue(stepAfter15m.headline.contains("13:00 ゼミ"))
    }

    @Test
    fun `rolls over to tomorrow timed event before all-day fallback`() {
        val nowMs = epoch(baseDate, 20, 0)
        val tomorrowAllDay = CalendarEventItem(10L, "祝日", utcDayEpoch(baseDate.plusDays(1)), utcDayEpoch(baseDate.plusDays(2)), isAllDay = true)
        val tomorrowTimed = CalendarEventItem(11L, "1限", epoch(baseDate.plusDays(1), 8, 50), epoch(baseDate.plusDays(1), 10, 20), isAllDay = false)

        val step = NextStepRuleEngine.evaluate(
            nowMillis = nowMs,
            todayEvents = emptyList(),
            tomorrowEvents = listOf(tomorrowAllDay, tomorrowTimed),
            zoneId = zone,
        )
        assertEquals(NextStepKind.CALENDAR_TOMORROW, step.kind)
        assertEquals("明日 08:50 1限", step.headline)
    }

    @Test
    fun `falls back to today all-day event then tomorrow all-day then calm idle`() {
        val nowMs = epoch(baseDate, 11, 0)
        val todayAllDay = CalendarEventItem(1L, "記念日", utcDayEpoch(baseDate), utcDayEpoch(baseDate.plusDays(1)), isAllDay = true)
        val tomorrowAllDay = CalendarEventItem(2L, "休業日", utcDayEpoch(baseDate.plusDays(1)), utcDayEpoch(baseDate.plusDays(2)), isAllDay = true)

        val todayFallback = NextStepRuleEngine.evaluate(
            nowMillis = nowMs,
            todayEvents = listOf(todayAllDay),
            tomorrowEvents = listOf(tomorrowAllDay),
            zoneId = zone,
        )
        assertEquals(NextStepKind.CALENDAR_ALL_DAY, todayFallback.kind)
        assertEquals("終日 記念日", todayFallback.headline)
        assertEquals(0.12f, todayFallback.sunDotFraction, 0.0001f)

        val tomorrowFallback = NextStepRuleEngine.evaluate(
            nowMillis = nowMs,
            todayEvents = emptyList(),
            tomorrowEvents = listOf(tomorrowAllDay),
            zoneId = zone,
        )
        assertEquals(NextStepKind.CALENDAR_TOMORROW, tomorrowFallback.kind)
        assertEquals("明日 終日 休業日", tomorrowFallback.headline)

        val calmIdle = NextStepRuleEngine.evaluate(
            nowMillis = nowMs,
            todayEvents = emptyList(),
            tomorrowEvents = emptyList(),
            zoneId = zone,
        )
        assertEquals(NextStepKind.CALM_IDLE, calmIdle.kind)
        assertEquals("静かな時間 · 下にスワイプで予定と天気", calmIdle.headline)
    }

    @Test
    fun `default fixed city is Tokyo and unknown id falls back to Tokyo`() {
        assertEquals("tokyo", FixedCityPresets.DEFAULT_ID)
        assertEquals(FixedCityPresets.TOKYO, FixedCityPresets.ALL.first())
        assertEquals(FixedCityPresets.TOKYO, ContextSettings().resolveFixedCity())
        assertEquals(FixedCityPresets.TOKYO, ContextSettings(fixedCityId = "unknown_city").resolveFixedCity())
    }

    @Test
    fun `overlapping in-progress events prefer latest start within 15m while keeping all for detail`() {
        val nowMs = epoch(baseDate, 14, 10)
        val longOld = CalendarEventItem(1L, "午後作業", epoch(baseDate, 13, 0), epoch(baseDate, 17, 0), isAllDay = false)
        val recentLaterEnd = CalendarEventItem(2L, "全体共有", epoch(baseDate, 14, 0), epoch(baseDate, 15, 0), isAllDay = false)
        val recentEarlierEnd = CalendarEventItem(3L, "1on1", epoch(baseDate, 14, 0), epoch(baseDate, 14, 30), isAllDay = false)

        val split = NextStepRuleEngine.classifyTodayEvents(
            todayEvents = listOf(longOld, recentLaterEnd, recentEarlierEnd),
            nowMillis = nowMs,
        )
        assertEquals(listOf(1L, 3L, 2L), split.inProgressEvents.map { it.id })
        assertEquals(3L, split.inProgressForHome?.id)

        val step = NextStepRuleEngine.evaluate(
            nowMillis = nowMs,
            todayEvents = listOf(longOld, recentLaterEnd, recentEarlierEnd),
            tomorrowEvents = emptyList(),
            zoneId = zone,
        )
        assertEquals(NextStepKind.CALENDAR_IN_PROGRESS, step.kind)
        assertEquals("進行中 1on1（〜14:30）", step.headline)
    }

    @Test
    fun `tomorrow all-day fallback sorts deterministically by title then id`() {
        val nowMs = epoch(baseDate, 18, 0)
        val b = CalendarEventItem(20L, "祝日B", utcDayEpoch(baseDate.plusDays(1)), utcDayEpoch(baseDate.plusDays(2)), isAllDay = true)
        val a2 = CalendarEventItem(2L, "祝日A", utcDayEpoch(baseDate.plusDays(1)), utcDayEpoch(baseDate.plusDays(2)), isAllDay = true)
        val a1 = CalendarEventItem(1L, "祝日A", utcDayEpoch(baseDate.plusDays(1)), utcDayEpoch(baseDate.plusDays(2)), isAllDay = true)

        val step = NextStepRuleEngine.evaluate(
            nowMillis = nowMs,
            todayEvents = emptyList(),
            tomorrowEvents = listOf(b, a2, a1),
            zoneId = zone,
        )
        assertEquals("明日 終日 祝日A", step.headline)
    }
}
