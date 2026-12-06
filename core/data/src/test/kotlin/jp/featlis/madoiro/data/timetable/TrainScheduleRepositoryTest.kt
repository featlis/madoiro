package jp.featlis.madoiro.data.timetable

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import jp.featlis.madoiro.data.db.MadoiroDatabase
import jp.featlis.madoiro.data.prefs.UserSettingsStore
import jp.featlis.madoiro.domain.context.TrainTimetableMatcher
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import jp.featlis.madoiro.domain.model.TrainOrigin
import jp.featlis.madoiro.domain.model.TrainTimeFormatter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class TrainScheduleRepositoryTest {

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

    private fun resolvePresetRaw(): String {
        val relativePath = TrainPresetSeeder.PRESET_ASSET_PATH
        val candidates = listOf(
            File("../../app/src/main/assets/$relativePath"),
            File("app/src/main/assets/$relativePath"),
            File("src/main/assets/$relativePath"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Asset not found: $relativePath in ${candidates.map { it.absolutePath }}")
        return file.readText(Charsets.UTF_8)
    }

    private fun createStore(scope: kotlinx.coroutines.CoroutineScope): UserSettingsStore {
        val prefsFile = tempFolder.newFile("repo_test_${System.nanoTime()}.preferences_pb")
        prefsFile.delete()
        val dataStore = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope,
            produceFile = { prefsFile },
        )
        return UserSettingsStore(dataStore)
    }

    @Test
    fun `addUserTrain creates direct and transfer entries properly`() = runTest {
        val seeder = TrainPresetSeeder(database, createStore(backgroundScope))
        val repository = TrainScheduleRepository(database, seeder)

        val directId = repository.addUserTrain(
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
            departureMinutes = TrainTimeFormatter.parseHhMm("07:42"),
            arrivalMinutes = TrainTimeFormatter.parseHhMm("08:08"),
            destination = "  臼杵  ",
            trainType = "  快速  ",
            requiresTransferAtOita = false,
        )
        val transferId = repository.addUserTrain(
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
            departureMinutes = TrainTimeFormatter.parseHhMm("08:15"),
            arrivalMinutes = TrainTimeFormatter.parseHhMm("08:50"),
            destination = "大分",
            trainType = "普通",
            requiresTransferAtOita = true,
            transferNote = "   ",
        )

        val all = repository.schedules.first()
        val direct = all.first { it.id == directId }
        assertEquals("臼杵", direct.destination)
        assertEquals("快速", direct.trainType)
        assertEquals(TrainTimeFormatter.parseHhMm("08:08"), direct.arrivalMinutes)
        assertFalse(direct.requiresTransferAtOita)
        assertEquals(TrainOrigin.USER_ADDED, direct.origin)
        assertNull(direct.presetKey)

        val transfer = all.first { it.id == transferId }
        assertNull(transfer.arrivalMinutes)
        assertTrue(transfer.requiresTransferAtOita)
        assertEquals("大分乗換", transfer.transferNote)
        assertEquals(TrainOrigin.USER_ADDED, transfer.origin)
    }

    @Test
    fun `updateTrain on preset marks isUserModified and updates TrainTimetableMatcher output`() = runTest {
        val seeder = TrainPresetSeeder(database, createStore(backgroundScope))
        val presetRaw = resolvePresetRaw()
        seeder.seedFromJson(presetRaw)
        val repository = TrainScheduleRepository(database, seeder)

        val slotBefore = TrainTimetableMatcher.mergeForSlot(
            allSchedules = repository.schedules.first(),
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
        )
        val firstPreset = slotBefore.first { it.origin == TrainOrigin.PRESET }

        repository.updateTrain(
            firstPreset.copy(
                destination = " 佐伯 ",
                trainType = " 特急 ",
            ),
        )

        val allAfter = repository.schedules.first()
        val updated = allAfter.first { it.id == firstPreset.id }
        assertTrue(updated.isUserModified)
        assertEquals("佐伯", updated.destination)
        assertEquals("特急", updated.trainType)

        val slotAfter = TrainTimetableMatcher.mergeForSlot(
            allSchedules = allAfter,
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
        )
        val matched = slotAfter.firstOrNull { it.id == firstPreset.id }
        assertNotNull(matched)
        assertEquals("佐伯", matched?.destination)
        assertEquals("特急", matched?.trainType)
    }

    @Test
    fun `deleteTrain soft-deletes preset and hard-deletes user added`() = runTest {
        val seeder = TrainPresetSeeder(database, createStore(backgroundScope))
        seeder.seedFromJson(resolvePresetRaw())
        val repository = TrainScheduleRepository(database, seeder)

        val userId = repository.addUserTrain(
            direction = TrainDirection.TAKAJO_TO_BEPPU,
            dayType = TrainDayType.HOLIDAY,
            departureMinutes = TrainTimeFormatter.parseHhMm("19:05"),
            arrivalMinutes = TrainTimeFormatter.parseHhMm("19:33"),
            destination = "別府",
        )

        val initialAll = repository.schedules.first()
        val presetRow = initialAll.first {
            it.origin == TrainOrigin.PRESET &&
                it.direction == TrainDirection.TAKAJO_TO_BEPPU &&
                it.dayType == TrainDayType.HOLIDAY
        }
        val userRow = initialAll.first { it.id == userId }

        repository.deleteTrain(presetRow)
        repository.deleteTrain(userRow)

        val afterDelete = repository.schedules.first()
        val softDeleted = afterDelete.firstOrNull { it.id == presetRow.id }
        assertNotNull(softDeleted)
        assertTrue(softDeleted!!.isDeleted)
        assertNull(afterDelete.firstOrNull { it.id == userId })

        val mergedSlot = TrainTimetableMatcher.mergeForSlot(
            allSchedules = afterDelete,
            direction = TrainDirection.TAKAJO_TO_BEPPU,
            dayType = TrainDayType.HOLIDAY,
        )
        assertNull(mergedSlot.firstOrNull { it.id == presetRow.id })
    }

    @Test
    fun `resetPreset restores preset slot while keeping USER_ADDED trains intact`() = runTest {
        val seeder = TrainPresetSeeder(database, createStore(backgroundScope))
        val presetRaw = resolvePresetRaw()
        seeder.seedFromJson(presetRaw)
        val repository = TrainScheduleRepository(database, seeder)

        val userId = repository.addUserTrain(
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
            departureMinutes = TrainTimeFormatter.parseHhMm("07:42"),
            arrivalMinutes = TrainTimeFormatter.parseHhMm("08:10"),
            destination = "臼杵",
        )

        val beforeReset = repository.schedules.first()
        val targetPreset = beforeReset.first {
            it.origin == TrainOrigin.PRESET &&
                it.direction == TrainDirection.BEPPU_TO_TAKAJO &&
                it.dayType == TrainDayType.WEEKDAY &&
                !it.requiresTransferAtOita
        }
        val otherSlotPreset = beforeReset.first {
            it.origin == TrainOrigin.PRESET &&
                it.direction == TrainDirection.TAKAJO_TO_BEPPU &&
                it.dayType == TrainDayType.HOLIDAY
        }

        repository.updateTrain(targetPreset.copy(destination = "変更先"))
        repository.deleteTrain(otherSlotPreset)

        repository.resetPresetFromJson(
            rawJson = presetRaw,
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
        )

        val afterReset = repository.schedules.first()
        val restoredTarget = afterReset.first { it.presetKey == targetPreset.presetKey }
        assertEquals(targetPreset.destination, restoredTarget.destination)
        assertFalse(restoredTarget.isUserModified)
        assertFalse(restoredTarget.isDeleted)

        // USER_ADDED row in reset slot stays intact
        assertNotNull(afterReset.firstOrNull { it.id == userId })

        // Unrelated slot's soft-delete remains untouched
        val untouchedOtherSlot = afterReset.first { it.presetKey == otherSlotPreset.presetKey }
        assertTrue(untouchedOtherSlot.isDeleted)
    }
}
