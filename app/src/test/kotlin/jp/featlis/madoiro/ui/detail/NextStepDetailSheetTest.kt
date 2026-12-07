package jp.featlis.madoiro.ui.detail

import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.CalendarEventItem
import jp.featlis.madoiro.domain.model.CalendarReadResult
import jp.featlis.madoiro.domain.model.HourlyWeatherItem
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.model.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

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

    private fun utcDay(date: LocalDate): Long {
        return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    private fun sampleWeather(nowMs: Long): WeatherSnapshot = WeatherSnapshot(
        locationLabel = "東京都",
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
    fun `portrait sheet renders today all-day and timed events, weather, tomorrow events, and non-clickable attribution`() {
        val nowMs = epoch(baseDate, 7, 20)
        val palette = ScenePaletteResolver.resolve(440, AppearanceSettings(sceneMode = SceneMode.MORNING))

        val calendar = CalendarReadResult.Events(
            todayEvents = listOf(
                CalendarEventItem(10L, "社内記念日", utcDay(baseDate), utcDay(baseDate.plusDays(1)), isAllDay = true),
                CalendarEventItem(1L, "1限講義", epoch(baseDate, 8, 50), epoch(baseDate, 10, 20), isAllDay = false),
            ),
            tomorrowEvents = listOf(
                CalendarEventItem(20L, "祝日", utcDay(baseDate.plusDays(1)), utcDay(baseDate.plusDays(2)), isAllDay = true),
                CalendarEventItem(2L, "ゼミ発表", epoch(baseDate.plusDays(1), 9, 0), epoch(baseDate.plusDays(1), 10, 30), isAllDay = false),
            ),
        )

        composeRule.setContent {
            NextStepDetailSheet(
                palette = palette,
                nowMillis = nowMs,
                calendarResult = calendar,
                weatherSnapshot = sampleWeather(nowMs),
                isRefreshingWeather = false,
                onDismiss = {},
                onRefreshWeather = {},
                onRequestCalendarPermission = {},
                zoneId = zone,
            )
        }

        // Header does not show trains
        composeRule.onNodeWithText("予定・天気").assertIsDisplayed()

        // Block 1: Today events (all-day + timed)
        composeRule.onNodeWithText("今日の残りの予定").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("終日 · 社内記念日").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("08:50〜10:20 · 1限講義").performScrollTo().assertIsDisplayed()

        // Block 2: Weather + non-clickable Open-Meteo CC BY 4.0 attribution
        composeRule.onNodeWithText("天気の詳細").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("14° 晴").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weather data by Open-Meteo.com (CC BY 4.0)")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHasNoClickAction()

        // Block 3: Tomorrow events (all-day + timed)
        composeRule.onNodeWithText("明日の最初の予定").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("明日 終日 · 祝日").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("明日 09:00〜10:30 · ゼミ発表").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-land")
    fun `landscape sheet renders permission hint, weather, and tomorrow block cleanly`() {
        val nowMs = epoch(baseDate, 12, 0)
        val palette = ScenePaletteResolver.resolve(720, AppearanceSettings(sceneMode = SceneMode.DAY))

        composeRule.setContent {
            NextStepDetailSheet(
                palette = palette,
                nowMillis = nowMs,
                calendarResult = CalendarReadResult.PermissionDenied,
                weatherSnapshot = sampleWeather(nowMs),
                isRefreshingWeather = false,
                onDismiss = {},
                onRefreshWeather = {},
                onRequestCalendarPermission = {},
                zoneId = zone,
            )
        }

        assertEquals(0, composeRule.onAllNodesWithText("閉じる").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("detail_sheet_drag_handle")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("カレンダーと連携すると次の予定を表示できます").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("天気の詳細").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weather data by Open-Meteo.com (CC BY 4.0)")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHasNoClickAction()
        composeRule.onNodeWithText("明日の最初の予定").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("カレンダー未連携").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `bottom grab handle closes detail sheet and removes top close button`() {
        val nowMs = epoch(baseDate, 12, 0)
        val palette = ScenePaletteResolver.resolve(720, AppearanceSettings(sceneMode = SceneMode.MORNING))
        var dismissedCount = 0

        composeRule.setContent {
            NextStepDetailSheet(
                palette = palette,
                nowMillis = nowMs,
                calendarResult = CalendarReadResult.PermissionDenied,
                weatherSnapshot = sampleWeather(nowMs),
                isRefreshingWeather = false,
                onDismiss = { dismissedCount++ },
                onRefreshWeather = {},
                onRequestCalendarPermission = {},
                zoneId = zone,
            )
        }

        assertEquals(
            0,
            composeRule.onAllNodesWithText("閉じる").fetchSemanticsNodes().size,
        )
        composeRule.onNodeWithTag("detail_sheet_drag_handle")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithContentDescription("予定と天気シートを閉じる").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissedCount)
    }
}
