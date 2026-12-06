package jp.featlis.madoiro.data.timetable

import android.content.Context
import jp.featlis.madoiro.domain.context.JpHolidayCalendar
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object JpHolidayAssetLoader {

    const val HOLIDAY_ASSET_PATH = "timetable/jp_holidays_2026_2028.json"

    @Serializable
    private data class HolidayEntryDto(
        val date: String,
        val name: String,
    )

    @Serializable
    private data class HolidayFileDto(
        val source: String,
        val years: List<Int>,
        val holidays: List<HolidayEntryDto>,
    )

    private val json = Json { ignoreUnknownKeys = true }

    fun loadFromAssets(context: Context): JpHolidayCalendar {
        val raw = runCatching {
            context.assets.open(HOLIDAY_ASSET_PATH).bufferedReader(Charsets.UTF_8).use {
                it.readText()
            }
        }.getOrNull() ?: return JpHolidayCalendar()
        return parseJson(raw)
    }

    fun parseJson(rawJson: String): JpHolidayCalendar {
        val dto = json.decodeFromString<HolidayFileDto>(rawJson)
        return JpHolidayCalendar(dto.holidays.associate { it.date to it.name })
    }
}
