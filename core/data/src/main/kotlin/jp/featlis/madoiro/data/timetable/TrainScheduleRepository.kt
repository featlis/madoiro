package jp.featlis.madoiro.data.timetable

import android.content.Context
import jp.featlis.madoiro.data.db.MadoiroDatabase
import jp.featlis.madoiro.data.db.TrainScheduleEntity
import jp.featlis.madoiro.data.db.toEntity
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import jp.featlis.madoiro.domain.model.TrainOrigin
import jp.featlis.madoiro.domain.model.TrainSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TrainScheduleRepository(
    private val database: MadoiroDatabase,
    private val seeder: TrainPresetSeeder,
) {
    val schedules: Flow<List<TrainSchedule>> = database.madoiroDao()
        .observeTrainSchedules()
        .map { rows -> rows.map { it.toDomain() } }

    suspend fun addUserTrain(
        direction: TrainDirection,
        dayType: TrainDayType,
        departureMinutes: Int,
        arrivalMinutes: Int?,
        destination: String,
        trainType: String = "普通",
        requiresTransferAtOita: Boolean = false,
        transferNote: String? = null,
    ): Long {
        val cleanDestination = destination.trim()
        val cleanTrainType = trainType.trim().ifEmpty { "普通" }
        val resolvedArrival = if (requiresTransferAtOita) null else arrivalMinutes
        val resolvedTransferNote = if (requiresTransferAtOita) {
            transferNote?.trim()?.takeIf { it.isNotBlank() } ?: DEFAULT_TRANSFER_NOTE
        } else {
            transferNote?.trim()?.takeIf { it.isNotBlank() }
        }
        val entity = TrainScheduleEntity(
            direction = direction.name,
            dayType = dayType.name,
            departureMinutes = departureMinutes,
            arrivalMinutes = resolvedArrival,
            destination = cleanDestination,
            trainType = cleanTrainType,
            requiresTransferAtOita = requiresTransferAtOita,
            transferNote = resolvedTransferNote,
            origin = TrainOrigin.USER_ADDED.name,
            presetKey = null,
            isUserModified = false,
            isDeleted = false,
        )
        return database.madoiroDao().upsertTrainSchedule(entity)
    }

    suspend fun updateTrain(schedule: TrainSchedule) {
        val cleanDestination = schedule.destination.trim()
        val cleanTrainType = schedule.trainType.trim().ifEmpty { "普通" }
        val resolvedArrival = if (schedule.requiresTransferAtOita) null else schedule.arrivalMinutes
        val resolvedTransferNote = if (schedule.requiresTransferAtOita) {
            schedule.transferNote?.trim()?.takeIf { it.isNotBlank() } ?: DEFAULT_TRANSFER_NOTE
        } else {
            schedule.transferNote?.trim()?.takeIf { it.isNotBlank() }
        }
        val isModified = if (schedule.origin == TrainOrigin.PRESET) {
            true
        } else {
            schedule.isUserModified
        }
        val updated = schedule.copy(
            destination = cleanDestination,
            trainType = cleanTrainType,
            arrivalMinutes = resolvedArrival,
            transferNote = resolvedTransferNote,
            isUserModified = isModified,
        )
        database.madoiroDao().upsertTrainSchedule(updated.toEntity())
    }

    suspend fun deleteTrain(schedule: TrainSchedule) {
        val dao = database.madoiroDao()
        if (schedule.origin == TrainOrigin.PRESET) {
            dao.upsertTrainSchedule(schedule.copy(isDeleted = true).toEntity())
        } else {
            dao.deleteTrainSchedulesByIds(listOf(schedule.id))
        }
    }

    suspend fun resetPreset(
        context: Context,
        direction: TrainDirection? = null,
        dayType: TrainDayType? = null,
    ) {
        seeder.resetPreset(context, direction, dayType)
    }

    suspend fun resetPresetFromJson(
        rawJson: String,
        direction: TrainDirection? = null,
        dayType: TrainDayType? = null,
    ) {
        seeder.resetPresetFromJson(rawJson, direction, dayType)
    }

    private companion object {
        const val DEFAULT_TRANSFER_NOTE = "大分乗換"
    }
}
