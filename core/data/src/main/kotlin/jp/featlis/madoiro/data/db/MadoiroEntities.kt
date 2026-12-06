package jp.featlis.madoiro.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import jp.featlis.madoiro.domain.model.TrainOrigin
import jp.featlis.madoiro.domain.model.TrainSchedule

@Entity(
    tableName = "favorite_apps",
    primaryKeys = ["packageName", "className", "userSerialNumber"],
)
data class FavoriteAppEntity(
    val packageName: String,
    val className: String,
    val userSerialNumber: Long,
    val orderIndex: Int,
)

@Entity(
    tableName = "hidden_apps",
    primaryKeys = ["packageName", "className", "userSerialNumber"],
)
data class HiddenAppEntity(
    val packageName: String,
    val className: String,
    val userSerialNumber: Long,
    val hiddenAtMs: Long,
)

@Entity(
    tableName = "app_usage_local",
    primaryKeys = ["packageName", "className", "userSerialNumber"],
)
data class AppUsageLocalEntity(
    val packageName: String,
    val className: String,
    val userSerialNumber: Long,
    val launchCount: Int,
    val lastLaunchedAtMs: Long,
)

@Entity(
    tableName = "train_schedules",
    indices = [
        Index(value = ["direction", "dayType", "departureMinutes"]),
        Index(value = ["presetKey"], unique = true),
    ],
)
data class TrainScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val direction: String,
    val dayType: String,
    val departureMinutes: Int,
    val arrivalMinutes: Int?,
    val destination: String,
    val trainType: String,
    val requiresTransferAtOita: Boolean,
    val transferNote: String?,
    val origin: String,
    val presetKey: String?,
    val isUserModified: Boolean,
    val isDeleted: Boolean,
) {
    fun toDomain(): TrainSchedule = TrainSchedule(
        id = id,
        direction = TrainDirection.valueOf(direction),
        dayType = TrainDayType.valueOf(dayType),
        departureMinutes = departureMinutes,
        arrivalMinutes = arrivalMinutes,
        destination = destination,
        trainType = trainType,
        requiresTransferAtOita = requiresTransferAtOita,
        transferNote = transferNote,
        origin = TrainOrigin.valueOf(origin),
        presetKey = presetKey,
        isUserModified = isUserModified,
        isDeleted = isDeleted,
    )
}

fun TrainSchedule.toEntity(): TrainScheduleEntity = TrainScheduleEntity(
    id = id,
    direction = direction.name,
    dayType = dayType.name,
    departureMinutes = departureMinutes,
    arrivalMinutes = arrivalMinutes,
    destination = destination,
    trainType = trainType,
    requiresTransferAtOita = requiresTransferAtOita,
    transferNote = transferNote,
    origin = origin.name,
    presetKey = presetKey,
    isUserModified = isUserModified,
    isDeleted = isDeleted,
)

@Entity(tableName = "weather_cache")
data class WeatherCacheEntity(
    @PrimaryKey val id: Int = 1,
    val locationLabel: String,
    val latitude: Double,
    val longitude: Double,
    val temperatureC: Double,
    val weatherCode: Int,
    val tempMaxC: Double,
    val tempMinC: Double,
    val hourlyJson: String,
    val fetchedAtMs: Long,
)
