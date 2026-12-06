package jp.featlis.madoiro

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class PresetAssetIntegrityTest {

    @Serializable
    private data class TrainEntry(
        val dep: String,
        val arr: String,
        val dest: String,
        val type: String,
    )

    @Serializable
    private data class TransferAtOita(
        @SerialName("weekday_dep_from_beppu")
        val weekdayDepFromBeppu: List<String>,
        @SerialName("holiday_dep_from_beppu")
        val holidayDepFromBeppu: List<String>,
        val note: String,
    )

    @Serializable
    private data class BeppuTakajoPreset(
        val route: String,
        val source: String,
        @SerialName("fetched_at")
        val fetchedAt: String,
        val weekday: List<TrainEntry>,
        val holiday: List<TrainEntry>,
        @SerialName("transfer_at_oita")
        val transferAtOita: TransferAtOita,
        @SerialName("return_weekday")
        val returnWeekday: List<TrainEntry>,
        @SerialName("return_holiday")
        val returnHoliday: List<TrainEntry>,
        val notes: String,
    )

    private val json = Json { ignoreUnknownKeys = false }

    @Test
    fun `beppu takajo preset json parses and matches expected counts`() {
        val candidates = listOf(
            File("src/main/assets/timetable/beppu_takajo_preset.json"),
            File("app/src/main/assets/timetable/beppu_takajo_preset.json"),
        )
        val assetFile = candidates.firstOrNull { it.exists() }
            ?: error("Preset JSON not found in ${candidates.map { it.absolutePath }}")

        val preset = json.decodeFromString<BeppuTakajoPreset>(assetFile.readText(Charsets.UTF_8))

        assertEquals("別府→高城", preset.route)
        assertEquals("2026-12-06", preset.fetchedAt)
        assertEquals(28, preset.weekday.size)
        assertEquals(28, preset.holiday.size)
        assertEquals(16, preset.transferAtOita.weekdayDepFromBeppu.size)
        assertEquals(16, preset.transferAtOita.holidayDepFromBeppu.size)
        assertEquals(29, preset.returnWeekday.size)
        assertEquals(29, preset.returnHoliday.size)
    }
}
