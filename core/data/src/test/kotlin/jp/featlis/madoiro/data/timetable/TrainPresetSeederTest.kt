package jp.featlis.madoiro.data.timetable

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import jp.featlis.madoiro.data.db.MadoiroDatabase
import jp.featlis.madoiro.data.prefs.UserSettingsStore
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrainPresetSeederTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: MadoiroDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            MadoiroDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun resolveAssetFile(relativePath: String): File {
        val candidates = listOf(
            File("../../app/src/main/assets/$relativePath"),
            File("app/src/main/assets/$relativePath"),
            File("src/main/assets/$relativePath"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Asset not found: $relativePath in ${candidates.map { it.absolutePath }}")
    }

    @Test
    fun `seeds real beppu_takajo_preset and jp_holidays and protects user modifications on reseed`() = runTest {
        val prefsFile = tempFolder.newFile("seeder_test.preferences_pb")
        prefsFile.delete()
        val dataStore = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = backgroundScope,
            produceFile = { prefsFile },
        )
        val settingsStore = UserSettingsStore(dataStore)
        val seeder = TrainPresetSeeder(database, settingsStore)

        val presetRaw = resolveAssetFile(TrainPresetSeeder.PRESET_ASSET_PATH).readText(Charsets.UTF_8)
        val holidaysRaw = resolveAssetFile(JpHolidayAssetLoader.HOLIDAY_ASSET_PATH).readText(Charsets.UTF_8)

        // Verify holiday asset (51 entries)
        val holidays = JpHolidayAssetLoader.parseJson(holidaysRaw)
        assertEquals(51, holidays.holidays.size)
        assertEquals("休日", holidays.holidayName("2026-05-06"))
        assertEquals("休日", holidays.holidayName("2026-09-22"))
        assertEquals("休日", holidays.holidayName("2027-03-22"))

        // Seed preset
        seeder.seedFromJson(presetRaw)

        val all = database.madoiroDao().getAllTrainSchedules().map { it.toDomain() }
        // Outbound direct 28*2 + Oita transfer 16*2 + Return direct 29*2 = 146
        assertEquals(146, all.size)

        val outboundDirect = all.filter {
            it.direction == TrainDirection.BEPPU_TO_TAKAJO && !it.requiresTransferAtOita
        }
        assertEquals(56, outboundDirect.size)
        outboundDirect.forEach { schedule ->
            val duration = schedule.arrivalMinutes!! - schedule.departureMinutes
            assertTrue("Unexpected duration $duration", duration in 23..42)
        }

        val transferRows = all.filter { it.requiresTransferAtOita }
        assertEquals(32, transferRows.size)
        transferRows.forEach { schedule ->
            assertNull(schedule.arrivalMinutes)
        }

        val returnDirect = all.filter { it.direction == TrainDirection.TAKAJO_TO_BEPPU }
        assertEquals(58, returnDirect.size)

        val meta = settingsStore.trainMetadata.first()
        assertEquals("2026-12-06", meta?.fetchedAt)

        // Modify one row and soft-delete another, then simulate preset fetched_at bump
        val firstDirectEntity = database.madoiroDao().getAllTrainSchedules().first {
            !it.requiresTransferAtOita && it.direction == TrainDirection.BEPPU_TO_TAKAJO.name
        }
        val secondDirectEntity = database.madoiroDao().getAllTrainSchedules().filter {
            !it.requiresTransferAtOita && it.direction == TrainDirection.BEPPU_TO_TAKAJO.name
        }[1]

        database.madoiroDao().upsertTrainSchedule(
            firstDirectEntity.copy(destination = "大分特別", isUserModified = true),
        )
        database.madoiroDao().upsertTrainSchedule(
            secondDirectEntity.copy(isDeleted = true),
        )

        val updatedJson = presetRaw.replace("\"fetched_at\": \"2026-12-06\"", "\"fetched_at\": \"2026-12-07\"")
        seeder.seedFromJson(updatedJson)

        val afterReseed = database.madoiroDao().getAllTrainSchedules()
        val preservedModified = afterReseed.first { it.presetKey == firstDirectEntity.presetKey }
        val preservedDeleted = afterReseed.first { it.presetKey == secondDirectEntity.presetKey }
        assertEquals("大分特別", preservedModified.destination)
        assertTrue(preservedModified.isUserModified)
        assertTrue(preservedDeleted.isDeleted)

        // Reset restores original preset values
        seeder.resetPresetFromJson(
            rawJson = presetRaw,
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
        )
        val afterReset = database.madoiroDao().getAllTrainSchedules()
        val restoredFirst = afterReset.first { it.presetKey == firstDirectEntity.presetKey }
        assertEquals(firstDirectEntity.destination, restoredFirst.destination)
        assertEquals(false, restoredFirst.isUserModified)
        assertEquals(false, restoredFirst.isDeleted)
    }
}
