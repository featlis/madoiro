package jp.featlis.madoiro.ui.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.CalendarEventItem
import jp.featlis.madoiro.domain.model.CalendarReadResult
import jp.featlis.madoiro.domain.model.DirectionDecision
import jp.featlis.madoiro.domain.model.DirectionDecisionSource
import jp.featlis.madoiro.domain.model.HourlyWeatherItem
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import jp.featlis.madoiro.domain.model.TrainMetadata
import jp.featlis.madoiro.domain.model.TrainSchedule
import jp.featlis.madoiro.domain.model.TrainTimeFormatter
import jp.featlis.madoiro.domain.model.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NextStepDetailSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val zone = ZoneId.of("Asia/Tokyo")
    private val baseDate = LocalDate.of(2026, 12, 7)

    private fun epoch(date: LocalDate, hour: Int, minute: Int): Long {
        return date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()
    }

    private fun sampleSchedules(): List<TrainSchedule> = listOf(
        TrainSchedule(
            id = 1L,
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
            departureMinutes = TrainTimeFormatter.parseHhMm("07:33"),
            arrivalMinutes = TrainTimeFormatter.parseHhMm("07:56"),
            destination = "臼杵",
            requiresTransferAtOita = false,
        ),
        TrainSchedule(
            id = 2L,
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
            departureMinutes = TrainTimeFormatter.parseHhMm("07:48"),
            arrivalMinutes = null,
            destination = "大分",
            requiresTransferAtOita = true,
            transferNote = "大分乗換",
        ),
    )

    private fun sampleWeather(nowMs: Long): WeatherSnapshot = WeatherSnapshot(
        locationLabel = "大分県別府市",
        temperatureC = 14.0,
        weatherCode = 1,
        tempMaxC = 17.0,
        tempMinC = 7.0,
        hourly = listOf(
            HourlyWeatherItem("08:00", 14.0, 10, 1),
            HourlyWeatherItem("09:00", 15.0, 20, 2),
        ),
        fetchedAtMs = nowMs,
    )

    @Test
    fun `portrait sheet renders all 4 blocks, attribution, and interactive toggles`() {
        val nowMs = epoch(baseDate, 7, 20)
        val palette = ScenePaletteResolver.resolve(440, AppearanceSettings(sceneMode = SceneMode.MORNING))
        var directOnly by mutableStateOf(false)
        var manualDir by mutableStateOf<TrainDirection?>(null)
        var dayType by mutableStateOf(TrainDayType.WEEKDAY)
        var attributionClicked = false

        val calendar = CalendarReadResult.Events(
            todayEvents = listOf(
                CalendarEventItem(1L, "1限講義", epoch(baseDate, 8, 50), epoch(baseDate, 10, 20), isAllDay = false),
            ),
            tomorrowEvents = listOf(
                CalendarEventItem(2L, "ゼミ発表", epoch(baseDate.plusDays(1), 9, 0), epoch(baseDate.plusDays(1), 10, 30), isAllDay = false),
            ),
        )

        composeRule.setContent {
            val decision = DirectionDecision(
                direction = manualDir ?: TrainDirection.BEPPU_TO_TAKAJO,
                source = if (manualDir != null) DirectionDecisionSource.MANUAL else DirectionDecisionSource.LOCATION_NEAR_BEPPU,
            )
            NextStepDetailSheet(
                palette = palette,
                nowMillis = nowMs,
                nowMinuteOfDay = 7 * 60 + 20,
                calendarResult = calendar,
                directionDecision = decision,
                dayType = dayType,
                isTempDayTypeOverride = false,
                directOnlyFilter = directOnly,
                allSchedules = sampleSchedules(),
                trainMetadata = TrainMetadata("別府→高城", "JR九州", "2026-12-06", ""),
                weatherSnapshot = sampleWeather(nowMs),
                isRefreshingWeather = false,
                onDismiss = {},
                onSelectDirection = { manualDir = it },
                onToggleTempDayType = {
                    dayType = if (dayType == TrainDayType.WEEKDAY) TrainDayType.HOLIDAY else TrainDayType.WEEKDAY
                },
                onToggleDirectOnly = { directOnly = it },
                onRefreshWeather = {},
                onRequestCalendarPermission = {},
                onOpenOpenMeteoAttribution = { attributionClicked = true },
                zoneId = zone,
            )
        }

        // Block 1: Today events
        composeRule.onNodeWithText("今日の残りの予定").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("08:50〜10:20 · 1限講義").performScrollTo().assertIsDisplayed()

        // Block 2: Train candidates + toggles + JR Kyushu footer
        composeRule.onNodeWithText("電車候補（別府↔高城）").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("07:33 → 07:56（23分） 臼杵行 · 普通").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("07:48 大分行 [大分乗換 · 接続時刻未登録]").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("出典: JR九州公式駅別時刻表 (2026-12-06時点)").performScrollTo().assertIsDisplayed()

        // Toggle direct-only hides Oita transfer
        composeRule.onNodeWithText("直通のみ").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(directOnly)
        composeRule.onNodeWithText("07:48 大分行 [大分乗換 · 接続時刻未登録]").assertDoesNotExist()

        // Direction toggle & Day-type toggle
        composeRule.onNodeWithText("高城→別府").performScrollTo().performClick()
        assertEquals(TrainDirection.TAKAJO_TO_BEPPU, manualDir)
        composeRule.onNodeWithText("今日は平日ダイヤ").performScrollTo().performClick()
        assertEquals(TrainDayType.HOLIDAY, dayType)

        // Block 3: Weather + Open-Meteo CC BY 4.0 attribution
        composeRule.onNodeWithText("天気の詳細").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("14° 晴").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weather data by Open-Meteo.com (CC BY 4.0)")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(attributionClicked)

        // Block 4: Tomorrow first event
        composeRule.onNodeWithText("明日の最初の予定").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("明日 09:00〜10:30 · ゼミ発表").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-land")
    fun `landscape sheet renders permission hint and all 4 blocks cleanly`() {
        val nowMs = epoch(baseDate, 12, 0)
        val palette = ScenePaletteResolver.resolve(720, AppearanceSettings(sceneMode = SceneMode.DAY))

        composeRule.setContent {
            NextStepDetailSheet(
                palette = palette,
                nowMillis = nowMs,
                nowMinuteOfDay = 12 * 60,
                calendarResult = CalendarReadResult.PermissionDenied,
                directionDecision = DirectionDecision(TrainDirection.BEPPU_TO_TAKAJO, DirectionDecisionSource.TIME_FALLBACK),
                dayType = TrainDayType.WEEKDAY,
                isTempDayTypeOverride = false,
                directOnlyFilter = false,
                allSchedules = sampleSchedules(),
                trainMetadata = TrainMetadata("別府→高城", "JR九州", "2026-12-06", ""),
                weatherSnapshot = sampleWeather(nowMs),
                isRefreshingWeather = false,
                onDismiss = {},
                onSelectDirection = {},
                onToggleTempDayType = {},
                onToggleDirectOnly = {},
                onRefreshWeather = {},
                onRequestCalendarPermission = {},
                onOpenOpenMeteoAttribution = {},
                zoneId = zone,
            )
        }

        composeRule.onNodeWithText("カレンダーと連携すると次の予定を表示できます").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("電車候補（別府↔高城）").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("天気の詳細").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weather data by Open-Meteo.com (CC BY 4.0)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("明日の最初の予定").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("カレンダー未連携").performScrollTo().assertIsDisplayed()
    }
}
