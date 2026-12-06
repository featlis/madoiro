package jp.featlis.madoiro.data.timetable

import android.content.Context
import androidx.room.withTransaction
import jp.featlis.madoiro.data.db.MadoiroDatabase
import jp.featlis.madoiro.data.db.TrainScheduleEntity
import jp.featlis.madoiro.data.prefs.UserSettingsStore
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import jp.featlis.madoiro.domain.model.TrainMetadata
import jp.featlis.madoiro.domain.model.TrainOrigin
import jp.featlis.madoiro.domain.model.TrainTimeFormatter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class TrainPresetSeeder(
    private val database: MadoiroDatabase,
    private val settingsStore: UserSettingsStore,
) {

    @Serializable
    private data class PresetTrainDto(
        val dep: String,
        val arr: String,
        val dest: String,
        val type: String,
    )

    @Serializable
    private data class TransferAtOitaDto(
        @SerialName("weekday_dep_from_beppu")
        val weekdayDepFromBeppu: List<String>,
        @SerialName("holiday_dep_from_beppu")
        val holidayDepFromBeppu: List<String>,
        val note: String,
    )

    @Serializable
    private data class BeppuTakajoPresetDto(
        val route: String,
        val source: String,
        @SerialName("fetched_at")
        val fetchedAt: String,
        val weekday: List<PresetTrainDto>,
        val holiday: List<PresetTrainDto>,
        @SerialName("transfer_at_oita")
        val transferAtOita: TransferAtOitaDto,
        @SerialName("return_weekday")
        val returnWeekday: List<PresetTrainDto>,
        @SerialName("return_holiday")
        val returnHoliday: List<PresetTrainDto>,
        val notes: String,
    )

    private val json = Json { ignoreUnknownKeys = false }

    suspend fun seedIfNeeded(context: Context) {
        val raw = context.assets.open(PRESET_ASSET_PATH).bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        seedFromJson(raw)
    }

    suspend fun seedFromJson(rawJson: String) {
        val parsed = json.decodeFromString<BeppuTakajoPresetDto>(rawJson)
        val dao = database.madoiroDao()
        val existingPresets = dao.getPresetTrainSchedules()
        val appliedFetchedAt = settingsStore.getTrainMetadataSnapshot()?.fetchedAt

        if (existingPresets.isNotEmpty() && appliedFetchedAt == parsed.fetchedAt) {
            return
        }

        val desiredEntities = buildPresetEntities(parsed)
        val existingByKey = existingPresets.mapNotNull { entity ->
            entity.presetKey?.let { key -> key to entity }
        }.toMap()
        val desiredKeys = desiredEntities.mapNotNull { it.presetKey }.toHashSet()

        database.withTransaction {
            val toUpsert = ArrayList<TrainScheduleEntity>(desiredEntities.size)
            for (desired in desiredEntities) {
                val key = desired.presetKey ?: continue
                val existing = existingByKey[key]
                when {
                    existing == null -> toUpsert.add(desired)
                    !existing.isUserModified && !existing.isDeleted -> {
                        toUpsert.add(desired.copy(id = existing.id))
                    }
                    // User-modified or soft-deleted presets are preserved across preset updates.
                }
            }
            if (toUpsert.isNotEmpty()) {
                dao.upsertTrainSchedules(toUpsert)
            }

            val obsoleteIds = existingPresets
                .filter { existing ->
                    existing.presetKey != null &&
                        existing.presetKey !in desiredKeys &&
                        !existing.isUserModified &&
                        !existing.isDeleted
                }
                .map { it.id }
            if (obsoleteIds.isNotEmpty()) {
                dao.deleteTrainSchedulesByIds(obsoleteIds)
            }
        }

        settingsStore.setTrainMetadata(
            TrainMetadata(
                route = parsed.route,
                source = parsed.source,
                fetchedAt = parsed.fetchedAt,
                notes = parsed.notes,
            ),
        )
    }

    suspend fun resetPreset(
        context: Context,
        direction: TrainDirection? = null,
        dayType: TrainDayType? = null,
    ) {
        val raw = context.assets.open(PRESET_ASSET_PATH).bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        resetPresetFromJson(raw, direction, dayType)
    }

    suspend fun resetPresetFromJson(
        rawJson: String,
        direction: TrainDirection? = null,
        dayType: TrainDayType? = null,
    ) {
        val parsed = json.decodeFromString<BeppuTakajoPresetDto>(rawJson)
        val dao = database.madoiroDao()
        val desiredEntities = buildPresetEntities(parsed).filter { entity ->
            (direction == null || entity.direction == direction.name) &&
                (dayType == null || entity.dayType == dayType.name)
        }

        database.withTransaction {
            dao.deletePresetTrainSchedules(
                direction = direction?.name,
                dayType = dayType?.name,
            )
            if (desiredEntities.isNotEmpty()) {
                dao.upsertTrainSchedules(desiredEntities)
            }
        }

        settingsStore.setTrainMetadata(
            TrainMetadata(
                route = parsed.route,
                source = parsed.source,
                fetchedAt = parsed.fetchedAt,
                notes = parsed.notes,
            ),
        )
    }

    private fun buildPresetEntities(parsed: BeppuTakajoPresetDto): List<TrainScheduleEntity> {
        val result = ArrayList<TrainScheduleEntity>(150)

        fun addDirectList(
            items: List<PresetTrainDto>,
            direction: TrainDirection,
            dayType: TrainDayType,
        ) {
            items.forEachIndexed { index, dto ->
                val depMin = TrainTimeFormatter.parseHhMm(dto.dep)
                val arrMin = TrainTimeFormatter.parseHhMm(dto.arr)
                result.add(
                    TrainScheduleEntity(
                        direction = direction.name,
                        dayType = dayType.name,
                        departureMinutes = depMin,
                        arrivalMinutes = arrMin,
                        destination = dto.dest,
                        trainType = dto.type,
                        requiresTransferAtOita = false,
                        transferNote = null,
                        origin = TrainOrigin.PRESET.name,
                        presetKey = "${direction.name}:${dayType.name}:DIRECT:${dto.dep}:$index",
                        isUserModified = false,
                        isDeleted = false,
                    ),
                )
            }
        }

        fun addTransferList(
            depStrings: List<String>,
            dayType: TrainDayType,
            note: String,
        ) {
            depStrings.forEachIndexed { index, dep ->
                val depMin = TrainTimeFormatter.parseHhMm(dep)
                result.add(
                    TrainScheduleEntity(
                        direction = TrainDirection.BEPPU_TO_TAKAJO.name,
                        dayType = dayType.name,
                        departureMinutes = depMin,
                        arrivalMinutes = null,
                        destination = "大分",
                        trainType = "普通",
                        requiresTransferAtOita = true,
                        transferNote = note,
                        origin = TrainOrigin.PRESET.name,
                        presetKey = "${TrainDirection.BEPPU_TO_TAKAJO.name}:${dayType.name}:TRANSFER:$dep:$index",
                        isUserModified = false,
                        isDeleted = false,
                    ),
                )
            }
        }

        addDirectList(parsed.weekday, TrainDirection.BEPPU_TO_TAKAJO, TrainDayType.WEEKDAY)
        addDirectList(parsed.holiday, TrainDirection.BEPPU_TO_TAKAJO, TrainDayType.HOLIDAY)
        addTransferList(parsed.transferAtOita.weekdayDepFromBeppu, TrainDayType.WEEKDAY, parsed.transferAtOita.note)
        addTransferList(parsed.transferAtOita.holidayDepFromBeppu, TrainDayType.HOLIDAY, parsed.transferAtOita.note)
        addDirectList(parsed.returnWeekday, TrainDirection.TAKAJO_TO_BEPPU, TrainDayType.WEEKDAY)
        addDirectList(parsed.returnHoliday, TrainDirection.TAKAJO_TO_BEPPU, TrainDayType.HOLIDAY)

        return result
    }

    companion object {
        const val PRESET_ASSET_PATH = "timetable/beppu_takajo_preset.json"
    }
}
