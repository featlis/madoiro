package jp.featlis.madoiro.domain.context

import jp.featlis.madoiro.domain.model.CalendarEventItem
import jp.featlis.madoiro.domain.model.DirectionDecision
import jp.featlis.madoiro.domain.model.DirectionDecisionSource
import jp.featlis.madoiro.domain.model.NextStepKind
import jp.featlis.madoiro.domain.model.OitaTransferDisplayMode
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import jp.featlis.madoiro.domain.model.TrainSchedule
import jp.featlis.madoiro.domain.model.TrainTimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class NextStepRuleEngineTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val baseDate = LocalDate.of(2026, 12, 7) // Monday (weekday)

    private fun epoch(date: LocalDate, hour: Int, minute: Int): Long {
        return date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()
    }

    private fun outboundTrain(dep: String, arr: String, dest: String): TrainSchedule = TrainSchedule(
        id = 1L,
        direction = TrainDirection.BEPPU_TO_TAKAJO,
        dayType = TrainDayType.WEEKDAY,
        departureMinutes = TrainTimeFormatter.parseHhMm(dep),
        arrivalMinutes = TrainTimeFormatter.parseHhMm(arr),
        destination = dest,
    )

    private fun returnTrain(dep: String, arr: String, dest: String): TrainSchedule = TrainSchedule(
        id = 2L,
        direction = TrainDirection.TAKAJO_TO_BEPPU,
        dayType = TrainDayType.WEEKDAY,
        departureMinutes = TrainTimeFormatter.parseHhMm(dep),
        arrivalMinutes = TrainTimeFormatter.parseHhMm(arr),
        destination = dest,
    )

    @Test
    fun `sunDotFraction maps over-180m to 0_12 and linear 0 to 180m`() {
        assertEquals(0.12f, NextStepRuleEngine.computeSunDotFraction(null), 0.0001f)
        assertEquals(0.12f, NextStepRuleEngine.computeSunDotFraction(181), 0.0001f)
        assertEquals(0.12f, NextStepRuleEngine.computeSunDotFraction(180), 0.0001f)
        assertEquals(0.50f, NextStepRuleEngine.computeSunDotFraction(90), 0.0001f)
        assertEquals(0.88f, NextStepRuleEngine.computeSunDotFraction(0), 0.0001f)
    }

    @Test
    fun `excludes all-day events and advances past in-progress events older than 15 minutes`() {
        val nowMs = epoch(baseDate, 10, 20)
        val allDay = CalendarEventItem(1L, "終日会議", epoch(baseDate, 0, 0), epoch(baseDate.plusDays(1), 0, 0), isAllDay = true)
        val started10mAgo = CalendarEventItem(2L, "朝会", epoch(baseDate, 10, 10), epoch(baseDate, 11, 0), isAllDay = false)
        val nextUpcoming = CalendarEventItem(3L, "ゼミ", epoch(baseDate, 13, 0), epoch(baseDate, 14, 30), isAllDay = false)

        val stepWithin15m = NextStepRuleEngine.evaluate(
            nowMillis = nowMs,
            nowMinuteOfDay = 10 * 60 + 20,
            dayType = TrainDayType.WEEKDAY,
            directionDecision = DirectionDecision(TrainDirection.BEPPU_TO_TAKAJO, DirectionDecisionSource.TIME_FALLBACK),
            todayEvents = listOf(allDay, started10mAgo, nextUpcoming),
            tomorrowEvents = emptyList(),
            allSchedules = emptyList(),
            trainAutoPriority = true,
            oitaTransferDisplayMode = OitaTransferDisplayMode.DIRECT_GAP_ONLY,
            zoneId = zone,
        )
        assertEquals(NextStepKind.CALENDAR_IN_PROGRESS, stepWithin15m.kind)
        assertTrue(stepWithin15m.headline.contains("進行中 朝会"))

        // Advance to 10:26 (16m after 10:10 start): Home must skip in-progress and show 13:00 ゼミ
        val stepAfter15m = NextStepRuleEngine.evaluate(
            nowMillis = epoch(baseDate, 10, 26),
            nowMinuteOfDay = 10 * 60 + 26,
            dayType = TrainDayType.WEEKDAY,
            directionDecision = DirectionDecision(TrainDirection.BEPPU_TO_TAKAJO, DirectionDecisionSource.TIME_FALLBACK),
            todayEvents = listOf(allDay, started10mAgo, nextUpcoming),
            tomorrowEvents = emptyList(),
            allSchedules = emptyList(),
            trainAutoPriority = true,
            oitaTransferDisplayMode = OitaTransferDisplayMode.DIRECT_GAP_ONLY,
            zoneId = zone,
        )
        assertEquals(NextStepKind.CALENDAR_UPCOMING, stepAfter15m.kind)
        assertTrue(stepAfter15m.headline.contains("13:00 ゼミ"))
    }

    @Test
    fun `rolls over to tomorrow first non-all-day event when no today events remain`() {
        val nowMs = epoch(baseDate, 20, 0)
        val tomorrowAllDay = CalendarEventItem(10L, "祝日", epoch(baseDate.plusDays(1), 0, 0), epoch(baseDate.plusDays(2), 0, 0), isAllDay = true)
        val tomorrowTimed = CalendarEventItem(11L, "1限", epoch(baseDate.plusDays(1), 8, 50), epoch(baseDate.plusDays(1), 10, 20), isAllDay = false)

        val step = NextStepRuleEngine.evaluate(
            nowMillis = nowMs,
            nowMinuteOfDay = 20 * 60,
            dayType = TrainDayType.WEEKDAY,
            directionDecision = DirectionDecision(TrainDirection.TAKAJO_TO_BEPPU, DirectionDecisionSource.TIME_FALLBACK),
            todayEvents = emptyList(),
            tomorrowEvents = listOf(tomorrowAllDay, tomorrowTimed),
            allSchedules = emptyList(),
            trainAutoPriority = true,
            oitaTransferDisplayMode = OitaTransferDisplayMode.DIRECT_GAP_ONLY,
            zoneId = zone,
        )
        assertEquals(NextStepKind.CALENDAR_TOMORROW, step.kind)
        assertEquals("明日 08:50 1限", step.headline)
    }

    @Test
    fun `morning commute prioritizes train when trainAutoPriority true, calendar when false`() {
        val nowMs = epoch(baseDate, 7, 21)
        val schedules = listOf(outboundTrain("07:33", "07:56", "臼杵"))
        val todayClass = CalendarEventItem(1L, "1限", epoch(baseDate, 8, 50), epoch(baseDate, 10, 20), isAllDay = false)

        val trainFirst = NextStepRuleEngine.evaluate(
            nowMillis = nowMs,
            nowMinuteOfDay = 7 * 60 + 21,
            dayType = TrainDayType.WEEKDAY,
            directionDecision = DirectionDecision(TrainDirection.BEPPU_TO_TAKAJO, DirectionDecisionSource.LOCATION_NEAR_BEPPU),
            todayEvents = listOf(todayClass),
            tomorrowEvents = emptyList(),
            allSchedules = schedules,
            trainAutoPriority = true,
            oitaTransferDisplayMode = OitaTransferDisplayMode.DIRECT_GAP_ONLY,
            zoneId = zone,
        )
        assertEquals(NextStepKind.TRAIN_DIRECT, trainFirst.kind)
        assertTrue(trainFirst.headline.startsWith("別府 07:33→07:56 高城(臼杵行) · あと12分"))

        val calendarOnly = NextStepRuleEngine.evaluate(
            nowMillis = nowMs,
            nowMinuteOfDay = 7 * 60 + 21,
            dayType = TrainDayType.WEEKDAY,
            directionDecision = DirectionDecision(TrainDirection.BEPPU_TO_TAKAJO, DirectionDecisionSource.LOCATION_NEAR_BEPPU),
            todayEvents = listOf(todayClass),
            tomorrowEvents = emptyList(),
            allSchedules = schedules,
            trainAutoPriority = false,
            oitaTransferDisplayMode = OitaTransferDisplayMode.DIRECT_GAP_ONLY,
            zoneId = zone,
        )
        assertEquals(NextStepKind.CALENDAR_UPCOMING, calendarOnly.kind)
        assertFalse(calendarOnly.headline.contains("07:33"))
        assertTrue(calendarOnly.headline.contains("08:50 1限"))
    }

    @Test
    fun `evening return window prioritizes return train when no remaining today events`() {
        val nowMs = epoch(baseDate, 17, 10)
        val schedules = listOf(returnTrain("17:18", "17:49", "亀川"))

        val eveningStep = NextStepRuleEngine.evaluate(
            nowMillis = nowMs,
            nowMinuteOfDay = 17 * 60 + 10,
            dayType = TrainDayType.WEEKDAY,
            directionDecision = DirectionDecision(TrainDirection.TAKAJO_TO_BEPPU, DirectionDecisionSource.TIME_FALLBACK),
            todayEvents = emptyList(),
            tomorrowEvents = listOf(
                CalendarEventItem(99L, "明日の予定", epoch(baseDate.plusDays(1), 9, 0), epoch(baseDate.plusDays(1), 10, 0), isAllDay = false),
            ),
            allSchedules = schedules,
            trainAutoPriority = true,
            oitaTransferDisplayMode = OitaTransferDisplayMode.DIRECT_GAP_ONLY,
            zoneId = zone,
        )
        assertEquals(NextStepKind.TRAIN_DIRECT, eveningStep.kind)
        assertEquals("高城 17:18→17:49 別府(亀川行) · あと8分", eveningStep.headline)
    }
}
