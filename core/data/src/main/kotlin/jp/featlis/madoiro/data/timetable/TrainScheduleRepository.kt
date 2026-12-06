package jp.featlis.madoiro.data.timetable

import jp.featlis.madoiro.data.db.MadoiroDatabase
import jp.featlis.madoiro.domain.model.TrainSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TrainScheduleRepository(
    private val database: MadoiroDatabase,
) {
    val schedules: Flow<List<TrainSchedule>> = database.madoiroDao()
        .observeTrainSchedules()
        .map { rows -> rows.map { it.toDomain() } }
}
